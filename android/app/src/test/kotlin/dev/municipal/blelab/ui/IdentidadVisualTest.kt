package dev.municipal.blelab.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.compose.ui.graphics.toArgb
import java.io.File

class IdentidadVisualTest {
    @Test fun elArranqueNativoUsaFondoYReservaElLogoParaLaPantallaDeCarga() {
        val tema = File("src/main/res/values-v31/themes.xml").readText()
        assertTrue(tema.contains("windowSplashScreenBackground\">@color/fondo_municipal"))
        assertTrue(tema.contains("windowSplashScreenAnimatedIcon\">@android:color/transparent"))
    }

    @Test fun losControlesRecibenLosColoresCuandoPrimeroSeLeeElFondoDelArranque() {
        assertEquals(PaletaOscura.fondo, MunicipalColors.background.toArgb() and 0xffffff)
        assertEquals(PaletaOscura.primario, esquemaMunicipal.primary.toArgb() and 0xffffff)
        assertEquals(PaletaOscura.secundario, esquemaMunicipal.outline.toArgb() and 0xffffff)
    }

    @Test fun laPaletaInstitucionalTieneContrasteParaTextoYAcciones() {
        assertEquals(0x002454, PaletaOscura.fondo)
        assertEquals(0x001A3D, PaletaOscura.superficie)
        val pares = listOf(PaletaOscura.texto to PaletaOscura.fondo, PaletaOscura.secundario to PaletaOscura.superficie,
            PaletaOscura.superficie to PaletaOscura.primario, PaletaOscura.superficie to PaletaOscura.acento,
            PaletaOscura.texto to PaletaOscura.confirmacion, PaletaOscura.texto to PaletaOscura.error)
        assertTrue(pares.all { (texto, fondo) -> contrasteSrgb(texto, fondo) >= 4.5 })
    }

    @Test fun elArranqueEsperaSoloLaLecturaLocal() {
        assertEquals(RutaInicial.CARGA, rutaDeInicio(false, RutaInicial.FICHADA))
        assertEquals(RutaInicial.FICHADA, rutaDeInicio(true, RutaInicial.FICHADA))
        assertEquals(RutaInicial.ERROR, rutaDeInicio(true, RutaInicial.ERROR))
    }

    @Test fun laPreferenciaDeMovimientoCambiaLaDuracion() {
        assertEquals(200, duracionTransicion(false))
        assertEquals(0, duracionTransicion(true))
    }

    @Test fun elEstadoPendienteUsaNaranjaYLaRevisionUsaCeleste() {
        assertEquals(PaletaOscura.acento, colorResultado(TonoResultado.PENDIENTE))
        assertEquals(PaletaOscura.primario, colorResultado(TonoResultado.AVISO))
    }
}
