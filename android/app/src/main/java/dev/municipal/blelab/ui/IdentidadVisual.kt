package dev.municipal.blelab.ui

import dev.municipal.blelab.production.DiaPerfil
import dev.municipal.blelab.production.EstadoAsistencia
import dev.municipal.blelab.production.MesPerfil
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt

internal object PaletaOscura {
    const val fondo = 0x002454
    const val superficie = 0x001A3D
    const val texto = 0xFFFFFF
    const val secundario = 0xD1D5DB
    const val institucional = 0x0F4C94
    const val primario = 0x45B5DB
    const val acento = 0xF0901B
    const val confirmacion = 0x45803B
    const val error = 0xDC2626
}

internal enum class EventoCalendario(val titulo: String, val color: Int) {
    CORRECTA(EstadoAsistencia.CORRECTA.titulo, 0x6EA762),
    TARDANZA(EstadoAsistencia.TARDANZA.titulo, 0xF6C445),
    AUSENCIA(EstadoAsistencia.AUSENCIA.titulo, 0xF46B69),
    FERIADO("Feriado", 0xE77ABE),
    LICENCIA("Licencia aprobada", PaletaOscura.primario),
}

internal fun eventosDelDia(dia: DiaPerfil): List<EventoCalendario> = buildList {
    when (dia.estado) {
        EstadoAsistencia.CORRECTA -> add(EventoCalendario.CORRECTA)
        EstadoAsistencia.TARDANZA -> add(EventoCalendario.TARDANZA)
        EstadoAsistencia.AUSENCIA -> add(EventoCalendario.AUSENCIA)
        null -> Unit
    }
    if (dia.feriado != null) add(EventoCalendario.FERIADO)
    if (dia.licencias.isNotEmpty()) add(EventoCalendario.LICENCIA)
}

internal enum class RutaInicial { CARGA, ROLES, ENROLAMIENTO, FICHADA, CONFIGURACION_KIOSCO, KIOSCO, LABORATORIO, ERROR }

internal fun rutaDeInicio(lecturaLista: Boolean, destino: RutaInicial): RutaInicial =
    if (lecturaLista) destino else RutaInicial.CARGA

internal fun duracionTransicion(reducirMovimiento: Boolean): Int = if (reducirMovimiento) 0 else 200

internal enum class FaseEscaneo(val color: Int, val mensaje: String) {
    LEYENDO(PaletaOscura.acento, "Leyendo QR y Bluetooth"),
    CORRECTO(PaletaOscura.confirmacion, "QR y Bluetooth leídos"),
    ERROR(PaletaOscura.error, "No se pudo completar la lectura");

    fun pulsa(reducirMovimiento: Boolean) = this == LEYENDO && !reducirMovimiento
}

internal const val DURACION_RESULTADO_ESCANEO_MS = 700L

internal fun faseEscaneoDeLaboratorio(actual: FaseEscaneo?, faseMarcacion: String): FaseEscaneo? = when {
    faseMarcacion == "listening" -> FaseEscaneo.LEYENDO
    actual != FaseEscaneo.LEYENDO -> null
    faseMarcacion == "accepted" -> FaseEscaneo.CORRECTO
    faseMarcacion in listOf("retry", "assisted", "bloqueada") -> FaseEscaneo.ERROR
    else -> null
}

internal fun colorResultado(tono: TonoResultado): Int = when (tono) {
    TonoResultado.CONFIRMACION -> PaletaOscura.confirmacion
    TonoResultado.ERROR -> PaletaOscura.error
    TonoResultado.OBSERVACION, TonoResultado.PENDIENTE -> PaletaOscura.acento
    TonoResultado.AVISO -> PaletaOscura.primario
}

internal fun contrasteSrgb(primero: Int, segundo: Int): Double {
    fun luminancia(color: Int): Double {
        fun canal(desplazamiento: Int): Double {
            val valor = (color shr desplazamiento and 255) / 255.0
            return if (valor <= 0.04045) valor / 12.92 else ((valor + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * canal(16) + 0.7152 * canal(8) + 0.0722 * canal(0)
    }
    val primera = luminancia(primero)
    val segunda = luminancia(segundo)
    return (maxOf(primera, segunda) + 0.05) / (minOf(primera, segunda) + 0.05)
}

internal fun mezclarSrgb(frente: Int, fondo: Int, alfa: Float): Int {
    val a = alfa.coerceIn(0f, 1f)
    fun canal(desplazamiento: Int): Int {
        val fg = frente shr desplazamiento and 255
        val bg = fondo shr desplazamiento and 255
        return (bg + (fg - bg) * a).roundToInt().coerceIn(0, 255)
    }
    return (canal(16) shl 16) or (canal(8) shl 8) or canal(0)
}

internal object PaletaClara {
    const val fondo = 0xFFFFFF
    const val superficie = 0xF9FAFB
    const val texto = 0x111827
    const val secundario = 0x6B7280
    const val institucional = 0x0F4C94
    const val primario = 0x0F4C94
    const val enlace = 0x45B5DB
    const val acento = 0xF0901B
    const val confirmacion = 0x45803B
    const val error = 0xDC2626
    const val bordeSuperficie = 0xE5E7EB
}

internal data class GeometriaGota(val escalaX: Float, val escalaY: Float)

internal fun pestanaDestinoDeArrastre(fraccion: Float, derechaAIzquierda: Boolean): Boolean =
    (fraccion >= 0.5f).xor(derechaAIzquierda)

internal data class DesfaseOptico(val xDp: Float, val yDp: Float)

internal object DesfaseOpticoIcono {
    val SOL = DesfaseOptico(0f, 0f)
    val LUNA = DesfaseOptico(1.0f, -0.5f)
    val VOLVER = DesfaseOptico(-0.75f, 0f)
}

internal object TamanoIconoPestana {
    const val QR = 15f
    const val PERFIL = 18f
    const val TEXTO_SP = 16f
}

internal object PaletaGlassTabs {
    const val pistaClara = 0xF1F3F5
    const val pastillaClara = 0xFFFFFF
    const val activoClaro = PaletaClara.texto
    const val inactivoClaro = 0x526071
    const val pistaOscura = 0x0B2D5B
    const val pastillaOscura = 0x163864
    const val activoOscuro = PaletaOscura.texto
    const val inactivoOscuro = PaletaOscura.secundario
}

internal fun anchoOpcionEnPista(
    totalOpciones: Int,
    anchoTotalPx: Float,
    rellenoPx: Float,
    separacionPx: Float,
): Float = ((anchoTotalPx - 2f * rellenoPx - separacionPx * (totalOpciones - 1)) / totalOpciones).coerceAtLeast(1f)

internal fun centroOpcionEnPista(
    indice: Int,
    totalOpciones: Int,
    anchoTotalPx: Float,
    rellenoPx: Float,
    separacionPx: Float,
    derechaAIzquierda: Boolean,
): Float {
    val anchoOpcion = anchoOpcionEnPista(totalOpciones, anchoTotalPx, rellenoPx, separacionPx)
    val indiceVisual = if (derechaAIzquierda) totalOpciones - 1 - indice else indice
    return rellenoPx + indiceVisual * (anchoOpcion + separacionPx) + anchoOpcion / 2f
}

internal fun geometriaLenteTabs(progresoApertura: Float, reducirMovimiento: Boolean): GeometriaGota {
    if (reducirMovimiento) return GeometriaGota(1f, 1f)
    val t = progresoApertura.coerceIn(0f, 1f)
    return GeometriaGota(escalaX = 1f + 0.12f * t, escalaY = 1f + 0.35f * t)
}

internal fun escarchaLenteTabs(progresoApertura: Float): Float {
    val t = progresoApertura.coerceIn(0f, 1f)
    return (1f - t).toDouble().pow(2.2).toFloat()
}

internal fun margenLenteTabsDp(anchoOpcionDp: Float, altoOpcionDp: Float): DesfaseOptico =
    DesfaseOptico(
        xDp = anchoOpcionDp * 0.06f + 12f,
        yDp = altoOpcionDp * 0.175f + 18f,
    )

internal enum class MaterialCristal { CLARO, TENIDO }

internal enum class TonoBotonCristal(val material: MaterialCristal) {
    PRIMARIO(MaterialCristal.TENIDO),
    ACENTO(MaterialCristal.TENIDO),
    CLARO(MaterialCristal.CLARO),
}

internal fun alfaTinteBotonCristal(
    tono: TonoBotonCristal,
    oscuro: Boolean,
    api33OMas: Boolean,
    reducirTransparencia: Boolean,
): Float = when {
    reducirTransparencia -> when (tono) {
        TonoBotonCristal.PRIMARIO, TonoBotonCristal.ACENTO -> 1f
        TonoBotonCristal.CLARO -> if (oscuro) 0.92f else 0.96f
    }
    api33OMas -> when (tono) {
        TonoBotonCristal.PRIMARIO -> if (oscuro) 0.74f else 0.54f
        TonoBotonCristal.ACENTO -> if (oscuro) 0.76f else 0.58f
        TonoBotonCristal.CLARO -> if (oscuro) 0.10f else 0.36f
    }
    else -> when (tono) {
        TonoBotonCristal.PRIMARIO, TonoBotonCristal.ACENTO -> if (oscuro) 0.90f else 0.86f
        TonoBotonCristal.CLARO -> if (oscuro) 0.14f else 0.62f
    }
}

internal data class DeformacionBotonCristal(
    val escalaX: Float,
    val escalaY: Float,
    val traslacionX: Float,
    val traslacionY: Float,
    val sombra: Float,
)

internal fun bandaElastica(desplazamiento: Float, limite: Float, resistencia: Float = 0.55f): Float {
    if (limite <= 0f || desplazamiento == 0f) return 0f
    return sign(desplazamiento) * limite * (1f - 1f / (abs(desplazamiento) * resistencia / limite + 1f))
}

internal fun deformacionBotonCristal(
    presion: Float,
    arrastreX: Float,
    arrastreY: Float,
    anchoPx: Float,
    altoPx: Float,
    densidad: Float,
    reducirMovimiento: Boolean,
): DeformacionBotonCristal {
    if (reducirMovimiento) {
        return DeformacionBotonCristal(1f, 1f, 0f, 0f, 4f)
    }
    val p = presion.coerceIn(0f, 1f)
    val anchoSeguro = anchoPx.coerceAtLeast(1f)
    val altoSeguro = altoPx.coerceAtLeast(1f)
    val crecimientoMaximo = 12f * densidad
    val base = 1f + minOf(0.08f, crecimientoMaximo / maxOf(anchoSeguro, altoSeguro)) * p
    val limite = 10f * densidad
    val tx = bandaElastica(arrastreX, limite)
    val ty = bandaElastica(arrastreY, limite)
    val estiraX = (0.5f * abs(tx) / anchoSeguro).coerceIn(0f, 0.22f)
    val estiraY = (0.5f * abs(ty) / altoSeguro).coerceIn(0f, 0.22f)
    val factorX = (1f + estiraX) / sqrt(1f + estiraY)
    val factorY = (1f + estiraY) / sqrt(1f + estiraX)
    return DeformacionBotonCristal(
        escalaX = base * factorX,
        escalaY = base * factorY,
        traslacionX = tx,
        traslacionY = ty,
        sombra = 6f + 4f * p,
    )
}

internal fun mesesParaPrecargar(mesVisible: MesPerfil): List<MesPerfil> =
    listOfNotNull(mesVisible.desplazar(-1), mesVisible.desplazar(1))

internal object PaletaSwitchTema {
    const val pistaClara = 0x5E6D82
    const val perillaClara = 0xFFFFFF
    const val textoClaro = 0xFFFFFF
    const val iconoSolClaro = PaletaClara.institucional
    const val pistaOscura = 0x162235
    const val perillaOscura = 0x24344D
    const val textoOscuro = PaletaOscura.secundario
    const val iconoLunaOscuro = 0xFFFFFF
}

internal fun geometriaLenteSwitch(progresoApertura: Float, reducirMovimiento: Boolean): GeometriaGota {
    if (reducirMovimiento) return GeometriaGota(1f, 1f)
    val t = progresoApertura.coerceIn(0f, 1f)
    val escala = 1f + 0.55f * t
    return GeometriaGota(escalaX = escala, escalaY = escala)
}

internal fun margenLenteSwitchDp(anchoPerillaDp: Float, altoPerillaDp: Float): DesfaseOptico =
    DesfaseOptico(
        xDp = anchoPerillaDp * 0.275f + 14f,
        yDp = altoPerillaDp * 0.275f + 18f,
    )

internal fun destinoSwitchPorGesto(
    actual: Boolean,
    movido: Boolean,
    posicionFinal: Float,
    velocidadPxMs: Float,
    derechaAIzquierda: Boolean,
): Boolean {
    if (!movido) return !actual
    val velocidadVisual = if (derechaAIzquierda) -velocidadPxMs else velocidadPxMs
    if (abs(velocidadVisual) >= 0.11f) return velocidadVisual > 0f
    return (posicionFinal > 0.5f).xor(derechaAIzquierda)
}
