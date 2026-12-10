package dev.municipal.blelab.ui

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp

internal class FondoOptico(val capa: GraphicsLayer) {
    var origen by mutableStateOf(Offset.Zero)
}

internal val LocalFondoOptico = staticCompositionLocalOf<FondoOptico?> { null }

@Composable
internal fun recordarFondoOptico(): FondoOptico? {
    if (Build.VERSION.SDK_INT < 33 || LocalReduceTransparency.current) return null
    val capa = rememberGraphicsLayer()
    return remember(capa) { FondoOptico(capa) }
}

internal fun Modifier.registrarFondoOptico(fondo: FondoOptico?): Modifier {
    if (fondo == null) return this
    return onGloballyPositioned { fondo.origen = it.positionInRoot() }.drawWithContent {
        fondo.capa.record { this@drawWithContent.drawContent() }
        drawLayer(fondo.capa)
    }
}

@Composable
internal fun FondoCristal(
    modificador: Modifier, fondo: @Composable (Modifier) -> Unit, contenido: @Composable BoxScope.() -> Unit,
) {
    val fondoOptico = recordarFondoOptico()
    Box(modificador) {
        fondo(Modifier.matchParentSize().registrarFondoOptico(fondoOptico))
        CompositionLocalProvider(LocalFondoOptico provides fondoOptico) { contenido() }
    }
}

@Composable
internal fun LenteCristal(
    modificador: Modifier, fondo: FondoOptico?, ampliacion: Float = 0.27f,
    reflejo: Float = 0.06f, presion: Float = 0f,
) {
    if (fondo != null && Build.VERSION.SDK_INT >= 33 && !LocalReduceTransparency.current) {
        CristalRefractado(modificador, fondo, ampliacion, reflejo, presion)
    } else {
        val solido = LocalReduceTransparency.current
        Canvas(modificador.clip(CircleShape).border(1.dp, MunicipalColors.muted.copy(alpha = 0.48f), CircleShape)) {
            drawRect(MunicipalColors.blue.copy(alpha = if (solido) 1f else 0.58f - presion * 0.12f))
        }
    }
}

@Composable
@RequiresApi(33)
private fun CristalRefractado(
    modificador: Modifier, fondo: FondoOptico, ampliacion: Float, reflejo: Float, presion: Float,
) {
    val cristal = rememberGraphicsLayer()
    val filtro = remember { RuntimeShader(REFRACCION_CRISTAL) }
    var origen by remember { mutableStateOf(Offset.Zero) }
    Canvas(modificador.onGloballyPositioned { origen = it.positionInRoot() }.clip(CircleShape)) {
        if (size.width <= 0f || size.height <= 0f || fondo.capa.size.width == 0) return@Canvas
        val desfase = fondo.origen - origen
        filtro.setFloatUniform("semiejes", size.width / 2, size.height / 2)
        filtro.setFloatUniform("ampliacion", ampliacion + presion * 0.06f)
        filtro.setFloatUniform("reflejo", reflejo)
        filtro.setFloatUniform("presion", presion)
        cristal.record {
            translate(desfase.x, desfase.y) { drawLayer(fondo.capa) }
        }
        cristal.renderEffect = RenderEffect.createRuntimeShaderEffect(filtro, "fondo").asComposeRenderEffect()
        drawLayer(cristal)
    }
}

private const val REFRACCION_CRISTAL = """
    uniform shader fondo;
    uniform float2 semiejes;
    uniform float ampliacion;
    uniform float reflejo;
    uniform float presion;

    half4 main(float2 punto) {
        float2 distancia = punto - semiejes;
        float2 normalizada = distancia / semiejes;
        float radio = min(length(normalizada), 1.0);
        float aumento = ampliacion * (0.64 + 0.36 * radio);
        half4 muestra = fondo.eval(semiejes + distancia * (1.0 - aumento));

        float anchoRecto = max(semiejes.x - semiejes.y, 0.0);
        float2 curva = float2(max(abs(distancia.x) - anchoRecto, 0.0), distancia.y) / semiejes.y;
        float borde = smoothstep(0.87, 0.99, length(curva));
        float luz = 0.29 - 0.12 * normalizada.y + 0.12 * presion * normalizada.y;
        half intensidad = half(reflejo + borde * luz);
        half3 claro = mix(muestra.rgb, half3(0.80, 0.91, 1.0) * muestra.a, intensidad);
        return half4(claro, muestra.a);
    }
"""
