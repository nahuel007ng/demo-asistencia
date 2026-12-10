package dev.municipal.blelab.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun NavegacionAgente(
    modificador: Modifier,
    inicio: @Composable (Modifier) -> Unit,
    perfil: @Composable (Modifier) -> Unit,
    alAbrirPerfil: () -> Unit = {},
) {
    var muestraPerfil by rememberSaveable { mutableStateOf(false) }
    val estadoPantallas = rememberSaveableStateHolder()
    Column(modificador) {
        ContenedorPestanas(
            muestraPerfil = muestraPerfil,
            estadoPantallas = estadoPantallas,
            inicio = inicio,
            perfil = perfil,
            modificador = Modifier.weight(1f).fillMaxWidth(),
        )
        BarraAgente(
            muestraPerfil = muestraPerfil,
            marcar = { muestraPerfil = false },
            abrirPerfil = {
                if (!muestraPerfil) alAbrirPerfil()
                muestraPerfil = true
            },
        )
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
private fun BarraAgente(muestraPerfil: Boolean, marcar: () -> Unit, abrirPerfil: () -> Unit) {
    val capaBarra = recordarFondoOptico()
    val derechaAIzquierda = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reducirMovimiento = LocalReduceMotion.current
    val marcarActual by rememberUpdatedState(marcar)
    val abrirPerfilActual by rememberUpdatedState(abrirPerfil)
    val posicion = remember { Animatable(posicionGotaNavegacion(muestraPerfil, derechaAIzquierda)) }
    val escalaX = remember { Animatable(1f) }
    val escalaY = remember { Animatable(1f) }
    val elevacion = remember { Animatable(2f) }
    var arrastrando by remember { mutableStateOf(false) }
    val corrutinas = rememberCoroutineScope()

    LaunchedEffect(muestraPerfil, arrastrando, derechaAIzquierda, reducirMovimiento) {
        if (arrastrando) return@LaunchedEffect
        val objetivo = posicionGotaNavegacion(muestraPerfil, derechaAIzquierda)
        if (reducirMovimiento) {
            posicion.snapTo(objetivo)
            escalaX.snapTo(1f)
            escalaY.snapTo(1f)
            elevacion.snapTo(2f)
            return@LaunchedEffect
        }
        val distancia = kotlin.math.abs(posicion.value - objetivo)
        if (distancia < 0.001f && escalaX.value == 1f && escalaY.value == 1f) return@LaunchedEffect
        val geometria = geometriaGotaNavegacion(activa = true, reducirMovimiento = false)
        coroutineScope {
            val expandirX = if (distancia > 0.05f) launch {
                escalaX.animateTo(geometria.escalaX, tween(120, easing = FastOutSlowInEasing))
            } else null
            val expandirY = if (distancia > 0.05f) launch {
                escalaY.animateTo(geometria.escalaY, tween(120, easing = FastOutSlowInEasing))
            } else null
            val elevar = if (distancia > 0.05f) launch { elevacion.animateTo(7f, tween(120)) } else null
            val deslizar = launch {
                posicion.animateTo(objetivo, tween(280, easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)))
            }
            deslizar.join()
            expandirX?.cancel()
            expandirY?.cancel()
            elevar?.cancel()
            val resorte = spring<Float>(dampingRatio = 0.68f, stiffness = 490f)
            launch { escalaX.animateTo(1f, resorte) }
            launch { escalaY.animateTo(1f, resorte) }
            launch { elevacion.animateTo(2f, resorte) }
        }
    }

    Box(
        Modifier.fillMaxWidth().padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val anchoPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
            val anchoGota = (maxWidth / 2 - 12.dp).coerceIn(92.dp, 168.dp)
            val formaBarra = RoundedCornerShape(32.dp)
            val gota: @Composable () -> Unit = {
                LenteGotaBarra(
                    modificador = Modifier.size(anchoGota, 52.dp),
                    barra = capaBarra,
                    desplazamiento = { Offset(anchoPx * (posicion.value - 0.5f), 0f) },
                    escalaX = { escalaX.value },
                    escalaY = { escalaY.value },
                    elevacion = { elevacion.value },
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .pointerInput(anchoPx, derechaAIzquierda, reducirMovimiento) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                arrastrando = true
                                val geometria = geometriaGotaNavegacion(activa = true, reducirMovimiento = reducirMovimiento)
                                corrutinas.launch {
                                    if (reducirMovimiento) {
                                        escalaX.snapTo(geometria.escalaX)
                                        escalaY.snapTo(geometria.escalaY)
                                    } else {
                                        launch { escalaX.animateTo(geometria.escalaX, tween(120, easing = FastOutSlowInEasing)) }
                                        launch { escalaY.animateTo(geometria.escalaY, tween(120, easing = FastOutSlowInEasing)) }
                                        launch { elevacion.animateTo(7f, tween(120)) }
                                    }
                                }
                            },
                            onHorizontalDrag = { cambio, delta ->
                                cambio.consume()
                                corrutinas.launch {
                                    posicion.snapTo((posicion.value + delta / anchoPx).coerceIn(0.20f, 0.80f))
                                }
                            },
                            onDragEnd = {
                                val irAPerfil = pestanaDestinoDeArrastre(posicion.value, derechaAIzquierda)
                                if (irAPerfil) abrirPerfilActual() else marcarActual()
                                arrastrando = false
                            },
                            onDragCancel = {
                                arrastrando = false
                            },
                        )
                    }
                    .shadow(
                        elevation = 10.dp,
                        shape = formaBarra,
                        ambientColor = Color(0x40000B1C),
                        spotColor = Color(0x55000B1C),
                    )
                    .background(colorSrgb(PaletaBarraClara.fondo), formaBarra)
                    .border(1.dp, colorSrgb(PaletaBarraClara.borde).copy(alpha = 0.65f), formaBarra)
                    .registrarFondoOptico(capaBarra),
                contentAlignment = Alignment.Center,
            ) {
                if (capaBarra == null) gota()
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).selectableGroup(),
                ) {
                    PestanaAgente("Marcar", Icons.Outlined.QrCodeScanner, !muestraPerfil, marcar, Modifier.weight(1f))
                    PestanaAgente("Perfil", Icons.Outlined.Person, muestraPerfil, abrirPerfil, Modifier.weight(1f))
                }
            }
            if (capaBarra != null) gota()
        }
    }
}

@Composable
private fun PestanaAgente(
    nombre: String,
    icono: ImageVector,
    seleccionada: Boolean,
    seleccionar: () -> Unit,
    modificador: Modifier,
) {
    val interacciones = remember { MutableInteractionSource() }
    val tono = colorSrgb(if (seleccionada) PaletaBarraClara.activo else PaletaBarraClara.inactivo)
    Column(
        modificador
            .heightIn(min = 58.dp)
            .selectable(
                selected = seleccionada,
                interactionSource = interacciones,
                indication = null,
                role = Role.Tab,
                onClick = seleccionar,
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icono, contentDescription = null, tint = tono, modifier = Modifier.size(22.dp))
        Text(nombre, color = tono, style = MaterialTheme.typography.labelMedium)
    }
}
