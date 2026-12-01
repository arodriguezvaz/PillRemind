package com.andres.pillremind.domain.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/**
 * Tipo de regla de recurrencia de un horario.
 */
enum class ScheduleType {
    WEEKLY,
    EVERY_N_DAYS,
    MONTHLY_DAY,
    MONTHLY_WEEKDAY,
    CYCLE,
    SINGLE
}

/**
 * Regla que determina en qué fechas se aplica un horario.
 *
 * La regla no conoce la fecha de inicio del medicamento: se le pasa al evaluar
 * [occursOn] para que las reglas relativas (cada N días, ciclos o toma única)
 * tengan un punto de referencia estable.
 */
sealed interface ScheduleRule {

    val type: ScheduleType

    /**
     * Un día concreto de la semana.
     */
    data class Weekly(val day: WeekDay) : ScheduleRule {
        override val type: ScheduleType = ScheduleType.WEEKLY
    }

    /**
     * Cada [intervalDays] días desde la fecha de inicio del medicamento.
     */
    data class EveryNDays(val intervalDays: Int) : ScheduleRule {
        override val type: ScheduleType = ScheduleType.EVERY_N_DAYS
    }

    /**
     * Un día del mes.
     *
     * @param dayOfMonth Día del mes, entre 1 y 31.
     * @param clampToLastDay Si es `true`, en meses sin ese día se usa el último
     * día del mes. Si es `false`, ese mes se omite.
     */
    data class MonthlyDay(
        val dayOfMonth: Int,
        val clampToLastDay: Boolean = true
    ) : ScheduleRule {
        override val type: ScheduleType = ScheduleType.MONTHLY_DAY
    }

    /**
     * Una ocurrencia concreta de un día de la semana dentro del mes.
     *
     * @param occurrence 1 para el primero, 2 para el segundo... y -1 para el último.
     * @param day Día de la semana.
     */
    data class MonthlyWeekday(
        val occurrence: Int,
        val day: WeekDay
    ) : ScheduleRule {
        override val type: ScheduleType = ScheduleType.MONTHLY_WEEKDAY
    }

    /**
     * Ciclo de días de toma seguidos de días de descanso.
     *
     * @param onDays Días consecutivos de toma.
     * @param offDays Días consecutivos de descanso.
     */
    data class Cycle(
        val onDays: Int,
        val offDays: Int
    ) : ScheduleRule {
        override val type: ScheduleType = ScheduleType.CYCLE
    }

    /**
     * Una única toma en la fecha de inicio del medicamento.
     */
    data object Single : ScheduleRule {
        override val type: ScheduleType = ScheduleType.SINGLE
    }
}

/**
 * Indica si la regla se aplica en [date].
 *
 * @param date Fecha que se quiere comprobar.
 * @param startDate Fecha de inicio del medicamento, usada como ancla.
 */
fun ScheduleRule.occursOn(date: LocalDate, startDate: LocalDate): Boolean {
    if (date.isBefore(startDate)) return false

    return when (this) {
        is ScheduleRule.Weekly -> date.dayOfWeek.toWeekDay() == day

        is ScheduleRule.EveryNDays -> {
            val elapsedDays = ChronoUnit.DAYS.between(startDate, date)
            intervalDays > 0 && elapsedDays % intervalDays == 0L
        }

        is ScheduleRule.MonthlyDay -> {
            if (clampToLastDay) {
                date.dayOfMonth == dayOfMonth.coerceAtMost(date.lengthOfMonth())
            } else {
                date.dayOfMonth == dayOfMonth
            }
        }

        is ScheduleRule.MonthlyWeekday -> {
            if (date.dayOfWeek.toWeekDay() != day) {
                false
            } else if (occurrence == -1) {
                date.plusWeeks(1).month != date.month
            } else {
                (date.dayOfMonth - 1) / 7 + 1 == occurrence
            }
        }

        is ScheduleRule.Cycle -> {
            val cycleLength = onDays.toLong() + offDays.toLong()
            val elapsedDays = ChronoUnit.DAYS.between(startDate, date)
            cycleLength > 0L && elapsedDays % cycleLength < onDays.toLong()
        }

        ScheduleRule.Single -> date == startDate
    }
}

/**
 * Comprueba que los parámetros de la regla son coherentes.
 *
 * @throws IllegalArgumentException Si la regla no es válida.
 */
fun ScheduleRule.requireValid() {
    when (this) {
        is ScheduleRule.Weekly -> Unit

        is ScheduleRule.EveryNDays -> require(intervalDays in 1..365) {
            "El intervalo debe estar entre 1 y 365 días"
        }

        is ScheduleRule.MonthlyDay -> require(dayOfMonth in 1..31) {
            "El día del mes debe estar entre 1 y 31"
        }

        is ScheduleRule.MonthlyWeekday -> require(occurrence in 1..5 || occurrence == -1) {
            "La ocurrencia mensual debe estar entre 1 y 5, o ser -1 para el último"
        }

        is ScheduleRule.Cycle -> require(onDays in 1..365 && offDays in 0..365) {
            "El ciclo debe tener entre 1 y 365 días de toma y entre 0 y 365 días de descanso"
        }

        ScheduleRule.Single -> Unit
    }
}

/**
 * Calcula las próximas tomas de un conjunto de reglas.
 *
 * @param startDate Fecha de inicio del medicamento, usada como ancla.
 * @param times Horas de toma que se aplican a cada fecha que coincida.
 * @param from Fecha desde la que buscar. Por defecto, hoy.
 * @param count Número máximo de tomas a devolver.
 */
fun List<ScheduleRule>.nextOccurrences(
    startDate: LocalDate,
    times: List<LocalTime>,
    from: LocalDate = LocalDate.now(),
    count: Int = 5
): List<LocalDateTime> {
    if (isEmpty() || times.isEmpty() || count <= 0) return emptyList()

    val sortedTimes = times.distinct().sorted()
    if (all { it is ScheduleRule.Single }) {
        if (from.isAfter(startDate)) return emptyList()
        return sortedTimes.take(count).map { time -> LocalDateTime.of(startDate, time) }
    }

    val result = mutableListOf<LocalDateTime>()
    var date = maxOf(from, startDate)
    val limit = date.plusYears(2)

    while (result.size < count && !date.isAfter(limit)) {
        if (any { it.occursOn(date, startDate) }) {
            sortedTimes.forEach { time ->
                result += LocalDateTime.of(date, time)
                if (result.size >= count) return result
            }
        }
        date = date.plusDays(1)
    }

    return result
}

/**
 * Calcula la próxima toma futura de un medicamento a partir de sus horarios.
 *
 * Cada horario se evalúa con su propia regla y su propia hora, de modo que una
 * pauta con reglas distintas no mezcla días ni horas. Se descartan las tomas ya
 * pasadas y las que caen después de [Medication.endDate].
 *
 * @param medication Medicamento al que pertenecen los horarios.
 * @param now Momento de referencia para descartar tomas pasadas.
 * @return Próxima toma, o `null` si no queda ninguna.
 */
fun List<Schedule>.nextIntake(
    medication: Medication,
    now: LocalDateTime = LocalDateTime.now()
): LocalDateTime? {
    if (isEmpty() || medication.deletedAt != null) return null
    val today = now.toLocalDate()
    if (medication.endDate != null && medication.endDate.isBefore(today)) return null

    return mapNotNull { schedule ->
        listOf(schedule.rule)
            .nextOccurrences(
                startDate = medication.startDate,
                times = listOf(schedule.time),
                from = today,
                count = 2,
            )
            .firstOrNull { candidate ->
                candidate.isAfter(now) &&
                    (medication.endDate == null ||
                        !candidate.toLocalDate().isAfter(medication.endDate))
            }
    }.minOrNull()
}

/**
 * Representa un horario programado para la toma de un medicamento.
 *
 * @property id Identificador único del horario.
 * @property medicationId Identificador del medicamento asociado.
 * @property rule Regla de recurrencia del horario.
 * @property time Hora programada de la toma.
 */
data class Schedule(
    val id: Int = 0,
    val medicationId: Int,
    val rule: ScheduleRule,
    val time: LocalTime
) {
    init {
        rule.requireValid()
    }
}
