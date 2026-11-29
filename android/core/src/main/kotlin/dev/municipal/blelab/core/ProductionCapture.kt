package dev.municipal.blelab.core

data class CapturedEvidence(val qr: String, val ble: String, val qrMillis: Long, val bleMillis: Long)

class ProductionCapture {
    private data class Reading(val code: ByteArray, val millis: Long)

    private var qr: ProductionEvidence.Qr? = null
    private var qrText = ""
    private var qrMillis = 0L
    private val readings = LinkedHashMap<String, Reading>()
    private var complete = false

    fun onQr(text: String, elapsedMillis: Long): CapturedEvidence? {
        if (complete || elapsedMillis !in 0..ProductionEvidence.ATTEMPT_MS) return null
        qr = ProductionEvidence.parse(text) ?: return null
        qrText = text
        qrMillis = elapsedMillis
        return readings.entries.firstNotNullOfOrNull { (encoded, reading) -> match(encoded, reading) }
    }

    fun onBle(code: ByteArray, elapsedMillis: Long): CapturedEvidence? {
        if (complete || code.size != ProductionEvidence.BLE_BYTES ||
            elapsedMillis !in 0..ProductionEvidence.ATTEMPT_MS
        ) return null
        val encoded = ProductionEvidence.encode(code)
        val reading = Reading(code.copyOf(), elapsedMillis)
        if (encoded !in readings) {
            if (readings.size >= 128) readings.remove(readings.keys.first())
            readings[encoded] = reading
        }
        return match(encoded, reading)
    }

    private fun match(encoded: String, reading: Reading): CapturedEvidence? {
        qr?.match(reading.code, qrMillis, reading.millis) ?: return null
        complete = true
        return CapturedEvidence(qrText, encoded, qrMillis, reading.millis)
    }
}
