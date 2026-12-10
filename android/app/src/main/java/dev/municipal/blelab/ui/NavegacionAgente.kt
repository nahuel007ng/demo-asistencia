package dev.municipal.blelab.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
internal fun NavegacionAgente(
    modificador: Modifier,
    inicio: @Composable (Modifier) -> Unit,
    perfil: @Composable (Modifier) -> Unit,
    alAbrirPerfil: () -> Unit = {},
) {
    var muestraPerfil by rememberSaveable { mutableStateOf(false) }
    val estadoPantallas = rememberSaveableStateHolder()
    CompositionLocalProvider(LocalEspacioBarraInferior provides 88.dp) {
        Box(modificador) {
            ContenedorPestanas(
                muestraPerfil = muestraPerfil,
                estadoPantallas = estadoPantallas,
                inicio = inicio,
                perfil = perfil,
                modificador = Modifier.fillMaxSize(),
            )
            BarraAgente(
                muestraPerfil = muestraPerfil,
                marcar = { muestraPerfil = false },
                abrirPerfil = {
                    if (!muestraPerfil) alAbrirPerfil()
                    muestraPerfil = true
                },
                modificador = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun ContenedorPestanas(
    muestraPerfil: Boolean,
    estadoPantallas: SaveableStateHolder,
    inicio: @Composable (Modifier) -> Unit,
    perfil: @Composable (Modifier) -> Unit,
    modificador: Modifier = Modifier,
) {
    var perfilMontado by rememberSaveable { mutableStateOf(muestraPerfil) }
    if (muestraPerfil && !perfilMontado) perfilMontado = true
    Layout(
        content = {
            estadoPantallas.SaveableStateProvider(false) {
                Box(if (muestraPerfil) Modifier.clearAndSetSemantics {} else Modifier) {
                    inicio(Modifier.fillMaxSize())
                }
            }
            if (perfilMontado) {
                estadoPantallas.SaveableStateProvider(true) {
                    Box(if (!muestraPerfil) Modifier.clearAndSetSemantics {} else Modifier) {
                        perfil(Modifier.fillMaxSize())
                    }
                }
            }
        },
        modifier = modificador,
    ) { medibles, restricciones ->
        val indiceActivo = if (muestraPerfil && medibles.size > 1) 1 else 0
        val medido = medibles[indiceActivo].measure(restricciones)
        layout(restricciones.maxWidth, restricciones.maxHeight) {
            medido.place(0, 0)
        }
    }
}

@Composable
private fun BarraAgente(
    muestraPerfil: Boolean,
    marcar: () -> Unit,
    abrirPerfil: () -> Unit,
    modificador: Modifier = Modifier,
) {
    Box(
        modificador.fillMaxWidth().padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        CapsulaGlassTabs(
            seleccionDerecha = muestraPerfil,
            alElegirIzquierda = marcar,
            alElegirDerecha = abrirPerfil,
            anchoMaximo = 340.dp,
            altoOpcion = 48.dp,
            rellenoPista = 4.dp,
            separacionOpciones = 4.dp,
            flotante = true,
            modificador = Modifier.fillMaxWidth(),
            opcionIzquierda = { tono, pastilla ->
                PestanaAgente(
                    nombre = "Marcar",
                    icono = Icons.Outlined.QrCodeScanner,
                    tamanoIcono = TamanoIconoPestana.QR.dp,
                    seleccionada = !muestraPerfil,
                    tono = tono,
                    pastilla = pastilla,
                    seleccionar = marcar,
                    modificador = Modifier.weight(1f),
                )
            },
            opcionDerecha = { tono, pastilla ->
                PestanaAgente(
                    nombre = "Perfil",
                    icono = Icons.Outlined.Person,
                    tamanoIcono = TamanoIconoPestana.PERFIL.dp,
                    seleccionada = muestraPerfil,
                    tono = tono,
                    pastilla = pastilla,
                    seleccionar = abrirPerfil,
                    modificador = Modifier.weight(1f),
                )
            },
        )
    }
}

@Composable
internal fun InterruptorTema(modificador: Modifier = Modifier) {
    val oscuro = TemaMunicipal.oscuro
    val cambiar = TemaMunicipal.cambiarModo
    val oscuroActual by rememberUpdatedState(oscuro)
    val cambiarActual by rememberUpdatedState(cambiar)
    val reducirMovimiento = LocalReduceMotion.current
    val derechaAIzquierda = LocalLayoutDirection.current == LayoutDirection.Rtl
    val densidad = LocalDensity.current
    val capaPista = recordarFondoOptico()
    val corrutinas = rememberCoroutineScope()

    val anchoPistaDp = 106.dp
    val altoPistaDp = 36.dp
    val anchoPerillaDp = 42.dp
    val altoPerillaDp = 30.dp
    val margenPerillaDp = 3.dp
    val anchoPistaPx = with(densidad) { anchoPistaDp.toPx() }
    val anchoPerillaPx = with(densidad) { anchoPerillaDp.toPx() }
    val margenPx = with(densidad) { margenPerillaDp.toPx() }
    val recorridoPx = (anchoPistaPx - anchoPerillaPx - margenPx * 2f).coerceAtLeast(1f)
    val umbralArrastrePx = with(densidad) { 3.dp.toPx() }

    val objetivoPosicion = if (oscuro) 1f else 0f
    val progresoPosicion = remember { Animatable(objetivoPosicion) }
    val progresoLente = remember { Animatable(0f) }
    val luzToque = remember { Animatable(0f) }
    val destelloLlegada = remember { Animatable(0f) }
    var presionado by remember { mutableStateOf(false) }
    var arrastrando by remember { mutableStateOf(false) }
    var habiaViajado by remember { mutableStateOf(false) }
    var puntoLuz by remember { mutableStateOf(Offset.Zero) }

    val viajando by remember(objetivoPosicion) {
        derivedStateOf { abs(progresoPosicion.value - objetivoPosicion) > 0.02f }
    }
    val lenteActiva by remember(objetivoPosicion, reducirMovimiento) {
        derivedStateOf {
            !reducirMovimiento && (
                presionado ||
                    arrastrando ||
                    viajando ||
                    progresoLente.value > 0.01f ||
                    luzToque.value > 0.01f ||
                    destelloLlegada.value > 0.01f
                )
        }
    }

    LaunchedEffect(objetivoPosicion, arrastrando, reducirMovimiento) {
        if (arrastrando) return@LaunchedEffect
        if (reducirMovimiento) {
            progresoPosicion.snapTo(objetivoPosicion)
            return@LaunchedEffect
        }
        if (abs(progresoPosicion.value - objetivoPosicion) > 0.005f) {
            progresoPosicion.animateTo(objetivoPosicion, spring(dampingRatio = 0.70f, stiffness = 225f))
        }
    }

    LaunchedEffect(presionado, arrastrando, viajando, reducirMovimiento) {
        if (reducirMovimiento) {
            progresoLente.snapTo(0f)
            luzToque.snapTo(0f)
            destelloLlegada.snapTo(0f)
            habiaViajado = false
            return@LaunchedEffect
        }
        if (presionado || arrastrando || viajando) {
            if (viajando) habiaViajado = true
            launch { progresoLente.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 280f)) }
            if (presionado || arrastrando) {
                launch { luzToque.animateTo(1f, tween(140)) }
            }
        } else {
            if (habiaViajado) {
                habiaViajado = false
                puntoLuz = Offset.Zero
                launch {
                    destelloLlegada.animateTo(1f, tween(70))
                    destelloLlegada.animateTo(0f, tween(240))
                }
            }
            launch { progresoLente.animateTo(0f, spring(dampingRatio = 0.76f, stiffness = 240f)) }
            launch { luzToque.animateTo(0f, tween(280)) }
        }
    }

    val duracionColor = if (reducirMovimiento) 0 else 220
    val colorPista by animateColorAsState(
        targetValue = colorSrgb(if (oscuro) PaletaSwitchTema.pistaOscura else PaletaSwitchTema.pistaClara),
        animationSpec = tween(duracionColor),
        label = "Color pista switch",
    )
    val colorPerilla by animateColorAsState(
        targetValue = colorSrgb(if (oscuro) PaletaSwitchTema.perillaOscura else PaletaSwitchTema.perillaClara),
        animationSpec = tween(duracionColor),
        label = "Color perilla switch",
    )

    val fraccionVisual = if (derechaAIzquierda) 1f - progresoPosicion.value else progresoPosicion.value
    val centroPerillaPx = margenPx + anchoPerillaPx / 2f + fraccionVisual * recorridoPx
    val desplazamientoCentroPx = centroPerillaPx - anchoPistaPx / 2f

    val bordePista = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (oscuro) 0.22f else 0.45f),
            Color.Black.copy(alpha = if (oscuro) 0.35f else 0.16f),
        ),
    )
    val bordePerilla = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (oscuro) 0.34f else 0.92f),
            if (oscuro) Color.White.copy(alpha = 0.08f) else Color(0x1E0F172A),
        ),
    )
    val etiquetaOscuroAlfa = ((progresoPosicion.value - 0.35f) * 1.6f).coerceIn(0f, 1f)
    val etiquetaClaroAlfa = (1f - progresoPosicion.value * 1.6f).coerceIn(0f, 1f)

    Box(
        modificador
            .heightIn(min = 44.dp)
            .width(anchoPistaDp)
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                contentDescription = if (oscuro) "Modo claro" else "Modo oscuro"
                stateDescription = if (oscuro) "Modo oscuro activado" else "Modo claro activado"
                onClick {
                    cambiarActual(!oscuroActual)
                    true
                }
            }
            .pointerInput(anchoPistaPx, derechaAIzquierda, reducirMovimiento) {
                awaitEachGesture {
                    val inicio = awaitFirstDown(requireUnconsumed = false)
                    var cancelado = false
                    var disparoPosible = false
                    var movido = false
                    var ultimoX = inicio.position.x
                    var ultimoTiempo = inicio.uptimeMillis
                    val inicioPos = if (oscuroActual) 1f else 0f
                    val estela = ArrayDeque<Pair<Float, Long>>()
                    estela.addLast(inicio.position.x to inicio.uptimeMillis)
                    presionado = true
                    puntoLuz = Offset(
                        ((inicio.position.x - centroPerillaPx) / (anchoPerillaPx / 2f)).coerceIn(-1f, 1f),
                        ((inicio.position.y - size.height / 2f) / (with(densidad) { altoPerillaDp.toPx() } / 2f)).coerceIn(-1f, 1f),
                    )
                    try {
                        while (true) {
                            val evento = awaitPointerEvent(PointerEventPass.Main)
                            val cambio = evento.changes.firstOrNull { it.id == inicio.id } ?: evento.changes.firstOrNull()
                            if (cambio == null || cambio.isConsumed) {
                                cancelado = true
                                break
                            }
                            if (!cambio.pressed) {
                                ultimoX = cambio.position.x
                                ultimoTiempo = cambio.uptimeMillis
                                disparoPosible = cambio.changedToUp()
                                break
                            }
                            ultimoX = cambio.position.x
                            ultimoTiempo = cambio.uptimeMillis
                            estela.addLast(ultimoX to ultimoTiempo)
                            while (estela.size > 2 && ultimoTiempo - estela.first().second > 80L) {
                                estela.removeFirst()
                            }
                            val dx = ultimoX - inicio.position.x
                            if (!movido && abs(dx) >= umbralArrastrePx) {
                                movido = true
                                arrastrando = true
                            }
                            if (movido) {
                                cambio.consume()
                                val deltaNorm = (if (derechaAIzquierda) -dx else dx) / recorridoPx
                                val destino = (inicioPos + deltaNorm).coerceIn(0f, 1f)
                                corrutinas.launch { progresoPosicion.snapTo(destino) }
                                puntoLuz = Offset(
                                    ((ultimoX - centroPerillaPx) / (anchoPerillaPx / 2f)).coerceIn(-1f, 1f),
                                    0f,
                                )
                            }
                        }
                    } finally {
                        presionado = false
                        arrastrando = false
                    }
                    if (!cancelado && disparoPosible) {
                        val primero = estela.first()
                        val lapso = ultimoTiempo - primero.second
                        val velocidadPxMs = if (lapso in 1..160) (ultimoX - primero.first) / lapso.toFloat() else 0f
                        val nuevoOscuro = destinoSwitchPorGesto(
                            actual = oscuroActual,
                            movido = movido,
                            posicionFinal = progresoPosicion.value,
                            velocidadPxMs = velocidadPxMs,
                            derechaAIzquierda = derechaAIzquierda,
                        )
                        cambiarActual(nuevoOscuro)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .width(anchoPistaDp)
                .height(altoPistaDp)
                .shadow(
                    elevation = if (oscuro) 6.dp else 4.dp,
                    shape = CircleShape,
                    ambientColor = if (oscuro) Color(0x45000B1C) else Color(0x200F172A),
                    spotColor = if (oscuro) Color(0x55000B1C) else Color(0x2C0F172A),
                )
                .registrarFondoOptico(capaPista, activo = { lenteActiva })
                .background(colorPista, CircleShape)
                .border(1.dp, bordePista, CircleShape),
        ) {
            Text(
                "Oscuro",
                color = colorSrgb(PaletaSwitchTema.textoOscuro),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 11.dp)
                    .alpha(etiquetaOscuroAlfa)
                    .clearAndSetSemantics {},
            )
            Text(
                "Claro",
                color = colorSrgb(PaletaSwitchTema.textoClaro),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 13.dp)
                    .alpha(etiquetaClaroAlfa)
                    .clearAndSetSemantics {},
            )
        }
        Box(
            Modifier
                .size(anchoPerillaDp, altoPerillaDp)
                .graphicsLayer {
                    translationX = desplazamientoCentroPx
                    alpha = if (lenteActiva) 0f else 1f
                }
                .shadow(
                    elevation = if (oscuro) 4.dp else 3.dp,
                    shape = CircleShape,
                    ambientColor = Color(0x24000B1C),
                    spotColor = Color(0x36000B1C),
                )
                .background(colorPerilla, CircleShape)
                .border(1.dp, bordePerilla, CircleShape),
        )
        if (lenteActiva) {
            LenteGlassTabs(
                anchoOpcion = anchoPerillaDp,
                altoOpcion = altoPerillaDp,
                barra = capaPista,
                oscuro = oscuro,
                superficieFondo = TemaMunicipal.colores.fondo,
                desplazamiento = { Offset(desplazamientoCentroPx, 0f) },
                escalaX = { geometriaLenteSwitch(progresoLente.value, reducirMovimiento).escalaX },
                escalaY = { geometriaLenteSwitch(progresoLente.value, reducirMovimiento).escalaY },
                progresoCristal = { progresoLente.value },
                luzToque = { luzToque.value },
                destelloLlegada = { destelloLlegada.value },
                puntoLuz = { puntoLuz },
                margenDp = margenLenteSwitchDp(anchoPerillaDp.value, altoPerillaDp.value),
            )
        }
        val desfaseIcono = if (oscuro) DesfaseOpticoIcono.LUNA else DesfaseOpticoIcono.SOL
        val colorIcono = when {
            oscuro -> colorSrgb(PaletaSwitchTema.iconoLunaOscuro)
            lenteActiva -> Color.White
            else -> colorSrgb(PaletaSwitchTema.iconoSolClaro)
        }
        Box(
            Modifier
                .size(34.dp)
                .graphicsLayer { translationX = desplazamientoCentroPx }
                .drawBehind {
                    if (oscuro || lenteActiva) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(
                                    Color.White.copy(alpha = if (oscuro) 0.30f else 0.42f),
                                    Color.Transparent,
                                ),
                            ),
                            radius = size.minDimension * 0.5f,
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (oscuro) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                contentDescription = null,
                tint = colorIcono,
                modifier = Modifier
                    .size(18.dp)
                    .offset(x = desfaseIcono.xDp.dp, y = desfaseIcono.yDp.dp),
            )
        }
    }
}

@Composable
private fun CapsulaGlassTabs(
    seleccionDerecha: Boolean,
    alElegirIzquierda: () -> Unit,
    alElegirDerecha: () -> Unit,
    anchoMaximo: Dp,
    altoOpcion: Dp,
    rellenoPista: Dp,
    separacionOpciones: Dp,
    flotante: Boolean,
    modificador: Modifier = Modifier,
    opcionIzquierda: @Composable RowScope.(Color, @Composable () -> Unit) -> Unit,
    opcionDerecha: @Composable RowScope.(Color, @Composable () -> Unit) -> Unit,
) {
    val capaBarra = recordarFondoOptico()
    val oscuro = TemaMunicipal.oscuro
    val derechaAIzquierda = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reducirMovimiento = LocalReduceMotion.current
    val izquierdaActual by rememberUpdatedState(alElegirIzquierda)
    val derechaActual by rememberUpdatedState(alElegirDerecha)
    val corrutinas = rememberCoroutineScope()

    BoxWithConstraints(
        modificador.widthIn(max = anchoMaximo),
        contentAlignment = Alignment.Center,
    ) {
        val densidad = LocalDensity.current
        val anchoTotalPx = with(densidad) { maxWidth.toPx() }.coerceAtLeast(1f)
        val rellenoPx = with(densidad) { rellenoPista.toPx() }
        val separacionPx = with(densidad) { separacionOpciones.toPx() }
        val anchoOpcionPx = anchoOpcionEnPista(2, anchoTotalPx, rellenoPx, separacionPx)
        val anchoOpcionDp = with(densidad) { anchoOpcionPx.toDp() }
        val centroIzquierdaPx = centroOpcionEnPista(0, 2, anchoTotalPx, rellenoPx, separacionPx, derechaAIzquierda)
        val centroDerechaPx = centroOpcionEnPista(1, 2, anchoTotalPx, rellenoPx, separacionPx, derechaAIzquierda)
        val objetivoPx = if (seleccionDerecha) centroDerechaPx else centroIzquierdaPx

        val posicionPx = remember { Animatable(objetivoPx) }
        val progresoLente = remember { Animatable(0f) }
        val luzToque = remember { Animatable(0f) }
        val destelloLlegada = remember { Animatable(0f) }
        var presionado by remember { mutableStateOf(false) }
        var arrastrando by remember { mutableStateOf(false) }
        var habiaViajado by remember { mutableStateOf(false) }
        var puntoLuz by remember { mutableStateOf(Offset.Zero) }
        var ultimoAncho by remember { mutableStateOf(anchoTotalPx) }

        val viajando by remember(objetivoPx) {
            derivedStateOf { abs(posicionPx.value - objetivoPx) > 0.5f }
        }
        val lenteActiva by remember(objetivoPx, reducirMovimiento) {
            derivedStateOf {
                !reducirMovimiento && (
                    presionado ||
                        arrastrando ||
                        viajando ||
                        progresoLente.value > 0.01f ||
                        luzToque.value > 0.01f ||
                        destelloLlegada.value > 0.01f
                    )
            }
        }

        LaunchedEffect(anchoTotalPx) {
            if (abs(ultimoAncho - anchoTotalPx) > 0.5f) {
                ultimoAncho = anchoTotalPx
                if (!arrastrando) posicionPx.snapTo(objetivoPx)
            }
        }

        LaunchedEffect(objetivoPx, arrastrando, reducirMovimiento) {
            if (arrastrando) return@LaunchedEffect
            if (reducirMovimiento) {
                posicionPx.snapTo(objetivoPx)
                return@LaunchedEffect
            }
            if (abs(posicionPx.value - objetivoPx) > 0.5f) {
                posicionPx.animateTo(objetivoPx, spring(dampingRatio = 0.75f, stiffness = 200f))
            }
        }

        LaunchedEffect(presionado, arrastrando, viajando, reducirMovimiento) {
            if (reducirMovimiento) {
                progresoLente.snapTo(0f)
                luzToque.snapTo(0f)
                destelloLlegada.snapTo(0f)
                habiaViajado = false
                return@LaunchedEffect
            }
            if (presionado || arrastrando || viajando) {
                if (viajando) habiaViajado = true
                launch { progresoLente.animateTo(1f, spring(dampingRatio = 0.60f, stiffness = 280f)) }
                if (presionado || arrastrando) {
                    launch { luzToque.animateTo(1f, tween(140)) }
                }
            } else {
                if (habiaViajado) {
                    habiaViajado = false
                    puntoLuz = Offset.Zero
                    launch {
                        destelloLlegada.animateTo(1f, tween(70))
                        destelloLlegada.animateTo(0f, tween(240))
                    }
                }
                launch { progresoLente.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 240f)) }
                launch { luzToque.animateTo(0f, tween(280)) }
            }
        }

        val duracionTono = if (reducirMovimiento) 0 else 200
        val colorActivo = colorSrgb(if (oscuro) PaletaGlassTabs.activoOscuro else PaletaGlassTabs.activoClaro)
        val colorInactivo = colorSrgb(if (oscuro) PaletaGlassTabs.inactivoOscuro else PaletaGlassTabs.inactivoClaro)
        val tonoIzquierdo by animateColorAsState(
            targetValue = when {
                lenteActiva -> colorInactivo
                !seleccionDerecha -> colorActivo
                else -> colorInactivo
            },
            animationSpec = tween(duracionTono),
            label = "Tono opción izquierda",
        )
        val tonoDerecho by animateColorAsState(
            targetValue = when {
                lenteActiva -> colorInactivo
                seleccionDerecha -> colorActivo
                else -> colorInactivo
            },
            animationSpec = tween(duracionTono),
            label = "Tono opción derecha",
        )

        val fondoPista = when {
            oscuro && flotante -> colorSrgb(PaletaGlassTabs.pistaOscura).copy(alpha = 0.94f)
            oscuro -> Color.White.copy(alpha = 0.08f)
            flotante -> colorSrgb(PaletaGlassTabs.pistaClara).copy(alpha = 0.95f)
            else -> Color.Black.copy(alpha = 0.05f)
        }
        val bordePista = if (oscuro) Color.White.copy(alpha = 0.14f) else Color(0x140F172A)
        val fondoPastilla = colorSrgb(if (oscuro) PaletaGlassTabs.pastillaOscura else PaletaGlassTabs.pastillaClara)
        val sombraPista = if (flotante) {
            Modifier.shadow(
                elevation = if (oscuro) 10.dp else 8.dp,
                shape = CircleShape,
                ambientColor = if (oscuro) Color(0x40000B1C) else Color(0x220F172A),
                spotColor = if (oscuro) Color(0x55000B1C) else Color(0x300F172A),
            )
        } else {
            Modifier
        }

        val pastillaEnReposo: @Composable (Boolean) -> Unit = { seleccionada ->
            if (seleccionada) {
                val alfa = if (lenteActiva) 0f else 1f
                val elevacionPastilla = if (oscuro) 0.dp else 2.dp
                val bordePastilla = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (oscuro) 0.34f else 0.90f),
                        if (oscuro) Color.White.copy(alpha = 0.08f) else Color(0x180F172A),
                    ),
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .alpha(alfa)
                        .shadow(
                            elevation = elevacionPastilla,
                            shape = CircleShape,
                            ambientColor = Color(0x180F172A),
                            spotColor = Color(0x240F172A),
                        )
                        .background(fondoPastilla, CircleShape)
                        .border(1.dp, bordePastilla, CircleShape),
                )
            }
        }

        val minimoCentro = minOf(centroIzquierdaPx, centroDerechaPx)
        val maximoCentro = maxOf(centroIzquierdaPx, centroDerechaPx)

        Box(
            Modifier
                .fillMaxWidth()
                .pointerInput(anchoTotalPx, reducirMovimiento) {
                    if (reducirMovimiento) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val evento = awaitPointerEvent(PointerEventPass.Initial)
                            val cambio = evento.changes.firstOrNull() ?: continue
                            if (cambio.pressed) {
                                presionado = true
                                val dx = ((cambio.position.x - posicionPx.value) / (anchoOpcionPx / 2f)).coerceIn(-1f, 1f)
                                val dy = ((cambio.position.y - size.height / 2f) / (size.height / 2f).coerceAtLeast(1f)).coerceIn(-1f, 1f)
                                puntoLuz = Offset(dx, dy)
                            } else {
                                presionado = false
                            }
                        }
                    }
                }
                .pointerInput(minimoCentro, maximoCentro, derechaAIzquierda) {
                    detectHorizontalDragGestures(
                        onDragStart = { arrastrando = true },
                        onHorizontalDrag = { cambio, delta ->
                            cambio.consume()
                            corrutinas.launch {
                                posicionPx.snapTo((posicionPx.value + delta).coerceIn(minimoCentro, maximoCentro))
                            }
                        },
                        onDragEnd = {
                            val rango = (maximoCentro - minimoCentro).coerceAtLeast(1f)
                            val fraccion = ((posicionPx.value - minimoCentro) / rango).coerceIn(0f, 1f)
                            val elegirDerecha = pestanaDestinoDeArrastre(fraccion, derechaAIzquierda)
                            if (elegirDerecha) derechaActual() else izquierdaActual()
                            arrastrando = false
                            presionado = false
                        },
                        onDragCancel = {
                            arrastrando = false
                            presionado = false
                        },
                    )
                }
                .then(sombraPista)
                .registrarFondoOptico(capaBarra, activo = { lenteActiva })
                .background(fondoPista, CircleShape)
                .border(1.dp, bordePista, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(rellenoPista)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(separacionOpciones),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                opcionIzquierda(tonoIzquierdo) { pastillaEnReposo(!seleccionDerecha) }
                opcionDerecha(tonoDerecho) { pastillaEnReposo(seleccionDerecha) }
            }
        }
        if (lenteActiva) {
            LenteGlassTabs(
                anchoOpcion = anchoOpcionDp,
                altoOpcion = altoOpcion,
                barra = capaBarra,
                oscuro = oscuro,
                superficieFondo = TemaMunicipal.colores.fondo,
                desplazamiento = { Offset(posicionPx.value - anchoTotalPx / 2f, 0f) },
                escalaX = { geometriaLenteTabs(progresoLente.value, reducirMovimiento).escalaX },
                escalaY = { geometriaLenteTabs(progresoLente.value, reducirMovimiento).escalaY },
                progresoCristal = { progresoLente.value },
                luzToque = { luzToque.value },
                destelloLlegada = { destelloLlegada.value },
                puntoLuz = { puntoLuz },
            )
        }
    }
}

@Composable
private fun PestanaAgente(
    nombre: String,
    icono: ImageVector,
    tamanoIcono: Dp,
    seleccionada: Boolean,
    tono: Color,
    pastilla: @Composable () -> Unit,
    seleccionar: () -> Unit,
    modificador: Modifier,
) {
    val interacciones = remember { MutableInteractionSource() }
    Box(
        modificador
            .height(48.dp)
            .selectable(
                selected = seleccionada,
                interactionSource = interacciones,
                indication = null,
                role = Role.Tab,
                onClick = seleccionar,
            ),
        contentAlignment = Alignment.Center,
    ) {
        pastilla()
        Row(
            Modifier.fillMaxSize().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icono, contentDescription = null, tint = tono, modifier = Modifier.size(tamanoIcono))
            Text(
                nombre,
                color = tono,
                fontSize = TamanoIconoPestana.TEXTO_SP.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
