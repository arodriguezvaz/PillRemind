package com.andres.pillremind.ocr

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Benchmark de calidad del OCR de ML Kit sobre fotos reales de envases.
 *
 * Es una prueba de la fase 0: no forma parte del producto. Lee las imágenes de
 * `Android/data/com.andres.pillremind/files/ocr`, las reduce al tamaño que
 * usará la app (máximo 2048 px) y guarda el texto reconocido, las líneas con
 * su altura y el tiempo de cada imagen en `ocr-results.json`.
 *
 * Para preparar el banco de pruebas e iniciarlo:
 * ```
 * adb install -r app/build/outputs/apk/debug/app-debug.apk
 * adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
 * adb shell mkdir -p /sdcard/Android/data/com.andres.pillremind/files/ocr
 * adb push fotos/. /sdcard/Android/data/com.andres.pillremind/files/ocr/
 * adb shell am instrument -w \
 *   -e class com.andres.pillremind.ocr.OcrBoxBenchmarkTest \
 *   com.andres.pillremind.test/androidx.test.runner.AndroidJUnitRunner
 * adb pull /sdcard/Android/data/com.andres.pillremind/files/ocr/ocr-results.json
 * ```
 *
 * No uses `connectedDebugAndroidTest`: desinstala la app y borra las fotos
 * antes de que el test pueda leerlas.
 */
@RunWith(AndroidJUnit4::class)
class OcrBoxBenchmarkTest {

    private companion object {
        const val TAG = "OcrBenchmark"
        const val MAX_DIMENSION = 2048
        const val TIMEOUT_SECONDS = 60L
    }

    @Test
    fun benchmarkBoxes() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = context.getExternalFilesDir("ocr")
            ?: error("El dispositivo no tiene almacenamiento externo")

        val images = directory.listFiles { file ->
            file.isFile && file.extension.lowercase() in setOf("jpg", "jpeg", "png", "webp")
        }?.sortedBy { it.name }.orEmpty()

        require(images.isNotEmpty()) {
            "No hay imágenes en ${directory.absolutePath}. " +
                "Cópialas con adb push antes de ejecutar el test."
        }

        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val results = JSONArray()

        try {
            images.forEach { file ->
                results.put(recognize(recognizer, file))
            }
        } finally {
            recognizer.close()
        }

        val output = File(directory, "ocr-results.json")
        output.writeText(results.toString(2))
        Log.i(TAG, "Resultados guardados en ${output.absolutePath}")
        Log.i(TAG, results.toString())
    }

    private fun recognize(recognizer: TextRecognizer, file: File): JSONObject {
        val json = JSONObject().put("file", file.name)
        val start = System.currentTimeMillis()

        return try {
            val bitmap = decodeDownscaled(file)
                ?: return json.put("error", "No se pudo decodificar")

            json.put("width", bitmap.width)
            json.put("height", bitmap.height)

            val text = Tasks.await(
                recognizer.process(InputImage.fromBitmap(bitmap, 0)),
                TIMEOUT_SECONDS,
                TimeUnit.SECONDS
            )

            val lines = JSONArray()
            text.textBlocks.forEachIndexed { blockIndex, block ->
                block.lines.forEachIndexed { lineIndex, line ->
                    val box = line.boundingBox
                    lines.put(
                        JSONObject()
                            .put("t", line.text)
                            .put("block", blockIndex)
                            .put("line", lineIndex)
                            .put("top", box?.top ?: -1)
                            .put("bottom", box?.bottom ?: -1)
                            .put("left", box?.left ?: -1)
                            .put("right", box?.right ?: -1)
                            .put("h", box?.height() ?: -1)
                    )
                }
            }

            json.put("ocrMs", System.currentTimeMillis() - start)
            json.put("text", text.text)
            json.put("lines", lines)
            bitmap.recycle()
            json
        } catch (e: Exception) {
            json.put("ocrMs", System.currentTimeMillis() - start)
            json.put("error", e.message ?: e.javaClass.simpleName)
            json
        }
    }

    /**
     * Decodifica la imagen con `inSampleSize` para no reservar decenas de MB
     * y después ajusta el lado mayor a [MAX_DIMENSION].
     */
    private fun decodeDownscaled(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_DIMENSION) {
            sample *= 2
        }

        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
        val longest = maxOf(decoded.width, decoded.height)
        if (longest <= MAX_DIMENSION) return decoded

        val scale = MAX_DIMENSION.toFloat() / longest
        val scaled = Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).toInt().coerceAtLeast(1),
            (decoded.height * scale).toInt().coerceAtLeast(1),
            true
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }
}
