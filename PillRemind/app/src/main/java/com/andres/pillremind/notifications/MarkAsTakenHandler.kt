package com.andres.pillremind.notifications

import android.util.Log
import com.andres.pillremind.domain.repository.IntakeRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import java.time.LocalDateTime

/**
 * Marca una toma de medicación como realizada cuando el usuario pulsa la acción
 * "Tomar" desde la notificación.
 *
 * También elimina la notificación asociada una vez registrada la toma.
 *
 * @param intakeNotifications Cancela la notificación asociada a la toma.
 * @param intakeRepository Repositorio de tomas.
 */
class MarkAsTakenHandler @Inject constructor(
    private val intakeNotifications: IntakeNotifications,
    private val intakeRepository: IntakeRepository,
) {

    /**
     * Registra la toma indicada y cancela su notificación.
     *
     * Si la toma ya estaba registrada, no sobrescribe su marca temporal original
     * y únicamente cancela la notificación.
     *
     * @param intakeId Identificador de la toma marcada como realizada.
     */
    suspend fun handle(intakeId: Int) {
        if (intakeId <= 0) return

        try {
            val intake = intakeRepository.getIntakeById(intakeId)
            if (intake != null && intake.takenAt == null) {
                // Actualiza únicamente takenAt para no tocar los snapshots de la toma.
                intakeRepository.markTaken(intakeId, LocalDateTime.now())
            }

            // Elimina la notificación una vez procesada la acción.
            intakeNotifications.cancel(intakeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("PillDebug", "MarkAsTaken - Error", e)
        }
    }
}
