package com.andres.pillremind.domain.parsing

import com.andres.pillremind.domain.model.CimaMedication
import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.domain.model.DraftSource
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas del mapeo de CIMA y del OCR al formulario.
 */
class MedicationDraftMapperTest {

    private val retrievedAt = LocalDate.of(2026, 11, 8)

    private fun cima(
        name: String,
        dosis: String,
        form: String
    ) = CimaMedication(
        cn = "663526",
        name = name,
        dosis = dosis,
        form = form,
        presentation = "$name, 1 frasco",
        retrievedAt = retrievedAt
    )

    @Test
    fun `nasonex usa la toma como dosis por defecto`() {
        val draft = MedicationDraftMapper.fromCima(
            cima(
                name = "NASONEX 50 MICROGRAMOS SUSPENSIÓN PARA PULVERIZACIÓN NASAL",
                dosis = "50 µg",
                form = "SUSPENSIÓN PARA PULVERIZACIÓN NASAL"
            )
        )

        assertEquals("NASONEX 50 MICROGRAMOS", draft.name)
        assertEquals("1", draft.doseText)
        assertEquals(DoseUnit.Standard.PUFF, draft.unit)
        assertEquals("1", draft.intakeDoseText)
        assertEquals(DoseUnit.Standard.PUFF, draft.intakeUnit)
        assertEquals("50", draft.strengthDoseText)
        assertEquals(DoseUnit.Standard.MCG, draft.strengthUnit)
        assertEquals(DraftSource.CIMA, draft.source)
        assertFalse(draft.notCatalogued)
        assertEquals(retrievedAt, draft.retrievedAt)
    }

    @Test
    fun `mucibron deja la dosis vacia porque solo da una concentracion`() {
        val draft = MedicationDraftMapper.fromCima(
            cima(
                name = "MUCIBRON FORTE 6 MG/ML SOLUCION ORAL",
                dosis = "6 mg/ml",
                form = "SOLUCIÓN ORAL"
            )
        )

        assertEquals("MUCIBRON FORTE 6 MG/ML", draft.name)
        assertEquals("", draft.doseText)
        assertNull(draft.unit)
        assertNull(draft.intakeDoseText)
        assertEquals("6", draft.strengthDoseText)
        assertEquals(DoseUnit.Standard.MG, draft.strengthUnit)
        assertEquals("6 mg/ml", draft.strengthText)
    }

    @Test
    fun `ryaltris conserva la concentracion completa en el nombre`() {
        val draft = MedicationDraftMapper.fromCima(
            cima(
                name = "RYALTRIS 25 MICROGRAMOS/600 MICROGRAMOS/PULSACION " +
                    "SUSPENSION PARA PULVERIZACION NASAL",
                dosis = "25 microgramos/600 microgramos/dosis",
                form = "SUSPENSIÓN PARA PULVERIZACIÓN NASAL"
            )
        )

        assertEquals("RYALTRIS 25 MICROGRAMOS/600 MICROGRAMOS", draft.name)
        assertEquals("1", draft.doseText)
        assertEquals(DoseUnit.Standard.PUFF, draft.unit)
        assertEquals("25", draft.strengthDoseText)
        assertEquals(DoseUnit.Standard.MCG, draft.strengthUnit)
    }

    @Test
    fun `el ocr de la caja se marca como no catalogado`() {
        val draft = MedicationDraftMapper.fromOcr(
            fields = BoxFields(
                name = "Nasonex",
                strengthDoseText = "50",
                strengthUnit = DoseUnit.Standard.MCG,
                strengthText = "50 microgramos",
                form = "pulverización",
                intakeDoseText = "1",
                intakeUnit = DoseUnit.Standard.PUFF
            ),
            cn = "663526"
        )

        assertEquals("Nasonex", draft.name)
        assertEquals("1", draft.doseText)
        assertEquals(DoseUnit.Standard.PUFF, draft.unit)
        assertEquals("663526", draft.cn)
        assertEquals(DraftSource.OCR, draft.source)
        assertTrue(draft.notCatalogued)
    }

    @Test
    fun `el ocr con concentracion compuesta no inventa una dosis`() {
        val draft = MedicationDraftMapper.fromOcr(
            fields = BoxFields(
                name = "Tritab",
                strengthDoseText = "200",
                strengthUnit = DoseUnit.Standard.MG,
                strengthText = "200 mg/5 ml",
                form = "polvo"
            ),
            cn = null
        )

        assertEquals("Tritab", draft.name)
        assertEquals("", draft.doseText)
        assertNull(draft.unit)
        assertEquals("200 mg/5 ml", draft.strengthText)
    }

    @Test
    fun `cima no usa un porcentaje como dosis`() {
        val draft = MedicationDraftMapper.fromCima(
            cima(
                name = "GEL DERMATOLÓGICO 10 %",
                dosis = "10 %",
                form = "GEL"
            )
        )

        assertEquals("", draft.doseText)
        assertNull(draft.unit)
        assertEquals("10", draft.strengthDoseText)
        assertEquals(DoseUnit.Standard.PERCENT, draft.strengthUnit)
    }

    @Test
    fun `cima no usa un volumen como dosis`() {
        val draft = MedicationDraftMapper.fromCima(
            cima(
                name = "SOLUCIÓN ORAL 120 ML",
                dosis = "120 ml",
                form = "SOLUCIÓN ORAL"
            )
        )

        assertEquals("", draft.doseText)
        assertNull(draft.unit)
        assertEquals("120", draft.strengthDoseText)
        assertEquals(DoseUnit.Standard.ML, draft.strengthUnit)
    }

    @Test
    fun `el ocr no usa un volumen como dosis`() {
        val draft = MedicationDraftMapper.fromOcr(
            fields = BoxFields(
                name = "MABOdol",
                strengthDoseText = "120",
                strengthUnit = DoseUnit.Standard.ML,
                strengthText = "120 ml"
            ),
            cn = null
        )

        assertEquals("MABOdol", draft.name)
        assertEquals("", draft.doseText)
        assertNull(draft.unit)
        assertEquals("120 ml", draft.strengthText)
    }

    @Test
    fun `shortName corta antes de la forma farmaceutica`() {
        assertEquals(
            "ESOMEPRAZOL CINFA 20 MG",
            MedicationDraftMapper.shortName(
                "ESOMEPRAZOL CINFA 20 MG CAPSULAS DURAS GASTRORRESISTENTES EFG"
            )
        )
        assertEquals(
            "MUCIBRON FORTE 6 MG/ML",
            MedicationDraftMapper.shortName("MUCIBRON FORTE 6 MG/ML SOLUCION ORAL")
        )
        assertEquals(
            "SIN FORMA",
            MedicationDraftMapper.shortName("SIN FORMA")
        )
    }

    @Test
    fun `parseDose acepta microgramos y combinaciones`() {
        assertEquals("50" to DoseUnit.Standard.MCG, MedicationDraftMapper.parseDose("50 µg"))
        assertEquals("6" to DoseUnit.Standard.MG, MedicationDraftMapper.parseDose("6 mg/ml"))
        assertEquals("10" to DoseUnit.Standard.PERCENT, MedicationDraftMapper.parseDose("10 %"))
        assertEquals(
            "25" to DoseUnit.Standard.MCG,
            MedicationDraftMapper.parseDose("25 microgramos/600 microgramos/dosis")
        )
        assertNull(MedicationDraftMapper.parseDose(null))
        assertNull(MedicationDraftMapper.parseDose("sin dosis"))
    }

    @Test
    fun `el ocr separa la presentacion de la dosis`() {
        val draft = MedicationDraftMapper.fromOcr(
            fields = BoxFields(
                name = "MABOdol",
                nameCandidates = listOf("MABOdol", "EFECTO"),
                nameConfident = true,
                presentationText = "120 ml"
            ),
            cn = null
        )

        assertEquals("MABOdol", draft.name)
        assertEquals(listOf("MABOdol", "EFECTO"), draft.nameCandidates)
        assertTrue(draft.nameConfident)
        assertEquals("120 ml", draft.presentation)
        assertEquals("", draft.doseText)
        assertNull(draft.unit)
        assertNull(draft.strengthText)
    }

    @Test
    fun `el ocr no usa un porcentaje como dosis`() {
        val draft = MedicationDraftMapper.fromOcr(
            fields = BoxFields(
                name = "Producto",
                strengthDoseText = "10",
                strengthUnit = DoseUnit.Standard.PERCENT,
                strengthText = "10%"
            ),
            cn = null
        )

        assertEquals("Producto", draft.name)
        assertEquals("", draft.doseText)
        assertNull(draft.unit)
        assertEquals("10%", draft.strengthText)
    }

    @Test
    fun `shortName no trunca marcas que contienen gel vial o sobre`() {
        assertEquals(
            "VOLTAREN EMULGEL 11,6 MG/G",
            MedicationDraftMapper.shortName("VOLTAREN EMULGEL 11,6 MG/G GEL")
        )
        assertEquals(
            "ANGELIQ 1 MG/2 MG",
            MedicationDraftMapper.shortName("ANGELIQ 1 MG/2 MG COMPRIMIDOS RECUBIERTOS")
        )
        assertEquals(
            "PARACETAMOL ANGELINI 1 G",
            MedicationDraftMapper.shortName("PARACETAMOL ANGELINI 1 G COMPRIMIDOS")
        )
        assertEquals(
            "TRIVIAL 10 MG",
            MedicationDraftMapper.shortName("TRIVIAL 10 MG VIAL")
        )
    }

    @Test
    fun `parseDose normaliza miles espanoles decimales y gramos`() {
        assertEquals("25000" to DoseUnit.Standard.IU, MedicationDraftMapper.parseDose("25000 UI"))
        assertEquals("10000" to DoseUnit.Standard.IU, MedicationDraftMapper.parseDose("10.000 UI"))
        assertEquals("1" to DoseUnit.Standard.G, MedicationDraftMapper.parseDose("1 gramo"))
        assertEquals("2.5" to DoseUnit.Standard.MG, MedicationDraftMapper.parseDose("2,5 mg"))
        assertEquals("0.125" to DoseUnit.Standard.MG, MedicationDraftMapper.parseDose("0.125 mg"))
        assertEquals("50" to DoseUnit.Standard.MCG, MedicationDraftMapper.parseDose("50 ug"))
    }
}
