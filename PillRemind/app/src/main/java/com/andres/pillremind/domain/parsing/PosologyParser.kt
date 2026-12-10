package com.andres.pillremind.domain.parsing

import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.domain.model.ImportedMedication
import com.andres.pillremind.domain.model.MedicationImportWarning
import com.andres.pillremind.domain.model.ScheduleRule
import com.andres.pillremind.domain.model.WeekDay
import java.time.LocalTime
import java.util.Locale
import kotlin.math.round

/**
 * Resultado de interpretar una pauta posológica.
 */
internal data class ParsedPosology(
    val doseText: String,
    val unit: DoseUnit,
    val scheduleRules: List<ScheduleRule>,
    val times: List<LocalTime>,
    val warnings: List<MedicationImportWarning>,
    val matchRange: IntRange,
    val hasExplicitDose: Boolean = true
) {
    val everyNDays: Int
        get() = (scheduleRules.firstOrNull() as? ScheduleRule.EveryNDays)?.intervalDays ?: 1
}

/**
 * Parser unificado de posologías en español, gallego y catalán.
 *
 * Soporta:
 * - Intervalos clásicos con o sin unidad (`1 COMP CADA 12 HORAS`, `1.0 cada 24 horas`, `c/8h`).
 * - Horas explícitas de Baleares RELE (`1 COMPRIMIDO a las 9:00h, 1 COMPRIMIDO a las 21:00h Cada día`).
 * - Momentos del día (`en el desayuno`, `en la cena`, `en ayunas`, `al acostarse`).
 * - Frecuencias (`2 veces al día`, `1 cop al dia`, `días alternos`, `lunes y jueves`, `semanal`, `mensual`).
 * - Notación numérica `D-C-Ce` y `D-C-Ce-N` (`1-0-1`, `1/2-0-1/2`, `1-0-2`).
 * - Pautas PRN (`si precisa`, `segons pauta`, `a demanda`) -> `times = emptyList()` + `AS_NEEDED`.
 */
internal object PosologyParser {

    private const val MIN_INTERVAL_DAYS = 1
    private const val MAX_INTERVAL_DAYS = 365

    private val maxDoseGuard = Regex("(?iu)\\b(?:dosis\\s+m[áa]xima|m[áa]ximo\\s*:)\\b")

    private val prnRegex = Regex(
        "(?iu)\\b(?:si\\s+precisa|si\\s+lo\\s+necesit[ae]|en\\s+cas\\s+que\\s+ho\\s+necessiteu|" +
            "segons\\s+pauta|seg[úu]n\\s+pauta|seg[úu]n\\s+necesidad|a\\s+demanda|\\bprn\\b)\\b"
    )

    private val explicitHoursRegex = Regex(
        "(?iu)a\\s+las\\s+(\\d{1,2})[:.](\\d{2})\\s*h?"
    )

    private val leadingDoseUnitRegex = Regex(
        "(?iu)\\b(\\d+\\s*/\\s*\\d+|\\d+(?:[.,]\\d+)?)\\s+([A-Za-zÁÉÍÓÚÜÑáéíóúüñ.]{1,20})\\b"
    )

    private val classicIntervalRegex = Regex(
        "(?iu)\\b(\\d+\\s*/\\s*\\d+|\\d+(?:[.,]\\d+)?)\\s+" +
            "(?:(?!(?:VEC(?:ES|EZ)|COP(?:S)?)\\b)([A-Za-zÁÉÍÓÚÜÑáéíóúüñ.]{1,20}(?:\\s+(?!(?:CADA|AO|AL|C/|VEC(?:ES|EZ)|COP(?:S)?)\\b)[A-Za-zÁÉÍÓÚÜÑáéíóúüñ.]{2,20})?)\\s+)?" +
            "(?:(?:CADA|C/)\\s*(\\d+)\\s*(?:H(?:ORAS?|ORES?)?|H\\b)|" +
            "/(\\d+)\\s*H\\b|" +
            "(AO|AL)\\s+D[ÍI]A|" +
            "CADA\\s+(\\d+)\\s+D[ÍI](?:A|AS|ES)|" +
            "CADA\\s+(\\d+)\\s+(?:SEMANAS?|SETMANES?)|" +
            "CADA\\s+(\\d+)\\s+(?:MES(?:ES|OS)?))"
    )

    private val timesPerDayRegex = Regex(
        "(?iu)\\b(?:(\\d+\\s*/\\s*\\d+|\\d+(?:[.,]\\d+)?)\\s+(?:([A-Za-zÁÉÍÓÚÜÑáéíóúüñ.]{1,20})\\s+)?)?" +
            "(una|1|dos|dues|2|tres|3|cuatro|4)\\s+(?:vec(?:es|ez)|cop(?:s)?)\\s+(?:al|ao)\\s+d[íi]a\\b"
    )

    private val alternateDaysRegex = Regex(
        "(?iu)(?:\\b(\\d+\\s*/\\s*\\d+|\\d+(?:[.,]\\d+)?)\\s+(?:([A-Za-zÁÉÍÓÚÜÑáéíóúüñ.]{1,20})\\s+)?)?" +
            "\\b(?:d[íi]as\\s+alternos|d[íi]a\\s+s[íi]\\s+d[íi]a\\s+no)\\b"
    )

    private val weeklyFrequencyRegex = Regex(
        "(?iu)(?:\\b(\\d+\\s*/\\s*\\d+|\\d+(?:[.,]\\d+)?)\\s+(?:([A-Za-zÁÉÍÓÚÜÑáéíóúüñ.]{1,20})\\s+)?)?" +
            "\\b(?:1\\s+vez\\s+a\\s+la\\s+semana|una\\s+vez\\s+a\\s+la\\s+semana|semanal|cada\\s+semana)\\b"
    )

    private val monthlyFrequencyRegex = Regex(
        "(?iu)(?:\\b(\\d+\\s*/\\s*\\d+|\\d+(?:[.,]\\d+)?)\\s+(?:([A-Za-zÁÉÍÓÚÜÑáéíóúüñ.]{1,20})\\s+)?)?" +
            "\\b(?:1\\s+vez\\s+al\\s+mes|una\\s+vez\\s+al\\s+mes|mensual|cada\\s+mes)\\b"
    )

    private val weekdayTokenRegex = Regex(
        "(?iu)\\b(lunes|luns|dilluns|martes|dimarts|mi[ée]rcoles|m[ée]rcores|dimecres|" +
            "jueves|xoves|dijous|viernes|venres|divendres|s[áa]bado|dissabte|domingo|diumenge)\\b"
    )

    private val momentRegex = Regex(
        "(?iu)\\b(?:(\\d+\\s*/\\s*\\d+|\\d+(?:[.,]\\d+)?)\\s+(?:([A-Za-zÁÉÍÓÚÜÑáéíóúüñ.]{1,20})\\s+)?)?" +
            "(?:en\\s+el\\s+|en\\s+la\\s+|por\\s+la\\s+|al\\s+|a\\s+la\\s+|pel\\s+|en\\s+)?" +
            "(ayunas|desayuno|ma[ñn]ana|mat[íi]|almuerzo|comida|mediod[íi]a|dinar|" +
            "merienda|tarde|berenar|cena|sopar|noche|nit|acostarse|antes\\s+de\\s+dormir)\\b"
    )

    private val dcePatternRegex = Regex(
        "(?<!\\d|/|-)((?:\\d{1,2}(?:[.,]\\d+)?|\\d/\\d))\\s*-\\s*" +
            "((?:\\d{1,2}(?:[.,]\\d+)?|\\d/\\d))\\s*-\\s*" +
            "((?:\\d{1,2}(?:[.,]\\d+)?|\\d/\\d))" +
            "(?:\\s*-\\s*((?:\\d{1,2}(?:[.,]\\d+)?|\\d/\\d)))?(?!\\d|/|-)"
    )

    private val trailingFreqRegex = Regex(
        "(?iu)\\bCADA\\s+(?:D[ÍI]A|(\\d+)\\s+D[ÍI]AS?|(\\d+)\\s+SEMANAS?|(\\d+)\\s+MES(?:ES)?)\\b"
    )

    fun parse(line: String, fallbackNameLine: String? = null): ParsedPosology? {
        if (maxDoseGuard.containsMatchIn(line)) return null

        // 1. Horas explícitas (Baleares RELE): "1 COMPRIMIDO a las 9:00h, 1 COMPRIMIDO a las 21:00h Cada día"
        parseExplicitHours(line, fallbackNameLine)?.let { return it }

        // 2. Intervalo clásico (SERGAS, Sacyl, CatSalut, Sanitas, app Asturias)
        parseClassicInterval(line, fallbackNameLine)?.let { return it }

        // 3. Frecuencias en lenguaje natural ("2 veces al día", "días alternos", "lunes y jueves", "semanal", "mensual")
        parseNaturalFrequency(line, fallbackNameLine)?.let { return it }

        // 4. Momentos del día ("1 COMPRIMIDO en el desayuno", "en la cena")
        parseMoments(line, fallbackNameLine)?.let { return it }

        // 5. Notación numérica D-C-Ce(-N) ("1-0-1", "1/2-0-1/2", "1-0-2")
        parseDcePattern(line, fallbackNameLine)?.let { return it }

        // 6. PRN ("si precisa", "segons pauta", "a demanda")
        parsePrn(line, fallbackNameLine)?.let { return it }

        return null
    }

    private fun parseExplicitHours(line: String, fallbackNameLine: String?): ParsedPosology? {
        val hourMatches = explicitHoursRegex.findAll(line).toList()
        if (hourMatches.isEmpty()) return null

        val times = hourMatches.mapNotNull { match ->
            val h = match.groupValues[1].toIntOrNull()
            val m = match.groupValues[2].toIntOrNull()
            if (h != null && m != null && h in 0..23 && m in 0..59) LocalTime.of(h, m) else null
        }.distinct().sorted()
        if (times.isEmpty()) return null

        val doseMatches = leadingDoseUnitRegex.findAll(line).toList()
        val doseMatch = doseMatches.firstOrNull()
        val doseText = doseMatch?.let { normalizeDose(it.groupValues[1]) }?.ifBlank { "1" } ?: "1"
        val rawUnit = doseMatch?.groupValues?.get(2)
        val warnings = mutableListOf<MedicationImportWarning>()
        val unit = resolveUnit(rawUnit, fallbackNameLine ?: line, warnings)
        val distinctDoses = doseMatches.mapNotNull { m ->
            normalizeDose(m.groupValues[1]).takeIf { it.isNotBlank() }
        }.distinct()
        if (distinctDoses.size > 1) {
            warnings += MedicationImportWarning.UNEQUAL_DOSES
        }

        val (rules, intervalWarning) = parseTrailingFrequency(line)
        if (intervalWarning) warnings += MedicationImportWarning.INTERVAL_NOT_SUPPORTED

        val start = doseMatch?.range?.first ?: hourMatches.first().range.first
        val end = maxOf(
            hourMatches.last().range.last,
            trailingFreqRegex.find(line)?.range?.last ?: 0
        )

        return ParsedPosology(
            doseText = doseText,
            unit = unit,
            scheduleRules = rules,
            times = times,
            warnings = warnings.distinct(),
            matchRange = start..end
        )
    }

    private fun parseClassicInterval(line: String, fallbackNameLine: String?): ParsedPosology? {
        val match = classicIntervalRegex.find(line) ?: return null

        val doseText = normalizeDose(match.groupValues[1])
        val rawUnit = match.groupValues[2].takeIf { it.isNotBlank() }
        val rawHours = match.groupValues[3].ifBlank { match.groupValues[4] }
        val rawDays = match.groupValues[6]
        val rawWeeks = match.groupValues[7]
        val rawMonths = match.groupValues[8]

        val warnings = mutableListOf<MedicationImportWarning>()
        val unit = resolveUnit(rawUnit, fallbackNameLine ?: line, warnings)

        val times: List<LocalTime>
        val everyNDays: Int
        when {
            rawMonths.isNotEmpty() -> {
                val months = rawMonths.toIntOrNull()
                val days = months?.times(30)
                warnings += MedicationImportWarning.INTERVAL_NOT_SUPPORTED
                if (days != null && days in MIN_INTERVAL_DAYS..MAX_INTERVAL_DAYS) {
                    times = listOf(ImportedMedication.DEFAULT_TIME)
                    everyNDays = days
                } else {
                    times = listOf(ImportedMedication.DEFAULT_TIME)
                    everyNDays = 1
                }
            }

            rawWeeks.isNotEmpty() -> {
                val weeks = rawWeeks.toIntOrNull()
                val days = weeks?.times(7)
                if (days != null && days in MIN_INTERVAL_DAYS..MAX_INTERVAL_DAYS) {
                    times = listOf(ImportedMedication.DEFAULT_TIME)
                    everyNDays = days
                } else {
                    warnings += MedicationImportWarning.INTERVAL_NOT_SUPPORTED
                    times = listOf(ImportedMedication.DEFAULT_TIME)
                    everyNDays = 1
                }
            }

            rawDays.isNotEmpty() -> {
                val days = rawDays.toIntOrNull()
                if (days != null && days in MIN_INTERVAL_DAYS..MAX_INTERVAL_DAYS) {
                    times = listOf(ImportedMedication.DEFAULT_TIME)
                    everyNDays = days
                } else {
                    warnings += MedicationImportWarning.INTERVAL_NOT_SUPPORTED
                    times = listOf(ImportedMedication.DEFAULT_TIME)
                    everyNDays = 1
                }
            }

            rawHours.isNotEmpty() -> {
                val hours = rawHours.toIntOrNull()
                when {
                    hours != null && hours in setOf(4, 6, 8, 12, 24) -> {
                        times = timesForHours(hours)
                        everyNDays = 1
                    }

                    hours != null &&
                        hours > 24 &&
                        hours % 24 == 0 &&
                        (hours / 24) in MIN_INTERVAL_DAYS..MAX_INTERVAL_DAYS -> {
                        times = listOf(ImportedMedication.DEFAULT_TIME)
                        everyNDays = hours / 24
                    }

                    else -> {
                        warnings += MedicationImportWarning.INTERVAL_NOT_SUPPORTED
                        times = listOf(ImportedMedication.DEFAULT_TIME)
                        everyNDays = 1
                    }
                }
            }

            else -> {
                times = listOf(ImportedMedication.DEFAULT_TIME)
                everyNDays = 1
            }
        }

        if (doseText.isBlank()) warnings += MedicationImportWarning.NO_DOSE

        return ParsedPosology(
            doseText = doseText,
            unit = unit,
            scheduleRules = listOf(ScheduleRule.EveryNDays(everyNDays)),
            times = times,
            warnings = warnings.distinct(),
            matchRange = match.range
        )
    }

    private fun parseNaturalFrequency(line: String, fallbackNameLine: String?): ParsedPosology? {
        timesPerDayRegex.find(line)?.let { match ->
            val doseText = match.groupValues[1].takeIf { it.isNotBlank() }?.let(::normalizeDose) ?: "1"
            val rawUnit = match.groupValues[2].takeIf { it.isNotBlank() }
            val countWord = match.groupValues[3].lowercase(Locale.ROOT)
            val times = when (countWord) {
                "una", "1" -> listOf(LocalTime.of(9, 0))
                "dos", "dues", "2" -> listOf(LocalTime.of(9, 0), LocalTime.of(21, 0))
                "tres", "3" -> listOf(LocalTime.of(9, 0), LocalTime.of(14, 0), LocalTime.of(21, 0))
                "cuatro", "4" -> timesForHours(6)
                else -> listOf(ImportedMedication.DEFAULT_TIME)
            }
            val warnings = mutableListOf<MedicationImportWarning>()
            val unit = resolveUnit(rawUnit, fallbackNameLine ?: line, warnings)
            return ParsedPosology(
                doseText = doseText,
                unit = unit,
                scheduleRules = listOf(ScheduleRule.EveryNDays(1)),
                times = times,
                warnings = warnings.distinct(),
                matchRange = match.range
            )
        }

        alternateDaysRegex.find(line)?.let { match ->
            val doseText = match.groupValues[1].takeIf { it.isNotBlank() }?.let(::normalizeDose) ?: "1"
            val rawUnit = match.groupValues[2].takeIf { it.isNotBlank() }
            val warnings = mutableListOf<MedicationImportWarning>()
            val unit = resolveUnit(rawUnit, fallbackNameLine ?: line, warnings)
            return ParsedPosology(
                doseText = doseText,
                unit = unit,
                scheduleRules = listOf(ScheduleRule.EveryNDays(2)),
                times = listOf(ImportedMedication.DEFAULT_TIME),
                warnings = warnings.distinct(),
                matchRange = match.range
            )
        }

        val weekdayMatches = weekdayTokenRegex.findAll(line).toList()
        if (weekdayMatches.isNotEmpty()) {
            val rules = weekdayMatches.mapNotNull { mapWeekDay(it.groupValues[1]) }
                .distinct()
                .map { ScheduleRule.Weekly(it) }
            if (rules.isNotEmpty()) {
                val doseMatch = leadingDoseUnitRegex.find(line)
                val doseText = doseMatch?.let { normalizeDose(it.groupValues[1]) }?.ifBlank { "1" } ?: "1"
                val rawUnit = doseMatch?.groupValues?.get(2)
                val warnings = mutableListOf<MedicationImportWarning>()
                val unit = resolveUnit(rawUnit, fallbackNameLine ?: line, warnings)
                val start = doseMatch?.range?.first ?: weekdayMatches.first().range.first
                return ParsedPosology(
                    doseText = doseText,
                    unit = unit,
                    scheduleRules = rules,
                    times = listOf(ImportedMedication.DEFAULT_TIME),
                    warnings = warnings.distinct(),
                    matchRange = start..weekdayMatches.last().range.last
                )
            }
        }

        weeklyFrequencyRegex.find(line)?.let { match ->
            val doseText = match.groupValues[1].takeIf { it.isNotBlank() }?.let(::normalizeDose) ?: "1"
            val rawUnit = match.groupValues[2].takeIf { it.isNotBlank() }
            val warnings = mutableListOf<MedicationImportWarning>()
            val unit = resolveUnit(rawUnit, fallbackNameLine ?: line, warnings)
            return ParsedPosology(
                doseText = doseText,
                unit = unit,
                scheduleRules = listOf(ScheduleRule.EveryNDays(7)),
                times = listOf(ImportedMedication.DEFAULT_TIME),
                warnings = warnings.distinct(),
                matchRange = match.range
            )
        }

        monthlyFrequencyRegex.find(line)?.let { match ->
            val doseText = match.groupValues[1].takeIf { it.isNotBlank() }?.let(::normalizeDose) ?: "1"
            val rawUnit = match.groupValues[2].takeIf { it.isNotBlank() }
            val warnings = mutableListOf(MedicationImportWarning.INTERVAL_NOT_SUPPORTED)
            val unit = resolveUnit(rawUnit, fallbackNameLine ?: line, warnings)
            return ParsedPosology(
                doseText = doseText,
                unit = unit,
                scheduleRules = listOf(ScheduleRule.EveryNDays(30)),
                times = listOf(ImportedMedication.DEFAULT_TIME),
                warnings = warnings.distinct(),
                matchRange = match.range
            )
        }

        return null
    }

    private fun parseMoments(line: String, fallbackNameLine: String?): ParsedPosology? {
        val matches = momentRegex.findAll(line).toList()
        if (matches.isEmpty()) return null

        val times = matches.mapNotNull { mapMomentToTime(it.groupValues[3]) }.distinct().sorted()
        if (times.isEmpty()) return null

        val first = matches.first()
        val doseText = first.groupValues[1].takeIf { it.isNotBlank() }?.let(::normalizeDose) ?: "1"
        val rawUnit = first.groupValues[2].takeIf { it.isNotBlank() }
        val warnings = mutableListOf(MedicationImportWarning.ESTIMATED_TIME)
        val unit = resolveUnit(rawUnit, fallbackNameLine ?: line, warnings)

        val (rules, intervalWarning) = parseTrailingFrequency(line)
        if (intervalWarning) warnings += MedicationImportWarning.INTERVAL_NOT_SUPPORTED

        return ParsedPosology(
            doseText = doseText,
            unit = unit,
            scheduleRules = rules,
            times = times,
            warnings = warnings.distinct(),
            matchRange = first.range.first..matches.last().range.last,
            hasExplicitDose = first.groupValues[1].isNotBlank()
        )
    }

    private fun parseDcePattern(line: String, fallbackNameLine: String?): ParsedPosology? {
        val match = dcePatternRegex.find(line) ?: return null
        val slots = listOfNotNull(
            match.groupValues[1].takeIf { it.isNotBlank() },
            match.groupValues[2].takeIf { it.isNotBlank() },
            match.groupValues[3].takeIf { it.isNotBlank() },
            match.groupValues[4].takeIf { it.isNotBlank() }
        )
        if (slots.size !in 3..4) return null

        val slotTimes = listOf(
            LocalTime.of(9, 0),
            LocalTime.of(14, 0),
            LocalTime.of(21, 0),
            LocalTime.of(23, 0)
        )

        val parsedValues = slots.map { normalizeDose(it).toDoubleOrNull() }
        if (parsedValues.any { it == null || it > 20.0 }) return null

        val warnings = mutableListOf<MedicationImportWarning>()
        val unit = resolveUnit(null, fallbackNameLine ?: line, warnings)

        val positivePairs = parsedValues.mapIndexedNotNull { index, value ->
            if (value != null && value > 0.0) slotTimes[index] to normalizeDose(slots[index]) else null
        }

        if (positivePairs.isEmpty()) {
            warnings += MedicationImportWarning.AS_NEEDED
            warnings += MedicationImportWarning.NO_SCHEDULE
            return ParsedPosology(
                doseText = "1",
                unit = unit,
                scheduleRules = listOf(ScheduleRule.EveryNDays(1)),
                times = emptyList(),
                warnings = warnings.distinct(),
                matchRange = match.range
            )
        }

        val distinctDoses = positivePairs.map { it.second }.distinct()
        if (distinctDoses.size > 1) {
            warnings += MedicationImportWarning.UNEQUAL_DOSES
        }

        return ParsedPosology(
            doseText = positivePairs.first().second,
            unit = unit,
            scheduleRules = listOf(ScheduleRule.EveryNDays(1)),
            times = positivePairs.map { it.first },
            warnings = warnings.distinct(),
            matchRange = match.range
        )
    }

    private fun parsePrn(line: String, fallbackNameLine: String?): ParsedPosology? {
        val match = prnRegex.find(line) ?: return null
        val warnings = mutableListOf(
            MedicationImportWarning.AS_NEEDED,
            MedicationImportWarning.NO_SCHEDULE
        )
        val unit = resolveUnit(null, fallbackNameLine ?: line, warnings)
        return ParsedPosology(
            doseText = "1",
            unit = unit,
            scheduleRules = listOf(ScheduleRule.EveryNDays(1)),
            times = emptyList(),
            warnings = warnings.distinct(),
            matchRange = match.range
        )
    }

    private fun parseTrailingFrequency(line: String): Pair<List<ScheduleRule>, Boolean> {
        val match = trailingFreqRegex.find(line) ?: return listOf(ScheduleRule.EveryNDays(1)) to false
        val days = match.groupValues[1].toIntOrNull()
        val weeks = match.groupValues[2].toIntOrNull()
        val months = match.groupValues[3].toIntOrNull()
        val totalDays = when {
            days != null -> days
            weeks != null -> weeks * 7
            months != null -> months * 30
            else -> 1
        }
        return if (totalDays in MIN_INTERVAL_DAYS..MAX_INTERVAL_DAYS) {
            listOf(ScheduleRule.EveryNDays(totalDays)) to (months != null)
        } else {
            listOf(ScheduleRule.EveryNDays(1)) to true
        }
    }

    fun normalizeDose(raw: String): String {
        val compact = raw.replace(" ", "")
        if ('/' in compact) {
            val parts = compact.split('/')
            val numerator = parts.getOrNull(0)?.replace(',', '.')?.toDoubleOrNull()
            val denominator = parts.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull()
            if (numerator == null || denominator == null || denominator == 0.0) {
                return ""
            }
            val value = numerator / denominator
            if (!value.isFinite() || value <= 0.0) return ""
            return formatDouble(value)
        }
        val numeric = compact.replace(',', '.').toDoubleOrNull() ?: return compact.replace(',', '.').trim()
        return formatDouble(numeric)
    }

    private fun formatDouble(value: Double): String {
        val rounded = round(value * 100.0) / 100.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.ROOT, "%.2f", rounded)
                .trimEnd('0')
                .trimEnd('.')
        }
    }

    fun timesForHours(hours: Int): List<LocalTime> = when (hours) {
        4 -> listOf(
            LocalTime.of(0, 0),
            LocalTime.of(4, 0),
            LocalTime.of(8, 0),
            LocalTime.of(12, 0),
            LocalTime.of(16, 0),
            LocalTime.of(20, 0)
        )

        6 -> listOf(
            LocalTime.of(6, 0),
            LocalTime.of(12, 0),
            LocalTime.of(18, 0),
            LocalTime.of(0, 0)
        )

        8 -> listOf(
            LocalTime.of(8, 0),
            LocalTime.of(16, 0),
            LocalTime.of(0, 0)
        )

        12 -> listOf(
            LocalTime.of(9, 0),
            LocalTime.of(21, 0)
        )

        else -> listOf(ImportedMedication.DEFAULT_TIME)
    }

    fun resolveUnit(
        rawUnit: String?,
        nameContext: String?,
        warnings: MutableList<MedicationImportWarning>
    ): DoseUnit {
        val cleaned = rawUnit?.trim()?.trimEnd('.')
        if (!cleaned.isNullOrBlank()) {
            unitFor(cleaned)?.let { return it }
            warnings += MedicationImportWarning.UNKNOWN_UNIT
            return DoseUnit.Standard.DOSE
        }
        return inferUnitFromName(nameContext) ?: DoseUnit.Standard.DOSE
    }

    fun unitFor(raw: String): DoseUnit? {
        val value = raw.trim().trimEnd('.').uppercase(Locale.ROOT)
        return when {
            value.startsWith("PULSACION") || value.startsWith("PULSACIÓN") -> DoseUnit.Standard.PULSE
            value.startsWith("PULVERIZ") || value.startsWith("PUFF") || value.startsWith("INHALAC") ->
                DoseUnit.Standard.PUFF
            value.startsWith("DOSIS") || value.startsWith("UNITAT") || value.startsWith("UNIDAD") ||
                value == "UD" || value == "UDS" || value == "KIT" -> DoseUnit.Standard.DOSE
            value.startsWith("COMPRIMID") || value.startsWith("COMPRIMIT") ||
                value == "COMP" || value == "CPR" -> DoseUnit.Standard.TABLET
            value.startsWith("CÁPSUL") || value.startsWith("CAPSUL") || value == "CAPS" || value == "CAP" ->
                DoseUnit.Standard.CAPSULE
            value.startsWith("PASTILLA") -> DoseUnit.Standard.PILL
            value.startsWith("SOBRE") -> DoseUnit.Standard.SACHET
            value.startsWith("PARCHE") -> DoseUnit.Standard.PATCH
            value.startsWith("GOTA") || value == "GT" || value == "GTS" -> DoseUnit.Standard.DROP
            value.startsWith("INYECC") || value.startsWith("PLUMA") || value.startsWith("JERINGA") ->
                DoseUnit.Standard.INJECTION
            value.startsWith("VIAL") -> DoseUnit.Standard.VIAL
            value.startsWith("AMPOLLA") -> DoseUnit.Standard.AMPULE
            value.startsWith("SUPOSITOR") -> DoseUnit.Standard.SUPPOSITORY
            value.startsWith("ÓVULO") || value.startsWith("OVULO") -> DoseUnit.Standard.PESSARY
            value.startsWith("APLICACI") -> DoseUnit.Standard.APPLICATION
            value.startsWith("SPRAY") -> DoseUnit.Standard.SPRAY
            value.startsWith("CUCHARADITA") -> DoseUnit.Standard.TEASPOON
            value.startsWith("CUCHARADA") -> DoseUnit.Standard.TABLESPOON
            value == "ML" -> DoseUnit.Standard.ML
            value == "MG" -> DoseUnit.Standard.MG
            value == "MCG" || value == "UG" || value == "ΜG" -> DoseUnit.Standard.MCG
            value == "G" -> DoseUnit.Standard.G
            value == "UI" || value == "IU" -> DoseUnit.Standard.IU
            else -> null
        }
    }

    fun inferUnitFromName(nameLine: String?): DoseUnit? {
        if (nameLine.isNullOrBlank()) return null
        val upper = nameLine.uppercase(Locale.ROOT)
        return when {
            "COMPRIMID" in upper || Regex("\\bCOMP\\.?\\b").containsMatchIn(upper) -> DoseUnit.Standard.TABLET
            "CÁPSUL" in upper || "CAPSUL" in upper || Regex("\\bCAPS?\\.?\\b").containsMatchIn(upper) ->
                DoseUnit.Standard.CAPSULE
            "SOBRE" in upper -> DoseUnit.Standard.SACHET
            "PULVERIZ" in upper || "INHALAC" in upper -> DoseUnit.Standard.PUFF
            "COLIRIO" in upper || "GOTAS" in upper -> DoseUnit.Standard.DROP
            "JARABE" in upper || "SOLUCIÓN" in upper || "SOLUCION" in upper || "SUSP" in upper ->
                DoseUnit.Standard.ML
            "PARCHE" in upper -> DoseUnit.Standard.PATCH
            "INYECT" in upper || "PLUMA" in upper || "JERINGA" in upper -> DoseUnit.Standard.INJECTION
            "AMPOLLA" in upper -> DoseUnit.Standard.AMPULE
            "VIAL" in upper -> DoseUnit.Standard.VIAL
            "SUPOSITOR" in upper -> DoseUnit.Standard.SUPPOSITORY
            "ÓVULO" in upper || "OVULO" in upper -> DoseUnit.Standard.PESSARY
            else -> null
        }
    }

    private fun mapMomentToTime(raw: String): LocalTime? = when (raw.lowercase(Locale.ROOT).trim()) {
        "ayunas" -> LocalTime.of(8, 0)
        "desayuno", "mañana", "manana", "matí", "mati", "almuerzo" -> LocalTime.of(9, 0)
        "comida", "mediodía", "mediodia", "dinar" -> LocalTime.of(14, 0)
        "merienda", "tarde", "berenar" -> LocalTime.of(18, 0)
        "cena", "sopar" -> LocalTime.of(21, 0)
        "noche", "nit", "acostarse", "antes de dormir" -> LocalTime.of(23, 0)
        else -> null
    }

    private fun mapWeekDay(raw: String): WeekDay? = when (raw.lowercase(Locale.ROOT)) {
        "lunes", "luns", "dilluns" -> WeekDay.MONDAY
        "martes", "dimarts" -> WeekDay.TUESDAY
        "miércoles", "miercoles", "mércores", "mercores", "dimecres" -> WeekDay.WEDNESDAY
        "jueves", "xoves", "dijous" -> WeekDay.THURSDAY
        "viernes", "venres", "divendres" -> WeekDay.FRIDAY
        "sábado", "sabado", "dissabte" -> WeekDay.SATURDAY
        "domingo", "diumenge" -> WeekDay.SUNDAY
        else -> null
    }
}
