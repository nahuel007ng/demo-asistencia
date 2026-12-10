package dev.municipal.blelab.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.municipal.blelab.R
import dev.municipal.blelab.production.AsistenciaDiaria
import dev.municipal.blelab.production.MesPerfil
import dev.municipal.blelab.production.SolicitudLicencia
import dev.municipal.blelab.production.asistenciaDeDemostracion
import dev.municipal.blelab.production.licenciasDeDemostracion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private enum class HerramientaDePrueba { KIOSCO, LABORATORIO }

@Composable
fun LabApp(
    viewModel: LabViewModel,
    onRequestPermissions: (List<String>) -> Unit,
    onExport: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
) {
    var herramienta by rememberSaveable { mutableStateOf<HerramientaDePrueba?>(null) }
    BackHandler(enabled = herramienta != null) { herramienta = null }
    Box(Modifier.fillMaxSize()) {
        val pantalla = Modifier.fillMaxSize().safeDrawingPadding()
        if (herramienta == null) {
            NavegacionAgente(pantalla, inicio = { modificador ->
                val estadoMarcacion by remember(viewModel) {
                    viewModel.state.map {
                        EstadoMarcacionLab(
                            checkIn = it.checkIn,
                            capturaEnCurso = it.capturePhase == "running" || it.capturePhase == "gap",
                            ubicacionActiva = it.capabilities.locationServiceEnabled,
                        )
                    }.distinctUntilChanged()
                }.collectAsState(EstadoMarcacionLab())
                Column(modificador) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, top = 4.dp, end = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InterruptorTema()
                        Row {
                            AtajoDePrueba(onClick = {
                                viewModel.cancelarMarcacion()
                                herramienta = HerramientaDePrueba.KIOSCO
                            }) { Icon(painterResource(R.drawable.ic_beacon), "Kiosco", modifier = Modifier.size(19.dp)) }
                            AtajoDePrueba(onClick = {
                                viewModel.cancelarMarcacion()
                                herramienta = HerramientaDePrueba.LABORATORIO
                            }) { Icon(Icons.Outlined.Science, "Laboratorio", modifier = Modifier.size(19.dp)) }
                        }
                    }
                    CheckInScreen(estadoMarcacion, viewModel, onRequestPermissions, onOpenLocationSettings, Modifier.weight(1f).fillMaxWidth())
                }
            }, perfil = { modificador ->
                val cargarMesDemo = remember {
                    val operacion: suspend (MesPerfil) -> List<AsistenciaDiaria> = { mes ->
                        withContext(Dispatchers.Default) { asistenciaDeDemostracion(mes) }
                    }
                    operacion
                }
                val cargarLicenciasDemo = remember {
                    val operacion: suspend (Int) -> List<SolicitudLicencia> = { anio ->
                        withContext(Dispatchers.Default) { licenciasDeDemostracion(anio) }
                    }
                    operacion
                }
                PantallaPerfil(
                    "Juan Perez",
                    null,
                    demostracion = true,
                    modificador = modificador,
                    cargarMes = cargarMesDemo,
                    cargarLicencias = cargarLicenciasDemo,
                )
            }, alAbrirPerfil = viewModel::cancelarMarcacion)
        } else {
            val estado by viewModel.state.collectAsState()
            Column(pantalla) {
                AtajoDePrueba(onClick = { herramienta = null }) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        "Volver a Marcar",
                        modifier = Modifier.size(19.dp).offset(x = DesfaseOpticoIcono.VOLVER.xDp.dp),
                    )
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
    BotonCristal(onClick, Modifier.size(48.dp), secundario = true, margen = 6.dp, contenido = icono)
}
