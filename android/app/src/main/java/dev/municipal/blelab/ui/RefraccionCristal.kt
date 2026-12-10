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
import androidx.compose.ui.graphics.Color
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
    modificador: Modifier,
    fondo: FondoOptico?,
    ampliacion: Float = 0.27f,
    reflejo: Float = 0.06f,
    iconos: FondoOptico? = null,
    tinte: Color = Color.Transparent,
    bordeRespaldo: Color = MunicipalColors.muted.copy(alpha = 0.48f),
    desplazamiento: () -> Offset = { Offset.Zero },
) {
    if (fondo != null && Build.VERSION.SDK_INT >= 33 && !LocalReduceTransparency.current) {
        CristalRefractado(modificador, fondo, iconos, ampliacion, reflejo, tinte, desplazamiento)
    } else {
        val solido = LocalReduceTransparency.current
        val colorRespaldo = if (tinte.alpha > 0f) {
            tinte.copy(alpha = if (solido) 1f else tinte.alpha)
        } else {
            MunicipalColors.blue.copy(alpha = if (solido) 1f else 0.58f)
        }
        Canvas(modificador.graphicsLayer {
            val posicion = desplazamiento()
            translationX = posicion.x
            translationY = posicion.y
        }.clip(CircleShape).border(1.dp, bordeRespaldo, CircleShape)) {
            drawRect(colorRespaldo)
        }
    }
}

@Composable
internal fun LenteGotaBarra(
    modificador: Modifier,
    barra: FondoOptico?,
    desplazamiento: () -> Offset,
    escalaX: () -> Float,
    escalaY: () -> Float,
    elevacion: () -> Float,
) {
    if (barra != null && Build.VERSION.SDK_INT >= 33 && !LocalReduceTransparency.current) {
        GotaBarraRefractada(modificador, barra, desplazamiento, escalaX, escalaY, elevacion)
    } else {
        val solido = LocalReduceTransparency.current
        Canvas(
            modificador.graphicsLayer {
                val posicion = desplazamiento()
                translationX = posicion.x
                translationY = posicion.y
                this.scaleX = escalaX()
                this.scaleY = escalaY()
                shadowElevation = elevacion().dp.toPx()
                ambientShadowColor = Color(0x28002454)
                spotShadowColor = Color(0x3D002454)
                shape = CircleShape
                clip = true
            }.border(1.dp, colorSrgb(PaletaBarraClara.borde), CircleShape),
        ) {
            drawRect(colorSrgb(PaletaBarraClara.activo).copy(alpha = if (solido) 0.14f else 0.10f))
        }
    }
}

@Composable
@RequiresApi(33)
private fun CristalRefractado(
    modificador: Modifier,
    fondo: FondoOptico,
    iconos: FondoOptico?,
    ampliacion: Float,
    reflejo: Float,
    tinte: Color,
    desplazamiento: () -> Offset,
) {
    val muestraFondo = rememberGraphicsLayer()
    val muestraIconos = if (iconos != null) rememberGraphicsLayer() else null
    val cristal = rememberGraphicsLayer()
    val filtro = remember { RuntimeShader(REFRACCION_CRISTAL) }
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
            filtro.apply {
                setFloatUniform("semiejes", size.width / 2, size.height / 2)
                setFloatUniform("ampliacion", ampliacion)
                setFloatUniform("reflejo", reflejo)
                setFloatUniform("tinte", tinte.red, tinte.green, tinte.blue, tinte.alpha)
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

@Composable
@RequiresApi(33)
private fun GotaBarraRefractada(
    modificador: Modifier,
    barra: FondoOptico,
    desplazamiento: () -> Offset,
    escalaX: () -> Float,
    escalaY: () -> Float,
    elevacion: () -> Float,
) {
    val muestraBarra = rememberGraphicsLayer()
    val cristal = rememberGraphicsLayer()
    val filtro = remember { RuntimeShader(REFRACCION_GOTA_BARRA) }
    var origen by remember { mutableStateOf(Offset.Zero) }
    Box(modificador.onGloballyPositioned { origen = it.positionInRoot() }) {
        Box(Modifier.matchParentSize().graphicsLayer {
            val posicion = desplazamiento()
            translationX = posicion.x
            translationY = posicion.y
            this.scaleX = escalaX()
            this.scaleY = escalaY()
            shadowElevation = elevacion().dp.toPx()
            ambientShadowColor = Color(0x28002454)
            spotShadowColor = Color(0x3D002454)
            shape = CircleShape
            clip = true
        }.drawWithCache {
            if (size.width <= 0f || size.height <= 0f || barra.tamano == IntSize.Zero) {
                return@drawWithCache onDrawBehind {}
            }
            filtro.setFloatUniform("semiejes", size.width / 2f, size.height / 2f)
            val densidad = this
            val direccion = layoutDirection
            muestraBarra.record(densidad, direccion, barra.tamano) { drawLayer(barra.capa) }
            cristal.record(densidad, direccion, IntSize(size.width.toInt(), size.height.toInt())) {
                drawLayer(muestraBarra)
            }
            cristal.renderEffect = RenderEffect.createRuntimeShaderEffect(filtro, "fondo").asComposeRenderEffect()
            onDrawBehind {
                val posicion = origen + desplazamiento()
                muestraBarra.moverMuestra(barra.origen - posicion)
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
    uniform float4 tinte;

    half4 main(float2 punto) {
        float2 distancia = punto - semiejes;
        float2 normalizada = distancia / semiejes;
        float radio = min(length(normalizada), 1.0);
        float aumento = ampliacion * (0.64 + 0.36 * radio);
        half4 muestra = fondo.eval(semiejes + distancia * (1.0 - aumento));
        half3 baseTinte = mix(muestra.rgb, half3(tinte.rgb) * muestra.a, half(tinte.a));

        float anchoRecto = max(semiejes.x - semiejes.y, 0.0);
        float2 curva = float2(max(abs(distancia.x) - anchoRecto, 0.0), distancia.y) / semiejes.y;
        float borde = smoothstep(0.87, 0.99, length(curva));
        float luz = 0.29 - 0.12 * normalizada.y;
        half intensidad = half(reflejo + borde * luz);
        half3 claro = mix(baseTinte, half3(0.80, 0.91, 1.0) * muestra.a, intensidad);
        return half4(claro, muestra.a);
    }
"""

private const val REFRACCION_GOTA_BARRA = """
    uniform shader fondo;
    uniform float2 semiejes;

    half4 main(float2 punto) {
        float2 d = punto - semiejes;
        float r = max(min(semiejes.x, semiejes.y), 1.0);
        float anchoRecto = max(semiejes.x - r, 0.0);
        float2 centroCurva = float2(clamp(d.x, -anchoRecto, anchoRecto), 0.0);
        float2 desdeCentro = d - centroCurva;
        float largo = max(length(desdeCentro), 0.001);
        float2 normal = desdeCentro / largo;
        float profundidad = r - largo;

        float anchoBisel = max(r * 0.32, 3.5);
        float factorBisel = clamp(1.0 - max(profundidad, 0.0) / anchoBisel, 0.0, 1.0);
        float angulo = asin(clamp(factorBisel * 0.90, 0.0, 0.96));
        float rayo = tan(angulo - asin(sin(angulo) / 1.48));
        float2 refraccion = normal * rayo * anchoBisel * 1.18;

        float2 uvInterior = semiejes + d * 0.92;
        float2 muestraBase = uvInterior - refraccion;
        float2 dispersion = normal * factorBisel * 2.6;

        half rCanal = fondo.eval(muestraBase - dispersion).r;
        half gCanal = fondo.eval(muestraBase).g;
        half bCanal = fondo.eval(muestraBase + dispersion).b;
        half aCanal = fondo.eval(muestraBase).a;

        half3 vidrio = mix(half3(rCanal, gCanal, bCanal), half3(0.90, 0.95, 1.0) * aCanal, half(0.12));

        float filo = exp(-pow((profundidad - 1.5) / 1.4, 2.0));
        float luzSuperior = smoothstep(0.25, -0.9, d.y / r);
        float luzInferior = smoothstep(-0.25, 0.9, d.y / r);

        vidrio = mix(vidrio, half3(0.05, 0.18, 0.38) * aCanal, half(filo * (0.15 + 0.15 * luzInferior)));
        vidrio += half3(1.0, 1.0, 1.0) * half(filo * 0.65 * luzSuperior * aCanal);
        return half4(vidrio, aCanal);
    }
"""
