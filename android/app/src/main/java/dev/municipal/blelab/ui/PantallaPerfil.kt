package dev.municipal.blelab.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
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
import dev.municipal.blelab.R
import dev.municipal.blelab.production.AsistenciaDiaria
import dev.municipal.blelab.production.DiaPerfil
import dev.municipal.blelab.production.MesPerfil
import dev.municipal.blelab.production.SolicitudLicencia
import dev.municipal.blelab.production.calendarioDeMes
import dev.municipal.blelab.production.fechaLegible
import dev.municipal.blelab.production.fechaMunicipal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val nombresSemana = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")

@Composable
internal fun PantallaPerfil(
    nombre: String?, legajo: String?, demostracion: Boolean, modificador: Modifier = Modifier,
    foto: ByteArray? = null, cargarMes: suspend (MesPerfil) -> List<AsistenciaDiaria>,
    cargarLicencias: suspend (Int) -> List<SolicitudLicencia>,
) {
    var hoy by remember { mutableStateOf(fechaMunicipal()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hoy = fechaMunicipal() }
    val anio = hoy.take(4).toInt()
    val mesActual = hoy.substring(5, 7).toInt()
    ColumnaMunicipal(modificador, ancho = 660) {
        Text("Perfil", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        Column(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RetratoPerfil(nombre, foto, demostracion)
            if (nombre != null) Text(nombre, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            if (legajo != null) Text("Legajo $legajo", color = MunicipalColors.muted)
            if (demostracion) Text("Datos de demostración", color = MunicipalColors.muted, style = MaterialTheme.typography.labelLarge)
        }
        key(anio) { PerfilDelAnio(anio, mesActual, hoy, cargarMes, cargarLicencias) }
    }
}

@Composable
private fun RetratoPerfil(nombre: String?, foto: ByteArray?, demostracion: Boolean) {
    val retrato = remember(foto) {
        foto?.let { bytes ->
            val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, limites)
            if (limites.outWidth in 1..256 && limites.outHeight in 1..256) {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } else null
        }
    }
    val marco = Modifier.size(84.dp).clip(CircleShape).background(MunicipalColors.surface)
    val descripcion = nombre?.let { "Foto de $it" } ?: "Foto del empleado"
    when {
        demostracion -> Image(painterResource(R.drawable.retrato_juan_perez), descripcion, marco, contentScale = ContentScale.Crop)
        retrato != null -> Image(retrato, descripcion, marco, contentScale = ContentScale.Crop)
        else -> Box(marco, contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Person, contentDescription = null, tint = MunicipalColors.muted, modifier = Modifier.size(34.dp))
        }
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
    val reducirMovimiento = LocalReduceMotion.current
    val asistencia = remember { mutableStateMapOf<MesPerfil, ConsultaPerfil<List<AsistenciaDiaria>>>() }
    val reintentosCompletados = remember { mutableMapOf<MesPerfil, Int>() }
    var licencias by remember { mutableStateOf(ConsultaPerfil<List<SolicitudLicencia>>()) }
    var reintentarMes by remember { mutableIntStateOf(0) }
    var reintentarLicencias by remember { mutableIntStateOf(0) }
    var fechaElegida by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(mesEstable, reintentarMes) {
        val actual = asistencia[mesEstable]
        if (actual?.datos != null && reintentosCompletados[mesEstable] == reintentarMes) return@LaunchedEffect
        if (actual == null || actual.fallo) {
            asistencia[mesEstable] = ConsultaPerfil()
        }
        val resultado = consultar { cargarMes(mesEstable) }
        asistencia[mesEstable] = resultado
        if (resultado.datos != null) reintentosCompletados[mesEstable] = reintentarMes
    }
    LaunchedEffect(reintentarLicencias) {
        if (licencias.datos != null) return@LaunchedEffect
        licencias = ConsultaPerfil()
        licencias = consultar { cargarLicencias(anio) }
    }

    MunicipalGlass(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(enabled = mes.desplazar(-1) != null, onClick = {
                    corrutinas.launch {
                        if (reducirMovimiento) paginas.scrollToPage(mes.numero - 2) else paginas.animateScrollToPage(mes.numero - 2)
                    }
                }) { Icon(Icons.Outlined.ChevronLeft, "Mes anterior") }
                Text(mes.titulo, Modifier.weight(1f).semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
                    style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                IconButton(enabled = mes.desplazar(1) != null, onClick = {
                    corrutinas.launch {
                        if (reducirMovimiento) paginas.scrollToPage(mes.numero) else paginas.animateScrollToPage(mes.numero)
                    }
                }) { Icon(Icons.Outlined.ChevronRight, "Mes siguiente") }
            }
            EstadoDeConsulta(asistencia[mesEstable] ?: ConsultaPerfil<List<AsistenciaDiaria>>(), "asistencia") { reintentarMes++ }
            HorizontalPager(state = paginas, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) { pagina ->
                val visible = MesPerfil(anio, pagina + 1)
                val registros = asistencia[visible]?.datos.orEmpty()
                val semanas = remember(visible, hoy, registros, licencias.datos) {
                    calendarioDeMes(visible, hoy, registros, licencias.datos.orEmpty())
                }
                CalendarioPerfil(semanas, hoy) { fechaElegida = it.fecha }
            }
            LeyendaPerfil()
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
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 266.dp || LocalDensity.current.fontScale >= 1.5f) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                semanas.flatten().filterNotNull().forEach { dia ->
                    TextButton(onClick = { elegir(dia) }, modifier = Modifier.fillMaxWidth()) {
                        Text(describirDia(dia), Modifier.fillMaxWidth())
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    nombresSemana.forEach { nombre ->
                        Text(nombre, Modifier.weight(1f).padding(bottom = 6.dp), color = MunicipalColors.muted,
                            style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                    }
                }
                semanas.forEach { semana ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        semana.forEach { dia ->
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
    val eventos = remember(dia) { eventosDelDia(dia) }
    val tinta = if (eventos.isEmpty()) MunicipalColors.ink else MunicipalColors.surface
    Box(
        modificador
            .clickable(role = Role.Button, onClick = elegir)
            .clearAndSetSemantics {
                contentDescription = describirDia(dia)
                role = Role.Button
                onClick {
                    elegir()
                    true
                }
            }
            .drawBehind {
                val diametro = 34.dp.toPx()
                val radio = diametro / 2f
                val inicio = Offset(center.x - radio, center.y - radio)
                val tamano = Size(diametro, diametro)
                if (eventos.size <= 1) {
                    val fondo = eventos.firstOrNull()?.let { colorSrgb(it.color) } ?: MunicipalColors.muted.copy(alpha = 0.08f)
                    drawCircle(fondo, radius = radio, center = center)
                } else {
                    val sector = 360f / eventos.size
                    eventos.forEachIndexed { indice, evento ->
                        drawArc(colorSrgb(evento.color), -90f + indice * sector, sector, useCenter = true, topLeft = inicio, size = tamano)
                    }
                }
                if (hoy) {
                    val grosor = 2.dp.toPx()
                    drawCircle(MunicipalColors.action, radius = radio - grosor / 2f, center = center, style = Stroke(width = grosor))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(dia.numero.toString(), style = MaterialTheme.typography.labelLarge, color = tinta)
    }
}

private fun describirDia(dia: DiaPerfil): String = (listOf(fechaLegible(dia.fecha), dia.situacion) + dia.condiciones).joinToString(". ")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LeyendaPerfil() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        EventoCalendario.entries.forEach { evento ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(colorSrgb(evento.color), CircleShape))
                Text(evento.titulo, color = MunicipalColors.muted, style = MaterialTheme.typography.labelMedium)
            }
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
