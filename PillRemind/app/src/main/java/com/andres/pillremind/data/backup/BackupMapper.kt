package com.andres.pillremind.data.backup

import com.andres.pillremind.data.local.entity.IntakeEntity
import com.andres.pillremind.data.local.entity.MedicationEntity
import com.andres.pillremind.data.local.entity.ProfileEntity
import com.andres.pillremind.data.local.entity.ScheduleEntity
import com.andres.pillremind.data.local.entity.UserEntity
import com.andres.pillremind.data.mapper.toEntity
import com.andres.pillremind.domain.model.DoseUnit
import java.time.LocalDateTime

/**
 * Conjunto de entidades de la base de datos usado al exportar o importar una
 * copia de seguridad.
 */
data class BackupEntities(
    val users: List<UserEntity>,
    val profiles: List<ProfileEntity>,
    val medications: List<MedicationEntity>,
    val schedules: List<ScheduleEntity>,
    val intakes: List<IntakeEntity>
)

/**
 * Alias semántico de [BackupEntities] para los datos leídos antes de exportar.
 */
typealias BackupSnapshot = BackupEntities

/**
 * Convierte el snapshot de la base de datos en el DTO que se serializa.
 *
 * @param imagePaths Mapa de ruta absoluta de imagen a ruta relativa dentro del ZIP.
 * @param appVersion Versión de la aplicación que genera la copia.
 * @param exportedAt Momento de la exportación.
 */
fun BackupSnapshot.toBackupFile(
    imagePaths: Map<String, String>,
    appVersion: String,
    exportedAt: LocalDateTime = LocalDateTime.now()
): BackupFileDto = BackupFileDto(
    format = BackupFormat.NAME,
    formatVersion = BackupFormat.VERSION,
    appVersion = appVersion,
    exportedAt = exportedAt.toString(),
    users = users.map { it.toBackupDto() },
    profiles = profiles.map { it.toBackupDto(imagePaths) },
    medications = medications.map { it.toBackupDto(imagePaths) },
    schedules = schedules.map { it.toBackupDto() },
    intakes = intakes.map { it.toBackupDto() }
)

/**
 * Convierte el DTO importado en entidades de Room.
 *
 * @param imagePaths Mapa de ruta relativa del ZIP a ruta absoluta restaurada.
 */
fun BackupFileDto.toEntities(imagePaths: Map<String, String>): BackupEntities = BackupEntities(
    users = users.map { it.toEntity() },
    profiles = profiles.map { it.toEntity(imagePaths) },
    medications = medications.map { it.toEntity(imagePaths) },
    schedules = schedules.map { it.toEntity() },
    intakes = intakes.map { it.toEntity() }
)

private fun UserEntity.toBackupDto(): BackupUserDto = BackupUserDto(
    id = id,
    createdAt = createdAt.toString(),
    updatedAt = updatedAt.toString()
)

private fun ProfileEntity.toBackupDto(imagePaths: Map<String, String>): BackupProfileDto =
    BackupProfileDto(
        id = id,
        usuarioId = usuarioId,
        name = name,
        imagePath = imageUrl?.let { imagePaths[it] },
        birthDate = birthDate?.toString(),
        sex = sex?.name,
        bloodType = bloodType?.name,
        allergies = allergies,
        medicalNotes = medicalNotes,
        healthCardNumber = healthCardNumber,
        createdAt = createdAt.toString(),
        updatedAt = updatedAt.toString()
    )

private fun MedicationEntity.toBackupDto(imagePaths: Map<String, String>): BackupMedicationDto =
    BackupMedicationDto(
        id = id,
        profileId = profileId,
        name = name,
        dose = dose,
        unit = DoseUnit.fromCode(unit).code,
        isChronic = isChronic,
        startDate = startDate.toString(),
        endDate = endDate?.toString(),
        imagePath = imageUrl?.let { imagePaths[it] },
        leafletUrl = leafletUrl,
        createdAt = createdAt.toString(),
        updatedAt = updatedAt.toString(),
        deletedAt = deletedAt?.toString()
    )

private fun ScheduleEntity.toBackupDto(): BackupScheduleDto = BackupScheduleDto(
    id = id,
    medicationId = medicationId,
    type = type.name,
    weekDay = weekDay?.name,
    intervalDays = intervalDays,
    dayOfMonth = dayOfMonth,
    clampToLastDay = clampToLastDay,
    monthWeek = monthWeek,
    onDays = onDays,
    offDays = offDays,
    time = time.toString()
)

private fun IntakeEntity.toBackupDto(): BackupIntakeDto = BackupIntakeDto(
    id = id,
    medicationId = medicationId,
    scheduleId = scheduleId,
    scheduledAt = scheduledAt.toString(),
    takenAt = takenAt?.toString(),
    medicationNameSnapshot = medicationNameSnapshot,
    doseSnapshot = doseSnapshot,
    unitSnapshot = DoseUnit.fromCode(unitSnapshot).code,
    createdAt = createdAt.toString(),
    updatedAt = updatedAt.toString()
)

private fun BackupUserDto.toEntity(): UserEntity = UserEntity(
    id = id,
    createdAt = parseBackupDateTime(createdAt, "usuario"),
    updatedAt = parseBackupDateTime(updatedAt, "usuario")
)

private fun BackupProfileDto.toEntity(imagePaths: Map<String, String>): ProfileEntity =
    ProfileEntity(
        id = id,
        usuarioId = usuarioId,
        name = name,
        imageUrl = resolveImagePath(imagePath, imagePaths),
        birthDate = birthDate?.let { parseBackupDate(it, "perfil") },
        sex = parseBackupSex(sex, "perfil"),
        bloodType = parseBackupBloodType(bloodType, "perfil"),
        allergies = allergies,
        medicalNotes = medicalNotes,
        healthCardNumber = healthCardNumber,
        createdAt = parseBackupDateTime(createdAt, "perfil"),
        updatedAt = parseBackupDateTime(updatedAt, "perfil")
    )

private fun BackupMedicationDto.toEntity(imagePaths: Map<String, String>): MedicationEntity =
    MedicationEntity(
        id = id,
        profileId = profileId,
        name = name,
        dose = dose,
        unit = DoseUnit.fromCode(unit).code,
        isChronic = isChronic,
        startDate = parseBackupDate(startDate, "medicamento"),
        endDate = endDate?.let { parseBackupDate(it, "medicamento") },
        imageUrl = resolveImagePath(imagePath, imagePaths),
        leafletUrl = leafletUrl,
        createdAt = parseBackupDateTime(createdAt, "medicamento"),
        updatedAt = parseBackupDateTime(updatedAt, "medicamento"),
        deletedAt = deletedAt?.let { parseBackupDateTime(it, "medicamento") }
    )

private fun BackupScheduleDto.toEntity(): ScheduleEntity = toRule().toEntity(
    id = id,
    medicationId = medicationId,
    time = parseBackupTime(time, "horario")
)

private fun BackupIntakeDto.toEntity(): IntakeEntity = IntakeEntity(
    id = id,
    medicationId = medicationId,
    scheduleId = scheduleId,
    scheduledAt = parseBackupDateTime(scheduledAt, "toma"),
    takenAt = takenAt?.let { parseBackupDateTime(it, "toma") },
    medicationNameSnapshot = medicationNameSnapshot,
    doseSnapshot = doseSnapshot,
    unitSnapshot = DoseUnit.fromCode(unitSnapshot).code,
    createdAt = parseBackupDateTime(createdAt, "toma"),
    updatedAt = parseBackupDateTime(updatedAt, "toma")
)

private fun resolveImagePath(
    archivePath: String?,
    imagePaths: Map<String, String>
): String? {
    if (archivePath == null) return null
    return imagePaths[archivePath]
        ?: throw BackupException(
            BackupError.MISSING_IMAGES,
            "La copia no contiene la imagen $archivePath"
        )
}
