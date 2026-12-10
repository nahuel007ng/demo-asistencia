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
import androidx.compose.ui.graphics.Brush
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

internal fun Modifier.registrarFondoOptico(
    fondo: FondoOptico?,
    activo: () -> Boolean = { true },
): Modifier {
    if (fondo == null) return this
    return onGloballyPositioned {
        fondo.origen = it.positionInRoot()
        fondo.tamano = it.size
    }.graphicsLayer().drawWithContent {
        if (activo()) {
            fondo.capa.record { this@drawWithContent.drawContent() }
            drawLayer(fondo.capa)
        } else {
            drawContent()
        }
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
    material: MaterialCristal = MaterialCristal.CLARO,
    oscuro: Boolean = true,
    luzToque: () -> Float = { 0f },
    puntoLuz: () -> Offset = { Offset.Zero },
    desplazamiento: () -> Offset = { Offset.Zero },
) {
    if (fondo != null && Build.VERSION.SDK_INT >= 33 && !LocalReduceTransparency.current) {
        CristalRefractado(
            modificador, fondo, iconos, ampliacion, reflejo, tinte, material, oscuro, luzToque, puntoLuz, desplazamiento,
        )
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
            val brillo = luzToque()
            if (brillo > 0.01f) {
                val foco = puntoLuz()
                val centro = Offset(
                    size.width * (0.5f + foco.x * 0.5f),
                    size.height * (0.5f + foco.y * 0.5f),
                )
                val radio = maxOf(size.width, size.height) * 0.85f
                val fuerza = (if (oscuro) 0.16f else 0.28f) * brillo
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to Color.White.copy(alpha = fuerza),
                        1f to Color.Transparent,
                        center = centro,
                        radius = radio.coerceAtLeast(1f),
                    ),
                    radius = radio,
                    center = centro,
                )
            }
        }
    }
}

@Composable
internal fun LenteGlassTabs(
    modificador: Modifier,
    barra: FondoOptico?,
    oscuro: Boolean,
    desplazamiento: () -> Offset,
    escalaX: () -> Float,
    escalaY: () -> Float,
    progresoCristal: () -> Float,
    luzToque: () -> Float,
    puntoLuz: () -> Offset,
) {
    if (barra != null && Build.VERSION.SDK_INT >= 33 && !LocalReduceTransparency.current) {
        LenteGlassTabsRefractada(
            modificador, barra, oscuro, desplazamiento, escalaX, escalaY, progresoCristal, luzToque, puntoLuz,
        )
    } else {
        val solido = LocalReduceTransparency.current
        val fondoPastilla = colorSrgb(if (oscuro) PaletaGlassTabs.pastillaOscura else PaletaGlassTabs.pastillaClara)
        val bordePastilla = if (oscuro) Color.White.copy(alpha = 0.22f) else Color(0x220F172A)
        Canvas(
            modificador.graphicsLayer {
                val posicion = desplazamiento()
                translationX = posicion.x
                translationY = posicion.y
                this.scaleX = escalaX()
                this.scaleY = escalaY()
                shadowElevation = (if (oscuro) 6f else 4f).dp.toPx()
                ambientShadowColor = Color(0x28002454)
                spotColorFor(oscuro)?.let { spotShadowColor = it }
                shape = CircleShape
                clip = true
            }.border(1.dp, bordePastilla, CircleShape),
        ) {
            val progreso = progresoCristal().coerceIn(0f, 1f)
            val alpha = if (solido) 0.96f else 0.90f - 0.52f * progreso
            drawRect(fondoPastilla.copy(alpha = alpha))
            val brillo = luzToque()
            if (brillo > 0.01f) {
                val foco = puntoLuz()
                val centro = Offset(size.width * (0.5f + foco.x * 0.5f), size.height * (0.5f + foco.y * 0.5f))
                val radio = maxOf(size.width, size.height) * 0.9f
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to Color.White.copy(alpha = (if (oscuro) 0.16f else 0.28f) * brillo),
                        1f to Color.Transparent,
                        center = centro,
                        radius = radio.coerceAtLeast(1f),
                    ),
                    radius = radio,
                    center = centro,
                )
            }
        }
    }
}

private fun spotColorFor(oscuro: Boolean): Color? = if (oscuro) Color(0x45000B1C) else Color(0x220F172A)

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
    material: MaterialCristal,
    oscuro: Boolean,
    luzToque: () -> Float,
    puntoLuz: () -> Offset,
    desplazamiento: () -> Offset,
) {
    val muestraFondo = rememberGraphicsLayer()
    val muestraIconos = if (iconos != null) rememberGraphicsLayer() else null
    val cristal = rememberGraphicsLayer()
    val filtro = remember { RuntimeShader(REFRACCION_CRISTAL) }
    var origen by remember { mutableStateOf(Offset.Zero) }
    var ultimaLuz by remember { mutableStateOf(-1f) }
    var ultimoPunto by remember { mutableStateOf(Offset.Unspecified) }
    var ultimoTenido by remember { mutableStateOf(-1f) }
    var ultimoOscuro by remember { mutableStateOf(-1f) }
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
            val tenidoFloat = if (material == MaterialCristal.TENIDO) 1f else 0f
            val oscuroFloat = if (oscuro) 1f else 0f
            filtro.apply {
                setFloatUniform("semiejes", size.width / 2f, size.height / 2f)
                setFloatUniform("ampliacion", ampliacion)
                setFloatUniform("reflejo", reflejo)
                setFloatUniform("tinte", tinte.red, tinte.green, tinte.blue, tinte.alpha)
                setFloatUniform("tenido", tenidoFloat)
                setFloatUniform("oscuro", oscuroFloat)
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
            ultimaLuz = -1f
            ultimoTenido = tenidoFloat
            ultimoOscuro = oscuroFloat
            onDrawBehind {
                val luz = luzToque().coerceIn(0f, 1f)
                val foco = puntoLuz()
                if (luz != ultimaLuz || foco != ultimoPunto || tenidoFloat != ultimoTenido || oscuroFloat != ultimoOscuro) {
                    filtro.setFloatUniform("luzToque", luz)
                    filtro.setFloatUniform("puntoLuz", foco.x, foco.y)
                    cristal.renderEffect = RenderEffect.createRuntimeShaderEffect(filtro, "fondo").asComposeRenderEffect()
                    ultimaLuz = luz
                    ultimoPunto = foco
                    ultimoTenido = tenidoFloat
                    ultimoOscuro = oscuroFloat
                }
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
private fun LenteGlassTabsRefractada(
    modificador: Modifier,
    barra: FondoOptico,
    oscuro: Boolean,
    desplazamiento: () -> Offset,
    escalaX: () -> Float,
    escalaY: () -> Float,
    progresoCristal: () -> Float,
    luzToque: () -> Float,
    puntoLuz: () -> Offset,
) {
    val muestraBarra = rememberGraphicsLayer()
    val cristal = rememberGraphicsLayer()
    val filtro = remember { RuntimeShader(REFRACCION_LENTE_TABS) }
    var origen by remember { mutableStateOf(Offset.Zero) }
    var ultimoProgreso by remember { mutableStateOf(-1f) }
    var ultimaLuz by remember { mutableStateOf(-1f) }
    var ultimoPunto by remember { mutableStateOf(Offset.Unspecified) }
    var ultimoOscuro by remember { mutableStateOf(-1f) }
    Box(modificador.onGloballyPositioned { origen = it.positionInRoot() }) {
        Box(Modifier.matchParentSize().graphicsLayer {
            val posicion = desplazamiento()
            translationX = posicion.x
            translationY = posicion.y
            this.scaleX = escalaX()
            this.scaleY = escalaY()
            shadowElevation = (if (oscuro) 8f else 5f).dp.toPx()
            ambientShadowColor = Color(0x28002454)
            spotShadowColor = Color(0x3D002454)
            shape = CircleShape
            clip = true
        }.drawWithCache {
            if (size.width <= 0f || size.height <= 0f || barra.tamano == IntSize.Zero) {
                return@drawWithCache onDrawBehind {}
            }
            val oscuroFloat = if (oscuro) 1f else 0f
            filtro.setFloatUniform("semiejes", size.width / 2f, size.height / 2f)
            filtro.setFloatUniform("oscuro", oscuroFloat)
            val densidad = this
            val direccion = layoutDirection
            muestraBarra.record(densidad, direccion, barra.tamano) { drawLayer(barra.capa) }
            cristal.record(densidad, direccion, IntSize(size.width.toInt(), size.height.toInt())) {
                drawLayer(muestraBarra)
            }
            ultimoProgreso = -1f
            onDrawBehind {
                val progreso = progresoCristal().coerceIn(0f, 1f)
                val luz = luzToque().coerceIn(0f, 1f)
                val foco = puntoLuz()
                if (progreso != ultimoProgreso || luz != ultimaLuz || foco != ultimoPunto || oscuroFloat != ultimoOscuro) {
                    filtro.setFloatUniform("progreso", progreso)
                    filtro.setFloatUniform("luzToque", luz)
                    filtro.setFloatUniform("puntoLuz", foco.x, foco.y)
                    filtro.setFloatUniform("oscuro", oscuroFloat)
                    cristal.renderEffect = RenderEffect.createRuntimeShaderEffect(filtro, "fondo").asComposeRenderEffect()
                    ultimoProgreso = progreso
                    ultimaLuz = luz
                    ultimoPunto = foco
                    ultimoOscuro = oscuroFloat
                }
                val posicion = origen + desplazamiento()
                muestraBarra.moverMuestra(barra.origen - posicion)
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
    uniform float tenido;
    uniform float oscuro;
    uniform float luzToque;
    uniform float2 puntoLuz;

    half4 main(float2 punto) {
        float2 d = punto - semiejes;
        float r = max(min(semiejes.x, semiejes.y), 1.0);
        float anchoRecto = max(semiejes.x - r, 0.0);
        float2 centroCurva = float2(clamp(d.x, -anchoRecto, anchoRecto), 0.0);
        float2 desdeCentro = d - centroCurva;
        float largo = max(length(desdeCentro), 0.001);
        float2 normal = desdeCentro / largo;
        float profundidad = r - largo;

        float anchoBisel = max(r * 0.30, 3.0);
        float factorBisel = clamp(1.0 - max(profundidad, 0.0) / anchoBisel, 0.0, 1.0);
        float angulo = asin(clamp(factorBisel * 0.85, 0.0, 0.94));
        float rayo = tan(angulo - asin(sin(angulo) / 1.45));
        float2 refraccion = normal * rayo * anchoBisel * 0.85;

        float2 normalizada = d / semiejes;
        float radio = min(length(normalizada), 1.0);
        float aumento = ampliacion * (0.64 + 0.36 * radio);
        float2 puntoMuestra = semiejes + d * (1.0 - aumento) - refraccion;
        half4 muestra = fondo.eval(puntoMuestra);
        half3 baseTinte = mix(muestra.rgb, half3(tinte.rgb) * muestra.a, half(tinte.a));

        float filo = exp(-pow((profundidad - 1.4) / 1.4, 2.0));
        float luzSuperior = smoothstep(0.25, -0.9, d.y / r);
        float luzInferior = smoothstep(-0.25, 0.9, d.y / r);
        float bordeCurvo = smoothstep(0.87, 0.99, clamp(largo / r, 0.0, 1.0));
        float brilloBorde = (reflejo + bordeCurvo * (0.26 - 0.10 * normalizada.y));
        half3 claro = mix(baseTinte, half3(0.84, 0.93, 1.0) * muestra.a, half(brilloBorde * (1.0 - tenido * 0.55)));
        claro = mix(claro, half3(1.0, 1.0, 1.0) * muestra.a, half(tenido * bordeCurvo * 0.16));
        claro += half3(1.0, 1.0, 1.0) * half(filo * (0.48 * luzSuperior + 0.16 * luzInferior) * muestra.a);

        float2 foco = puntoLuz * semiejes;
        float radioLuz = clamp(max(semiejes.x, semiejes.y) * 1.15, 36.0, 240.0);
        float distLuz = clamp(1.0 - length(d - foco) / radioLuz, 0.0, 1.0);
        float fuerzaLuz = mix(0.30, 0.16, oscuro) * luzToque * distLuz * distLuz;
        claro = mix(claro, half3(1.0, 1.0, 1.0) * muestra.a, half(fuerzaLuz));
        return half4(claro, muestra.a);
    }
"""

private const val REFRACCION_LENTE_TABS = """
    uniform shader fondo;
    uniform float2 semiejes;
    uniform float progreso;
    uniform float luzToque;
    uniform float2 puntoLuz;
    uniform float oscuro;

    half4 main(float2 punto) {
        float2 d = punto - semiejes;
        float r = max(min(semiejes.x, semiejes.y), 1.0);
        float anchoRecto = max(semiejes.x - r, 0.0);
        float2 centroCurva = float2(clamp(d.x, -anchoRecto, anchoRecto), 0.0);
        float2 desdeCentro = d - centroCurva;
        float largo = max(length(desdeCentro), 0.001);
        float2 normal = desdeCentro / largo;
        float profundidad = r - largo;

        float anchoBisel = max(r * 0.34, 3.5);
        float factorBisel = clamp(1.0 - max(profundidad, 0.0) / anchoBisel, 0.0, 1.0);
        float angulo = asin(clamp(factorBisel * 0.90, 0.0, 0.96));
        float rayo = tan(angulo - asin(sin(angulo) / 1.48));
        float2 refraccion = normal * rayo * anchoBisel * (0.28 + 0.92 * progreso);

        float2 uvInterior = semiejes + d * (1.0 - 0.12 * progreso);
        float2 muestraBase = uvInterior - refraccion;
        float2 dispersion = normal * factorBisel * (2.6 * progreso);

        half rCanal = fondo.eval(muestraBase - dispersion).r;
        half gCanal = fondo.eval(muestraBase).g;
        half bCanal = fondo.eval(muestraBase + dispersion).b;
        half aCanal = fondo.eval(muestraBase).a;

        half3 vidrio = half3(rCanal, gCanal, bCanal);
        half3 colorPastilla = mix(half3(1.0, 1.0, 1.0), half3(0.09, 0.22, 0.39), half(oscuro));
        float mezclaTinte = mix(0.76, 0.08, progreso);
        vidrio = mix(vidrio, colorPastilla * aCanal, half(mezclaTinte));

        float filo = exp(-pow((profundidad - 1.5) / 1.4, 2.0));
        float luzSuperior = smoothstep(0.25, -0.9, d.y / r);
        float luzInferior = smoothstep(-0.25, 0.9, d.y / r);
        vidrio = mix(vidrio, half3(0.05, 0.18, 0.38) * aCanal, half(filo * (0.10 + 0.12 * luzInferior)));
        vidrio += half3(1.0, 1.0, 1.0) * half(filo * (0.58 * luzSuperior + 0.18 * luzInferior) * aCanal);

        float2 foco = puntoLuz * semiejes;
        float radioLuz = clamp(max(semiejes.x, semiejes.y) * 1.45, 36.0, 260.0);
        float distLuz = clamp(1.0 - length(d - foco) / radioLuz, 0.0, 1.0);
        float fuerzaLuz = mix(0.30, 0.16, oscuro) * luzToque * distLuz * distLuz;
        vidrio = mix(vidrio, half3(1.0, 1.0, 1.0) * aCanal, half(fuerzaLuz));
        return half4(vidrio, aCanal);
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
