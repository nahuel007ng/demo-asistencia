package dev.municipal.blelab.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val nombresSemana = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")

@Immutable
private data class CeldaDiaUi(
    val dia: DiaPerfil,
    val esHoy: Boolean,
    val eventos: List<EventoCalendario>,
    val descripcion: String,
)

@Immutable
private data class CalendarioMesUi(
    val semanas: List<List<CeldaDiaUi?>>,
    val diasPlanos: List<CeldaDiaUi>,
)

private fun construirCalendarioMesUi(
    mes: MesPerfil,
    hoy: String,
    registros: List<AsistenciaDiaria>,
    licencias: List<SolicitudLicencia>,
): CalendarioMesUi {
    val semanasBase = calendarioDeMes(mes, hoy, registros, licencias).map { semana ->
        semana.map { dia ->
            dia?.let {
                CeldaDiaUi(
                    dia = it,
                    esHoy = it.fecha == hoy,
                    eventos = eventosDelDia(it),
                    descripcion = describirDia(it),
                )
            }
        }
    }
    val semanasCompletas = if (semanasBase.size >= 6) {
        semanasBase
    } else {
        semanasBase + List(6 - semanasBase.size) { List(7) { null } }
    }
    return CalendarioMesUi(
        semanas = semanasCompletas,
        diasPlanos = semanasCompletas.asSequence().flatten().filterNotNull().toList(),
    )
}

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
    val colores = TemaMunicipal.colores
    val espacioBarra = LocalEspacioBarraInferior.current
    val configuracion = LocalConfiguration.current
    val vistaLista = configuracion.screenWidthDp < 322 || LocalDensity.current.fontScale >= 1.5f

    Column(modificador) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, top = 4.dp, end = 16.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InterruptorTema()
        }
        key(anio) {
            val paginas = rememberPagerState(initialPage = mesActual - 1) { 12 }
            val corrutinas = rememberCoroutineScope()
            val reducirMovimiento = LocalReduceMotion.current
            val asistencia = remember { mutableStateMapOf<MesPerfil, ConsultaPerfil<List<AsistenciaDiaria>>>() }
            val enCurso = remember { mutableSetOf<MesPerfil>() }
            val reintentosCompletados = remember { mutableMapOf<MesPerfil, Int>() }
            var licencias by remember { mutableStateOf(ConsultaPerfil<List<SolicitudLicencia>>()) }
            var reintentarMes by remember { mutableIntStateOf(0) }
            var reintentarLicencias by remember { mutableIntStateOf(0) }
            var fechaElegida by rememberSaveable { mutableStateOf<String?>(null) }

            suspend fun asegurarMes(objetivo: MesPerfil, forzar: Boolean = false): Boolean {
                val actual = asistencia[objetivo]
                if (!forzar && actual?.datos != null) return true
                if (!enCurso.add(objetivo)) return false
                return try {
                    if (actual == null || actual.fallo) {
                        asistencia[objetivo] = ConsultaPerfil()
                    }
                    val resultado = consultar { cargarMes(objetivo) }
                    asistencia[objetivo] = resultado
                    resultado.datos != null
                } finally {
                    enCurso.remove(objetivo)
                }
            }

            val mesObjetivo by remember(anio, paginas) {
                derivedStateOf { MesPerfil(anio, paginas.targetPage + 1) }
            }

            LaunchedEffect(mesObjetivo, reintentarMes) {
                val forzar = reintentosCompletados[mesObjetivo] != reintentarMes
                val ok = asegurarMes(mesObjetivo, forzar = forzar)
                if (ok) {
                    reintentosCompletados[mesObjetivo] = reintentarMes
                    for (vecino in mesesParaPrecargar(mesObjetivo)) {
                        launch { asegurarMes(vecino) }
                    }
                }
            }

            LaunchedEffect(reintentarLicencias) {
                if (licencias.datos != null) return@LaunchedEffect
                licencias = ConsultaPerfil()
                licencias = consultar { cargarLicencias(anio) }
            }

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 660.dp).fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, top = 24.dp, end = 20.dp, bottom = 24.dp + espacioBarra),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "titulo") {
                        Text(
                            "Perfil",
                            style = MaterialTheme.typography.headlineLarge,
                            color = colores.texto,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    item(key = "retrato") {
                        Column(
                            Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            RetratoPerfil(nombre, foto, demostracion)
                            if (nombre != null) {
                                Text(nombre, style = MaterialTheme.typography.headlineSmall, color = colores.texto, textAlign = TextAlign.Center)
                            }
                            if (legajo != null) Text("Legajo $legajo", color = colores.secundario)
                            if (demostracion) {
                                Text("Datos de demostración", color = colores.secundario, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    item(key = "calendario") {
                        MunicipalGlass(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                EncabezadoMes(anio, paginas, reducirMovimiento, corrutinas)
                                EstadoAsistenciaMes(anio, paginas, asistencia) { reintentarMes++ }
                                HorizontalPager(
                                    state = paginas,
                                    beyondViewportPageCount = 1,
                                    key = { it },
                                    modifier = Modifier.fillMaxWidth().then(if (vistaLista) Modifier else Modifier.height(326.dp)),
                                    verticalAlignment = Alignment.Top,
                                ) { pagina ->
                                    val visible = MesPerfil(anio, pagina + 1)
                                    val registros = asistencia[visible]?.datos
                                    val calendario = remember(visible, hoy, registros, licencias.datos) {
                                        construirCalendarioMesUi(visible, hoy, registros.orEmpty(), licencias.datos.orEmpty())
                                    }
                                    CalendarioPerfil(calendario, vistaLista) { fechaElegida = it.fecha }
                                }
                                LeyendaPerfil()
                            }
                        }
                    }
                    item(key = "licencias") {
                        TarjetaLicencias(licencias) { reintentarLicencias++ }
                    }
                }
            }

            if (fechaElegida != null) {
                val mesDialogo = MesPerfil(anio, paginas.currentPage + 1)
                val registrosMes = asistencia[mesDialogo]?.datos
                val calendarioDialogo = remember(mesDialogo, hoy, registrosMes, licencias.datos) {
                    construirCalendarioMesUi(mesDialogo, hoy, registrosMes.orEmpty(), licencias.datos.orEmpty())
                }
                val registro = remember(calendarioDialogo, fechaElegida) {
                    calendarioDialogo.diasPlanos.firstOrNull { it.dia.fecha == fechaElegida }?.dia
                }
                if (registro != null) {
                    val situacion = if (!registro.futuro && registrosMes == null) "Asistencia no disponible" else registro.situacion
                    AlertDialog(
                        onDismissRequest = { fechaElegida = null },
                        title = { Text(fechaLegible(registro.fecha)) },
                        text = {
                            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(situacion)
                                registro.condiciones.forEach { Text(it) }
                                registro.entrada?.let { Text("Entrada $it") }
                                registro.salida?.let { Text("Salida $it") }
                            }
                        },
                        confirmButton = { TextButton(onClick = { fechaElegida = null }) { Text("Cerrar") } },
                    )
                }
            }
        }
    }
}

@Composable
private fun EncabezadoMes(
    anio: Int,
    paginas: PagerState,
    reducirMovimiento: Boolean,
    corrutinas: CoroutineScope,
) {
    val mes by remember(anio, paginas) {
        derivedStateOf { MesPerfil(anio, paginas.currentPage + 1) }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(enabled = mes.desplazar(-1) != null, onClick = {
            corrutinas.launch {
                if (reducirMovimiento) paginas.scrollToPage(mes.numero - 2) else paginas.animateScrollToPage(mes.numero - 2)
            }
        }) { Icon(Icons.Outlined.ChevronLeft, "Mes anterior") }
        Text(
            mes.titulo,
            Modifier.weight(1f).semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        IconButton(enabled = mes.desplazar(1) != null, onClick = {
            corrutinas.launch {
                if (reducirMovimiento) paginas.scrollToPage(mes.numero) else paginas.animateScrollToPage(mes.numero)
            }
        }) { Icon(Icons.Outlined.ChevronRight, "Mes siguiente") }
    }
}

@Composable
private fun EstadoAsistenciaMes(
    anio: Int,
    paginas: PagerState,
    asistencia: Map<MesPerfil, ConsultaPerfil<List<AsistenciaDiaria>>>,
    reintentar: () -> Unit,
) {
    val mesObjetivo by remember(anio, paginas) {
        derivedStateOf { MesPerfil(anio, paginas.targetPage + 1) }
    }
    val consulta = asistencia[mesObjetivo] ?: ConsultaPerfil<List<AsistenciaDiaria>>()
    EstadoDeConsulta(consulta, "asistencia", reintentar)
}

@Composable
private fun RetratoPerfil(nombre: String?, foto: ByteArray?, demostracion: Boolean) {
    val colores = TemaMunicipal.colores
    val retrato = remember(foto) {
        foto?.let { bytes ->
            val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, limites)
            if (limites.outWidth in 1..256 && limites.outHeight in 1..256) {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            } else null
        }
    }
    val marco = Modifier.size(84.dp).clip(CircleShape).background(colores.superficie)
    val descripcion = nombre?.let { "Foto de $it" } ?: "Foto del empleado"
    when {
        demostracion -> Image(painterResource(R.drawable.retrato_juan_perez), descripcion, marco, contentScale = ContentScale.Crop)
        retrato != null -> Image(retrato, descripcion, marco, contentScale = ContentScale.Crop)
        else -> Box(marco, contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Person, contentDescription = null, tint = colores.secundario, modifier = Modifier.size(34.dp))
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
private fun CalendarioPerfil(
    calendario: CalendarioMesUi,
    vistaLista: Boolean,
    elegir: (DiaPerfil) -> Unit,
) {
    val colores = TemaMunicipal.colores
    if (vistaLista) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            calendario.diasPlanos.forEach { celda ->
                TextButton(onClick = { elegir(celda.dia) }, modifier = Modifier.fillMaxWidth()) {
                    Text(celda.descripcion, Modifier.fillMaxWidth())
                }
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth()) {
                nombresSemana.forEach { nombre ->
                    Text(
                        nombre,
                        Modifier.weight(1f).padding(bottom = 6.dp),
                        color = colores.secundario,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            calendario.semanas.forEach { semana ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    semana.forEach { celda ->
                        val espacio = Modifier.weight(1f).height(48.dp)
                        if (celda == null) Box(espacio)
                        else CeldaPerfil(celda, espacio) { elegir(celda.dia) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CeldaPerfil(celda: CeldaDiaUi, modificador: Modifier, elegir: () -> Unit) {
    val colores = TemaMunicipal.colores
    val oscuro = TemaMunicipal.oscuro
    val eventos = celda.eventos
    val tinta = if (eventos.isEmpty()) colores.texto else colorSrgb(PaletaOscura.superficie)
    val fondoVacio = colores.secundario.copy(alpha = if (oscuro) 0.08f else 0.14f)
    val colorHoy = colores.acento
    Box(
        modificador
            .clickable(role = Role.Button, onClick = elegir)
            .clearAndSetSemantics {
                contentDescription = celda.descripcion
                role = Role.Button
                onClick {
                    elegir()
                    true
                }
            }
            .drawWithCache {
                val diametro = 34.dp.toPx()
                val radio = diametro / 2f
                val inicio = Offset(size.width / 2f - radio, size.height / 2f - radio)
                val tamano = Size(diametro, diametro)
                val centro = Offset(size.width / 2f, size.height / 2f)
                val grosorHoy = 2.dp.toPx()
                val trazoHoy = Stroke(width = grosorHoy)
                val colorUnico = eventos.firstOrNull()?.let { colorSrgb(it.color) } ?: fondoVacio
                val coloresEventos = if (eventos.size > 1) eventos.map { colorSrgb(it.color) } else emptyList()
                val sector = if (coloresEventos.isNotEmpty()) 360f / coloresEventos.size else 0f
                onDrawBehind {
                    if (coloresEventos.isEmpty()) {
                        drawCircle(colorUnico, radius = radio, center = centro)
                    } else {
                        coloresEventos.forEachIndexed { indice, colorEvento ->
                            drawArc(colorEvento, -90f + indice * sector, sector, useCenter = true, topLeft = inicio, size = tamano)
                        }
                    }
                    if (celda.esHoy) {
                        drawCircle(colorHoy, radius = radio - grosorHoy / 2f, center = centro, style = trazoHoy)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(celda.dia.numero.toString(), style = MaterialTheme.typography.labelLarge, color = tinta)
    }
}

private fun describirDia(dia: DiaPerfil): String = (listOf(fechaLegible(dia.fecha), dia.situacion) + dia.condiciones).joinToString(". ")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LeyendaPerfil() {
    val colores = TemaMunicipal.colores
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        EventoCalendario.entries.forEach { evento ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(colorSrgb(evento.color), CircleShape))
                Text(evento.titulo, color = colores.secundario, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun TarjetaLicencias(consulta: ConsultaPerfil<List<SolicitudLicencia>>, reintentar: () -> Unit) {
    val colores = TemaMunicipal.colores
    MunicipalGlass(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            EncabezadoPerfil("Licencias")
            EstadoDeConsulta(consulta, "licencias", reintentar)
            if (consulta.datos?.isEmpty() == true) Text("Todavía no hay solicitudes de licencia.", color = colores.secundario)
            consulta.datos.orEmpty().forEachIndexed { indice, solicitud ->
                if (indice > 0) HorizontalDivider(color = colores.secundario.copy(alpha = 0.25f))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(solicitud.tipo, style = MaterialTheme.typography.titleMedium, color = colores.texto)
                    Text("${fechaLegible(solicitud.desde)} al ${fechaLegible(solicitud.hasta)}", color = colores.secundario)
                    Text(solicitud.estado.titulo, style = MaterialTheme.typography.labelLarge, color = colores.texto)
                }
            }
        }
    }
}

@Composable
private fun EncabezadoPerfil(titulo: String) {
    Text(titulo, style = MaterialTheme.typography.titleLarge, color = TemaMunicipal.colores.texto, modifier = Modifier.semantics { heading() })
}

@Composable
private fun EstadoDeConsulta(consulta: ConsultaPerfil<*>, seccion: String, reintentar: () -> Unit) {
    if (consulta.datos == null) {
        val colores = TemaMunicipal.colores
        val mensaje = if (consulta.fallo) "No se pudo consultar $seccion." else "Cargando $seccion…"
        Text(mensaje, color = colores.secundario, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (consulta.fallo) TextButton(onClick = reintentar) { Text("Reintentar $seccion") }
    }
}
