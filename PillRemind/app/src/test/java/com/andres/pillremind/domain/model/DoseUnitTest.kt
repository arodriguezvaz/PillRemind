package com.andres.pillremind.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de [DoseUnit]: el código estable que se guarda en Room y en el
 * backup, y la normalización de etiquetas legacy en español e inglés que
 * quedaron en datos existentes y en backups v1/v2.
 */
class DoseUnitTest {

    @Test
    fun `fromCode reconoce los códigos estándar sin importar mayúsculas`() {
        DoseUnit.Standard.entries.forEach { unit ->
            assertSame(unit, DoseUnit.fromCode(unit.code))
            assertSame(unit, DoseUnit.fromCode(unit.code.uppercase()))
        }
    }

    @Test
    fun `fromCode migra las etiquetas legacy en español`() {
        assertEquals(DoseUnit.Standard.MG, DoseUnit.fromCode("miligramos"))
        assertEquals(DoseUnit.Standard.MCG, DoseUnit.fromCode("microgramos"))
        assertEquals(DoseUnit.Standard.ML, DoseUnit.fromCode("mililitros"))
        assertEquals(DoseUnit.Standard.TABLET, DoseUnit.fromCode("comprimidos"))
        assertEquals(DoseUnit.Standard.TABLET, DoseUnit.fromCode("tabletas"))
        assertEquals(DoseUnit.Standard.CAPSULE, DoseUnit.fromCode("cápsulas"))
        assertEquals(DoseUnit.Standard.PILL, DoseUnit.fromCode("pastillas"))
        assertEquals(DoseUnit.Standard.DROP, DoseUnit.fromCode("gotas"))
        assertEquals(DoseUnit.Standard.SACHET, DoseUnit.fromCode("sobres"))
        assertEquals(DoseUnit.Standard.AMPULE, DoseUnit.fromCode("ampollas"))
        assertEquals(DoseUnit.Standard.VIAL, DoseUnit.fromCode("viales"))
        assertEquals(DoseUnit.Standard.INJECTION, DoseUnit.fromCode("inyecciones"))
        assertEquals(DoseUnit.Standard.DOSE, DoseUnit.fromCode("dosis"))
        assertEquals(DoseUnit.Standard.PULSE, DoseUnit.fromCode("pulsaciones"))
        assertEquals(DoseUnit.Standard.APPLICATION, DoseUnit.fromCode("aplicaciones"))
        assertEquals(DoseUnit.Standard.PUFF, DoseUnit.fromCode("puffs"))
        assertEquals(DoseUnit.Standard.SPRAY, DoseUnit.fromCode("sprays"))
        assertEquals(DoseUnit.Standard.IU, DoseUnit.fromCode("UI"))
        assertEquals(DoseUnit.Standard.PERCENT, DoseUnit.fromCode("%"))
        assertEquals(DoseUnit.Standard.PATCH, DoseUnit.fromCode("parches"))
        assertEquals(DoseUnit.Standard.SUPPOSITORY, DoseUnit.fromCode("supositorios"))
        assertEquals(DoseUnit.Standard.PESSARY, DoseUnit.fromCode("óvulos"))
        assertEquals(DoseUnit.Standard.TABLESPOON, DoseUnit.fromCode("cucharadas"))
        assertEquals(DoseUnit.Standard.TEASPOON, DoseUnit.fromCode("cucharaditas"))
    }

    @Test
    fun `fromCode migra las etiquetas legacy en inglés`() {
        assertEquals(DoseUnit.Standard.TABLET, DoseUnit.fromCode("tablets"))
        assertEquals(DoseUnit.Standard.CAPSULE, DoseUnit.fromCode("capsules"))
        assertEquals(DoseUnit.Standard.PILL, DoseUnit.fromCode("pills"))
        assertEquals(DoseUnit.Standard.DROP, DoseUnit.fromCode("drops"))
        assertEquals(DoseUnit.Standard.SACHET, DoseUnit.fromCode("sachets"))
        assertEquals(DoseUnit.Standard.AMPULE, DoseUnit.fromCode("ampoules"))
        assertEquals(DoseUnit.Standard.VIAL, DoseUnit.fromCode("vials"))
        assertEquals(DoseUnit.Standard.INJECTION, DoseUnit.fromCode("injections"))
        assertEquals(DoseUnit.Standard.DOSE, DoseUnit.fromCode("doses"))
        assertEquals(DoseUnit.Standard.PULSE, DoseUnit.fromCode("pulses"))
        assertEquals(DoseUnit.Standard.APPLICATION, DoseUnit.fromCode("applications"))
        assertEquals(DoseUnit.Standard.SPRAY, DoseUnit.fromCode("sprays"))
        assertEquals(DoseUnit.Standard.PATCH, DoseUnit.fromCode("patches"))
        assertEquals(DoseUnit.Standard.SUPPOSITORY, DoseUnit.fromCode("suppositories"))
        assertEquals(DoseUnit.Standard.PESSARY, DoseUnit.fromCode("pessaries"))
        assertEquals(DoseUnit.Standard.TABLESPOON, DoseUnit.fromCode("tablespoons"))
        assertEquals(DoseUnit.Standard.TEASPOON, DoseUnit.fromCode("teaspoons"))
    }

    @Test
    fun `fromCode conserva lo desconocido como Other sin traducirlo ni perderlo`() {
        val unit = DoseUnit.fromCode("grageas")

        assertEquals(DoseUnit.Other("grageas"), unit)
        assertEquals("grageas", unit.code)
    }

    @Test
    fun `fromCode con null o vacío devuelve Other vacío`() {
        assertEquals(DoseUnit.Other(""), DoseUnit.fromCode(null))
        assertEquals(DoseUnit.Other(""), DoseUnit.fromCode("   "))
    }

    @Test
    fun `los códigos estándar son únicos y el redondeo code-fromCode es estable`() {
        val codes = DoseUnit.standard.map { it.code }

        assertEquals(codes.size, codes.toSet().size)
        DoseUnit.standard.forEach { unit ->
            assertEquals(unit, DoseUnit.fromCode(unit.code))
        }
    }

    @Test
    fun `Other expone el texto original como code`() {
        val unit = DoseUnit.Other("  grageas  ")

        assertEquals("  grageas  ", unit.code)
        assertTrue(unit.raw.isNotBlank())
    }
}
