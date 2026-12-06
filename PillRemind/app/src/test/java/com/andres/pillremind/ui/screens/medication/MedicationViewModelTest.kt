package com.andres.pillremind.ui.screens.medication

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.data.local.session.SessionManager
import com.andres.pillremind.data.utils.ImageStore
import com.andres.pillremind.domain.model.Intake
import com.andres.pillremind.domain.model.Medication
import com.andres.pillremind.domain.repository.IntakeRepository
import com.andres.pillremind.domain.repository.MedicationRepository
import com.andres.pillremind.domain.repository.ScheduleRepository
import com.andres.pillremind.notifications.IntakeNotifications
import com.andres.pillremind.notifications.ReminderScheduler
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.CancellationException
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pruebas del ciclo de vida de medicamentos (creación, edición, archivo,
 * recuperación, borrado definitivo, imágenes y guardas de concurrencia).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MedicationViewModelTest {

    private val medicationRepository = mockk<MedicationRepository>(relaxed = true)
    private val scheduleRepository = mockk<ScheduleRepository>(relaxed = true)
    private val intakeRepository = mockk<IntakeRepository>()
    private val reminderScheduler = mockk<ReminderScheduler>(relaxed = true)
    private val intakeNotifications = mockk<IntakeNotifications>(relaxed = true)
    private val sessionManager = mockk<SessionManager>(relaxed = true)
    private val imageStore = mockk<ImageStore>(relaxed = true)

    private lateinit var viewModel: MedicationViewModel

    private val archivedAt = LocalDateTime.of(2026, 11, 2, 18, 30)
    private val medication = Medication(
        id = 3,
        profileId = 1,
        name = "Enalapril",
        dose = 10.0,
        unit = DoseUnit.Standard.MG,
        startDate = LocalDate.of(2026, 3, 12),
        deletedAt = archivedAt,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { sessionManager.activeProfileId } returns flowOf(1)
        coEvery { reminderScheduler.generateWindow() } returns emptyList()
        viewModel = MedicationViewModel(
            savedStateHandle = SavedStateHandle(),
            medicationRepository = medicationRepository,
            scheduleRepository = scheduleRepository,
            persistenceCoordinator = MedicationPersistenceCoordinator(
                medicationRepository = medicationRepository,
                scheduleRepository = scheduleRepository,
                reminderScheduler = reminderScheduler,
                intakeRepository = intakeRepository,
                intakeNotifications = intakeNotifications,
                sessionManager = sessionManager,
                imageStore = imageStore,
            ),
            sessionManager = sessionManager,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `restoreMedication desarchiva y regenera la ventana de tomas`() = runTest {
        coEvery { medicationRepository.unarchiveMedication(3, any()) } just Runs
        var restored = false

        viewModel.restoreMedication(medication) { restored = true }

        coVerify { medicationRepository.unarchiveMedication(3, any()) }
        coVerify { reminderScheduler.generateWindow(any(), any()) }
        assertTrue(restored)
    }

    @Test
    fun `deleteMedicationPermanently borra el medicamento, su imagen y sus alarmas`() = runTest {
        val imagePath = "/data/user/0/app/files/medication_1.jpg"
        val medicationWithImage = medication.copy(imageUrl = imagePath)
        val futureIntake = Intake(
            id = 7,
            medicationId = medication.id,
            scheduledAt = LocalDateTime.now().plusHours(2),
            unitSnapshot = DoseUnit.Standard.MG,
        )
        coEvery {
            intakeRepository.getFutureIntakesByMedicationId(medication.id, any())
        } returns listOf(futureIntake)
        coEvery { intakeRepository.getIntakeIdsByMedicationId(medication.id) } returns
            listOf(5, futureIntake.id)
        coEvery { medicationRepository.deleteMedication(medicationWithImage) } just Runs
        var deleted = false

        viewModel.deleteMedicationPermanently(medicationWithImage) { deleted = true }

        coVerifyOrder {
            medicationRepository.deleteMedication(medicationWithImage)
            imageStore.delete(imagePath)
        }
        verify { reminderScheduler.cancelAlarms(listOf(futureIntake.id)) }
        coVerify { intakeNotifications.cancelAll(listOf(5, futureIntake.id)) }
        assertTrue(deleted)
    }

    @Test
    fun `archiveMedication cancela las alarmas y notificaciones del medicamento`() = runTest {
        val futureIntake = Intake(
            id = 7,
            medicationId = medication.id,
            scheduledAt = LocalDateTime.now().plusHours(2),
            unitSnapshot = DoseUnit.Standard.MG,
        )
        coEvery {
            intakeRepository.getFutureIntakesByMedicationId(medication.id, any())
        } returns listOf(futureIntake)
        coEvery { intakeRepository.getIntakeIdsByMedicationId(medication.id) } returns
            listOf(5, futureIntake.id)
        coEvery { medicationRepository.softDeleteMedication(medication.id, any(), any()) } just Runs
        var archived = false

        viewModel.archiveMedication(medication) { archived = true }

        coVerify { medicationRepository.softDeleteMedication(medication.id, any(), any()) }
        verify { reminderScheduler.cancelAlarms(listOf(futureIntake.id)) }
        coVerify { intakeNotifications.cancelAll(listOf(5, futureIntake.id)) }
        assertTrue(archived)
    }

    @Test
    fun `updateMedication cancela las notificaciones anteriores`() = runTest {
        val editViewModel = createEditViewModel()
        val futureIntake = Intake(
            id = 7,
            medicationId = medication.id,
            scheduledAt = LocalDateTime.now().plusHours(2),
            unitSnapshot = DoseUnit.Standard.MG,
        )
        coEvery { medicationRepository.getMedicationByIdOnce(medication.id) } returns medication
        coEvery {
            intakeRepository.getFutureIntakesByMedicationId(medication.id, any())
        } returns listOf(futureIntake)
        coEvery { intakeRepository.getIntakeIdsByMedicationId(medication.id) } returns
            listOf(5, futureIntake.id)
        coEvery {
            medicationRepository.updateMedicationWithSchedules(any(), any(), any())
        } just Runs
        var saved = false

        editViewModel.updateMedication(
            name = medication.name,
            dose = medication.dose,
            unit = medication.unit,
            startDate = medication.startDate,
            scheduleRules = emptyList(),
            times = emptyList(),
            isChronic = true,
        ) { saved = true }

        coVerify { medicationRepository.updateMedicationWithSchedules(any(), any(), any()) }
        verify { reminderScheduler.cancelAlarms(listOf(futureIntake.id)) }
        coVerify { intakeNotifications.cancelAll(listOf(5, futureIntake.id)) }
        assertTrue(saved)
    }

    @Test
    fun `updateMedication borra la imagen anterior solo despues de confirmar en Room`() = runTest {
        val editViewModel = createEditViewModel()
        val oldPath = "/files/old_med.jpg"
        val newPath = "/files/new_med.jpg"
        val newUri = mockk<Uri>()
        coEvery {
            medicationRepository.getMedicationByIdOnce(medication.id)
        } returns medication.copy(imageUrl = oldPath)
        coEvery { imageStore.copyToInternalStorage(newUri, "medication") } returns newPath
        coEvery { intakeRepository.getFutureIntakesByMedicationId(medication.id, any()) } returns emptyList()
        coEvery { intakeRepository.getIntakeIdsByMedicationId(medication.id) } returns emptyList()
        coEvery { medicationRepository.updateMedicationWithSchedules(any(), any(), any()) } just Runs
        var savedPath: String? = null

        editViewModel.updateMedication(
            name = medication.name,
            newPhotoUri = newUri,
            currentImagePath = oldPath,
            dose = medication.dose,
            unit = medication.unit,
            startDate = medication.startDate,
            scheduleRules = emptyList(),
            times = emptyList(),
            isChronic = true,
        ) { savedPath = it }

        coVerifyOrder {
            imageStore.copyToInternalStorage(newUri, "medication")
            medicationRepository.updateMedicationWithSchedules(any(), any(), any())
            imageStore.delete(oldPath)
        }
        assertEquals(newPath, savedPath)
    }

    @Test
    fun `addMedication ignora doble pulsacion mientras hay un guardado en curso`() = runTest {
        val gate = CompletableDeferred<Long>()
        coEvery { medicationRepository.insertMedicationWithSchedules(any(), any()) } coAnswers {
            gate.await()
        }
        var savedCount = 0

        viewModel.addMedication(
            nombre = "Ibuprofeno",
            dose = 600.0,
            unit = DoseUnit.Standard.MG,
            startDate = LocalDate.of(2026, 3, 12),
            scheduleRules = emptyList(),
            times = emptyList(),
            isChronic = true,
        ) { savedCount++ }

        assertTrue(viewModel.isSaving.value)

        // Segunda pulsación simultánea: debe ignorarse.
        viewModel.addMedication(
            nombre = "Ibuprofeno",
            dose = 600.0,
            unit = DoseUnit.Standard.MG,
            startDate = LocalDate.of(2026, 3, 12),
            scheduleRules = emptyList(),
            times = emptyList(),
            isChronic = true,
        ) { savedCount++ }

        gate.complete(1L)

        assertFalse(viewModel.isSaving.value)
        assertEquals(1, savedCount)
        coVerify(exactly = 1) { medicationRepository.insertMedicationWithSchedules(any(), any()) }
    }

    @Test
    fun `addMedication propaga CancellationException sin invocar onSaved`() = runTest {
        coEvery {
            medicationRepository.insertMedicationWithSchedules(any(), any())
        } returns 1L
        coEvery { reminderScheduler.generateWindow(any(), any()) } throws CancellationException("cancel")
        var saved = false

        viewModel.addMedication(
            nombre = "Ibuprofeno",
            dose = 600.0,
            unit = DoseUnit.Standard.MG,
            startDate = LocalDate.of(2026, 3, 12),
            scheduleRules = emptyList(),
            times = emptyList(),
            isChronic = true,
        ) { saved = true }

        assertFalse(saved)
        assertFalse(viewModel.isSaving.value)
        assertEquals(null, viewModel.errorMessageRes.value)
    }

    @Test
    fun `addMedication sin perfil activo expone error`() = runTest {
        every { sessionManager.activeProfileId } returns flowOf(null)
        val vm = MedicationViewModel(
            savedStateHandle = SavedStateHandle(),
            medicationRepository = medicationRepository,
            scheduleRepository = scheduleRepository,
            persistenceCoordinator = MedicationPersistenceCoordinator(
                medicationRepository = medicationRepository,
                scheduleRepository = scheduleRepository,
                reminderScheduler = reminderScheduler,
                intakeRepository = intakeRepository,
                intakeNotifications = intakeNotifications,
                sessionManager = sessionManager,
                imageStore = imageStore,
            ),
            sessionManager = sessionManager,
        )
        var saved = false

        vm.addMedication(
            nombre = "Ibuprofeno",
            dose = 600.0,
            unit = DoseUnit.Standard.MG,
            startDate = LocalDate.of(2026, 3, 12),
            scheduleRules = emptyList(),
            times = emptyList(),
            isChronic = true,
        ) { saved = true }

        assertFalse(saved)
        assertEquals(R.string.medication_error_save, vm.errorMessageRes.value)
    }

    private fun createEditViewModel(): MedicationViewModel = MedicationViewModel(
        savedStateHandle = SavedStateHandle(mapOf("medicationId" to medication.id)),
        medicationRepository = medicationRepository,
        scheduleRepository = scheduleRepository,
        persistenceCoordinator = MedicationPersistenceCoordinator(
            medicationRepository = medicationRepository,
            scheduleRepository = scheduleRepository,
            reminderScheduler = reminderScheduler,
            intakeRepository = intakeRepository,
            intakeNotifications = intakeNotifications,
            sessionManager = sessionManager,
            imageStore = imageStore,
        ),
        sessionManager = sessionManager,
    )
}
