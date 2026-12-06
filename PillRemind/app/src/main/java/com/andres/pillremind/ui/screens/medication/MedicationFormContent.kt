package com.andres.pillremind.ui.screens.medication

import android.net.Uri
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.andres.pillremind.R
import com.andres.pillremind.ui.components.AppDatePickerField
import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.ui.components.DoseUnitDropdownField
import com.andres.pillremind.ui.components.AppFormField
import com.andres.pillremind.ui.components.AppFormSection
import com.andres.pillremind.ui.components.AppPhotoPicker
import com.andres.pillremind.ui.components.AppTextField
import com.andres.pillremind.ui.theme.AppSpacing
import java.time.LocalDate

/**
 * Coloca dos campos en fila cuando hay espacio y los apila cuando la fuente
 * es grande o la pantalla es estrecha. Evita que textos como "Selecciona" o
 * las fechas se partan en dos líneas dentro de un campo de una sola línea.
 */
@Composable
internal fun AdaptiveFieldPair(
    modifier: Modifier = Modifier,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(modifier = modifier) {
        val stacked = fontScale >= 1.3f || maxWidth < 340.dp

        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
                first(Modifier.fillMaxWidth())
                second(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                first(Modifier.weight(1f))
                second(Modifier.weight(1f))
            }
        }
    }
}

/**
 * Cuerpo compartido del formulario de medicamento para los modos de creación y edición.
 */
@Composable
internal fun MedicationFormContent(
    modifier: Modifier = Modifier,
    scrollState: ScrollState,
    photoUri: Uri?,
    onPhotoSelected: (Uri?) -> Unit,
    name: String,
    onNameChange: (String) -> Unit,
    dose: String,
    onDoseChange: (String) -> Unit,
    doseInvalid: Boolean,
    unit: DoseUnit?,
    unitOptions: List<DoseUnit>,
    onUnitSelected: (DoseUnit) -> Unit,
    isChronicTreatment: Boolean,
    onChronicTreatmentChange: (Boolean) -> Unit,
    startDate: LocalDate?,
    onStartDateSelected: (LocalDate) -> Unit,
    endDate: LocalDate?,
    onEndDateSelected: (LocalDate) -> Unit,
    dateRangeInvalid: Boolean,
    scheduleForm: ScheduleFormState,
    scanCta: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(AppSpacing.md)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppPhotoPicker(
            photoUri = photoUri,
            onPhotoSelected = onPhotoSelected,
            enabled = true,
            placeholderIcon = ImageVector.vectorResource(R.drawable.ic_add_a_photo),
            photoDescriptionRes = R.string.photo_medication,
            modifier = Modifier.padding(
                bottom = if (scanCta != null) AppSpacing.md else AppSpacing.xl
            )
        )
        scanCta?.invoke()

        AppFormSection(
            title = stringResource(R.string.medication_data_section),
            contentSpacing = 0.dp,
        ) {
            AppFormField(
                label = stringResource(R.string.nombre),
                required = true
            ) {
                AppTextField(
                    value = name,
                    onValueChange = onNameChange,
                    placeholder = stringResource(R.string.medication_name_placeholder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = AppSpacing.md),
                )
            }
            AdaptiveFieldPair(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = AppSpacing.md),
                first = { fieldModifier ->
                    AppFormField(
                        label = stringResource(R.string.dosis),
                        modifier = fieldModifier,
                        required = true
                    ) {
                        AppTextField(
                            value = dose,
                            onValueChange = onDoseChange,
                            placeholder = stringResource(R.string.medication_dose_placeholder),
                            keyboardType = KeyboardType.Decimal
                        )
                    }
                },
                second = { fieldModifier ->
                    AppFormField(
                        label = stringResource(R.string.unidad),
                        modifier = fieldModifier,
                        required = true
                    ) {
                        DoseUnitDropdownField(
                            value = unit,
                            options = unitOptions,
                            onOptionSelected = onUnitSelected,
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
                        .padding(bottom = AppSpacing.md),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = AppSpacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = isChronicTreatment,
                    onCheckedChange = onChronicTreatmentChange,
                    enabled = true
                )
                Text(
                    text = stringResource(R.string.medication_chronic_treatment),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            AdaptiveFieldPair(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = AppSpacing.md),
                first = { fieldModifier ->
                    AppFormField(
                        label = stringResource(R.string.fecha_inicio),
                        modifier = fieldModifier,
                        required = true
                    ) {
                        AppDatePickerField(
                            value = startDate,
                            onDateSelected = onStartDateSelected,
                            isError = dateRangeInvalid,
                            enabled = true,
                        )
                    }
                },
                second = { fieldModifier ->
                    AppFormField(
                        label = stringResource(R.string.fecha_fin),
                        modifier = fieldModifier,
                        required = !isChronicTreatment
                    ) {
                        AppDatePickerField(
                            value = endDate,
                            onDateSelected = onEndDateSelected,
                            isError = dateRangeInvalid,
                            enabled = !isChronicTreatment,
                            minDate = startDate
                        )
                    }
                }
            )
            if (dateRangeInvalid) {
                Text(
                    text = stringResource(R.string.medication_date_range_invalid),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = AppSpacing.md),
                )
            }
        }
        Spacer(modifier = Modifier.height(AppSpacing.xl))
        AppFormSection(
            title = stringResource(R.string.medication_schedule_section),
            contentSpacing = 0.dp,
        ) {
            ScheduleEditor(
                form = scheduleForm,
                enabled = true
            )
        }
        Spacer(modifier = Modifier.height(AppSpacing.xl))
        actions()
    }
}
