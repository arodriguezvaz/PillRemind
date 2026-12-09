package com.andres.pillremind.data.remote

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pruebas unitarias del origen de datos del ping anónimo.
 */
class TelemetryPingDataSourceTest {

    @Test
    fun `envia el json esperado a la url oficial de estadisticas`() = runBlocking {
        var capturedUrl: String? = null
        var capturedBody: String? = null
        val poster = object : HttpJsonPoster {
            override suspend fun postJson(url: String, jsonBody: String) {
                capturedUrl = url
                capturedBody = jsonBody
            }
        }

        TelemetryPingDataSource(poster).sendPing(
            installId = "abc-123",
            versionCode = 12L,
            versionName = "1.2.0",
        )

        assertEquals(TelemetryPingDataSource.PING_URL, capturedUrl)
        val jsonObject = Json.parseToJsonElement(capturedBody!!).jsonObject
        assertEquals("abc-123", jsonObject["id"]?.jsonPrimitive?.content)
        assertEquals(12L, jsonObject["versionCode"]?.jsonPrimitive?.long)
        assertEquals("1.2.0", jsonObject["versionName"]?.jsonPrimitive?.content)
    }
}
