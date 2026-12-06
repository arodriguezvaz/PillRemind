package com.andres.pillremind.domain.parsing

import com.andres.pillremind.domain.model.CimaMedication
import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.domain.model.DraftSource
import com.andres.pillremind.domain.model.MedicationDraft
import java.util.Locale

/**
 * Convierte los datos de CIMA o del OCR de la caja en un borrador editable
 * para el formulario.
 *
 * La regla de dosis acordada:
 * - formas sólidas: una toma (`1` + comprimidos/cápsulas...),
 * - líquidos e inhaladores: una toma explícita o la concentración,
 * - un volumen suelto o un porcentaje no se usan como dosis.
 *
 * El borrador guarda las dos opciones cuando existen para que la pantalla de
 * revisión permita cambiar de una a otra.
 */
object MedicationDraftMapper {

    /**
     * Formas farmacéuticas que marcan el final del nombre corto.
     *
     * Exige límite de palabra para no truncar marcas que contienen una forma
     * como subcadena (por ejemplo `VOLTAREN EMULGEL`, `ANGELIQ` o `ANGELINI`).
     */
    private val longFormRegex = Regex(
        "\\b(?:COMPRIMID|CÁPSUL|CAPSUL|SUSPENSI|SOLUCI|PULVERIZ|PULSACI[ÓO]N|" +
            "PARCH|SUPOSITOR|INYECT|" +
            "(?:JARABES?|POLVO|GRANULADO|SOBRES?|GOTAS|VIAL(?:ES)?|AMPOLLAS?|" +
            "CREMA|GEL(?:ES)?|POMADA|COLIRIO)\\b)"
    )

    /**
     * Crea el borrador a partir de la ficha oficial de CIMA.
     */
    fun fromCima(medication: CimaMedication): MedicationDraft {
        val strength = parseDose(medication.dosis)
        val intake = formToIntake(medication.form)
        val dose = intake ?: simpleStrength(medication.dosis, strength)

        return MedicationDraft(
            name = shortName(medication.name),
            doseText = dose?.first.orEmpty(),
            unit = dose?.second,
            form = medication.form,
            strengthText = medication.dosis,
            presentation = medication.presentation,
            cn = medication.cn,
            source = DraftSource.CIMA,
            retrievedAt = medication.retrievedAt,
            intakeDoseText = intake?.first,
            intakeUnit = intake?.second,
            strengthDoseText = strength?.first,
            strengthUnit = strength?.second
        )
    }

    /**
     * Crea el borrador a partir del OCR de la caja.
     */
    fun fromOcr(fields: BoxFields, cn: String?): MedicationDraft {
        val intake = fields.intakeDoseText?.let { dose ->
            fields.intakeUnit?.let { unit -> dose to unit }
        }
        val strength = fields.strengthDoseText?.let { dose ->
            fields.strengthUnit?.let { unit -> dose to unit }
        }
        val dose = intake ?: simpleStrength(fields.strengthText, strength)

        return MedicationDraft(
            name = fields.name.orEmpty(),
            nameCandidates = fields.nameCandidates,
            nameConfident = fields.nameConfident,
            doseText = dose?.first.orEmpty(),
            unit = dose?.second,
            form = fields.form,
            strengthText = fields.strengthText,
            presentation = fields.presentationText,
            cn = cn,
            source = DraftSource.OCR,
            notCatalogued = true,
            intakeDoseText = intake?.first,
            intakeUnit = intake?.second,
            strengthDoseText = strength?.first,
            strengthUnit = strength?.second
        )
    }

    /**
     * Usa la concentración como dosis solo cuando es un valor simple.
     *
     * Los textos con `/` (por ejemplo `6 mg/ml` o `25 µg/600 µg/dosis`)
     * describen una concentración o una combinación, no la cantidad de una
     * toma. En esos casos es más seguro dejar la dosis vacía para que el
     * usuario la escriba.
     */
    private fun simpleStrength(
        strengthText: String?,
        strength: Pair<String, DoseUnit>?
    ): Pair<String, DoseUnit>? {
        if (strength == null) return null
        if (strength.second == DoseUnit.Standard.PERCENT) return null
        if (strength.second == DoseUnit.Standard.ML) return null
        if (strengthText?.contains('/') == true) return null
        return strength
    }

    /**
     * Acorta el nombre oficial para que quepa en la ficha.
     *
     * Corta antes de la forma farmacéutica y conserva la marca y la
     * concentración. Si no encuentra una forma reconocible, devuelve el nombre
     * completo.
     */
    fun shortName(name: String): String {
        val upper = name.uppercase(Locale.ROOT)
        val index = longFormRegex.findAll(upper)
            .firstOrNull { it.range.first > 0 }
            ?.range
            ?.first
        val short = if (index != null) {
            name.substring(0, index).trim().trimEnd(',', '-', ' ', '/')
        } else {
            name.trim()
        }
        return short.ifBlank { name.trim() }
    }

    /**
     * Convierte una dosis de CIMA en número y unidad.
     *
     * En las combinaciones (`25 µg/600 µg`) usa el primer valor; el texto
     * completo se conserva en [MedicationDraft.strengthText].
     */
    internal fun parseDose(dosis: String?): Pair<String, DoseUnit>? {
        if (dosis.isNullOrBlank()) return null
        val match = DoseUnitNormalizer.strengthRegex.find(dosis) ?: return null
        val unit = DoseUnitNormalizer.normalizeUnit(match.groupValues[2]) ?: return null
        return DoseUnitNormalizer.normalizeNumber(match.groupValues[1]) to unit
    }

    /**
     * Unidad de toma sugerida para una forma farmacéutica.
     */
    internal fun formToIntake(form: String?): Pair<String, DoseUnit>? {
        if (form.isNullOrBlank()) return null
        val upper = form.uppercase(Locale.ROOT)
        val unit = when {
            upper.contains("COMPRIMID") -> DoseUnit.Standard.TABLET
            upper.contains("CÁPSUL") || upper.contains("CAPSUL") -> DoseUnit.Standard.CAPSULE
            upper.contains("SOBRE") -> DoseUnit.Standard.SACHET
            upper.contains("PARCHE") -> DoseUnit.Standard.PATCH
            upper.contains("PULVERIZ") -> DoseUnit.Standard.PUFF
            upper.contains("SUPOSITOR") -> DoseUnit.Standard.SUPPOSITORY
            upper.contains("INYECT") -> DoseUnit.Standard.INJECTION
            upper.contains("GOTAS") -> DoseUnit.Standard.DROP
            upper.contains("VIAL") -> DoseUnit.Standard.VIAL
            upper.contains("AMPOLLA") -> DoseUnit.Standard.AMPULE
            else -> return null
        }
        return "1" to unit
    }
}
