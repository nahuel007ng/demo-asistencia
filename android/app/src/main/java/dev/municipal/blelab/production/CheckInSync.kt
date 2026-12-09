package dev.municipal.blelab.production

import java.io.IOException

enum class CheckInState(val message: String) {
    PENDING("Pendiente de sincronización"),
    ACCEPTED("Marcación registrada"),
    OBSERVED("Marcación registrada con observación"),
    REVIEW("Marcación en revisión"),
    REJECTED("Marcación rechazada"),
}

data class PendingCheckIn(
    val id: String,
    val action: String,
    val jws: String?,
    val state: CheckInState = CheckInState.PENDING,
    val serverId: String? = null,
    val nextAttempt: Long = 0,
    val failures: Int = 0,
    val fechaCaptura: Long? = null,
)

internal interface CheckInJournal {
    fun records(): List<PendingCheckIn>
    fun save(event: PendingCheckIn)
}

internal data class RemoteReceipt(
    val decision: String,
    val checkinId: String? = null,
    val retryAfterMillis: Long = 0,
)

private val formatoIdentificadorMarcacion = Regex("[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")

internal fun interpretarRecibo(respuesta: RespuestaAsistencia, evento: String, consulta: Boolean): RemoteReceipt {
    val codigo = respuesta.datos["code"] as? String
    if (respuesta.estado == 401 && codigo == "sesion_invalida") return RemoteReceipt(codigo)
    if (respuesta.estado in setOf(400, 403, 409, 415) && !codigo.isNullOrBlank()) return RemoteReceipt("rechazada")
    val reintentar = RemoteReceipt("retry", retryAfterMillis = respuesta.esperaMilisegundos)
    if (respuesta.datos["event_id"] != evento) return reintentar
    val decision = respuesta.datos["decision"] as? String ?: return reintentar
    val confirmado = decision in setOf("aceptada", "aceptada_con_observacion")
    val estadoEnvio = when (decision) {
        "aceptada", "aceptada_con_observacion" -> 201
        "en_revision" -> 202
        "rechazada" -> 422
        else -> return reintentar
    }
    val esperado = if (consulta) 200 else estadoEnvio
    val marcacion = respuesta.datos["checkin_id"] as? String
    if (respuesta.estado != esperado || confirmado != (marcacion != null) ||
        marcacion != null && !formatoIdentificadorMarcacion.matches(marcacion)) return reintentar
    return RemoteReceipt(decision, marcacion)
}

internal fun interface CheckInTransport {
    fun request(token: String, event: PendingCheckIn): RemoteReceipt
}

internal class CheckInSync(private val journal: CheckInJournal, private val transport: CheckInTransport) {
    fun sync(token: String, clock: () -> Long = System::currentTimeMillis): Boolean {
        for (record in journal.records()) {
            if (record.nextAttempt > clock() || record.state !in setOf(CheckInState.PENDING, CheckInState.REVIEW)) continue
            val reply = try {
                transport.request(token, record)
            } catch (_: IOException) {
                RemoteReceipt("retry")
            }
            if (reply.decision == "sesion_invalida") return false
            val now = clock()
            val state = when (reply.decision) {
                "aceptada" -> CheckInState.ACCEPTED
                "aceptada_con_observacion" -> CheckInState.OBSERVED
                "en_revision" -> CheckInState.REVIEW
                "rechazada" -> CheckInState.REJECTED
                else -> {
                    val backoff = 5_000L shl record.failures.coerceIn(0, 8)
                    journal.save(record.copy(
                        nextAttempt = now + maxOf(backoff, reply.retryAfterMillis),
                        failures = (record.failures + 1).coerceAtMost(8),
                    ))
                    if (reply.retryAfterMillis > 0) {
                        val next = now + reply.retryAfterMillis
                        journal.records().filter { it.id != record.id && it.nextAttempt < next &&
                            (it.state == CheckInState.PENDING || it.state == CheckInState.REVIEW)
                        }.forEach { journal.save(it.copy(nextAttempt = next)) }
                        return true
                    }
                    continue
                }
            }
            journal.save(record.copy(jws = null, state = state, serverId = reply.checkinId, failures = 0,
                nextAttempt = if (state == CheckInState.REVIEW) now + 60_000 else 0))
        }
        return true
    }
}
