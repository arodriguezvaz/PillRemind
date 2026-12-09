package com.andres.pillremind.data.remote

import javax.inject.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Envía un ping anónimo diario para contar instalaciones activas y versiones
 * en uso. No incluye datos personales, perfiles ni medicación.
 */
class TelemetryPingDataSource @Inject constructor(
    private val poster: HttpJsonPoster,
) {

    /**
     * Envía el ping de actividad para la instalación actual.
     *
     * @param installId Identificador aleatorio local de la instalación.
     * @param versionCode Código numérico de la versión instalada.
     * @param versionName Nombre visible de la versión instalada.
     */
    suspend fun sendPing(
        installId: String,
        versionCode: Long,
        versionName: String,
    ) {
        val body = json.encodeToString(
            PingPayload(
                id = installId,
                versionCode = versionCode,
                versionName = versionName,
            )
        )
        poster.postJson(PING_URL, body)
    }

    @Serializable
    private data class PingPayload(
        val id: String,
        val versionCode: Long,
        val versionName: String,
    )

    internal companion object {
        const val PING_URL = "https://pillremind.arodriguezvaz.duckdns.org/api/ping"
        private val json = Json { encodeDefaults = true }
    }
}
