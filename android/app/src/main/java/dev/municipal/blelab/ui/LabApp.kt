package dev.municipal.blelab.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.municipal.blelab.production.asistenciaDeDemostracion
import dev.municipal.blelab.production.licenciasDeDemostracion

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
    var muestraPerfil by rememberSaveable { mutableStateOf(false) }
    if (muestraPerfil) {
        BackHandler { muestraPerfil = false }
        PantallaPerfil("Agente de demostración", null, demostracion = true,
            modificador = Modifier.fillMaxSize().safeDrawingPadding(), cerrar = { muestraPerfil = false },
            cargarMes = { asistenciaDeDemostracion(it) }, cargarLicencias = { licenciasDeDemostracion(it) })
        return
    }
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
                    SectionBar(selected = tab, onSelect = {
                        if (tab == 1 && it != tab) viewModel.cancelarMarcacion()
                        tab = it
                    })
                }
            },
        ) { padding ->
            TransicionDePantalla(tab, Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                when (tab) {
                    0 -> KioskScreen(state, viewModel, onRequestPermissions, onOpenBluetoothSettings, Modifier.fillMaxSize())
                    1 -> CheckInScreen(state, viewModel, onRequestPermissions, onOpenLocationSettings, Modifier.fillMaxSize())
                    else -> Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Column(
                            Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                        ) {
                            TextButton(onClick = { muestraPerfil = true }) { Text("Ver perfil de demostración") }
                            LabDesk(state, viewModel, onRequestPermissions, onExport, onOpenBluetoothSettings, onOpenLocationSettings)
                        }
                    }
                }
            }
        }
    }
}
