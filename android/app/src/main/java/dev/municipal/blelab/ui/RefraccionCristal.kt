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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

internal class FondoOptico(val capa: GraphicsLayer) {
    var origen by mutableStateOf(Offset.Zero)
    var tamano by mutableStateOf(IntSize.Zero)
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
    return onGloballyPositioned {
        fondo.origen = it.positionInRoot()
        fondo.tamano = it.size
    }.graphicsLayer().drawWithContent {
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
    reflejo: Float = 0.06f, iconos: FondoOptico? = null, desplazamiento: () -> Offset = { Offset.Zero },
) {
    if (fondo != null && Build.VERSION.SDK_INT >= 33 && !LocalReduceTransparency.current) {
        CristalRefractado(modificador, fondo, iconos, ampliacion, reflejo, desplazamiento)
    } else {
        val solido = LocalReduceTransparency.current
        Canvas(modificador.graphicsLayer {
            val posicion = desplazamiento()
            translationX = posicion.x
            translationY = posicion.y
        }.clip(CircleShape).border(1.dp, MunicipalColors.muted.copy(alpha = 0.48f), CircleShape)) {
            drawRect(MunicipalColors.blue.copy(alpha = if (solido) 1f else 0.58f))
        }
    }
}

@Composable
@RequiresApi(33)
private fun CristalRefractado(
    modificador: Modifier, fondo: FondoOptico, iconos: FondoOptico?,
    ampliacion: Float, reflejo: Float, desplazamiento: () -> Offset,
) {
    val muestraFondo = rememberGraphicsLayer()
    val muestraIconos = if (iconos != null) rememberGraphicsLayer() else null
    val cristal = rememberGraphicsLayer()
    var origen by remember { mutableStateOf(Offset.Zero) }
    Box(modificador.onGloballyPositioned { origen = it.positionInRoot() }) {
        Box(Modifier.matchParentSize().graphicsLayer {
            val posicion = desplazamiento()
            translationX = posicion.x
            translationY = posicion.y
            shape = CircleShape
            clip = true
        }.drawWithCache {
            if (size.width <= 0f || size.height <= 0f || fondo.tamano == IntSize.Zero) {
                return@drawWithCache onDrawBehind {}
            }
            val filtro = RuntimeShader(REFRACCION_CRISTAL).apply {
                setFloatUniform("semiejes", size.width / 2, size.height / 2)
                setFloatUniform("ampliacion", ampliacion)
                setFloatUniform("reflejo", reflejo)
            }
            val densidad = this
            val direccion = layoutDirection
            muestraFondo.record(densidad, direccion, fondo.tamano) { drawLayer(fondo.capa) }
            if (iconos != null && muestraIconos != null && iconos.tamano != IntSize.Zero) {
                muestraIconos.record(densidad, direccion, iconos.tamano) { drawLayer(iconos.capa) }
            }
            cristal.record(densidad, direccion, IntSize(size.width.toInt(), size.height.toInt())) {
                drawLayer(muestraFondo)
                if (muestraIconos != null) drawLayer(muestraIconos)
            }
            cristal.renderEffect = RenderEffect.createRuntimeShaderEffect(filtro, "fondo").asComposeRenderEffect()
            onDrawBehind {
                val posicion = origen + desplazamiento()
                muestraFondo.moverMuestra(fondo.origen - posicion)
                if (iconos != null && muestraIconos != null) muestraIconos.moverMuestra(iconos.origen - posicion)
                drawLayer(cristal)
            }
        })
    }
}

private fun GraphicsLayer.moverMuestra(desfase: Offset) {
    translationX = desfase.x
    translationY = desfase.y
}

private const val REFRACCION_CRISTAL = """
    uniform shader fondo;
    uniform float2 semiejes;
    uniform float ampliacion;
    uniform float reflejo;

    half4 main(float2 punto) {
        float2 distancia = punto - semiejes;
        float2 normalizada = distancia / semiejes;
        float radio = min(length(normalizada), 1.0);
        float aumento = ampliacion * (0.64 + 0.36 * radio);
        half4 muestra = fondo.eval(semiejes + distancia * (1.0 - aumento));

        float anchoRecto = max(semiejes.x - semiejes.y, 0.0);
        float2 curva = float2(max(abs(distancia.x) - anchoRecto, 0.0), distancia.y) / semiejes.y;
        float borde = smoothstep(0.87, 0.99, length(curva));
        float luz = 0.29 - 0.12 * normalizada.y;
        half intensidad = half(reflejo + borde * luz);
        half3 claro = mix(muestra.rgb, half3(0.80, 0.91, 1.0) * muestra.a, intensidad);
        return half4(claro, muestra.a);
    }
"""
