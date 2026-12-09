package dev.municipal.blelab.ui

import dev.municipal.blelab.production.CheckInState
import dev.municipal.blelab.production.PendingCheckIn

internal enum class TonoResultado { CONFIRMACION, OBSERVACION, PENDIENTE, AVISO, ERROR }

internal data class ResultadoFichada(val titulo: String, val tono: TonoResultado, val detalle: String? = null) {
    companion object {
        fun laboratorio(fase: String, motivo: String): ResultadoFichada? = when (fase) {
            "accepted" -> ResultadoFichada("Marcación de prueba correcta", TonoResultado.CONFIRMACION, "El QR y la baliza coinciden.")
            "retry" -> ResultadoFichada("No se pudo marcar", TonoResultado.ERROR, "No se detectó un par válido de QR y Bluetooth.")
            "assisted" -> ResultadoFichada("No se pudo marcar", TonoResultado.ERROR,
                "No se detectó un par válido. Pedile al encargado una marcación asistida o volvé a intentar.")
            "bloqueada" -> ResultadoFichada("No se pudo marcar", TonoResultado.ERROR, motivo)
            else -> null
        }

        fun productivo(
            accion: String,
            identificador: String?,
            registros: List<PendingCheckIn>,
            fallo: String? = null,
        ): ResultadoFichada? {
            val movimiento = if (accion == "salida") "Salida" else "Entrada"
            val tituloFallo = "No se pudo registrar la ${movimiento.lowercase()}"
            if (fallo != null) return ResultadoFichada(tituloFallo, TonoResultado.ERROR, fallo)
            val registro = registros.firstOrNull { it.id == identificador } ?: return null
            return when (registro.state) {
                CheckInState.PENDING -> pendiente()
                CheckInState.ACCEPTED, CheckInState.OBSERVED -> when {
                    registro.serverId.isNullOrBlank() -> pendiente()
                    registro.state == CheckInState.OBSERVED ->
                        ResultadoFichada("$movimiento registrada con observación", TonoResultado.OBSERVACION)
                    else -> ResultadoFichada("$movimiento registrada", TonoResultado.CONFIRMACION)
                }
                CheckInState.REVIEW -> ResultadoFichada("Marcación en revisión", TonoResultado.AVISO)
                CheckInState.REJECTED -> ResultadoFichada(tituloFallo, TonoResultado.ERROR, "El sistema municipal rechazó la marcación.")
            }
        }

        private fun pendiente() = ResultadoFichada(
            "Pendiente de sincronización", TonoResultado.PENDIENTE, "La app guardó la marcación para enviarla.",
        )
    }
}
