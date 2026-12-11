package dev.municipal.blelab.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.municipal.blelab.R
import dev.municipal.blelab.core.Simulation
import dev.municipal.blelab.session.CheckInUi
import kotlinx.coroutines.delay

@Immutable
data class EstadoMarcacionLab(
    val checkIn: CheckInUi = CheckInUi(),
    val capturaEnCurso: Boolean = false,
    val ubicacionActiva: Boolean = true,
)

@Composable
fun CheckInScreen(
    state: EstadoMarcacionLab,
    viewModel: LabViewModel,
    onRequestPermissions: (List<String>) -> Unit,
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var fase by remember { mutableStateOf<FaseEscaneo?>(null) }
    LaunchedEffect(state.checkIn.phase) {
        fase = faseEscaneoDeLaboratorio(fase, state.checkIn.phase)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        fase = null
        viewModel.cancelarMarcacion()
    }
    ResultPane(state, onRequestPermissions, onOpenLocationSettings, viewModel, modifier)
    fase?.let { actual ->
        VentanaEscaneo(
            actual, cancelar = {
                fase = null
                viewModel.cancelarMarcacion()
            },
            cerrar = { fase = null },
            camara = { QrCamera(viewModel::onQrText, it, viewModel::informarFalloDeCamara) },
            detalle = { ListeningStatus(state.checkIn) },
        )
    }
}

@Composable
private fun ListeningStatus(check: CheckInUi) {
    var restante by remember(check.startedElapsed) {
        mutableLongStateOf(
            (Simulation.CHECKIN_LIMIT_MS - (SystemClock.elapsedRealtime() - check.startedElapsed).coerceAtLeast(0L))
                .coerceAtLeast(0L),
        )
    }
    LaunchedEffect(check.startedElapsed) {
        while (restante > 0L) {
            delay(250L)
            val elapsed = (SystemClock.elapsedRealtime() - check.startedElapsed).coerceAtLeast(0L)
            restante = (Simulation.CHECKIN_LIMIT_MS - elapsed).coerceAtLeast(0L)
        }
    }
    MunicipalGlass(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusLine(R.drawable.ic_qr_mark, "QR leído", seen = check.qrText != null)
            StatusLine(R.drawable.ic_beacon, "Baliza oída", seen = check.bleIdentifier != null)
            CountdownRing(
                progress = restante / Simulation.CHECKIN_LIMIT_MS.toFloat(),
                secondsLabel = ((restante + 999) / 1000).toString(),
                caption = "segundos para cerrar el par",
                compact = true,
            )
        }
    }
}

@Composable
private fun ResultPane(
    state: EstadoMarcacionLab,
    onRequestPermissions: (List<String>) -> Unit,
    onOpenLocationSettings: () -> Unit,
    viewModel: LabViewModel,
    modifier: Modifier,
) {
    val check = state.checkIn
    val phase = check.phase
    val captureBusy = state.capturaEnCurso
    val accepted = phase == "accepted"
    val resultado = ResultadoFichada.laboratorio(phase, check.message)
    val reintento = resultado?.tono == TonoResultado.ERROR
    val colores = TemaMunicipal.colores
    val espacioBarra = LocalEspacioBarraInferior.current
    val cuerpoMarcacion: @Composable ColumnScope.() -> Unit = {
        if (resultado != null) {
            PanelResultadoFichada(resultado)
        } else {
            Text(
                "Marcar asistencia",
                color = colores.texto,
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.semantics { heading() },
            )
        }
        if (check.requiereAjustes) AccionAjustesDeLaApp()
        if (!state.ubicacionActiva) {
            Column {
                Text(
                    "La ubicación del sistema está apagada. En varios Android el escaneo no arranca sin ella.",
                    color = colores.texto,
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = onOpenLocationSettings) { Text("Abrir ajustes de ubicación") }
            }
        }
        if (resultado == null || accepted) {
            MunicipalGlass(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!accepted) {
                        Text(
                            "Acercá el teléfono al kiosco y apuntá al QR.",
                            color = colores.texto,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    } else {
                        check.qrText?.let {
                            Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = colores.texto)
                        }
                        Text(
                            "BLE ${formatCode(check.bleIdentifier)} · ventana ${check.step ?: "—"}",
                            color = colores.texto,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
        if (captureBusy) {
            Text("La captura de laboratorio está en curso.", color = colores.texto)
        }
    }
    val accion: @Composable () -> Unit = {
        MunicipalAction(
            text = if (reintento) "Intentar de nuevo" else "Marcar",
            enabled = !captureBusy && phase != "preparando",
            onClick = { viewModel.startCheckIn(onRequestPermissions) },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (resultado == null) {
        BoxWithConstraints(modifier.fillMaxSize()) {
            val gutter = if (maxWidth < 360.dp) 12.dp else 20.dp
            val compacto = maxHeight < 520.dp || LocalDensity.current.fontScale >= 1.3f
            if (compacto) {
                MunicipalPage(Modifier.fillMaxSize(), action = accion) {
                    IsologotipoMunicipal(Modifier.align(Alignment.CenterHorizontally))
                    cuerpoMarcacion()
                }
            } else {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    IsologotipoMunicipal(Modifier.padding(start = gutter, top = 16.dp, end = gutter))
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(start = gutter, end = gutter, top = 16.dp, bottom = 16.dp + espacioBarra),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    ) {
                        Column(
                            Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            cuerpoMarcacion()
                            accion()
                        }
                    }
                }
            }
        }
    } else {
        MunicipalPage(modifier, action = accion) {
            IsologotipoMunicipal(Modifier.align(Alignment.CenterHorizontally))
            cuerpoMarcacion()
        }
    }
}

@Composable
private fun StatusLine(icon: Int, label: String, seen: Boolean) {
    val colores = TemaMunicipal.colores
    val tint = if (seen) colores.enlace else colores.secundario
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(
            if (seen) label else "$label, todavía no",
            color = tint,
            style = if (seen) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
        )
    }
}
