package com.andres.pillremind.data.remote

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Implementación de [HttpJsonPoster] basada en [HttpURLConnection].
 *
 * Usa timeouts cortos para no retrasar ni bloquear la aplicación si el
 * servidor de estadísticas no responde.
 */
class UrlConnectionHttpJsonPoster @Inject constructor() : HttpJsonPoster {

    override suspend fun postJson(url: String, jsonBody: String) {
        withContext(Dispatchers.IO) {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("User-Agent", USER_AGENT)
            }
            try {
                connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(jsonBody)
                }
                val code = connection.responseCode
                if (code !in 200..299) {
                    throw IOException("HTTP $code")
                }
            } finally {
                connection.disconnect()
            }
        }
    }

    private companion object {
        const val TIMEOUT_MS = 5_000
        const val USER_AGENT = "PillRemind-Android"
    }
}
