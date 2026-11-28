package dev.municipal.blelab.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun LabApp(
    viewModel: LabViewModel,
    onRequestPermissions: (List<String>) -> Unit,
    onExport: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    ProvideMunicipalAccessibility {
        MunicipalTheme {
            val reduceMotion = LocalReduceMotion.current
            Scaffold(
                containerColor = MunicipalColors.background,
                bottomBar = {
                    SectionBar(
                        labels = listOf("Kiosco", "Fichar", "Laboratorio"),
                        selected = tab,
                        onSelect = { tab = it },
                    )
                },
            ) { padding ->
                Crossfade(
                    targetState = tab,
                    animationSpec = tween(if (reduceMotion) 0 else 200),
                    label = "seccion",
                    modifier = Modifier.fillMaxSize().padding(padding),
                ) { index ->
                    when (index) {
                        0 -> KioskScreen(state, viewModel, onRequestPermissions, onOpenBluetoothSettings, Modifier.fillMaxSize())
                        1 -> CheckInScreen(state, viewModel, onRequestPermissions, onOpenLocationSettings, Modifier.fillMaxSize())
                        else -> Box(
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                        ) {
                            LabDesk(state, viewModel, onRequestPermissions, onExport, onOpenBluetoothSettings, onOpenLocationSettings)
                        }
                    }
                }
            }
        }
    }
}
