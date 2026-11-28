package com.andres.pillremind.ui.screens.importer

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import com.andres.pillremind.R
import com.andres.pillremind.ui.components.AppDatePickerField
import com.andres.pillremind.ui.components.AppFormActions
import com.andres.pillremind.ui.components.AppFormField
import com.andres.pillremind.ui.components.AppFormSection
import com.andres.pillremind.ui.components.AppNoticeBlock
import com.andres.pillremind.ui.components.AppScrollWithFooter
import java.time.LocalDate


/**
 * Pantalla de revisión de los medicamentos detectados.
 */
@Composable
internal fun ImportReviewContent(
    state: MedicationImportUiState,
    onStartDateChange: (LocalDate) -> Unit,
    onToggleItem: (String, Boolean) -> Unit,
    onEditItem: (MedicationImportItemUi) -> Unit,
    onDuplicateCheck: (MedicationImportItemUi) -> Unit,
    onOpenMedication: (Int, Boolean) -> Unit,
    onSave: () -> Unit
) {
    val selectedCount = state.selectedCount

    AppScrollWithFooter(
        modifier = Modifier.fillMaxSize(),
        footer = {
            AppFormActions(
                primaryText = if (selectedCount == 0) {
                    stringResource(R.string.medication_import_save_none)
                } else {
                    pluralStringResource(
                        R.plurals.medication_import_save,
                        selectedCount,
                        selectedCount
                    )
                },
                onPrimaryClick = onSave,
                primaryEnabled = selectedCount > 0 && !state.isSaving,
                supportingText = if (selectedCount > 0) {
                    pluralStringResource(
                        R.plurals.medication_import_save_support,
                        selectedCount,
                        selectedCount
                    )
                } else {
                    stringResource(R.string.medication_import_save_support_none)
                }
            )
        }
    ) {
        state.errorRes?.let { messageRes ->
            AppNoticeBlock(
                icon = ImageVector.vectorResource(R.drawable.ic_warning),
                title = stringResource(R.string.medication_import_error_title),
                text = stringResource(messageRes)
            )
        }

        AppFormField(label = stringResource(R.string.fecha_inicio)) {
            AppDatePickerField(
                value = state.startDate,
                onDateSelected = onStartDateChange
            )
        }

        AppNoticeBlock(
            icon = ImageVector.vectorResource(R.drawable.ic_info),
            title = stringResource(R.string.medication_import_review_title),
            text = stringResource(R.string.medication_import_review_text)
        )

        AppFormSection(title = stringResource(R.string.medication_import_list_title)) {
            state.items.forEach { item ->
                ImportMedicationCard(
                    item = item,
                    onToggle = { onToggleItem(item.key, it) },
                    onEdit = { onEditItem(item) },
                    onDuplicateCheck = { onDuplicateCheck(item) },
                    onOpenMedication = {
                        item.existingMedicationId?.let { id ->
                            onOpenMedication(id, item.existingArchived)
                        }
                    }
                )
            }
        }
    }
}
