package com.andres.pillremind.ui.screens.importer

import android.util.Log
import com.andres.pillremind.domain.model.Medication
import com.andres.pillremind.domain.repository.MedicationRepository
import com.andres.pillremind.notifications.ReminderScheduler
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/**
 * Resultado de guardar los medicamentos seleccionados de una importación.
 */
sealed interface ImportSaveResult {
    data class Success(val count: Int) : ImportSaveResult
    data object Invalid : ImportSaveResult
    data object Empty : ImportSaveResult
    data object Failed : ImportSaveResult
    data object NoProfile : ImportSaveResult
}

/**
 * Valida y guarda en una sola transacción los medicamentos seleccionados
 * de la revisión de importación, y regenera la ventana de tomas.
 */
class ImportSaveCoordinator @Inject constructor(
    private val medicationRepository: MedicationRepository,
    private val reminderScheduler: ReminderScheduler
) {

    /**
     * Guarda los items seleccionados para el perfil indicado.
     */
    suspend fun save(
        selected: List<MedicationImportItemUi>,
        profileId: Int,
        startDate: LocalDate
    ): ImportSaveResult {
        val invalid = selected.any { item ->
            !MedicationImportReconciler.isValidEntry(
                name = item.name,
                doseText = item.doseText,
                unit = item.unit,
                scheduleRules = item.scheduleRules,
                times = item.times
            )
        }
        if (invalid) return ImportSaveResult.Invalid

        val bundles = MedicationImportReconciler.buildMedicationsWithSchedules(
            selected = selected,
            profileId = profileId,
            startDate = startDate
        )
        if (bundles.isEmpty()) return ImportSaveResult.Empty

        val saved = try {
            medicationRepository.insertMedicationsWithSchedules(bundles)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "No se pudieron importar los medicamentos", e)
            false
        }
        if (!saved) return ImportSaveResult.Failed

        try {
            reminderScheduler.generateWindow()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "No se pudieron generar las tomas importadas", e)
        }

        return ImportSaveResult.Success(bundles.size)
    }

    private companion object {
        const val TAG = "PillDebug"
    }
}
