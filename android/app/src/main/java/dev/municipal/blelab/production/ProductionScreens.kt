package dev.municipal.blelab.production

import android.app.Activity
import android.bluetooth.le.AdvertiseData
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.municipal.blelab.ble.LabAdvertiser
import dev.municipal.blelab.ble.LabScanner
import dev.municipal.blelab.ble.RestartAdvertiser
import dev.municipal.blelab.core.CapturedEvidence
import dev.municipal.blelab.core.LabPermissions
import dev.municipal.blelab.core.ProductionCapture
import dev.municipal.blelab.core.ProductionEvidence
import dev.municipal.blelab.ui.AccionAjustesDeLaApp
import dev.municipal.blelab.ui.InterruptorTema
import dev.municipal.blelab.ui.KioscoAdaptable
import dev.municipal.blelab.ui.MunicipalAction
import dev.municipal.blelab.ui.QrCamera
import dev.municipal.blelab.ui.PanelResultadoFichada
import dev.municipal.blelab.ui.ResultadoFichada
import dev.municipal.blelab.ui.AvisoDeInterfaz
import dev.municipal.blelab.ui.ColumnaMunicipal
import dev.municipal.blelab.ui.MunicipalGlass
import dev.municipal.blelab.ui.FaseEscaneo
import dev.municipal.blelab.ui.TemaMunicipal
import dev.municipal.blelab.ui.VentanaEscaneo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

private val productionUuid = ParcelUuid(UUID.fromString(ProductionEvidence.SERVICE_UUID))

data class ProvisionedKioskKey(val id: String, val secret: ByteArray)

data class ProductionKiosk(
    val id: String,
    val trustedUnixMillis: () -> Long?,
    val keyForWindow: (Long) -> ProvisionedKioskKey?,
) {
    fun frame(step: Long): ProductionEvidence.Frame? {
        val previous = keyForWindow(step - 1) ?: return null
        val current = keyForWindow(step) ?: return null
        val next = keyForWindow(step + 1) ?: return null
        return try {
            ProductionEvidence.frame(id, current.id, step, previous.secret, current.secret, next.secret)
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

@Composable
fun ProductionAttendanceScreen(
    service: ProductionCheckIns, modifier: Modifier = Modifier, nombre: String? = null, avisoSesion: String? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var capture by remember(service) { mutableStateOf<ProductionCapture?>(null) }
    var faseEscaneo by remember(service) { mutableStateOf<FaseEscaneo?>(null) }
    var started by remember(service) { mutableStateOf(0L) }
    var action by rememberSaveable(service) { mutableStateOf("entrada") }
    var message by remember(service) { mutableStateOf("") }
    var failed by rememberSaveable(service) { mutableStateOf(0) }
    var saving by remember(service) { mutableStateOf(false) }
    var records by remember(service) { mutableStateOf<List<PendingCheckIn>>(emptyList()) }
    var ahora by remember(service) { mutableStateOf(System.currentTimeMillis()) }
    var identificadorIntento by rememberSaveable(service) { mutableStateOf<String?>(null) }
    var falloDelIntento by rememberSaveable(service) { mutableStateOf<String?>(null) }
    val permissions = remember { LabPermissions.forCheckIn(Build.VERSION.SDK_INT) }

    fun begin() {
        if (faseEscaneo != null || saving) return
        started = SystemClock.elapsedRealtime()
        capture = ProductionCapture()
        faseEscaneo = FaseEscaneo.LEYENDO
    }
    fun cancelarEscaneo() {
        capture = null
        faseEscaneo = null
    }
    fun fallarEscaneo(motivo: String) {
        capture = null
        faseEscaneo = FaseEscaneo.ERROR
        falloDelIntento = motivo
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (missing(context, permissions).isEmpty()) begin() else falloDelIntento = "Habilitá los permisos de la app desde los ajustes."
    }
    fun aplicarRegistros(recibos: List<PendingCheckIn>) {
        ahora = System.currentTimeMillis()
        val previo = records.firstOrNull { it.id == identificadorIntento }
        records = if (previo != null && recibos.none { it.id == previo.id }) listOf(previo) + recibos else recibos
    }
    fun sync() {
        scope.launch {
            try {
                aplicarRegistros(service.synchronize())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                message = "No se pudo abrir o sincronizar el registro. Intentá de nuevo."
            }
        }
    }
    fun complete(pair: CapturedEvidence) {
        val capturedAt = System.currentTimeMillis()
        val kind = action
        capture = null
        faseEscaneo = FaseEscaneo.CORRECTO
        failed = 0
        saving = true
        message = "Guardando marcación"
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                val stored = service.enqueue(kind, pair, capturedAt)
                ahora = System.currentTimeMillis()
                records = listOf(stored) + records.filterNot { it.id == stored.id }
                identificadorIntento = stored.id
                message = ""
                sync()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                message = ""
                falloDelIntento = "No se pudo guardar la marcación. Verificá la instalación e intentá de nuevo."
            } finally {
                saving = false
            }
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        cancelarEscaneo()
    }
    LaunchedEffect(service, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                ahora = System.currentTimeMillis()
                try {
                    aplicarRegistros(service.synchronize())
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    message = "No se pudo abrir o sincronizar el registro. Intentá de nuevo."
                }
                delay(15_000)
            }
        }
    }
    val attempt = capture
    if (attempt != null) {
        DisposableEffect(attempt) {
            val scanner = LabScanner(context, Handler(Looper.getMainLooper()), ProductionEvidence.SERVICE_UUID)
            val beginTime = started
            scanner.start("custom", onResult = { result, elapsed, _ ->
                if (capture === attempt && SystemClock.elapsedRealtime() - beginTime <= ProductionEvidence.ATTEMPT_MS) {
                    result.scanRecord?.getServiceData(productionUuid)?.let { code ->
                        attempt.onBle(code, elapsed - beginTime)?.let(::complete)
                    }
                }
            }, onFailed = { _, _ ->
                if (capture === attempt) {
                    fallarEscaneo("No se pudo iniciar Bluetooth. Revisá los ajustes e intentá de nuevo.")
                }
            })
            onDispose { scanner.stop() }
        }
        LaunchedEffect(attempt) {
            delay((ProductionEvidence.ATTEMPT_MS - (SystemClock.elapsedRealtime() - started)).coerceAtLeast(0))
            if (capture === attempt) {
                failed++
                fallarEscaneo(if (failed == 1) "No se detectó un par válido de QR y Bluetooth. Intentá de nuevo."
                    else "No se detectó un par válido. Pedile al encargado una marcación asistida o volvé a intentar.")
            }
        }
    }
    val colores = TemaMunicipal.colores
    val desplazamiento = rememberScrollState()
    val resultado = ResultadoFichada.productivo(action, identificadorIntento, records, falloDelIntento)
    LaunchedEffect(resultado) {
        if (resultado != null) desplazamiento.scrollTo(0)
    }
    ColumnaMunicipal(modifier, ancho = 680, desplazamiento = desplazamiento) {
        Row(Modifier.fillMaxWidth()) { InterruptorTema() }
        Text(
            nombre?.let { "Te damos la bienvenida, $it" } ?: "Te damos la bienvenida",
            color = colores.texto,
            style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() },
        )
        if (resultado != null) PanelResultadoFichada(resultado)
        if (avisoSesion != null) AvisoDeInterfaz(avisoSesion, Modifier.fillMaxWidth())
        if (falloDelIntento != null && missing(context, permissions).isNotEmpty()) AccionAjustesDeLaApp()
        if (message.isNotEmpty()) Text(message, color = colores.secundario, style = MaterialTheme.typography.bodyLarge)
        MunicipalGlass(Modifier.fillMaxWidth(), refractarFondo = true) {
            AccionesDeFichada(!saving) { movimiento ->
                action = movimiento
                identificadorIntento = null
                falloDelIntento = null
                message = ""
                if (missing(context, permissions).isEmpty()) begin() else permission.launch(permissions.toTypedArray())
            }
        }
        TarjetaMarcacionesRecientes(records, ahora)
    }
    faseEscaneo?.let { fase ->
        VentanaEscaneo(
            fase, cancelar = ::cancelarEscaneo, cerrar = { faseEscaneo = null },
            camara = { marco ->
                QrCamera(onText = { texto ->
                    if (attempt != null && capture === attempt) {
                        attempt.onQr(texto, SystemClock.elapsedRealtime() - started)?.let(::complete)
                    }
                }, modifier = marco, onError = {
                    if (capture != null) fallarEscaneo("No se pudo abrir la cámara. Intentá de nuevo.")
                })
            },
        )
    }
}

@Composable
internal fun TarjetaMarcacionesRecientes(registros: List<PendingCheckIn>, ahora: Long) {
    val recientes = remember(registros, ahora) { marcacionesRecientes(registros, ahora) }
    val colores = TemaMunicipal.colores
    MunicipalGlass(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Marcaciones recientes", color = colores.texto, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            if (recientes.isEmpty()) {
                Text("Todavía no hay marcaciones en los últimos 7 días.", color = colores.secundario)
            }
            recientes.forEachIndexed { indice, registro ->
                if (indice > 0) HorizontalDivider(color = colores.secundario.copy(alpha = 0.28f))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(registro.action.replaceFirstChar(Char::uppercaseChar), color = colores.texto, style = MaterialTheme.typography.titleMedium)
                    Text(fechaVisible(requireNotNull(registro.fechaCaptura)), color = colores.texto, style = MaterialTheme.typography.bodyMedium)
                    Text(registro.state.message, color = colores.secundario, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun AccionesDeFichada(habilitadas: Boolean, iniciar: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(14.dp)) {
        val vertical = maxWidth < 270.dp || LocalDensity.current.fontScale >= 1.4f
        val acciones: @Composable (Modifier) -> Unit = { modificador ->
            MunicipalAction("Entrada", { iniciar("entrada") }, modificador, habilitadas)
            MunicipalAction("Salida", { iniciar("salida") }, modificador, habilitadas, borde = true)
        }
        if (vertical) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { acciones(Modifier.fillMaxWidth()) }
        else Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            acciones(Modifier.weight(1f))
        }
    }
}

internal class EstadoKioscoProductivo : ViewModel() {
    var activo by mutableStateOf(false)
}

@Composable
fun ProductionKioskScreen(
    kiosk: ProductionKiosk, modifier: Modifier = Modifier, gestionarClaves: (() -> Unit)? = null, avisoConexion: String? = null,
) {
    val context = LocalContext.current
    val estado: EstadoKioscoProductivo = viewModel(key = "kiosco:${kiosk.id}")
    var qr by remember(kiosk) { mutableStateOf<String?>(null) }
    var segundosRestantes by remember(kiosk) { mutableStateOf<Int?>(null) }
    var message by remember(kiosk) { mutableStateOf("") }
    val permissions = remember { LabPermissions.forEmitter(Build.VERSION.SDK_INT) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        estado.activo = missing(context, permissions).isEmpty()
        if (!estado.activo) message = "Habilitá Bluetooth para iniciar el kiosco."
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if ((context as? Activity)?.isChangingConfigurations != true) estado.activo = false
    }
    LaunchedEffect(kiosk, estado.activo) {
        while (estado.activo && isActive) {
            val now = kiosk.trustedUnixMillis()
            if (now == null || now < 15_000) {
                message = "El kiosco necesita una hora sincronizada."
                delay(1_000)
                continue
            }
            val step = now / 15_000
            val frame = kiosk.frame(step)
            if (frame == null) {
                message = "Falta una clave habilitada para esta ventana."
                delay(1_000)
                continue
            }
            val advertised = CompletableDeferred<Boolean>()
            val emitter = RestartAdvertiser(context, Handler(Looper.getMainLooper()))
            val data = AdvertiseData.Builder().setIncludeDeviceName(false).setIncludeTxPowerLevel(false)
                .addServiceData(productionUuid, frame.ble).build()
            try {
                emitter.start(data, connectable = false, intervalMs = 100, listener = object : LabAdvertiser.Listener {
                    override fun onStarted() { advertised.complete(true) }
                    override fun onStartFailed(code: Int, name: String) { advertised.complete(false) }
                    override fun onDataUpdated() = Unit
                    override fun onDataFailed(code: Int, name: String) = Unit
                    override fun onStopped() = Unit
                })
                val ok = withTimeoutOrNull(2_000) { advertised.await() } == true
                if (ok && kiosk.trustedUnixMillis()?.div(15_000) == step) {
                    qr = frame.text
                    message = ""
                    do {
                        val clock = kiosk.trustedUnixMillis() ?: break
                        if (clock / 15_000 != step) break
                        val milisegundosRestantes = (step + 1) * 15_000 - clock
                        segundosRestantes = ((milisegundosRestantes + 999) / 1_000).toInt()
                        delay(minOf(milisegundosRestantes, 250))
                    } while (isActive)
                } else {
                    message = "No se pudo emitir el anuncio Bluetooth."
                }
            } finally {
                qr = null
                segundosRestantes = null
                emitter.stop()
            }
            delay(if (advertised.isCompleted && message.isEmpty()) 80 else 500)
        }
    }
    KioscoAdaptable(
        titulo = "Kiosco municipal",
        codigoQr = qr.takeIf { estado.activo },
        activo = estado.activo,
        balizaActiva = estado.activo && qr != null,
        segundosRestantes = segundosRestantes,
        modificador = modifier,
        informacionAdicional = {
            val aviso = message.ifEmpty { avisoConexion.orEmpty() }
            if (aviso.isNotEmpty()) AvisoDeInterfaz(aviso, Modifier.fillMaxWidth())
            if (!estado.activo && gestionarClaves != null) MunicipalAction("Cargar otra clave", gestionarClaves, borde = true)
        },
    ) {
        MunicipalAction(
            text = if (estado.activo) "Detener kiosco" else "Iniciar kiosco",
            modifier = Modifier.fillMaxWidth(),
            acentuada = estado.activo,
            onClick = {
                if (estado.activo) estado.activo = false
                else if (missing(context, permissions).isEmpty()) estado.activo = true
                else permission.launch(permissions.toTypedArray())
            },
        )
    }
}

private fun missing(context: Context, permissions: List<String>): List<String> =
    permissions.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
