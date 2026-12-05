package com.andres.pillremind.ui.screens.medication

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.MedicationDraft
import com.andres.pillremind.domain.parsing.CnParser
import com.andres.pillremind.domain.parsing.MedicationDraftMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Pantalla del flujo de escaneo.
 */
enum class ScanStage {
    PHOTOS,
    ANALYZING,
    RESULT
}

/**
 * Estado de cada paso del análisis.
 */
enum class StepState {
    PENDING,
    RUNNING,
    DONE,
    FAILED,
    SKIPPED
}

/**
 * Resultado que se muestra como tarjeta breve bajo el formulario.
 */
enum class ScanNotice {
    NONE,
    CIMA_FOUND,
    CIMA_NOT_FOUND,
    CIMA_NOT_FOUND_EMPTY,
    CIMA_ERROR,
    CIMA_NOT_CONSULTED,
    CN_NOT_DETECTED,
    CODE_UNREADABLE,
    NOTHING
}

/**
 * Estado del escaneo de dos fotos.
 *
 * El CN y la respuesta de CIMA no se persisten: viven en este estado y se
 * descartan al cerrar el flujo. Los valores que el usuario acepta sí pasan al
 * formulario del medicamento y se guardan como campos normales.
 */
data class ScanUiState(
    val stage: ScanStage = ScanStage.PHOTOS,
    val boxPhotoUri: Uri? = null,
    val codePhotoUri: Uri? = null,
    val manualCn: String = "",
    val analyzing: Boolean = false,
    @StringRes val errorRes: Int? = null,
    val draft: MedicationDraft? = null,
    val notice: ScanNotice = ScanNotice.NONE,
    val codeStep: StepState = StepState.PENDING,
    val boxStep: StepState = StepState.PENDING,
    val cimaStep: StepState = StepState.PENDING,
    val consentRequired: Boolean = false
) {
    /** CN que se pueden obtener del texto escrito a mano. */
    val manualCnCandidates: List<String>
        get() = buildList {
            if (manualCn.isBlank()) return@buildList
            CnParser.normalize(manualCn)?.let(::add)
            CnParser.fromAnyCode(manualCn)?.let(::add)
        }.distinct()

    /** El campo manual tiene texto pero no contiene un CN válido. */
    val manualCnInvalid: Boolean
        get() = manualCn.isNotBlank() && manualCnCandidates.isEmpty()

    /** Hay al menos una fuente válida que analizar. */
    val canAnalyze: Boolean
        get() = !manualCnInvalid &&
            (boxPhotoUri != null || codePhotoUri != null || manualCnCandidates.isNotEmpty())
}

/**
 * Mantiene el estado de la UI del flujo de escaneo y delega la orquestación
 * (fotos, OCR, códigos de barras y CIMA) en [MedicationScanCoordinator].
 */
@HiltViewModel
class MedicationScanViewModel @Inject constructor(
    private val scanCoordinator: MedicationScanCoordinator
) : ViewModel() {

    private val _state = MutableStateFlow(ScanUiState())
    val state: StateFlow<ScanUiState> = _state.asStateFlow()

    private var analysisJob: Job? = null
    private var pendingLookup: PendingCimaLookup? = null

    fun onBoxPhoto(uri: Uri) {
        _state.update { it.copy(boxPhotoUri = uri, errorRes = null) }
    }

    fun onCodePhoto(uri: Uri) {
        _state.update { it.copy(codePhotoUri = uri, errorRes = null) }
    }

    fun onManualCnChange(value: String) {
        _state.update {
            it.copy(
                manualCn = value.filter(Char::isDigit).take(MAX_MANUAL_CN_INPUT),
                errorRes = null
            )
        }
    }

    /**
     * Analiza las fotos y, si hay algún CN, consulta CIMA.
     */
    fun analyze() {
        val current = _state.value
        if (!current.canAnalyze) {
            _state.update {
                it.copy(
                    errorRes = if (current.manualCnInvalid) {
                        R.string.scan_error_invalid_cn
                    } else {
                        R.string.scan_error_need_photo
                    }
                )
            }
            return
        }

        analysisJob?.cancel()
        pendingLookup = null
        analysisJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    stage = ScanStage.ANALYZING,
                    analyzing = true,
                    errorRes = null,
                    draft = null,
                    notice = ScanNotice.NONE,
                    codeStep = StepState.PENDING,
                    boxStep = StepState.PENDING,
                    cimaStep = StepState.PENDING,
                    consentRequired = false
                )
            }

            try {
                scanCoordinator.analyze(current.toScanInput(), progressListener())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                resetToPhotosError()
            }
        }
    }

    /**
     * Vuelve a las fotos conservando las imágenes y el CN escrito.
     */
    fun backToPhotos() {
        analysisJob?.cancel()
        analysisJob = null
        pendingLookup = null
        _state.update {
            it.copy(
                stage = ScanStage.PHOTOS,
                analyzing = false,
                errorRes = null,
                draft = null,
                notice = ScanNotice.NONE,
                codeStep = StepState.PENDING,
                boxStep = StepState.PENDING,
                cimaStep = StepState.PENDING,
                consentRequired = false
            )
        }
    }

    fun reset() {
        analysisJob?.cancel()
        analysisJob = null
        pendingLookup = null
        _state.value = ScanUiState()
    }

    /**
     * Acepta la consulta a CIMA y continúa con los CN pendientes.
     *
     * El diálogo se oculta de forma síncrona para que una segunda pulsación no
     * lance otra consulta.
     */
    fun grantConsent() {
        val pending = pendingLookup ?: return

        analysisJob?.cancel()
        pendingLookup = null
        _state.update {
            it.copy(
                consentRequired = false,
                analyzing = true,
                errorRes = null
            )
        }

        analysisJob = viewModelScope.launch {
            try {
                scanCoordinator.resumeWithConsent(pending, progressListener())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                resetToPhotosError()
            }
        }
    }

    fun declineConsent() {
        val pending = pendingLookup
        pendingLookup = null
        _state.update { it.copy(consentRequired = false, analyzing = false) }

        if (pending != null) {
            val draft = if (pending.boxHasData && pending.boxFields != null) {
                MedicationDraftMapper.fromOcr(pending.boxFields, cn = null)
            } else {
                null
            }
            _state.update {
                it.copy(
                    stage = ScanStage.RESULT,
                    draft = draft,
                    notice = ScanNotice.CIMA_NOT_CONSULTED,
                    cimaStep = StepState.SKIPPED
                )
            }
        }
    }

    private fun resetToPhotosError() {
        _state.update {
            it.copy(
                stage = ScanStage.PHOTOS,
                analyzing = false,
                errorRes = R.string.scan_error_generic,
                codeStep = StepState.PENDING,
                boxStep = StepState.PENDING,
                cimaStep = StepState.PENDING,
                consentRequired = false
            )
        }
    }

    private fun ScanUiState.toScanInput() = ScanInput(
        boxPhotoUri = boxPhotoUri,
        codePhotoUri = codePhotoUri,
        manualCn = manualCn
    )

    private fun progressListener(): ScanProgressListener = object : ScanProgressListener {
        override fun onCodeStep(state: StepState) {
            _state.update { it.copy(codeStep = state) }
        }

        override fun onBoxStep(state: StepState) {
            _state.update { it.copy(boxStep = state) }
        }

        override fun onCimaStep(state: StepState) {
            _state.update { it.copy(cimaStep = state) }
        }

        override fun onConsentRequired(pending: PendingCimaLookup) {
            pendingLookup = pending
            _state.update {
                it.copy(
                    analyzing = false,
                    cimaStep = StepState.PENDING,
                    consentRequired = true
                )
            }
        }

        override fun onOutcome(outcome: ScanOutcome) {
            _state.update {
                it.copy(
                    analyzing = false,
                    stage = ScanStage.RESULT,
                    draft = outcome.draft,
                    notice = outcome.notice,
                    cimaStep = outcome.cimaStep
                )
            }
        }
    }

    private companion object {
        const val MAX_MANUAL_CN_INPUT = 20
    }
}
