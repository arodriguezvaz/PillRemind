package com.andres.pillremind.domain.parsing

import com.andres.pillremind.domain.model.DoseUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Pruebas del mapeo compartido entre unidades legacy y unidades de
 * concentración.
 */
class DoseUnitNormalizerTest {

    @Test
    fun `normaliza concentraciones en espanol e ingles`() {
        assertEquals(DoseUnit.Standard.MG, DoseUnitNormalizer.normalizeUnit("miligramos"))
        assertEquals(DoseUnit.Standard.MCG, DoseUnitNormalizer.normalizeUnit("µg"))
        assertEquals(DoseUnit.Standard.ML, DoseUnitNormalizer.normalizeUnit("mililitros"))
        assertEquals(DoseUnit.Standard.IU, DoseUnitNormalizer.normalizeUnit("UI"))
        assertEquals(DoseUnit.Standard.IU, DoseUnitNormalizer.normalizeUnit("IU"))
        assertEquals(DoseUnit.Standard.PERCENT, DoseUnitNormalizer.normalizeUnit("%"))
    }

    @Test
    fun `acepta las unidades de concentracion anadidas al catalogo`() {
        assertEquals(DoseUnit.Standard.KG, DoseUnitNormalizer.normalizeUnit("kg"))
        assertEquals(DoseUnit.Standard.L, DoseUnitNormalizer.normalizeUnit("litros"))
        assertEquals(DoseUnit.Standard.MEQ, DoseUnitNormalizer.normalizeUnit("mEq"))
        assertEquals(DoseUnit.Standard.MMOL, DoseUnitNormalizer.normalizeUnit("mmol"))
    }

    @Test
    fun `descarta las unidades contables`() {
        assertNull(DoseUnitNormalizer.normalizeUnit("comprimidos"))
        assertNull(DoseUnitNormalizer.normalizeUnit("sobres"))
        assertNull(DoseUnitNormalizer.normalizeUnit("grageas"))
    }
}
