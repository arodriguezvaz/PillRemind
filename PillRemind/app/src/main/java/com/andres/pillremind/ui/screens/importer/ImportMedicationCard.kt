package com.andres.pillremind.ui.screens.importer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.domain.model.MedicationImportStatus
import com.andres.pillremind.domain.model.MedicationImportWarning
import com.andres.pillremind.domain.model.Schedule
import com.andres.pillremind.domain.model.ScheduleRule
import com.andres.pillremind.ui.components.AppButton
import com.andres.pillremind.ui.components.AppDetailRow
import com.andres.pillremind.ui.components.AppNoticeBlock
import com.andres.pillremind.ui.components.ButtonSize
import com.andres.pillremind.ui.components.ButtonVariant
import com.andres.pillremind.ui.components.labelFor
import com.andres.pillremind.ui.screens.medication.ScheduleFormState
import com.andres.pillremind.ui.screens.medication.parseDoseInput
import com.andres.pillremind.ui.screens.medication.scheduleSummary
import com.andres.pillremind.ui.theme.AppElevation
import com.andres.pillremind.ui.theme.AppSpacing
import com.andres.pillremind.ui.theme.PillRemindTheme
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Card de un medicamento detectado.
 */
@Composable
internal fun ImportMedicationCard(
    item: MedicationImportItemUi,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDuplicateCheck: () -> Unit,
    onOpenMedication: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = AppElevation)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            MedicationCheckRow(
                item = item,
                onToggle = onToggle,
                onDuplicateCheck = onDuplicateCheck
            )

            val doseValue = if (item.doseText.isBlank()) {
                stringResource(R.string.medication_import_no_dose)
            } else {
                listOf(
                    item.doseText,
                    item.unit.labelFor(parseDoseInput(item.doseText) ?: 0.0)
                )
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
            }
            AppDetailRow(
                label = stringResource(R.string.dosis),
                value = doseValue
            )
            AppDetailRow(
                label = stringResource(R.string.medication_import_schedule_label),
                value = scheduleLabel(item)
            )
            AppDetailRow(
                label = stringResource(R.string.medication_import_treatment_label),
                value = if (item.isChronic) {
                    stringResource(R.string.medication_chronic_treatment)
                } else {
                    stringResource(R.string.medication_import_acute_treatment)
                },
                showDivider = false
            )

            if (item.status == MedicationImportStatus.EXISTING) {
                AppNoticeBlock(
                    icon = ImageVector.vectorResource(R.drawable.ic_info),
                    title = stringResource(R.string.medication_import_existing_title),
                    text = item.existingName?.let { name ->
                        stringResource(R.string.medication_import_existing_text, name)
                    } ?: stringResource(R.string.medication_import_existing_pdf_text)
                )
            }

            if (item.status == MedicationImportStatus.INCOMPLETE) {
                AppNoticeBlock(
                    icon = ImageVector.vectorResource(R.drawable.ic_warning),
                    title = stringResource(R.string.medication_import_incomplete_title),
                    text = stringResource(R.string.medication_import_incomplete_text)
                )
            }

            if (item.warnings.contains(MedicationImportWarning.INTERVAL_NOT_SUPPORTED)) {
                Text(
                    text = stringResource(R.string.medication_import_warning_interval),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (item.warnings.contains(MedicationImportWarning.UNKNOWN_UNIT)) {
                Text(
                    text = stringResource(R.string.medication_import_warning_unit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (item.warnings.contains(MedicationImportWarning.AS_NEEDED)) {
                Text(
                    text = stringResource(R.string.medication_import_warning_as_needed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (item.warnings.contains(MedicationImportWarning.UNEQUAL_DOSES)) {
                Text(
                    text = stringResource(R.string.medication_import_warning_unequal_doses),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (item.warnings.contains(MedicationImportWarning.ESTIMATED_TIME)) {
                Text(
                    text = stringResource(R.string.medication_import_warning_estimated_time),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when (item.status) {
                MedicationImportStatus.NEW -> {
                    AppButton(
                        text = stringResource(R.string.medication_import_edit),
                        onClick = onEdit,
                        variant = ButtonVariant.Tonal,
                        size = ButtonSize.Large
                    )
                }

                MedicationImportStatus.EXISTING -> {
                    if (item.existingMedicationId != null) {
                        AppButton(
                            text = stringResource(R.string.medication_import_view_existing),
                            onClick = onOpenMedication,
                            variant = ButtonVariant.Tonal,
                            size = ButtonSize.Large
                        )
                    }
                }

                MedicationImportStatus.INCOMPLETE -> {
                    AppButton(
                        text = stringResource(R.string.medication_import_complete),
                        onClick = onEdit,
                        variant = ButtonVariant.Tonal,
                        size = ButtonSize.Large
                    )
                }
            }
        }
    }
}

/**
 * Cabecera de la card con el checkbox y el estado.
 */
@Composable
private fun MedicationCheckRow(
    item: MedicationImportItemUi,
    onToggle: (Boolean) -> Unit,
    onDuplicateCheck: () -> Unit
) {
    val statusColor = when (item.status) {
        MedicationImportStatus.NEW -> MaterialTheme.colorScheme.onTertiaryContainer
        MedicationImportStatus.EXISTING,
        MedicationImportStatus.INCOMPLETE -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    val statusText = when (item.status) {
        MedicationImportStatus.NEW -> stringResource(R.string.medication_import_status_new)
        MedicationImportStatus.EXISTING -> stringResource(R.string.medication_import_status_existing)
        MedicationImportStatus.INCOMPLETE -> stringResource(R.string.medication_import_status_review)
    }

    val rowModifier = when (item.status) {
        MedicationImportStatus.NEW -> Modifier.toggleable(
            value = item.selected,
            role = Role.Checkbox,
            onValueChange = onToggle
        )

        MedicationImportStatus.EXISTING -> Modifier.toggleable(
            value = false,
            role = Role.Checkbox,
            onValueChange = { onDuplicateCheck() }
        )

        MedicationImportStatus.INCOMPLETE -> Modifier
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(rowModifier),
        verticalAlignment = Alignment.Top
    ) {
        Checkbox(
            checked = item.status == MedicationImportStatus.NEW && item.selected,
            onCheckedChange = null,
            enabled = item.status != MedicationImportStatus.INCOMPLETE
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = AppSpacing.sm)
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelLarge,
                color = statusColor
            )
        }
    }
}

/**
 * Texto de la pauta con las horas, usando el mismo resumen que la ficha.
 */
@Composable
private fun scheduleLabel(item: MedicationImportItemUi): String {
    if (item.scheduleRules.isEmpty() || item.times.isEmpty()) {
        return stringResource(R.string.medication_import_no_schedule)
    }

    val form = remember(item.scheduleRules, item.times) {
        ScheduleFormState().apply {
            loadFrom(
                item.scheduleRules.flatMap { rule ->
                    item.times.map { time ->
                        Schedule(medicationId = 0, rule = rule, time = time)
                    }
                }
            )
        }
    }
    val summary = scheduleSummary(form)
    val timePattern = stringResource(R.string.common_time_pattern)
    val formatter = remember(timePattern) { DateTimeFormatter.ofPattern(timePattern) }
    val timeText = item.times.joinToString(", ") { time -> time.format(formatter) }

    return "$summary · $timeText"
}

@Preview(showBackground = true, name = "Medicamento importado nuevo")
@Composable
private fun ImportMedicationCardPreview() {
    PillRemindTheme {
        ImportMedicationCard(
            item = MedicationImportItemUi(
                key = "preview",
                name = "RYALTRIS 25/600MCG/PULSACION",
                doseText = "2",
                unit = DoseUnit.Standard.PULSE,
                scheduleRules = listOf(ScheduleRule.EveryNDays(1)),
                times = listOf(LocalTime.of(9, 0)),
                isChronic = true,
                status = MedicationImportStatus.NEW,
                selected = true
            ),
            onToggle = {},
            onEdit = {},
            onDuplicateCheck = {},
            onOpenMedication = {}
        )
    }
}
