package dev.municipal.blelab.production

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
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

data class ProductionAgent(
    val accountId: String,
    val keyId: String,
    val token: suspend (forceRefresh: Boolean) -> String?,
    val aliasClaveLocal: String? = null,
)

class ProductionCheckIns(context: Context, url: URL, private val audience: String, agent: ProductionAgent, usarNgrok: Boolean = false) {
    private val suffix = ProductionEvidence.encode(
        MessageDigest.getInstance("SHA-256").digest("$audience\u0000${agent.accountId}".encodeToByteArray()),
    )
    private val journal = EncryptedJournal(File(context.noBackupFilesDir, "fichadas/$suffix"), "fichadas.queue.$suffix")
    private val synchronization = CheckInSync(journal, HttpsCheckInTransport(ClienteHttpsAsistencia(url, usarNgrok)))
    private val keyMutex = Mutex()
    private val syncMutex = Mutex()
    private val refresh = agent.token
    private val keyId = agent.keyId
    private val clave = ClaveInstalacionAndroid(agent.aliasClaveLocal ?: "fichadas.sign.$suffix.$keyId")

    init {
        require(agent.accountId.isNotBlank() && audience.isNotBlank())
        require(keyId.matches(Regex("[A-Za-z0-9_-]{1,128}")))
    }

    suspend fun enrollmentPublicKey(): ByteArray = withContext(Dispatchers.IO) {
        keyMutex.withLock { clave.publica() }
    }

    suspend fun enqueue(action: String, evidence: CapturedEvidence, capturedAt: Long): PendingCheckIn =
        withContext(Dispatchers.IO + NonCancellable) {
            keyMutex.withLock {
                require(action == "entrada" || action == "salida")
                val id = UUID.randomUUID().toString()
                val header = JSONObject().put("alg", "ES256").put("typ", "asistencia.fichada.v1").put("kid", keyId)
                val payload = JSONObject().put("aud", audience).put("event_id", id).put("action", action)
                    .put("captured_at", formatoFechaFirmada().format(Date(capturedAt)))
                    .put("evidence", JSONObject().put("qr", evidence.qr).put("ble_code", evidence.ble)
                        .put("qr_elapsed_ms", evidence.qrMillis).put("ble_elapsed_ms", evidence.bleMillis))
                val input = listOf(header, payload).joinToString(".") {
                    ProductionEvidence.encode(it.toString().encodeToByteArray())
                }
                val signature = rawSignature(clave.firmar(input.encodeToByteArray()))
                PendingCheckIn(id, action, "$input.${ProductionEvidence.encode(signature)}", fechaCaptura = capturedAt)
                    .also(journal::save)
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

internal class ClaveInstalacionAndroid(val alias: String) {
    fun publica(): ByteArray {
        val existente = almacenClavesAndroid().getCertificate(alias)?.publicKey
        return (existente ?: KeyPairGenerator.getInstance("EC", "AndroidKeyStore").run {
            initialize(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256).build())
            generateKeyPair().public
        }).encoded
    }

    fun firmar(datos: ByteArray): ByteArray {
        val privada = almacenClavesAndroid().getKey(alias, null) as? PrivateKey
            ?: throw IllegalStateException("Instalación sin clave registrada")
        return Signature.getInstance("SHA256withECDSA").run {
            initSign(privada)
            update(datos)
            sign()
        }
    }
}

internal fun almacenClavesAndroid(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

private fun formatoFechaFirmada() = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("UTC")
    isLenient = false
}

internal fun fechaEnJws(jws: String?, id: String): Long? {
    val partes = jws?.split('.') ?: return null
    if (partes.size != 3) return null
    return runCatching {
        val carga = JSONObject(Base64.decode(partes[1], Base64.URL_SAFE).decodeToString())
        if (carga.getString("event_id") != id) return null
        val texto = carga.getString("captured_at")
        val formato = formatoFechaFirmada()
        formato.parse(texto)?.takeIf { formato.format(it) == texto }?.time
    }.getOrNull()
}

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
            val id = record.getString("id")
            val jws = record.optString("jws").ifEmpty { null }
            val fecha = record.optLong("fechaCaptura", Long.MIN_VALUE).takeUnless { it == Long.MIN_VALUE }
                ?: fechaEnJws(jws, id)
            PendingCheckIn(id, record.getString("action"), jws,
                CheckInState.valueOf(record.getString("state")), record.optString("serverId").ifEmpty { null },
                record.getLong("nextAttempt"), record.getInt("failures"), fecha)
        }.sortedBy { files.firstOrNull { file -> file.name.startsWith(it.id) }?.lastModified() }
    }

    @Synchronized
    override fun save(event: PendingCheckIn) {
        check(path.isDirectory || path.mkdirs())
        val file = AtomicFile(File(path, "${event.id}.evt"))
        val content = JSONObject().put("id", event.id).put("action", event.action).put("jws", event.jws)
            .put("state", event.state.name).put("serverId", event.serverId)
            .put("nextAttempt", event.nextAttempt).put("failures", event.failures)
            .put("fechaCaptura", event.fechaCaptura)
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

    private fun key(): SecretKey = (almacenClavesAndroid().getKey(alias, null) as? SecretKey)
        ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build())
            generateKey()
        }
}

private class HttpsCheckInTransport(private val cliente: ClienteHttpsAsistencia) : CheckInTransport {
    override fun request(token: String, event: PendingCheckIn): RemoteReceipt {
        val cuerpo = event.jws?.let { mapOf("jws" to it) }
        val ruta = if (cuerpo == null) "/v1/fichadas/${event.id}" else "/v1/fichadas"
        val respuesta = cliente.solicitar(SolicitudAsistencia(ruta, mapOf("Authorization" to "Bearer $token"), cuerpo))
        return interpretarRecibo(respuesta, event.id, consulta = cuerpo == null)
    }
}
