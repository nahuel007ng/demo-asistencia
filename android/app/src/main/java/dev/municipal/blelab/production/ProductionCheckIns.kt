package dev.municipal.blelab.production

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import dev.municipal.blelab.core.CapturedEvidence
import dev.municipal.blelab.core.ProductionEvidence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URL
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.HttpsURLConnection

data class ProductionAgent(
    val accountId: String,
    val keyId: String,
    val token: suspend (forceRefresh: Boolean) -> String?,
)

class ProductionCheckIns(context: Context, url: URL, private val audience: String, agent: ProductionAgent) {
    private val suffix = ProductionEvidence.encode(
        MessageDigest.getInstance("SHA-256").digest("$audience\u0000${agent.accountId}".encodeToByteArray()),
    )
    private val journal = EncryptedJournal(File(context.noBackupFilesDir, "fichadas/$suffix"), "fichadas.queue.$suffix")
    private val synchronization = CheckInSync(journal, HttpsCheckInTransport(url))
    private val keyMutex = Mutex()
    private val syncMutex = Mutex()
    private val refresh = agent.token
    private val keyId = agent.keyId
    private val keyAlias = "fichadas.sign.$suffix.$keyId"

    init {
        require(agent.accountId.isNotBlank() && audience.isNotBlank())
        require(keyId.matches(Regex("[A-Za-z0-9_-]{1,128}")))
    }

    /** Called by the municipal enrollment flow to register the X.509 SPKI public key. */
    suspend fun enrollmentPublicKey(): ByteArray = withContext(Dispatchers.IO) {
        keyMutex.withLock {
            val store = keyStore()
            val existing = store.getCertificate(keyAlias)?.publicKey
            (existing ?: KeyPairGenerator.getInstance("EC", "AndroidKeyStore").run {
                initialize(KeyGenParameterSpec.Builder(keyAlias, KeyProperties.PURPOSE_SIGN)
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .build())
                generateKeyPair().public
            }).encoded
        }
    }

    suspend fun enqueue(action: String, evidence: CapturedEvidence, capturedAt: Long): PendingCheckIn =
        withContext(Dispatchers.IO + NonCancellable) {
            keyMutex.withLock {
                require(action == "entrada" || action == "salida")
                val id = UUID.randomUUID().toString()
                val header = JSONObject().put("alg", "ES256").put("typ", "asistencia.fichada.v1").put("kid", keyId)
                val date = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
                    .apply { timeZone = TimeZone.getTimeZone("UTC") }
                val payload = JSONObject().put("aud", audience).put("event_id", id).put("action", action)
                    .put("captured_at", date.format(Date(capturedAt)))
                    .put("evidence", JSONObject().put("qr", evidence.qr).put("ble_code", evidence.ble)
                        .put("qr_elapsed_ms", evidence.qrMillis).put("ble_elapsed_ms", evidence.bleMillis))
                val input = listOf(header, payload).joinToString(".") {
                    ProductionEvidence.encode(it.toString().encodeToByteArray())
                }
                val privateKey = keyStore().getKey(keyAlias, null) as? PrivateKey
                    ?: throw IllegalStateException("Instalación sin clave registrada")
                val signature = Signature.getInstance("SHA256withECDSA").run {
                    initSign(privateKey)
                    update(input.encodeToByteArray())
                    rawSignature(sign())
                }
                PendingCheckIn(id, action, "$input.${ProductionEvidence.encode(signature)}").also(journal::save)
            }
        }

    suspend fun synchronize(): List<PendingCheckIn> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            if (journal.records().any { it.state == CheckInState.PENDING || it.state == CheckInState.REVIEW }) {
                refresh(false)?.let { token ->
                    if (!synchronization.sync(token)) {
                        refresh(true)?.let { retry -> synchronization.sync(retry) }
                    }
                }
            }
            journal.records().asReversed()
        }
    }

    private fun rawSignature(der: ByteArray): ByteArray {
        require(der.size in 8..72 && der[0] == 0x30.toByte() && der[1].toInt() == der.size - 2)
        val raw = ByteArray(64)
        var offset = 2
        repeat(2) { index ->
            require(offset + 2 <= der.size && der[offset++] == 0x02.toByte())
            val size = der[offset++].toInt()
            require(size in 1..33 && offset + size <= der.size)
            val padding = if (size == 33) 1 else 0
            require(padding == 0 || der[offset] == 0.toByte())
            der.copyInto(raw, index * 32 + 32 - size + padding, offset + padding, offset + size)
            offset += size
        }
        require(offset == der.size)
        return raw
    }
}

private fun keyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

private class EncryptedJournal(private val path: File, private val alias: String) : CheckInJournal {
    @Synchronized
    override fun records(): List<PendingCheckIn> {
        val files = path.listFiles()?.filter { it.name.endsWith(".evt") || it.name.endsWith(".evt.bak") }
            ?: emptyList()
        return files.map { it.name.removeSuffix(".bak") }.distinct().map { name ->
            val data = AtomicFile(File(path, name)).readFully()
            require(data.size >= 28)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data.copyOfRange(0, 12)))
            cipher.updateAAD(name.encodeToByteArray())
            val record = JSONObject(cipher.doFinal(data, 12, data.size - 12).decodeToString())
            PendingCheckIn(record.getString("id"), record.getString("action"), record.optString("jws").ifEmpty { null },
                CheckInState.valueOf(record.getString("state")), record.optString("serverId").ifEmpty { null },
                record.getLong("nextAttempt"), record.getInt("failures"))
        }.sortedBy { files.firstOrNull { file -> file.name.startsWith(it.id) }?.lastModified() }
    }

    @Synchronized
    override fun save(event: PendingCheckIn) {
        check(path.isDirectory || path.mkdirs())
        val file = AtomicFile(File(path, "${event.id}.evt"))
        val content = JSONObject().put("id", event.id).put("action", event.action).put("jws", event.jws)
            .put("state", event.state.name).put("serverId", event.serverId)
            .put("nextAttempt", event.nextAttempt).put("failures", event.failures)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD("${event.id}.evt".encodeToByteArray())
        val data = cipher.iv + cipher.doFinal(content.toString().encodeToByteArray())
        val stream = file.startWrite()
        try {
            stream.write(data)
            stream.fd.sync()
            file.finishWrite(stream)
        } catch (failure: Exception) {
            file.failWrite(stream)
            throw failure
        }
    }

    private fun key(): SecretKey = (keyStore().getKey(alias, null) as? SecretKey)
        ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build())
            generateKey()
        }
}

private class HttpsCheckInTransport(private val base: URL) : CheckInTransport {
    init {
        require(base.protocol == "https" && !base.host.isNullOrBlank() && base.userInfo == null &&
            base.query == null && base.ref == null && base.path in setOf("", "/"))
    }

    override fun request(token: String, event: PendingCheckIn): RemoteReceipt {
        val jws = event.jws
        val path = "/v1/fichadas" + if (jws == null) "/${event.id}" else ""
        val connection = URL(base, path).openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.requestMethod = if (jws == null) "GET" else "POST"
            connection.setRequestProperty("Authorization", "Bearer $token")
            if (jws != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(JSONObject().put("jws", jws).toString().encodeToByteArray()) }
            }
            val status = connection.responseCode
            if (status == 401) return RemoteReceipt("sesion_invalida")
            if (status == 429 || status >= 500) return RemoteReceipt("retry", retryAfterMillis = retryDelay(connection))
            if (status in setOf(400, 403, 409)) return RemoteReceipt("rechazada")
            if (status !in setOf(200, 201, 202, 422)) return RemoteReceipt("retry")
            val stream = if (status < 400) connection.inputStream else connection.errorStream ?: throw IOException()
            val raw = stream.use { it.bufferedReader().readLinesBounded() }
            return try {
                val receipt = JSONObject(raw)
                val id = receipt.optString("checkin_id").ifEmpty { null }
                val decision = receipt.getString("decision")
                if (receipt.getString("event_id") != event.id ||
                    decision in setOf("aceptada", "aceptada_con_observacion") && id == null
                ) RemoteReceipt("retry")
                else RemoteReceipt(decision, id)
            } catch (_: org.json.JSONException) {
                RemoteReceipt("retry")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun retryDelay(connection: HttpsURLConnection): Long {
        val value = connection.getHeaderField("Retry-After") ?: return 0
        val seconds = value.toLongOrNull()
        if (seconds != null) return seconds.coerceIn(0, 7 * 86_400) * 1000
        val date = connection.getHeaderFieldDate("Retry-After", 0)
        return (date - System.currentTimeMillis()).coerceIn(0, 7 * 86_400_000L)
    }

    private fun java.io.Reader.readLinesBounded(): String {
        val buffer = CharArray(4096)
        val result = StringBuilder()
        while (true) {
            val length = read(buffer)
            if (length < 0) return result.toString()
            if (result.length + length > 16_384) throw IOException("Respuesta demasiado grande")
            result.append(buffer, 0, length)
        }
    }
}
