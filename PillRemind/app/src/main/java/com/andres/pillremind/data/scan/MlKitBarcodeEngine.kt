package com.andres.pillremind.data.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import androidx.core.graphics.createBitmap
import com.andres.pillremind.data.image.BitmapLoader
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Implementación de [BarcodeEngine] con ML Kit Barcode Scanning.
 *
 * Lee los códigos que pueden identificar un medicamento español: EAN-13,
 * DataMatrix (CN en `(712)` o NTIN) y QR como extra. Si el primer intento no
 * encuentra nada, repite la lectura con la imagen invertida para los códigos
 * claros sobre fondo oscuro, habituales en algunos envases.
 */
@Singleton
class MlKitBarcodeEngine @Inject constructor(
    @ApplicationContext private val context: Context
) : BarcodeEngine {

    override suspend fun scan(uri: Uri): List<ScannedCode> = withContext(Dispatchers.IO) {
        val bitmap = BitmapLoader.decode(context, uri) ?: return@withContext emptyList()
        var scanner: BarcodeScanner? = null

        try {
            scanner = BarcodeScanning.getClient(options)
            val direct = process(scanner, bitmap)
            if (direct.isNotEmpty()) {
                direct
            } else {
                val inverted = invert(bitmap)
                try {
                    process(scanner, inverted)
                } finally {
                    inverted.recycle()
                }
            }
        } catch (_: TimeoutCancellationException) {
            emptyList()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        } finally {
            scanner?.close()
            bitmap.recycle()
        }
    }

    private suspend fun process(scanner: BarcodeScanner, bitmap: Bitmap): List<ScannedCode> =
        withTimeout(TIMEOUT_MS) {
            scanner.process(InputImage.fromBitmap(bitmap, 0)).await()
        }.mapNotNull { barcode ->
            barcode.rawValue
                ?.takeIf { it.isNotBlank() }
                ?.let { ScannedCode(it, barcode.format) }
        }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { error ->
            if (cont.isActive) cont.resumeWithException(error)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }

    private fun invert(source: Bitmap): Bitmap {
        val matrix = ColorMatrix(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
        val result = createBitmap(source.width, source.height)
        Canvas(result).drawBitmap(source, 0f, 0f, paint)
        return result
    }

    private companion object {
        const val TIMEOUT_MS = 20_000L

        val options: BarcodeScannerOptions = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_DATA_MATRIX,
                Barcode.FORMAT_QR_CODE
            )
            .build()
    }
}
