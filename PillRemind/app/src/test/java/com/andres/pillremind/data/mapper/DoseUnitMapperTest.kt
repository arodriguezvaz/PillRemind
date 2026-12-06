package com.andres.pillremind.data.mapper

import com.andres.pillremind.data.local.entity.IntakeEntity
import com.andres.pillremind.data.local.entity.MedicationEntity
import com.andres.pillremind.domain.model.DoseUnit
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pruebas de la conversión de unidades en el límite con Room: las entidades
 * guardan el código estable como texto, y las etiquetas legacy en español o
 * inglés que ya hubiera en la base de datos se normalizan al leer.
 */
class DoseUnitMapperTest {

    private val now = LocalDateTime.of(2026, 11, 20, 9, 0)

    private fun medicationEntity(unit: String) = MedicationEntity(
        id = 1,
        profileId = 1,
        name = "Ibuprofeno",
        dose = 600.0,
        unit = unit,
        startDate = LocalDate.of(2026, 10, 1),
        createdAt = now,
        updatedAt = now
    )

    private fun intakeEntity(unitSnapshot: String) = IntakeEntity(
        id = 1,
        medicationId = 1,
        scheduledAt = now,
        medicationNameSnapshot = "Ibuprofeno",
        doseSnapshot = 600.0,
        unitSnapshot = unitSnapshot,
        createdAt = now,
        updatedAt = now
    )

    @Test
    fun `toDomain normaliza etiquetas legacy en español`() {
        assertEquals(DoseUnit.Standard.TABLET, medicationEntity("comprimidos").toDomain().unit)
        assertEquals(DoseUnit.Standard.PULSE, medicationEntity("pulsaciones").toDomain().unit)
        assertEquals(
            DoseUnit.Standard.CAPSULE,
            intakeEntity("cápsulas").toDomain().unitSnapshot
        )
    }

    @Test
    fun `toDomain normaliza etiquetas legacy en inglés`() {
        assertEquals(DoseUnit.Standard.TABLET, medicationEntity("tablets").toDomain().unit)
        assertEquals(DoseUnit.Standard.PULSE, medicationEntity("pulses").toDomain().unit)
        assertEquals(DoseUnit.Standard.DROP, intakeEntity("drops").toDomain().unitSnapshot)
    }

    @Test
    fun `toDomain conserva unidades desconocidas como Other`() {
        assertEquals(
            DoseUnit.Other("grageas"),
            medicationEntity("grageas").toDomain().unit
        )
    }

    @Test
    fun `toEntity guarda el código estable`() {
        val domain = medicationEntity("comprimidos").toDomain()

        assertEquals("tablet", domain.toEntity().unit)
        assertEquals("mg", medicationEntity("mg").toDomain().toEntity().unit)
        assertEquals(
            "grageas",
            intakeEntity("grageas").toDomain().toEntity().unitSnapshot
        )
    }
}
