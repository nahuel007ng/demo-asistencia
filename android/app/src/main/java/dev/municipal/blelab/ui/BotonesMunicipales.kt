package dev.municipal.blelab.ui

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun MunicipalAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    acentuada: Boolean = false,
    borde: Boolean = false,
) {
    BotonCristal(onClick, modifier.heightIn(min = 52.dp), enabled, borde, acentuada) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun BotonCristal(
    accion: () -> Unit,
    modificador: Modifier = Modifier,
    habilitado: Boolean = true,
    secundario: Boolean = false,
    acentuado: Boolean = false,
    margen: Dp = 0.dp,
    tono: TonoBotonCristal = when {
        acentuado -> TonoBotonCristal.ACENTO
        secundario -> TonoBotonCristal.CLARO
        else -> TonoBotonCristal.PRIMARIO
    },
    contenido: @Composable () -> Unit,
) {
    val reducirMovimiento = LocalReduceMotion.current
    val reducirTransparencia = LocalReduceTransparency.current
    val fondo = LocalFondoOptico.current
    val oscuro = TemaMunicipal.oscuro
    val densidad = LocalDensity.current
    val accionActual by rememberUpdatedState(accion)
    val corrutinas = rememberCoroutineScope()

    val presion = remember { Animatable(0f) }
    val arrastreX = remember { Animatable(0f) }
    val arrastreY = remember { Animatable(0f) }
    val luzToque = remember { Animatable(0f) }
    val destello = remember { Animatable(0f) }
    val dispersionLuz = remember { Animatable(0f) }
    var puntoLuz by remember { mutableStateOf(Offset.Zero) }
    var tamano by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(habilitado) {
        if (!habilitado) {
            presion.snapTo(0f)
            arrastreX.snapTo(0f)
            arrastreY.snapTo(0f)
            luzToque.snapTo(0f)
            destello.snapTo(0f)
            dispersionLuz.snapTo(0f)
        }
    }

    val alfaTenido = alfaTinteBotonCristal(
        tono = tono,
        oscuro = oscuro,
        api33OMas = Build.VERSION.SDK_INT >= 33,
        reducirTransparencia = reducirTransparencia,
    )
    val tinteBoton = when (tono) {
        TonoBotonCristal.PRIMARIO -> colorSrgb(PaletaOscura.primario).copy(alpha = alfaTenido)
        TonoBotonCristal.ACENTO -> colorSrgb(PaletaOscura.acento).copy(alpha = alfaTenido)
        TonoBotonCristal.CLARO -> Color.White.copy(alpha = alfaTenido)
    }
    val bordeRespaldo = when (tono) {
        TonoBotonCristal.PRIMARIO -> colorSrgb(PaletaOscura.primario).copy(alpha = 0.45f)
        TonoBotonCristal.ACENTO -> colorSrgb(PaletaOscura.acento).copy(alpha = 0.50f)
        TonoBotonCristal.CLARO -> if (oscuro) Color.White.copy(alpha = 0.22f) else Color(0x1A000000)
    }
    val colorContenido = when (tono) {
        TonoBotonCristal.PRIMARIO, TonoBotonCristal.ACENTO -> colorSrgb(PaletaOscura.superficie)
        TonoBotonCristal.CLARO -> if (oscuro) colorSrgb(PaletaOscura.texto) else colorSrgb(PaletaClara.texto)
    }
    val usaShader = fondo != null && Build.VERSION.SDK_INT >= 33 && !reducirTransparencia
    val bordeExterior = Modifier.border(
        width = if (usaShader) 0.75.dp else 1.dp,
        brush = Brush.verticalGradient(
            listOf(
                Color.White.copy(
                    alpha = when {
                        tono == TonoBotonCristal.CLARO -> if (oscuro) 0.34f else 0.72f
                        usaShader -> 0.52f
                        else -> 0.44f
                    },
                ),
                if (usaShader && tono != TonoBotonCristal.CLARO) bordeRespaldo.copy(alpha = 0.28f) else bordeRespaldo,
            ),
        ),
        shape = CircleShape,
    )
    val reflejo = if (tono == TonoBotonCristal.CLARO) 0.055f else 0.072f

    Box(
        modificador
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (habilitado) {
                    onClick {
                        accionActual()
                        true
                    }
                }
            }
            .pointerInput(habilitado, reducirMovimiento) {
                if (!habilitado) return@pointerInput
                awaitEachGesture {
                    val inicio = awaitFirstDown(requireUnconsumed = false)
                    var cancelado = false
                    var disparoPosible = false
                    var ultimo = inicio.position
                    val ancho = tamano.width.toFloat().coerceAtLeast(1f)
                    val alto = tamano.height.toFloat().coerceAtLeast(1f)
                    puntoLuz = Offset(
                        ((inicio.position.x / ancho) * 2f - 1f).coerceIn(-1f, 1f),
                        ((inicio.position.y / alto) * 2f - 1f).coerceIn(-1f, 1f),
                    )
                    corrutinas.launch {
                        presion.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 256f))
                    }
                    corrutinas.launch {
                        luzToque.animateTo(1f, tween(160))
                    }
                    corrutinas.launch {
                        destello.animateTo(1f, tween(70))
                    }
                    corrutinas.launch {
                        if (destello.value < 0.08f) {
                            dispersionLuz.snapTo(0f)
                        }
                        dispersionLuz.animateTo(0.45f, tween(220))
                    }
                    try {
                        while (true) {
                            val evento = awaitPointerEvent(PointerEventPass.Main)
                            val cambio = evento.changes.firstOrNull { it.id == inicio.id } ?: evento.changes.firstOrNull()
                            if (cambio == null || cambio.isConsumed) {
                                cancelado = true
                                break
                            }
                            if (!cambio.pressed) {
                                ultimo = cambio.position
                                disparoPosible = cambio.changedToUp()
                                break
                            }
                            ultimo = cambio.position
                            puntoLuz = Offset(
                                ((ultimo.x / ancho) * 2f - 1f).coerceIn(-1f, 1f),
                                ((ultimo.y / alto) * 2f - 1f).coerceIn(-1f, 1f),
                            )
                            if (!reducirMovimiento) {
                                val dx = cambio.position.x - inicio.position.x
                                val dy = cambio.position.y - inicio.position.y
                                corrutinas.launch {
                                    arrastreX.snapTo(dx)
                                    arrastreY.snapTo(dy)
                                }
                            }
                        }
                    } finally {
                        corrutinas.launch {
                            presion.animateTo(0f, spring(dampingRatio = 0.52f, stiffness = 220f))
                        }
                        corrutinas.launch {
                            arrastreX.animateTo(0f, spring(dampingRatio = 0.52f, stiffness = 220f))
                        }
                        corrutinas.launch {
                            arrastreY.animateTo(0f, spring(dampingRatio = 0.52f, stiffness = 220f))
                        }
                        corrutinas.launch {
                            luzToque.animateTo(0f, tween(400))
                        }
                        corrutinas.launch {
                            destello.animateTo(0f, tween(360))
                        }
                        corrutinas.launch {
                            dispersionLuz.animateTo(1f, tween(380))
                        }
                    }
                    val tolerancia = with(densidad) { 32.dp.toPx() }
                    val dentro = ultimo.x in -tolerancia..(ancho + tolerancia) &&
                        ultimo.y in -tolerancia..(alto + tolerancia)
                    if (!cancelado && disparoPosible && dentro) {
                        accionActual()
                    }
                }
            }
            .padding(margen),
        propagateMinConstraints = true,
    ) {
        Box(
            Modifier
                .onSizeChanged { tamano = it }
                .graphicsLayer {
                    val deformacion = deformacionBotonCristal(
                        presion = presion.value,
                        arrastreX = arrastreX.value,
                        arrastreY = arrastreY.value,
                        anchoPx = size.width,
                        altoPx = size.height,
                        densidad = densidad.density,
                        reducirMovimiento = reducirMovimiento,
                    )
                    alpha = if (habilitado) 1f else 0.40f
                    translationX = deformacion.traslacionX
                    translationY = deformacion.traslacionY
                    scaleX = deformacion.escalaX
                    scaleY = deformacion.escalaY
                    shadowElevation = if (habilitado) deformacion.sombra.dp.toPx() else 0f
                    ambientShadowColor = if (oscuro) Color(0x45000B1C) else Color(0x24002454)
                    spotShadowColor = if (oscuro) Color(0x55000B1C) else Color(0x36002454)
                    shape = CircleShape
                    clip = false
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        shape = CircleShape
                        clip = true
                    }
                    .then(bordeExterior),
            ) {
                LenteCristal(
                    modificador = Modifier.matchParentSize(),
                    fondo = fondo,
                    reflejo = reflejo,
                    tinte = tinteBoton,
                    bordeRespaldo = bordeRespaldo,
                    material = tono.material,
                    oscuro = oscuro,
                    luzToque = { luzToque.value },
                    destelloToque = { destello.value },
                    dispersionLuz = { dispersionLuz.value },
                    puntoLuz = { puntoLuz },
                )
            }
            CompositionLocalProvider(LocalContentColor provides colorContenido) {
                contenido()
            }
        }
    }
}
