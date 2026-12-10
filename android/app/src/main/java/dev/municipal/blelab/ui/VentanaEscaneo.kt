package dev.municipal.blelab.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

@Composable
internal fun VentanaEscaneo(
    fase: FaseEscaneo,
    cancelar: () -> Unit,
    cerrar: () -> Unit,
    camara: @Composable (Modifier) -> Unit,
    detalle: @Composable () -> Unit = {},
) {
    val cerrarActual by rememberUpdatedState(cerrar)
    LaunchedEffect(fase) {
        if (fase != FaseEscaneo.LEYENDO) {
            delay(DURACION_RESULTADO_ESCANEO_MS)
            cerrarActual()
        }
    }
    Dialog(
        onDismissRequest = if (fase == FaseEscaneo.LEYENDO) cancelar else cerrar,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        FondoCristal(Modifier.fillMaxSize(), fondo = { MunicipalBackdrop(it) }) {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                val apaisada = maxWidth >= 620.dp && maxHeight < maxWidth * 0.75f
                val alturaCamara = (maxHeight * if (apaisada) 0.84f else 0.57f).coerceIn(120.dp, 400.dp)
                val disposicion = Modifier.widthIn(max = if (apaisada) 860.dp else 520.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState()).padding(16.dp)
                val controles: @Composable (Modifier) -> Unit = { modificador ->
                    Column(modificador, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            fase.mensaje, style = MaterialTheme.typography.titleLarge, color = TemaMunicipal.colores.texto,
                            modifier = Modifier.semantics {
                                heading()
                                liveRegion = LiveRegionMode.Polite
                            },
                        )
                        if (fase == FaseEscaneo.LEYENDO) {
                            detalle()
                            MunicipalAction("Cancelar", cancelar, Modifier.fillMaxWidth(), acentuada = true)
                        }
                    }
                }
                if (apaisada) {
                    Row(disposicion, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        RecuadroEscaneo(fase, camara, Modifier.weight(1.2f).height(alturaCamara))
                        controles(Modifier.weight(1f))
                    }
                } else {
                    Column(disposicion, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        RecuadroEscaneo(fase, camara, Modifier.fillMaxWidth().height(alturaCamara))
                        controles(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun RecuadroEscaneo(fase: FaseEscaneo, camara: @Composable (Modifier) -> Unit, modificador: Modifier) {
    val intensidad = if (fase.pulsa(LocalReduceMotion.current)) {
        val pulso = rememberInfiniteTransition(label = "pulso del marco")
        pulso.animateFloat(0.58f, 1f, infiniteRepeatable(tween(950), RepeatMode.Reverse), label = "brillo")
    } else null
    val color = colorSrgb(fase.color)
    Box(modificador.clip(RoundedCornerShape(24.dp)).background(TemaMunicipal.colores.superficie)) {
        if (fase == FaseEscaneo.LEYENDO) camara(Modifier.matchParentSize())
        Canvas(Modifier.matchParentSize()) {
            val brillo = intensidad?.value ?: 1f
            val lado = (size.minDimension * 0.68f).coerceAtMost(280.dp.toPx())
            val inicio = Offset((size.width - lado) / 2, (size.height - lado) / 2)
            val marco = Size(lado, lado)
            val curva = CornerRadius(15.dp.toPx())
            drawRoundRect(Color.Black.copy(alpha = 0.68f), inicio, marco, curva, style = Stroke(7.dp.toPx()))
            drawRoundRect(color.copy(alpha = 0.16f * brillo), inicio, marco, curva, style = Stroke(18.dp.toPx()))
            drawRoundRect(color.copy(alpha = 0.36f * brillo), inicio, marco, curva, style = Stroke(9.dp.toPx()))
            drawRoundRect(color.copy(alpha = brillo), inicio, marco, curva, style = Stroke(3.dp.toPx()))
        }
    }
}
