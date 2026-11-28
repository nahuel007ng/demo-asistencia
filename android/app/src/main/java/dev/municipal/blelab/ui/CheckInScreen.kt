package dev.municipal.blelab.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.municipal.blelab.R
import dev.municipal.blelab.core.CheckInCopy
import dev.municipal.blelab.core.Simulation
import dev.municipal.blelab.session.LabUiState

@Composable
fun CheckInScreen(
    state: LabUiState,
    viewModel: LabViewModel,
    onRequestPermissions: (List<String>) -> Unit,
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val check = state.checkIn
    val phase = if (check.listening) "listening" else check.phase.ifEmpty { "idle" }
    val reduceMotion = LocalReduceMotion.current
    val fade = if (reduceMotion) 0 else 250
    Box(modifier.fillMaxSize().background(MunicipalColors.background)) {
        AnimatedContent(
            targetState = phase,
            transitionSpec = { fadeIn(tween(fade)) togetherWith fadeOut(tween(fade)) },
            label = "fichada",
        ) { current ->
            if (current == "listening") {
                ListeningPane(state, viewModel)
            } else {
                ResultPane(state, current, onRequestPermissions, onOpenLocationSettings, viewModel)
            }
        }
    }
}

@Composable
private fun ListeningPane(state: LabUiState, viewModel: LabViewModel) {
    val check = state.checkIn
    val elapsed = (SystemClock.elapsedRealtime() - check.startedElapsed).coerceAtLeast(0L)
    val remaining = ((Simulation.CHECKIN_LIMIT_MS - elapsed).coerceAtLeast(0L) / 1000L).toInt()
    Box(Modifier.fillMaxSize()) {
        QrCamera(onText = viewModel::onQrText, modifier = Modifier.fillMaxSize())
        ViewfinderFrame(Modifier.fillMaxSize())
        MunicipalGlass(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(CheckInCopy.LISTENING, color = MunicipalColors.ink, style = MaterialTheme.typography.titleMedium)
                StatusLine(R.drawable.ic_qr_mark, "QR leído", seen = check.qrText != null)
                StatusLine(R.drawable.ic_beacon, "Baliza oída", seen = check.bleIdentifier != null)
                CountdownRing(
                    progress = (Simulation.CHECKIN_LIMIT_MS - elapsed).coerceAtLeast(0L) / Simulation.CHECKIN_LIMIT_MS.toFloat(),
                    secondsLabel = remaining.toString(),
                    caption = "segundos para cerrar el par",
                )
            }
        }
    }
}

@Composable
private fun ResultPane(
    state: LabUiState,
    phase: String,
    onRequestPermissions: (List<String>) -> Unit,
    onOpenLocationSettings: () -> Unit,
    viewModel: LabViewModel,
) {
    val check = state.checkIn
    val captureBusy = state.capturePhase == "running" || state.capturePhase == "gap"
    val again = phase == "retry" || phase == "assisted"
    Column(
        Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BrandLockup()
        if (!state.capabilities.locationServiceEnabled) {
            Text(
                "La ubicación del sistema está apagada. En varios Android el escaneo no arranca sin ella.",
                color = MunicipalColors.ink,
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onOpenLocationSettings) { Text("Abrir ajustes de ubicación") }
        }
        if (phase == "accepted" || phase == "retry" || phase == "assisted") {
            MunicipalGlass(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(if (phase == "accepted") R.drawable.ic_check_mark else R.drawable.ic_alert),
                            contentDescription = null,
                            tint = if (phase == "accepted") MunicipalColors.success else MunicipalColors.action,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(check.message, color = MunicipalColors.ink, style = MaterialTheme.typography.titleLarge)
                    }
                    if (phase == "accepted") {
                        check.qrText?.let {
                            Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = MunicipalColors.ink)
                        }
                        Text(
                            "BLE ${formatCode(check.bleIdentifier)} · ventana ${check.step ?: "—"}",
                            color = MunicipalColors.muted,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
        if (captureBusy) {
            Text("La captura de laboratorio está en curso.", color = MunicipalColors.muted)
        }
        Box(Modifier.weight(1f))
        MunicipalAction(
            text = if (again) "Intentar de nuevo" else "Fichar",
            enabled = !captureBusy,
            onClick = { viewModel.startCheckIn(onRequestPermissions) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun StatusLine(icon: Int, label: String, seen: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = if (seen) MunicipalColors.success else MunicipalColors.muted,
        )
        Text(
            if (seen) label else "$label, todavía no",
            color = MunicipalColors.ink,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (seen) FontWeight.Medium else FontWeight.Normal,
        )
    }
}

@Composable
private fun ViewfinderFrame(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val inset = 48.dp.toPx()
        val arm = 28.dp.toPx()
        val stroke = 3.dp.toPx()
        val color = Color.White
        val left = inset
        val top = inset
        val right = size.width - inset
        val bottom = size.height - inset - 180.dp.toPx()
        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(color, Offset(x, y), Offset(x + dx, y), stroke)
            drawLine(color, Offset(x, y), Offset(x, y + dy), stroke)
        }
        corner(left, top, arm, arm)
        corner(right, top, -arm, arm)
        corner(left, bottom, arm, -arm)
        corner(right, bottom, -arm, -arm)
    }
}


