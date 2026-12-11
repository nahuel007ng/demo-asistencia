package dev.municipal.blelab.production

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

class HistorialMarcacionesTest {
    @Test fun ordenaSoloLasMarcacionesDeLasUltimas168Horas() {
        val ahora = 1_800_000_000_000L
        val limite = ahora - 168 * 3_600_000L
        val registros = listOf(
            registro("limite", limite), registro("sin fecha", null), registro("anterior", limite - 1),
            registro("futura", ahora + 1), registro("ultima", ahora),
        )
        assertEquals(listOf("ultima", "limite"), marcacionesRecientes(registros, ahora).map { it.id })
        assertEquals("15/01/2027 · 05:00", fechaVisible(ahora, TimeZone.getTimeZone("America/Argentina/Catamarca")))
    }

    private fun registro(id: String, fecha: Long?) = PendingCheckIn(id, "entrada", null, fechaCaptura = fecha)
}
