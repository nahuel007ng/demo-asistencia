package dev.municipal.blelab.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.municipal.blelab.R
import dev.municipal.blelab.core.Simulation
import dev.municipal.blelab.session.LabUiState

@Composable
private fun KioskCode(qr: String, wide: Boolean, secondsRemaining: Int, reduceMotion: Boolean) {
    var shown by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { shown = true }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(if (reduceMotion) 0 else 200), label = "qr-alpha")
    val scale by animateFloatAsState(if (shown) 1f else 0.96f, tween(if (reduceMotion) 0 else 200), label = "qr-scale")
    val plate = @Composable {
        Box(Modifier.background(Color.White).padding(16.dp)) {
            QrImage(qr, Modifier.size(if (wide) 280.dp else 240.dp))
        }
    }
    val ring = @Composable {
        CountdownRing(
            progress = secondsRemaining / Simulation.PERIOD_SECONDS.toFloat(),
            secondsLabel = secondsRemaining.toString(),
            caption = "segundos de esta ventana",
        )
    }
    Box(Modifier.graphicsLayer { this.alpha = alpha; scaleX = scale; scaleY = scale }) {
        if (wide) {
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                plate()
                ring()
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                plate()
                ring()
            }
        }
    }
}

@Composable
fun BrandLockup(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Image(
            painter = painterResource(R.drawable.isologotipo_catamarca),
            contentDescription = "Municipalidad de San Fernando del Valle de Catamarca",
            modifier = Modifier.height(58.dp),
            contentScale = ContentScale.Fit,
        )
        Text(
            "Asistencia",
            color = MunicipalColors.blue,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun KioskScreen(
    state: LabUiState,
    viewModel: LabViewModel,
    onRequestPermissions: (List<String>) -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val kioskOnAir = state.emitterDesired && state.emitter.protocol == "kiosk"
    val otherOnAir = state.emitterDesired && state.emitter.protocol != "kiosk"
    val reduceMotion = LocalReduceMotion.current
    Box(modifier.fillMaxSize().background(MunicipalColors.background)) {
        Box(
            Modifier
                .size(280.dp)
                .align(Alignment.TopStart)
                .blur(70.dp)
                .background(MunicipalColors.wash, CircleShape),
        )
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            BrandLockup()
            if (!state.capabilities.bluetoothEnabled) {
                Text("El Bluetooth está apagado.", color = MunicipalColors.error, style = MaterialTheme.typography.bodyLarge)
                TextButton(onClick = onOpenBluetoothSettings) { Text("Abrir ajustes de Bluetooth") }
            }
            if (otherOnAir) {
                Text(
                    "El emisor de laboratorio está en el aire. Detenelo en Laboratorio para usar el kiosco.",
                    color = MunicipalColors.ink,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val wide = maxWidth > maxHeight && kioskOnAir
                if (!kioskOnAir || state.kioskQr == null) {
                    Text(
                        "El QR y la baliza cambian juntos cada 15 segundos.",
                        color = MunicipalColors.muted,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                } else {
                    KioskCode(
                        qr = state.kioskQr,
                        wide = wide,
                        secondsRemaining = state.secondsRemaining,
                        reduceMotion = reduceMotion,
                    )
                }
            }
            MunicipalGlass(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_beacon),
                        contentDescription = null,
                        tint = if (kioskOnAir) MunicipalColors.success else MunicipalColors.muted,
                    )
                    Text(
                        if (kioskOnAir) "Baliza en el aire" else "Baliza detenida",
                        color = MunicipalColors.ink,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            MunicipalAction(
                text = if (kioskOnAir) "Detener kiosco" else "Iniciar kiosco",
                enabled = !otherOnAir && (kioskOnAir || state.capabilities.canAdvertise || state.capabilities.securityException || !state.capabilities.bluetoothSupported),
                onClick = {
                    if (kioskOnAir) {
                        viewModel.stopEmitter()
                    } else {
                        viewModel.editEmitter {
                            it.copy(
                                protocol = "kiosk",
                                method = "restart",
                                periodSeconds = Simulation.PERIOD_SECONDS,
                                intervalMs = 100,
                                connectable = false,
                                fixedIdentifier = false,
                            )
                        }
                        viewModel.startEmitter(onRequestPermissions)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
