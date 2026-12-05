package com.andres.pillremind.ui.screens.medication

import android.net.Uri
import com.andres.pillremind.data.local.session.SessionManager
import com.andres.pillremind.data.ocr.OcrEngine
import com.andres.pillremind.data.scan.BarcodeEngine
import com.andres.pillremind.domain.model.CnLookupResult
import com.andres.pillremind.domain.model.MedicationDraft
import com.andres.pillremind.domain.parsing.BoxFields
import com.andres.pillremind.domain.parsing.BoxTextParser
import com.andres.pillremind.domain.parsing.CnParser
import com.andres.pillremind.domain.parsing.MedicationDraftMapper
import com.andres.pillremind.domain.repository.MedicationLookupRepository
import javax.inject.Inject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first

/**
 * Entrada del análisis de escaneo: las fotos y el CN escrito a mano.
 */
data class ScanInput(
    val boxPhotoUri: Uri?,
    val codePhotoUri: Uri?,
    val manualCn: String
) {
    val manualCnCandidates: List<String>
        get() = buildList {
            if (manualCn.isBlank()) return@buildList
            CnParser.normalize(manualCn)?.let(::add)
            CnParser.fromAnyCode(manualCn)?.let(::add)
        }.distinct()

    val manualCnInvalid: Boolean
        get() = manualCn.isNotBlank() && manualCnCandidates.isEmpty()

    val canAnalyze: Boolean
        get() = !manualCnInvalid &&
            (boxPhotoUri != null || codePhotoUri != null || manualCnCandidates.isNotEmpty())
}

/**
 * Resultado final del análisis: el draft y el aviso asociado.
 */
data class ScanOutcome(
    val draft: MedicationDraft?,
    val notice: ScanNotice,
    val cimaStep: StepState
)

/**
 * Datos pendientes cuando se requiere consentimiento para CIMA.
 */
data class PendingCimaLookup(
    val cns: List<String>,
    val boxFields: BoxFields?,
    val boxHasData: Boolean
)

/**
 * Listener de progreso del análisis. Cada método se llama en el hilo del llamador.
 */
interface ScanProgressListener {
    fun onCodeStep(state: StepState) {}
    fun onBoxStep(state: StepState) {}
    fun onCimaStep(state: StepState) {}
    fun onConsentRequired(pending: PendingCimaLookup) {}
    fun onOutcome(outcome: ScanOutcome) {}
}

/**
 * Orquesta el flujo de escaneo: fotos de caja/código, OCR, códigos de barras
 * y consulta a CIMA. No conoce el estado de la UI; emite progreso y resultados
 * a través de [ScanProgressListener].
 *
 * El CN y la respuesta de CIMA no se persisten: viven solo durante la llamada.
 */
class MedicationScanCoordinator @Inject constructor(
    private val ocrEngine: OcrEngine,
    private val barcodeEngine: BarcodeEngine,
    private val lookupRepository: MedicationLookupRepository,
    private val sessionManager: SessionManager
) {

    /**
     * Ejecuta el análisis completo. Emite progreso por el listener y termina
     * con [ScanProgressListener.onOutcome] o pidiendo consentimiento con
     * [ScanProgressListener.onConsentRequired].
     */
    suspend fun analyze(input: ScanInput, listener: ScanProgressListener) {
        val candidates = LinkedHashSet<String>()
        candidates.addAll(input.manualCnCandidates)

        val codeAttempted = scanCodePhoto(input.codePhotoUri, candidates, listener)
        val boxScan = scanBoxPhoto(input.boxPhotoUri, candidates, listener)

        resolveDraft(
            input = input,
            finalCns = candidates.take(MAX_TOTAL_CNS).toList(),
            boxScan = boxScan,
            codeAttempted = codeAttempted,
            listener = listener
        )
    }

    /**
     * Continúa el análisis tras conceder el consentimiento de CIMA.
     */
    suspend fun resumeWithConsent(pending: PendingCimaLookup, listener: ScanProgressListener) {
        try {
            sessionManager.setCimaConsent(true)
        } catch (_: Exception) {
            // Si falla la persistencia, continuamos igualmente con la consulta puntual.
        }
        currentCoroutineContext().ensureActive()
        lookupAndFinish(pending.cns, pending.boxFields, pending.boxHasData, listener)
    }

    private suspend fun scanCodePhoto(
        codePhoto: Uri?,
        candidates: MutableSet<String>,
        listener: ScanProgressListener
    ): Boolean {
        if (codePhoto == null) {
            listener.onCodeStep(StepState.SKIPPED)
            return false
        }

        listener.onCodeStep(StepState.RUNNING)
        val codes = barcodeEngine.scan(codePhoto)
        currentCoroutineContext().ensureActive()

        val codeCns = codes
            .mapNotNull { CnParser.fromAnyCode(it.raw) }
            .toMutableList()
        if (codeCns.isEmpty()) {
            val codeText = ocrEngine.recognize(codePhoto)
            currentCoroutineContext().ensureActive()
            codeCns.addAll(
                codeText?.text?.let(CnParser::extractCandidates).orEmpty()
            )
        }
        codeCns.take(MAX_CNS_PER_SOURCE).forEach { candidates.add(it) }

        val codeFound = codeCns.isNotEmpty()
        listener.onCodeStep(if (codeFound) StepState.DONE else StepState.FAILED)
        return true
    }

    private suspend fun scanBoxPhoto(
        boxPhoto: Uri?,
        candidates: MutableSet<String>,
        listener: ScanProgressListener
    ): BoxScanResult {
        if (boxPhoto == null) {
            listener.onBoxStep(StepState.SKIPPED)
            return BoxScanResult(fields = null, hasData = false)
        }

        listener.onBoxStep(StepState.RUNNING)
        val boxText = ocrEngine.recognize(boxPhoto)
        currentCoroutineContext().ensureActive()
        val boxFields = boxText?.let(BoxTextParser::parse)
        val boxHasData = boxFields?.let { fields ->
            fields.name != null ||
                fields.nameCandidates.isNotEmpty() ||
                fields.presentationText != null ||
                fields.strengthDoseText != null ||
                fields.intakeDoseText != null
        } == true

        val boxCns = boxText
            ?.text
            ?.let(CnParser::extractCandidates)
            .orEmpty()
            .take(MAX_CNS_PER_SOURCE)
        candidates.addAll(boxCns)
        val boxRead = boxHasData || boxCns.isNotEmpty()
        listener.onBoxStep(if (boxRead) StepState.DONE else StepState.FAILED)
        return BoxScanResult(fields = boxFields, hasData = boxHasData)
    }

    private suspend fun resolveDraft(
        input: ScanInput,
        finalCns: List<String>,
        boxScan: BoxScanResult,
        codeAttempted: Boolean,
        listener: ScanProgressListener
    ) {
        if (finalCns.isEmpty()) {
            listener.onOutcome(
                ScanOutcome(
                    draft = boxDraft(boxScan.fields, boxScan.hasData),
                    notice = when {
                        !boxScan.hasData -> ScanNotice.NOTHING
                        codeAttempted || input.manualCn.isNotBlank() ->
                            ScanNotice.CODE_UNREADABLE

                        else -> ScanNotice.CN_NOT_DETECTED
                    },
                    cimaStep = StepState.SKIPPED
                )
            )
            return
        }

        if (!sessionManager.cimaConsent.first()) {
            currentCoroutineContext().ensureActive()
            listener.onConsentRequired(
                PendingCimaLookup(
                    cns = finalCns,
                    boxFields = boxScan.fields,
                    boxHasData = boxScan.hasData
                )
            )
            return
        }

        currentCoroutineContext().ensureActive()
        lookupAndFinish(finalCns, boxScan.fields, boxScan.hasData, listener)
    }

    /**
     * Prueba los CN en orden y se queda con el primero que exista en CIMA.
     */
    private suspend fun lookupAndFinish(
        cns: List<String>,
        boxFields: BoxFields?,
        boxHasData: Boolean,
        listener: ScanProgressListener
    ) {
        listener.onCimaStep(StepState.RUNNING)

        for (cn in cns) {
            currentCoroutineContext().ensureActive()
            when (val result = lookupRepository.findByCn(cn)) {
                is CnLookupResult.Found -> {
                    currentCoroutineContext().ensureActive()
                    listener.onOutcome(
                        ScanOutcome(
                            draft = MedicationDraftMapper.fromCima(result.medication),
                            notice = ScanNotice.CIMA_FOUND,
                            cimaStep = StepState.DONE
                        )
                    )
                    return
                }

                is CnLookupResult.NotFound -> Unit

                is CnLookupResult.Error -> {
                    currentCoroutineContext().ensureActive()
                    listener.onOutcome(
                        ScanOutcome(
                            draft = boxDraft(boxFields, boxHasData),
                            notice = ScanNotice.CIMA_ERROR,
                            cimaStep = StepState.FAILED
                        )
                    )
                    return
                }
            }
        }

        currentCoroutineContext().ensureActive()
        listener.onOutcome(
            ScanOutcome(
                draft = boxDraft(boxFields, boxHasData),
                notice = if (boxHasData) {
                    ScanNotice.CIMA_NOT_FOUND
                } else {
                    ScanNotice.CIMA_NOT_FOUND_EMPTY
                },
                cimaStep = StepState.FAILED
            )
        )
    }

    private fun boxDraft(boxFields: BoxFields?, boxHasData: Boolean): MedicationDraft? =
        if (boxHasData && boxFields != null) {
            MedicationDraftMapper.fromOcr(boxFields, cn = null)
        } else {
            null
        }

    private data class BoxScanResult(
        val fields: BoxFields?,
        val hasData: Boolean
    )

    private companion object {
        const val MAX_CNS_PER_SOURCE = 3
        const val MAX_TOTAL_CNS = 5
    }
}
