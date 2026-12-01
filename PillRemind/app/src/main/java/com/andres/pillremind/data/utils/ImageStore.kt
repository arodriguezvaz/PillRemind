package com.andres.pillremind.data.utils

import android.content.Context
import android.net.Uri
import android.util.Log
import com.andres.pillremind.di.IoDispatcher
import com.andres.pillremind.ui.components.PHOTO_TEMP_DIR
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Almacén de imágenes locales de perfiles y medicamentos.
 *
 * Encapsula la copia desde [Uri], el borrado seguro de archivos internos y la
 * limpieza de fotos temporales en caché, ejecutando siempre el I/O fuera del
 * hilo principal.
 */
interface ImageStore {

    /**
     * Copia una imagen seleccionada mediante un [Uri] al almacenamiento interno
     * de la aplicación y devuelve la ruta absoluta del archivo generado, o `null`
     * si ocurre algún error.
     */
    suspend fun copyToInternalStorage(uri: Uri, prefix: String = "image"): String?

    /**
     * Elimina de forma segura una imagen local si [path] no es nulo ni vacío.
     */
    suspend fun delete(path: String?)

    /**
     * Elimina de forma segura todas las imágenes locales indicadas.
     */
    suspend fun deleteAll(paths: Collection<String?>)

    /**
     * Limpia archivos temporales antiguos de cámara y recorte en `cacheDir/photos`.
     */
    suspend fun cleanTempCache(maxAgeMillis: Long = DEFAULT_TEMP_CACHE_MAX_AGE_MILLIS)

    companion object {
        val DEFAULT_TEMP_CACHE_MAX_AGE_MILLIS: Long = TimeUnit.HOURS.toMillis(24)
    }
}

/**
 * Implementación de [ImageStore] respaldada por el almacenamiento interno de Android.
 */
class AppImageStore @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ImageStore {

    override suspend fun copyToInternalStorage(uri: Uri, prefix: String): String? =
        withContext(ioDispatcher) {
            val file = File(context.filesDir, "${prefix}_${UUID.randomUUID()}.jpg")
            try {
                val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                    file.outputStream().use { output ->
                        input.copyTo(output)
                    }
                    true
                } ?: false
                if (copied) {
                    file.absolutePath
                } else {
                    file.delete()
                    null
                }
            } catch (e: CancellationException) {
                file.delete()
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error copying image to internal storage", e)
                file.delete()
                null
            }
        }

    override suspend fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        withContext(ioDispatcher) {
            deleteSingleFile(path)
        }
    }

    override suspend fun deleteAll(paths: Collection<String?>) {
        val uniquePaths = paths.mapNotNull { it?.takeIf(String::isNotBlank) }.distinct()
        if (uniquePaths.isEmpty()) return
        withContext(ioDispatcher) {
            uniquePaths.forEach(::deleteSingleFile)
        }
    }

    override suspend fun cleanTempCache(maxAgeMillis: Long) {
        withContext(ioDispatcher) {
            try {
                val directory = File(context.cacheDir, PHOTO_TEMP_DIR)
                if (!directory.isDirectory) return@withContext
                val cutoff = System.currentTimeMillis() - maxAgeMillis
                directory.listFiles()?.forEach { file ->
                    if (file.isFile && file.lastModified() < cutoff) {
                        file.delete()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Error cleaning temporary photo cache", e)
            }
        }
    }

    private fun deleteSingleFile(path: String) {
        try {
            File(path).delete()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo borrar la imagen $path", e)
        }
    }

    private companion object {
        const val TAG = "ImageStore"
    }
}
