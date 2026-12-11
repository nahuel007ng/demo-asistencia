package dev.municipal.blelab.production

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection

internal class ClienteHttpsAsistencia(private val origen: URL, private val usarNgrok: Boolean = false) {
    init {
        require(origen.protocol == "https" && origen.host.isNotBlank() && origen.userInfo == null &&
            origen.query == null && origen.ref == null && origen.path in setOf("", "/"))
    }

    fun solicitar(solicitud: SolicitudAsistencia): RespuestaAsistencia {
        require(solicitud.ruta.startsWith("/v1/") && solicitud.ruta.substring(4).matches(Regex("[A-Za-z0-9/_-]+")))
        val consulta = solicitud.consulta.entries.joinToString("&") { (campo, valor) ->
            "${URLEncoder.encode(campo, "UTF-8")}=${URLEncoder.encode(valor, "UTF-8")}"
        }
        val ruta = if (consulta.isEmpty()) solicitud.ruta else "${solicitud.ruta}?$consulta"
        val conexion = URL(origen, ruta).openConnection() as HttpsURLConnection
        try {
            conexion.instanceFollowRedirects = false
            conexion.connectTimeout = 8_000
            conexion.readTimeout = 8_000
            conexion.useCaches = false
            conexion.requestMethod = if (solicitud.cuerpo == null) "GET" else "POST"
            solicitud.cabeceras.forEach(conexion::setRequestProperty)
            conexion.setRequestProperty("Accept", "application/json, application/problem+json")
            if (usarNgrok) conexion.setRequestProperty("ngrok-skip-browser-warning", "1")
            solicitud.cuerpo?.let { cuerpo ->
                val datos = JSONObject(cuerpo).toString().encodeToByteArray()
                conexion.doOutput = true
                conexion.setRequestProperty("Content-Type", "application/json")
                conexion.setFixedLengthStreamingMode(datos.size)
                conexion.outputStream.use { it.write(datos) }
            }
            val estado = conexion.responseCode
            val tipo = conexion.contentType?.substringBefore(';')?.trim()
            val espera = calcularEspera(conexion)
            if (tipo !in setOf("application/json", "application/problem+json")) return RespuestaAsistencia(estado, emptyMap(), espera)
            val entrada = if (estado < 400) conexion.inputStream else conexion.errorStream
            val datos = entrada?.use { flujo ->
                val buffer = ByteArray(16_385)
                var total = 0
                while (total < buffer.size) {
                    val cantidad = flujo.read(buffer, total, buffer.size - total)
                    if (cantidad < 0) break
                    total += cantidad
                }
                if (total == buffer.size) throw IOException()
                try { JSONObject(buffer.decodeToString(endIndex = total)).comoMapa() } catch (_: JSONException) { emptyMap() }
            }.orEmpty()
            return RespuestaAsistencia(estado, datos, espera)
        } finally {
            conexion.disconnect()
        }
    }

    private fun calcularEspera(conexion: HttpsURLConnection): Long {
        val valor = conexion.getHeaderField("Retry-After") ?: return 0
        val segundos = valor.toLongOrNull()
        if (segundos != null) return segundos.coerceIn(0, 604_800) * 1_000
        return (conexion.getHeaderFieldDate("Retry-After", 0) - System.currentTimeMillis()).coerceIn(0, 604_800_000)
    }
}

private fun JSONObject.comoMapa(): Map<String, Any?> = keys().asSequence().associateWith { campo -> valorJson(get(campo)) }

private fun valorJson(valor: Any): Any? = when (valor) {
    is JSONObject -> valor.comoMapa()
    is JSONArray -> List(valor.length()) { posicion -> valorJson(valor.get(posicion)) }
    JSONObject.NULL -> null
    else -> valor
}
