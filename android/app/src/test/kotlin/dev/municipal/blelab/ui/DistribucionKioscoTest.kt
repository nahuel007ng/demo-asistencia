package dev.municipal.blelab.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DistribucionKioscoTest {
    @Test
    fun calculaElMayorCuadradoDelEspacioLibre() {
        assertEquals(752, ladoDisponibleDelQr(752, 920))
        assertEquals(502, ladoDisponibleDelQr(752, 502))
        assertEquals(284, ladoDisponibleDelQr(336, 284))
        assertEquals(0, ladoDisponibleDelQr(40, 0))
    }

    @Test
    fun reservaLaColumnaParaLasPantallasAnchas() {
        assertFalse(kioscoUsaColumnaLateral(360, 640, 600))
        assertFalse(kioscoUsaColumnaLateral(800, 1280, 600))
        assertFalse(kioscoUsaColumnaLateral(800, 840, 600))
        assertFalse(kioscoUsaColumnaLateral(599, 300, 600))
        assertTrue(kioscoUsaColumnaLateral(600, 480, 600))
        assertTrue(kioscoUsaColumnaLateral(1024, 768, 600))
    }
}
