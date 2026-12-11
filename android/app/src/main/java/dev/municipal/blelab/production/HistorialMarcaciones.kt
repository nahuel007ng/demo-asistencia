package dev.municipal.blelab.production

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal fun marcacionesRecientes(registros: List<PendingCheckIn>, ahora: Long): List<PendingCheckIn> {
    val periodo = (ahora - 168 * 3_600_000L)..ahora
    return registros.filter { it.fechaCaptura?.let(periodo::contains) == true }
        .sortedWith(compareByDescending<PendingCheckIn> { it.fechaCaptura }.thenBy { it.id })
}

internal fun fechaVisible(fecha: Long, zona: TimeZone = TimeZone.getDefault()): String =
    SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.forLanguageTag("es-AR"))
        .apply { timeZone = zona }.format(Date(fecha))
