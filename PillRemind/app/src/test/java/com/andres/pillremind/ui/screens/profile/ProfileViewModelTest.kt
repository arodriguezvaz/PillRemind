package com.andres.pillremind.ui.screens.profile

import android.net.Uri
import com.andres.pillremind.data.local.session.SessionManager
import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.data.utils.ImageStore
import com.andres.pillremind.domain.model.BloodType
import com.andres.pillremind.domain.model.Medication
import com.andres.pillremind.domain.model.Profile
import com.andres.pillremind.domain.model.Sex
import com.andres.pillremind.domain.repository.IntakeRepository
import com.andres.pillremind.domain.repository.MedicationRepository
import com.andres.pillremind.domain.repository.ProfileRepository
import com.andres.pillremind.notifications.IntakeNotifications
import com.andres.pillremind.notifications.ReminderScheduler
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pruebas de la gestión de perfiles, sus imágenes y la limpieza al borrar.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    private val profileRepository = mockk<ProfileRepository>(relaxed = true)
    private val medicationRepository = mockk<MedicationRepository>(relaxed = true)
    private val sessionManager = mockk<SessionManager>(relaxed = true)
    private val reminderScheduler = mockk<ReminderScheduler>(relaxed = true)
    private val intakeRepository = mockk<IntakeRepository>()
    private val intakeNotifications = mockk<IntakeNotifications>(relaxed = true)
    private val imageStore = mockk<ImageStore>(relaxed = true)

    private lateinit var viewModel: ProfileViewModel

    private val profileId = 10
    private val userId = 1
    private val createdAt = LocalDateTime.of(2026, 10, 1, 9, 0)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { sessionManager.activeUserId } returns flowOf(userId)
        every { sessionManager.activeProfileId } returns flowOf(profileId)
        every { medicationRepository.getAllMedications(profileId) } returns flowOf(emptyList())
        viewModel = ProfileViewModel(
            profileRepository = profileRepository,
            medicationRepository = medicationRepository,
            sessionManager = sessionManager,
            reminderScheduler = reminderScheduler,
            intakeRepository = intakeRepository,
            intakeNotifications = intakeNotifications,
            imageStore = imageStore,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `addProfile guarda los datos medicos y normaliza los textos vacios`() = runTest {
        val inserted = slot<Profile>()
        coEvery { profileRepository.insertProfile(capture(inserted)) } returns 1L

        viewModel.addProfile(
            nombre = "  Luis  ",
            birthDate = LocalDate.of(1985, 3, 20),
            sex = Sex.MALE,
            bloodType = BloodType.A_POSITIVE,
            allergies = "   ",
            medicalNotes = "  Diabetes  ",
            healthCardNumber = "  SIP-123  "
        )

        assertEquals("Luis", inserted.captured.name)
        assertEquals(LocalDate.of(1985, 3, 20), inserted.captured.birthDate)
        assertEquals(Sex.MALE, inserted.captured.sex)
        assertEquals(BloodType.A_POSITIVE, inserted.captured.bloodType)
        assertNull(inserted.captured.allergies)
        assertEquals("Diabetes", inserted.captured.medicalNotes)
        assertEquals("SIP-123", inserted.captured.healthCardNumber)
    }

    @Test
    fun `updateProfile conserva createdAt y normaliza los textos vacios`() = runTest {
        val currentProfile = Profile(
            id = profileId,
            usuarioId = userId,
            name = "Ana",
            createdAt = createdAt,
            updatedAt = createdAt
        )
        coEvery { profileRepository.getProfileByIdOnce(profileId) } returns currentProfile
        coEvery { profileRepository.updateProfile(any()) } just Runs
        val updated = slot<Profile>()

        viewModel.updateProfile(
            nombre = "  Ana María  ",
            birthDate = LocalDate.of(1990, 5, 12),
            sex = Sex.FEMALE,
            bloodType = BloodType.O_NEGATIVE,
            allergies = "  ",
            medicalNotes = "  Asma  ",
            healthCardNumber = "  "
        )

        coVerify { profileRepository.updateProfile(capture(updated)) }
        assertEquals("Ana María", updated.captured.name)
        assertEquals(createdAt, updated.captured.createdAt)
        assertEquals(LocalDate.of(1990, 5, 12), updated.captured.birthDate)
        assertEquals(Sex.FEMALE, updated.captured.sex)
        assertEquals(BloodType.O_NEGATIVE, updated.captured.bloodType)
        assertNull(updated.captured.allergies)
        assertEquals("Asma", updated.captured.medicalNotes)
        assertNull(updated.captured.healthCardNumber)
    }

    @Test
    fun `updateProfile borra la imagen anterior solo despues de confirmar en Room`() = runTest {
        val oldPath = "/files/old_profile.jpg"
        val newPath = "/files/new_profile.jpg"
        val newUri = mockk<Uri>()
        val currentProfile = Profile(
            id = profileId,
            usuarioId = userId,
            name = "Ana",
            urlImagen = oldPath,
        )
        coEvery { profileRepository.getProfileByIdOnce(profileId) } returns currentProfile
        coEvery { imageStore.copyToInternalStorage(newUri, "profile") } returns newPath
        coEvery { profileRepository.updateProfile(any()) } just Runs
        var savedPath: String? = null

        viewModel.updateProfile(
            nombre = "Ana",
            newPhotoUri = newUri,
            currentImagePath = oldPath,
        ) { savedPath = it }

        coVerifyOrder {
            imageStore.copyToInternalStorage(newUri, "profile")
            profileRepository.updateProfile(any())
            imageStore.delete(oldPath)
        }
        assertEquals(newPath, savedPath)
    }

    @Test
    fun `deleteProfile cancela las alarmas y notificaciones del perfil`() = runTest {
        val profile = Profile(id = profileId, usuarioId = userId, name = "Ana")
        coEvery { intakeRepository.getIntakeIdsByProfileId(profileId) } returns listOf(11, 12)
        coEvery { reminderScheduler.cancelFutureForProfile(profileId) } returns Unit
        coEvery { profileRepository.deleteProfile(profile) } just Runs
        var deleted = false

        viewModel.deleteProfile(profile) { deleted = true }

        coVerify { profileRepository.deleteProfile(profile) }
        coVerify { reminderScheduler.cancelFutureForProfile(profileId, any()) }
        coVerify { intakeNotifications.cancelAll(listOf(11, 12)) }
        assertTrue(deleted)
    }

    @Test
    fun `deleteProfile borra la foto del perfil y las fotos de sus medicamentos tras Room`() = runTest {
        val profile = Profile(
            id = profileId,
            usuarioId = userId,
            name = "Ana",
            urlImagen = "/files/profile_ana.jpg",
        )
        val activeMed = Medication(
            id = 1,
            profileId = profileId,
            name = "Enalapril",
            imageUrl = "/files/med_1.jpg",
            dose = 10.0,
            unit = DoseUnit.Standard.MG,
            startDate = LocalDate.of(2026, 1, 1),
        )
        val archivedMed = Medication(
            id = 2,
            profileId = profileId,
            name = "Ibuprofeno",
            imageUrl = "/files/med_2.jpg",
            dose = 600.0,
            unit = DoseUnit.Standard.MG,
            startDate = LocalDate.of(2026, 1, 1),
            deletedAt = LocalDateTime.of(2026, 2, 1, 10, 0),
        )
        every { medicationRepository.getAllMedications(profileId) } returns flowOf(
            listOf(activeMed, archivedMed)
        )
        coEvery { intakeRepository.getIntakeIdsByProfileId(profileId) } returns listOf(11, 12)
        coEvery { reminderScheduler.cancelFutureForProfile(profileId) } returns Unit
        coEvery { profileRepository.deleteProfile(profile) } just Runs

        viewModel.deleteProfile(profile)

        coVerifyOrder {
            intakeRepository.getIntakeIdsByProfileId(profileId)
            medicationRepository.getAllMedications(profileId)
            profileRepository.deleteProfile(profile)
            imageStore.deleteAll(listOf("/files/med_1.jpg", "/files/med_2.jpg", "/files/profile_ana.jpg"))
            intakeNotifications.cancelAll(listOf(11, 12))
        }
    }

    @Test
    fun `addProfile ignora doble pulsacion mientras hay un guardado en curso`() = runTest {
        val gate = CompletableDeferred<Long>()
        coEvery { profileRepository.insertProfile(any()) } coAnswers { gate.await() }
        var savedCount = 0

        viewModel.addProfile(nombre = "Luis") { savedCount++ }
        assertTrue(viewModel.isSaving.value)

        viewModel.addProfile(nombre = "Luis") { savedCount++ }

        gate.complete(1L)

        assertFalse(viewModel.isSaving.value)
        assertEquals(1, savedCount)
        coVerify(exactly = 1) { profileRepository.insertProfile(any()) }
    }
}
