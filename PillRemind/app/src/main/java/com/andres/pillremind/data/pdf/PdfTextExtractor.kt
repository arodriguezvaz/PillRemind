package com.andres.pillremind.data.pdf

import com.andres.pillremind.domain.model.MedicationImportError
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Extrae la capa de texto de un PDF con PdfBox.
 *
 * No hace OCR: si el PDF solo contiene imágenes, el texto saldrá vacío y la
 * capa de repositorio lo convertirá en un error comprensible para el usuario.
 */
@Singleton
class PdfTextExtractor @Inject constructor() {

    /**
     * Lee el texto del documento, ordenado por posición.
     *
     * @param input Flujo del PDF elegido con Storage Access Framework.
     * @throws PdfImportException Si el PDF está cifrado, es demasiado largo o
     * no se puede leer.
     */
    suspend fun extract(input: InputStream): String = extract(input, MAX_PDF_BYTES)

    internal suspend fun extract(input: InputStream, maxBytes: Long): String =
        withContext(Dispatchers.IO) {
            try {
                val document = PDDocument.load(BoundedInputStream(input, maxBytes))
                try {
                    if (document.numberOfPages > MAX_PAGES) {
                        throw PdfImportException(MedicationImportError.TOO_MANY_PAGES)
                    }

                    PDFTextStripper().apply {
                        sortByPosition = true
                    }.getText(document)
                } finally {
                    document.close()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: InvalidPasswordException) {
                throw PdfImportException(MedicationImportError.ENCRYPTED)
            } catch (e: PdfImportException) {
                throw e
            } catch (e: IOException) {
                val cause = e.cause
                if (cause is PdfImportException) throw cause
                throw PdfImportException(MedicationImportError.CORRUPT)
            } catch (e: Exception) {
                val cause = e.cause
                if (cause is PdfImportException) throw cause
                throw PdfImportException(MedicationImportError.CORRUPT)
            }
        }

    /**
     * Envoltorio que acota el número de bytes leídos cuando SAF no informa del
     * tamaño real del documento.
     */
    private class BoundedInputStream(
        delegate: InputStream,
        private val maxBytes: Long
    ) : FilterInputStream(delegate) {

        private var bytesRead = 0L

        override fun read(): Int {
            val value = super.read()
            if (value != -1) {
                bytesRead++
                if (bytesRead > maxBytes) {
                    throw PdfImportException(MedicationImportError.TOO_LARGE)
                }
            }
            return value
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val count = super.read(b, off, len)
            if (count > 0) {
                bytesRead += count
                if (bytesRead > maxBytes) {
                    throw PdfImportException(MedicationImportError.TOO_LARGE)
                }
            }
            return count
        }
    }

    internal companion object {
        const val MAX_PAGES = 20
        const val MAX_PDF_BYTES = 10L * 1024L * 1024L
    }
}

/**
 * Error tipado de la extracción de PDF.
 */
class PdfImportException(
    val error: MedicationImportError
) : Exception(error.name)
