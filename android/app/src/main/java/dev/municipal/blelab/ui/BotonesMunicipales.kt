package dev.municipal.blelab.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
    val pulsado by interacciones.collectIsPressedAsState()
    val enfocado by interacciones.collectIsFocusedAsState()
    val reducirMovimiento = LocalReduceMotion.current
    val reducirTransparencia = LocalReduceTransparency.current
    val presion by animateFloatAsState(
        targetValue = if (pulsado && habilitado) 1f else 0f,
        animationSpec = tween(if (reducirMovimiento) 0 else if (pulsado) 90 else 150),
        label = "Presión del botón",
    )
    val relieve = relieveBoton(presion, reducirMovimiento)
    val tinte = if (acentuado) MunicipalColors.action else MunicipalColors.sky
    val intensidad = when {
        !habilitado -> 0.09f
        secundario -> 0.22f
        else -> 0.45f
    }
    val base = MunicipalColors.surface.copy(alpha = if (reducirTransparencia) 1f else 0.78f)
    val acabado = Brush.verticalGradient(
        0f to tinte.copy(alpha = intensidad).compositeOver(base),
        0.45f to tinte.copy(alpha = intensidad * 0.42f).compositeOver(base),
        0.72f to tinte.copy(alpha = intensidad * 0.47f).compositeOver(base),
        1f to tinte.copy(alpha = intensidad * 0.88f).compositeOver(base),
    )
    val brillo = if (habilitado) 1f else 0.48f
    val filo = Brush.verticalGradient(
        0f to MunicipalColors.ink.copy(alpha = (0.66f - 0.29f * presion) * brillo),
        0.56f to tinte.copy(alpha = 0.18f * brillo),
        1f to MunicipalColors.ink.copy(alpha = (0.31f + 0.20f * presion) * brillo),
    )
    val sombraInterior = Brush.verticalGradient(
        0f to Color.Black.copy(alpha = 0.48f * presion),
        0.42f to Color.Transparent,
        1f to tinte.copy(alpha = 0.10f * presion),
    )
    val foco = if (enfocado) Modifier.border(2.dp, MunicipalColors.sky, CircleShape) else Modifier

    Box(
        modificador.clickable(
            interactionSource = interacciones, indication = null, enabled = habilitado, role = Role.Button, onClick = accion,
        ).then(foco).padding(margen),
        propagateMinConstraints = true,
    ) {
        Box(
            Modifier.graphicsLayer {
                shape = CircleShape
                clip = true
                scaleX = relieve.escala
                scaleY = relieve.escala
                translationY = relieve.descenso.dp.toPx()
                shadowElevation = if (habilitado) relieve.sombra.dp.toPx() else 0f
            }.background(acabado).drawBehind { drawRect(sombraInterior) }.border(1.dp, filo, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalContentColor provides if (habilitado) MunicipalColors.ink else MunicipalColors.muted) {
                contenido()
            }
        }
    }
}
