package dev.municipal.blelab.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.municipal.blelab.R
import dev.municipal.blelab.core.Simulation
import dev.municipal.blelab.session.LabUiState

@Composable
private fun KioskCode(qr: String, secondsRemaining: Int) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        if (maxWidth >= 448.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                KioskQrPlate(qr)
                KioskCountdown(secondsRemaining, Modifier.weight(1f))
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KioskQrPlate(qr)
                KioskCountdown(secondsRemaining)
            }
        }
    }
}

@Composable
private fun KioskQrPlate(qr: String) {
    Box(Modifier.widthIn(max = 232.dp).fillMaxWidth().background(Color.White, RoundedCornerShape(16.dp)).padding(12.dp)) {
        QrImage(qr, Modifier.fillMaxWidth().aspectRatio(1f))
    }
}

@Composable
private fun KioskCountdown(secondsRemaining: Int, modifier: Modifier = Modifier) {
    CountdownRing(
        progress = secondsRemaining / Simulation.PERIOD_SECONDS.toFloat(),
        secondsLabel = secondsRemaining.toString(),
        caption = "segundos de esta ventana",
        modifier = modifier,
    )
}

@Composable
fun BrandLockup(title: String, modifier: Modifier = Modifier) {
    val logoHeight = if (LocalDensity.current.fontScale >= 1.3f) 58.dp else 72.dp
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Image(
            painter = painterResource(R.drawable.isologotipo_catamarca),
            contentDescription = "Municipalidad de San Fernando del Valle de Catamarca",
            modifier = Modifier.height(logoHeight),
            contentScale = ContentScale.Fit,
        )
        Text(
            title,
            color = MunicipalColors.navy,
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.semantics { heading() },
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
    MunicipalPage(modifier, action = {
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
    }) {
        BrandLockup("Kiosco de asistencia")
        if (!state.capabilities.bluetoothEnabled) {
            Column {
                Text("El Bluetooth está apagado.", color = MunicipalColors.error, style = MaterialTheme.typography.bodyLarge)
                TextButton(onClick = onOpenBluetoothSettings) { Text("Abrir ajustes de Bluetooth") }
            }
        }
        if (otherOnAir) {
            Text(
                "El emisor de laboratorio está en el aire. Detenelo en Laboratorio para usar el kiosco.",
                color = MunicipalColors.ink,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        MunicipalGlass(Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val statusColor = if (kioskOnAir) MunicipalColors.teal else MunicipalColors.blue
                    Box(
                        Modifier.size(44.dp).background(statusColor.copy(alpha = 0.10f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(R.drawable.ic_beacon), contentDescription = null, tint = statusColor)
                    }
                    Text(
                        if (kioskOnAir) "Baliza en el aire" else "Baliza detenida",
                        color = if (kioskOnAir) MunicipalColors.teal else MunicipalColors.navy,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                if (kioskOnAir && state.kioskQr != null) {
                    KioskCode(state.kioskQr, state.secondsRemaining)
                } else {
                    Text(
                        "El QR y la baliza cambian juntos cada 15 segundos.",
                        color = MunicipalColors.navy,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
    }
}
