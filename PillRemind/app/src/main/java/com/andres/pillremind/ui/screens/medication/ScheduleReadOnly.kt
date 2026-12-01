package com.andres.pillremind.ui.screens.medication

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.WeekDay
import com.andres.pillremind.ui.components.AppDetailRow
import com.andres.pillremind.ui.components.labelRes
import com.andres.pillremind.ui.theme.AppElevation
import com.andres.pillremind.ui.theme.AppSpacing
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Resumen legible de la pauta, usado en el modo de solo lectura.
 *
 * @param form Estado editable de la pauta.
 */
@Composable
fun scheduleSummary(form: ScheduleFormState): String = when (form.periodicity) {
    SchedulePeriodicity.DAILY -> stringResource(R.string.schedule_periodicity_daily)

    SchedulePeriodicity.WEEKLY -> {
        val selectedDayLabels = mutableListOf<String>()
        for (day in WeekDay.entries) {
            if (day in form.selectedDays) {
                selectedDayLabels.add(stringResource(day.labelRes()))
            }
        }
        val days = selectedDayLabels.joinToString(", ")
        if (days.isBlank()) stringResource(R.string.schedule_periodicity_weekly) else days
    }

    SchedulePeriodicity.EVERY_N_DAYS -> stringResource(
        R.string.schedule_summary_every_n_days,
        form.intervalDays.toIntOrNull() ?: 0,
    )

    SchedulePeriodicity.MONTHLY_DAY -> stringResource(
        R.string.schedule_summary_day_of_month,
        form.dayOfMonth.toIntOrNull() ?: 0,
    )

    SchedulePeriodicity.MONTHLY_WEEKDAY -> stringResource(
        R.string.schedule_summary_monthly_weekday,
        occurrenceLabel(form.occurrence),
        stringResource(form.monthlyWeekDay.labelRes()),
    )

    SchedulePeriodicity.CYCLE -> stringResource(
        R.string.schedule_summary_cycle,
        form.onDays.toIntOrNull() ?: 0,
        form.offDays.toIntOrNull() ?: 0,
    )

    SchedulePeriodicity.SINGLE -> stringResource(R.string.schedule_periodicity_single)
}

/**
 * Muestra la pauta en modo lectura: resumen, horas como chips y próxima toma.
 *
 * @param summary Resumen legible de la periodicidad.
 * @param times Horas de toma que se muestran como chips.
 * @param nextIntake Próxima toma calculada, si existe.
 */
@Composable
fun ScheduleReadOnly(
    summary: String,
    times: List<LocalTime>,
    nextIntake: LocalDateTime? = null,
) {
    val timePattern = stringResource(R.string.common_time_pattern)
    val shortDatePattern = stringResource(R.string.common_short_date_pattern)
    val timeFormatter = remember(timePattern) { DateTimeFormatter.ofPattern(timePattern) }
    val shortDateFormatter = remember(shortDatePattern) {
        DateTimeFormatter.ofPattern(shortDatePattern)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
    ) {
        Text(
            text = summary,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (times.isEmpty()) {
            Text(
                text = stringResource(R.string.schedule_summary_no_times),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                times.sorted().forEach { time ->
                    ReadOnlyTimeChip(text = time.format(timeFormatter))
                }
            }
        }

        nextIntake?.let { dateTime ->
            val today = LocalDate.now()
            val dayLabel = when (dateTime.toLocalDate()) {
                today -> stringResource(R.string.common_today)
                today.plusDays(1) -> stringResource(R.string.common_tomorrow)
                else -> dateTime.toLocalDate().format(shortDateFormatter)
            }
            AppDetailRow(
                label = stringResource(R.string.medication_next_intake),
                value = stringResource(
                    R.string.common_datetime_short,
                    dayLabel,
                    dateTime.toLocalTime().format(timeFormatter),
                ),
                showDivider = false,
            )
        }
    }
}

/**
 * Chip de solo lectura con una hora de toma.
 *
 * @param text Hora formateada.
 */
@Composable
private fun ReadOnlyTimeChip(text: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = AppElevation,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(horizontal = AppSpacing.md, vertical = AppSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_schedule),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 18.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
