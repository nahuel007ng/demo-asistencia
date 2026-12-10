package dev.municipal.blelab.ui

import dev.municipal.blelab.production.DiaPerfil
import dev.municipal.blelab.production.EstadoAsistencia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.compose.ui.graphics.toArgb
import java.io.File

class IdentidadVisualTest {

    @Test fun elBotonPierdeRelieveAlPresionarYRespetaElMovimientoReducido() {
        val reposo = relieveBoton(0f, reducirMovimiento = false)
        val presionado = relieveBoton(1f, reducirMovimiento = false)
        val reducido = relieveBoton(1f, reducirMovimiento = true)
        assertEquals(1f, reposo.escala)
        assertEquals(0f, reposo.descenso)
        assertTrue(presionado.escala < reposo.escala)
        assertTrue(presionado.descenso > reposo.descenso)
        assertTrue(presionado.sombra < reposo.sombra)
        assertEquals(reposo.escala, reducido.escala)
        assertEquals(reposo.descenso, reducido.descenso)
        assertEquals(presionado.sombra, reducido.sombra)
    }

    @Test fun elCalendarioConservaLosColoresDeEventosSimultaneos() {
        val dia = DiaPerfil("2026-12-12", 12, false, true, EstadoAsistencia.TARDANZA, "Feriado", listOf("Licencia anual"), null, null)
        assertEquals(listOf(EventoCalendario.TARDANZA, EventoCalendario.FERIADO, EventoCalendario.LICENCIA), eventosDelDia(dia))
        assertEquals(listOf(EventoCalendario.CORRECTA), eventosDelDia(dia.copy(estado = EstadoAsistencia.CORRECTA, feriado = null, licencias = emptyList())))
        assertEquals(listOf(EventoCalendario.AUSENCIA), eventosDelDia(dia.copy(estado = EstadoAsistencia.AUSENCIA, feriado = null, licencias = emptyList())))
        assertTrue(eventosDelDia(dia.copy(estado = null, feriado = null, licencias = emptyList())).isEmpty())
        assertEquals(PaletaOscura.primario, EventoCalendario.LICENCIA.color)
        assertEquals(5, EventoCalendario.entries.map { it.color }.distinct().size)
        assertTrue(EventoCalendario.entries.all { contrasteSrgb(PaletaOscura.superficie, it.color) >= 4.5 })
    }

    @Test fun elMarcoRepresentaElResultadoDelIntento() {
        val leyendo = faseEscaneoDeLaboratorio(null, "listening")
        assertEquals(FaseEscaneo.LEYENDO, leyendo)
        assertEquals(PaletaOscura.acento, leyendo?.color)
        assertTrue(leyendo!!.pulsa(reducirMovimiento = false))
        assertEquals(false, leyendo.pulsa(reducirMovimiento = true))
        assertEquals(PaletaOscura.confirmacion, faseEscaneoDeLaboratorio(leyendo, "accepted")?.color)
        assertEquals(PaletaOscura.error, faseEscaneoDeLaboratorio(leyendo, "retry")?.color)
        assertEquals(PaletaOscura.error, faseEscaneoDeLaboratorio(leyendo, "bloqueada")?.color)
        assertEquals(null, faseEscaneoDeLaboratorio(null, "accepted"))
        assertEquals(null, faseEscaneoDeLaboratorio(leyendo, "idle"))
    }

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

    @Test fun laBarraBlancaTieneContrasteParaPestanasActivaEInactiva() {
        assertEquals(0xFFFFFF, PaletaBarraClara.fondo)
        assertTrue(contrasteSrgb(PaletaBarraClara.activo, PaletaBarraClara.fondo) >= 4.5)
        assertTrue(contrasteSrgb(PaletaBarraClara.inactivo, PaletaBarraClara.fondo) >= 4.5)
    }

    @Test fun laGotaDeNavegacionSeExpandeAlViajarYRespetaMovimientoReducido() {
        val reposo = geometriaGotaNavegacion(activa = false, reducirMovimiento = false)
        val viaje = geometriaGotaNavegacion(activa = true, reducirMovimiento = false)
        val reducido = geometriaGotaNavegacion(activa = true, reducirMovimiento = true)
        assertEquals(1f, reposo.escalaX)
        assertEquals(1f, reposo.escalaY)
        assertTrue(viaje.escalaX > 1.15f)
        assertTrue(viaje.escalaY > 1.20f)
        assertEquals(1f, reducido.escalaX)
        assertEquals(1f, reducido.escalaY)
    }

    @Test fun laPosicionYElDestinoDeLaGotaRespetanLaDireccionDeLectura() {
        assertEquals(0.25f, posicionGotaNavegacion(muestraPerfil = false, derechaAIzquierda = false))
        assertEquals(0.75f, posicionGotaNavegacion(muestraPerfil = true, derechaAIzquierda = false))
        assertEquals(0.75f, posicionGotaNavegacion(muestraPerfil = false, derechaAIzquierda = true))
        assertEquals(0.25f, posicionGotaNavegacion(muestraPerfil = true, derechaAIzquierda = true))
        assertEquals(false, pestanaDestinoDeArrastre(0.3f, derechaAIzquierda = false))
        assertEquals(true, pestanaDestinoDeArrastre(0.7f, derechaAIzquierda = false))
        assertEquals(true, pestanaDestinoDeArrastre(0.3f, derechaAIzquierda = true))
        assertEquals(false, pestanaDestinoDeArrastre(0.7f, derechaAIzquierda = true))
    }

    @Test fun laPaletaClaraCumpleBrandingYContraste() {
        assertEquals(0xFFFFFF, PaletaClara.fondo)
        assertEquals(0xF9FAFB, PaletaClara.superficie)
        assertEquals(0x111827, PaletaClara.texto)
        assertEquals(0x6B7280, PaletaClara.secundario)
        assertEquals(0x0F4C94, PaletaClara.primario)
        assertEquals(0x45B5DB, PaletaClara.enlace)
        assertEquals(0xF0901B, PaletaClara.acento)
        val pares = listOf(
            PaletaClara.texto to PaletaClara.fondo,
            PaletaClara.texto to PaletaClara.superficie,
            PaletaClara.secundario to PaletaClara.fondo,
            PaletaClara.secundario to PaletaClara.superficie,
            PaletaClara.fondo to PaletaClara.primario,
            PaletaClara.fondo to PaletaClara.confirmacion,
            PaletaClara.fondo to PaletaClara.error,
        )
        assertTrue(pares.all { (texto, fondo) -> contrasteSrgb(texto, fondo) >= 4.5 })
    }

    @Test fun elEsquemaSeAdaptaAlModoClaroYOscuro() {
        assertEquals(PaletaOscura.fondo, esquemaMunicipal(oscuro = true).background.toArgb() and 0xffffff)
        assertEquals(PaletaClara.fondo, esquemaMunicipal(oscuro = false).background.toArgb() and 0xffffff)
        assertEquals(PaletaClara.primario, esquemaMunicipal(oscuro = false).primary.toArgb() and 0xffffff)
    }

    @Test fun laDeformacionFluidaRespondeALaVelocidadYRespetaMovimientoReducido() {
        val reposo = deformacionGotaPorVelocidad(0f, arrastrando = false, reducirMovimiento = false)
        val impulso = deformacionGotaPorVelocidad(2.5f, arrastrando = false, reducirMovimiento = false)
        val arrastre = deformacionGotaPorVelocidad(0f, arrastrando = true, reducirMovimiento = false)
        val reducido = deformacionGotaPorVelocidad(3f, arrastrando = true, reducirMovimiento = true)
        assertEquals(GeometriaGota(1f, 1f), reposo)
        assertTrue(impulso.escalaX > 1.10f)
        assertTrue(impulso.escalaY > 1.08f)
        assertTrue(arrastre.escalaX > 1.10f)
        assertTrue(arrastre.escalaY > 1.10f)
        assertEquals(GeometriaGota(1f, 1f), reducido)
    }
}
