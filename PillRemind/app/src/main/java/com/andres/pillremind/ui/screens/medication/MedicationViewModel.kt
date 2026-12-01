package com.andres.pillremind.ui.screens.medication

import android.net.Uri
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andres.pillremind.R
import com.andres.pillremind.data.local.session.SessionManager
import com.andres.pillremind.data.utils.ImageStore
import com.andres.pillremind.domain.model.Medication
import com.andres.pillremind.domain.model.Schedule
import com.andres.pillremind.domain.model.ScheduleRule
import com.andres.pillremind.domain.model.nextIntake
import com.andres.pillremind.domain.repository.IntakeRepository
import com.andres.pillremind.domain.repository.MedicationRepository
import com.andres.pillremind.domain.repository.ScheduleRepository
import com.andres.pillremind.notifications.IntakeNotifications
import com.andres.pillremind.notifications.ReminderScheduler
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
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel para la pantalla de medicación.
 *
 * Maneja la creación, actualización y eliminación de `Medication` y sus `Schedule`s,
 * además de programar/cancelar alarmas mediante [ReminderScheduler].
 *
 * @param savedStateHandle Handle para recuperar parámetros de navegación (por ejemplo `medicationId`).
 * @param medicationRepository Repositorio para operaciones CRUD sobre medicaciones.
 * @param scheduleRepository Repositorio para los horarios asociados a medicamentos.
 * @param reminderScheduler Coordina la generación de tomas y la programación de alarmas.
 * @param intakeRepository Repositorio de tomas, usado para localizar sus notificaciones.
 * @param intakeNotifications Cancela las notificaciones de las tomas afectadas.
 * @param sessionManager Gestor de sesión que expone el perfil activo.
 * @param imageStore Almacén de imágenes locales fuera del hilo principal.
 */
@HiltViewModel
class MedicationViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val medicationRepository: MedicationRepository,
    private val scheduleRepository: ScheduleRepository,
    private val reminderScheduler: ReminderScheduler,
    private val intakeRepository: IntakeRepository,
    private val intakeNotifications: IntakeNotifications,
    sessionManager: SessionManager,
    private val imageStore: ImageStore,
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
     * La inserción del medicamento y de sus horarios se hace en una sola
     * transacción. La generación de tomas y alarmas se hace después del commit.
     *
     * @param onSaved Callback ejecutado cuando la medicación y sus tomas ya están guardadas.
     */
    fun addMedication(
        nombre: String,
        photoUri: Uri? = null,
        dose: Double,
        unit: String,
        startDate: LocalDate,
        endDate: LocalDate? = null,
        scheduleRules: List<ScheduleRule>,
        times: List<LocalTime>,
        isChronic: Boolean,
        onSaved: () -> Unit = {}
    ) {
        val trimmedName = nombre.trim()
        val normalizedUnit = unit.trim()

        launchSaving {
            val activeProfileId = profileId.firstOrNull()
            if (activeProfileId == null) {
                _errorMessageRes.value = R.string.medication_error_save
                return@launchSaving
            }

            val imagePath = photoUri?.let {
                imageStore.copyToInternalStorage(it, prefix = "medication")
            }
            val medication = Medication(
                name = trimmedName,
                profileId = activeProfileId,
                imageUrl = imagePath,
                dose = dose,
                unit = normalizedUnit,
                startDate = startDate,
                endDate = endDate,
                isChronic = isChronic
            )
            val newSchedules = buildSchedules(scheduleRules, times, medicationId = 0)

            val saved = runSafe {
                medicationRepository.insertMedicationWithSchedules(medication, newSchedules)
            }.onFailure {
                Log.e("PillDebug", "No se pudo guardar el medicamento", it)
            }.isSuccess

            if (!saved) {
                imageStore.delete(imagePath)
                _errorMessageRes.value = R.string.medication_error_save
                return@launchSaving
            }

            runSafe { reminderScheduler.generateWindow() }
                .onFailure {
                    Log.e("PillDebug", "No se pudieron generar las tomas al crear", it)
                }
            onSaved()
        }
    }

    /**
     * Actualiza un medicamento existente y reemplaza sus horarios.
     *
     * Primero se guardan los IDs de las tomas futuras para poder cancelar sus
     * alarmas. Después se actualiza la base de datos en una transacción y, solo
     * si el commit va bien, se elimina la imagen sustituida, se cancelan las
     * alarmas antiguas y se regeneran.
     *
     * @param onSaved Callback ejecutado cuando la actualización y la generación
     *   de tomas ya han terminado; recibe la ruta de la imagen resultante.
     */
    fun updateMedication(
        name: String,
        newPhotoUri: Uri? = null,
        currentImagePath: String? = null,
        dose: Double,
        unit: String,
        startDate: LocalDate,
        endDate: LocalDate? = null,
        scheduleRules: List<ScheduleRule>,
        times: List<LocalTime>,
        isChronic: Boolean,
        onSaved: (String?) -> Unit = {}
    ) {
        val trimmedName = name.trim()
        val normalizedUnit = unit.trim()

        launchSaving {
            val id = medicationId ?: return@launchSaving
            val currentMedication = runSafe {
                medicationRepository.getMedicationByIdOnce(id)
            }.getOrElse {
                Log.e("PillDebug", "No se pudo leer el medicamento $id", it)
                _errorMessageRes.value = R.string.medication_error_save
                return@launchSaving
            } ?: return@launchSaving

            val previousImagePath = currentImagePath ?: currentMedication.imageUrl
            val copiedNewPath = newPhotoUri?.let {
                imageStore.copyToInternalStorage(it, prefix = "medication")
            }
            val imagePath = copiedNewPath ?: previousImagePath

            val now = LocalDateTime.now()
            val futureIntakeIds = runSafe {
                intakeRepository.getFutureIntakesByMedicationId(id, now).map { it.id }
            }.getOrElse {
                Log.e("PillDebug", "No se pudieron leer las tomas futuras", it)
                imageStore.delete(copiedNewPath)
                _errorMessageRes.value = R.string.medication_error_save
                return@launchSaving
            }
            val intakeIds = runSafe {
                intakeRepository.getIntakeIdsByMedicationId(id)
            }.getOrElse {
                Log.e("PillDebug", "No se pudieron leer las tomas del medicamento", it)
                imageStore.delete(copiedNewPath)
                _errorMessageRes.value = R.string.medication_error_save
                return@launchSaving
            }

            val updatedMedication = currentMedication.copy(
                name = trimmedName,
                imageUrl = imagePath,
                dose = dose,
                unit = normalizedUnit,
                startDate = startDate,
                endDate = endDate,
                isChronic = isChronic,
                updatedAt = now
            )
            val newSchedules = buildSchedules(scheduleRules, times, medicationId = id)

            val saved = runSafe {
                medicationRepository.updateMedicationWithSchedules(
                    medication = updatedMedication,
                    schedules = newSchedules,
                    deleteFutureFrom = now
                )
            }.onFailure {
                Log.e("PillDebug", "No se pudo actualizar el medicamento", it)
            }.isSuccess

            if (!saved) {
                imageStore.delete(copiedNewPath)
                _errorMessageRes.value = R.string.medication_error_save
                return@launchSaving
            }

            if (copiedNewPath != null && previousImagePath != copiedNewPath) {
                imageStore.delete(previousImagePath)
            }
            reminderScheduler.cancelAlarms(futureIntakeIds)
            cancelNotifications(intakeIds)
            runSafe { reminderScheduler.generateWindow() }
                .onFailure {
                    Log.e("PillDebug", "No se pudieron regenerar las tomas al editar", it)
                }
            onSaved(imagePath)
        }
    }

    /**
     * Archiva el medicamento y cancela sus alarmas futuras.
     *
     * No se borra el historial de tomas, la imagen ni la pauta, para poder
     * recuperar el medicamento y conservar sus estadísticas.
     *
     * @param medication Medicamento que se desea archivar.
     * @param onArchived Callback ejecutado cuando el archivado se completa.
     */
    fun archiveMedication(medication: Medication, onArchived: () -> Unit = {}) {
        launchSaving {
            val now = LocalDateTime.now()
            val futureIntakeIds = runSafe {
                intakeRepository.getFutureIntakesByMedicationId(medication.id, now).map { it.id }
            }.getOrElse {
                Log.e("PillDebug", "No se pudieron leer las tomas futuras al archivar", it)
                _errorMessageRes.value = R.string.medication_error_archive
                return@launchSaving
            }
            val intakeIds = runSafe {
                intakeRepository.getIntakeIdsByMedicationId(medication.id)
            }.getOrElse {
                Log.e("PillDebug", "No se pudieron leer las tomas al archivar", it)
                _errorMessageRes.value = R.string.medication_error_archive
                return@launchSaving
            }

            val archived = runSafe {
                medicationRepository.softDeleteMedication(
                    medicationId = medication.id,
                    deletedAt = now,
                    deleteFutureFrom = now
                )
            }.onFailure {
                Log.e("PillDebug", "No se pudo archivar el medicamento", it)
            }.isSuccess

            if (!archived) {
                _errorMessageRes.value = R.string.medication_error_archive
                return@launchSaving
            }

            reminderScheduler.cancelAlarms(futureIntakeIds)
            cancelNotifications(intakeIds)
            onArchived()
        }
    }

    /**
     * Desarchiva el medicamento y regenera su ventana de tomas.
     *
     * La pauta se conserva al archivar, así que tras limpiar `deletedAt` se
     * vuelven a generar las tomas y sus alarmas.
     *
     * @param medication Medicamento que se desea recuperar.
     * @param onRestored Callback ejecutado cuando el medicamento vuelve a estar activo.
     */
    fun restoreMedication(medication: Medication, onRestored: () -> Unit = {}) {
        launchSaving {
            val restored = runSafe {
                medicationRepository.unarchiveMedication(
                    medicationId = medication.id,
                    updatedAt = LocalDateTime.now()
                )
            }.onFailure {
                Log.e("PillDebug", "No se pudo desarchivar el medicamento", it)
            }.isSuccess

            if (!restored) {
                _errorMessageRes.value = R.string.medication_error_restore
                return@launchSaving
            }

            runSafe { reminderScheduler.generateWindow() }
                .onFailure {
                    Log.e("PillDebug", "No se pudieron regenerar las tomas al desarchivar", it)
                }
            onRestored()
        }
    }

    /**
     * Elimina definitivamente el medicamento y todo su historial.
     *
     * Primero guarda las tomas futuras para cancelar sus alarmas, después
     * borra el medicamento (Room elimina en cascada su pauta y sus tomas) y
     * finalmente borra la imagen asociada.
     *
     * @param medication Medicamento que se desea eliminar.
     * @param onDeleted Callback ejecutado cuando el borrado se completa.
     */
    fun deleteMedicationPermanently(medication: Medication, onDeleted: () -> Unit = {}) {
        launchSaving {
            val now = LocalDateTime.now()
            val futureIntakeIds = runSafe {
                intakeRepository.getFutureIntakesByMedicationId(medication.id, now).map { it.id }
            }.getOrElse {
                Log.e("PillDebug", "No se pudieron leer las tomas futuras al eliminar", it)
                _errorMessageRes.value = R.string.medication_error_delete
                return@launchSaving
            }
            val intakeIds = runSafe {
                intakeRepository.getIntakeIdsByMedicationId(medication.id)
            }.getOrElse {
                Log.e("PillDebug", "No se pudieron leer las tomas al eliminar", it)
                _errorMessageRes.value = R.string.medication_error_delete
                return@launchSaving
            }

            val deleted = runSafe {
                medicationRepository.deleteMedication(medication)
            }.onFailure {
                Log.e("PillDebug", "No se pudo eliminar el medicamento", it)
            }.isSuccess

            if (!deleted) {
                _errorMessageRes.value = R.string.medication_error_delete
                return@launchSaving
            }

            imageStore.delete(medication.imageUrl)
            reminderScheduler.cancelAlarms(futureIntakeIds)
            cancelNotifications(intakeIds)
            onDeleted()
        }
    }

    /**
     * Cancela las notificaciones sin impedir que termine la operación principal.
     *
     * Las notificaciones son un efecto accesorio: si el gestor del sistema
     * falla, el medicamento ya se ha guardado y la UI debe continuar.
     */
    private suspend fun cancelNotifications(intakeIds: List<Int>) {
        runSafe { intakeNotifications.cancelAll(intakeIds) }
            .onFailure { error ->
                Log.w("PillDebug", "No se pudieron cancelar las notificaciones", error)
            }
    }

    private inline fun launchSaving(crossinline block: suspend () -> Unit) {
        if (!_isSaving.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                block()
            } finally {
                _isSaving.value = false
            }
        }
    }

    private suspend inline fun <T> runSafe(block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    private fun buildSchedules(
        scheduleRules: List<ScheduleRule>,
        times: List<LocalTime>,
        medicationId: Int
    ): List<Schedule> = scheduleRules.flatMap { rule ->
        times.map { time ->
            Schedule(
                medicationId = medicationId,
                rule = rule,
                time = time
            )
        }
    }
}
