package dev.municipal.blelab.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
    KioscoAdaptable(
        titulo = "Kiosco de asistencia",
        codigoQr = state.kioskQr.takeIf { kioskOnAir },
        activo = kioskOnAir,
        balizaActiva = kioskOnAir && state.emitterOnAir,
        segundosRestantes = state.secondsRemaining,
        modificador = modifier,
        informacionAdicional = {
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
        },
    ) {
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
