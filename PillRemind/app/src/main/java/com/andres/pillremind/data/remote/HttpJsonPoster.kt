package com.andres.pillremind.data.remote

/**
 * Envía una petición HTTP POST con cuerpo JSON.
 *
 * Se mantiene como interfaz para poder sustituir la implementación real por
 * una falsa en las pruebas unitarias.
 */
interface HttpJsonPoster {

    /**
     * Envía [jsonBody] mediante POST a [url].
     *
     * @param url Dirección HTTP o HTTPS de destino.
     * @param jsonBody Carga útil serializada en JSON.
     */
    suspend fun postJson(url: String, jsonBody: String)
}
