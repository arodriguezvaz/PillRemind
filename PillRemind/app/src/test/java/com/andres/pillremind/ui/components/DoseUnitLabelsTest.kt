package com.andres.pillremind.ui.components

import android.content.Context
import androidx.compose.runtime.saveable.SaverScope
import androidx.test.core.app.ApplicationProvider
import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.format.labelRes
import com.andres.pillremind.format.localized
import com.andres.pillremind.format.singularRes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Pruebas de las etiquetas localizadas de [DoseUnit] en cada idioma: el
 * dominio guarda códigos estables y la UI traduce con recursos, así que cada
 * unidad estándar debe tener etiqueta plural y singular en inglés y en
 * español, y las unidades desconocidas se muestran tal cual.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DoseUnitLabelsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `todas las unidades estándar tienen etiqueta y singular en inglés`() {
        DoseUnit.standard.forEach { unit ->
            val plural = context.getString(unit.labelRes())
            val singular = context.getString(unit.singularRes())

            assertTrue("Etiqueta vacía para ${unit.code}", plural.isNotBlank())
            assertTrue("Singular vacío para ${unit.code}", singular.isNotBlank())
        }
    }

    @Test
    fun `las etiquetas en inglés son distintas entre unidades`() {
        val labels = DoseUnit.standard.map { context.getString(it.labelRes()) }

        assertEquals(labels.size, labels.toSet().size)
    }

    @Test
    fun `en inglés comprimido es tablet y pulsación es pulse`() {
        assertEquals("tablets", context.getString(DoseUnit.Standard.TABLET.labelRes()))
        assertEquals("tablet", context.getString(DoseUnit.Standard.TABLET.singularRes()))
        assertEquals("pulses", context.getString(DoseUnit.Standard.PULSE.labelRes()))
        assertEquals("pulse", context.getString(DoseUnit.Standard.PULSE.singularRes()))
    }

    @Test
    @Config(qualifiers = "es")
    fun `todas las unidades estándar tienen etiqueta y singular en español`() {
        DoseUnit.standard.forEach { unit ->
            val plural = context.getString(unit.labelRes())
            val singular = context.getString(unit.singularRes())

            assertTrue("Etiqueta vacía para ${unit.code}", plural.isNotBlank())
            assertTrue("Singular vacío para ${unit.code}", singular.isNotBlank())
        }
    }

    @Test
    @Config(qualifiers = "es")
    fun `en español comprimido es comprimidos y pulsación es pulsaciones`() {
        assertEquals("comprimidos", context.getString(DoseUnit.Standard.TABLET.labelRes()))
        assertEquals("comprimido", context.getString(DoseUnit.Standard.TABLET.singularRes()))
        assertEquals("pulsaciones", context.getString(DoseUnit.Standard.PULSE.labelRes()))
        assertEquals("pulsación", context.getString(DoseUnit.Standard.PULSE.singularRes()))
    }

    @Test
    @Config(qualifiers = "es")
    fun `las unidades no contables usan la misma etiqueta en singular`() {
        assertEquals(
            context.getString(DoseUnit.Standard.MG.labelRes()),
            context.getString(DoseUnit.Standard.MG.singularRes())
        )
    }

    @Test
    fun `una unidad desconocida se muestra con su texto original en cualquier idioma`() {
        val unit = DoseUnit.Other("grageas")

        assertEquals("grageas", unit.localized(context))
        assertNotEquals("grageas", DoseUnit.Standard.TABLET.localized(context))
    }

    @Test
    fun `el saver conserva una unidad desconocida`() {
        val saved = with(DoseUnitSaver) {
            SaverScope { true }.save(DoseUnit.Other("grageas"))
        }

        assertEquals(DoseUnit.Other("grageas"), DoseUnitSaver.restore(saved!!))
    }

    @Test
    fun `isUsable rechaza la unidad vacia y acepta una conocida o desconocida con texto`() {
        assertFalse((null as DoseUnit?).isUsable())
        assertFalse(DoseUnit.Other("").isUsable())
        assertTrue(DoseUnit.Other("grageas").isUsable())
        assertTrue(DoseUnit.Standard.TABLET.isUsable())
    }

    @Test
    fun `las opciones no incluyen una unidad desconocida vacia`() {
        assertEquals(DoseUnit.standard, doseUnitOptions(DoseUnit.Other("")))
        assertEquals(
            DoseUnit.standard + DoseUnit.Other("grageas"),
            doseUnitOptions(DoseUnit.Other("grageas"))
        )
    }
}
