package com.andres.pillremind.ui.screens.profile

import android.net.Uri
import com.andres.pillremind.R
import com.andres.pillremind.data.local.session.SessionManager
import com.andres.pillremind.data.utils.ImageStore
import com.andres.pillremind.domain.model.Profile
import com.andres.pillremind.domain.repository.IntakeRepository
import com.andres.pillremind.domain.repository.MedicationRepository
import com.andres.pillremind.domain.repository.ProfileRepository
import com.andres.pillremind.notifications.IntakeNotifications
import com.andres.pillremind.notifications.ReminderScheduler
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Pruebas de los caminos de error de [ProfileViewModel] (notificaciones e imágenes).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ProfileViewModelNotificationFailureTest {

    private val profileRepository = mockk<ProfileRepository>(relaxed = true)
    private val medicationRepository = mockk<MedicationRepository>(relaxed = true)
    private val sessionManager = mockk<SessionManager>(relaxed = true)
    private val reminderScheduler = mockk<ReminderScheduler>(relaxed = true)
    private val intakeRepository = mockk<IntakeRepository>()
    private val intakeNotifications = mockk<IntakeNotifications>(relaxed = true)
    private val imageStore = mockk<ImageStore>(relaxed = true)

    private val profileId = 10
    private val userId = 1

    private lateinit var viewModel: ProfileViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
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
    fun `si falla la cancelacion de notificaciones el perfil se borra y la sesion se limpia`() =
        runTest {
            val profile = Profile(id = profileId, usuarioId = userId, name = "Ana")
            coEvery { intakeRepository.getIntakeIdsByProfileId(profileId) } returns listOf(11)
            coEvery { reminderScheduler.cancelFutureForProfile(profileId) } returns Unit
            coEvery { profileRepository.deleteProfile(profile) } just Runs
            coEvery {
                intakeNotifications.cancelAll(any<Collection<Int>>())
            } throws IllegalStateException("fallo del gestor de notificaciones")
            var deleted = false

            viewModel.deleteProfile(profile) { deleted = true }

            coVerify { profileRepository.deleteProfile(profile) }
            coVerify { sessionManager.clearActiveProfile() }
            assertTrue(deleted)
        }

    @Test
    fun `si falla el borrado en Room no borra imagenes ni limpia sesion`() = runTest {
        val profile = Profile(
            id = profileId,
            usuarioId = userId,
            name = "Ana",
            urlImagen = "/files/profile_ana.jpg",
        )
        coEvery { intakeRepository.getIntakeIdsByProfileId(profileId) } returns listOf(11)
        coEvery { reminderScheduler.cancelFutureForProfile(profileId) } returns Unit
        coEvery {
            profileRepository.deleteProfile(profile)
        } throws IllegalStateException("fallo de Room")
        var deleted = false

        viewModel.deleteProfile(profile) { deleted = true }

        coVerify(exactly = 0) { imageStore.deleteAll(any()) }
        coVerify(exactly = 0) { sessionManager.clearActiveProfile() }
        assertFalse(deleted)
        assertEquals(R.string.profile_error_delete, viewModel.errorMessageRes.value)
    }

    @Test
    fun `si falla la actualizacion conserva la imagen anterior y limpia la nueva`() = runTest {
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
        coEvery {
            profileRepository.updateProfile(any())
        } throws IllegalStateException("fallo de Room")
        var saved = false

        viewModel.updateProfile(
            nombre = "Ana",
            newPhotoUri = newUri,
            currentImagePath = oldPath,
        ) { saved = true }

        coVerify(exactly = 0) { imageStore.delete(oldPath) }
        coVerify(exactly = 1) { imageStore.delete(newPath) }
        assertFalse(saved)
        assertEquals(R.string.profile_error_save, viewModel.errorMessageRes.value)
    }
}
