package dev.municipal.blelab.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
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
    if (state.checkIn.listening) {
        ListeningPane(state, viewModel, modifier)
    } else {
        ResultPane(state, onRequestPermissions, onOpenLocationSettings, viewModel, modifier)
    }
}

@Composable
private fun ListeningPane(state: LabUiState, viewModel: LabViewModel, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 620.dp && maxHeight < maxWidth * 0.75f
        val cameraHeight = if (wide) {
            (maxHeight - 24.dp).coerceIn(120.dp, 400.dp)
        } else {
            (maxHeight * 0.57f).coerceIn(120.dp, 400.dp)
        }
        val layout = Modifier
            .padding(horizontal = 12.dp)
            .widthIn(max = if (wide) 860.dp else 520.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp)
        if (wide) {
            Row(layout, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                CameraPane(viewModel::onQrText, Modifier.weight(1.2f).height(cameraHeight))
                ListeningStatus(state, Modifier.weight(1f))
            }
        } else {
            Column(layout, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CameraPane(viewModel::onQrText, Modifier.fillMaxWidth().height(cameraHeight))
                ListeningStatus(state, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun CameraPane(onText: (String) -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(24.dp)
    Box(modifier.clip(shape).background(MunicipalColors.navy).border(1.dp, Color.White.copy(alpha = 0.42f), shape)) {
        QrCamera(onText = onText, modifier = Modifier.matchParentSize())
        ViewfinderFrame(Modifier.matchParentSize())
    }
}

@Composable
private fun ListeningStatus(state: LabUiState, modifier: Modifier) {
    val check = state.checkIn
    val elapsed = (SystemClock.elapsedRealtime() - check.startedElapsed).coerceAtLeast(0L)
    val remaining = (Simulation.CHECKIN_LIMIT_MS - elapsed).coerceAtLeast(0L)
    MunicipalGlass(modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                CheckInCopy.LISTENING,
                color = MunicipalColors.navy,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            StatusLine(R.drawable.ic_qr_mark, "QR leído", seen = check.qrText != null)
            StatusLine(R.drawable.ic_beacon, "Baliza oída", seen = check.bleIdentifier != null)
            CountdownRing(
                progress = remaining / Simulation.CHECKIN_LIMIT_MS.toFloat(),
                secondsLabel = ((remaining + 999) / 1000).toString(),
                caption = "segundos para cerrar el par",
                compact = true,
            )
        }
    }
}

@Composable
private fun ResultPane(
    state: LabUiState,
    onRequestPermissions: (List<String>) -> Unit,
    onOpenLocationSettings: () -> Unit,
    viewModel: LabViewModel,
    modifier: Modifier,
) {
    val check = state.checkIn
    val phase = check.phase
    val captureBusy = state.capturePhase == "running" || state.capturePhase == "gap"
    val again = phase == "retry" || phase == "assisted"
    val accepted = phase == "accepted"
    MunicipalPage(modifier, action = {
        MunicipalAction(
            text = if (again) "Intentar de nuevo" else "Fichar",
            enabled = !captureBusy,
            onClick = { viewModel.startCheckIn(onRequestPermissions) },
            modifier = Modifier.fillMaxWidth(),
        )
    }) {
        BrandLockup("Fichar asistencia")
        if (!state.capabilities.locationServiceEnabled) {
            Column {
                Text(
                    "La ubicación del sistema está apagada. En varios Android el escaneo no arranca sin ella.",
                    color = MunicipalColors.ink,
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = onOpenLocationSettings) { Text("Abrir ajustes de ubicación") }
            }
        }
        MunicipalGlass(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                    val icon = when {
                        accepted -> R.drawable.ic_check_mark
                        again -> R.drawable.ic_alert
                        else -> R.drawable.ic_qr_mark
                    }
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = null,
                        tint = if (accepted) MunicipalColors.teal else MunicipalColors.blue,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        if (accepted || again) check.message else "Acercá el teléfono al kiosco y apuntá al QR.",
                        color = MunicipalColors.navy,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                if (accepted) {
                    check.qrText?.let {
                        Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = MunicipalColors.ink)
                    }
                    Text(
                        "BLE ${formatCode(check.bleIdentifier)} · ventana ${check.step ?: "—"}",
                        color = MunicipalColors.navy,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        if (captureBusy) {
            Text("La captura de laboratorio está en curso.", color = MunicipalColors.ink)
        }
    }
}

@Composable
private fun StatusLine(icon: Int, label: String, seen: Boolean) {
    val tint = if (seen) MunicipalColors.teal else MunicipalColors.navy
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(
            if (seen) label else "$label, todavía no",
            color = tint,
            style = if (seen) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ViewfinderFrame(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val side = (size.minDimension * 0.68f).coerceAtMost(280.dp.toPx())
        val arm = (side * 0.18f).coerceAtMost(28.dp.toPx())
        val left = (size.width - side) / 2
        val top = (size.height - side) / 2
        val right = left + side
        val bottom = top + side
        val frame = Path().apply {
            fun corner(x: Float, y: Float, dx: Float, dy: Float) {
                moveTo(x, y + dy)
                lineTo(x, y)
                lineTo(x + dx, y)
            }
            corner(left, top, arm, arm)
            corner(right, top, -arm, arm)
            corner(left, bottom, arm, -arm)
            corner(right, bottom, -arm, -arm)
        }
        drawPath(frame, Color.Black.copy(alpha = 0.64f), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(frame, Color.White, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
