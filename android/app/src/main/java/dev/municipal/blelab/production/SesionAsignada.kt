package dev.municipal.blelab.production

import dev.municipal.blelab.core.ProductionEvidence
import java.io.IOException
import java.util.Locale
import java.util.UUID
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

internal data class SolicitudAsistencia(
    val ruta: String,
    val cabeceras: Map<String, String> = emptyMap(),
    val cuerpo: Map<String, Any>? = null,
    val consulta: Map<String, String> = emptyMap(),
)

internal class RespuestaAsistencia(
    val estado: Int,
    val datos: Map<String, Any?>,
    val esperaMilisegundos: Long = 0,
) {
    fun exigir(esperado: Int): Map<String, Any?> {
        if (estado != esperado) throw ErrorAsistencia(datos["code"] as? String ?: "servicio_no_disponible")
        return datos
    }
}

internal class ErrorAsistencia(val codigo: String, private val referencia: String? = null) : IOException() {
    val mensaje: String get() {
        val texto = when (codigo) {
            "CODIGO_ENROLAMIENTO_INVALIDO" -> "El código no es válido o venció. Revisá el código."
            "DESAFIO_INVALIDO" -> "El desafío venció. Volvé a intentar."
            "FIRMA_INVALIDA" -> "La API no pudo verificar la clave del teléfono. Contactá al responsable."
            "REENROLAMIENTO_REQUIERE_APROBACION" -> "El agente ya tiene un teléfono activo. Contactá al responsable."
            "alta_sin_confirmacion" -> "El alta quedó sin confirmar. Pedile al responsable que revise el enrolamiento."
            "actualizacion_requerida" -> "Actualizá la app para usar este ambiente."
            "perfil_incompatible" -> "La baliza de este ambiente usa otro perfil. Contactá al responsable."
            "datos_incompletos" -> "Ingresá el legajo y el código."
            "legajo_formato" -> "La API rechazó el formato del legajo. Copiá el legajo de la lista. Conservá los ceros iniciales."
            "codigo_formato" -> "La API rechazó el formato del código. Copiá el código de la lista."
            "REQUEST_INVALIDO" -> "La API rechazó los datos del alta. Compartí la referencia con el responsable."
            else -> "No se pudo comunicar con la API. Revisá la conexión y volvé a intentar."
        }
        return if (referencia == null) texto else "$texto Referencia $referencia."
    }
}

internal data class IdentidadInstalacion(
    val legajo: String,
    val identificadorDispositivo: String,
    val identificadorClaveLocal: String,
)

internal class PerfilSesion(val nombre: String?, val foto: ByteArray?)

internal class CredencialesInstalacion(
    val identidad: IdentidadInstalacion,
    val tokenAcceso: String,
    val tokenRenovacion: String,
    val venceEn: Long,
)

internal class EstadoInstalacion(
    val identificadorClaveLocal: String? = null,
    val altaSinConfirmar: Boolean = false,
    val requiereRecuperacion: Boolean = false,
    val sesion: CredencialesInstalacion? = null,
)

internal class SesionAsignada(
    private val solicitar: (SolicitudAsistencia) -> RespuestaAsistencia,
    private val leer: () -> EstadoInstalacion,
    private val guardar: (EstadoInstalacion) -> Unit,
    private val crearIdentificador: () -> String,
    private val obtenerClavePublica: (String) -> ByteArray,
    private val firmar: (String, ByteArray) -> ByteArray,
    private val horaLocal: () -> Long,
    private val version: String,
    private val modelo: String,
) {
    private val cabeceras = mapOf("X-App-Version" to version, "X-App-Platform" to "android")

    @Synchronized fun estado(): EstadoInstalacion = leer()

    @Synchronized fun prepararReintentoAlta() {
        val estado = leer()
        if (estado.sesion == null && estado.altaSinConfirmar) guardar(EstadoInstalacion(estado.identificadorClaveLocal))
    }

    @Synchronized fun enrolar(legajo: String, codigo: String): IdentidadInstalacion {
        val estado = leer()
        estado.sesion?.let { return it.identidad }
        if (estado.altaSinConfirmar) throw ErrorAsistencia("alta_sin_confirmacion")
        val legajoNormalizado = legajo.trim()
        val codigoNormalizado = codigo.trim()
        if (legajoNormalizado.length !in 1..128 || codigoNormalizado.length !in 1..128) {
            throw ErrorAsistencia("datos_incompletos")
        }
        verificarAmbiente(solicitar, version)
        val identificador = estado.identificadorClaveLocal ?: crearIdentificador()
        val clave = obtenerClavePublica(identificador)
        guardar(EstadoInstalacion(identificador))
        val desafio = solicitar(SolicitudAsistencia("/v1/enrolamientos/desafios", cabeceras,
            mapOf("plataforma" to "android"))).exigir(201)
        val identificadorDesafio = desafio["desafio_id"] as? String ?: throw ErrorAsistencia("respuesta_invalida")
        val nonce = (desafio["nonce"] as? String)?.let { ProductionEvidence.decode(it, 32) }
            ?: throw ErrorAsistencia("respuesta_invalida")
        if (identificadorDesafio.isBlank()) throw ErrorAsistencia("respuesta_invalida")
        val firma = ProductionEvidence.encode(firmar(identificador, nonce))
        guardar(EstadoInstalacion(identificador, altaSinConfirmar = true))
        val respuesta = try {
            solicitar(SolicitudAsistencia("/v1/enrolamientos", cabeceras + ("X-Device-Signature" to firma), mapOf(
                "desafio_id" to identificadorDesafio, "codigo" to codigoNormalizado, "legajo" to legajoNormalizado,
                "public_key" to ProductionEvidence.encode(clave), "plataforma" to "android", "modelo" to modelo,
                "app_version" to version, "attestation" to mapOf("tipo" to "ninguna"),
            )))
        } catch (_: IOException) {
            throw ErrorAsistencia("alta_sin_confirmacion")
        }
        if (respuesta.estado != 201) {
            val rechazo = errorDeAlta(respuesta)
            if (rechazo != null) {
                guardar(EstadoInstalacion(identificador))
                throw rechazo
            }
            throw ErrorAsistencia("alta_sin_confirmacion")
        }
        val dispositivo = (respuesta.datos["device_id"] as? String)?.lowercase(Locale.ROOT)
        if (dispositivo == null || !uuid.matches(dispositivo) || respuesta.datos["legajo"] != legajoNormalizado) {
            throw ErrorAsistencia("alta_sin_confirmacion")
        }
        val identidad = IdentidadInstalacion(legajoNormalizado, dispositivo, identificador)
        try {
            guardar(EstadoInstalacion(identificador, sesion = credenciales(identidad, respuesta.datos)))
        } catch (_: IOException) {
            throw ErrorAsistencia("alta_sin_confirmacion")
        }
        return identidad
    }

    @Synchronized fun token(forzar: Boolean): String? {
        val estado = leer()
        val anterior = estado.sesion ?: return null
        if (estado.requiereRecuperacion) return null
        if (!forzar && anterior.venceEn - horaLocal() > 15_000) return anterior.tokenAcceso
        val identidad = anterior.identidad
        return try {
            val hora = solicitar(SolicitudAsistencia("/v1/time")).exigir(200)["server_time_ms"] as? Number
            val marca = hora?.toLong()?.takeIf { it > 0 } ?: return null
            val texto = "ASIS-refresh-v1\n${anterior.tokenRenovacion}\n$marca"
            val firma = ProductionEvidence.encode(firmar(identidad.identificadorClaveLocal, texto.encodeToByteArray()))
            guardar(EstadoInstalacion(identidad.identificadorClaveLocal, requiereRecuperacion = true, sesion = anterior))
            val respuesta = solicitar(SolicitudAsistencia("/v1/auth/token", cabeceras, mapOf(
                "refresh_token" to anterior.tokenRenovacion, "timestamp_ms" to marca, "firma" to firma,
            )))
            val nueva = credenciales(identidad, respuesta.exigir(200))
            if (nueva.tokenRenovacion == anterior.tokenRenovacion) return null
            guardar(EstadoInstalacion(identidad.identificadorClaveLocal, sesion = nueva))
            nueva.tokenAcceso
        } catch (_: IOException) {
            null
        }
    }

    @OptIn(ExperimentalEncodingApi::class)
    @Synchronized fun perfilDelAgente(): PerfilSesion? {
        val sesion = leer().sesion ?: return null
        val acceso = token(false) ?: return null
        val datos = solicitar(SolicitudAsistencia("/v1/me", cabeceras + ("Authorization" to "Bearer $acceso"))).exigir(200)
        val legajo = datos["legajo"] as? String
        val dispositivo = (datos["device_id"] as? String)?.lowercase(Locale.ROOT)
        if (legajo != sesion.identidad.legajo || dispositivo != sesion.identidad.identificadorDispositivo) {
            throw ErrorAsistencia("respuesta_invalida")
        }
        val nombre = (datos["nombre"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
        val textoFoto = (datos["foto_jpeg"] as? String)?.takeIf { it.length <= 13_656 }
        val foto = textoFoto?.let { runCatching { Base64.decode(it) }.getOrNull() }
            ?.takeIf { it.size in 4..10_240 && it[0] == 0xff.toByte() && it[1] == 0xd8.toByte() && it[2] == 0xff.toByte() }
        return PerfilSesion(nombre, foto)
    }

    fun asistenciaDelAgente(identidad: IdentidadInstalacion, mes: MesPerfil): List<AsistenciaDiaria> =
        leerAsistenciaPerfil(consultarPerfil(identidad, "/v1/me/asistencia", mapOf("mes" to mes.clave)), mes)

    fun licenciasDelAgente(identidad: IdentidadInstalacion): List<SolicitudLicencia> =
        leerLicenciasPerfil(consultarPerfil(identidad, "/v1/me/licencias"))

    private fun consultarPerfil(identidad: IdentidadInstalacion, ruta: String,
        consulta: Map<String, String> = emptyMap(),
    ): Map<String, Any?> {
        fun consultar(acceso: String) = solicitar(SolicitudAsistencia(ruta,
            cabeceras + ("Authorization" to "Bearer $acceso"), consulta = consulta))

        val acceso = accesoDePerfil(identidad)
        val primera = consultar(acceso)
        val respuesta = if (primera.estado == 401 && primera.datos["code"] == "sesion_invalida") {
            consultar(accesoDePerfil(identidad, acceso))
        } else primera
        if (estado().sesion?.identidad != identidad) throw ErrorAsistencia("sesion_invalida")
        return respuesta.exigir(200)
    }

    @Synchronized private fun accesoDePerfil(identidad: IdentidadInstalacion, rechazado: String? = null): String {
        val credenciales = leer().sesion?.takeIf { it.identidad == identidad } ?: throw ErrorAsistencia("sesion_invalida")
        return token(forzar = rechazado == credenciales.tokenAcceso) ?: throw ErrorAsistencia("sesion_invalida")
    }

    private fun errorDeAlta(respuesta: RespuestaAsistencia): ErrorAsistencia? {
        val codigo = respuesta.datos["code"] as? String ?: return null
        val referencia = (respuesta.datos["request_id"] as? String)?.lowercase(Locale.ROOT)?.takeIf(uuid::matches)
        if (respuesta.estado == 422 && codigo == "REQUEST_INVALIDO") {
            val campos = (respuesta.datos["errors"] as? List<*>).orEmpty().mapNotNull { (it as? Map<*, *>)?.get("pointer") as? String }
            val motivo = when {
                "/legajo" in campos -> "legajo_formato"
                "/codigo" in campos -> "codigo_formato"
                else -> codigo
            }
            return ErrorAsistencia(motivo, referencia)
        }
        if (respuesta.estado !in setOf(400, 401, 409) || codigo !in rechazosAlta) return null
        return ErrorAsistencia(codigo, referencia)
    }

    private fun credenciales(identidad: IdentidadInstalacion, datos: Map<String, Any?>): CredencialesInstalacion {
        val acceso = datos["access_token"] as? String
        val renovacion = datos["refresh_token"] as? String
        val segundos = (datos["expires_in"] as? Number)?.toLong() ?: 900
        val tipo = (datos["token_type"] as? String) ?: "Bearer"
        if (acceso.isNullOrBlank() || renovacion.isNullOrBlank() || segundos !in 1..86_400 || !tipo.equals("Bearer", true)) {
            throw ErrorAsistencia("respuesta_invalida")
        }
        return CredencialesInstalacion(identidad, acceso, renovacion, horaLocal() + segundos * 1_000)
    }

    private companion object {
        val uuid = Regex("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}")
        val rechazosAlta = setOf("CODIGO_ENROLAMIENTO_INVALIDO", "DESAFIO_INVALIDO", "FIRMA_INVALIDA", "REENROLAMIENTO_REQUIERE_APROBACION")
    }
}

internal fun verificarAmbiente(solicitar: (SolicitudAsistencia) -> RespuestaAsistencia, version: String) {
    val datos = solicitar(SolicitudAsistencia("/v1/meta")).exigir(200)
    val minima = (datos["min_app_version"] as? Map<*, *>)?.get("android") as? String
    val instalada = componentesVersion(version) ?: throw ErrorAsistencia("respuesta_invalida")
    val requerida = minima?.let(::componentesVersion) ?: throw ErrorAsistencia("respuesta_invalida")
    val diferencia = instalada.zip(requerida).firstOrNull { (actual, minimo) -> actual != minimo }
    if (diferencia != null && diferencia.first < diferencia.second) throw ErrorAsistencia("actualizacion_requerida")
    val uuid = (datos["baliza"] as? Map<*, *>)?.get("uuid") as? String
    if (!ProductionEvidence.SERVICE_UUID.equals(uuid, true)) throw ErrorAsistencia("perfil_incompatible")
}

private fun componentesVersion(version: String): List<Int>? {
    val partes = version.split('.')
    if (partes.size != 3) return null
    return partes.map { parte -> parte.toIntOrNull()?.takeIf { it >= 0 } ?: return null }
}
