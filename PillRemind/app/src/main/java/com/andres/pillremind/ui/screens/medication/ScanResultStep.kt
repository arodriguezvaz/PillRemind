package com.andres.pillremind.ui.screens.medication

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.domain.model.MedicationDraft
import com.andres.pillremind.ui.components.AppButton
import com.andres.pillremind.ui.components.DoseUnitDropdownField
import com.andres.pillremind.ui.components.DoseUnitSaver
import com.andres.pillremind.ui.components.doseUnitOptions
import com.andres.pillremind.ui.components.isUsable
import com.andres.pillremind.ui.components.labelText
import com.andres.pillremind.ui.components.AppFormField
import com.andres.pillremind.ui.components.AppFormSection
import com.andres.pillremind.ui.components.AppScrollWithFooter
import com.andres.pillremind.ui.components.AppTextField
import com.andres.pillremind.ui.components.ButtonSize
import com.andres.pillremind.ui.components.ButtonVariant
import com.andres.pillremind.ui.theme.AppSpacing

/**
 * Paso de revisión del borrador obtenido tras el escaneo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScanResultContent(
    state: ScanUiState,
    onApply: (MedicationDraft, Uri?) -> Unit,
    onWriteCn: () -> Unit,
    onBackToPhotos: () -> Unit,
    onDismiss: () -> Unit
) {
    if (state.notice == ScanNotice.NOTHING) {
        ScanNothingContent(
            onBackToPhotos = onBackToPhotos,
            onWriteCn = onWriteCn,
            onDismiss = onDismiss
        )
        return
    }

    val draft = state.draft
    val unitOptions = doseUnitOptions(draft?.unit)
    val doseChipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
    )
    var name by rememberSaveable(draft) { mutableStateOf(draft?.name.orEmpty()) }
    var dose by rememberSaveable(draft) { mutableStateOf(draft?.doseText.orEmpty()) }
    var unit by rememberSaveable(draft, stateSaver = DoseUnitSaver) {
        mutableStateOf(draft?.unit)
    }
    var useBoxPhoto by rememberSaveable(state.boxPhotoUri) {
        mutableStateOf(state.boxPhotoUri != null)
    }

    val parsedDose = parseDoseInput(dose)
    val doseInvalid = dose.isNotBlank() && parsedDose == null
    val canApply = name.isNotBlank() &&
        parsedDose != null &&
        unit.isUsable() &&
        unit in unitOptions

    AppScrollWithFooter(
        modifier = Modifier.fillMaxSize(),
        footer = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                AppButton(
                    text = stringResource(R.string.scan_use_data),
                    onClick = {
                        onApply(
                            (draft ?: MedicationDraft()).copy(
                                name = name,
                                doseText = dose,
                                unit = unit
                            ),
                            if (useBoxPhoto) state.boxPhotoUri else null
                        )
                    },
                    size = ButtonSize.Large,
                    enabled = canApply
                )
                if (!canApply) {
                    Text(
                        text = stringResource(R.string.scan_result_incomplete),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AppButton(
                    text = stringResource(R.string.scan_back_to_photos),
                    onClick = onBackToPhotos,
                    size = ButtonSize.Large,
                    variant = ButtonVariant.Tonal
                )
            }
        }
    ) {
        AppFormSection(
            title = stringResource(R.string.medication_data_section),
            contentSpacing = 0.dp
        ) {
            AppFormField(label = stringResource(R.string.nombre)) {
                AppTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = stringResource(R.string.medication_name_placeholder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = AppSpacing.md)
                )
            }
            val nameCandidates = draft?.nameCandidates.orEmpty()
            if (draft?.nameConfident == false) {
                if (nameCandidates.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.scan_result_name_candidates),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                        modifier = Modifier.padding(bottom = AppSpacing.md)
                    ) {
                        nameCandidates.take(3).forEach { candidate ->
                            FilterChip(
                                selected = name.equals(candidate, ignoreCase = true),
                                onClick = { name = candidate },
                                label = { Text(candidate) },
                                colors = doseChipColors
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.scan_result_name_missing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = AppSpacing.md)
                    )
                }
            }
            AdaptiveFieldPair(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = AppSpacing.md),
                first = { fieldModifier ->
                    AppFormField(
                        label = stringResource(R.string.dosis),
                        modifier = fieldModifier
                    ) {
                        AppTextField(
                            value = dose,
                            onValueChange = { dose = it },
                            placeholder = stringResource(R.string.medication_dose_placeholder),
                            keyboardType = KeyboardType.Decimal
                        )
                    }
                },
                second = { fieldModifier ->
                    AppFormField(
                        label = stringResource(R.string.unidad),
                        modifier = fieldModifier
                    ) {
                        DoseUnitDropdownField(
                            value = unit,
                            options = unitOptions,
                            onOptionSelected = { unit = it },
                            placeholder = stringResource(R.string.medication_select_placeholder)
                        )
                    }
                }
            )
            if (doseInvalid) {
                Text(
                    text = stringResource(R.string.medication_dose_invalid),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = AppSpacing.md)
                )
            }
        }

        val draftDetails = draft
        if (draftDetails?.presentation != null) {
            Text(
                text = stringResource(R.string.scan_result_presentation, draftDetails.presentation),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (draftDetails?.strengthText != null) {
            Text(
                text = stringResource(R.string.scan_result_strength, draftDetails.strengthText),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val intakeDose = draft?.intakeDoseText
        val intakeUnit = draft?.intakeUnit
        val strengthDose = draft?.strengthDoseText
        val strengthUnit = draft?.strengthUnit
        val showStrengthChip = draft?.strengthText?.contains('/') != true &&
            strengthUnit != DoseUnit.Standard.PERCENT && strengthUnit != DoseUnit.Standard.ML
        val hasIntakeChip = intakeDose != null && intakeUnit != null
        val hasStrengthChip = strengthDose != null && strengthUnit != null && showStrengthChip
        if (hasIntakeChip || hasStrengthChip) {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text(
                    text = stringResource(R.string.scan_result_choose_dose),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                ) {
                    if (intakeDose != null && intakeUnit != null) {
                        FilterChip(
                            selected = dose == intakeDose && unit == intakeUnit,
                            onClick = {
                                dose = intakeDose
                                unit = intakeUnit
                            },
                            label = {
                                Text(
                                    stringResource(
                                        R.string.scan_cn_dose_intake,
                                        intakeDose,
                                        intakeUnit.labelText()
                                    )
                                )
                            },
                            colors = doseChipColors
                        )
                    }
                    if (strengthDose != null && strengthUnit != null && showStrengthChip) {
                        FilterChip(
                            selected = dose == strengthDose && unit == strengthUnit,
                            onClick = {
                                dose = strengthDose
                                unit = strengthUnit
                            },
                            label = {
                                Text(
                                    stringResource(
                                        R.string.scan_cn_dose_strength,
                                        strengthDose,
                                        strengthUnit.labelText()
                                    )
                                )
                            },
                            colors = doseChipColors
                        )
                    }
                }
            }
        }

        if (draft?.presentation != null && dose.isBlank() && unit == null) {
            Text(
                text = stringResource(R.string.scan_result_no_dose),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = AppSpacing.md)
            )
        }

        if (state.boxPhotoUri != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = useBoxPhoto,
                        role = Role.Checkbox,
                        onValueChange = { useBoxPhoto = it }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = useBoxPhoto,
                    onCheckedChange = null
                )
                Text(
                    text = stringResource(R.string.scan_use_box_photo),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        ScanNoticeCard(
            notice = state.notice,
            draft = draft
        )
    }
}

@Composable
private fun ScanNothingContent(
    onBackToPhotos: () -> Unit,
    onWriteCn: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
    ) {
        Spacer(modifier = Modifier.height(AppSpacing.xl))
        ScanNoticeCard(
            notice = ScanNotice.NOTHING,
            draft = null
        )
        Spacer(modifier = Modifier.height(AppSpacing.md))
        AppButton(
            text = stringResource(R.string.scan_back_to_photos),
            onClick = onBackToPhotos,
            size = ButtonSize.Large
        )
        AppButton(
            text = stringResource(R.string.scan_write_cn),
            onClick = onWriteCn,
            size = ButtonSize.Large,
            variant = ButtonVariant.Tonal
        )
        AppButton(
            text = stringResource(R.string.scan_fill_manual),
            onClick = onDismiss,
            size = ButtonSize.Large,
            variant = ButtonVariant.Ghost
        )
    }
}
