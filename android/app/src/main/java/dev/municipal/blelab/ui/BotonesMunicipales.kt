package dev.municipal.blelab.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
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
    contenido: @Composable () -> Unit,
) {
    val interacciones = remember { MutableInteractionSource() }
    val enfocado by interacciones.collectIsFocusedAsState()
    val reducirMovimiento = LocalReduceMotion.current
    val fondo = LocalFondoOptico.current
    val oscuro = TemaMunicipal.oscuro
    val colores = TemaMunicipal.colores
    val presion = remember { Animatable(0f) }

    LaunchedEffect(interacciones, habilitado, reducirMovimiento) {
        if (!habilitado) {
            presion.snapTo(0f)
            return@LaunchedEffect
        }
        interacciones.interactions.collect { interaccion ->
            when (interaccion) {
                is PressInteraction.Press -> launch {
                    if (reducirMovimiento) {
                        presion.snapTo(1f)
                    } else {
                        presion.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
                    }
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> launch {
                    if (reducirMovimiento) {
                        presion.snapTo(0f)
                    } else {
                        presion.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 420f))
                    }
                }
            }
        }
    }

    val reflejo = when {
        !habilitado -> 0.025f
        secundario -> 0.046f
        else -> 0.078f
    }
    val tinteBoton = when {
        oscuro -> Color.Transparent
        !secundario -> colores.primario.copy(alpha = if (habilitado) 0.92f else 0.45f)
        else -> Color.White.copy(alpha = if (habilitado) 0.86f else 0.62f)
    }
    val bordeRespaldo = if (oscuro) colores.secundario.copy(alpha = 0.48f) else colores.bordeSuperficie
    val colorContenido = when {
        !habilitado -> colores.secundario
        oscuro -> colores.texto
        !secundario -> colores.textoSobrePrimario
        else -> colores.institucional
    }
    val bordeClaroSecundario = if (!oscuro && secundario && !enfocado && !acentuado) {
        Modifier.border(1.dp, colores.bordeSuperficie, CircleShape)
    } else {
        Modifier
    }
    val foco = if (enfocado || acentuado) {
        Modifier.border(1.5.dp, if (acentuado) colores.acento else colores.primario, CircleShape)
    } else {
        Modifier
    }

    Box(
        modificador.clickable(
            interactionSource = interacciones, indication = null, enabled = habilitado, role = Role.Button, onClick = accion,
        ).then(foco).padding(margen),
        propagateMinConstraints = true,
    ) {
        Box(
            Modifier
                .graphicsLayer {
                    val relieve = relieveBoton(presion.value, reducirMovimiento)
                    shape = CircleShape
                    clip = true
                    scaleX = relieve.escala
                    scaleY = relieve.escala
                    translationY = relieve.descenso.dp.toPx()
                    shadowElevation = if (habilitado) relieve.sombra.dp.toPx() else 0f
                    if (!oscuro) {
                        ambientShadowColor = Color(0x28002454)
                        spotShadowColor = Color(0x3D002454)
                    }
                }
                .then(bordeClaroSecundario),
            contentAlignment = Alignment.Center,
        ) {
            LenteCristal(
                modificador = Modifier.matchParentSize(),
                fondo = fondo,
                reflejo = reflejo,
                tinte = tinteBoton,
                bordeRespaldo = bordeRespaldo,
            )
            CompositionLocalProvider(LocalContentColor provides colorContenido) {
                contenido()
            }
        }
    }
}
