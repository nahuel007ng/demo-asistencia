package dev.municipal.blelab.ui

import dev.municipal.blelab.production.CheckInState
import dev.municipal.blelab.production.PendingCheckIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultadoFichadaTest {
    @Test
    fun distingueElResultadoDelLaboratorio() {
        assertEquals("Marcación de prueba correcta", ResultadoFichada.laboratorio("accepted", "")?.titulo)
        assertEquals("No se pudo marcar", ResultadoFichada.laboratorio("retry", "")?.titulo)
        assertTrue(ResultadoFichada.laboratorio("assisted", "")!!.detalle!!.contains("marcación asistida"))
        assertEquals("Habilitá la cámara.", ResultadoFichada.laboratorio("bloqueada", "Habilitá la cámara.")?.detalle)
        assertNull(ResultadoFichada.laboratorio("listening", ""))
    }

    @Test
    fun distingueEntradaSalidaYRechazo() {
        assertEquals("Entrada registrada", resultado("entrada", CheckInState.ACCEPTED)?.titulo)
        assertEquals("Salida registrada", resultado("salida", CheckInState.ACCEPTED)?.titulo)
        assertEquals("No se pudo registrar la salida", resultado("salida", CheckInState.REJECTED)?.titulo)
        assertEquals(
            "Bluetooth está apagado.",
            ResultadoFichada.productivo("entrada", null, emptyList(), "Bluetooth está apagado.")?.detalle,
        )
    }

    @Test
    fun soloUsaElReciboDelIntentoActual() {
        val anterior = registro("anterior", "entrada", CheckInState.ACCEPTED)
        val actual = registro("actual", "salida", CheckInState.PENDING)
        val pendiente = ResultadoFichada.productivo("salida", "actual", listOf(anterior, actual))
        assertEquals("Pendiente de sincronización", pendiente?.titulo)
        assertEquals(TonoResultado.PENDIENTE, pendiente?.tono)
        assertNull(ResultadoFichada.productivo("salida", "actual", listOf(anterior)))
        assertEquals("Marcación en revisión", resultado("salida", CheckInState.REVIEW)?.titulo)
        assertEquals("Salida registrada con observación", resultado("salida", CheckInState.OBSERVED)?.titulo)
        assertEquals(
            "Pendiente de sincronización",
            ResultadoFichada.productivo(
                "salida", "actual", listOf(registro("actual", "salida", CheckInState.ACCEPTED).copy(serverId = null)),
            )?.titulo,
        )
    }

    private fun resultado(accion: String, estado: CheckInState): ResultadoFichada? =
        ResultadoFichada.productivo(accion, "actual", listOf(registro("actual", accion, estado)))

    private fun registro(id: String, accion: String, estado: CheckInState) =
        PendingCheckIn(id, accion, null, state = estado, serverId = "marcacion")
}
