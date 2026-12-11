package dev.municipal.blelab.production

import androidx.compose.runtime.Immutable
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

private val zonaMunicipal = TimeZone.getTimeZone("America/Argentina/Catamarca")
private val zonaUtc = TimeZone.getTimeZone("UTC")
private val meses = listOf("Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio", "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre")
private val formatoHora = Regex("(?:[01][0-9]|2[0-3]):[0-5][0-9]")

@Immutable
internal data class MesPerfil(val anio: Int, val numero: Int) {
    init { require(numero in 1..12) }

    val clave: String get() = String.format(Locale.ROOT, "%04d-%02d", anio, numero)
    val titulo: String get() = "${meses[numero - 1]} de $anio"

    fun desplazar(meses: Int): MesPerfil? = (numero + meses).takeIf { it in 1..12 }?.let { MesPerfil(anio, it) }
    fun fecha(dia: Int): String = "$clave-${dia.toString().padStart(2, '0')}"
}

internal enum class EstadoAsistencia(val codigo: String, val titulo: String) {
    CORRECTA("asistencia_correcta", "Asistencia correcta"),
    TARDANZA("tardanza", "Tardanza"),
    AUSENCIA("ausencia", "Ausencia"),
}

internal enum class EstadoLicencia(val codigo: String, val titulo: String) {
    PENDIENTE("pendiente", "Pendiente"),
    APROBADA("aprobada", "Aprobada"),
    RECHAZADA("rechazada", "Rechazada"),
    CANCELADA("cancelada", "Cancelada"),
    DESCONOCIDA("", "Estado no disponible"),
}

@Immutable
internal data class AsistenciaDiaria(
    val fecha: String, val estado: EstadoAsistencia?, val feriado: String? = null,
    val entrada: String? = null, val salida: String? = null,
)

@Immutable
internal data class SolicitudLicencia(val id: String, val tipo: String, val desde: String, val hasta: String, val estado: EstadoLicencia)

@Immutable
internal data class DiaPerfil(
    val fecha: String, val numero: Int, val futuro: Boolean, val finDeSemana: Boolean,
    val estado: EstadoAsistencia?, val feriado: String?, val licencias: List<String>, val entrada: String?, val salida: String?,
) {
    val condiciones: List<String> get() = buildList {
        if (finDeSemana) add("Fin de semana")
        if (feriado != null) add("Feriado: $feriado")
        licencias.forEach { add("Licencia aprobada: $it") }
    }

    val situacion: String get() = estado?.titulo ?: if (futuro) "Fecha futura" else "Sin datos de asistencia"
}

internal fun fechaMunicipal(ahora: Long = System.currentTimeMillis()): String = formatoFecha("yyyy-MM-dd", zonaMunicipal).format(Date(ahora))

internal fun fechaLegible(fecha: String): String = "${fecha.substring(8, 10)}/${fecha.substring(5, 7)}/${fecha.take(4)}"

internal fun calendarioDeMes(
    mes: MesPerfil, hoy: String, registros: List<AsistenciaDiaria>, licencias: List<SolicitudLicencia>,
): List<List<DiaPerfil?>> {
    val mesCivil = GregorianCalendar(zonaUtc).apply {
        clear()
        set(mes.anio, mes.numero - 1, 1)
    }
    val inicio = (mesCivil[Calendar.DAY_OF_WEEK] + 5) % 7
    val cantidad = mesCivil.getActualMaximum(Calendar.DAY_OF_MONTH)
    val asistencia = registros.associateBy { it.fecha }
    val aprobadas = licencias.filter { it.estado == EstadoLicencia.APROBADA }
    val celdas = MutableList<DiaPerfil?>(inicio) { null }
    for (numero in 1..cantidad) {
        val fecha = mes.fecha(numero)
        val registro = asistencia[fecha]
        val futuro = fecha > hoy
        celdas += DiaPerfil(fecha, numero, futuro, (inicio + numero - 1) % 7 >= 5,
            registro?.estado.takeUnless { futuro }, registro?.feriado,
            aprobadas.filter { fecha in it.desde..it.hasta }.map { it.tipo }.distinct(),
            registro?.entrada.takeUnless { futuro }, registro?.salida.takeUnless { futuro })
    }
    while (celdas.size % 7 != 0) celdas.add(null)
    return celdas.chunked(7)
}

internal fun leerAsistenciaPerfil(datos: Map<String, Any?>, mes: MesPerfil): List<AsistenciaDiaria> =
    leerFilas(datos, "dias").map { fila ->
        val fecha = validarFecha(fila["fecha"])
        if (!fecha.startsWith("${mes.clave}-")) respuestaInvalida()
        AsistenciaDiaria(fecha, EstadoAsistencia.entries.firstOrNull { it.codigo == fila["estado"] },
            (fila["feriado"] as? String)?.trim()?.takeIf { it.isNotEmpty() }, hora(fila["entrada"]), hora(fila["salida"]))
    }.also { if (it.distinctBy(AsistenciaDiaria::fecha).size != it.size) respuestaInvalida() }

internal fun leerLicenciasPerfil(datos: Map<String, Any?>): List<SolicitudLicencia> =
    leerFilas(datos, "licencias").map { fila ->
        val id = texto(fila["id"])
        val tipo = texto(fila["tipo"])
        val desde = validarFecha(fila["desde"])
        val hasta = validarFecha(fila["hasta"])
        if (desde > hasta) respuestaInvalida()
        SolicitudLicencia(id, tipo, desde, hasta,
            EstadoLicencia.entries.firstOrNull { it.codigo == fila["estado"] } ?: EstadoLicencia.DESCONOCIDA)
    }.also { if (it.distinctBy(SolicitudLicencia::id).size != it.size) respuestaInvalida() }
        .sortedWith(compareByDescending<SolicitudLicencia> { it.desde }.thenBy { it.id })

internal fun asistenciaDeDemostracion(mes: MesPerfil): List<AsistenciaDiaria> =
    calendarioDeMes(mes, mes.fecha(31), emptyList(), licenciasDeDemostracion(mes.anio)).flatten().filterNotNull().map { dia ->
        when {
            dia.numero == 12 -> AsistenciaDiaria(dia.fecha, null, "Feriado de ejemplo")
            dia.finDeSemana || dia.licencias.isNotEmpty() -> AsistenciaDiaria(dia.fecha, null)
            dia.numero % 7 == 0 -> AsistenciaDiaria(dia.fecha, EstadoAsistencia.AUSENCIA)
            dia.numero % 4 == 0 -> AsistenciaDiaria(dia.fecha, EstadoAsistencia.TARDANZA, entrada = "08:19", salida = "14:00")
            else -> AsistenciaDiaria(dia.fecha, EstadoAsistencia.CORRECTA, entrada = "07:56", salida = "14:03")
        }
    }

internal fun licenciasDeDemostracion(anio: Int): List<SolicitudLicencia> = listOf(
    SolicitudLicencia("4", "Licencia anual", "$anio-12-15", "$anio-12-17", EstadoLicencia.APROBADA),
    SolicitudLicencia("3", "Licencia personal", "$anio-11-23", "$anio-11-24", EstadoLicencia.RECHAZADA),
    SolicitudLicencia("2", "Licencia por estudio", "$anio-08-08", "$anio-08-09", EstadoLicencia.PENDIENTE),
    SolicitudLicencia("1", "Licencia anual", "$anio-01-15", "$anio-01-17", EstadoLicencia.APROBADA),
)

private fun formatoFecha(patron: String, zona: TimeZone) = SimpleDateFormat(patron, Locale.ROOT).apply {
    timeZone = zona
    isLenient = false
}

private fun leerFilas(datos: Map<String, Any?>, campo: String): List<Map<*, *>> =
    (datos[campo] as? List<*>)?.map { it as? Map<*, *> ?: respuestaInvalida() } ?: respuestaInvalida()

private fun validarFecha(valor: Any?): String {
    val fecha = texto(valor)
    val formato = formatoFecha("yyyy-MM-dd", zonaUtc)
    val dia = runCatching { formato.parse(fecha) }.getOrNull() ?: respuestaInvalida()
    if (formato.format(dia) != fecha) respuestaInvalida()
    return fecha
}

private fun texto(valor: Any?): String = (valor as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: respuestaInvalida()
private fun hora(valor: Any?): String? = (valor as? String)?.takeIf(formatoHora::matches)
private fun respuestaInvalida(): Nothing = throw ErrorAsistencia("respuesta_invalida")
