package com.andres.pillremind.domain.parsing

import com.andres.pillremind.domain.model.DoseUnit

/**
 * Campos que se pueden extraer del OCR de la caja de un medicamento.
 *
 * No es un modelo persistente: solo alimenta la pantalla de revisión.
 */
data class BoxFields(
    val name: String? = null,
    val nameCandidates: List<String> = emptyList(),
    val nameConfident: Boolean = true,
    val strengthDoseText: String? = null,
    val strengthUnit: DoseUnit? = null,
    val strengthText: String? = null,
    val presentationText: String? = null,
    val form: String? = null,
    val intakeDoseText: String? = null,
    val intakeUnit: DoseUnit? = null
)

/**
 * Parser heurístico del texto de la cara frontal de una caja.
 *
 * No pretende ser perfecto: busca el nombre, la concentración y la forma
 * farmacéutica, y deja el resto para la revisión manual. Cuando recibe la
 * geometría que devuelve el OCR, elige el nombre por tamaño y posición en lugar
 * de por orden de aparición.
 */
object BoxTextParser {

    private val noise = Regex(
        "(?i)(?:\\b(?:lote|lot|exp|cad|cn|pc|sn|prospecto|vía|via|fabric|registro|" +
            "certificado|dirección|direccion|tel|farmacéutico|farmaceutico|" +
            "laboratorio|EFG|ORGANON|SIDUS|SANDOZ|NOVARTIS|STADA|" +
            "ASTRAZENECA|CINFA|NORMON|conservar|agitar|leer|medicamento)\\b|" +
            "\\bS\\.?A\\.?(?!\\w))"
    )

    private val intake = Regex(
        "(?i)(\\d+)\\s*(comprimidos?|cápsulas?|capsulas?|sobres?|parches?|" +
            "puffs?|pulverizaciones?|gotas?|inyecciones?|viales?|ampollas?)"
    )

    /**
     * Contexto que convierte un recuento en una pauta. Sin él, "20
     * comprimidos" se interpreta como tamaño del envase, no como toma.
     */
    private val intakeContext = Regex(
        "(?i)\\b(cada|tomar|tome|dosis|posolog|administr|al d[ií]a|" +
            "horas?|d[ií]as?|v[ií]a|antes|despu[eé]s)\\b"
    )

    /**
     * Expresiones que preceden al tamaño del envase y descartan que el número
     * siguiente sea una toma, aunque en la misma línea haya texto de pauta.
     */
    private val packSizePrefix = Regex(
        "(?i)(?:envase\\s+(?:con|de)|caja\\s+(?:con|de)|contiene|" +
            "frasco\\s+(?:con|de)|bl[ií]ster(?:es)?\\s+(?:con|de)|" +
            "estuche\\s+(?:con|de)|tubo\\s+(?:con|de)|bolsa\\s+(?:con|de))\\s*$"
    )

    private val sobreForm = Regex(
        "(?i)\\bsobres?\\b(?!\\s+(?:la|el|los|las|un|una|su|sus|piel|mucosas?|heridas?|zonas?|ojos?)\\b)"
    )

    private val countableFormUnits = setOf(
        DoseUnit.Standard.TABLET, DoseUnit.Standard.CAPSULE, DoseUnit.Standard.SACHET,
        DoseUnit.Standard.PATCH, DoseUnit.Standard.SUPPOSITORY,
        DoseUnit.Standard.INJECTION, DoseUnit.Standard.VIAL, DoseUnit.Standard.AMPULE,
        DoseUnit.Standard.PUFF
    )

    /**
     * Orden de prioridad: las formas más específicas primero. Así
     * "suspensión para pulverización nasal" se queda con pulverización y no
     * con suspensión.
     */
    private val formWords = listOf(
        "pulveriz", "comprim", "cápsul", "capsul", "sobre", "parche",
        "supositor", "inyect", "gota", "vial", "ampolla", "polvo",
        "granulado", "suspens", "soluc", "jarabe"
    )

    /**
     * Analiza el texto completo de la caja sin geometría.
     *
     * Es el modo que usan los tests y las fuentes de texto que no conservan
     * posiciones. Mantiene el comportamiento anterior.
     */
    fun parse(text: String): BoxFields = parse(text, emptyList(), requireGeometry = false)

    /**
     * Analiza el resultado del OCR conservando la posición de cada línea.
     *
     * Si ML Kit no devuelve geometría, el nombre no se da por seguro: se
     * ofrecen los candidatos y el usuario decide.
     */
    fun parse(ocr: OcrResult): BoxFields =
        parse(ocr.text, ocr.lines, requireGeometry = true)

    internal fun parse(
        text: String,
        lines: List<OcrLine>,
        requireGeometry: Boolean
    ): BoxFields {
        val allLines = buildLines(text, lines)
        val useful = allLines.filterNot { isNoise(it.text) }
        val usefulText = useful.map { it.text }

        val strengthMatches = useful.flatMap { line ->
            DoseUnitNormalizer.strengthRegex.findAll(line.text)
                .map { match -> StrengthMatch(match, line) }
                .toList()
        }
        val concentration = strengthMatches.firstOrNull {
            !isMillilitre(it.match.groupValues[2])
        }
        val volume = strengthMatches.firstOrNull {
            isMillilitre(it.match.groupValues[2])
        }
        val strengthMatch = concentration?.match
        val strengthLine = concentration?.line?.text
        val presentationText = volume
            ?.takeIf { !it.line.text.contains('/') }
            ?.let { formatPresentation(it.match) }

        val formLine = formWords.firstNotNullOfOrNull { word ->
            usefulText.firstOrNull { line -> matchesFormWord(line, word) }
        }
        val form = formLine?.let(::canonicalForm)

        val explicitIntakeMatch = useful.firstNotNullOfOrNull { line ->
            findExplicitIntakeOnLine(line.text)?.let { match -> match to line }
        }
        val explicitIntake = explicitIntakeMatch?.first?.let {
            it.groupValues[1] to mapIntakeUnit(it.groupValues[2])
        }
        val impliedIntake = when {
            form == "pulverización" -> "1" to DoseUnit.Standard.PUFF
            form == "comprimidos" -> "1" to DoseUnit.Standard.TABLET
            form == "cápsulas" -> "1" to DoseUnit.Standard.CAPSULE
            form == "sobres" -> "1" to DoseUnit.Standard.SACHET
            form == "parches" -> "1" to DoseUnit.Standard.PATCH
            form == "supositorios" -> "1" to DoseUnit.Standard.SUPPOSITORY
            form == "inyecciones" -> "1" to DoseUnit.Standard.INJECTION
            else -> null
        }
        val intakePair = explicitIntake ?: impliedIntake

        val nameGuess = BoxNameScorer.pickName(
            lines = useful,
            strengthMatch = strengthMatch,
            strengthValues = strengthMatches.map { it.match.value }.toSet(),
            intakeMatch = explicitIntakeMatch?.first,
            formWords = formWords,
            matchesFormWord = ::matchesFormWord,
            requireGeometry = requireGeometry
        )

        return BoxFields(
            name = nameGuess.name,
            nameCandidates = nameGuess.candidates,
            nameConfident = nameGuess.confident,
            strengthDoseText = strengthMatch?.groupValues?.get(1)
                ?.let(DoseUnitNormalizer::normalizeNumber),
            strengthUnit = strengthMatch?.groupValues?.get(2)
                ?.let(DoseUnitNormalizer::normalizeUnit),
            strengthText = when {
                strengthMatch == null -> null
                strengthLine?.contains('/') == true -> {
                    val start = strengthLine.indexOf(
                        strengthMatch.value,
                        ignoreCase = true
                    )
                    if (start > 0) strengthLine.substring(start).trim() else strengthLine
                }
                else -> strengthMatch.value
            },
            presentationText = presentationText,
            form = form,
            intakeDoseText = intakePair?.first,
            intakeUnit = intakePair?.second
        )
    }

    /**
     * Combina las líneas con geometría con las que solo están en el texto.
     *
     * ML Kit puede descartar el `boundingBox` de una línea; en ese caso no se
     * debe perder el texto, solo la puntuación geométrica de esa línea.
     */
    private fun buildLines(text: String, lines: List<OcrLine>): List<CandidateLine> {
        val textLines = text.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (lines.isEmpty()) {
            return textLines.map { CandidateLine(it, null) }
        }

        val result = mutableListOf<CandidateLine>()
        val seen = mutableSetOf<String>()
        lines.forEach { line ->
            val value = line.text.trim()
            if (value.isNotBlank() && seen.add(value)) {
                result.add(CandidateLine(value, line))
            }
        }
        textLines.forEach { line ->
            if (seen.add(line)) {
                result.add(CandidateLine(line, null))
            }
        }
        return result
    }

    private fun isNoise(line: String): Boolean {
        if (line.length > 80) return true
        if (noise.containsMatchIn(line)) return true
        if (line.count(Char::isDigit) > line.length / 2 &&
            !DoseUnitNormalizer.strengthRegex.containsMatchIn(line)
        ) {
            return true
        }
        if (line.startsWith("Cada ", ignoreCase = true)) return true
        if (line.startsWith("Fórmula", ignoreCase = true) ||
            line.startsWith("Formula", ignoreCase = true)
        ) {
            return true
        }
        return false
    }

    /**
     * Busca una toma explícita en [line], descartando los recuentos precedidos
     * por texto de tamaño de envase y eligiendo el más cercano al contexto de
     * posología cuando aparecen varios en la misma línea.
     */
    private fun findExplicitIntakeOnLine(line: String): MatchResult? {
        val contexts = intakeContext.findAll(line).toList()
        val hasContext = contexts.isNotEmpty()

        val candidates = intake.findAll(line)
            .filter { match ->
                val prefix = line.substring(0, match.range.first)
                if (packSizePrefix.containsMatchIn(prefix)) return@filter false
                val unit = mapIntakeUnit(match.groupValues[2])
                unit !in countableFormUnits || hasContext
            }
            .toList()

        if (candidates.isEmpty()) return null
        if (!hasContext || candidates.size == 1) return candidates.first()

        return candidates.minByOrNull { distanceToContext(it, contexts) }
    }

    private fun distanceToContext(match: MatchResult, contexts: List<MatchResult>): Int =
        contexts.minOf { ctx ->
            when {
                match.range.last < ctx.range.first -> ctx.range.first - match.range.last
                ctx.range.last < match.range.first -> match.range.first - ctx.range.last
                else -> 0
            }
        }

    private fun matchesFormWord(line: String, word: String): Boolean =
        if (word == "sobre") {
            sobreForm.containsMatchIn(line)
        } else {
            line.contains(word, ignoreCase = true)
        }

    private fun formatPresentation(match: MatchResult): String {
        val dose = DoseUnitNormalizer.normalizeNumber(match.groupValues[1])
        val unit = DoseUnitNormalizer.normalizeUnit(match.groupValues[2])?.code
            ?: match.groupValues[2]
        return "$dose $unit"
    }

    private fun isMillilitre(unit: String): Boolean =
        unit.lowercase() in setOf("ml", "mililitros", "mililitro")

    private fun canonicalForm(line: String): String = when {
        line.contains("pulveriz", true) -> "pulverización"
        line.contains("comprim", true) -> "comprimidos"
        line.contains("cápsul", true) || line.contains("capsul", true) -> "cápsulas"
        sobreForm.containsMatchIn(line) -> "sobres"
        line.contains("parche", true) -> "parches"
        line.contains("supositor", true) -> "supositorios"
        line.contains("inyect", true) -> "inyecciones"
        line.contains("gota", true) -> "gotas"
        line.contains("vial", true) -> "viales"
        line.contains("ampolla", true) -> "ampollas"
        line.contains("polvo", true) -> "polvo"
        line.contains("granulado", true) -> "granulado"
        line.contains("suspens", true) -> "suspensión"
        line.contains("soluc", true) -> "solución"
        line.contains("jarabe", true) -> "jarabe"
        else -> line.lowercase()
    }

    private fun mapIntakeUnit(raw: String): DoseUnit = when {
        raw.startsWith("comprim", true) -> DoseUnit.Standard.TABLET
        raw.startsWith("cápsul", true) || raw.startsWith("capsul", true) ->
            DoseUnit.Standard.CAPSULE
        raw.startsWith("sobre", true) -> DoseUnit.Standard.SACHET
        raw.startsWith("parche", true) -> DoseUnit.Standard.PATCH
        raw.startsWith("puff", true) -> DoseUnit.Standard.PUFF
        raw.startsWith("pulveriz", true) -> DoseUnit.Standard.PUFF
        raw.startsWith("gota", true) -> DoseUnit.Standard.DROP
        raw.startsWith("inyecc", true) -> DoseUnit.Standard.INJECTION
        raw.startsWith("vial", true) -> DoseUnit.Standard.VIAL
        raw.startsWith("ampolla", true) -> DoseUnit.Standard.AMPULE
        else -> DoseUnit.Standard.DOSE
    }

    private data class StrengthMatch(
        val match: MatchResult,
        val line: CandidateLine
    )
}
