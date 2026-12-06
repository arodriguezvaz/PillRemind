package com.andres.pillremind.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.domain.model.Intake
import com.andres.pillremind.domain.model.Medication
import com.andres.pillremind.domain.model.Profile
import com.andres.pillremind.domain.repository.IntakeRepository
import com.andres.pillremind.domain.repository.MedicationRepository
import com.andres.pillremind.domain.repository.ProfileRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Pruebas del comportamiento de notificaciones en API 32 (anterior a POST_NOTIFICATIONS),
 * sin mockear `ContextCompat`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class AlarmNotificationHandlerApi32Test {

    private companion object {
        const val INTAKE_ID = 1
        const val MEDICATION_ID = 10
        const val PROFILE_ID = 20
    }

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val intakeRepository = mockk<IntakeRepository>()
    private val medicationRepository = mockk<MedicationRepository>()
    private val profileRepository = mockk<ProfileRepository>()
    private val reminderScheduler = mockk<ReminderScheduler>()

    private lateinit var handler: AlarmNotificationHandler
    private lateinit var notificationManager: NotificationManager

    @Before
    fun setUp() {
        handler = AlarmNotificationHandler(
            context = context,
            intakeRepository = intakeRepository,
            medicationRepository = medicationRepository,
            profileRepository = profileRepository,
            reminderScheduler = reminderScheduler
        )
        notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(
            NotificationChannel(
                NotificationChannels.REMINDERS,
                "Recordatorios",
                NotificationManager.IMPORTANCE_HIGH
            )
        )
        coEvery { reminderScheduler.generateWindow(any(), any()) } returns emptyList()
        coEvery { intakeRepository.getIntakeById(INTAKE_ID) } returns Intake(
            id = INTAKE_ID,
            medicationId = MEDICATION_ID,
            scheduledAt = LocalDateTime.of(2026, 10, 29, 9, 0),
            unitSnapshot = DoseUnit.Standard.MG
        )
        coEvery { medicationRepository.getMedicationByIdOnce(MEDICATION_ID) } returns Medication(
            id = MEDICATION_ID,
            profileId = PROFILE_ID,
            name = "Ibuprofeno",
            dose = 600.0,
            unit = DoseUnit.Standard.MG,
            startDate = LocalDate.of(2026, 10, 1)
        )
        coEvery { profileRepository.getProfileByIdOnce(PROFILE_ID) } returns Profile(
            id = PROFILE_ID,
            usuarioId = 1,
            name = "Andrés"
        )
    }

    @Test
    fun `en API 32 muestra la notificacion cuando las notificaciones estan habilitadas`() = runTest {
        shadowOf(notificationManager).setNotificationsEnabled(true)

        handler.handle(INTAKE_ID)

        assertEquals(1, shadowOf(notificationManager).size())
        coVerify(exactly = 1) { reminderScheduler.generateWindow(any(), any()) }
    }

    @Test
    fun `en API 32 omite la notificacion cuando las notificaciones estan desactivadas`() = runTest {
        shadowOf(notificationManager).setNotificationsEnabled(false)

        handler.handle(INTAKE_ID)

        assertEquals(0, shadowOf(notificationManager).size())
        coVerify(exactly = 1) { reminderScheduler.generateWindow(any(), any()) }
    }
}
