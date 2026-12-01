package com.andres.pillremind.data.pdf

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.Closeable
import java.util.Locale

/**
 * Color RGB independiente de Android y de los tokens de Compose.
 */
internal data class PdfColor(val red: Float, val green: Float, val blue: Float)

internal object PdfLayout {
    const val MARGIN = 48f
    const val CONTENT_WIDTH = 499.28f
    const val CONTENT_RIGHT = MARGIN + CONTENT_WIDTH
    const val BOTTOM_MARGIN = 60f
    const val SUMMARY_HEIGHT = 58f
    const val SECTION_TITLE_HEIGHT = 21f
    const val TABLE_HEADER_HEIGHT = 22f
    const val MIN_TABLE_ROW_HEIGHT = 30f
    const val MAX_PROFILE_NAME_LINES = 2
    const val MAX_MEDICATION_NAME_LINES = 2
    const val MEDICATION_NAME_WIDTH = 215f
    const val TAKEN_COLUMN_RIGHT = 328f
    const val MISSED_COLUMN_RIGHT = 408f
    const val PENDING_COLUMN_RIGHT = 468f
    const val ADHERENCE_COLUMN_RIGHT = CONTENT_RIGHT
    const val MISSED_DETAIL_X = 115f
    const val MISSED_DETAIL_WIDTH = CONTENT_WIDTH - MISSED_DETAIL_X
}

internal object PdfPalette {
    val TEXT = PdfColor(0.12f, 0.16f, 0.20f)
    val MUTED = PdfColor(0.38f, 0.42f, 0.46f)
    val BORDER = PdfColor(0.78f, 0.82f, 0.85f)
    val ACCENT = PdfColor(0.12f, 0.31f, 0.47f)
    val SUMMARY_BACKGROUND = PdfColor(0.92f, 0.95f, 0.98f)
    val TABLE_HEADER_BACKGROUND = PdfColor(0.89f, 0.93f, 0.95f)
}

/**
 * Escritor que añade páginas y lleva el cursor vertical del documento.
 */
internal class PdfWriter(private val document: PDDocument) : Closeable {

    private var stream: PDPageContentStream? = null

    /** Coordenada superior del contenido pendiente. */
    var y: Float = 0f
        private set

    /** Abre una página nueva y reinicia el cursor. */
    fun newPage() {
        closeStream()
        val page = PDPage(PDRectangle.A4)
        document.addPage(page)
        stream = PDPageContentStream(document, page)
        y = PDRectangle.A4.height - PdfLayout.MARGIN
    }

    /** Indica si queda espacio suficiente en la página actual. */
    fun hasSpace(height: Float): Boolean = y - height >= PdfLayout.BOTTOM_MARGIN

    /** Salta de página si el contenido no cabe. */
    fun ensureSpace(height: Float) {
        if (!hasSpace(height)) newPage()
    }

    /** Baja el cursor sin dibujar. */
    fun advance(height: Float) {
        y -= height
    }

    /** Escribe una línea completa desde el margen izquierdo. */
    fun writeLine(
        text: String,
        size: Float = 10f,
        font: PDFont = PDType1Font.HELVETICA,
        color: PdfColor = PdfPalette.TEXT,
        spacingAfter: Float = 2f
    ) {
        ensureSpace(size + spacingAfter)
        drawText(text, PdfLayout.MARGIN, y - size, font, size, color)
        y -= size + spacingAfter
    }

    /** Escribe un título de sección. */
    fun writeSectionTitle(text: String) {
        ensureSpace(30f)
        drawText(
            text = text,
            x = PdfLayout.MARGIN,
            baseline = y - 13f,
            font = PDType1Font.HELVETICA_BOLD,
            size = 13f,
            color = PdfPalette.ACCENT
        )
        y -= 21f
    }

    /** Escribe un párrafo corto con el texto de relleno de una sección. */
    fun writeParagraph(text: String) {
        val lines = wrap(text, PDType1Font.HELVETICA, 10f, PdfLayout.CONTENT_WIDTH)
        val height = lines.size * 12f + 4f
        ensureSpace(height)
        lines.forEachIndexed { index, line ->
            drawText(
                text = line,
                x = PdfLayout.MARGIN,
                baseline = y - 10f - index * 12f,
                font = PDType1Font.HELVETICA,
                size = 10f,
                color = PdfPalette.TEXT
            )
        }
        y -= height
    }

    /** Dibuja texto en una posición absoluta. */
    fun drawText(
        text: String,
        x: Float,
        baseline: Float,
        font: PDFont,
        size: Float,
        color: PdfColor
    ) {
        val content = requireNotNull(stream)
        content.beginText()
        content.setFont(font, size)
        content.setNonStrokingColor(color.red, color.green, color.blue)
        content.newLineAtOffset(x, baseline)
        content.showText(text.toPdfText())
        content.endText()
    }

    /** Dibuja texto alineado a la derecha. */
    fun drawRightText(
        text: String,
        right: Float,
        baseline: Float,
        font: PDFont = PDType1Font.HELVETICA,
        size: Float,
        bold: Boolean = false
    ) {
        val effectiveFont = if (bold) PDType1Font.HELVETICA_BOLD else font
        val x = right - textWidth(text, effectiveFont, size)
        drawText(text, x, baseline, effectiveFont, size, PdfPalette.TEXT)
    }

    /** Dibuja una línea horizontal o vertical. */
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: PdfColor) {
        val content = requireNotNull(stream)
        content.setStrokingColor(color.red, color.green, color.blue)
        content.setLineWidth(0.6f)
        content.moveTo(x1, y1)
        content.lineTo(x2, y2)
        content.stroke()
    }

    /** Rellena un rectángulo indicando su borde superior. */
    fun fillRect(x: Float, top: Float, width: Float, height: Float, color: PdfColor) {
        val content = requireNotNull(stream)
        content.setNonStrokingColor(color.red, color.green, color.blue)
        content.addRect(x, top - height, width, height)
        content.fill()
    }

    /** Cierra el flujo de la página actual. */
    override fun close() {
        closeStream()
    }

    private fun closeStream() {
        stream?.close()
        stream = null
    }
}

/**
 * Añade el pie de página y la numeración a todas las páginas del documento.
 */
internal fun drawFooters(
    document: PDDocument,
    labels: AdherencePdfLabels,
    locale: Locale
) {
    val totalPages = document.numberOfPages
    val footerSize = 8f
    val footerBaseline = 30f

    document.pages.forEachIndexed { index, page ->
        PDPageContentStream(
            document,
            page,
            PDPageContentStream.AppendMode.APPEND,
            true,
            true
        ).use { stream ->
            stream.beginText()
            stream.setFont(PDType1Font.HELVETICA, footerSize)
            stream.setNonStrokingColor(
                PdfPalette.MUTED.red,
                PdfPalette.MUTED.green,
                PdfPalette.MUTED.blue
            )
            stream.newLineAtOffset(PdfLayout.MARGIN, footerBaseline)
            stream.showText(labels.footer.toPdfText())
            stream.endText()

            val pageText = String.format(locale, labels.pageFormat, index + 1, totalPages)
            val pageWidth = textWidth(pageText, PDType1Font.HELVETICA, footerSize)
            stream.beginText()
            stream.setFont(PDType1Font.HELVETICA, footerSize)
            stream.setNonStrokingColor(
                PdfPalette.MUTED.red,
                PdfPalette.MUTED.green,
                PdfPalette.MUTED.blue
            )
            stream.newLineAtOffset(PdfLayout.CONTENT_RIGHT - pageWidth, footerBaseline)
            stream.showText(pageText.toPdfText())
            stream.endText()
        }
    }
}
