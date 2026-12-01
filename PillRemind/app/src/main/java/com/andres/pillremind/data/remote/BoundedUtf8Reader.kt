package com.andres.pillremind.data.remote

import java.io.InputStream
import java.io.InputStreamReader

private const val READ_BUFFER_CHARS = 4 * 1024

/**
 * Lee como máximo [maxChars] caracteres UTF-8 desde [stream].
 *
 * Lee en bloques fijos y se detiene en cuanto se supera el límite para evitar
 * reservar memoria sin acotar ante respuestas inesperadamente grandes.
 *
 * @param stream Flujo HTTP de entrada; se cierra al terminar.
 * @param maxChars Límite máximo de caracteres permitidos.
 * @return El texto leído, o `null` si el flujo supera [maxChars] caracteres.
 */
internal fun readBoundedUtf8(stream: InputStream, maxChars: Int): String? {
    InputStreamReader(stream, Charsets.UTF_8).use { reader ->
        val builder = StringBuilder()
        val buffer = CharArray(READ_BUFFER_CHARS)
        while (true) {
            val read = reader.read(buffer)
            if (read == -1) break
            if (builder.length + read > maxChars) {
                return null
            }
            builder.append(buffer, 0, read)
        }
        return builder.toString()
    }
}
