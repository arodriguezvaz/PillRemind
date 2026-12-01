package com.andres.pillremind.domain.parsing

import kotlin.math.abs

internal data class CandidateLine(
    val text: String,
    val box: OcrLine?
)

internal data class NameGuess(
    val name: String?,
    val candidates: List<String>,
    val confident: Boolean
)

/**
 * Selecciona y puntúa los candidatos a nombre comercial extraídos del OCR de una caja.
 *
 * Con geometría, la altura de la línea es la señal principal y se penalizan los textos
 * pequeños en la franja superior (marca, logo). Sin geometría se conserva el orden de
 * aparición.
 */
internal object BoxNameScorer {

    private val whitespace = Regex("\\s+")

    private val trailingNamePunctuation = Regex("[\\s\\d().,\\-'\"’‘“”´`*+;:!?]+$")

    /**
     * Palabras que describen el producto o el envase, no su nombre comercial.
     * Se filtran solo cuando toda la línea es un descriptor; una mezcla como
     * "MABOdol CBD" se conserva.
     */
    private val genericNameWords = setOf(
        "CANNABIDIOL", "CBD", "THC", "SIN", "SABOR", "HIDRÓFILA",
        "HIDROFILA", "FÍSICA", "FISICA", "AROMA"
    )

    private const val MAX_NAME_CANDIDATES = 3
    private const val MIN_NAME_SCORE = 0.10f
    private const val NAME_MARGIN = 1.25f
    private const val TOP_BAND = 0.18f
    private const val TOP_BAND_MAX_HEIGHT = 0.09f
    private const val TOP_PENALTY = 0.4f
    private const val TRADEMARK_BONUS = 1.2f

    private data class ScoredName(
        val name: String,
        val score: Float,
        val inTopBand: Boolean
    )

    /**
     * Elige el nombre y calcula si hay suficiente confianza para rellenarlo.
     */
    fun pickName(
        lines: List<CandidateLine>,
        strengthMatch: MatchResult?,
        strengthValues: Set<String>,
        intakeMatch: MatchResult?,
        formWords: List<String>,
        matchesFormWord: (String, String) -> Boolean,
        requireGeometry: Boolean
    ): NameGuess {
        val candidates = lines.filter { line ->
            val text = line.text
            text.length in 3..40 &&
                text.any(Char::isLetter) &&
                text.firstOrNull()?.isLowerCase() != true &&
                !text.trimEnd().endsWith(".") &&
                text.count(Char::isWhitespace) <= 4 &&
                !isGenericNameLine(text) &&
                strengthValues.none { text.contains(it, true) } &&
                formWords.none { matchesFormWord(text, it) } &&
                (intakeMatch == null || !text.contains(intakeMatch.value, true))
        }

        val hasGeometry = lines.any { it.box != null }

        if (candidates.isEmpty()) {
            val fallback = strengthMatch
                ?.let { strengthLinePrefix(lines.map { it.text }, it.value) }
                ?.takeIf { text ->
                    text.length in 3..40 &&
                        text.any(Char::isLetter) &&
                        formWords.none { matchesFormWord(text, it) }
                }
                ?.let(::cleanName)
                ?.takeIf { it.isNotBlank() }
            val fallbackLine = strengthMatch?.let { match ->
                lines.firstOrNull { it.text.contains(match.value, true) }
            }
            val fallbackScore = fallbackLine?.let { nameScore(it) } ?: 0f
            val fallbackTopBand = fallbackLine?.box?.top
                ?.let { it < TOP_BAND } == true
            val confident = if (requireGeometry) {
                fallback != null &&
                    fallbackLine?.box != null &&
                    fallbackScore >= MIN_NAME_SCORE &&
                    !fallbackTopBand &&
                    !isGenericNameLine(fallback)
            } else {
                fallback != null
            }
            return NameGuess(
                name = if (confident) fallback else null,
                candidates = listOfNotNull(fallback),
                confident = confident
            )
        }

        if (!hasGeometry) {
            val chosen = candidates.firstOrNull { it.text.contains('®') }
                ?: candidates.first()
            val names = candidates
                .mapNotNull { cleanName(it.text).takeIf(String::isNotBlank) }
                .distinctBy { it.lowercase() }
                .take(MAX_NAME_CANDIDATES)
            val name = cleanName(chosen.text).takeIf { it.isNotBlank() }
            return NameGuess(
                name = if (requireGeometry) null else name,
                candidates = names,
                confident = !requireGeometry && name != null
            )
        }

        val scored = candidates
            .mapNotNull { line ->
                val name = cleanName(line.text)
                if (name.isBlank()) {
                    null
                } else {
                    ScoredName(
                        name = name,
                        score = nameScore(line),
                        inTopBand = line.box?.top?.let { it < TOP_BAND } == true
                    )
                }
            }
            .sortedByDescending { it.score }
            .distinctBy { it.name.lowercase() }

        if (scored.isEmpty()) {
            return NameGuess(null, emptyList(), confident = false)
        }

        val best = scored.first()
        val second = scored.getOrNull(1)
        val confident = best.score >= MIN_NAME_SCORE &&
            !best.inTopBand &&
            (second == null || best.score >= second.score * NAME_MARGIN)

        return NameGuess(
            name = if (confident) best.name else null,
            candidates = scored.take(MAX_NAME_CANDIDATES).map { it.name },
            confident = confident
        )
    }

    /**
     * Puntuación orientativa del nombre. La altura manda; el área y la
     * centralidad desempatan. Los valores son deliberadamente conservadores:
     * es preferible enseñar candidatos a rellenar un nombre incorrecto.
     */
    fun nameScore(line: CandidateLine): Float {
        val box = line.box ?: return 0f
        val height = box.height
        val area = box.width * height
        val centrality = 1f - abs(box.centerY - 0.5f)
        val topPenalty = if (box.top < TOP_BAND && height < TOP_BAND_MAX_HEIGHT) {
            TOP_PENALTY
        } else {
            1f
        }
        val trademark = if (line.text.contains('®')) TRADEMARK_BONUS else 1f
        return (height * 2.5f + area * 0.5f + centrality * 0.2f) *
            topPenalty *
            trademark
    }

    fun isGenericNameLine(text: String): Boolean {
        val words = text
            .split(whitespace)
            .map { it.trim(' ', ',', '.', '-', '®').uppercase() }
            .filter { it.isNotBlank() }
        return words.isNotEmpty() && words.all { it in genericNameWords }
    }

    fun cleanName(line: String): String =
        line
            .replace("®", "")
            .replace(trailingNamePunctuation, "")
            .trim()

    private fun strengthLinePrefix(lines: List<String>, strengthValue: String): String? {
        val line = lines.firstOrNull { it.contains(strengthValue, true) } ?: return null
        return line.substringBefore(strengthValue, "").trim().takeIf { it.isNotBlank() }
    }
}
