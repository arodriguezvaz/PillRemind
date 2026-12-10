package com.andres.pillremind.domain.parsing

import com.andres.pillremind.domain.model.ImportedMedication
import com.andres.pillremind.domain.model.MedicationImportWarning
import com.andres.pillremind.domain.model.ScheduleRule

/**
 * Interpreta el texto de una hoja de medicación activa.
 *
 * Orquesta:
 * 1. Normalización de páginas, columnas y ruido ([PdfDocumentNormalizer]).
 * 2. Tablas estructuradas ([TabularMedicationParser]: Asturias, Murcia, CatSalut, Sacyl).
 * 3. Parser híbrido línea/bloque ([PosologyParser]: SERGAS, Baleares, Valencia, Sanitas, REMPe y listas propias).
 *
 * Es un parser puro: no conoce Android ni PdfBox.
 */
object MedicationListParser {

    private val longTermHeader = Regex(
        "(?iu)\\b(?:TRATAMENTOS?|TRATAMIENTOS?)\\s+DE\\s+(?:LONGA|LARGA)\\s+DURACI[ÓO]N\\b|" +
            "\\bTRACTAMENTS?\\s+DE\\s+LLARGA\\s+DURADA\\b|" +
            "\\bQU[ÉE]\\s+DEBO\\s+TOMAR\\s+DE\\s+FORMA\\s+HABITUAL\\b|" +
            "\\b(?:MEDICACI[ÓO]N|TRATAMIENTO)\\s+(?:CR[ÓO]NIC[OA]|HABITUAL)\\b"
    )

    private val otherHeader = Regex(
        "(?iu)\\b(?:OUTROS|OTROS)\\s+TRATAM(?:I)?ENTOS?\\b|" +
            "\\bTRACTAMENTS?\\s+DE\\s+CURTA\\s+DURADA\\b|" +
            "\\bQU[ÉE]\\s+DEBO\\s+TOMAR\\s+HASTA\\s+FECHA\\s+FIN\\b|" +
            "\\b(?:MEDICACI[ÓO]N|TRATAMIENTO)\\s+(?:AGUD[OA]|TEMPORAL)\\b"
    )

    private val prnHeader = Regex(
        "(?iu)\\bTRACTAMENTS?\\s+A\\s+SEGUIR\\s+EN\\s+CAS\\s+QUE\\s+HO\\s+NECESSITEU\\b|" +
            "\\bQU[ÉE]\\s+PUEDO\\s+TOMAR\\s+SI\\s+LO\\s+NECESITO\\b|" +
            "\\b(?:SI\\s+PRECISA|A\\s+DEMANDA|SEG[ÚU]N\\s+NECESIDAD)\\b"
    )

    private val ignoredHeader = Regex(
        "(?iu)\\bDEJE\\s+DE\\s+TOMAR\\b|" +
            "\\b(?:TRATAMIENTOS?|MEDICACI[ÓO]N)\\s+SUSPENDID[OA]S?\\b|" +
            "\\bMEDICACI[ÓO]N\\s+RETIRADA\\b"
    )

    private val posologyHint = Regex(
        "(?iu)\\b(CADA|AO|AL)\\b.*\\b(HORAS?|HORES|D[ÍI]A|D[ÍI]AS?|DIES|SEMANAS?|MES(?:ES)?)\\b"
    )

    private val presentation = Regex(
        "(?iu)\\b\\d+\\s+(FRASCO|DOSIS|COMPRIMIDOS?|COMP\\.?|C[ÁA]PSULAS?|CAPSULAS?|CAPS\\.?|" +
            "SOBRES?|AMPOLLAS?|VIALES?|PARCHES?|PULVERIZACIONES?|ML|KIT)\\b"
    )

    private val form = Regex(
        "(?iu)\\b(?:COMPRIMID|C[ÁA]PSUL|CAPSUL|PULVERIZ|RECUBIERT|" +
            "(?:SUSP|SUSPENSI[ÓO]N|POLVO|SOLUCI[ÓO]N|JARABE|INHALACI[ÓO]N|EFG|" +
            "GRANULADO|CREMA|GEL|POMADA|COLIRIO)\\b)"
    )

    private val spaces = Regex("\\s+")

    private val strength = Regex(
        "(?iu)\\d+(?:[.,]\\d+)?(?:\\s*/\\s*\\d+(?:[.,]\\d+)?)*\\s*" +
            "(?:MG|MCG|G|ML|UI|%)(?:/[A-ZÁÉÍÓÚÜÑ]+)?"
    )

    private val noise = Regex(
        "(?iu)\\b(PACIENTE|CENTRO|M[ÉE]DICO|MEDICO|TEL[ÉE]FONO|TELEFONO|" +
            "URXENCIAS|CUSTO|COSTE|IMPRESO|P[ÁA]XINA|PAGINA|VOSTEDE|USTED|" +
            "RETIRE|INFORMACI[ÓO]N|TARXETA|TARJETA|RECEITA|RECETA|SALVO|" +
            "INDICACI[ÓO]N|F[OÓ]LLA|HOJA|TRATAMENTOS?|TRATAMIENTOS?|" +
            "OUTROS|OTROS|DATA|NACEMENTO|NACIMIENTO|NASCIMENTO|DNI|NIE|" +
            "HISTORIA|ENDEREZO|DIRECCI[ÓO]N|N[ÚU]MERO|ADVERTENCIAS|INSTRUCCIONES|" +
            "PRECAUCIONES|CONSEJOS|OBSERVACIONES|POSOLOG[ÍI]A|PAUTA|FARMAC[ÉE]UTICO|" +
            "PRESCRIPTOR|ENVASES?)\\b"
    )

    private val instructionVerbPrefix = Regex(
        "(?iu)^(?:tomar|tome|toma|administrar|aplicar|beber|disolver|masticar|" +
            "inhalar|inyectar|usar|utilizar|evitar|no\\s+tomar|mantener|conservar|" +
            "preneu|prendre)\\b"
    )

    private val dateLike = Regex("\\b\\d{1,2}/\\d{1,2}/\\d{2,4}\\b")
    private val idLike = Regex("(?iu)\\b(?:\\d{8}|[XYZ]\\d{7})[A-Z]\\b")

    /**
     * Convierte el texto extraído de un PDF en medicamentos editables.
     */
    fun parse(text: String): List<ImportedMedication> {
        val lines = PdfDocumentNormalizer.normalize(text)
        if (lines.isEmpty()) return emptyList()

        val tabular = TabularMedicationParser.parse(
            lines = lines,
            sectionClassifier = ::classifySection,
            nameCleaner = ::shortName,
            strengthExtractor = { strength.find(it)?.value }
        )
        if (tabular.isNotEmpty()) return tabular

        val medications = mutableListOf<ImportedMedication>()
        val pending = mutableListOf<String>()
        var section = SectionKind.ACUTE

        lines.forEach { rawLine ->
            val detectedSection = classifySection(rawLine)
            if (detectedSection != null) {
                flushPrnPending(pending, section, medications)
                section = detectedSection
                pending.clear()
                return@forEach
            }

            if (section == SectionKind.IGNORED) return@forEach

            val cleanedLine = PdfDocumentNormalizer.stripInlineNoise(rawLine)
            if (cleanedLine.isBlank()) return@forEach

            val fallbackName = pending.lastOrNull { strength.containsMatchIn(it) }
                ?: pending.firstOrNull { looksLikeName(it) }

            val parsedPosology = PosologyParser.parse(cleanedLine, fallbackName)
            if (parsedPosology != null) {
                val inlinePrefix = cleanedLine.substring(0, parsedPosology.matchRange.first)
                    .replace('\t', ' ')
                    .trim(' ', '-', ':', '|', ',', ';')

                val hasTabularSep = '\t' in cleanedLine || '|' in cleanedLine
                val validInlinePrefix = inlinePrefix.isNotBlank() &&
                    !isNoise(inlinePrefix) &&
                    looksLikeName(inlinePrefix) &&
                    (!instructionVerbPrefix.containsMatchIn(inlinePrefix) ||
                        strength.containsMatchIn(inlinePrefix) ||
                        form.containsMatchIn(inlinePrefix)) &&
                    (parsedPosology.hasExplicitDose ||
                        hasTabularSep ||
                        strength.containsMatchIn(inlinePrefix) ||
                        form.containsMatchIn(inlinePrefix))

                val nameLine = if (validInlinePrefix) {
                    inlinePrefix
                } else {
                    fallbackName
                }

                if (nameLine != null) {
                    val effectivePosology = if (inlinePrefix.isNotBlank() && nameLine == inlinePrefix) {
                        PosologyParser.parse(cleanedLine, nameLine) ?: parsedPosology
                    } else {
                        parsedPosology
                    }
                    buildMedication(
                        nameLine = nameLine,
                        posology = effectivePosology,
                        isChronic = section == SectionKind.CHRONIC,
                        forcePrn = section == SectionKind.PRN
                    )?.let(medications::add)
                }
                pending.clear()
            } else if (!isNoise(cleanedLine) && looksLikeName(cleanedLine)) {
                if (section == SectionKind.PRN && pending.isNotEmpty()) {
                    flushPrnPending(pending, section, medications)
                    pending.clear()
                }
                pending.add(cleanedLine)
                if (pending.size > MAX_PENDING_LINES) {
                    pending.removeAt(0)
                }
            }
        }

        flushPrnPending(pending, section, medications)
        return medications
    }

    private fun flushPrnPending(
        pending: List<String>,
        section: SectionKind,
        medications: MutableList<ImportedMedication>
    ) {
        if (section != SectionKind.PRN || pending.isEmpty()) return
        val candidate = pending.lastOrNull { strength.containsMatchIn(it) && form.containsMatchIn(it) }
            ?: return
        val name = shortName(candidate)
        if (name.isBlank()) return
        val warnings = mutableListOf(
            MedicationImportWarning.AS_NEEDED,
            MedicationImportWarning.NO_SCHEDULE
        )
        val unit = PosologyParser.resolveUnit(null, candidate, warnings)
        medications += ImportedMedication(
            name = name,
            doseText = "1",
            unit = unit,
            everyNDays = 1,
            scheduleRules = listOf(ScheduleRule.EveryNDays(1)),
            times = emptyList(),
            isChronic = false,
            strengthText = strength.find(candidate)?.value,
            warnings = warnings.distinct()
        )
    }

    private fun classifySection(line: String): SectionKind? = when {
        ignoredHeader.containsMatchIn(line) -> SectionKind.IGNORED
        prnHeader.containsMatchIn(line) -> SectionKind.PRN
        longTermHeader.containsMatchIn(line) -> SectionKind.CHRONIC
        otherHeader.containsMatchIn(line) -> SectionKind.ACUTE
        else -> null
    }

    private fun shortName(line: String): String {
        val cleaned = line.replace('\t', ' ').replace(spaces, " ").trim()
        val presentationStart = presentation.find(cleaned)?.range?.first
        val formStart = form.find(cleaned)?.range?.first
        val cut = listOfNotNull(presentationStart, formStart).minOrNull()
            ?: cleaned.length

        return cleaned.substring(0, cut)
            .trim()
            .trimEnd(',', '-', '/', ' ', '|')
            .ifBlank { cleaned }
    }

    private fun buildMedication(
        nameLine: String,
        posology: ParsedPosology,
        isChronic: Boolean,
        forcePrn: Boolean
    ): ImportedMedication? {
        val name = shortName(nameLine)
        if (name.isBlank()) return null

        val warnings = posology.warnings.toMutableList()
        val times = if (forcePrn) {
            warnings += MedicationImportWarning.AS_NEEDED
            warnings += MedicationImportWarning.NO_SCHEDULE
            emptyList()
        } else {
            posology.times
        }

        return ImportedMedication(
            name = name,
            doseText = posology.doseText,
            unit = posology.unit,
            everyNDays = posology.everyNDays,
            scheduleRules = posology.scheduleRules,
            times = times,
            isChronic = isChronic,
            strengthText = strength.find(nameLine)?.value,
            warnings = warnings.distinct()
        )
    }

    private fun isNoise(line: String): Boolean {
        if (line.length > 180) return true
        if (instructionVerbPrefix.containsMatchIn(line) &&
            !strength.containsMatchIn(line) &&
            !form.containsMatchIn(line)
        ) {
            return true
        }
        if (noise.containsMatchIn(line)) return true
        if (dateLike.containsMatchIn(line)) return true
        if (idLike.containsMatchIn(line)) return true
        if (line.count(Char::isDigit) > line.length / 2 &&
            !strength.containsMatchIn(line)
        ) {
            return true
        }
        return line.startsWith("·") || line.startsWith("...")
    }

    private fun looksLikeName(line: String): Boolean {
        if (line.length !in 3..120) return false
        if (!line.any(Char::isLetter)) return false
        if (PosologyParser.parse(line) != null) return false
        if (posologyHint.containsMatchIn(line)) return false
        if (dateLike.containsMatchIn(line)) return false
        if (idLike.containsMatchIn(line)) return false
        return true
    }

    private const val MAX_PENDING_LINES = 4
}
