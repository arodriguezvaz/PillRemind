package com.andres.pillremind.ui.screens.importer

import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.domain.model.ImportedMedication
import com.andres.pillremind.domain.model.Medication
import com.andres.pillremind.domain.model.MedicationImportStatus
import com.andres.pillremind.domain.model.MedicationWithSchedules
import com.andres.pillremind.domain.model.Schedule
import com.andres.pillremind.domain.model.ScheduleRule
import com.andres.pillremind.domain.parsing.MedicationNameKey
import com.andres.pillremind.ui.screens.medication.parseDoseInput
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Concilia los medicamentos importados desde un PDF con los existentes en el perfil,
 * valida las entradas y construye las entidades listas para guardar.
 */
internal object MedicationImportReconciler {

    /**
     * Construye las filas de revisión y resuelve duplicados.
     */
    fun buildItems(
        imported: List<ImportedMedication>,
        existing: List<Medication>
    ): List<MedicationImportItemUi> {
        val seenInPdf = mutableSetOf<String>()

        return imported.mapIndexed { index, medication ->
            val existingMatch = findExistingMatch(medication.name, existing)

            val (brand, strength) = MedicationNameKey.brandAndStrength(medication.name)
            val pdfKey = "$brand|${strength.orEmpty()}"
            val duplicateInPdf = !seenInPdf.add(pdfKey)

            val valid = isValidEntry(
                name = medication.name,
                doseText = medication.doseText,
                unit = medication.unit,
                scheduleRules = medication.scheduleRules,
                times = medication.times
            )
            val status = when {
                existingMatch != null -> MedicationImportStatus.EXISTING
                duplicateInPdf -> MedicationImportStatus.EXISTING
                !valid -> MedicationImportStatus.INCOMPLETE
                else -> MedicationImportStatus.NEW
            }

            MedicationImportItemUi(
                key = "import-$index",
                name = medication.name,
                doseText = medication.doseText,
                unit = medication.unit,
                scheduleRules = medication.scheduleRules.ifEmpty {
                    listOf(ScheduleRule.EveryNDays(medication.everyNDays.coerceIn(1, 365)))
                },
                times = medication.times,
                isChronic = medication.isChronic,
                status = status,
                selected = status == MedicationImportStatus.NEW,
                existingName = existingMatch?.name,
                existingMedicationId = existingMatch?.id,
                existingArchived = existingMatch?.deletedAt != null,
                duplicateInPdf = duplicateInPdf && existingMatch == null,
                warnings = medication.warnings
            )
        }
    }

    /**
     * Recalcula el estado de una fila tras editar sus campos en la hoja de revisión.
     */
    fun reconcileEditedItem(
        item: MedicationImportItemUi,
        name: String,
        doseText: String,
        unit: DoseUnit,
        scheduleRules: List<ScheduleRule>,
        times: List<LocalTime>,
        isChronic: Boolean,
        existing: List<Medication>
    ): MedicationImportItemUi {
        val normalizedName = name.trim()
        val dose = doseText.trim()
        val normalizedUnit = unit
        val existingMatch = findExistingMatch(normalizedName, existing)
        val valid = isValidEntry(
            name = normalizedName,
            doseText = dose,
            unit = normalizedUnit,
            scheduleRules = scheduleRules,
            times = times
        )
        val status = when {
            item.forced && valid -> MedicationImportStatus.NEW
            item.forced -> MedicationImportStatus.INCOMPLETE
            existingMatch != null -> MedicationImportStatus.EXISTING
            !valid -> MedicationImportStatus.INCOMPLETE
            else -> MedicationImportStatus.NEW
        }
        val effectiveExisting = if (item.forced) null else existingMatch

        return item.copy(
            name = normalizedName,
            doseText = dose,
            unit = normalizedUnit,
            scheduleRules = scheduleRules,
            times = times,
            isChronic = isChronic,
            status = status,
            selected = status == MedicationImportStatus.NEW &&
                (item.forced || item.selected ||
                    item.status == MedicationImportStatus.INCOMPLETE),
            existingName = effectiveExisting?.name,
            existingMedicationId = effectiveExisting?.id,
            existingArchived = effectiveExisting?.deletedAt != null,
            duplicateInPdf = false,
            forced = item.forced
        )
    }

    fun isValidEntry(
        name: String,
        doseText: String,
        unit: DoseUnit,
        scheduleRules: List<ScheduleRule>,
        times: List<LocalTime>
    ): Boolean = name.isNotBlank() &&
        parseDoseInput(doseText) != null &&
        unit.code.isNotBlank() &&
        scheduleRules.isNotEmpty() &&
        times.isNotEmpty()

    fun findExistingMatch(
        name: String,
        existing: List<Medication>
    ): Medication? {
        if (name.isBlank()) return null
        return existing.firstOrNull {
            it.deletedAt == null && MedicationNameKey.matches(it.name, name)
        } ?: existing.firstOrNull {
            MedicationNameKey.matches(it.name, name)
        }
    }

    /**
     * Construye los paquetes de medicamento y horarios listos para insertar en Room.
     */
    fun buildMedicationsWithSchedules(
        selected: List<MedicationImportItemUi>,
        profileId: Int,
        startDate: LocalDate,
        now: LocalDateTime = LocalDateTime.now()
    ): List<MedicationWithSchedules> = selected.mapNotNull { item ->
        val dose = parseDoseInput(item.doseText) ?: return@mapNotNull null

        MedicationWithSchedules(
            medication = Medication(
                profileId = profileId,
                name = item.name.trim(),
                dose = dose,
                unit = item.unit,
                isChronic = item.isChronic,
                startDate = startDate,
                endDate = null,
                createdAt = now,
                updatedAt = now
            ),
            schedules = item.scheduleRules.flatMap { rule ->
                item.times.map { time ->
                    Schedule(
                        medicationId = 0,
                        rule = rule,
                        time = time
                    )
                }
            }
        )
    }
}
