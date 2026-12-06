package com.andres.pillremind.data.pdf

import com.andres.pillremind.domain.model.MedicationStatistics
import com.andres.pillremind.domain.model.StatisticsIntake
import com.andres.pillremind.domain.model.StatisticsPeriod
import com.andres.pillremind.domain.model.StatisticsReport
import com.andres.pillremind.domain.model.StatisticsStatus
import com.andres.pillremind.domain.model.status
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.OutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Datos que se imprimen en el informe de adherencia.
 *
 * @property profileName Nombre del perfil activo.
 * @property period Periodo seleccionado en la pantalla de estadísticas.
 * @property reference Momento usado para calcular el rango y los estados.
 * @property report Informe ya calculado por el dominio.
 */
data class AdherencePdfReport(
    val profileName: String,
    val period: StatisticsPeriod,
    val reference: LocalDateTime,
    val report: StatisticsReport
)

/**
 * Genera un informe de adherencia en PDF con PdfBox.
 *
 * El documento incluye la cabecera del perfil y del periodo, el resumen, el
 * desglose por medicamento y las tomas sin registrar. La lista completa se
 * pagina y cada página lleva un pie con el número de página.
 *
 * No usa recursos Android: los textos llegan en [AdherencePdfLabels] y el
 * generador puede probarse con un JVM normal.
 */
@Singleton
class AdherencePdfGenerator @Inject constructor() {

    /**
     * Escribe el informe en el flujo indicado.
     *
     * El flujo no se cierra; lo gestiona quien llama.
     *
     * @param output Destino del documento.
     * @param report Datos y periodo que se van a imprimir.
     * @param labels Textos ya resueltos desde la UI.
     * @param locale Configuración regional para los números y las fechas.
     */
    fun write(
        output: OutputStream,
        report: AdherencePdfReport,
        labels: AdherencePdfLabels,
        locale: Locale = Locale.getDefault()
    ) {
        val endDate = report.reference.toLocalDate()
        val startDate = endDate.minusDays((report.period.days - 1).coerceAtLeast(0))
        val dateFormatter = DateTimeFormatter.ofPattern(labels.datePattern, locale)
        val dateTimeFormatter = DateTimeFormatter.ofPattern(
            "${labels.datePattern} HH:mm",
            locale
        )
        val missedIntakes = report.report.history
            .filter { it.status(report.reference) == StatisticsStatus.MISSED }
            .sortedByDescending { it.scheduledAt }

        PDDocument().use { document ->
            PdfWriter(document).use { writer ->
                writer.newPage()

                drawHeader(
                    writer = writer,
                    profileName = report.profileName,
                    startDate = startDate,
                    endDate = endDate,
                    generatedAt = dateTimeFormatter.format(report.reference),
                    labels = labels,
                    dateFormatter = dateFormatter
                )
                drawSummary(writer, report.report, labels, locale)
                drawDisclaimer(writer, labels)
                drawMedicationTable(writer, report.report.byMedication, labels, locale)
                drawMissedIntakes(writer, missedIntakes, labels, dateTimeFormatter, locale)
            }
            drawFooters(document, labels, locale)
            document.save(output)
        }
    }

    private fun drawHeader(
        writer: PdfWriter,
        profileName: String,
        startDate: LocalDate,
        endDate: LocalDate,
        generatedAt: String,
        labels: AdherencePdfLabels,
        dateFormatter: DateTimeFormatter
    ) {
        writer.writeLine(labels.title, font = PDType1Font.HELVETICA_BOLD, size = 20f, spacingAfter = 8f)
        val profileLine = "${labels.profileLabel}: ${profileName.ifBlank { labels.unknownProfile }}"
        val profileLines = wrapWithEllipsis(
            text = profileLine,
            font = PDType1Font.HELVETICA,
            size = 11f,
            maxWidth = PdfLayout.CONTENT_WIDTH,
            maxLines = PdfLayout.MAX_PROFILE_NAME_LINES
        )
        profileLines.forEach { line ->
            writer.writeLine(
                text = line,
                size = 11f,
                spacingAfter = 2f
            )
        }
        writer.writeLine(
            text = "${labels.periodLabel}: ${dateFormatter.format(startDate)} – ${dateFormatter.format(endDate)}",
            size = 10f,
            color = PdfPalette.MUTED,
            spacingAfter = 2f
        )
        writer.writeLine(
            text = "${labels.generatedAtLabel}: $generatedAt",
            size = 10f,
            color = PdfPalette.MUTED,
            spacingAfter = 8f
        )
        writer.line(PdfLayout.MARGIN, writer.y, PdfLayout.CONTENT_RIGHT, writer.y, PdfPalette.BORDER)
        writer.advance(12f)
    }

    private fun drawSummary(
        writer: PdfWriter,
        report: StatisticsReport,
        labels: AdherencePdfLabels,
        locale: Locale
    ) {
        val summary = report.summary
        writer.ensureSpace(PdfLayout.SUMMARY_HEIGHT + 10f)
        val top = writer.y
        writer.fillRect(
            PdfLayout.MARGIN,
            top,
            PdfLayout.CONTENT_WIDTH,
            PdfLayout.SUMMARY_HEIGHT,
            PdfPalette.SUMMARY_BACKGROUND
        )

        val adherence = summary.adherencePercent?.let {
            String.format(locale, labels.percentPattern, it)
        } ?: labels.noDataLabel
        val adherenceSize = if (summary.adherencePercent == null) 15f else 23f
        writer.drawText(
            text = adherence,
            x = PdfLayout.MARGIN + 14f,
            baseline = top - 30f,
            font = PDType1Font.HELVETICA_BOLD,
            size = adherenceSize,
            color = PdfPalette.ACCENT
        )
        writer.drawText(
            text = labels.adherenceLabel,
            x = PdfLayout.MARGIN + 14f,
            baseline = top - 46f,
            font = PDType1Font.HELVETICA,
            size = 9f,
            color = PdfPalette.MUTED
        )

        val counts = listOf(
            "${labels.takenLabel}: ${summary.taken}",
            "${labels.missedLabel}: ${summary.missed}",
            "${labels.pendingLabel}: ${summary.pending}",
            "${labels.evaluatedLabel}: ${summary.evaluated}"
        )
        counts.forEachIndexed { index, text ->
            writer.drawText(
                text = text,
                x = PdfLayout.MARGIN + 210f,
                baseline = top - 20f - index * 12f,
                font = PDType1Font.HELVETICA,
                size = 9.5f,
                color = PdfPalette.TEXT
            )
        }

        writer.advance(PdfLayout.SUMMARY_HEIGHT + 10f)
    }

    private fun drawDisclaimer(writer: PdfWriter, labels: AdherencePdfLabels) {
        val size = 8.5f
        val lineHeight = 11f
        val lines = wrap(labels.disclaimer, PDType1Font.HELVETICA_OBLIQUE, size, PdfLayout.CONTENT_WIDTH)
        val height = lines.size * lineHeight + 4f
        writer.ensureSpace(height)
        lines.forEachIndexed { index, line ->
            writer.drawText(
                text = line,
                x = PdfLayout.MARGIN,
                baseline = writer.y - size - index * lineHeight,
                font = PDType1Font.HELVETICA_OBLIQUE,
                size = size,
                color = PdfPalette.MUTED
            )
        }
        writer.advance(height + 6f)
    }

    private fun drawMedicationTable(
        writer: PdfWriter,
        statistics: List<MedicationStatistics>,
        labels: AdherencePdfLabels,
        locale: Locale
    ) {
        if (statistics.isEmpty()) {
            writer.ensureSpace(PdfLayout.SECTION_TITLE_HEIGHT + 24f)
            writer.writeSectionTitle(labels.byMedicationTitle)
            writer.writeParagraph(labels.noDataLabel)
            return
        }

        val preparedRows = statistics.map { row ->
            val nameLines = wrapWithEllipsis(
                text = row.medicationName,
                font = PDType1Font.HELVETICA,
                size = 10f,
                maxWidth = PdfLayout.MEDICATION_NAME_WIDTH,
                maxLines = PdfLayout.MAX_MEDICATION_NAME_LINES
            )
            val dose = formatDose(row.dose, labels.unitLabel(row.unit, row.dose), locale)
            val rawDoseLine = if (row.isArchived) "$dose · ${labels.archivedLabel}" else dose
            val doseLine = truncateWithEllipsis(
                text = rawDoseLine,
                font = PDType1Font.HELVETICA,
                size = 8.5f,
                maxWidth = PdfLayout.MEDICATION_NAME_WIDTH
            )
            val rowHeight = max(
                PdfLayout.MIN_TABLE_ROW_HEIGHT,
                6f + nameLines.size * 12f + 12f
            )
            PreparedMedicationRow(
                stats = row,
                nameLines = nameLines,
                doseLine = doseLine,
                rowHeight = rowHeight
            )
        }

        // Reservamos sitio para el título, la cabecera y la primera fila real
        // para no dejar nunca cabeceras huérfanas al final de una página.
        val firstRowHeight = preparedRows.first().rowHeight
        writer.ensureSpace(PdfLayout.SECTION_TITLE_HEIGHT + PdfLayout.TABLE_HEADER_HEIGHT + firstRowHeight)
        writer.writeSectionTitle(labels.byMedicationTitle)
        drawTableHeader(writer, labels)

        for (prepared in preparedRows) {
            val row = prepared.stats
            val nameLines = prepared.nameLines
            val doseLine = prepared.doseLine
            val rowHeight = prepared.rowHeight

            if (!writer.hasSpace(rowHeight)) {
                writer.newPage()
                drawTableHeader(writer, labels)
            }

            val top = writer.y
            val nameTop = top - 8f
            nameLines.forEachIndexed { index, line ->
                writer.drawText(
                    text = line,
                    x = PdfLayout.MARGIN + 8f,
                    baseline = nameTop - index * 12f,
                    font = PDType1Font.HELVETICA,
                    size = 10f,
                    color = PdfPalette.TEXT
                )
            }
            writer.drawText(
                text = doseLine,
                x = PdfLayout.MARGIN + 8f,
                baseline = nameTop - nameLines.size * 12f - 2f,
                font = PDType1Font.HELVETICA,
                size = 8.5f,
                color = PdfPalette.MUTED
            )

            val numberBaseline = top - rowHeight / 2f - 3f
            writer.drawRightText(
                text = row.taken.toString(),
                right = PdfLayout.TAKEN_COLUMN_RIGHT,
                baseline = numberBaseline,
                size = 10f
            )
            writer.drawRightText(
                text = row.missed.toString(),
                right = PdfLayout.MISSED_COLUMN_RIGHT,
                baseline = numberBaseline,
                size = 10f
            )
            writer.drawRightText(
                text = row.pending.toString(),
                right = PdfLayout.PENDING_COLUMN_RIGHT,
                baseline = numberBaseline,
                size = 10f
            )
            val adherence = row.adherencePercent?.let {
                String.format(locale, labels.percentPattern, it)
            } ?: labels.noDataLabel
            writer.drawRightText(
                text = adherence,
                right = PdfLayout.ADHERENCE_COLUMN_RIGHT,
                baseline = numberBaseline,
                font = PDType1Font.HELVETICA_BOLD,
                size = 10f
            )

            writer.line(PdfLayout.MARGIN, top - rowHeight, PdfLayout.CONTENT_RIGHT, top - rowHeight, PdfPalette.BORDER)
            writer.advance(rowHeight)
        }
        writer.advance(10f)
    }

    private fun drawTableHeader(writer: PdfWriter, labels: AdherencePdfLabels) {
        val height = PdfLayout.TABLE_HEADER_HEIGHT
        writer.ensureSpace(height + 8f)
        val top = writer.y
        writer.fillRect(
            PdfLayout.MARGIN,
            top,
            PdfLayout.CONTENT_WIDTH,
            height,
            PdfPalette.TABLE_HEADER_BACKGROUND
        )
        val baseline = top - 14f
        writer.drawText(
            text = labels.medicationColumn,
            x = PdfLayout.MARGIN + 8f,
            baseline = baseline,
            font = PDType1Font.HELVETICA_BOLD,
            size = 9f,
            color = PdfPalette.TEXT
        )
        writer.drawRightText(labels.takenLabel, PdfLayout.TAKEN_COLUMN_RIGHT, baseline, size = 9f, bold = true)
        writer.drawRightText(labels.missedLabel, PdfLayout.MISSED_COLUMN_RIGHT, baseline, size = 9f, bold = true)
        writer.drawRightText(labels.pendingLabel, PdfLayout.PENDING_COLUMN_RIGHT, baseline, size = 9f, bold = true)
        writer.drawRightText(labels.adherenceLabel, PdfLayout.ADHERENCE_COLUMN_RIGHT, baseline, size = 9f, bold = true)
        writer.advance(height)
    }

    private fun drawMissedIntakes(
        writer: PdfWriter,
        intakes: List<StatisticsIntake>,
        labels: AdherencePdfLabels,
        dateTimeFormatter: DateTimeFormatter,
        locale: Locale
    ) {
        writer.ensureSpace(60f)
        writer.writeSectionTitle("${labels.missedTitle} (${intakes.size})")

        if (intakes.isEmpty()) {
            writer.writeParagraph(labels.missedEmpty)
            return
        }

        for (intake in intakes) {
            val detail = "${intake.medicationName} · ${
                formatDose(intake.dose, labels.unitLabel(intake.unit, intake.dose), locale)
            }"
            val detailLines = wrap(
                text = detail,
                font = PDType1Font.HELVETICA,
                size = 9.5f,
                maxWidth = PdfLayout.MISSED_DETAIL_WIDTH
            )
            val rowHeight = max(16f, detailLines.size * 11f + 5f)

            if (!writer.hasSpace(rowHeight)) {
                writer.newPage()
            }

            val top = writer.y
            writer.drawText(
                text = dateTimeFormatter.format(intake.scheduledAt),
                x = PdfLayout.MARGIN,
                baseline = top - 10f,
                font = PDType1Font.HELVETICA,
                size = 9.5f,
                color = PdfPalette.MUTED
            )
            detailLines.forEachIndexed { index, line ->
                writer.drawText(
                    text = line,
                    x = PdfLayout.MARGIN + PdfLayout.MISSED_DETAIL_X,
                    baseline = top - 10f - index * 11f,
                    font = PDType1Font.HELVETICA,
                    size = 9.5f,
                    color = PdfPalette.TEXT
                )
            }
            writer.line(PdfLayout.MARGIN, top - rowHeight, PdfLayout.CONTENT_RIGHT, top - rowHeight, PdfPalette.BORDER)
            writer.advance(rowHeight)
        }
        writer.advance(8f)
    }

    /** Fila de la tabla de medicamentos ya medida y truncada si excede su ancho. */
    private data class PreparedMedicationRow(
        val stats: MedicationStatistics,
        val nameLines: List<String>,
        val doseLine: String,
        val rowHeight: Float
    )
}
