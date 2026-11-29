package dev.municipal.blelab.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProductionEvidenceTest {
    @Test
    fun captureRetainsReadingsFromThisAttemptAndCompletesOnce() {
        val vector = fixture("production-v3.json")
        val wrong = ProductionEvidence.decode(vector.getString("otherKioskBle"), 10)!!
        val right = ProductionEvidence.decode(vector.getJSONArray("ble").getString(1), 10)!!
        val attempt = ProductionCapture()
        assertNull(attempt.onBle(wrong, 100))
        assertNull(attempt.onBle(right, 112))
        val pair = attempt.onQr(vector.getString("qr"), 200)!!
        assertEquals(112L, pair.bleMillis)
        assertEquals(200L, pair.qrMillis)
        assertNull(attempt.onBle(right, 250))
        assertNull(ProductionCapture().onQr(vector.getString("qr"), 15_001))
    }

    @Test
    fun rotatedFrameMatchesTheSharedVector() {
        val vector = fixture("production-v3.json")
        val step = vector.getLong("window")
        val old = ProductionEvidence.decode(vector.getString("previousSecret"), 32)!!
        val current = ProductionEvidence.decode(vector.getString("currentSecret"), 32)!!
        val qr = ProductionEvidence.frame(vector.getString("kioskId"), vector.getString("keyId"), step, old, current, current)
        assertEquals(vector.getString("qr"), qr.text)
        assertEquals(vector.getJSONArray("ble").getString(1), ProductionEvidence.encode(qr.ble))
    }

    @Test
    fun matchesOnlyTheKioskAndTheOrderOfTheReadings() {
        val vector = fixture("production-v3.json")
        val qr = ProductionEvidence.parse(vector.getString("qr"))!!
        val ble = vector.getJSONArray("ble")
        fun code(index: Int) = ProductionEvidence.decode(ble.getString(index), 10)!!
        assertNull(qr.match(code(0), qrMillis = 1, bleMillis = 3))
        assertEquals(qr.step - 1, qr.match(code(0), qrMillis = 3, bleMillis = 1))
        assertEquals(qr.step + 1, qr.match(code(2), qrMillis = 1, bleMillis = 3))
        assertNull(qr.match(code(2), qrMillis = 1, bleMillis = 15_001))
        assertNull(qr.match(ProductionEvidence.decode(vector.getString("otherKioskBle"), 10)!!, 1, 2))
        assertNull(ProductionEvidence.parse(fixture("simulation.json").getString("qr")))
        assertNull(ProductionEvidence.parse(vector.getString("qr").replace("|120000000|", "|0120000000|")))
    }
}
