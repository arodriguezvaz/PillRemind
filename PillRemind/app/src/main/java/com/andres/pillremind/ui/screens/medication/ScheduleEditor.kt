package com.andres.pillremind.ui.screens.medication

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.WeekDay
import com.andres.pillremind.ui.components.AppDropdownField
import com.andres.pillremind.ui.components.AppFormField
import com.andres.pillremind.ui.components.AppTextField
import com.andres.pillremind.ui.components.WeekDayChipGroup
import com.andres.pillremind.ui.components.labelRes
import com.andres.pillremind.ui.components.timeeditor.TimeListEditor
import com.andres.pillremind.ui.theme.AppSpacing

private val occurrenceValues = listOf(1, 2, 3, 4, 5, -1)

/**
 * Editor de la pauta de toma: periodicidad, días y horas.
 *
 * @param form Estado editable de la pauta.
 * @param enabled Indica si se puede editar.
 */
@Composable
fun ScheduleEditor(
    form: ScheduleFormState,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
    ) {
        val periodicityLabels = SchedulePeriodicity.entries.map { stringResource(it.labelRes()) }

        AppFormField(label = stringResource(R.string.schedule_periodicity)) {
            AppDropdownField(
                value = stringResource(form.periodicity.labelRes()),
                options = periodicityLabels,
                onOptionSelected = { selected ->
                    val index = periodicityLabels.indexOf(selected)
                    if (index >= 0) {
                        form.periodicity = SchedulePeriodicity.entries[index]
                    }
                },
                placeholder = stringResource(R.string.schedule_select),
                enabled = enabled
            )
        }

        when (form.periodicity) {
            SchedulePeriodicity.DAILY -> Unit

            SchedulePeriodicity.WEEKLY -> AppFormField(
                label = stringResource(R.string.schedule_weekdays),
                required = true
            ) {
                WeekDayChipGroup(
                    selectedDays = form.selectedDays,
                    onSelectionChange = { form.selectedDays = it },
                    enabled = enabled
                )
            }

            SchedulePeriodicity.EVERY_N_DAYS -> AppFormField(
                label = stringResource(R.string.schedule_interval_days)
            ) {
                AppTextField(
                    value = form.intervalDays,
                    onValueChange = { form.intervalDays = it },
                    placeholder = stringResource(R.string.schedule_interval_example),
                    keyboardType = KeyboardType.Number,
                    enabled = enabled
                )
            }

            SchedulePeriodicity.MONTHLY_DAY -> {
                AppFormField(label = stringResource(R.string.schedule_day_of_month)) {
                    AppTextField(
                        value = form.dayOfMonth,
                        onValueChange = { form.dayOfMonth = it },
                        placeholder = stringResource(R.string.schedule_day_of_month_example),
                        keyboardType = KeyboardType.Number,
                        enabled = enabled
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = form.clampToLastDay,
                        onCheckedChange = { form.clampToLastDay = it },
                        enabled = enabled
                    )
                    Text(
                        text = stringResource(R.string.schedule_clamp_last_day),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            SchedulePeriodicity.MONTHLY_WEEKDAY -> {
                val occurrenceLabels = occurrenceValues.map { occurrenceLabel(it) }
                val weekdayLabels = WeekDay.entries.map { stringResource(it.labelRes()) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                ) {
                    AppFormField(
                        label = stringResource(R.string.schedule_occurrence),
                        modifier = Modifier.weight(1f)
                    ) {
                        AppDropdownField(
                            value = occurrenceLabel(form.occurrence),
                            options = occurrenceLabels,
                            onOptionSelected = { selected ->
                                val index = occurrenceLabels.indexOf(selected)
                                if (index >= 0) {
                                    form.occurrence = occurrenceValues[index]
                                }
                            },
                            placeholder = stringResource(R.string.schedule_select),
                            enabled = enabled
                        )
                    }
                    AppFormField(
                        label = stringResource(R.string.schedule_weekday),
                        modifier = Modifier.weight(1f)
                    ) {
                        AppDropdownField(
                            value = stringResource(form.monthlyWeekDay.labelRes()),
                            options = weekdayLabels,
                            onOptionSelected = { selected ->
                                val index = weekdayLabels.indexOf(selected)
                                if (index >= 0) {
                                    form.monthlyWeekDay = WeekDay.entries[index]
                                }
                            },
                            placeholder = stringResource(R.string.schedule_select),
                            enabled = enabled
                        )
                    }
                }
            }

            SchedulePeriodicity.CYCLE -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                ) {
                    AppFormField(
                        label = stringResource(R.string.schedule_on_days),
                        modifier = Modifier.weight(1f)
                    ) {
                        AppTextField(
                            value = form.onDays,
                            onValueChange = { form.onDays = it },
                            placeholder = stringResource(R.string.schedule_cycle_example),
                            keyboardType = KeyboardType.Number,
                            enabled = enabled
                        )
                    }
                    AppFormField(
                        label = stringResource(R.string.schedule_off_days),
                        modifier = Modifier.weight(1f)
                    ) {
                        AppTextField(
                            value = form.offDays,
                            onValueChange = { form.offDays = it },
                            placeholder = stringResource(R.string.schedule_cycle_example),
                            keyboardType = KeyboardType.Number,
                            enabled = enabled
                        )
                    }
                }
            }

            SchedulePeriodicity.SINGLE -> Text(
                text = stringResource(R.string.schedule_single_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = AppSpacing.xs)
            )
        }

        AppFormField(
            label = stringResource(R.string.horario),
            required = true
        ) {
            TimeListEditor(
                times = form.times,
                enabled = enabled,
                onAddClick = { time -> form.times.add(time) },
                onRemoveTime = { time -> form.times.remove(time) },
                onUpdateTime = { index, time -> form.updateTime(index, time) }
            )
        }
    }
}

@Composable
internal fun occurrenceLabel(value: Int): String = stringResource(
    when (value) {
        1 -> R.string.schedule_occurrence_first
        2 -> R.string.schedule_occurrence_second
        3 -> R.string.schedule_occurrence_third
        4 -> R.string.schedule_occurrence_fourth
        5 -> R.string.schedule_occurrence_fifth
        else -> R.string.schedule_occurrence_last
    }
)
