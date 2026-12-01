package com.andres.pillremind.data.ocr

import android.content.Context
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.util.Log
import com.andres.pillremind.data.image.BitmapLoader
import com.andres.pillremind.domain.parsing.OcrLine
import com.andres.pillremind.domain.parsing.OcrResult
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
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
 * Implementación de [OcrEngine] con ML Kit Text Recognition.
 *
 * La imagen se decodifica ya reducida y orientada por [BitmapLoader], así el
 * modelo no recibe una foto girada ni ocupa memoria de más.
 */
@Singleton
class MlKitOcrEngine @Inject constructor(
    @ApplicationContext private val context: Context
) : OcrEngine {

    override suspend fun recognize(uri: Uri): OcrResult? = withContext(Dispatchers.IO) {
        val bitmap = BitmapLoader.decode(context, uri) ?: return@withContext null
        var recognizer: TextRecognizer? = null

        try {
            recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val recognized = withTimeout(TIMEOUT_MS) {
                recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
            }
            val lines = toLines(recognized, bitmap.width, bitmap.height)
            if (isDebug) {
                Log.d(TAG, "OCR ${lines.size} líneas")
                lines.forEach { line ->
                    Log.d(
                        TAG,
                        "línea=\"${line.text}\" caja=(" +
                            "%.3f, %.3f, %.3f, %.3f)".format(
                                line.left,
                                line.top,
                                line.right,
                                line.bottom
                            )
                    )
                }
            }
            OcrResult(text = recognized.text, lines = lines)
        } catch (_: TimeoutCancellationException) {
            null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            recognizer?.close()
            bitmap.recycle()
        }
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

    /**
     * Convierte los bloques de ML Kit en líneas con coordenadas normalizadas.
     * El parser descarta las líneas sin caja porque no puede puntuarlas.
     */
    private fun toLines(result: Text, width: Int, height: Int): List<OcrLine> {
        if (width <= 0 || height <= 0) return emptyList()
        val imageWidth = width.toFloat()
        val imageHeight = height.toFloat()
        return result.textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val text = line.text.trim()
                val box = line.boundingBox
                if (text.isBlank() || box == null) {
                    null
                } else {
                    OcrLine(
                        text = text,
                        left = (box.left / imageWidth).coerceIn(0f, 1f),
                        top = (box.top / imageHeight).coerceIn(0f, 1f),
                        right = (box.right / imageWidth).coerceIn(0f, 1f),
                        bottom = (box.bottom / imageHeight).coerceIn(0f, 1f)
                    )
                }
            }
        }
    }

    private val isDebug: Boolean
        get() = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    private companion object {
        const val TIMEOUT_MS = 20_000L
        const val TAG = "PillRemindOcr"
    }
}
