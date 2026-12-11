package dev.municipal.blelab.core

import java.nio.ByteBuffer
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalEncodingApi::class)
object ProductionEvidence {
    const val SERVICE_UUID = "A60C6017-68BD-491A-AD3D-0B0294B6A2CC"
    const val ATTEMPT_MS = 15_000L
    const val BLE_BYTES = 10
    private const val QR_BYTES = 16
    private const val MAX_STEP = 16_893_486_718L
    private val identifier = Regex("[a-z0-9][a-z0-9_-]{0,31}")
    private val window = Regex("[1-9][0-9]{0,10}")
    private val base64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
    private val commitmentLabel = "asis-ble-commit-v3".encodeToByteArray()

    data class Frame(val text: String, val ble: ByteArray)

    class Qr internal constructor(val step: Long, private val marks: List<ByteArray>) {
        fun match(ble: ByteArray, qrMillis: Long, bleMillis: Long): Long? {
            if (ble.size != BLE_BYTES || qrMillis !in 0..ATTEMPT_MS || bleMillis !in 0..ATTEMPT_MS) return null
            return (-1..1).firstOrNull { offset ->
                (offset >= 0 || bleMillis <= qrMillis) && (offset <= 0 || bleMillis >= qrMillis) &&
                    MessageDigest.isEqual(marks[offset + 1], commitment(step + offset, ble))
            }?.let { step + it }
        }
    }

    fun parse(text: String): Qr? {
        if (text.length > 172) return null
        val fields = text.split('|')
        if (fields.size != 8 || fields[0] != "v3" || !identifier.matches(fields[1]) ||
            !identifier.matches(fields[2]) || !window.matches(fields[3])
        ) return null
        val step = fields[3].toLong()
        if (step !in 1..MAX_STEP || decode(fields[7], QR_BYTES) == null) return null
        val marks = (4..6).map { decode(fields[it], QR_BYTES) ?: return null }
        return Qr(step, marks)
    }

    fun frame(kiosk: String, keyId: String, step: Long, previous: ByteArray, current: ByteArray, next: ByteArray): Frame {
        require(identifier.matches(kiosk) && identifier.matches(keyId) && step in 1..MAX_STEP)
        require(listOf(previous, current, next).all { it.size == 32 })
        val codes = listOf(previous, current, next).mapIndexed { index, root ->
            hmac(hmac(root, "asis-ble-v3".encodeToByteArray()), counter(step + index - 1)).copyOf(BLE_BYTES)
        }
        val marks = codes.mapIndexed { index, code -> encode(commitment(step + index - 1, code)) }
        val prefix = (listOf("v3", kiosk, keyId, step.toString()) + marks).joinToString("|")
        val tag = hmac(hmac(current, "asis-qr-v3".encodeToByteArray()), prefix.encodeToByteArray()).copyOf(QR_BYTES)
        return Frame("$prefix|${encode(tag)}", codes[1])
    }

    fun encode(bytes: ByteArray): String = base64.encode(bytes)

    fun decode(text: String, bytes: Int): ByteArray? {
        if (text.length != (bytes * 8 + 5) / 6) return null
        return try {
            base64.decode(text).takeIf { it.size == bytes && encode(it) == text }
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun counter(step: Long): ByteArray = ByteBuffer.allocate(Long.SIZE_BYTES).putLong(step).array()

    private fun commitment(step: Long, ble: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(commitmentLabel + counter(step) + ble).copyOf(QR_BYTES)

    private fun hmac(key: ByteArray, input: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").run {
        init(SecretKeySpec(key, "HmacSHA256"))
        doFinal(input)
    }
}
