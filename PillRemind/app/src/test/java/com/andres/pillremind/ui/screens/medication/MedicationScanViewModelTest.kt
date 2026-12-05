package com.andres.pillremind.ui.screens.medication

import android.net.Uri
import com.andres.pillremind.R
import com.andres.pillremind.data.local.session.SessionManager
import com.andres.pillremind.data.ocr.OcrEngine
import com.andres.pillremind.data.scan.BarcodeEngine
import com.andres.pillremind.domain.parsing.OcrLine
import com.andres.pillremind.domain.parsing.OcrResult
import com.andres.pillremind.domain.repository.MedicationLookupRepository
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pruebas de integración entre el OCR de la caja y la pantalla de revisión.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MedicationScanViewModelTest {

    private val ocrEngine = mockk<OcrEngine>()
    private val barcodeEngine = mockk<BarcodeEngine>()
    private val lookupRepository = mockk<MedicationLookupRepository>()
    private val sessionManager = mockk<SessionManager>()
    private val boxUri = mockk<Uri>()

    private lateinit var viewModel: MedicationScanViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { sessionManager.cimaConsent } returns flowOf(false)
        viewModel = MedicationScanViewModel(
            scanCoordinator = MedicationScanCoordinator(
                ocrEngine = ocrEngine,
                barcodeEngine = barcodeEngine,
                lookupRepository = lookupRepository,
                sessionManager = sessionManager
            )
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /**
     * El parser devuelve candidatos y presentación pero no un nombre seguro. El
     * ViewModel debe conservar el borrador para que la revisión pueda enseñar
     * los candidatos y la presentación.
     */
    @Test
    fun `los candidatos de nombre y la presentacion llegan a la revision`() = runTest {
        coEvery { ocrEngine.recognize(boxUri) } returns OcrResult(
            text = "ALFA\nBETA\n120 ml",
            lines = listOf(
                OcrLine("ALFA", 0.20f, 0.30f, 0.50f, 0.42f),
                OcrLine("BETA", 0.20f, 0.50f, 0.50f, 0.62f),
                OcrLine("120 ml", 0.04f, 0.70f, 0.20f, 0.74f)
            )
        )

        viewModel.onBoxPhoto(boxUri)
        viewModel.analyze()

        val state = viewModel.state.value
        val draft = state.draft
        assertEquals(ScanStage.RESULT, state.stage)
        assertNotNull(
            "la revisión debe conservar los candidatos y la presentación " +
                "(notice=${state.notice}, draft=$draft)",
            draft
        )
        if (draft == null) return@runTest
        assertFalse(draft.nameConfident)
        assertEquals(setOf("ALFA", "BETA"), draft.nameCandidates.toSet())
        assertEquals("120 ml", draft.presentation)
    }

    @Test
    fun `volver a analizar limpia el consentimiento y los CN pendientes`() = runTest {
        coEvery { ocrEngine.recognize(boxUri) } returns OcrResult(
            text = "IBUPROFENO",
            lines = listOf(OcrLine("IBUPROFENO", 0.20f, 0.30f, 0.60f, 0.42f))
        )

        viewModel.onManualCnChange("720932")
        viewModel.analyze()
        assertTrue(viewModel.state.value.consentRequired)

        viewModel.onManualCnChange("")
        viewModel.onBoxPhoto(boxUri)
        viewModel.analyze()

        assertFalse(viewModel.state.value.consentRequired)
        viewModel.grantConsent()
        coVerify(exactly = 0) { lookupRepository.findByCn(any()) }
    }

    @Test
    fun `un fallo inesperado al aceptar el consentimiento vuelve a fotos con error generico`() =
        runTest {
            coEvery { sessionManager.setCimaConsent(true) } just Runs
            coEvery { lookupRepository.findByCn("720932") } throws IllegalStateException("fallo")

            viewModel.onManualCnChange("720932")
            viewModel.analyze()
            assertTrue(viewModel.state.value.consentRequired)

            viewModel.grantConsent()

            val state = viewModel.state.value
            assertEquals(ScanStage.PHOTOS, state.stage)
            assertFalse(state.analyzing)
            assertFalse(state.consentRequired)
            assertEquals(R.string.scan_error_generic, state.errorRes)
        }

    @Test
    fun `rechazar el consentimiento no persiste la negativa`() = runTest {
        viewModel.onManualCnChange("720932")
        viewModel.analyze()
        assertTrue(viewModel.state.value.consentRequired)

        viewModel.declineConsent()

        coVerify(exactly = 0) { sessionManager.setCimaConsent(any()) }
        assertFalse(viewModel.state.value.consentRequired)
        assertEquals(ScanNotice.CIMA_NOT_CONSULTED, viewModel.state.value.notice)
    }
}
