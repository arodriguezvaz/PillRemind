package com.andres.pillremind.ui.screens.medication

import android.net.Uri
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.ui.components.AppDetailRow
import com.andres.pillremind.ui.components.labelFor
import com.andres.pillremind.ui.components.AppFormActions
import com.andres.pillremind.ui.components.AppNavigationRow
import com.andres.pillremind.ui.components.AppNoticeBlock
import com.andres.pillremind.ui.components.AppPhotoPicker
import com.andres.pillremind.ui.components.AppReadOnlySection
import com.andres.pillremind.ui.components.AppScrollWithFooter
import com.andres.pillremind.ui.theme.AppSpacing
import com.andres.pillremind.ui.theme.PillRemindTheme
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Ficha de solo lectura de un medicamento archivado.
 *
 * Muestra el aviso de archivo, el tratamiento y, si se conserva, la pauta.
 * El pie permite desarchivar el medicamento o eliminarlo definitivamente.
 */
@Composable
internal fun MedicationArchivedContent(
    modifier: Modifier = Modifier,
    name: String,
    photoUri: Uri?,
    dose: String,
    unit: DoseUnit?,
    startDate: LocalDate?,
    endDate: LocalDate?,
    archivedAt: LocalDateTime?,
    periodicitySummary: String,
    times: List<LocalTime>,
    showSchedule: Boolean,
    onUnarchiveClick: () -> Unit,
    onDeletePermanentlyClick: () -> Unit,
    onStatisticsClick: () -> Unit,
    isSaving: Boolean = false,
) {
    val datePattern = stringResource(R.string.common_date_pattern)
    val dateFormatter = remember(datePattern) { DateTimeFormatter.ofPattern(datePattern) }
    val archivedDate = archivedAt?.format(dateFormatter)
    val doseValue = listOf(dose, unit?.labelFor(parseDoseInput(dose) ?: 0.0).orEmpty())
        .filter { it.isNotBlank() }
        .joinToString(" ")

    AppScrollWithFooter(
        modifier = modifier,
        footer = {
            AppFormActions(
                primaryText = stringResource(R.string.medication_unarchive),
                onPrimaryClick = onUnarchiveClick,
                primaryEnabled = !isSaving,
                primaryLoading = isSaving,
                secondaryIcon = ImageVector.vectorResource(R.drawable.ic_delete),
                secondaryContentDescription = stringResource(
                    R.string.medication_delete_permanently
                ),
                secondaryContentColor = MaterialTheme.colorScheme.error,
                secondaryEnabled = !isSaving,
                onSecondaryClick = onDeletePermanentlyClick,
            )
        },
    ) {
        MedicationHeader(
            name = name,
            photoUri = photoUri,
        )

        if (archivedDate != null) {
            AppNoticeBlock(
                icon = ImageVector.vectorResource(R.drawable.ic_archive),
                title = stringResource(R.string.medication_archived_title),
                text = stringResource(R.string.medication_archived_notice, archivedDate),
            )
        }

        AppReadOnlySection(title = stringResource(R.string.medication_treatment_section)) {
            AppDetailRow(
                label = stringResource(R.string.dosis),
                value = doseValue,
            )
            AppDetailRow(
                label = stringResource(R.string.fecha_inicio),
                value = startDate?.format(dateFormatter),
            )
            AppDetailRow(
                label = stringResource(R.string.fecha_fin),
                value = endDate?.format(dateFormatter)
                    ?: stringResource(R.string.medication_no_end_date),
                showDivider = false,
            )
        }

        if (showSchedule) {
            AppReadOnlySection(title = stringResource(R.string.medication_schedule_section)) {
                ScheduleReadOnly(
                    summary = periodicitySummary,
                    times = times,
                    nextIntake = null,
                )
            }
        }

        AppReadOnlySection(title = stringResource(R.string.medication_tracking_section)) {
            AppNavigationRow(
                icon = ImageVector.vectorResource(R.drawable.ic_bar_chart),
                label = stringResource(R.string.medication_view_statistics),
                description = stringResource(R.string.medication_statistics_description),
                onClick = onStatisticsClick,
            )
        }
    }
}

/**
 * Ficha de solo lectura de un medicamento.
 *
 * Sustituye al formulario deshabilitado: cabecera con foto y nombre, secciones
 * planas sin cards y acciones al final del contenido.
 */
@Composable
internal fun MedicationViewContent(
    modifier: Modifier = Modifier,
    name: String,
    photoUri: Uri?,
    dose: String,
    unit: DoseUnit?,
    startDate: LocalDate?,
    endDate: LocalDate?,
    periodicitySummary: String,
    times: List<LocalTime>,
    nextIntake: LocalDateTime?,
    onEditClick: () -> Unit,
    onArchiveClick: () -> Unit,
    onStatisticsClick: () -> Unit,
    onHistoryClick: () -> Unit,
    actionsEnabled: Boolean = true,
) {
    val datePattern = stringResource(R.string.common_date_pattern)
    val dateFormatter = remember(datePattern) { DateTimeFormatter.ofPattern(datePattern) }
    val doseValue = listOf(dose, unit?.labelFor(parseDoseInput(dose) ?: 0.0).orEmpty())
        .filter { it.isNotBlank() }
        .joinToString(" ")
    val hasInvalidData = parseDoseInput(dose) == null ||
        !isDateRangeValid(startDate, endDate)

    AppScrollWithFooter(
        modifier = modifier,
        footer = {
            AppFormActions(
                primaryText = stringResource(R.string.editar),
                onPrimaryClick = onEditClick,
                primaryEnabled = actionsEnabled,
                secondaryIcon = ImageVector.vectorResource(R.drawable.ic_archive),
                secondaryContentDescription = stringResource(R.string.medication_archive),
                secondaryEnabled = actionsEnabled,
                onSecondaryClick = onArchiveClick,
            )
        },
    ) {
        MedicationHeader(
            name = name,
            photoUri = photoUri,
        )

        if (hasInvalidData) {
            AppNoticeBlock(
                icon = ImageVector.vectorResource(R.drawable.ic_warning),
                title = stringResource(R.string.medication_invalid_data_title),
                text = stringResource(R.string.medication_invalid_data_message),
            )
        }

        AppReadOnlySection(title = stringResource(R.string.medication_treatment_section)) {
            AppDetailRow(
                label = stringResource(R.string.dosis),
                value = doseValue,
            )
            AppDetailRow(
                label = stringResource(R.string.fecha_inicio),
                value = startDate?.format(dateFormatter),
            )
            AppDetailRow(
                label = stringResource(R.string.fecha_fin),
                value = endDate?.format(dateFormatter)
                    ?: stringResource(R.string.medication_no_end_date),
                showDivider = false,
            )
        }

        AppReadOnlySection(title = stringResource(R.string.medication_schedule_section)) {
            ScheduleReadOnly(
                summary = periodicitySummary,
                times = times,
                nextIntake = nextIntake,
            )
        }

        AppReadOnlySection(title = stringResource(R.string.medication_tracking_section)) {
            AppNavigationRow(
                icon = ImageVector.vectorResource(R.drawable.ic_bar_chart),
                label = stringResource(R.string.medication_view_statistics),
                description = stringResource(R.string.medication_statistics_description),
                onClick = onStatisticsClick,
            )
            AppNavigationRow(
                icon = ImageVector.vectorResource(R.drawable.ic_history),
                label = stringResource(R.string.medication_view_history),
                description = stringResource(R.string.medication_history_description),
                onClick = onHistoryClick,
            )
        }
    }
}

/**
 * Cabecera de la ficha de un medicamento.
 */
@Composable
internal fun MedicationHeader(
    name: String,
    photoUri: Uri?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppPhotoPicker(
            photoUri = photoUri,
            onPhotoSelected = {},
            enabled = false,
            placeholderIcon = ImageVector.vectorResource(R.drawable.ic_medication),
            photoDescriptionRes = R.string.photo_medication,
        )
        Spacer(modifier = Modifier.width(AppSpacing.md))
        Text(
            text = name,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Preview(showBackground = true, name = "Ficha de medicamento")
@Composable
private fun MedicationViewContentPreview() {
    PillRemindTheme {
        MedicationViewContent(
            name = "Enalapril",
            photoUri = null,
            dose = "10",
            unit = DoseUnit.Standard.MG,
            startDate = LocalDate.of(2026, 3, 12),
            endDate = null,
            periodicitySummary = "Todos los días",
            times = listOf(LocalTime.of(9, 0), LocalTime.of(21, 0)),
            nextIntake = LocalDateTime.of(2026, 3, 12, 21, 0),
            onEditClick = {},
            onArchiveClick = {},
            onStatisticsClick = {},
            onHistoryClick = {},
        )
    }
}

@Preview(showBackground = true, name = "Ficha de medicamento archivado")
@Composable
private fun MedicationArchivedContentPreview() {
    PillRemindTheme {
        MedicationArchivedContent(
            name = "Enalapril",
            photoUri = null,
            dose = "10",
            unit = DoseUnit.Standard.MG,
            startDate = LocalDate.of(2026, 3, 12),
            endDate = null,
            archivedAt = LocalDateTime.of(2026, 11, 2, 18, 30),
            periodicitySummary = "Todos los días",
            times = listOf(LocalTime.of(9, 0), LocalTime.of(21, 0)),
            showSchedule = true,
            onUnarchiveClick = {},
            onDeletePermanentlyClick = {},
            onStatisticsClick = {},
        )
    }
}
