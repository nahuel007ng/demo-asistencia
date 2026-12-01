package dev.municipal.blelab.production

import android.content.Context
import android.os.Build
import android.util.AtomicFile
import dev.municipal.blelab.BuildConfig
import dev.municipal.blelab.core.ProductionEvidence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

internal enum class RolDePruebas { AGENTE, KIOSCO }

internal class IntegracionAndroid(private val contexto: Context, val origen: URL) {
    val cliente = ClienteHttpsAsistencia(origen, usarNgrok = true)
    private val ambiente = ProductionEvidence.encode(MessageDigest.getInstance("SHA-256").digest(origen.host.encodeToByteArray()))
    private val almacenamiento = ArchivoSeguroAsistencia(contexto, ambiente)
    private val preferencias = contexto.getSharedPreferences("asistencia.integracion", Context.MODE_PRIVATE)
    private val claveLocal: (String) -> ClaveInstalacionAndroid = { identificador ->
        ClaveInstalacionAndroid("asistencia.firma.$ambiente.$identificador")
    }

    val sesion = SesionAsignada(
        solicitar = cliente::solicitar,
        leer = ::leerSesion,
        guardar = ::guardarSesion,
        crearIdentificador = { UUID.randomUUID().toString() },
        obtenerClavePublica = { claveLocal(it).publica() },
        firmar = { identificador, mensaje -> claveLocal(identificador).firmar(mensaje) },
        horaLocal = System::currentTimeMillis,
        version = BuildConfig.VERSION_NAME,
        modelo = Build.MODEL.take(128),
    )

    fun rol(): RolDePruebas? = RolDePruebas.entries.firstOrNull { it.name == preferencias.getString("rol", null) }

    fun elegirRol(rol: RolDePruebas) {
        if (!preferencias.edit().putString("rol", rol.name).commit()) throw IOException()
    }

    fun fichadas(identidad: IdentidadInstalacion): ProductionCheckIns = ProductionCheckIns(
        contexto, origen, "asistencia-pruebas", ProductionAgent(
            accountId = "$ambiente.${identidad.legajo}.${identidad.identificadorDispositivo}",
            keyId = identidad.identificadorDispositivo,
            token = { forzar -> withContext(Dispatchers.IO) { sesion.token(forzar) } },
            aliasClaveLocal = claveLocal(identidad.identificadorClaveLocal).alias,
        ), usarNgrok = true,
    )

    fun leerKiosco(): List<ProvisionKiosco> {
        val datos = almacenamiento.leer("kiosco") ?: return emptyList()
        val claves = JSONArray(datos)
        return List(claves.length()) { posicion ->
            val clave = claves.getJSONObject(posicion)
            ProvisionKiosco(clave.getString("kiosco"), clave.getString("clave"), clave.getLong("desde"), clave.getString("secreto"))
        }
    }

    fun guardarKiosco(provisiones: List<ProvisionKiosco>) {
        ClavesKiosco(provisiones)
        val datos = JSONArray()
        provisiones.forEach { provision ->
            datos.put(JSONObject().put("kiosco", provision.kiosco).put("clave", provision.clave)
                .put("desde", provision.desde).put("secreto", provision.secretoHex))
        }
        almacenamiento.guardar("kiosco", datos.toString())
    }

    private fun leerSesion(): EstadoInstalacion {
        val datos = almacenamiento.leer("sesion")?.let(::JSONObject) ?: return EstadoInstalacion()
        val local = datos.optString("local").ifEmpty { null }
        val credenciales = datos.optJSONObject("credenciales")?.let { sesion ->
            val identidad = IdentidadInstalacion(sesion.getString("legajo"), sesion.getString("dispositivo"), checkNotNull(local))
            CredencialesInstalacion(identidad, sesion.getString("acceso"), sesion.getString("renovacion"), sesion.getLong("vence"))
        }
        return EstadoInstalacion(local, datos.optBoolean("altaSinConfirmar"), datos.optBoolean("requiereRecuperacion"), credenciales)
    }

    private fun guardarSesion(estado: EstadoInstalacion) {
        val datos = JSONObject().put("local", estado.identificadorClaveLocal).put("altaSinConfirmar", estado.altaSinConfirmar)
            .put("requiereRecuperacion", estado.requiereRecuperacion)
        estado.sesion?.let { sesion ->
            datos.put("credenciales", JSONObject().put("legajo", sesion.identidad.legajo)
                .put("dispositivo", sesion.identidad.identificadorDispositivo).put("acceso", sesion.tokenAcceso)
                .put("renovacion", sesion.tokenRenovacion).put("vence", sesion.venceEn))
        }
        almacenamiento.guardar("sesion", datos.toString())
    }
}

private class ArchivoSeguroAsistencia(contexto: Context, ambiente: String) {
    private val directorio = File(contexto.noBackupFilesDir, "integracion/$ambiente")
    private val alias = "asistencia.cifrado.$ambiente"

    @Synchronized fun leer(nombre: String): String? {
        val archivo = File(directorio, nombre)
        if (!archivo.exists() && !File(directorio, "$nombre.bak").exists()) return null
        val datos = AtomicFile(archivo).readFully()
        if (datos.size < 28) throw IOException()
        val clave = almacenClavesAndroid().getKey(alias, null) as? SecretKey ?: throw IOException()
        val cifrado = Cipher.getInstance("AES/GCM/NoPadding")
        cifrado.init(Cipher.DECRYPT_MODE, clave, GCMParameterSpec(128, datos, 0, 12))
        cifrado.updateAAD(nombre.encodeToByteArray())
        return cifrado.doFinal(datos, 12, datos.size - 12).decodeToString()
    }

    @Synchronized fun guardar(nombre: String, texto: String) {
        if (!directorio.isDirectory && !directorio.mkdirs()) throw IOException()
        val clave = almacenClavesAndroid().getKey(alias, null) as? SecretKey
            ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
                init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).build())
                generateKey()
            }
        val cifrado = Cipher.getInstance("AES/GCM/NoPadding")
        cifrado.init(Cipher.ENCRYPT_MODE, clave)
        cifrado.updateAAD(nombre.encodeToByteArray())
        val datos = cifrado.iv + cifrado.doFinal(texto.encodeToByteArray())
        val archivo = AtomicFile(File(directorio, nombre))
        val salida = archivo.startWrite()
        try {
            salida.write(datos)
            salida.fd.sync()
            archivo.finishWrite(salida)
            if (!archivo.readFully().contentEquals(datos)) throw IOException()
        } catch (fallo: Exception) {
            archivo.failWrite(salida)
            throw fallo
        }
    }
}
