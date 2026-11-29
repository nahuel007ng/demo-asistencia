package dev.municipal.blelab.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
            Box(Modifier.fillMaxSize()) {
                MunicipalBackdrop(Modifier.matchParentSize())
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            SectionBar(selected = tab, onSelect = { tab = it })
                        }
                    },
                ) { padding ->
                    Crossfade(
                        targetState = tab,
                        animationSpec = tween(if (reduceMotion) 0 else 200),
                        label = "seccion",
                        modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
                    ) { index ->
                        when (index) {
                            0 -> KioskScreen(state, viewModel, onRequestPermissions, onOpenBluetoothSettings, Modifier.fillMaxSize())
                            1 -> CheckInScreen(state, viewModel, onRequestPermissions, onOpenLocationSettings, Modifier.fillMaxSize())
                            else -> Box(
                                Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                Box(
                                    Modifier
                                        .widthIn(max = 760.dp)
                                        .fillMaxWidth()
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
    }
}
