package dev.municipal.blelab.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.municipal.blelab.production.AsistenciaDiaria
import dev.municipal.blelab.production.DiaPerfil
import dev.municipal.blelab.production.EstadoAsistencia
import dev.municipal.blelab.production.MesPerfil
import dev.municipal.blelab.production.SolicitudLicencia
import dev.municipal.blelab.production.calendarioDeMes
import dev.municipal.blelab.production.fechaLegible
import dev.municipal.blelab.production.fechaMunicipal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun PantallaPerfil(
    nombre: String?, legajo: String?, demostracion: Boolean, modificador: Modifier = Modifier,
    cerrar: (() -> Unit)? = null, cargarMes: suspend (MesPerfil) -> List<AsistenciaDiaria>,
    cargarLicencias: suspend (Int) -> List<SolicitudLicencia>,
) {
    var hoy by remember { mutableStateOf(fechaMunicipal()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hoy = fechaMunicipal() }
    val anio = hoy.take(4).toInt()
    val mesActual = hoy.substring(5, 7).toInt()
    ColumnaMunicipal(modificador, ancho = 660) {
        if (cerrar != null) TextButton(onClick = cerrar) { Text("Volver al laboratorio") }
        Text("Perfil", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        if (demostracion) AvisoDeInterfaz("Datos de demostración", Modifier.fillMaxWidth())
        if (nombre != null || legajo != null) {
            MunicipalGlass(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (nombre != null) Text(nombre, style = MaterialTheme.typography.titleLarge)
                    if (legajo != null) Text("Legajo $legajo", color = MunicipalColors.muted)
                }
            }
        }
        key(anio) { PerfilDelAnio(anio, mesActual, hoy, cargarMes, cargarLicencias) }
    }
}

private data class ConsultaPerfil<T>(val datos: T? = null, val fallo: Boolean = false)

private suspend fun <T> consultar(operacion: suspend () -> T): ConsultaPerfil<T> = try {
    ConsultaPerfil(datos = operacion())
} catch (cancelacion: CancellationException) {
    throw cancelacion
} catch (_: Exception) {
    ConsultaPerfil(fallo = true)
}

@Composable
private fun PerfilDelAnio(
    anio: Int, mesActual: Int, hoy: String, cargarMes: suspend (MesPerfil) -> List<AsistenciaDiaria>,
    cargarLicencias: suspend (Int) -> List<SolicitudLicencia>,
) {
    val paginas = rememberPagerState(initialPage = mesActual - 1) { 12 }
    val mes = MesPerfil(anio, paginas.currentPage + 1)
    val mesEstable = MesPerfil(anio, paginas.settledPage + 1)
    val corrutinas = rememberCoroutineScope()
    val asistencia = remember { mutableStateMapOf<MesPerfil, ConsultaPerfil<List<AsistenciaDiaria>>>() }
    var licencias by remember { mutableStateOf(ConsultaPerfil<List<SolicitudLicencia>>()) }
    var reintentarMes by remember { mutableIntStateOf(0) }
    var reintentarLicencias by remember { mutableIntStateOf(0) }
    var fechaElegida by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(mesEstable, reintentarMes) {
        asistencia[mesEstable] = ConsultaPerfil()
        asistencia[mesEstable] = consultar { cargarMes(mesEstable) }
    }
    LaunchedEffect(reintentarLicencias) {
        licencias = ConsultaPerfil()
        licencias = consultar { cargarLicencias(anio) }
    }

    MunicipalGlass(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            EncabezadoPerfil("Asistencia")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = mes.desplazar(-1) != null, onClick = {
                    corrutinas.launch { paginas.scrollToPage(mes.numero - 2) }
                }) { Text("Anterior") }
                Text(mes.titulo, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                TextButton(enabled = mes.desplazar(1) != null, onClick = {
                    corrutinas.launch { paginas.scrollToPage(mes.numero) }
                }) { Text("Siguiente") }
            }
            HorizontalPager(state = paginas, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) { pagina ->
                val visible = MesPerfil(anio, pagina + 1)
                val registros = asistencia[visible]?.datos.orEmpty()
                CalendarioPerfil(calendarioDeMes(visible, hoy, registros, licencias.datos.orEmpty()), hoy) { fechaElegida = it.fecha }
            }
            LeyendaPerfil()
            EstadoDeConsulta(asistencia[mesEstable] ?: ConsultaPerfil<List<AsistenciaDiaria>>(), "asistencia") { reintentarMes++ }
        }
    }
    TarjetaLicencias(licencias) { reintentarLicencias++ }

    if (fechaElegida != null) {
        val registro = calendarioDeMes(mes, hoy, asistencia[mes]?.datos.orEmpty(), licencias.datos.orEmpty())
            .asSequence().flatten().filterNotNull().firstOrNull { it.fecha == fechaElegida }
        if (registro != null) {
            val situacion = if (!registro.futuro && asistencia[mes]?.datos == null) "Asistencia no disponible" else registro.situacion
            AlertDialog(onDismissRequest = { fechaElegida = null }, title = { Text(fechaLegible(registro.fecha)) }, text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(situacion)
                    registro.condiciones.forEach { Text(it) }
                    registro.entrada?.let { Text("Entrada $it") }
                    registro.salida?.let { Text("Salida $it") }
                }
            }, confirmButton = { TextButton(onClick = { fechaElegida = null }) { Text("Cerrar") } })
        }
    }
}

@Composable
private fun CalendarioPerfil(semanas: List<List<DiaPerfil?>>, hoy: String, elegir: (DiaPerfil) -> Unit) {
    val nombres = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < (24 + semanas.size * 48).dp || LocalDensity.current.fontScale >= 1.5f) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                semanas.flatten().filterNotNull().forEach { dia ->
                    TextButton(onClick = { elegir(dia) }, modifier = Modifier.fillMaxWidth()) {
                        Text(describirDia(dia), Modifier.fillMaxWidth())
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                for ((posicion, nombre) in nombres.withIndex()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(nombre, Modifier.width(26.dp), color = MunicipalColors.muted, style = MaterialTheme.typography.labelSmall)
                        semanas.forEach { semana ->
                            val dia = semana[posicion]
                            val celda = Modifier.weight(1f).heightIn(min = 48.dp)
                            if (dia == null) Box(celda)
                            else CeldaPerfil(dia, dia.fecha == hoy, celda) { elegir(dia) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CeldaPerfil(dia: DiaPerfil, hoy: Boolean, modificador: Modifier, elegir: () -> Unit) {
    val forma = RoundedCornerShape(8.dp)
    val color = dia.estado?.let(::colorAsistencia) ?: MunicipalColors.muted
    val borde = if (hoy) MunicipalColors.sky else color.copy(alpha = if (dia.finDeSemana || dia.estado != null) 0.65f else 0.21f)
    val indicios = listOfNotNull(dia.estado?.simbolo, "F".takeIf { dia.feriado != null }, "L".takeIf { dia.licencias.isNotEmpty() })
    Column(
        modificador.clip(forma).background(color.copy(alpha = if (dia.estado != null) 0.22f else 0.04f))
            .border(if (hoy) 2.dp else 1.dp, borde, forma)
            .clickable(role = Role.Button, onClick = elegir)
            .clearAndSetSemantics {
                contentDescription = describirDia(dia)
                role = Role.Button
                onClick {
                    elegir()
                    true
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text(dia.numero.toString(), style = MaterialTheme.typography.labelLarge, color = MunicipalColors.ink)
        if (indicios.isNotEmpty()) Text(indicios.joinToString(" "), style = MaterialTheme.typography.labelSmall, color = MunicipalColors.ink)
    }
}

private fun describirDia(dia: DiaPerfil): String = (listOf(fechaLegible(dia.fecha), dia.situacion) + dia.condiciones).joinToString(". ")

private fun colorAsistencia(estado: EstadoAsistencia): Color = when (estado) {
    EstadoAsistencia.CORRECTA -> colorSrgb(PaletaOscura.confirmacion)
    EstadoAsistencia.TARDANZA -> colorSrgb(0xF6C445)
    EstadoAsistencia.AUSENCIA -> colorSrgb(PaletaOscura.error)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LeyendaPerfil() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        EstadoAsistencia.entries.forEach { estado ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(estado.simbolo, color = colorAsistencia(estado), style = MaterialTheme.typography.labelLarge)
                Text(estado.titulo, color = MunicipalColors.muted, style = MaterialTheme.typography.labelMedium)
            }
        }
        listOf("F Feriado", "L Licencia aprobada", "Sáb y dom · Fin de semana").forEach {
            Text(it, color = MunicipalColors.muted, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun TarjetaLicencias(consulta: ConsultaPerfil<List<SolicitudLicencia>>, reintentar: () -> Unit) {
    MunicipalGlass(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            EncabezadoPerfil("Licencias")
            EstadoDeConsulta(consulta, "licencias", reintentar)
            if (consulta.datos?.isEmpty() == true) Text("Todavía no hay solicitudes de licencia.", color = MunicipalColors.muted)
            consulta.datos.orEmpty().forEachIndexed { indice, solicitud ->
                if (indice > 0) HorizontalDivider(color = MunicipalColors.muted.copy(alpha = 0.25f))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(solicitud.tipo, style = MaterialTheme.typography.titleMedium)
                    Text("${fechaLegible(solicitud.desde)} al ${fechaLegible(solicitud.hasta)}", color = MunicipalColors.muted)
                    Text(solicitud.estado.titulo, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun EncabezadoPerfil(titulo: String) {
    Text(titulo, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
}

@Composable
private fun EstadoDeConsulta(consulta: ConsultaPerfil<*>, seccion: String, reintentar: () -> Unit) {
    if (consulta.datos == null) {
        val mensaje = if (consulta.fallo) "No se pudo consultar $seccion." else "Cargando $seccion…"
        Text(mensaje, color = MunicipalColors.muted, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (consulta.fallo) TextButton(onClick = reintentar) { Text("Reintentar $seccion") }
    }
}
