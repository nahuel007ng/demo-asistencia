package dev.municipal.blelab.ui

import dev.municipal.blelab.production.DiaPerfil
import dev.municipal.blelab.production.EstadoAsistencia
import dev.municipal.blelab.production.MesPerfil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.compose.ui.graphics.toArgb
import java.io.File

class IdentidadVisualTest {

    @Test fun elBotonGlassSeExpandeAlPresionarSeEstiraAlArrastrarYRespetaMovimientoReducido() {
        val reposo = deformacionBotonCristal(0f, 0f, 0f, 300f, 52f, 1f, reducirMovimiento = false)
        val presionado = deformacionBotonCristal(1f, 0f, 0f, 300f, 52f, 1f, reducirMovimiento = false)
        val arrastrado = deformacionBotonCristal(1f, 80f, 0f, 300f, 52f, 1f, reducirMovimiento = false)
        val reducido = deformacionBotonCristal(1f, 80f, 20f, 300f, 52f, 1f, reducirMovimiento = true)
        assertEquals(1f, reposo.escalaX, 0.0001f)
        assertEquals(1f, reposo.escalaY, 0.0001f)
        assertEquals(0f, reposo.traslacionX, 0.0001f)
        assertEquals(0f, reposo.traslacionY, 0.0001f)
        assertTrue(presionado.escalaX > 1f)
        assertTrue(presionado.escalaY > 1f)
        assertTrue((presionado.escalaX - 1f) * 300f in 8f..12.01f)
        assertTrue(arrastrado.traslacionX in 0.1f..10f)
        assertTrue(arrastrado.escalaX > arrastrado.escalaY)
        assertEquals(1f, reducido.escalaX, 0.0001f)
        assertEquals(1f, reducido.escalaY, 0.0001f)
        assertEquals(0f, reducido.traslacionX, 0.0001f)
        assertEquals(0f, reducido.traslacionY, 0.0001f)
    }

    @Test fun laBandaElasticaRespondeDeFormaAsintoticaYSimetrica() {
        assertEquals(0f, bandaElastica(0f, 10f), 0.0001f)
        val corto = bandaElastica(2f, 10f)
        val largo = bandaElastica(500f, 10f)
        assertTrue(corto in 0.8f..1.2f)
        assertTrue(largo > 9f && largo < 10f)
        assertEquals(-corto, bandaElastica(-2f, 10f), 0.0001f)
    }

    @Test fun elCentroDeCadaOpcionDescuentaRellenoYSeparacion() {
        val ancho = anchoOpcionEnPista(2, 300f, 12f, 12f)
        assertEquals(132f, ancho, 0.001f)
        assertEquals(78f, centroOpcionEnPista(0, 2, 300f, 12f, 12f, derechaAIzquierda = false), 0.001f)
        assertEquals(222f, centroOpcionEnPista(1, 2, 300f, 12f, 12f, derechaAIzquierda = false), 0.001f)
        assertEquals(222f, centroOpcionEnPista(0, 2, 300f, 12f, 12f, derechaAIzquierda = true), 0.001f)
        assertEquals(78f, centroOpcionEnPista(1, 2, 300f, 12f, 12f, derechaAIzquierda = true), 0.001f)
    }

    @Test fun losIconosYTamanosOpticosCompensanAsimetrias() {
        assertEquals(DesfaseOptico(1.0f, -0.5f), DesfaseOpticoIcono.LUNA)
        assertEquals(DesfaseOptico(0f, 0f), DesfaseOpticoIcono.SOL)
        assertEquals(DesfaseOptico(-0.75f, 0f), DesfaseOpticoIcono.VOLVER)
        assertEquals(15f, TamanoIconoPestana.QR, 0.001f)
        assertEquals(18f, TamanoIconoPestana.PERFIL, 0.001f)
        assertEquals(16f, TamanoIconoPestana.TEXTO_SP, 0.001f)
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

    @Test fun laPaletaGlassTabsTieneContrasteEnModoClaroYOscuro() {
        val pares = listOf(
            PaletaGlassTabs.activoClaro to PaletaGlassTabs.pastillaClara,
            PaletaGlassTabs.inactivoClaro to PaletaGlassTabs.pastillaClara,
            PaletaGlassTabs.activoClaro to PaletaGlassTabs.pistaClara,
            PaletaGlassTabs.inactivoClaro to PaletaGlassTabs.pistaClara,
            PaletaGlassTabs.activoOscuro to PaletaGlassTabs.pastillaOscura,
            PaletaGlassTabs.inactivoOscuro to PaletaGlassTabs.pastillaOscura,
            PaletaGlassTabs.activoOscuro to PaletaGlassTabs.pistaOscura,
            PaletaGlassTabs.inactivoOscuro to PaletaGlassTabs.pistaOscura,
        )
        assertTrue(pares.all { (texto, fondo) -> contrasteSrgb(texto, fondo) >= 4.5 })
    }

    @Test fun laLenteGlassTabsSeHinchaAlViajarYRespetaMovimientoReducido() {
        val reposo = geometriaLenteTabs(progresoApertura = 0f, reducirMovimiento = false)
        val viaje = geometriaLenteTabs(progresoApertura = 1f, reducirMovimiento = false)
        val reducido = geometriaLenteTabs(progresoApertura = 1f, reducirMovimiento = true)
        assertEquals(GeometriaGota(1f, 1f), reposo)
        assertEquals(1.12f, viaje.escalaX, 0.001f)
        assertEquals(1.35f, viaje.escalaY, 0.001f)
        assertEquals(GeometriaGota(1f, 1f), reducido)
    }

    @Test fun laEscarchaDeLaLenteDespejaRapidoAlAbrir() {
        assertEquals(1f, escarchaLenteTabs(0f), 0.001f)
        assertEquals(0f, escarchaLenteTabs(1f), 0.001f)
        assertTrue(escarchaLenteTabs(0.5f) < 0.25f)
    }

    @Test fun elMarcoDeLenteTabsDejaMargenParaHinchazonYSombra() {
        val margen = margenLenteTabsDp(anchoOpcionDp = 160f, altoOpcionDp = 48f)
        assertTrue(margen.xDp >= 160f * 0.06f + 10f)
        assertTrue(margen.yDp >= 48f * 0.175f + 16f)
    }

    @Test fun elDestinoDeArrastreRespetaLaDireccionDeLectura() {
        assertEquals(false, pestanaDestinoDeArrastre(0.3f, derechaAIzquierda = false))
        assertEquals(true, pestanaDestinoDeArrastre(0.7f, derechaAIzquierda = false))
        assertEquals(true, pestanaDestinoDeArrastre(0.3f, derechaAIzquierda = true))
        assertEquals(false, pestanaDestinoDeArrastre(0.7f, derechaAIzquierda = true))
    }

    @Test fun losBotonesTenidosEnCelesteYNaranjaMantienenContraste() {
        assertEquals(MaterialCristal.TENIDO, TonoBotonCristal.PRIMARIO.material)
        assertEquals(MaterialCristal.TENIDO, TonoBotonCristal.ACENTO.material)
        assertEquals(MaterialCristal.CLARO, TonoBotonCristal.CLARO.material)
        assertTrue(contrasteSrgb(PaletaOscura.superficie, PaletaOscura.primario) >= 4.5)
        assertTrue(contrasteSrgb(PaletaOscura.superficie, PaletaOscura.acento) >= 4.5)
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

    @Test fun losMesesParaPrecargarIncluyenSoloVecinosValidos() {
        assertEquals(listOf(MesPerfil(2026, 2)), mesesParaPrecargar(MesPerfil(2026, 1)))
        assertEquals(listOf(MesPerfil(2026, 11)), mesesParaPrecargar(MesPerfil(2026, 12)))
        assertEquals(listOf(MesPerfil(2026, 5), MesPerfil(2026, 7)), mesesParaPrecargar(MesPerfil(2026, 6)))
    }

    @Test fun laPaletaDelSwitchCumpleContrasteEnModoClaroYOscuro() {
        val pares = listOf(
            PaletaSwitchTema.textoClaro to PaletaSwitchTema.pistaClara,
            PaletaSwitchTema.iconoSolClaro to PaletaSwitchTema.perillaClara,
            PaletaSwitchTema.textoOscuro to PaletaSwitchTema.pistaOscura,
            PaletaSwitchTema.iconoLunaOscuro to PaletaSwitchTema.perillaOscura,
        )
        assertTrue(pares.all { (texto, fondo) -> contrasteSrgb(texto, fondo) >= 4.5 })
    }

    @Test fun laLenteDelSwitchCreceA155YRespetaMovimientoReducido() {
        assertEquals(GeometriaGota(1f, 1f), geometriaLenteSwitch(0f, reducirMovimiento = false))
        val abierta = geometriaLenteSwitch(1f, reducirMovimiento = false)
        assertEquals(1.55f, abierta.escalaX, 0.001f)
        assertEquals(1.55f, abierta.escalaY, 0.001f)
        assertEquals(GeometriaGota(1f, 1f), geometriaLenteSwitch(1f, reducirMovimiento = true))
    }

    @Test fun elMargenDelSwitchCubreLaHinchazon155() {
        val margen = margenLenteSwitchDp(anchoPerillaDp = 42f, altoPerillaDp = 30f)
        assertTrue(margen.xDp >= 42f * 0.275f + 12f)
        assertTrue(margen.yDp >= 30f * 0.275f + 16f)
    }

    @Test fun elDestinoDelSwitchRespondeAToqueArrastreYFlick() {
        assertEquals(true, destinoSwitchPorGesto(actual = false, movido = false, posicionFinal = 0f, velocidadPxMs = 0f, derechaAIzquierda = false))
        assertEquals(false, destinoSwitchPorGesto(actual = true, movido = false, posicionFinal = 1f, velocidadPxMs = 0f, derechaAIzquierda = false))
        assertEquals(true, destinoSwitchPorGesto(actual = false, movido = true, posicionFinal = 0.2f, velocidadPxMs = 0.15f, derechaAIzquierda = false))
        assertEquals(false, destinoSwitchPorGesto(actual = true, movido = true, posicionFinal = 0.8f, velocidadPxMs = -0.15f, derechaAIzquierda = false))
        assertEquals(false, destinoSwitchPorGesto(actual = false, movido = true, posicionFinal = 0.2f, velocidadPxMs = 0.15f, derechaAIzquierda = true))
        assertEquals(true, destinoSwitchPorGesto(actual = false, movido = true, posicionFinal = 0.65f, velocidadPxMs = 0.02f, derechaAIzquierda = false))
        assertEquals(false, destinoSwitchPorGesto(actual = false, movido = true, posicionFinal = 0.65f, velocidadPxMs = 0.02f, derechaAIzquierda = true))
    }

    @Test fun losBotonesTenidosSonTranslucidosYMantienenContrasteCompuesto() {
        val alfaClaroPrimario = alfaTinteBotonCristal(TonoBotonCristal.PRIMARIO, oscuro = false, api33OMas = true, reducirTransparencia = false)
        val alfaClaroAcento = alfaTinteBotonCristal(TonoBotonCristal.ACENTO, oscuro = false, api33OMas = true, reducirTransparencia = false)
        val alfaOscuroPrimario = alfaTinteBotonCristal(TonoBotonCristal.PRIMARIO, oscuro = true, api33OMas = true, reducirTransparencia = false)
        val alfaOscuroAcento = alfaTinteBotonCristal(TonoBotonCristal.ACENTO, oscuro = true, api33OMas = true, reducirTransparencia = false)
        assertTrue(alfaClaroPrimario in 0.48f..0.60f)
        assertTrue(alfaClaroAcento in 0.52f..0.64f)
        assertTrue(alfaOscuroPrimario <= 0.75f)
        assertTrue(alfaOscuroAcento <= 0.77f)
        assertEquals(1f, alfaTinteBotonCristal(TonoBotonCristal.PRIMARIO, oscuro = true, api33OMas = true, reducirTransparencia = true), 0.0001f)
        assertEquals(1f, alfaTinteBotonCristal(TonoBotonCristal.ACENTO, oscuro = false, api33OMas = true, reducirTransparencia = true), 0.0001f)
        assertTrue(contrasteSrgb(PaletaOscura.superficie, mezclarSrgb(PaletaOscura.primario, PaletaClara.fondo, alfaClaroPrimario)) >= 4.5)
        assertTrue(contrasteSrgb(PaletaOscura.superficie, mezclarSrgb(PaletaOscura.acento, PaletaClara.fondo, alfaClaroAcento)) >= 4.5)
        assertTrue(contrasteSrgb(PaletaOscura.superficie, mezclarSrgb(PaletaOscura.primario, PaletaOscura.fondo, alfaOscuroPrimario)) >= 4.5)
        assertTrue(contrasteSrgb(PaletaOscura.superficie, mezclarSrgb(PaletaOscura.acento, PaletaOscura.fondo, alfaOscuroAcento)) >= 4.5)
    }
}
