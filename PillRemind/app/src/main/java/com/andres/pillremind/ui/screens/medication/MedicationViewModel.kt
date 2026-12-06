package com.andres.pillremind.ui.screens.medication

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andres.pillremind.R
import com.andres.pillremind.data.local.session.SessionManager
import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.domain.model.Medication
import com.andres.pillremind.domain.model.Schedule
import com.andres.pillremind.domain.model.ScheduleRule
import com.andres.pillremind.domain.model.nextIntake
import com.andres.pillremind.domain.repository.MedicationRepository
import com.andres.pillremind.domain.repository.ScheduleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel para la pantalla de medicación.
 *
 * Expõe los datos de solo lectura (medicamento, horarios, próxima toma) y
 * delega las operaciones de escritura en [MedicationPersistenceCoordinator].
 *
 * @param savedStateHandle Handle para recuperar parámetros de navegación (por ejemplo `medicationId`).
 * @param medicationRepository Repositorio para leer la medicación.
 * @param scheduleRepository Repositorio para leer los horarios asociados.
 * @param persistenceCoordinator Orquesta alta, edición, archivado y borrado.
 * @param sessionManager Gestor de sesión que expone el perfil activo.
 */
@HiltViewModel
class MedicationViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val medicationRepository: MedicationRepository,
    private val scheduleRepository: ScheduleRepository,
    private val persistenceCoordinator: MedicationPersistenceCoordinator,
    sessionManager: SessionManager,
) : ViewModel() {
    // Recupera el profileId del sessionManager
    val profileId = sessionManager.activeProfileId

    // Recupera el id del medicamento
    val medicationId = savedStateHandle.get<Int>("medicationId")

    private val _isSaving = MutableStateFlow(false)

    /** Indica si hay una operación de guardado o borrado en curso. */
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _errorMessageRes = MutableStateFlow<Int?>(null)

    /** Recurso de error pendiente de mostrar en la interfaz. */
    val errorMessageRes: StateFlow<Int?> = _errorMessageRes.asStateFlow()

    /** Marca el error actual como mostrado. */
    fun consumeError() {
        _errorMessageRes.value = null
    }

    // Si el id no es null recupera la información del medicamento
    val medication: StateFlow<Medication?> = medicationId?.let { id ->
        medicationRepository.getMedicationById(id)
    }?.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    ) ?: MutableStateFlow(null)

    val schedules: StateFlow<List<Schedule>> =
        savedStateHandle.get<Int>("medicationId")?.let { id ->
            scheduleRepository.getSchedules(id)
        }?.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        ) ?: MutableStateFlow(emptyList())

    /**
     * Próxima toma futura del medicamento, calculada a partir de sus horarios.
     *
     * Se recalcula cuando cambia el medicamento o su pauta. Si no quedan tomas
     * futuras (tratamiento terminado o archivado), vale `null`.
     */
    val nextIntake: StateFlow<LocalDateTime?> = combine(medication, schedules) { med, horarios ->
        med?.let { horarios.nextIntake(it) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    /**
     * Crea un nuevo medicamento con sus horarios y programa las alarmas.
     *
     * @param onSaved Callback ejecutado cuando la medicación y sus tomas ya están guardadas.
     */
    fun addMedication(
        nombre: String,
        photoUri: Uri? = null,
        dose: Double,
        unit: DoseUnit,
        startDate: LocalDate,
        endDate: LocalDate? = null,
        scheduleRules: List<ScheduleRule>,
        times: List<LocalTime>,
        isChronic: Boolean,
        onSaved: () -> Unit = {}
    ) {
        launchSaving(R.string.medication_error_save) {
            val result = persistenceCoordinator.create(
                MedicationFormInput(
                    name = nombre,
                    photoUri = photoUri,
                    dose = dose,
                    unit = unit,
                    startDate = startDate,
                    endDate = endDate,
                    scheduleRules = scheduleRules,
                    times = times,
                    isChronic = isChronic
                )
            )
            if (result is PersistenceResult.Success) onSaved()
            result
        }
    }

    /**
     * Actualiza un medicamento existente y reemplaza sus horarios.
     *
     * @param onSaved Callback ejecutado cuando la actualización termina; recibe la ruta de la imagen resultante.
     */
    fun updateMedication(
        name: String,
        newPhotoUri: Uri? = null,
        currentImagePath: String? = null,
        dose: Double,
        unit: DoseUnit,
        startDate: LocalDate,
        endDate: LocalDate? = null,
        scheduleRules: List<ScheduleRule>,
        times: List<LocalTime>,
        isChronic: Boolean,
        onSaved: (String?) -> Unit = {}
    ) {
        val id = medicationId ?: return
        launchSaving(R.string.medication_error_save) {
            val result = persistenceCoordinator.update(
                medicationId = id,
                input = MedicationFormInput(
                    name = name,
                    photoUri = newPhotoUri,
                    currentImagePath = currentImagePath,
                    dose = dose,
                    unit = unit,
                    startDate = startDate,
                    endDate = endDate,
                    scheduleRules = scheduleRules,
                    times = times,
                    isChronic = isChronic
                )
            )
            if (result is PersistenceResult.SavedImage) onSaved(result.imagePath)
            result
        }
    }

    /**
     * Archiva el medicamento y cancela sus alarmas futuras.
     *
     * @param medication Medicamento que se desea archivar.
     * @param onArchived Callback ejecutado cuando el archivado se completa.
     */
    fun archiveMedication(medication: Medication, onArchived: () -> Unit = {}) {
        launchSaving(R.string.medication_error_archive) {
            val result = persistenceCoordinator.archive(medication)
            if (result is PersistenceResult.Success) onArchived()
            result
        }
    }

    /**
     * Desarchiva el medicamento y regenera su ventana de tomas.
     *
     * @param medication Medicamento que se desea recuperar.
     * @param onRestored Callback ejecutado cuando el medicamento vuelve a estar activo.
     */
    fun restoreMedication(medication: Medication, onRestored: () -> Unit = {}) {
        launchSaving(R.string.medication_error_restore) {
            val result = persistenceCoordinator.restore(medication)
            if (result is PersistenceResult.Success) onRestored()
            result
        }
    }

    /**
     * Elimina definitivamente el medicamento y todo su historial.
     *
     * @param medication Medicamento que se desea eliminar.
     * @param onDeleted Callback ejecutado cuando el borrado se completa.
     */
    fun deleteMedicationPermanently(medication: Medication, onDeleted: () -> Unit = {}) {
        launchSaving(R.string.medication_error_delete) {
            val result = persistenceCoordinator.deletePermanently(medication)
            if (result is PersistenceResult.Success) onDeleted()
            result
        }
    }

    private inline fun launchSaving(
        errorRes: Int,
        crossinline block: suspend () -> PersistenceResult
    ) {
        if (!_isSaving.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val result = block()
                if (result is PersistenceResult.Failure) {
                    _errorMessageRes.value = errorRes
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _errorMessageRes.value = errorRes
            } finally {
                _isSaving.value = false
            }
        }
    }
}
