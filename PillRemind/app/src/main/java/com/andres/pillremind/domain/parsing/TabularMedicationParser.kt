package com.andres.pillremind.domain.parsing

import com.andres.pillremind.domain.model.ImportedMedication
import com.andres.pillremind.domain.model.MedicationImportWarning
import com.andres.pillremind.domain.model.ScheduleRule
import java.time.LocalTime
import java.util.Locale

/**
 * Parser especializado en hojas de medicación con estructura tabular
 * (columnas separadas por `\t` o `|`), como Asturias, Murcia, CatSalut o Sacyl.
 */
internal object TabularMedicationParser {

    private val asturiasHeaderRegex = Regex(
        "(?iu)(?:denominaci[óo]n|medicamento).*\\b(?:cant\\.?|cantidad)\\b.*\\b(?:per[íi]odo|periodo|int\\.?|intervalo)\\b"
    )
    private val asturiasRowRegex = Regex(
        "^(.+?)\\t([CA])\\t(\\d+(?:[.,]\\d+)?)\\t(\\d+)\\t(Horas?|d[íi]as?)\\t([01]\\s+[01]\\s+[01]\\s+[01])(?:\\t.*)?$",
        RegexOption.IGNORE_CASE
    )
    private val headerNameCol = Regex("(?iu)\\b(?:medicament[oa]?|f[áa]rmaco|denominaci[óo]n|principio\\s+activo)\\b")
    private val headerPosologyCol = Regex("(?iu)\\b(?:posolog[íi]a|pauta|dosi(?:s)?\\s+i\\s+freq[üu][èe]ncia|dosis)\\b")
    private val headerCommentsCol = Regex("(?iu)\\b(?:comentaris|comentarios|observaciones|instrucciones)\\b")

    private val slotTimes = listOf(
        LocalTime.of(9, 0),
        LocalTime.of(14, 0),
        LocalTime.of(21, 0),
        LocalTime.of(23, 0)
    )

    fun parse(
        lines: List<String>,
        sectionClassifier: (String) -> SectionKind?,
        nameCleaner: (String) -> String,
        strengthExtractor: (String) -> String?
    ): List<ImportedMedication> {
        val hasTabularRows = lines.any { '\t' in it || asturiasHeaderRegex.containsMatchIn(it) }
        if (!hasTabularRows) return emptyList()

        val results = mutableListOf<ImportedMedication>()
        var section = SectionKind.ACUTE
        var nameColIdx = -1
        var posologyColIdx = -1
        var commentsColIdx = -1

        for (rawLine in lines) {
            val detectedSection = sectionClassifier(rawLine)
            if (detectedSection != null) {
                section = detectedSection
                continue
            }

            if (section == SectionKind.IGNORED) continue

            val tabLine = if ('|' in rawLine && '\t' !in rawLine) {
                rawLine.split('|').joinToString("\t") { it.trim() }
            } else {
                rawLine
            }

            asturiasRowRegex.find(tabLine)?.let { match ->
                val rawDenomination = match.groupValues[1]
                    .split('\t')
                    .lastOrNull { it.isNotBlank() }
                    .orEmpty()
                val rawName = PdfDocumentNormalizer.stripInlineNoise(rawDenomination)
                val name = nameCleaner(rawName)
                if (name.isNotBlank()) {
                    val isChronic = match.groupValues[2].equals("C", ignoreCase = true)
                    val doseText = PosologyParser.normalizeDose(match.groupValues[3])
                    val periodValue = match.groupValues[4].toIntOrNull() ?: 0
                    val unitToken = match.groupValues[5].lowercase(Locale.ROOT)
                    val indicators = match.groupValues[6].trim().split(Regex("\\s+")).map { it == "1" }

                    val indicatorTimes = indicators.mapIndexedNotNull { idx, active ->
                        if (active && idx < slotTimes.size) slotTimes[idx] else null
                    }

                    val warnings = mutableListOf<MedicationImportWarning>()
                    val unit = PosologyParser.resolveUnit(null, rawName, warnings)

                    val everyNDays: Int
                    val effectiveTimes: List<LocalTime>
                    when {
                        section == SectionKind.PRN || periodValue <= 0 -> {
                            everyNDays = 1
                            effectiveTimes = emptyList()
                            warnings += MedicationImportWarning.AS_NEEDED
                            warnings += MedicationImportWarning.NO_SCHEDULE
                        }

                        indicatorTimes.isNotEmpty() -> {
                            everyNDays = when {
                                unitToken.startsWith("hora") -> (periodValue / 24).coerceIn(1, 365)
                                else -> periodValue.coerceIn(1, 365)
                            }
                            warnings += MedicationImportWarning.ESTIMATED_TIME
                            effectiveTimes = indicatorTimes
                        }

                        unitToken.startsWith("hora") && periodValue in setOf(4, 6, 8, 12, 24) -> {
                            everyNDays = 1
                            effectiveTimes = PosologyParser.timesForHours(periodValue)
                        }

                        unitToken.startsWith("hora") &&
                            periodValue > 24 &&
                            periodValue % 24 == 0 &&
                            (periodValue / 24) in 1..365 -> {
                            everyNDays = periodValue / 24
                            effectiveTimes = listOf(ImportedMedication.DEFAULT_TIME)
                        }

                        !unitToken.startsWith("hora") && periodValue in 1..365 -> {
                            everyNDays = periodValue
                            effectiveTimes = listOf(ImportedMedication.DEFAULT_TIME)
                        }

                        else -> {
                            everyNDays = 1
                            effectiveTimes = listOf(ImportedMedication.DEFAULT_TIME)
                            warnings += MedicationImportWarning.INTERVAL_NOT_SUPPORTED
                        }
                    }

                    results += ImportedMedication(
                        name = name,
                        doseText = doseText.ifBlank { "1" },
                        unit = unit,
                        everyNDays = everyNDays,
                        scheduleRules = listOf(ScheduleRule.EveryNDays(everyNDays)),
                        times = effectiveTimes,
                        isChronic = isChronic,
                        strengthText = strengthExtractor(rawName),
                        warnings = warnings.distinct()
                    )
                }
                continue
            }

            val cols = tabLine.split('\t').map { it.trim() }
            if (cols.size >= 2) {
                val nIdx = cols.indexOfFirst { headerNameCol.containsMatchIn(it) }
                val pIdx = cols.indexOfFirst { headerPosologyCol.containsMatchIn(it) }
                if (nIdx >= 0 && pIdx >= 0) {
                    nameColIdx = nIdx
                    posologyColIdx = pIdx
                    commentsColIdx = cols.indexOfFirst { headerCommentsCol.containsMatchIn(it) }
                    continue
                }
            }

            if (nameColIdx >= 0 && posologyColIdx >= 0 && cols.size > maxOf(nameColIdx, posologyColIdx)) {
                val rawName = PdfDocumentNormalizer.stripInlineNoise(cols[nameColIdx])
                val name = nameCleaner(rawName)
                if (name.isBlank() || rawName.length < 3) continue

                val posologyCell = cols[posologyColIdx]
                val commentsCell = cols.getOrNull(commentsColIdx).orEmpty()
                val parsed = PosologyParser.parse(posologyCell, rawName)
                    ?: PosologyParser.parse(commentsCell, rawName)

                if (parsed != null) {
                    val warnings = parsed.warnings.toMutableList()
                    val times = if (section == SectionKind.PRN) {
                        warnings += MedicationImportWarning.AS_NEEDED
                        warnings += MedicationImportWarning.NO_SCHEDULE
                        emptyList()
                    } else {
                        parsed.times
                    }
                    results += ImportedMedication(
                        name = name,
                        doseText = parsed.doseText,
                        unit = parsed.unit,
                        everyNDays = parsed.everyNDays,
                        scheduleRules = parsed.scheduleRules,
                        times = times,
                        isChronic = section == SectionKind.CHRONIC,
                        strengthText = strengthExtractor(rawName),
                        warnings = warnings.distinct()
                    )
                }
            }
        }

        return results
    }
}

internal enum class SectionKind {
    CHRONIC,
    ACUTE,
    PRN,
    IGNORED
}
