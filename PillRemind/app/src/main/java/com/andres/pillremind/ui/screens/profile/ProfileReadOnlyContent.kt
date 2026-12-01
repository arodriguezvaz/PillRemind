package com.andres.pillremind.ui.screens.profile

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.BloodType
import com.andres.pillremind.domain.model.Sex
import com.andres.pillremind.ui.components.AppDetailRow
import com.andres.pillremind.ui.components.AppFormActions
import com.andres.pillremind.ui.components.AppNavigationRow
import com.andres.pillremind.ui.components.AppNoticeBlock
import com.andres.pillremind.ui.components.AppPhotoPicker
import com.andres.pillremind.ui.components.AppReadOnlySection
import com.andres.pillremind.ui.components.AppScrollWithFooter
import com.andres.pillremind.ui.components.labelRes
import com.andres.pillremind.ui.theme.AppSpacing
import com.andres.pillremind.ui.theme.PillRemindTheme
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter

/**
 * Ficha de solo lectura de un perfil.
 *
 * Sustituye al formulario deshabilitado: cabecera con foto y datos básicos,
 * secciones planas sin cards y acciones al final del contenido.
 */
@Composable
internal fun ProfileViewContent(
    modifier: Modifier = Modifier,
    name: String,
    photoUri: Uri?,
    birthDate: LocalDate?,
    sex: Sex?,
    bloodType: BloodType?,
    allergies: String,
    medicalNotes: String,
    healthCardNumber: String,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onStatisticsClick: () -> Unit,
    onImportMedicationsClick: () -> Unit,
    onArchivedMedicationsClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onExportReportClick: () -> Unit,
    actionsEnabled: Boolean = true,
) {
    val datePattern = stringResource(R.string.common_date_pattern)
    val dateFormatter = remember(datePattern) { DateTimeFormatter.ofPattern(datePattern) }
    val birthDateValue = birthDate?.format(dateFormatter)
    val ageText = birthDate?.let { date ->
        val age = Period.between(date, LocalDate.now()).years.coerceAtLeast(0)
        pluralStringResource(R.plurals.profile_age, age, age)
    }
    val sexValue = sex?.let { stringResource(it.labelRes()) }
    val subtitle = listOfNotNull(ageText, sexValue).joinToString(" · ")

    val showAllergies = allergies.isNotBlank()
    val showNotes = medicalNotes.isNotBlank()

    AppScrollWithFooter(
        modifier = modifier,
        footer = {
            AppFormActions(
                primaryText = stringResource(R.string.editar),
                onPrimaryClick = onEditClick,
                primaryEnabled = actionsEnabled,
                secondaryIcon = ImageVector.vectorResource(R.drawable.ic_delete),
                secondaryContentDescription = stringResource(R.string.eliminar),
                secondaryContentColor = MaterialTheme.colorScheme.error,
                secondaryEnabled = actionsEnabled,
                onSecondaryClick = onDeleteClick,
            )
        },
    ) {
        ProfileHeader(
            name = name,
            photoUri = photoUri,
            subtitle = subtitle,
        )

        if (birthDateValue != null) {
            AppReadOnlySection(title = stringResource(R.string.profile_personal_data)) {
                AppDetailRow(
                    label = stringResource(R.string.profile_birth_date),
                    value = birthDateValue,
                    showDivider = false,
                )
            }
        }

        if (bloodType != null || showAllergies || showNotes) {
            AppReadOnlySection(title = stringResource(R.string.profile_medical_info)) {
                if (bloodType != null) {
                    AppDetailRow(
                        label = stringResource(R.string.profile_blood_type),
                        value = stringResource(bloodType.labelRes()),
                        showDivider = showAllergies || showNotes,
                    )
                }
                if (showAllergies) {
                    AppNoticeBlock(
                        icon = ImageVector.vectorResource(R.drawable.ic_warning),
                        title = stringResource(R.string.profile_allergies),
                        text = allergies,
                        modifier = Modifier.padding(
                            top = AppSpacing.sm,
                            bottom = if (showNotes) AppSpacing.sm else 0.dp,
                        ),
                    )
                }
                if (showNotes) {
                    AppDetailRow(
                        label = stringResource(R.string.profile_medical_notes),
                        value = medicalNotes,
                        stacked = true,
                        showDivider = false,
                    )
                }
            }
        }

        if (healthCardNumber.isNotBlank()) {
            AppReadOnlySection(title = stringResource(R.string.profile_admin_data)) {
                AppDetailRow(
                    label = stringResource(R.string.profile_health_card),
                    value = healthCardNumber,
                    showDivider = false,
                )
            }
        }

        AppReadOnlySection(title = stringResource(R.string.profile_medications_section)) {
            AppNavigationRow(
                icon = ImageVector.vectorResource(R.drawable.ic_upload),
                label = stringResource(R.string.profile_import_medications),
                description = stringResource(R.string.profile_import_medications_description),
                onClick = onImportMedicationsClick,
            )
            AppNavigationRow(
                icon = ImageVector.vectorResource(R.drawable.ic_archive),
                label = stringResource(R.string.profile_archived_medications),
                description = stringResource(R.string.profile_archived_medications_description),
                onClick = onArchivedMedicationsClick,
            )
        }

        AppReadOnlySection(title = stringResource(R.string.profile_tracking_section)) {
            AppNavigationRow(
                icon = ImageVector.vectorResource(R.drawable.ic_bar_chart),
                label = stringResource(R.string.profile_view_statistics),
                description = stringResource(R.string.profile_statistics_description),
                onClick = onStatisticsClick,
            )
            AppNavigationRow(
                icon = ImageVector.vectorResource(R.drawable.ic_history),
                label = stringResource(R.string.profile_view_history),
                description = stringResource(R.string.profile_history_description),
                onClick = onHistoryClick,
            )
            AppNavigationRow(
                icon = ImageVector.vectorResource(R.drawable.ic_download),
                label = stringResource(R.string.profile_export_report),
                description = stringResource(R.string.profile_export_report_description),
                onClick = onExportReportClick,
            )
        }
    }
}

/**
 * Cabecera de la ficha de un perfil.
 */
@Composable
internal fun ProfileHeader(
    name: String,
    photoUri: Uri?,
    subtitle: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppPhotoPicker(
            photoUri = photoUri,
            onPhotoSelected = {},
            enabled = false,
            placeholderIcon = ImageVector.vectorResource(R.drawable.ic_person),
        )
        Spacer(modifier = Modifier.width(AppSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(AppSpacing.xxs))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Ficha de perfil")
@Composable
private fun ProfileViewContentPreview() {
    PillRemindTheme {
        ProfileViewContent(
            name = "María Rodríguez",
            photoUri = null,
            birthDate = LocalDate.of(1958, 3, 12),
            sex = Sex.FEMALE,
            bloodType = BloodType.A_POSITIVE,
            allergies = "Penicilina y polen",
            medicalNotes = "Hipertensión en tratamiento. Revisión de tensión cada 6 meses.",
            healthCardNumber = "1234 5678 9012",
            onEditClick = {},
            onDeleteClick = {},
            onStatisticsClick = {},
            onImportMedicationsClick = {},
            onArchivedMedicationsClick = {},
            onHistoryClick = {},
            onExportReportClick = {},
        )
    }
}
