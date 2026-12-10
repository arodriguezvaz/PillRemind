package com.andres.pillremind.domain.parsing

import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.domain.model.MedicationImportWarning
import com.andres.pillremind.domain.model.ScheduleRule
import com.andres.pillremind.domain.model.WeekDay
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias de [PosologyParser].
 */
class PosologyParserTest {

    @Test
    fun `interpreta notacion medica D-C-Ce y D-C-Ce-N`() {
        val equal = PosologyParser.parse("1-0-1", "ENALAPRIL 5MG COMPRIMIDOS")
        assertNotNull(equal)
        assertEquals("1", equal!!.doseText)
        assertEquals(DoseUnit.Standard.TABLET, equal.unit)
        assertEquals(listOf(LocalTime.of(9, 0), LocalTime.of(21, 0)), equal.times)

        val half = PosologyParser.parse("1/2-0-1/2", "ENALAPRIL 5MG COMPRIMIDOS")
        assertEquals("0.5", half!!.doseText)

        val nightOnly = PosologyParser.parse("0-0-0-1", "ZOLPIDEM 10MG COMPRIMIDOS")
        assertEquals(listOf(LocalTime.of(23, 0)), nightOnly!!.times)
    }

    @Test
    fun `marca aviso cuando D-C-Ce tiene dosis desiguales`() {
        val unequal = PosologyParser.parse("1-0-2", "METFORMINA 850MG COMPRIMIDOS")
        assertNotNull(unequal)
        assertEquals("1", unequal!!.doseText)
        assertEquals(listOf(LocalTime.of(9, 0), LocalTime.of(21, 0)), unequal.times)
        assertTrue(MedicationImportWarning.UNEQUAL_DOSES in unequal.warnings)
    }

    @Test
    fun `interpreta abreviaturas de horas y pautas sin unidad`() {
        val c8 = PosologyParser.parse("1 c/8h", "IBUPROFENO 600MG COMPRIMIDOS")
        assertEquals(listOf(LocalTime.of(8, 0), LocalTime.of(16, 0), LocalTime.of(0, 0)), c8!!.times)
        assertEquals(DoseUnit.Standard.TABLET, c8.unit)

        val slash12 = PosologyParser.parse("1 /12h", "OMEPRAZOL 20MG CAPSULAS")
        assertEquals(listOf(LocalTime.of(9, 0), LocalTime.of(21, 0)), slash12!!.times)
        assertEquals(DoseUnit.Standard.CAPSULE, slash12.unit)

        val h168 = PosologyParser.parse("1.00 cada 168 horas", "ALENDRONICO 70MG COMPRIMIDOS")
        assertEquals("1", h168!!.doseText)
        assertEquals(7, h168.everyNDays)
    }

    @Test
    fun `interpreta frecuencias naturales y dias de la semana`() {
        val twice = PosologyParser.parse("1 comprimido 2 veces al día")
        assertEquals(listOf(LocalTime.of(9, 0), LocalTime.of(21, 0)), twice!!.times)

        val catalan = PosologyParser.parse("1 comprimit 1 cop al dia")
        assertEquals(listOf(LocalTime.of(9, 0)), catalan!!.times)

        val alternate = PosologyParser.parse("1 comprimido días alternos")
        assertEquals(2, alternate!!.everyNDays)

        val weeklyDays = PosologyParser.parse("1 comprimido lunes y jueves")
        assertEquals(
            listOf(ScheduleRule.Weekly(WeekDay.MONDAY), ScheduleRule.Weekly(WeekDay.THURSDAY)),
            weeklyDays!!.scheduleRules
        )
    }

    @Test
    fun `interpreta horas explicitas de baleares y momentos del dia`() {
        val rele = PosologyParser.parse("1 COMPRIMIDO a las 9:00h, 1 COMPRIMIDO a las 21:00h Cada día")
        assertEquals(listOf(LocalTime.of(9, 0), LocalTime.of(21, 0)), rele!!.times)
        assertEquals(1, rele.everyNDays)

        val biweekly = PosologyParser.parse("0,8 ML a las 8:00h Cada 2 semanas")
        assertEquals("0.8", biweekly!!.doseText)
        assertEquals(DoseUnit.Standard.ML, biweekly.unit)
        assertEquals(14, biweekly.everyNDays)

        val fasting = PosologyParser.parse("1 cápsula en ayunas")
        assertEquals(listOf(LocalTime.of(8, 0)), fasting!!.times)
        assertEquals(DoseUnit.Standard.CAPSULE, fasting.unit)
        assertTrue(MedicationImportWarning.ESTIMATED_TIME in fasting.warnings)
    }

    @Test
    fun `avisa en intervalos mensuales y dosis desiguales con horas explicitas`() {
        val monthly = PosologyParser.parse("1 comprimido cada 1 mes")
        assertEquals(30, monthly!!.everyNDays)
        assertTrue(MedicationImportWarning.INTERVAL_NOT_SUPPORTED in monthly.warnings)

        val quarterly = PosologyParser.parse("1 KIT a las 9:00h Cada 3 meses")
        assertEquals(90, quarterly!!.everyNDays)
        assertTrue(MedicationImportWarning.INTERVAL_NOT_SUPPORTED in quarterly.warnings)

        val unequalHours = PosologyParser.parse("1 comprimido a las 9:00h, 2 comprimidos a las 21:00h Cada día")
        assertEquals("1", unequalHours!!.doseText)
        assertEquals(listOf(LocalTime.of(9, 0), LocalTime.of(21, 0)), unequalHours.times)
        assertTrue(MedicationImportWarning.UNEQUAL_DOSES in unequalHours.warnings)
    }

    @Test
    fun `ignora dosis maxima y marca prn como sin horario`() {
        assertNull(PosologyParser.parse("DOSIS MÁXIMA: 4 COMP CADA 7 DÍAS"))

        val prn = PosologyParser.parse("si precisa para el dolor", "PARACETAMOL 1G COMPRIMIDOS")
        assertNotNull(prn)
        assertTrue(prn!!.times.isEmpty())
        assertTrue(MedicationImportWarning.AS_NEEDED in prn.warnings)
        assertTrue(MedicationImportWarning.NO_SCHEDULE in prn.warnings)
    }
}
