package com.andres.pillremind.ui.screens.importer

import android.net.Uri
import com.andres.pillremind.data.pdf.MedicationImportFileStore
import com.andres.pillremind.di.IoDispatcher
import com.andres.pillremind.domain.model.MedicationImportError
import com.andres.pillremind.domain.model.MedicationImportResult
import com.andres.pillremind.domain.repository.MedicationImportRepository
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Lee y parsea un PDF de medicamentos elegido por el usuario.
 *
 * Encapsula el acceso al archivo (tamaño máximo, apertura del stream) y el
 * parseo, devolviendo siempre un [MedicationImportResult].
 */
class ImportPdfReader @Inject constructor(
    private val importRepository: MedicationImportRepository,
    private val fileStore: MedicationImportFileStore,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    /**
     * Lee el PDF y devuelve el resultado del parseo.
     *
     * Aplica el límite de tamaño antes de abrir el archivo para no cargar
     * documentos enormes en memoria.
     */
    suspend fun read(uri: Uri): MedicationImportResult = withContext(ioDispatcher) {
        val size = fileStore.size(uri)
        if (size != null && size > MAX_PDF_BYTES) {
            return@withContext MedicationImportResult.Error(MedicationImportError.TOO_LARGE)
        }

        val input = fileStore.openInput(uri)
        if (input == null) {
            MedicationImportResult.Error(MedicationImportError.IO)
        } else {
            input.use { importRepository.parsePdf(it) }
        }
    }

    private companion object {
        const val MAX_PDF_BYTES = 10L * 1024L * 1024L
    }
}
