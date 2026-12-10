package com.andres.pillremind.domain.parsing

import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.domain.model.MedicationImportWarning
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas del parser de la hoja de medicación activa.
 *
 * El texto de ejemplo es ficticio: no contiene datos de ningún paciente real.
 */
class MedicationListParserTest {

    private val sergasText = """
        Folla de Medicación Activa

        Paciente: PACIENTE DE PRUEBA - 0000000000
        DNI: 00000000A
        Nº da tarxeta sanitaria: 0000000000
        Data de nacemento: 01/01/1960
        Centro: CENTRO DE PRUEBA
        Médico de cabeceira: DOCTOR DE PRUEBA

        Tratamentos de longa duración
        RYALTRIS 25/600MCG/PULSACION 1 FRASCO 30ML (240 PULVERIZACIONES) SUSP PULV NASAL
        2 PULSACIONES CADA 24 HORAS Custo Trat/mes: 4.92 €

        RELVAR ELLIPTA 92/22MCG 30 DOSIS POLVO PARA INHALACION (UNIDOSIS)
        1 DOSIS CADA 24 HORAS Custo Trat/mes: 48.53 €

        Outros Tratamentos
        ENALAPRIL 5MG 28 COMPRIMIDOS
        1 COMPRIMIDO CADA 12 HORAS

        Vostede non ten que voltar a por receitas ata o: 17/01/2027
        Impreso o 10/11/2026 por diselpro
        Este documento é un resumo informativo e non substitúe a receita.
        Páxina 1 de 1
    """.trimIndent()

    @Test
    fun `interpreta la hoja del sergas y descarta los datos del paciente`() {
        val medications = MedicationListParser.parse(sergasText)

        assertEquals(3, medications.size)

        val ryaltr = medications[0]
        assertEquals("RYALTRIS 25/600MCG/PULSACION", ryaltr.name)
        assertEquals("2", ryaltr.doseText)
        assertEquals(DoseUnit.Standard.PULSE, ryaltr.unit)
        assertEquals(1, ryaltr.everyNDays)
        assertEquals(listOf(LocalTime.of(9, 0)), ryaltr.times)
        assertTrue(ryaltr.isChronic)

        val relvar = medications[1]
        assertEquals("RELVAR ELLIPTA 92/22MCG", relvar.name)
        assertEquals("1", relvar.doseText)
        assertEquals(DoseUnit.Standard.DOSE, relvar.unit)
        assertTrue(relvar.isChronic)

        val enalapril = medications[2]
        assertEquals("ENALAPRIL 5MG", enalapril.name)
        assertEquals(DoseUnit.Standard.TABLET, enalapril.unit)
        assertEquals(listOf(LocalTime.of(9, 0), LocalTime.of(21, 0)), enalapril.times)
        assertFalse(enalapril.isChronic)
    }

    @Test
    fun `no incluye datos identificativos ni costes en el nombre`() {
        val names = MedicationListParser.parse(sergasText).map { it.name.lowercase() }

        assertFalse(names.any { "paciente" in it })
        assertFalse(names.any { "centro" in it })
        assertFalse(names.any { "doctor" in it })
        assertFalse(names.any { "custo" in it })
        assertFalse(names.any { "páxina" in it })
        assertFalse(names.any { "dni" in it })
        assertFalse(names.any { "nacemento" in it })
        assertFalse(names.any { "tarxeta" in it })
        assertFalse(names.any { "receita" in it })
    }

    @Test
    fun `interpreta cada 48 horas como cada dos dias`() {
        val medications = MedicationListParser.parse(
            """
            Tratamentos de longa duración
            MEDICAMENTO DE PRUEBA 1MG
            1 COMPRIMIDO CADA 48 HORAS
            """.trimIndent()
        )

        assertEquals(1, medications.size)
        assertEquals(2, medications.single().everyNDays)
        assertEquals(listOf(LocalTime.of(9, 0)), medications.single().times)
    }

    @Test
    fun `interpreta ao dia sin intervalo explicito`() {
        val medications = MedicationListParser.parse(
            """
            Tratamentos de longa duración
            MEDICAMENTO DE PRUEBA 5MG
            1 COMPRIMIDO AO DÍA
            """.trimIndent()
        )

        assertEquals(1, medications.size)
        assertEquals(listOf(LocalTime.of(9, 0)), medications.single().times)
        assertEquals(1, medications.single().everyNDays)
    }

    @Test
    fun `interpreta cada ocho horas con tres tomas`() {
        val medications = MedicationListParser.parse(
            """
            Tratamentos de longa duración
            MEDICAMENTO DE PRUEBA 500MG
            1 COMPRIMIDO CADA 8 HORAS
            """.trimIndent()
        )

        assertEquals(
            listOf(LocalTime.of(8, 0), LocalTime.of(16, 0), LocalTime.of(0, 0)),
            medications.single().times
        )
    }

    @Test
    fun `marca la unidad desconocida y usa dosis como respaldo`() {
        val medications = MedicationListParser.parse(
            """
            Tratamentos de longa duración
            MEDICAMENTO DE PRUEBA 10MG
            1 ENVASE CADA 24 HORAS
            """.trimIndent()
        )

        assertEquals(1, medications.size)
        assertEquals(DoseUnit.Standard.DOSE, medications.single().unit)
        assertTrue(MedicationImportWarning.UNKNOWN_UNIT in medications.single().warnings)
    }

    @Test
    fun `devuelve una lista vacia cuando no hay medicamentos`() {
        val medications = MedicationListParser.parse(
            """
            Folla de Medicación Activa
            Paciente: PACIENTE DE PRUEBA
            Información para o Paciente:
            Esta folla non é unha receita.
            """.trimIndent()
        )

        assertTrue(medications.isEmpty())
    }

    @Test
    fun `interpreta cada seis horas con cuatro tomas`() {
        val medications = MedicationListParser.parse(
            """
            Tratamentos de longa duración
            MEDICAMENTO DE PRUEBA 500MG
            1 COMPRIMIDO CADA 6 HORAS
            """.trimIndent()
        )

        assertEquals(
            listOf(
                LocalTime.of(6, 0),
                LocalTime.of(12, 0),
                LocalTime.of(18, 0),
                LocalTime.of(0, 0)
            ),
            medications.single().times
        )
        assertEquals(1, medications.single().everyNDays)
    }

    @Test
    fun `interpreta cada veinticuatro horas como una toma diaria`() {
        val medications = MedicationListParser.parse(
            """
            Tratamentos de longa duración
            MEDICAMENTO DE PRUEBA 20MG
            1 COMPRIMIDO CADA 24 HORAS
            """.trimIndent()
        )

        assertEquals(listOf(LocalTime.of(9, 0)), medications.single().times)
        assertEquals(1, medications.single().everyNDays)
    }

    @Test
    fun `interpreta cada setenta y dos horas como cada tres dias`() {
        val medications = MedicationListParser.parse(
            """
            Tratamentos de longa duración
            METOTREXATO 2,5MG
            1 COMPRIMIDO CADA 72 HORAS
            """.trimIndent()
        )

        assertEquals(3, medications.single().everyNDays)
        assertEquals(listOf(LocalTime.of(9, 0)), medications.single().times)
    }

    @Test
    fun `convierte la dosis decimal con coma`() {
        val medications = MedicationListParser.parse(
            """
            Tratamentos de longa duración
            MEDICAMENTO DE PRUEBA 5MG
            0,5 COMPRIMIDO AO DÍA
            """.trimIndent()
        )

        assertEquals("0.5", medications.single().doseText)
        assertEquals(DoseUnit.Standard.TABLET, medications.single().unit)
    }

    @Test
    fun `interpreta media pastilla como cero coma cinco y no como dos`() {
        val medications = MedicationListParser.parse(
            """
            Tratamentos de longa duración
            ENALAPRIL 5MG 28 COMPRIMIDOS
            1/2 COMPRIMIDO CADA 12 HORAS
            """.trimIndent()
        )

        assertEquals(1, medications.size)
        assertEquals(
            "Media pastilla debe guardarse como 0.5, no como 2",
            "0.5",
            medications.single().doseText
        )
        assertEquals(listOf(LocalTime.of(9, 0), LocalTime.of(21, 0)), medications.single().times)
    }

    @Test
    fun `no usa datos de filiacion como nombre cuando el medicamento no trae concentracion`() {
        val medications = MedicationListParser.parse(
            """
            Folla de Medicación Activa
            TRATAMENTOS DE LONGA DURACIÓN
            OMEPRAZOL
            Data de nacemento: 01/01/1960
            1 CÁPSULA AO DÍA
            """.trimIndent()
        )

        assertEquals(1, medications.size)
        assertEquals(
            "El nombre debe ser el medicamento, nunca una línea de filiación",
            "OMEPRAZOL",
            medications.single().name
        )
    }

    @Test
    fun `recorta el sufijo efg de un generico con presentacion`() {
        val medications = MedicationListParser.parse(
            """
            Tratamentos de longa duración
            ATORVASTATINA 10 MG EFG 28 COMPRIMIDOS RECUBIERTOS
            1 COMPRIMIDO AO DÍA
            """.trimIndent()
        )

        assertEquals("ATORVASTATINA 10 MG", medications.single().name)
    }

    @Test
    fun `conserva una concentracion de un gramo en el nombre`() {
        val medications = MedicationListParser.parse(
            """
            Tratamentos de longa duración
            PARACETAMOL 1 G 20 COMPRIMIDOS
            1 COMPRIMIDO AO DÍA
            """.trimIndent()
        )

        assertEquals("PARACETAMOL 1 G", medications.single().name)
    }

    @Test
    fun `no inventa un medicamento cuando la pauta aparece sin nombre`() {
        val medications = MedicationListParser.parse(
            """
            Tratamentos de longa duración
            1 COMPRIMIDO AO DÍA
            """.trimIndent()
        )

        assertTrue(medications.isEmpty())
    }

    @Test
    fun `acota intervalos de dias y horas fuera de rango con aviso`() {
        val medications = MedicationListParser.parse(
            """
            Tratamentos de longa duración
            MEDICAMENTO CERO 10MG
            1 COMPRIMIDO CADA 0 DÍAS
            MEDICAMENTO EXCESIVO 10MG
            1 COMPRIMIDO CADA 400 DÍAS
            MEDICAMENTO DESBORDADO 10MG
            1 COMPRIMIDO CADA 999999999999 DÍAS
            MEDICAMENTO HORAS EXCESIVAS 10MG
            1 COMPRIMIDO CADA 9600 HORAS
            MEDICAMENTO HORAS DESBORDADAS 10MG
            1 COMPRIMIDO CADA 999999999999 HORAS
            MEDICAMENTO ANUAL 10MG
            1 COMPRIMIDO CADA 365 DÍAS
            """.trimIndent()
        )

        assertEquals(6, medications.size)
        medications.take(5).forEach { med ->
            assertEquals(1, med.everyNDays)
            assertTrue(MedicationImportWarning.INTERVAL_NOT_SUPPORTED in med.warnings)
        }
        val annual = medications[5]
        assertEquals(365, annual.everyNDays)
        assertFalse(MedicationImportWarning.INTERVAL_NOT_SUPPORTED in annual.warnings)
    }

    @Test
    fun `maneja division por cero y redondea fracciones periodicas`() {
        val medications = MedicationListParser.parse(
            """
            Tratamentos de longa duración
            MEDICAMENTO CERO 10MG
            1/0 COMPRIMIDO AO DÍA
            MEDICAMENTO TERCIO 10MG
            1/3 COMPRIMIDO AO DÍA
            MEDICAMENTO DOS TERCIOS 10MG
            2/3 COMPRIMIDO AO DÍA
            """.trimIndent()
        )

        assertEquals(3, medications.size)
        assertEquals("", medications[0].doseText)
        assertTrue(MedicationImportWarning.NO_DOSE in medications[0].warnings)
        assertEquals("0.33", medications[1].doseText)
        assertEquals("0.67", medications[2].doseText)
    }

    @Test
    fun `recorta formas farmaceuticas completas sin presentacion previa`() {
        val medications = MedicationListParser.parse(
            """
            Tratamentos de longa duración
            IBUPROFENO 600 MG COMPRIMIDOS RECUBIERTOS
            1 COMPRIMIDO CADA 8 HORAS
            OMEPRAZOL 20 MG CÁPSULAS
            1 CÁPSULA AO DÍA
            NASONEX 50 MCG PULVERIZACIÓN NASAL
            1 PULVERIZACIÓN AO DÍA
            """.trimIndent()
        )

        assertEquals(3, medications.size)
        assertEquals("IBUPROFENO 600 MG", medications[0].name)
        assertEquals("OMEPRAZOL 20 MG", medications[1].name)
        assertEquals("NASONEX 50 MCG", medications[2].name)
        assertEquals(DoseUnit.Standard.PUFF, medications[2].unit)
    }

    @Test
    fun `reconoce pulsacion con tilde y pulverizaciones`() {
        val medications = MedicationListParser.parse(
            """
            Tratamentos de longa duración
            SPRAY UNO 50MCG
            1 PULSACIÓN AO DÍA
            SPRAY DOS 50MCG
            2 PULSACIÓNS AO DÍA
            SPRAY TRES 50MCG
            2 PULVERIZACIONES CADA 12 HORAS
            """.trimIndent()
        )

        assertEquals(3, medications.size)
        assertEquals(DoseUnit.Standard.PULSE, medications[0].unit)
        assertEquals(DoseUnit.Standard.PULSE, medications[1].unit)
        assertEquals(DoseUnit.Standard.PUFF, medications[2].unit)
    }

    @Test
    fun `interpreta hoja de sacyl con abreviaturas e ignora dosis maxima`() {
        val medications = MedicationListParser.parse(
            """
            Medicamento	Posología	Instrucciones
            OMEPRAZOL 20MG CAPSULAS	1 CAPS CADA 24 HORAS	Tomar en ayunas
            IBUPROFENO 600MG COMPRIMIDOS	1 COMP CADA 8 HORAS	Disp: 01/01/2026
            PARACETAMOL 1G COMPRIMIDOS	1 CADA 24 HORAS	Precisa/Visado
            DOSIS MÁXIMA: 4 COMP CADA 7 DÍAS
            """.trimIndent()
        )

        assertEquals(3, medications.size)
        assertEquals("OMEPRAZOL 20MG", medications[0].name)
        assertEquals(DoseUnit.Standard.CAPSULE, medications[0].unit)
        assertEquals("IBUPROFENO 600MG", medications[1].name)
        assertEquals(DoseUnit.Standard.TABLET, medications[1].unit)
        assertEquals(listOf(LocalTime.of(8, 0), LocalTime.of(16, 0), LocalTime.of(0, 0)), medications[1].times)
        assertEquals("PARACETAMOL 1G", medications[2].name)
        assertEquals(DoseUnit.Standard.TABLET, medications[2].unit)
    }

    @Test
    fun `interpreta tabla de catsalut y marca seccion prn como sin horario`() {
        val medications = MedicationListParser.parse(
            """
            Tractaments de llarga durada
            Medicament	Dosi i freqüència	Comentaris
            METFORMINA 850MG COMPRIMIDOS	1 Unitat cada 12 hores	
            Tractaments a seguir en cas que ho necessiteu
            PARACETAMOL 1G COMPRIMIDOS	Segons pauta	Si ho necessiteu, preneu 1 comprimit cada 8 hores
            """.trimIndent()
        )

        assertEquals(2, medications.size)
        assertTrue(medications[0].isChronic)
        assertEquals(listOf(LocalTime.of(9, 0), LocalTime.of(21, 0)), medications[0].times)
        assertFalse(medications[1].isChronic)
        assertTrue(medications[1].times.isEmpty())
        assertTrue(MedicationImportWarning.AS_NEEDED in medications[1].warnings)
    }

    @Test
    fun `interpreta tabla real de asturias y murcia con codigo previo y periodo sin indicadores`() {
        val medications = MedicationListParser.parse(
            """
            Fecha prescrip.	Código	Denominación	Tipo	Cant.	Período	Int.	Indicaciones	Durac.	Fecha Revisión
            15/01/2023	P33179 ALENDRONICO ACIDO 70MG 4 COMPRIMIDOS PVP: 12,30 €	C	1.00	168	Horas	1 0 0 0	335	15/01/2024
            01/02/2023	6938994	ZOMIG 2,5MG 3 COMPRIMIDOS	A	1.0	3	días	0 0 0 0	88	22/04/2023
            """.trimIndent()
        )

        assertEquals(2, medications.size)
        assertEquals("ALENDRONICO ACIDO 70MG", medications[0].name)
        assertTrue(medications[0].isChronic)
        assertEquals(7, medications[0].everyNDays)
        assertEquals(listOf(LocalTime.of(9, 0)), medications[0].times)
        assertEquals(DoseUnit.Standard.TABLET, medications[0].unit)

        assertEquals("ZOMIG 2,5MG", medications[1].name)
        assertFalse(medications[1].isChronic)
        assertEquals(3, medications[1].everyNDays)
        assertEquals(listOf(LocalTime.of(9, 0)), medications[1].times)
        assertFalse(MedicationImportWarning.AS_NEEDED in medications[1].warnings)
        assertFalse(MedicationImportWarning.NO_SCHEDULE in medications[1].warnings)
    }

    @Test
    fun `interpreta pautas de baleares valencia sanitas y rempe`() {
        val medications = MedicationListParser.parse(
            """
            Qué debo tomar de forma habitual
            ATORVASTATINA 20MG COMPRIMIDOS
            1 COMPRIMIDO a las 21:00h Cada día VÍA ORAL
            METHOTREXATO 10MG
            1 COMPRIMIDO a las 9:00h Cada 2 semanas
            SIMVASTATINA 20MG COMPRIMIDOS
            1 COMPRIMIDO en la cena
            6558713 PARACETAMOL CINFA EFG - 1 g 20 SOBRES POLVO EFERVESCENTE
            1 sobre cada 1 días durante 30 Días
            OMEPRAZOL 20MG CAPSULAS
            1 sobre en el desayuno durante 40 días desde 21/07/2020 hasta 29/08/2020
            """.trimIndent()
        )

        assertEquals(5, medications.size)
        assertEquals(listOf(LocalTime.of(21, 0)), medications[0].times)
        assertEquals(14, medications[1].everyNDays)
        assertEquals(listOf(LocalTime.of(21, 0)), medications[2].times)
        assertEquals("PARACETAMOL CINFA", medications[3].name)
        assertEquals(DoseUnit.Standard.SACHET, medications[3].unit)
        assertEquals(listOf(LocalTime.of(9, 0)), medications[4].times)
    }

    @Test
    fun `ignora seccion de medicacion suspendida y limpia cabeceras multipagina`() {
        val medications = MedicationListParser.parse(
            """
            Hoja de Medicación Activa
            Paciente: PACIENTE DE PRUEBA
            ENALAPRIL 5MG COMPRIMIDOS
            1-0-1
            Página 1 de 2
            ${'\u000C'}
            Hoja de Medicación Activa
            Paciente: PACIENTE DE PRUEBA
            Deje de tomar estos tratamientos
            ASPIRINA 100MG COMPRIMIDOS
            1 COMPRIMIDO AO DÍA
            Página 2 de 2
            """.trimIndent()
        )

        assertEquals(1, medications.size)
        assertEquals("ENALAPRIL 5MG", medications.single().name)
    }

    @Test
    fun `no crea medicamentos fantasma desde lineas de instrucciones de rempe`() {
        val medications = MedicationListParser.parse(
            """
            6558713 PARACETAMOL CINFA EFG - 1 g 20 SOBRES POLVO EFERVESCENTE
            1 sobre en el desayuno durante 30 días desde 01/01/2026 hasta 31/01/2026
            INSTRUCCIONES PARA EL PACIENTE
            Tomar por la mañana con abundante agua
            ADVERTENCIAS PARA EL FARMACÉUTICO
            No dispensar sin receta
            6543210 OMEPRAZOL NORMON 20MG 28 CAPSULAS
            1 cápsula en ayunas durante 40 días
            """.trimIndent()
        )

        assertEquals(2, medications.size)
        assertEquals("PARACETAMOL CINFA", medications[0].name)
        assertEquals("OMEPRAZOL NORMON 20MG", medications[1].name)
        assertFalse(medications.any { it.name.equals("Tomar", ignoreCase = true) })
    }

    @Test
    fun `conserva pautas identicas repetidas en distintas paginas`() {
        val medications = MedicationListParser.parse(
            """
            Hoja de Medicación Activa
            ENALAPRIL 5MG COMPRIMIDOS
            1 COMPRIMIDO CADA 24 HORAS
            ${'\u000C'}
            Hoja de Medicación Activa
            ATORVASTATINA 20MG COMPRIMIDOS
            1 COMPRIMIDO CADA 24 HORAS
            """.trimIndent()
        )

        assertEquals(2, medications.size)
        assertEquals("ENALAPRIL 5MG", medications[0].name)
        assertEquals("ATORVASTATINA 20MG", medications[1].name)
    }
}
