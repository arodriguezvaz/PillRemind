package com.andres.pillremind.data.pdf

import com.tom_roush.pdfbox.pdmodel.font.PDFont
import java.nio.charset.Charset
import java.text.NumberFormat
import java.util.Locale

/** Caracteres admitidos por las fuentes estándar de PDF. */
private val PdfCharset: Charset = Charset.forName("windows-1252")

/** Espacios consecutivos que se colapsan al partir líneas. */
private val WhitespaceRegex = Regex("\\s+")

/**
 * Convierte un texto en algo que se pueda escribir con las fuentes estándar
 * de PDF. WinAnsi cubre el español y el gallego, pero no emojis ni alfabetos
 * no latinos: esos caracteres se sustituyen por `?` para no romper el informe,
 * y los caracteres de control C0/DEL se eliminan antes de codificar.
 */
internal fun String.toPdfText(): String {
    val normalized = replace("\r\n", " ")
        .replace('\n', ' ')
        .replace('\r', ' ')
        .replace('\t', ' ')
    val encoder = PdfCharset.newEncoder()
    val result = StringBuilder(normalized.length)
    var index = 0
    while (index < normalized.length) {
        val codePoint = normalized.codePointAt(index)
        index += Character.charCount(codePoint)
        if (codePoint < ' '.code || codePoint == 0x7F) {
            continue
        }
        val text = String(Character.toChars(codePoint))
        val encodable = runCatching { encoder.canEncode(text) }.getOrDefault(false)
        result.append(if (encodable) text else "?")
    }
    return result.toString()
}

/**
 * Mide un texto con una fuente y un tamaño.
 */
internal fun textWidth(text: String, font: PDFont, size: Float): Float =
    font.getStringWidth(text.toPdfText()) / 1000f * size

/**
 * Parte un texto en líneas que caben en el ancho indicado.
 */
internal fun wrap(text: String, font: PDFont, size: Float, maxWidth: Float): List<String> {
    val normalized = text.toPdfText().replace(WhitespaceRegex, " ").trim()
    if (normalized.isEmpty()) return listOf("")

    val lines = mutableListOf<String>()
    var current = ""
    for (word in normalized.split(' ')) {
        val candidate = if (current.isEmpty()) word else "$current $word"
        if (textWidth(candidate, font, size) <= maxWidth) {
            current = candidate
            continue
        }

        if (current.isNotEmpty()) {
            lines += current
        }

        var rest = word
        while (textWidth(rest, font, size) > maxWidth && rest.length > 1) {
            var cut = rest.length - 1
            while (cut > 1 && textWidth(rest.take(cut), font, size) > maxWidth) {
                cut--
            }
            lines += rest.take(cut)
            rest = rest.drop(cut)
        }
        current = rest
    }
    if (current.isNotEmpty()) {
        lines += current
    }
    return lines.ifEmpty { listOf("") }
}

/**
 * Trunca una línea con puntos suspensivos si supera el ancho disponible.
 */
internal fun truncateWithEllipsis(text: String, font: PDFont, size: Float, maxWidth: Float): String {
    val normalized = text.toPdfText().replace(WhitespaceRegex, " ").trim()
    if (textWidth(normalized, font, size) <= maxWidth) return normalized
    val ellipsis = "..."
    if (textWidth(ellipsis, font, size) >= maxWidth) return ellipsis
    var end = normalized.length
    while (end > 0 && textWidth(normalized.take(end).trimEnd() + ellipsis, font, size) > maxWidth) {
        end--
    }
    return normalized.take(end).trimEnd() + ellipsis
}

/**
 * Parte un texto hasta [maxLines] líneas y trunca la última con puntos
 * suspensivos si el contenido sobra.
 */
internal fun wrapWithEllipsis(
    text: String,
    font: PDFont,
    size: Float,
    maxWidth: Float,
    maxLines: Int
): List<String> {
    val lines = wrap(text, font, size, maxWidth)
    if (lines.size <= maxLines) return lines
    val kept = lines.take(maxLines).toMutableList()
    val overflow = lines.drop(maxLines - 1).joinToString(" ")
    kept[maxLines - 1] = truncateWithEllipsis(overflow, font, size, maxWidth)
    return kept
}

/**
 * Formatea una dosis sin decimales innecesarios y sin separadores de miles.
 */
internal fun formatDose(dose: Double, unit: String, locale: Locale): String {
    val numberFormat = NumberFormat.getNumberInstance(locale).apply {
        maximumFractionDigits = 3
        minimumFractionDigits = 0
        isGroupingUsed = false
    }
    val number = numberFormat.format(dose)
    return if (unit.isBlank()) number else "$number $unit"
}
