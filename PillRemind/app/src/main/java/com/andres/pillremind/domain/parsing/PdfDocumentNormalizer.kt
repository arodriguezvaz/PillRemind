package com.andres.pillremind.domain.parsing

/**
 * Normaliza el texto extraído de un PDF antes de interpretarlo:
 * - Unifica saltos de línea y caracteres invisibles conservando `\t` (separador de columnas).
 * - Elimina cabeceras y pies repetidos en documentos multipágina.
 * - Limpia ruido inline (costes, fechas, vías, visados, códigos nacionales) sin descartar la fila.
 */
internal object PdfDocumentNormalizer {

    private val horizontalSpaces = Regex("[ ]{2,}")
    private val pageNumberLine = Regex("(?iu)^(?:p[áaà]xina|p[áa]gina|p[àa]gina)\\s+\\d+(?:\\s+(?:de|/)\\s+\\d+)?$")

    private val costPattern = Regex(
        "(?iu)\\b(?:custo(?:\\s+trat(?:/mes)?)?|coste|pvp|precio|aportaci[óo]n)\\s*:?\\s*[^\\t\\n]*?(?:€|\\beur\\b|$)"
    )
    private val euroAmount = Regex("\\d+(?:[.,]\\d+)?\\s*€")
    private val dateRange = Regex(
        "(?iu)\\bdesde\\s+\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}(?:\\s+hasta\\s+\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4})?\\b"
    )
    private val durationTail = Regex("(?iu)\\bdurante\\s+\\d+\\s+d[íi]as?\\b")
    private val numericDate = Regex("\\b\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}\\b")
    private val monthDate = Regex("(?iu)\\b\\d{1,2}-[a-záéíóú]{3}-\\d{2,4}\\b")
    private val leadingCnCode = Regex("^(?:[A-Z]\\d{4,7}|\\d{5,8})\\s+(?=[A-ZÁÉÍÓÚÜÑa-z])")
    private val routePattern = Regex(
        "(?iu)\\bV[ÍI]A\\s+(?:ORAL|SUBLINGUAL|SUBCUT[ÁA]NEA|T[ÓO]PICA|INHALATORIA|NASAL|OFT[ÁA]LMICA|RECTAL|VAGINAL|INTRAMUSCULAR|INTRAVENOSA)\\b"
    )
    private val cellNoisePattern = Regex(
        "(?iu)\\b(?:disp\\s*:[^\\t]*|precisa\\s*/?\\s*visado[^\\t]*|medicamento\\s+hospitalario[^\\t]*|renovaci[óo]n\\s*:[^\\t]*)\\b"
    )
    private val strengthHint = Regex(
        "(?iu)\\d+(?:[.,]\\d+)?\\s*(?:MG|MCG|G|ML|UI|%)"
    )
    private val gridNumbers = Regex("(?:^|\\s)(?:[01]\\s+){4,}[01](?=\\s|$)")

    /**
     * Devuelve las líneas limpias del documento, eliminando cabeceras/pies repetidos
     * cuando el texto contiene saltos de página (`\u000C`).
     */
    fun normalize(rawText: String): List<String> {
        val unified = rawText
            .replace('\uFEFF', ' ')
            .replace('\u00A0', ' ')
            .replace("\r\n", "\n")
            .replace('\r', '\n')

        val rawPages = unified.split('\u000C')
        val pages = rawPages.map { page ->
            page.lines()
                .map { cleanLineSpaces(it) }
                .filter { it.isNotBlank() && !pageNumberLine.matches(it) }
        }

        val repeatedHeaders = if (pages.size >= 2) {
            val counts = mutableMapOf<String, Int>()
            pages.forEach { pageLines ->
                pageLines.distinct().forEach { line ->
                    counts[line] = (counts[line] ?: 0) + 1
                }
            }
            counts.filterValues { it >= 2 }.keys
                .filter { line -> !strengthHint.containsMatchIn(line) && PosologyParser.parse(line) == null }
                .toSet()
        } else {
            emptySet()
        }

        return pages.flatten()
            .filter { it !in repeatedHeaders }
    }

    /**
     * Limpia ruido inline de una línea o celda sin destruir `\t` ni el nombre/pauta.
     */
    fun stripInlineNoise(line: String): String {
        var result = line
        result = costPattern.replace(result, " ")
        result = euroAmount.replace(result, " ")
        result = dateRange.replace(result, " ")
        result = durationTail.replace(result, " ")
        result = numericDate.replace(result, " ")
        result = monthDate.replace(result, " ")
        result = routePattern.replace(result, " ")
        result = cellNoisePattern.replace(result, " ")
        result = gridNumbers.replace(result, " ")
        result = leadingCnCode.replace(result, "")
        return cleanLineSpaces(result)
    }

    private fun cleanLineSpaces(line: String): String =
        line.split('\t')
            .joinToString("\t") { cell -> cell.replace(horizontalSpaces, " ").trim() }
            .trim()
}
