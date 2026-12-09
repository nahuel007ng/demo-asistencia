package dev.municipal.blelab.production

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CheckInSyncTest {
    @Test
    fun replayAfterLosingTheResponseUsesTheOriginalSignedEvent() {
        val records = linkedMapOf<String, PendingCheckIn>()
        val journal = object : CheckInJournal {
            override fun records() = records.values.toList()
            override fun save(event: PendingCheckIn) { records[event.id] = event }
        }
        val sent = mutableListOf<String>()
        val service = CheckInTransport { _, event ->
            sent += requireNotNull(event.jws)
            if (sent.size == 1) throw java.io.IOException("lost response")
            RemoteReceipt("aceptada", "server-id")
        }
        val event = PendingCheckIn("our-id", "entrada", "signed-event", fechaCaptura = 500L)
        journal.save(event)
        CheckInSync(journal, service).sync("token") { 1_000 }
        assertEquals("signed-event", records.getValue(event.id).jws)
        CheckInSync(journal, service).sync("renewed-token") { 20_000 }
        assertEquals(listOf("signed-event", "signed-event"), sent)
        assertEquals(CheckInState.ACCEPTED, records.getValue(event.id).state)
        assertNull(records.getValue(event.id).jws)
        assertEquals(500L, records.getValue(event.id).fechaCaptura)
    }

    @Test
    fun honorsRetryAfterAndKeepsPollingEventsUnderReview() {
        val events = mutableMapOf("id" to PendingCheckIn("id", "salida", "signed"))
        val journal = object : CheckInJournal {
            override fun records() = events.values.toList()
            override fun save(event: PendingCheckIn) { events[event.id] = event }
        }
        val operations = mutableListOf<String>()
        val sync = CheckInSync(journal, CheckInTransport { _, event ->
            operations += if (event.jws == null) "GET" else "POST"
            when (operations.size) {
                1 -> RemoteReceipt("retry", retryAfterMillis = 45_000)
                2 -> RemoteReceipt("en_revision")
                else -> RemoteReceipt("aceptada_con_observacion", "checkin")
            }
        })
        sync.sync("token") { 0 }
        sync.sync("token") { 44_999 }
        assertEquals(listOf("POST"), operations)
        sync.sync("token") { 45_000 }
        assertEquals(CheckInState.REVIEW, events.getValue("id").state)
        sync.sync("token") { 105_000 }
        assertEquals(listOf("POST", "POST", "GET"), operations)
        assertEquals(CheckInState.OBSERVED, events.getValue("id").state)
    }
}
