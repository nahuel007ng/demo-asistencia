package dev.municipal.blelab.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.municipal.blelab.R
import dev.municipal.blelab.production.asistenciaDeDemostracion
import dev.municipal.blelab.production.licenciasDeDemostracion

private enum class HerramientaDePrueba { KIOSCO, LABORATORIO }

@Composable
fun LabApp(
    viewModel: LabViewModel,
    onRequestPermissions: (List<String>) -> Unit,
    onExport: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
) {
    val estado by viewModel.state.collectAsState()
    var herramienta by rememberSaveable { mutableStateOf<HerramientaDePrueba?>(null) }
    BackHandler(enabled = herramienta != null) { herramienta = null }
    Box(Modifier.fillMaxSize()) {
        MunicipalBackdrop(Modifier.matchParentSize())
        val pantalla = Modifier.fillMaxSize().safeDrawingPadding()
        if (herramienta == null) {
            NavegacionAgente(pantalla, inicio = { modificador ->
                Column(modificador) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
                        AtajoDePrueba(onClick = {
                            viewModel.cancelarMarcacion()
                            herramienta = HerramientaDePrueba.KIOSCO
                        }) { Icon(painterResource(R.drawable.ic_beacon), "Kiosco", modifier = Modifier.size(19.dp)) }
                        AtajoDePrueba(onClick = {
                            viewModel.cancelarMarcacion()
                            herramienta = HerramientaDePrueba.LABORATORIO
                        }) { Icon(Icons.Outlined.Science, "Laboratorio", modifier = Modifier.size(19.dp)) }
                    }
                    CheckInScreen(estado, viewModel, onRequestPermissions, onOpenLocationSettings, Modifier.weight(1f).fillMaxWidth())
                }
            }, perfil = { modificador ->
                PantallaPerfil("Juan Perez", null, demostracion = true, modificador = modificador,
                    cargarMes = { asistenciaDeDemostracion(it) }, cargarLicencias = { licenciasDeDemostracion(it) })
            }, alAbrirPerfil = viewModel::cancelarMarcacion)
        } else {
            Column(pantalla) {
                AtajoDePrueba(onClick = { herramienta = null }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Volver a Marcar", modifier = Modifier.size(19.dp))
                }
                val espacio = Modifier.weight(1f).fillMaxWidth()
                if (herramienta == HerramientaDePrueba.KIOSCO) {
                    KioskScreen(estado, viewModel, onRequestPermissions, onOpenBluetoothSettings, espacio)
                } else {
                    Box(espacio, contentAlignment = Alignment.TopCenter) {
                        Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
                            LabDesk(estado, viewModel, onRequestPermissions, onExport, onOpenBluetoothSettings, onOpenLocationSettings)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AtajoDePrueba(onClick: () -> Unit, icono: @Composable () -> Unit) {
    IconButton(onClick = onClick) {
        Box(Modifier.size(36.dp).background(MunicipalColors.surface, CircleShape), contentAlignment = Alignment.Center) {
            icono()
        }
    }
}
