package com.andres.pillremind.data.backup

import com.andres.pillremind.domain.model.BloodType
import com.andres.pillremind.domain.model.ScheduleRule
import com.andres.pillremind.domain.model.ScheduleType
import com.andres.pillremind.domain.model.Sex
import com.andres.pillremind.domain.model.WeekDay
import com.andres.pillremind.domain.model.requireValid
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeParseException

/**
 * Reconstruye la regla de recurrencia del horario importado.
 */
internal fun BackupScheduleDto.toRule(): ScheduleRule {
    val scheduleType = parseBackupScheduleType(type, "horario")
    val rule = when (scheduleType) {
        ScheduleType.WEEKLY -> ScheduleRule.Weekly(
            day = weekDay?.let { parseBackupWeekDay(it, "horario") }
                ?: throw BackupException(
                    BackupError.INVALID_DATA,
                    "Falta el día de la semana en un horario"
                )
        )

        ScheduleType.EVERY_N_DAYS -> ScheduleRule.EveryNDays(
            intervalDays = intervalDays
                ?: throw BackupException(
                    BackupError.INVALID_DATA,
                    "Falta el intervalo de días en un horario"
                )
        )

        ScheduleType.MONTHLY_DAY -> ScheduleRule.MonthlyDay(
            dayOfMonth = dayOfMonth
                ?: throw BackupException(
                    BackupError.INVALID_DATA,
                    "Falta el día del mes en un horario"
                ),
            clampToLastDay = clampToLastDay ?: true
        )

        ScheduleType.MONTHLY_WEEKDAY -> ScheduleRule.MonthlyWeekday(
            occurrence = monthWeek
                ?: throw BackupException(
                    BackupError.INVALID_DATA,
                    "Falta la ocurrencia mensual en un horario"
                ),
            day = weekDay?.let { parseBackupWeekDay(it, "horario") }
                ?: throw BackupException(
                    BackupError.INVALID_DATA,
                    "Falta el día de la semana en un horario mensual"
                )
        )

        ScheduleType.CYCLE -> ScheduleRule.Cycle(
            onDays = onDays
                ?: throw BackupException(
                    BackupError.INVALID_DATA,
                    "Faltan los días de toma del ciclo"
                ),
            offDays = offDays
                ?: throw BackupException(
                    BackupError.INVALID_DATA,
                    "Faltan los días de descanso del ciclo"
                )
        )

        ScheduleType.SINGLE -> ScheduleRule.Single
    }

    try {
        rule.requireValid()
    } catch (e: IllegalArgumentException) {
        throw BackupException(
            BackupError.INVALID_DATA,
            e.message ?: "Horario inválido",
            e
        )
    }
    return rule
}

/**
 * Parsea una fecha y hora ISO del archivo de copia.
 *
 * @param value Texto a parsear.
 * @param field Nombre del campo, usado en el mensaje de error.
 */
fun parseBackupDateTime(value: String, field: String): LocalDateTime =
    try {
        LocalDateTime.parse(value)
    } catch (e: DateTimeParseException) {
        throw BackupException(
            BackupError.INVALID_DATA,
            "Fecha y hora inválida en $field",
            e
        )
    }

/**
 * Parsea una fecha ISO del archivo de copia.
 */
fun parseBackupDate(value: String, field: String): LocalDate =
    try {
        LocalDate.parse(value)
    } catch (e: DateTimeParseException) {
        throw BackupException(
            BackupError.INVALID_DATA,
            "Fecha inválida en $field",
            e
        )
    }

/**
 * Parsea una hora ISO del archivo de copia.
 */
fun parseBackupTime(value: String, field: String): LocalTime =
    try {
        LocalTime.parse(value)
    } catch (e: DateTimeParseException) {
        throw BackupException(
            BackupError.INVALID_DATA,
            "Hora inválida en $field",
            e
        )
    }

/**
 * Parsea un valor de enumeración del archivo de copia.
 *
 * @param value Texto almacenado en la copia.
 * @param errorPrefix Prefijo descriptivo para el mensaje de error.
 * @param field Nombre del campo, usado en el mensaje de error.
 */
inline fun <reified T : Enum<T>> parseBackupEnum(
    value: String,
    errorPrefix: String,
    field: String
): T = try {
    enumValueOf<T>(value)
} catch (e: IllegalArgumentException) {
    throw BackupException(
        BackupError.INVALID_DATA,
        "$errorPrefix en $field",
        e
    )
}

/**
 * Parsea el tipo de regla de un horario.
 */
fun parseBackupScheduleType(value: String, field: String): ScheduleType =
    parseBackupEnum(value, "Tipo de horario inválido", field)

/**
 * Parsea el nombre de un día de la semana.
 */
fun parseBackupWeekDay(value: String, field: String): WeekDay =
    parseBackupEnum(value, "Día de la semana inválido", field)

/**
 * Parsea el sexo declarado en un perfil.
 *
 * @param value Valor almacenado, o `null` si no se informó.
 * @param field Nombre del campo, usado en el mensaje de error.
 */
fun parseBackupSex(value: String?, field: String): Sex? =
    value?.let { parseBackupEnum(it, "Sexo inválido", field) }

/**
 * Parsea el grupo sanguíneo declarado en un perfil.
 *
 * @param value Valor almacenado, o `null` si no se informó.
 * @param field Nombre del campo, usado en el mensaje de error.
 */
fun parseBackupBloodType(value: String?, field: String): BloodType? =
    value?.let { parseBackupEnum(it, "Grupo sanguíneo inválido", field) }
