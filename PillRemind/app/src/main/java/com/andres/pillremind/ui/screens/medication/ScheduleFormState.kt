package com.andres.pillremind.ui.screens.medication

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.Schedule
import com.andres.pillremind.domain.model.ScheduleRule
import com.andres.pillremind.domain.model.WeekDay
import java.time.LocalTime

/**
 * Periodicidad seleccionable en el formulario de medicamentos.
 */
enum class SchedulePeriodicity {
    DAILY,
    WEEKLY,
    EVERY_N_DAYS,
    MONTHLY_DAY,
    MONTHLY_WEEKDAY,
    CYCLE,
    SINGLE
}

@StringRes
fun SchedulePeriodicity.labelRes(): Int = when (this) {
    SchedulePeriodicity.DAILY -> R.string.schedule_periodicity_daily
    SchedulePeriodicity.WEEKLY -> R.string.schedule_periodicity_weekly
    SchedulePeriodicity.EVERY_N_DAYS -> R.string.schedule_periodicity_every_n_days
    SchedulePeriodicity.MONTHLY_DAY -> R.string.schedule_periodicity_monthly_day
    SchedulePeriodicity.MONTHLY_WEEKDAY -> R.string.schedule_periodicity_monthly_weekday
    SchedulePeriodicity.CYCLE -> R.string.schedule_periodicity_cycle
    SchedulePeriodicity.SINGLE -> R.string.schedule_periodicity_single
}

/**
 * Estado editable de la pauta de un medicamento.
 *
 * Mantiene los campos de todas las periodicidades para que cambiar de tipo no
 * pierda lo que el usuario ya había escrito.
 */
class ScheduleFormState {

    var periodicity by mutableStateOf(SchedulePeriodicity.WEEKLY)
    var selectedDays by mutableStateOf(emptySet<WeekDay>())
    var intervalDays by mutableStateOf("2")
    var dayOfMonth by mutableStateOf("1")
    var clampToLastDay by mutableStateOf(true)
    var occurrence by mutableIntStateOf(1)
    var monthlyWeekDay by mutableStateOf(WeekDay.MONDAY)
    var onDays by mutableStateOf("5")
    var offDays by mutableStateOf("2")
    val times = mutableStateListOf<LocalTime>()

    /**
     * Convierte el formulario en las reglas que entiende el dominio.
     */
    fun rules(): List<ScheduleRule> = when (periodicity) {
        SchedulePeriodicity.DAILY -> listOf(ScheduleRule.EveryNDays(1))

        SchedulePeriodicity.WEEKLY -> selectedDays
            .sortedBy { it.ordinal }
            .map { ScheduleRule.Weekly(it) }

        SchedulePeriodicity.EVERY_N_DAYS -> listOf(
            ScheduleRule.EveryNDays(intervalDays.toIntOrNull() ?: 0)
        )

        SchedulePeriodicity.MONTHLY_DAY -> listOf(
            ScheduleRule.MonthlyDay(
                dayOfMonth = dayOfMonth.toIntOrNull() ?: 0,
                clampToLastDay = clampToLastDay
            )
        )

        SchedulePeriodicity.MONTHLY_WEEKDAY -> listOf(
            ScheduleRule.MonthlyWeekday(
                occurrence = occurrence,
                day = monthlyWeekDay
            )
        )

        SchedulePeriodicity.CYCLE -> listOf(
            ScheduleRule.Cycle(
                onDays = onDays.toIntOrNull() ?: 0,
                offDays = offDays.toIntOrNull() ?: 0
            )
        )

        SchedulePeriodicity.SINGLE -> listOf(ScheduleRule.Single)
    }

    /**
     * Indica si la pauta y los horarios están completos.
     */
    fun isValid(): Boolean {
        if (times.isEmpty()) return false

        return when (periodicity) {
            SchedulePeriodicity.DAILY,
            SchedulePeriodicity.SINGLE -> true

            SchedulePeriodicity.WEEKLY -> selectedDays.isNotEmpty()

            SchedulePeriodicity.EVERY_N_DAYS ->
                intervalDays.toIntOrNull()?.let { it in 1..365 } == true

            SchedulePeriodicity.MONTHLY_DAY ->
                dayOfMonth.toIntOrNull()?.let { it in 1..31 } == true

            SchedulePeriodicity.MONTHLY_WEEKDAY ->
                occurrence in 1..5 || occurrence == -1

            SchedulePeriodicity.CYCLE -> {
                val on = onDays.toIntOrNull()
                val off = offDays.toIntOrNull()
                on != null && off != null && on >= 1 && off >= 0
            }
        }
    }

    /**
     * Reemplaza la hora de la posición [index].
     *
     * Si la nueva hora ya existe en otra posición, se descarta la entrada
     * editada para no duplicar tomas.
     */
    fun updateTime(index: Int, time: LocalTime) {
        if (index !in times.indices) return

        val existingIndex = times.indexOf(time)
        if (existingIndex != -1 && existingIndex != index) {
            times.removeAt(index)
        } else {
            times[index] = time
        }
    }

    /**
     * Carga la pauta de un medicamento existente.
     *
     * Si hubiera una mezcla de tipos (por ejemplo, tras importar una copia
     * antigua), se usa el primer tipo como base editable.
     */
    fun loadFrom(schedules: List<Schedule>) {
        if (schedules.isEmpty()) return

        times.clear()
        times.addAll(schedules.map { it.time }.distinct().sorted())

        val rules = schedules.map { it.rule }.distinct()

        when {
            rules.all { it is ScheduleRule.Weekly } -> {
                periodicity = SchedulePeriodicity.WEEKLY
                selectedDays = rules
                    .filterIsInstance<ScheduleRule.Weekly>()
                    .map { it.day }
                    .toSet()
            }

            rules.all { it is ScheduleRule.EveryNDays } -> {
                val intervals = rules
                    .filterIsInstance<ScheduleRule.EveryNDays>()
                    .map { it.intervalDays }
                    .distinct()
                val interval = intervals.firstOrNull() ?: 2
                if (interval == 1) {
                    periodicity = SchedulePeriodicity.DAILY
                } else {
                    periodicity = SchedulePeriodicity.EVERY_N_DAYS
                    intervalDays = interval.toString()
                }
            }

            rules.all { it is ScheduleRule.MonthlyDay } -> {
                val rule = rules.first() as ScheduleRule.MonthlyDay
                periodicity = SchedulePeriodicity.MONTHLY_DAY
                dayOfMonth = rule.dayOfMonth.toString()
                clampToLastDay = rule.clampToLastDay
            }

            rules.all { it is ScheduleRule.MonthlyWeekday } -> {
                val rule = rules.first() as ScheduleRule.MonthlyWeekday
                periodicity = SchedulePeriodicity.MONTHLY_WEEKDAY
                occurrence = rule.occurrence
                monthlyWeekDay = rule.day
            }

            rules.all { it is ScheduleRule.Cycle } -> {
                val rule = rules.first() as ScheduleRule.Cycle
                periodicity = SchedulePeriodicity.CYCLE
                onDays = rule.onDays.toString()
                offDays = rule.offDays.toString()
            }

            rules.all { it is ScheduleRule.Single } -> {
                periodicity = SchedulePeriodicity.SINGLE
            }

            else -> applyRuleAsEditable(rules.first())
        }
    }

    private fun applyRuleAsEditable(rule: ScheduleRule) {
        when (rule) {
            is ScheduleRule.Weekly -> {
                periodicity = SchedulePeriodicity.WEEKLY
                selectedDays = setOf(rule.day)
            }

            is ScheduleRule.EveryNDays -> {
                periodicity = if (rule.intervalDays == 1) {
                    SchedulePeriodicity.DAILY
                } else {
                    SchedulePeriodicity.EVERY_N_DAYS
                }
                intervalDays = rule.intervalDays.toString()
            }

            is ScheduleRule.MonthlyDay -> {
                periodicity = SchedulePeriodicity.MONTHLY_DAY
                dayOfMonth = rule.dayOfMonth.toString()
                clampToLastDay = rule.clampToLastDay
            }

            is ScheduleRule.MonthlyWeekday -> {
                periodicity = SchedulePeriodicity.MONTHLY_WEEKDAY
                occurrence = rule.occurrence
                monthlyWeekDay = rule.day
            }

            is ScheduleRule.Cycle -> {
                periodicity = SchedulePeriodicity.CYCLE
                onDays = rule.onDays.toString()
                offDays = rule.offDays.toString()
            }

            ScheduleRule.Single -> periodicity = SchedulePeriodicity.SINGLE
        }
    }
}

/**
 * Saver para conservar el estado editable de la pauta al rotar la pantalla.
 */
val ScheduleFormStateSaver = listSaver<ScheduleFormState, Any>(
    save = { form ->
        listOf(
            form.periodicity.name,
            form.selectedDays.joinToString(",") { it.name },
            form.intervalDays,
            form.dayOfMonth,
            form.clampToLastDay,
            form.occurrence,
            form.monthlyWeekDay.name,
            form.onDays,
            form.offDays,
            form.times.joinToString(",") { it.toString() },
        )
    },
    restore = { values ->
        ScheduleFormState().apply {
            periodicity = SchedulePeriodicity.valueOf(values[0] as String)
            selectedDays = (values[1] as String)
                .split(",")
                .filter { it.isNotBlank() }
                .map { WeekDay.valueOf(it) }
                .toSet()
            intervalDays = values[2] as String
            dayOfMonth = values[3] as String
            clampToLastDay = values[4] as Boolean
            occurrence = values[5] as Int
            monthlyWeekDay = WeekDay.valueOf(values[6] as String)
            onDays = values[7] as String
            offDays = values[8] as String
            times.clear()
            times.addAll(
                (values[9] as String)
                    .split(",")
                    .filter { it.isNotBlank() }
                    .map(LocalTime::parse)
            )
        }
    }
)
