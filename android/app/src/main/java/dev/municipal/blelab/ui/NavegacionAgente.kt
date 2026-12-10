package dev.municipal.blelab.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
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
    CompositionLocalProvider(LocalEspacioBarraInferior provides 96.dp) {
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
        CapsulaLiquidGlass(
            seleccionDerecha = muestraPerfil,
            alElegirIzquierda = marcar,
            alElegirDerecha = abrirPerfil,
            anchoMaximo = 420.dp,
            altoGota = 52.dp,
            anchoMaximoGota = 176.dp,
            margenHorizontalGota = 6.dp,
            radioBorde = 32.dp,
            rellenoInteriorHorizontal = 8.dp,
            rellenoInteriorVertical = 4.dp,
            modificador = Modifier.fillMaxWidth(),
            opcionIzquierda = { tono ->
                PestanaAgente("Marcar", Icons.Outlined.QrCodeScanner, !muestraPerfil, tono, marcar, Modifier.weight(1f))
            },
            opcionDerecha = { tono ->
                PestanaAgente("Perfil", Icons.Outlined.Person, muestraPerfil, tono, abrirPerfil, Modifier.weight(1f))
            },
        )
    }
}

@Composable
internal fun InterruptorTema(modificador: Modifier = Modifier) {
    val oscuro = TemaMunicipal.oscuro
    val cambiar = TemaMunicipal.cambiarModo
    CapsulaLiquidGlass(
        seleccionDerecha = oscuro,
        alElegirIzquierda = { cambiar(false) },
        alElegirDerecha = { cambiar(true) },
        anchoMaximo = 104.dp,
        altoGota = 36.dp,
        anchoMaximoGota = 46.dp,
        margenHorizontalGota = 3.dp,
        radioBorde = 22.dp,
        rellenoInteriorHorizontal = 4.dp,
        rellenoInteriorVertical = 2.dp,
        modificador = modificador.width(104.dp),
        opcionIzquierda = { tono ->
            OpcionTema(
                descripcion = "Modo claro",
                icono = Icons.Outlined.LightMode,
                seleccionada = !oscuro,
                tono = tono,
                alElegir = { cambiar(false) },
                modificador = Modifier.weight(1f),
            )
        },
        opcionDerecha = { tono ->
            OpcionTema(
                descripcion = "Modo oscuro",
                icono = Icons.Outlined.DarkMode,
                seleccionada = oscuro,
                tono = tono,
                alElegir = { cambiar(true) },
                modificador = Modifier.weight(1f),
            )
        },
    )
}

@Composable
private fun CapsulaLiquidGlass(
    seleccionDerecha: Boolean,
    alElegirIzquierda: () -> Unit,
    alElegirDerecha: () -> Unit,
    anchoMaximo: Dp,
    altoGota: Dp,
    anchoMaximoGota: Dp,
    margenHorizontalGota: Dp,
    radioBorde: Dp,
    rellenoInteriorHorizontal: Dp,
    rellenoInteriorVertical: Dp,
    modificador: Modifier = Modifier,
    opcionIzquierda: @Composable RowScope.(Color) -> Unit,
    opcionDerecha: @Composable RowScope.(Color) -> Unit,
) {
    val capaBarra = recordarFondoOptico()
    val oscuro = TemaMunicipal.oscuro
    val derechaAIzquierda = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reducirMovimiento = LocalReduceMotion.current
    val izquierdaActual by rememberUpdatedState(alElegirIzquierda)
    val derechaActual by rememberUpdatedState(alElegirDerecha)
    val posicion = remember { Animatable(posicionGotaNavegacion(seleccionDerecha, derechaAIzquierda)) }
    var arrastrando by remember { mutableStateOf(false) }
    val corrutinas = rememberCoroutineScope()

    val duracionTono = if (reducirMovimiento) 0 else 260
    val tonoIzquierdo by animateColorAsState(
        targetValue = colorSrgb(if (!seleccionDerecha) PaletaBarraClara.activo else PaletaBarraClara.inactivo),
        animationSpec = tween(duracionTono),
        label = "Tono opción izquierda",
    )
    val tonoDerecho by animateColorAsState(
        targetValue = colorSrgb(if (seleccionDerecha) PaletaBarraClara.activo else PaletaBarraClara.inactivo),
        animationSpec = tween(duracionTono),
        label = "Tono opción derecha",
    )

    LaunchedEffect(seleccionDerecha, arrastrando, derechaAIzquierda, reducirMovimiento) {
        if (arrastrando) return@LaunchedEffect
        val objetivo = posicionGotaNavegacion(seleccionDerecha, derechaAIzquierda)
        if (reducirMovimiento) {
            posicion.snapTo(objetivo)
            return@LaunchedEffect
        }
        if (kotlin.math.abs(posicion.value - objetivo) < 0.001f) return@LaunchedEffect
        posicion.animateTo(objetivo, spring(dampingRatio = 0.78f, stiffness = 260f))
    }

    BoxWithConstraints(
        modificador.widthIn(max = anchoMaximo),
        contentAlignment = Alignment.Center,
    ) {
        val anchoPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
        val anchoGota = (maxWidth / 2 - margenHorizontalGota * 2).coerceIn(36.dp, anchoMaximoGota)
        val formaBarra = RoundedCornerShape(radioBorde)
        val bordeColor = if (oscuro) colorSrgb(PaletaBarraClara.borde).copy(alpha = 0.65f) else Color(0xFFE2E8F0)
        val sombraAmbiente = if (oscuro) Color(0x40000B1C) else Color(0x2A0F172A)
        val sombraPunto = if (oscuro) Color(0x55000B1C) else Color(0x3D0F172A)
        val elevacionBarra = if (oscuro) 10.dp else 12.dp
        val gota: @Composable () -> Unit = {
            LenteGotaBarra(
                modificador = Modifier.size(anchoGota, altoGota),
                barra = capaBarra,
                desplazamiento = { Offset(anchoPx * (posicion.value - 0.5f), 0f) },
                escalaX = { deformacionGotaPorVelocidad(posicion.velocity, arrastrando, reducirMovimiento).escalaX },
                escalaY = { deformacionGotaPorVelocidad(posicion.velocity, arrastrando, reducirMovimiento).escalaY },
                elevacion = {
                    val escala = deformacionGotaPorVelocidad(posicion.velocity, arrastrando, reducirMovimiento).escalaX
                    2f + 5f * ((escala - 1f) / 0.18f).coerceIn(0f, 1f)
                },
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .pointerInput(anchoPx, derechaAIzquierda) {
                    detectHorizontalDragGestures(
                        onDragStart = { arrastrando = true },
                        onHorizontalDrag = { cambio, delta ->
                            cambio.consume()
                            corrutinas.launch {
                                posicion.snapTo((posicion.value + delta / anchoPx).coerceIn(0.20f, 0.80f))
                            }
                        },
                        onDragEnd = {
                            val elegirDerecha = pestanaDestinoDeArrastre(posicion.value, derechaAIzquierda)
                            if (elegirDerecha) derechaActual() else izquierdaActual()
                            arrastrando = false
                        },
                        onDragCancel = { arrastrando = false },
                    )
                }
                .shadow(
                    elevation = elevacionBarra,
                    shape = formaBarra,
                    ambientColor = sombraAmbiente,
                    spotColor = sombraPunto,
                )
                .registrarFondoOptico(capaBarra)
                .background(colorSrgb(PaletaBarraClara.fondo), formaBarra)
                .border(1.dp, bordeColor, formaBarra),
            contentAlignment = Alignment.Center,
        ) {
            if (capaBarra == null) gota()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = rellenoInteriorHorizontal, vertical = rellenoInteriorVertical).selectableGroup(),
            ) {
                opcionIzquierda(tonoIzquierdo)
                opcionDerecha(tonoDerecho)
            }
        }
        if (capaBarra != null) gota()
    }
}

@Composable
private fun PestanaAgente(
    nombre: String,
    icono: ImageVector,
    seleccionada: Boolean,
    tono: Color,
    seleccionar: () -> Unit,
    modificador: Modifier,
) {
    val interacciones = remember { MutableInteractionSource() }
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

@Composable
private fun OpcionTema(
    descripcion: String,
    icono: ImageVector,
    seleccionada: Boolean,
    tono: Color,
    alElegir: () -> Unit,
    modificador: Modifier,
) {
    val interacciones = remember { MutableInteractionSource() }
    Box(
        modificador
            .heightIn(min = 44.dp)
            .semantics { contentDescription = descripcion }
            .selectable(
                selected = seleccionada,
                interactionSource = interacciones,
                indication = null,
                role = Role.Tab,
                onClick = alElegir,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icono, contentDescription = null, tint = tono, modifier = Modifier.size(18.dp))
    }
}
