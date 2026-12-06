package com.andres.pillremind.ui.screens.importer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.input.KeyboardType
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.domain.model.Schedule
import com.andres.pillremind.domain.model.ScheduleRule
import com.andres.pillremind.ui.components.AppButton
import com.andres.pillremind.ui.components.DoseUnitDropdownField
import com.andres.pillremind.ui.components.DoseUnitRequiredSaver
import com.andres.pillremind.ui.components.doseUnitOptions
import com.andres.pillremind.ui.components.isUsable
import com.andres.pillremind.ui.components.AppFormField
import com.andres.pillremind.ui.components.AppTextField
import com.andres.pillremind.ui.components.ButtonSize
import com.andres.pillremind.ui.components.settings.SettingsToggleItem
import com.andres.pillremind.ui.screens.medication.ScheduleEditor
import com.andres.pillremind.ui.screens.medication.ScheduleFormState
import com.andres.pillremind.ui.screens.medication.ScheduleFormStateSaver
import com.andres.pillremind.ui.screens.medication.parseDoseInput
import com.andres.pillremind.ui.theme.AppSpacing
import java.time.LocalTime

/**
 * Hoja de edición de un medicamento detectado.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MedicationImportEditSheet(
    item: MedicationImportItemUi,
    onDismiss: () -> Unit,
    onApply: (String, String, DoseUnit, List<ScheduleRule>, List<LocalTime>, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val unitOptions = doseUnitOptions(item.unit)

    var name by rememberSaveable(item.key) { mutableStateOf(item.name) }
    var dose by rememberSaveable(item.key) { mutableStateOf(item.doseText) }
    var unit by rememberSaveable(item.key, stateSaver = DoseUnitRequiredSaver) {
        mutableStateOf(item.unit)
    }
    var chronic by rememberSaveable(item.key) { mutableStateOf(item.isChronic) }

    val form = rememberSaveable(item.key, saver = ScheduleFormStateSaver) {
        ScheduleFormState().apply {
            val rules = item.scheduleRules.ifEmpty {
                listOf(ScheduleRule.EveryNDays(1))
            }
            val timesToUse = item.times.ifEmpty {
                listOf(LocalTime.of(9, 0))
            }
            loadFrom(
                rules.flatMap { rule ->
                    timesToUse.map { time ->
                        Schedule(medicationId = 0, rule = rule, time = time)
                    }
                }
            )
        }
    }

    val parsedDose = parseDoseInput(dose)
    val canApply = name.isNotBlank() &&
            parsedDose != null &&
            unit.isUsable() &&
            form.isValid()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = AppSpacing.md)
                .padding(top = AppSpacing.md, bottom = AppSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.medication_import_edit_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.common_close)
                    )
                }
            }

            AppFormField(label = stringResource(R.string.nombre)) {
                AppTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = stringResource(R.string.medication_name_placeholder)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                AppFormField(
                    label = stringResource(R.string.dosis),
                    modifier = Modifier.weight(1f)
                ) {
                    AppTextField(
                        value = dose,
                        onValueChange = { dose = it },
                        keyboardType = KeyboardType.Decimal
                    )
                }
                AppFormField(
                    label = stringResource(R.string.unidad),
                    modifier = Modifier.weight(1f)
                ) {
                    DoseUnitDropdownField(
                        value = unit,
                        options = unitOptions,
                        onOptionSelected = { unit = it },
                        placeholder = stringResource(R.string.medication_select_placeholder)
                    )
                }
            }

            ScheduleEditor(
                form = form,
                enabled = true
            )

            SettingsToggleItem(
                label = stringResource(R.string.medication_chronic_treatment),
                checked = chronic,
                onCheckedChange = { chronic = it }
            )

            if (!canApply) {
                Text(
                    text = stringResource(R.string.medication_import_incomplete_edit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AppButton(
                text = stringResource(R.string.medication_import_apply),
                onClick = {
                    onApply(name, dose, unit, form.rules(), form.times.toList(), chronic)
                },
                size = ButtonSize.Large,
                enabled = canApply
            )
        }
    }
}
