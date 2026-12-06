package com.andres.pillremind.ui.screens.medication

import android.net.Uri
import android.util.Log
import com.andres.pillremind.data.local.session.SessionManager
import com.andres.pillremind.data.utils.ImageStore
import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.domain.model.Medication
import com.andres.pillremind.domain.model.Schedule
import com.andres.pillremind.domain.model.ScheduleRule
import com.andres.pillremind.domain.repository.IntakeRepository
import com.andres.pillremind.domain.repository.MedicationRepository
import com.andres.pillremind.domain.repository.ScheduleRepository
import com.andres.pillremind.notifications.IntakeNotifications
import com.andres.pillremind.notifications.ReminderScheduler
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.firstOrNull

/**
 * Datos del formulario de medicamento que se persisten.
 */
data class MedicationFormInput(
    val name: String,
    val photoUri: Uri? = null,
    val currentImagePath: String? = null,
    val dose: Double,
    val unit: DoseUnit,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val scheduleRules: List<ScheduleRule>,
    val times: List<LocalTime>,
    val isChronic: Boolean
) {
    val trimmedName: String get() = name.trim()
    val normalizedUnit: DoseUnit get() = unit
}

/**
 * Resultado de una operación de persistencia de medicamento.
 */
sealed interface PersistenceResult {
    data object Success : PersistenceResult
    data class SavedImage(val imagePath: String?) : PersistenceResult
    data class Failure(val error: Throwable) : PersistenceResult
}

/**
 * Orquesta las operaciones de escritura sobre medicamentos: alta, edición,
 * archivado, restauración y borrado definitivo, incluyendo la gestión de la
 * imagen local, la cancelación de alarmas y notificaciones, y la regeneración
 * de la ventana de tomas.
 *
 * No conoce el estado de la UI; devuelve [PersistenceResult] para que el
 * ViewModel actualice sus flows.
 */
class MedicationPersistenceCoordinator @Inject constructor(
    private val medicationRepository: MedicationRepository,
    private val scheduleRepository: ScheduleRepository,
    private val reminderScheduler: ReminderScheduler,
    private val intakeRepository: IntakeRepository,
    private val intakeNotifications: IntakeNotifications,
    private val sessionManager: SessionManager,
    private val imageStore: ImageStore,
) {

    /**
     * Crea un nuevo medicamento con sus horarios y programa las alarmas.
     */
    suspend fun create(input: MedicationFormInput): PersistenceResult {
        val activeProfileId = sessionManager.activeProfileId.firstOrNull()
            ?: return PersistenceResult.Failure(IllegalStateException("No active profile"))

        val imagePath = input.photoUri?.let {
            imageStore.copyToInternalStorage(it, prefix = "medication")
        }
        val medication = Medication(
            name = input.trimmedName,
            profileId = activeProfileId,
            imageUrl = imagePath,
            dose = input.dose,
            unit = input.normalizedUnit,
            startDate = input.startDate,
            endDate = input.endDate,
            isChronic = input.isChronic
        )
        val newSchedules = buildSchedules(input.scheduleRules, input.times, medicationId = 0)

        val saved = runSafe {
            medicationRepository.insertMedicationWithSchedules(medication, newSchedules)
        }.onFailure {
            Log.e(TAG, "No se pudo guardar el medicamento", it)
        }.isSuccess

        if (!saved) {
            imageStore.delete(imagePath)
            return PersistenceResult.Failure(RuntimeException("Save failed"))
        }

        runSafe { reminderScheduler.generateWindow() }
            .onFailure { Log.e(TAG, "No se pudieron generar las tomas al crear", it) }
        return PersistenceResult.Success
    }

    /**
     * Actualiza un medicamento existente y reemplaza sus horarios.
     *
     * Devuelve la ruta de la imagen resultante en [PersistenceResult.SavedImage].
     */
    suspend fun update(medicationId: Int, input: MedicationFormInput): PersistenceResult {
        val currentMedication = runSafe {
            medicationRepository.getMedicationByIdOnce(medicationId)
        }.getOrElse {
            Log.e(TAG, "No se pudo leer el medicamento $medicationId", it)
            return PersistenceResult.Failure(it)
        } ?: return PersistenceResult.Failure(IllegalStateException("Medication not found"))

        val previousImagePath = input.currentImagePath ?: currentMedication.imageUrl
        val copiedNewPath = input.photoUri?.let {
            imageStore.copyToInternalStorage(it, prefix = "medication")
        }
        val imagePath = copiedNewPath ?: previousImagePath

        val now = LocalDateTime.now()
        val futureIntakeIds = runSafe {
            intakeRepository.getFutureIntakesByMedicationId(medicationId, now).map { it.id }
        }.getOrElse {
            Log.e(TAG, "No se pudieron leer las tomas futuras", it)
            imageStore.delete(copiedNewPath)
            return PersistenceResult.Failure(it)
        }
        val intakeIds = runSafe {
            intakeRepository.getIntakeIdsByMedicationId(medicationId)
        }.getOrElse {
            Log.e(TAG, "No se pudieron leer las tomas del medicamento", it)
            imageStore.delete(copiedNewPath)
            return PersistenceResult.Failure(it)
        }

        val updatedMedication = currentMedication.copy(
            name = input.trimmedName,
            imageUrl = imagePath,
            dose = input.dose,
            unit = input.normalizedUnit,
            startDate = input.startDate,
            endDate = input.endDate,
            isChronic = input.isChronic,
            updatedAt = now
        )
        val newSchedules = buildSchedules(input.scheduleRules, input.times, medicationId)

        val saved = runSafe {
            medicationRepository.updateMedicationWithSchedules(
                medication = updatedMedication,
                schedules = newSchedules,
                deleteFutureFrom = now
            )
        }.onFailure {
            Log.e(TAG, "No se pudo actualizar el medicamento", it)
        }.isSuccess

        if (!saved) {
            imageStore.delete(copiedNewPath)
            return PersistenceResult.Failure(RuntimeException("Update failed"))
        }

        if (copiedNewPath != null && previousImagePath != copiedNewPath) {
            imageStore.delete(previousImagePath)
        }
        reminderScheduler.cancelAlarms(futureIntakeIds)
        cancelNotifications(intakeIds)
        runSafe { reminderScheduler.generateWindow() }
            .onFailure { Log.e(TAG, "No se pudieron regenerar las tomas al editar", it) }
        return PersistenceResult.SavedImage(imagePath)
    }

    /**
     * Archiva el medicamento y cancela sus alarmas futuras.
     */
    suspend fun archive(medication: Medication): PersistenceResult {
        val now = LocalDateTime.now()
        val futureIntakeIds = collectFutureIntakeIds(medication.id, now)
            ?: return PersistenceResult.Failure(RuntimeException("Future intakes failed"))
        val intakeIds = collectIntakeIds(medication.id)
            ?: return PersistenceResult.Failure(RuntimeException("Intakes failed"))

        val archived = runSafe {
            medicationRepository.softDeleteMedication(
                medicationId = medication.id,
                deletedAt = now,
                deleteFutureFrom = now
            )
        }.onFailure {
            Log.e(TAG, "No se pudo archivar el medicamento", it)
        }.isSuccess

        if (!archived) return PersistenceResult.Failure(RuntimeException("Archive failed"))

        reminderScheduler.cancelAlarms(futureIntakeIds)
        cancelNotifications(intakeIds)
        return PersistenceResult.Success
    }

    /**
     * Desarchiva el medicamento y regenera su ventana de tomas.
     */
    suspend fun restore(medication: Medication): PersistenceResult {
        val restored = runSafe {
            medicationRepository.unarchiveMedication(
                medicationId = medication.id,
                updatedAt = LocalDateTime.now()
            )
        }.onFailure {
            Log.e(TAG, "No se pudo desarchivar el medicamento", it)
        }.isSuccess

        if (!restored) return PersistenceResult.Failure(RuntimeException("Restore failed"))

        runSafe { reminderScheduler.generateWindow() }
            .onFailure { Log.e(TAG, "No se pudieron regenerar las tomas al desarchivar", it) }
        return PersistenceResult.Success
    }

    /**
     * Elimina definitivamente el medicamento y todo su historial.
     */
    suspend fun deletePermanently(medication: Medication): PersistenceResult {
        val now = LocalDateTime.now()
        val futureIntakeIds = collectFutureIntakeIds(medication.id, now)
            ?: return PersistenceResult.Failure(RuntimeException("Future intakes failed"))
        val intakeIds = collectIntakeIds(medication.id)
            ?: return PersistenceResult.Failure(RuntimeException("Intakes failed"))

        val deleted = runSafe {
            medicationRepository.deleteMedication(medication)
        }.onFailure {
            Log.e(TAG, "No se pudo eliminar el medicamento", it)
        }.isSuccess

        if (!deleted) return PersistenceResult.Failure(RuntimeException("Delete failed"))

        imageStore.delete(medication.imageUrl)
        reminderScheduler.cancelAlarms(futureIntakeIds)
        cancelNotifications(intakeIds)
        return PersistenceResult.Success
    }

    private suspend fun collectFutureIntakeIds(medicationId: Int, now: LocalDateTime): List<Int>? =
        runSafe {
            intakeRepository.getFutureIntakesByMedicationId(medicationId, now).map { it.id }
        }.onFailure {
            Log.e(TAG, "No se pudieron leer las tomas futuras", it)
        }.getOrNull()

    private suspend fun collectIntakeIds(medicationId: Int): List<Int>? =
        runSafe {
            intakeRepository.getIntakeIdsByMedicationId(medicationId)
        }.onFailure {
            Log.e(TAG, "No se pudieron leer las tomas", it)
        }.getOrNull()

    /**
     * Cancela las notificaciones sin impedir que termine la operación principal.
     */
    private suspend fun cancelNotifications(intakeIds: List<Int>) {
        runSafe { intakeNotifications.cancelAll(intakeIds) }
            .onFailure { error -> Log.w(TAG, "No se pudieron cancelar las notificaciones", error) }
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

    private companion object {
        const val TAG = "PillDebug"
    }
}
