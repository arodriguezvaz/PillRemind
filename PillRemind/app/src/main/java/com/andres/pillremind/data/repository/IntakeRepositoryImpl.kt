package com.andres.pillremind.data.repository

import androidx.room.withTransaction
import com.andres.pillremind.data.local.dao.IntakeDao
import com.andres.pillremind.data.local.dao.MedicationDao
import com.andres.pillremind.data.local.dao.ScheduleDao
import com.andres.pillremind.data.local.database.AppDatabase
import com.andres.pillremind.data.local.session.SessionManager
import com.andres.pillremind.data.mapper.toDomain
import com.andres.pillremind.data.mapper.toEntity
import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.domain.model.Intake
import com.andres.pillremind.domain.model.IntakeWithMedication
import com.andres.pillremind.domain.model.StatisticsIntake
import com.andres.pillremind.domain.model.occursOn
import com.andres.pillremind.domain.repository.IntakeRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class IntakeRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val intakeDao: IntakeDao,
    private val scheduleDao: ScheduleDao,
    private val medicationDao: MedicationDao,
    private val sessionManager: SessionManager,
) :
    IntakeRepository {

    companion object {
        private const val MEDICATION_IDS_CHUNK_SIZE = 500
    }

    /**
     * Genera e inserta en la base de datos las tomas programadas dentro
     * del rango indicado de forma atómica.
     */
    override suspend fun createIntakes(desde: LocalDate, hasta: LocalDate): List<Intake> =
        database.withTransaction {
            // Carga los horarios y los medicamentos una sola vez para evitar
            // consultas repetidas por cada día y por cada horario.
            val horarios = scheduleDao.getAllSchedulesOnce().map { it.toDomain() }
            if (horarios.isEmpty()) return@withTransaction emptyList()

            val medicamentos = horarios
                .map { it.medicationId }
                .distinct()
                .chunked(MEDICATION_IDS_CHUNK_SIZE)
                .flatMap { chunk -> medicationDao.getMedicationsByIdsOnce(chunk) }
                .associateBy { it.id }

            val tomasAInsertar = mutableListOf<Intake>()

            var dia = desde
            while (!dia.isAfter(hasta)) {
                for (horario in horarios) {
                    val med = medicamentos[horario.medicationId] ?: continue
                    if (med.deletedAt != null) continue
                    if (med.startDate > dia) continue
                    if (med.endDate != null && med.endDate < dia) continue
                    if (!horario.rule.occursOn(dia, med.startDate)) continue

                    tomasAInsertar += Intake(
                        medicationId = med.id,
                        scheduleId = horario.id,
                        scheduledAt = LocalDateTime.of(dia, horario.time),
                        medicationNameSnapshot = med.name,
                        doseSnapshot = med.dose,
                        unitSnapshot = DoseUnit.fromCode(med.unit)
                    )
                }
                dia = dia.plusDays(1)
            }

            // Elimina posibles duplicados en el mismo lote preservando la primera ocurrencia.
            val tomasUnicas = tomasAInsertar.distinctBy { it.medicationId to it.scheduledAt }
            // Inserta las tomas. Room devuelve -1 para las que ya existían por la
            // restricción UNIQUE, así que después se consultan sus IDs reales.
            if (tomasUnicas.isEmpty()) return@withTransaction emptyList()

            val ids = intakeDao.insertIntakes(tomasUnicas.map { it.toEntity() })
            // Solo hace falta recuperar IDs si alguna toma ya existía.
            val existentes = if (ids.any { it == -1L }) {
                intakeDao.getIntakesBetween(
                    desde.atStartOfDay(),
                    hasta.atTime(LocalTime.MAX)
                ).associateBy { it.medicationId to it.scheduledAt }
            } else {
                emptyMap()
            }

            tomasUnicas.mapIndexedNotNull { index, intake ->
                val resolvedId = existentes[intake.medicationId to intake.scheduledAt]?.id
                    ?: ids.getOrNull(index)?.toInt()?.takeIf { it > 0 }
                resolvedId?.let { intake.copy(id = it) }
            }
        }

    override suspend fun markTaken(intakeId: Int, takenAt: LocalDateTime?) {
        intakeDao.markTaken(intakeId, takenAt, LocalDateTime.now())
    }

    override suspend fun getIntakeById(intakeId: Int): Intake? {
        return intakeDao.getIntakeById(intakeId)?.toDomain()
    }

    override fun observeIntakesForDay(
        profileId: Int,
        date: LocalDate
    ): Flow<List<IntakeWithMedication>> {
        return intakeDao.observeIntakesForDay(
            date.atStartOfDay(),
            date.atTime(LocalTime.MAX),
            profileId
        ).map { rows -> rows.map { it.toDomain() } }
    }

    override suspend fun getLastGeneratedDate(): LocalDate {
        // Si todavía no se ha generado ninguna ventana, se empieza hoy para no
        // crear un historial ficticio de tomas pasadas.
        return sessionManager.lastGeneratedDate.first()
            ?: LocalDate.now()
    }

    override suspend fun saveLastGeneratedDate(fecha: LocalDate) {
        sessionManager.saveLastGeneratedDate(fecha)
    }

    override suspend fun getFutureIntakesByMedicationId(
        medicationId: Int,
        date: LocalDateTime
    ): List<Intake> {
        return intakeDao.getFutureIntakesByMedicationId(medicationId, date).map { it.toDomain() }
    }

    override suspend fun getFutureIntakesByProfileId(
        profileId: Int,
        date: LocalDateTime
    ): List<Intake> {
        return intakeDao.getFutureIntakesByProfileId(profileId, date).map { it.toDomain() }
    }

    override suspend fun getIntakeIdsByMedicationId(medicationId: Int): List<Int> {
        return intakeDao.getIntakeIdsByMedicationId(medicationId)
    }

    override suspend fun getIntakeIdsByProfileId(profileId: Int): List<Int> {
        return intakeDao.getIntakeIdsByProfileId(profileId)
    }

    override fun observeStatisticsIntakes(
        profileId: Int,
        from: LocalDateTime,
        to: LocalDateTime
    ): Flow<List<StatisticsIntake>> {
        return intakeDao.observeStatisticsIntakes(profileId, from, to)
            .map { rows -> rows.map { it.toDomain() } }
    }

    override fun observeHistoryIntakes(
        profileId: Int,
        from: LocalDateTime?,
        to: LocalDateTime?
    ): Flow<List<StatisticsIntake>> {
        return intakeDao.observeHistoryIntakes(profileId, from, to)
            .map { rows -> rows.map { it.toDomain() } }
    }

    override suspend fun deleteFutureIntakesByMedicationId(medicationId: Int, date: LocalDateTime) {
        intakeDao.deleteFutureIntakesByMedicationId(medicationId, date)
    }
}