package dev.municipal.blelab.production

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.UUID
import java.util.concurrent.Executors

class SesionAsignadaTest {
    private val nonce = ByteArray(32) { it.toByte() }
    private val dispositivo = "F9514C33-628D-4DFE-AFEC-C6778665D55B"
    private val peticiones = mutableListOf<SolicitudAsistencia>()
    private val datosFirmados = mutableListOf<ByteArray>()
    private var persistido = EstadoInstalacion()
    private var hora = 1_800_000_000_000L
    private var acceso = 0
    private var respuestaAlta: () -> RespuestaAsistencia = {
        RespuestaAsistencia(201, mapOf("legajo" to "0001", "device_id" to dispositivo, "server_time_ms" to hora) + tokens())
    }
    private var respuestaRenovacion: () -> RespuestaAsistencia = { RespuestaAsistencia(200, tokens()) }
    private var perfil: Map<String, Any> = emptyMap()
    private var consultasDeAsistencia = 0

    @Test fun consultaElMesDelAgenteYReintentaUnaVezConLaSesionRenovada() {
        val sesion = sesion()
        val identidad = sesion.enrolar("0001", "codigo-prueba")
        assertEquals(emptyList<AsistenciaDiaria>(), sesion.asistenciaDelAgente(identidad, MesPerfil(2026, 12)))
        assertEquals(emptyList<SolicitudLicencia>(), sesion.licenciasDelAgente(identidad))
        val consultas = peticiones.filter { it.ruta == "/v1/me/asistencia" }
        assertEquals(listOf("Bearer acceso-1", "Bearer acceso-2"), consultas.map { it.cabeceras["Authorization"] })
        assertTrue(consultas.all { it.consulta == mapOf("mes" to "2026-12") && it.cuerpo == null })
        assertTrue(runCatching { sesion.licenciasDelAgente(identidad.copy(legajo = "otro")) }.isFailure)
        assertEquals(1, peticiones.count { it.ruta == "/v1/me/licencias" })
    }

    @Test fun elNombreSeLeeSoloDelPerfilDeLaInstalacion() {
        val sesion = sesion()
        sesion.enrolar("0001", "codigo-prueba")
        perfil = mapOf("legajo" to "0001", "device_id" to dispositivo, "nombre" to "  Juan Perez ", "foto_jpeg" to "/9j/2Q==")
        val agente = checkNotNull(sesion.perfilDelAgente())
        assertEquals("Juan Perez", agente.nombre)
        assertArrayEquals(byteArrayOf(-1, -40, -1, -39), agente.foto)
        perfil = perfil + mapOf("nombre" to "  ", "foto_jpeg" to "AAECAw==")
        assertNull(sesion.perfilDelAgente()?.nombre)
        assertNull(sesion.perfilDelAgente()?.foto)
        perfil = perfil + ("nombre" to 42)
        assertNull(sesion.perfilDelAgente()?.nombre)
        perfil = perfil + ("legajo" to "9999")
        assertTrue(runCatching { sesion.perfilDelAgente() }.exceptionOrNull() is ErrorAsistencia)
    }

    @Test fun elAltaFirmaElNonceYConservaLaClaveLocal() {
        val sesion = sesion()
        val identidad = sesion.enrolar("0001", "codigo-prueba")

        assertEquals(dispositivo.lowercase(), identidad.identificadorDispositivo)
        assertArrayEquals(nonce, datosFirmados.single())
        assertEquals("clave-local", identidad.identificadorClaveLocal)
        assertEquals(listOf("/v1/meta", "/v1/enrolamientos/desafios", "/v1/enrolamientos"), peticiones.map { it.ruta })
        assertEquals("AQI", peticiones.last().cabeceras["X-Device-Signature"])
        assertEquals(mapOf("tipo" to "ninguna"), peticiones.last().cuerpo?.get("attestation"))
        assertEquals("0001", peticiones.last().cuerpo?.get("legajo"))
        assertEquals("acceso-1", sesion().token(false))
    }

    @Test fun laRenovacionConcurrenteUsaElNuevoTokenUnaSolaVez() {
        val sesion = sesion()
        sesion.enrolar("0001", "codigo-prueba")
        hora += 900_000
        val executor = Executors.newFixedThreadPool(2)
        try {
            val intentos = List(2) { executor.submit<String?> { sesion.token(false) } }
            assertEquals(listOf("acceso-2", "acceso-2"), intentos.map { it.get() })
        } finally {
            executor.shutdownNow()
        }
        assertEquals(1, peticiones.count { it.ruta == "/v1/auth/token" })
        assertEquals("ASIS-refresh-v1\nrenovacion-1\n$hora", datosFirmados.last().decodeToString())
        assertEquals("acceso-2", persistido.sesion?.tokenAcceso)
    }

    @Test fun unaRenovacionSinRespuestaNoReutilizaElTokenAlReiniciar() {
        val sesion = sesion()
        val identidad = sesion.enrolar("0001", "codigo-prueba")
        respuestaRenovacion = { throw IOException() }

        assertNull(sesion.token(true))
        assertNull(sesion().token(false))
        assertEquals(1, peticiones.count { it.ruta == "/v1/auth/token" })
        assertEquals(identidad, persistido.sesion?.identidad)
        assertTrue(persistido.requiereRecuperacion)
    }

    @Test fun elAltaAmbiguaSeBloqueaYElCodigoInvalidoPermiteCorregirlo() {
        respuestaAlta = { RespuestaAsistencia(400, mapOf("code" to "CODIGO_ENROLAMIENTO_INVALIDO")) }
        assertEquals("CODIGO_ENROLAMIENTO_INVALIDO", (runCatching { sesion().enrolar("0001", "vencido") }.exceptionOrNull() as ErrorAsistencia).codigo)
        respuestaAlta = { throw IOException() }
        assertEquals("alta_sin_confirmacion", (runCatching { sesion().enrolar("0001", "valido") }.exceptionOrNull() as ErrorAsistencia).codigo)
        assertEquals("alta_sin_confirmacion", (runCatching { sesion().enrolar("0001", "valido") }.exceptionOrNull() as ErrorAsistencia).codigo)
        assertEquals(2, peticiones.count { it.ruta == "/v1/enrolamientos" })
    }

    @Test fun unRechazoDeFormatoDejaCorregirLosDatosYMuestraLaReferencia() {
        val referencia = "7f513890-396a-46a6-9826-50d930ceb322"
        respuestaAlta = { RespuestaAsistencia(422, mapOf("code" to "REQUEST_INVALIDO", "request_id" to referencia,
            "errors" to listOf(mapOf("pointer" to "/legajo")))) }
        val error = runCatching { sesion().enrolar("legajo incorrecto", "codigo-prueba") }.exceptionOrNull() as ErrorAsistencia
        assertTrue(error.mensaje.contains("legajo"))
        assertTrue(error.mensaje.contains(referencia))
        assertEquals(false, persistido.altaSinConfirmar)
        assertEquals("clave-local", persistido.identificadorClaveLocal)
    }

    @Test fun elReintentoConfirmadoConservaLaClaveYRespetaUnAltaCompleta() {
        respuestaAlta = { throw IOException() }
        runCatching { sesion().enrolar("0001", "codigo-prueba") }
        assertTrue(persistido.altaSinConfirmar)
        sesion().prepararReintentoAlta()
        assertEquals(false, persistido.altaSinConfirmar)
        assertEquals("clave-local", persistido.identificadorClaveLocal)
        assertEquals(1, peticiones.count { it.ruta == "/v1/enrolamientos" })
        respuestaAlta = { RespuestaAsistencia(201, mapOf("legajo" to "0001", "device_id" to dispositivo) + tokens()) }
        val identidad = sesion().enrolar("0001", "codigo-prueba")
        sesion().prepararReintentoAlta()
        assertEquals(identidad, persistido.sesion?.identidad)
    }

    @Test fun laHoraDelKioscoCaducaYLasClavesSiguenSuVentana() {
        val reloj = RelojKiosco()
        assertNull(reloj.hora(100))
        assertTrue(reloj.actualizar(10_000, 100, 300))
        assertEquals(10_100L, reloj.hora(300))
        assertEquals(false, reloj.actualizar(11_000, 300, 2_301))
        assertNull(reloj.hora(300_300))
        val anterior = ProvisionKiosco("kiosco", "k01", 10, "00".repeat(32))
        val siguiente = ProvisionKiosco("kiosco", "k02", 15, "11".repeat(32))
        val claves = ClavesKiosco(listOf(siguiente, anterior))
        assertNull(claves.paraVentana(9))
        assertEquals("k01", claves.paraVentana(14)?.id)
        assertEquals("k02", claves.paraVentana(15)?.id)
    }

    @Test fun unReciboNecesitaElEventoElEstadoHttpYLaMarcacionEsperados() {
        val evento = UUID.randomUUID().toString()
        val marcacion = UUID.randomUUID().toString()
        val datos = mapOf("event_id" to evento, "decision" to "aceptada", "checkin_id" to marcacion)
        assertEquals("retry", interpretarRecibo(RespuestaAsistencia(422, datos), evento, consulta = false).decision)
        assertEquals("retry", interpretarRecibo(RespuestaAsistencia(201, datos - "checkin_id"), evento, consulta = false).decision)
        assertEquals("retry", interpretarRecibo(RespuestaAsistencia(201, datos), "otro", consulta = false).decision)
        assertEquals(marcacion, interpretarRecibo(RespuestaAsistencia(201, datos), evento, consulta = false).checkinId)
        assertEquals(marcacion, interpretarRecibo(RespuestaAsistencia(200, datos), evento, consulta = true).checkinId)
    }

    private fun sesion() = SesionAsignada(
        solicitar = { solicitud ->
            peticiones += solicitud
            when (solicitud.ruta) {
                "/v1/meta" -> RespuestaAsistencia(200, mapOf("min_app_version" to mapOf("android" to "0.1.0"),
                    "baliza" to mapOf("uuid" to "A60C6017-68BD-491A-AD3D-0B0294B6A2CC")))
                "/v1/enrolamientos/desafios" -> RespuestaAsistencia(201, mapOf("desafio_id" to UUID.randomUUID().toString(),
                    "nonce" to "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8"))
                "/v1/enrolamientos" -> respuestaAlta()
                "/v1/time" -> RespuestaAsistencia(200, mapOf("server_time_ms" to hora))
                "/v1/me" -> RespuestaAsistencia(200, perfil)
                "/v1/me/asistencia" -> if (consultasDeAsistencia++ == 0) {
                    RespuestaAsistencia(401, mapOf("code" to "sesion_invalida"))
                } else RespuestaAsistencia(200, mapOf("dias" to emptyList<Any>()))
                "/v1/me/licencias" -> RespuestaAsistencia(200, mapOf("licencias" to emptyList<Any>()))
                "/v1/auth/token" -> respuestaRenovacion()
                else -> error("Ruta inesperada")
            }
        }, leer = { persistido }, guardar = { persistido = it }, crearIdentificador = { "clave-local" },
        obtenerClavePublica = { byteArrayOf(3, 4) }, firmar = { _, mensaje -> datosFirmados += mensaje; byteArrayOf(1, 2) },
        horaLocal = { hora }, version = "0.1.0", modelo = "Equipo de prueba",
    )

    private fun tokens(): Map<String, Any> {
        acceso++
        return mapOf("access_token" to "acceso-$acceso", "refresh_token" to "renovacion-$acceso", "expires_in" to 900,
            "token_type" to "Bearer")
    }
}
