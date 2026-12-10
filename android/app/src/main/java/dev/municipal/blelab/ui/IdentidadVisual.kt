package dev.municipal.blelab.ui

import dev.municipal.blelab.production.DiaPerfil
import dev.municipal.blelab.production.EstadoAsistencia
import kotlin.math.pow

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

internal data class RelieveBoton(val escala: Float, val descenso: Float, val sombra: Float)

internal fun relieveBoton(presion: Float, reducirMovimiento: Boolean): RelieveBoton {
    val movimiento = if (reducirMovimiento) 0f else presion
    return RelieveBoton(escala = 1f - 0.032f * movimiento, descenso = 2f * movimiento, sombra = 8f - 6f * presion)
}

internal object PaletaBarraClara {
    const val fondo = 0xFFFFFF
    const val activo = PaletaOscura.fondo
    const val inactivo = 0x526071
    const val borde = 0xCBD5E1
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

internal fun posicionGotaNavegacion(muestraPerfil: Boolean, derechaAIzquierda: Boolean): Float =
    if (muestraPerfil.xor(derechaAIzquierda)) 0.75f else 0.25f

internal fun geometriaGotaNavegacion(activa: Boolean, reducirMovimiento: Boolean): GeometriaGota =
    if (activa && !reducirMovimiento) GeometriaGota(1.22f, 1.28f) else GeometriaGota(1f, 1f)

internal fun deformacionGotaPorVelocidad(
    velocidadNormalizada: Float,
    arrastrando: Boolean,
    reducirMovimiento: Boolean,
): GeometriaGota {
    if (reducirMovimiento) return GeometriaGota(1f, 1f)
    if (arrastrando) return GeometriaGota(1.16f, 1.18f)
    val impulso = (kotlin.math.abs(velocidadNormalizada) / 3.2f).coerceIn(0f, 1f)
    val curva = impulso * (2f - impulso)
    return GeometriaGota(
        escalaX = 1f + 0.18f * curva,
        escalaY = 1f + 0.14f * curva,
    )
}

internal fun pestanaDestinoDeArrastre(fraccion: Float, derechaAIzquierda: Boolean): Boolean =
    (fraccion >= 0.5f).xor(derechaAIzquierda)
