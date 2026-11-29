package dev.municipal.blelab.production

import java.io.IOException

enum class CheckInState(val message: String) {
    PENDING("Pendiente de sincronización"),
    ACCEPTED("Fichada registrada"),
    OBSERVED("Fichada registrada con observación"),
    REVIEW("Fichada en revisión"),
    REJECTED("Fichada rechazada"),
}

data class PendingCheckIn(
    val id: String,
    val action: String,
    val jws: String?,
    val state: CheckInState = CheckInState.PENDING,
    val serverId: String? = null,
    val nextAttempt: Long = 0,
    val failures: Int = 0,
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
