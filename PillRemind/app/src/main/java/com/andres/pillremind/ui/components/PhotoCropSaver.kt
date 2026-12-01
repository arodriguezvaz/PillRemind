package com.andres.pillremind.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import androidx.core.graphics.scale
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

private const val MAX_OUTPUT_SIZE = 1024
private const val JPEG_QUALITY = 90

/**
 * Aplica la rotación y el recorte y guarda el resultado como JPEG en caché.
 * Devuelve `null` si algo falla.
 */
internal fun saveCroppedPhoto(
    context: Context,
    source: Bitmap,
    quarterTurns: Int,
    crop: CropRect,
): Uri? = runCatching {
    val turns = PhotoCropMath.normalizeQuarterTurns(quarterTurns)
    val rotated = if (turns == 0) {
        source
    } else {
        val matrix = Matrix().apply { postRotate(turns * 90f) }
        Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    var cropped: Bitmap? = null
    var output: Bitmap? = null
    try {
        val square = crop.size.roundToInt()
            .coerceIn(1, min(rotated.width, rotated.height))
        val left = crop.left.roundToInt().coerceIn(0, rotated.width - square)
        val top = crop.top.roundToInt().coerceIn(0, rotated.height - square)
        val croppedBitmap = Bitmap.createBitmap(rotated, left, top, square, square)
        cropped = croppedBitmap
        val outputBitmap = if (square > MAX_OUTPUT_SIZE) {
            croppedBitmap.scale(MAX_OUTPUT_SIZE, MAX_OUTPUT_SIZE, filter = true)
        } else {
            croppedBitmap
        }
        output = outputBitmap

        val directory = File(context.cacheDir, PHOTO_TEMP_DIR).apply { mkdirs() }
        val file = File(directory, "crop_${System.currentTimeMillis()}.jpg")
        val saved = FileOutputStream(file).use { stream ->
            outputBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
        }
        if (saved) {
            Uri.fromFile(file)
        } else {
            file.delete()
            null
        }
    } finally {
        if (output != null && output !== cropped && output !== source) {
            output.recycle()
        }
        if (cropped != null && cropped !== rotated && cropped !== source) {
            cropped.recycle()
        }
        if (rotated !== source) {
            rotated.recycle()
        }
    }
}.getOrNull()
