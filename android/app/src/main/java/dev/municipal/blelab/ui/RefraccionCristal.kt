package dev.municipal.blelab.ui

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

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
    destelloToque: () -> Float = { 0f },
    dispersionLuz: () -> Float = { 0f },
    puntoLuz: () -> Offset = { Offset.Zero },
    desplazamiento: () -> Offset = { Offset.Zero },
) {
    if (fondo != null && Build.VERSION.SDK_INT >= 33 && !LocalReduceTransparency.current) {
        CristalRefractado(
            modificador,
            fondo,
            iconos,
            ampliacion,
            reflejo,
            tinte,
            material,
            oscuro,
            luzToque,
            destelloToque,
            dispersionLuz,
            puntoLuz,
            desplazamiento,
        )
    } else {
        val solido = LocalReduceTransparency.current
        val colorRespaldo = if (tinte.alpha > 0f) {
            tinte.copy(alpha = if (solido) 1f else tinte.alpha)
        } else {
            MunicipalColors.blue.copy(alpha = if (solido) 1f else 0.58f)
        }
        val bordeEspecular = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (oscuro) 0.34f else 0.72f),
                bordeRespaldo,
            ),
        )
        Canvas(modificador.graphicsLayer {
            val posicion = desplazamiento()
            translationX = posicion.x
            translationY = posicion.y
        }.clip(CircleShape).border(1.dp, bordeEspecular, CircleShape)) {
            drawRect(colorRespaldo)
            val brillo = maxOf(luzToque(), destelloToque())
            if (brillo > 0.01f) {
                val foco = puntoLuz()
                val centro = Offset(
                    size.width * (0.5f + foco.x * 0.5f),
                    size.height * (0.5f + foco.y * 0.5f),
                )
                val radio = maxOf(size.width, size.height) * 1.15f
                val fuerza = (if (oscuro) 0.16f else 0.28f) * brillo
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to Color.White.copy(alpha = fuerza),
                        0.55f to Color.White.copy(alpha = fuerza * 0.35f),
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
    anchoOpcion: Dp,
    altoOpcion: Dp,
    barra: FondoOptico?,
    oscuro: Boolean,
    superficieFondo: Color,
    desplazamiento: () -> Offset,
    escalaX: () -> Float,
    escalaY: () -> Float,
    progresoCristal: () -> Float,
    luzToque: () -> Float,
    destelloLlegada: () -> Float,
    puntoLuz: () -> Offset,
    margenDp: DesfaseOptico = margenLenteTabsDp(anchoOpcion.value, altoOpcion.value),
) {
    if (barra != null && Build.VERSION.SDK_INT >= 33 && !LocalReduceTransparency.current) {
        LenteGlassTabsRefractada(
            anchoOpcion,
            altoOpcion,
            barra,
            oscuro,
            superficieFondo,
            desplazamiento,
            escalaX,
            escalaY,
            progresoCristal,
            luzToque,
            destelloLlegada,
            puntoLuz,
            margenDp,
        )
    } else {
        val solido = LocalReduceTransparency.current
        val fondoPastilla = colorSrgb(if (oscuro) PaletaGlassTabs.pastillaOscura else PaletaGlassTabs.pastillaClara)
        val bordeGradiente = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (oscuro) 0.34f else 0.72f),
                Color.White.copy(alpha = if (oscuro) 0.10f else 0.20f),
            ),
        )
        SuperposicionCentrada(anchoOpcion, altoOpcion) {
            Canvas(
                Modifier
                    .size(anchoOpcion, altoOpcion)
                    .graphicsLayer {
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
                    }
                    .border(1.dp, bordeGradiente, CircleShape),
            ) {
                val progreso = progresoCristal().coerceIn(0f, 1f)
                val alpha = if (solido) 0.96f else 0.90f - 0.56f * progreso
                drawRect(fondoPastilla.copy(alpha = alpha))
                val brillo = maxOf(luzToque(), destelloLlegada())
                if (brillo > 0.01f) {
                    val foco = puntoLuz()
                    val centro = Offset(size.width * (0.5f + foco.x * 0.5f), size.height * (0.5f + foco.y * 0.5f))
                    val radio = maxOf(size.width, size.height) * 0.9f
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to Color.White.copy(alpha = (if (oscuro) 0.18f else 0.30f) * brillo),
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
}

@Composable
private fun SuperposicionCentrada(
    ancho: Dp,
    alto: Dp,
    contenido: @Composable () -> Unit,
) {
    val densidad = LocalDensity.current
    val anchoPx = with(densidad) { ancho.toPx() }.roundToInt().coerceAtLeast(1)
    val altoPx = with(densidad) { alto.toPx() }.roundToInt().coerceAtLeast(1)
    Layout(content = contenido) { medibles, _ ->
        val restricciones = Constraints.fixed(anchoPx, altoPx)
        val medidos = medibles.map { it.measure(restricciones) }
        layout(0, 0) {
            medidos.forEach { it.place(-it.width / 2, -it.height / 2) }
        }
    }
}

private fun spotColorFor(oscuro: Boolean): Color? = if (oscuro) Color(0x45000B1C) else Color(0x220F172A)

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
    destelloToque: () -> Float,
    dispersionLuz: () -> Float,
    puntoLuz: () -> Offset,
    desplazamiento: () -> Offset,
) {
    val muestraFondo = rememberGraphicsLayer()
    val muestraIconos = if (iconos != null) rememberGraphicsLayer() else null
    val cristal = rememberGraphicsLayer()
    val filtro = remember { RuntimeShader(REFRACCION_CRISTAL) }
    var origen by remember { mutableStateOf(Offset.Zero) }
    var ultimaLuz by remember { mutableStateOf(-1f) }
    var ultimoDestello by remember { mutableStateOf(-1f) }
    var ultimaDispersion by remember { mutableStateOf(-1f) }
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
                setFloatUniform("densidad", density)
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
            ultimoDestello = -1f
            ultimaDispersion = -1f
            ultimoTenido = tenidoFloat
            ultimoOscuro = oscuroFloat
            onDrawBehind {
                val luz = luzToque().coerceIn(0f, 1f)
                val destello = destelloToque().coerceIn(0f, 1f)
                val dispersion = dispersionLuz().coerceIn(0f, 1f)
                val foco = puntoLuz()
                if (luz != ultimaLuz ||
                    destello != ultimoDestello ||
                    dispersion != ultimaDispersion ||
                    foco != ultimoPunto ||
                    tenidoFloat != ultimoTenido ||
                    oscuroFloat != ultimoOscuro
                ) {
                    filtro.setFloatUniform("luzToque", luz)
                    filtro.setFloatUniform("destello", destello)
                    filtro.setFloatUniform("dispersionLuz", dispersion)
                    filtro.setFloatUniform("puntoLuz", foco.x, foco.y)
                    cristal.renderEffect = RenderEffect.createRuntimeShaderEffect(filtro, "fondo").asComposeRenderEffect()
                    ultimaLuz = luz
                    ultimoDestello = destello
                    ultimaDispersion = dispersion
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
    anchoOpcion: Dp,
    altoOpcion: Dp,
    barra: FondoOptico,
    oscuro: Boolean,
    superficieFondo: Color,
    desplazamiento: () -> Offset,
    escalaX: () -> Float,
    escalaY: () -> Float,
    progresoCristal: () -> Float,
    luzToque: () -> Float,
    destelloLlegada: () -> Float,
    puntoLuz: () -> Offset,
    margen: DesfaseOptico,
) {
    val anchoMarco = anchoOpcion + margen.xDp.dp * 2
    val altoMarco = altoOpcion + margen.yDp.dp * 2
    val muestraBarra = rememberGraphicsLayer()
    val cristal = rememberGraphicsLayer()
    val filtro = remember { RuntimeShader(REFRACCION_LENTE_TABS) }
    var origen by remember { mutableStateOf(Offset.Zero) }
    var ultimaEscalaX by remember { mutableStateOf(-1f) }
    var ultimaEscalaY by remember { mutableStateOf(-1f) }
    var ultimoProgreso by remember { mutableStateOf(-1f) }
    var ultimaLuz by remember { mutableStateOf(-1f) }
    var ultimoDestello by remember { mutableStateOf(-1f) }
    var ultimoPunto by remember { mutableStateOf(Offset.Unspecified) }
    var ultimoOscuro by remember { mutableStateOf(-1f) }
    val colorPastilla = colorSrgb(if (oscuro) PaletaGlassTabs.pastillaOscura else PaletaGlassTabs.pastillaClara)

    SuperposicionCentrada(anchoMarco, altoMarco) {
        Box(Modifier.size(anchoMarco, altoMarco).onGloballyPositioned { origen = it.positionInRoot() }) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val posicion = desplazamiento()
                        translationX = posicion.x
                        translationY = posicion.y
                    }
                    .drawWithCache {
                        if (size.width <= 0f || size.height <= 0f || barra.tamano == IntSize.Zero) {
                            return@drawWithCache onDrawBehind {}
                        }
                        val anchoBasePx = anchoOpcion.toPx()
                        val altoBasePx = altoOpcion.toPx()
                        val oscuroFloat = if (oscuro) 1f else 0f
                        filtro.setFloatUniform("centro", size.width / 2f, size.height / 2f)
                        filtro.setFloatUniform("densidad", density)
                        filtro.setFloatUniform("oscuro", oscuroFloat)
                        filtro.setFloatUniform("superficie", superficieFondo.red, superficieFondo.green, superficieFondo.blue)
                        filtro.setFloatUniform("colorPastilla", colorPastilla.red, colorPastilla.green, colorPastilla.blue)
                        val densidad = this
                        val direccion = layoutDirection
                        muestraBarra.record(densidad, direccion, barra.tamano) { drawLayer(barra.capa) }
                        cristal.record(densidad, direccion, IntSize(size.width.toInt(), size.height.toInt())) {
                            drawLayer(muestraBarra)
                        }
                        ultimoProgreso = -1f
                        onDrawBehind {
                            val sx = escalaX().coerceAtLeast(0.5f)
                            val sy = escalaY().coerceAtLeast(0.5f)
                            val progreso = progresoCristal().coerceIn(0f, 1f)
                            val escarcha = escarchaLenteTabs(progreso)
                            val luz = luzToque().coerceIn(0f, 1f)
                            val destello = destelloLlegada().coerceIn(0f, 1f)
                            val foco = puntoLuz()
                            if (sx != ultimaEscalaX ||
                                sy != ultimaEscalaY ||
                                progreso != ultimoProgreso ||
                                luz != ultimaLuz ||
                                destello != ultimoDestello ||
                                foco != ultimoPunto ||
                                oscuroFloat != ultimoOscuro
                            ) {
                                filtro.setFloatUniform("semiejes", (anchoBasePx * sx) / 2f, (altoBasePx * sy) / 2f)
                                filtro.setFloatUniform("progreso", progreso)
                                filtro.setFloatUniform("escarcha", escarcha)
                                filtro.setFloatUniform("luzToque", luz)
                                filtro.setFloatUniform("destello", destello)
                                filtro.setFloatUniform("puntoLuz", foco.x, foco.y)
                                filtro.setFloatUniform("oscuro", oscuroFloat)
                                cristal.renderEffect = RenderEffect.createRuntimeShaderEffect(filtro, "fondo").asComposeRenderEffect()
                                ultimaEscalaX = sx
                                ultimaEscalaY = sy
                                ultimoProgreso = progreso
                                ultimaLuz = luz
                                ultimoDestello = destello
                                ultimoPunto = foco
                                ultimoOscuro = oscuroFloat
                            }
                            val posicion = origen + desplazamiento()
                            muestraBarra.moverMuestra(barra.origen - posicion)
                            drawLayer(cristal)
                        }
                    },
            )
        }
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
    uniform float densidad;
    uniform float luzToque;
    uniform float destello;
    uniform float dispersionLuz;
    uniform float2 puntoLuz;

    half4 main(float2 punto) {
        float2 local = punto - semiejes;
        float r = max(min(semiejes.x, semiejes.y), 1.0);
        float anchoRecto = max(semiejes.x - r, 0.0);
        float2 curva = float2(clamp(local.x, -anchoRecto, anchoRecto), 0.0);
        float2 desdeCurva = local - curva;
        float largo = max(length(desdeCurva), 0.0001);
        float2 dir = desdeCurva / largo;
        float dist = largo - r;

        float bevel = max(min(r * 0.48, 12.0 * densidad), 6.0 * densidad);
        float depth = clamp(-dist / bevel, 0.0, 1.0);
        float t = pow(max(depth, 0.0001), 1.0 / 1.4);
        float h = sqrt(max(1.0 - (1.0 - t) * (1.0 - t), 0.0));
        float edge = 1.0 - smoothstep(0.0, bevel * 0.38, -dist);

        float2 normalizada = local / max(semiejes, float2(1.0));
        float radio = min(length(normalizada), 1.0);
        float aumento = ampliacion * (0.64 + 0.36 * radio);
        float refract = 14.0 * densidad;
        float2 bend = -dir * refract * pow(max(edge, 0.0001), 2.1);
        float2 puntoMuestra = semiejes + local * (1.0 - aumento) + bend;
        float split = 0.042;
        half4 muestra = fondo.eval(puntoMuestra);
        float3 refractada = float3(
            fondo.eval(puntoMuestra + bend * split).r,
            float(muestra.g),
            fondo.eval(puntoMuestra - bend * split).b
        );

        float3 baseTinte = mix(refractada, float3(tinte.rgb) * float(muestra.a), float(tinte.a));
        float3 glass = mix(baseTinte, refractada, edge * 0.34 * tenido);

        float ny = clamp(local.y / max(semiejes.y, 1.0), -1.0, 1.0);
        float nx = clamp(local.x / max(semiejes.x, 1.0), -1.0, 1.0);
        float top = (1.0 - smoothstep(-0.05, 0.75, ny)) * (1.0 - nx * 0.12) * 0.16 + 0.02;
        glass *= pow(max(1.0 - float3(1.0, 1.0, 0.72) * top, float3(0.0001)), float3(1.0 / 2.2));

        float up = clamp(-dir.y, 0.0, 1.0);
        float down = clamp(dir.y, 0.0, 1.0);
        float left = clamp(-dir.x, 0.0, 1.0);
        float right = clamp(dir.x, 0.0, 1.0);
        float inner = 0.045;

        float innerBand = smoothstep(bevel * -0.19, bevel * -0.024, dist);
        glass *= pow(max(1.0 - innerBand * (up * 0.45 + left * 0.5 + right * 0.3 + down * 0.15) * inner * 1.8, 0.0001), 1.0 / 2.2);
        float deepBand = smoothstep(bevel * -0.73, bevel * -0.13, dist);
        glass *= pow(max(1.0 - deepBand * left * inner * 1.6, 0.0001), 1.0 / 2.2);
        float hx = (dist + bevel * 0.45) / (bevel * 0.26);
        float ring = exp(-hx * hx);
        glass *= pow(max(1.0 - ring * (right * 0.85 + left * 0.50 + up * 0.14 + down * 0.10) * inner * 1.2, 0.0001), 1.0 / 2.2);

        float normalZ = sqrt(max(1.0 - (1.0 - h) * (1.0 - h), 0.0));
        float fresnel = pow(max(1.0 - normalZ, 0.0001), 4.5);
        float rimW = max(1.15 * densidad, r * 0.042);
        float rimLine = 1.0 - smoothstep(0.0, rimW * 1.65, abs(dist + rimW * 1.4));
        float fall = exp(-pow(local.y / max(r * 0.75, 1.0), 2.0));
        float studio = right * right * fall * 0.92 + down * down * 0.24 + left * left * 0.60;
        float2 lightDir = normalize(puntoLuz + float2(0.001, -0.001));
        float lightCos = dot(dir, lightDir);
        float facing = clamp(lightCos, 0.0, 1.0);
        float away = clamp(-lightCos, 0.0, 1.0);
        float aimed = facing * facing * 0.90 + away * away * 0.55;
        float lean = 0.40 * clamp(luzToque + destello, 0.0, 1.0);
        float rimDir = mix(studio, aimed, lean);
        float front = mix(right, facing, lean);
        glass += float3(1.0) * (rimLine * rimDir * (0.52 + reflejo) + fresnel * front * 0.14) * float(muestra.a);

        float shine = mix(0.68, 0.52, oscuro);
        float toLight = abs(dir.x + dir.y);
        float along = max(-dist, 0.0) / (1.30 * densidad * sqrt(max(1.0, toLight)));
        if (along < 1.0) {
            glass = mix(glass, float3(1.0) * float(muestra.a), shine * pow(max(min(1.0, toLight), 0.0001), 1.5) * (1.0 - pow(max(along, 0.0001), 1.5)));
        }

        glass += float3(1.0, 0.92, 0.86) * smoothstep(0.70, 0.98, depth) * down * 0.09 * float(muestra.a);

        float glassL = max(dot(glass, float3(0.2126, 0.7152, 0.0722)), 0.0001);
        float2 foco = puntoLuz * semiejes;
        float dFoco = length(local - foco);
        float altoBoton = max(semiejes.y * 2.0, 1.0);
        float radioGlow = altoBoton * (1.65 + 3.20 * clamp(dispersionLuz, 0.0, 1.0));
        float caidaGlow = smoothstep(1.0, 0.0, dFoco / max(radioGlow, 1.0));
        float glowAt = destello * 0.85 * caidaGlow * caidaGlow;
        glass *= pow(glassL, 1.0 / (1.0 + glowAt)) / glassL;

        float radioLuz = max(semiejes.x * 1.45, altoBoton * 1.35);
        float caidaLuz = smoothstep(1.0, 0.0, dFoco / max(radioLuz, 1.0));
        float white = mix(0.24, 0.14, oscuro) * luzToque * caidaLuz * caidaLuz;
        glass = mix(glass, float3(1.0) * float(muestra.a), min(white, 1.0));

        return half4(clamp(half3(glass), half3(0.0), half3(1.0)), muestra.a);
    }
"""

private const val REFRACCION_LENTE_TABS = """
    uniform shader fondo;
    uniform float2 centro;
    uniform float2 semiejes;
    uniform float progreso;
    uniform float escarcha;
    uniform float luzToque;
    uniform float destello;
    uniform float2 puntoLuz;
    uniform float oscuro;
    uniform float densidad;
    uniform float3 superficie;
    uniform float3 colorPastilla;

    float3 muestraFondo(float2 puntoMuestra) {
        half4 c = fondo.eval(puntoMuestra);
        return float3(c.rgb) + (1.0 - float(c.a)) * superficie;
    }

    half4 main(float2 punto) {
        float2 local = punto - centro;
        float r = max(min(semiejes.x, semiejes.y), 1.0);
        float anchoRecto = max(semiejes.x - r, 0.0);
        float2 curva = float2(clamp(local.x, -anchoRecto, anchoRecto), 0.0);
        float2 desdeCurva = local - curva;
        float largo = max(length(desdeCurva), 0.0001);
        float2 dir = desdeCurva / largo;
        float dist = largo - r;

        float mask = 1.0 - smoothstep(-0.75, 0.75, dist);
        float shadowOffset = 5.0 * densidad * (0.5 + 0.5 * progreso);
        float shadowSoft = max(10.0 * densidad * (0.6 + 0.4 * progreso), 1.0);
        float2 localSombra = local - float2(0.0, shadowOffset);
        float2 curvaSombra = float2(clamp(localSombra.x, -anchoRecto, anchoRecto), 0.0);
        float distSombra = length(localSombra - curvaSombra) - r;
        float fuerzaSombra = smoothstep(shadowSoft, -shadowSoft * 0.25, distSombra);
        float opacidadSombra = mix(0.08, 0.16, progreso) * (1.0 + 0.40 * oscuro) * (1.0 - mask);
        half4 sombra = half4(0.0, 0.02, 0.08, 1.0) * half(fuerzaSombra * opacidadSombra);

        if (mask <= 0.001) {
            return sombra;
        }

        float bevel = max(r * 0.72, 8.0 * densidad);
        float depth = clamp(-dist / bevel, 0.0, 1.0);
        float t = pow(max(depth, 0.0001), 1.0 / 1.4);
        float h = sqrt(max(1.0 - (1.0 - t) * (1.0 - t), 0.0));
        float edge = 1.0 - smoothstep(0.0, bevel * 0.38, -dist);

        float2 magnified = local / (0.12 * progreso * h + 1.0);
        float refract = (3.0 + 22.0 * progreso) * densidad * (0.15 + 0.85 * progreso);
        float2 bend = -dir * refract * pow(max(edge, 0.0001), 2.1);
        float split = 0.065 * progreso;
        float2 at = centro + magnified;

        float3 glass = float3(
            muestraFondo(at + bend * (1.0 + split)).r,
            muestraFondo(at + bend).g,
            muestraFondo(at + bend * (1.0 - split)).b
        );

        float luma = dot(glass, float3(0.2126, 0.7152, 0.0722));
        float saturacion = mix(1.08, 1.14, oscuro);
        glass = max(mix(float3(luma), glass, saturacion), 0.0);

        float lit = clamp(progreso * 1.15, 0.0, 1.0);
        float ny = clamp(local.y / max(semiejes.y, 1.0), -1.0, 1.0);
        float nx = clamp(local.x / max(semiejes.x, 1.0), -1.0, 1.0);
        float top = ((1.0 - smoothstep(-0.05, 0.75, ny)) * (1.0 - nx * 0.12) * 0.18 + 0.02) * lit;
        float3 topDim = pow(max(1.0 - float3(1.0, 1.0, 0.72) * top, float3(0.0001)), float3(1.0 / 2.2));
        glass *= topDim;

        glass = mix(glass, colorPastilla, escarcha * 0.88);

        float up = clamp(-dir.y, 0.0, 1.0);
        float down = clamp(dir.y, 0.0, 1.0);
        float left = clamp(-dir.x, 0.0, 1.0);
        float right = clamp(dir.x, 0.0, 1.0);
        float inner = 0.10 * lit;

        float innerBand = smoothstep(bevel * -0.19, bevel * -0.024, dist);
        glass *= pow(max(1.0 - innerBand * (up + left * 0.6 + right * 0.3 + down * 0.15) * inner * 2.2, 0.0001), 1.0 / 2.2);
        float deepBand = smoothstep(bevel * -0.73, bevel * -0.13, dist);
        glass *= pow(max(1.0 - deepBand * left * inner * 2.0, 0.0001), 1.0 / 2.2);
        float hx = (dist + bevel * 0.45) / (bevel * 0.26);
        float ring = exp(-hx * hx);
        glass *= pow(max(1.0 - ring * (right * 0.9 + up * 0.5 + left * 0.4 + down * 0.3) * inner * 1.5, 0.0001), 1.0 / 2.2);

        float normalZ = sqrt(max(1.0 - (1.0 - h) * (1.0 - h), 0.0));
        float fresnel = pow(max(1.0 - normalZ, 0.0001), 4.5);
        float rimW = max(1.15 * densidad, r * 0.045);
        float rimLine = 1.0 - smoothstep(0.0, rimW * 1.65, abs(dist + rimW * 1.4));
        float fall = exp(-pow(local.y / max(r * 0.75, 1.0), 2.0));
        float studio = right * right * fall * 0.95 + down * down * 0.25 + left * left * 0.65;
        float2 lightDir = normalize(puntoLuz + float2(0.001, -0.001));
        float lightCos = dot(dir, lightDir);
        float facing = clamp(lightCos, 0.0, 1.0);
        float away = clamp(-lightCos, 0.0, 1.0);
        float aimed = facing * facing * 0.9 + away * away * 0.55;
        float lean = 0.40 * clamp(luzToque + destello, 0.0, 1.0);
        float rimDir = mix(studio, aimed, lean);
        float front = mix(right, facing, lean);
        glass += float3(1.0) * (rimLine * rimDir * 0.62 + fresnel * front * 0.14) * lit;

        float shine = mix(0.72, 0.58, oscuro);
        float toLight = abs(dir.x + dir.y);
        float along = max(-dist, 0.0) / (1.35 * densidad * sqrt(max(1.0, toLight)));
        if (along < 1.0) {
            glass = mix(glass, float3(1.0), shine * pow(max(min(1.0, toLight), 0.0001), 1.5) * (1.0 - pow(max(along, 0.0001), 1.5)) * lit);
        }

        glass += float3(1.0, 0.92, 0.86) * smoothstep(0.70, 0.98, depth) * down * 0.10 * lit;

        float glassL = max(dot(glass, float3(0.2126, 0.7152, 0.0722)), 0.0001);
        float2 foco = puntoLuz * semiejes;
        float radioGlow = max(semiejes.x, semiejes.y) * 1.45;
        float dGlow = smoothstep(1.0, 0.0, length(local - foco) / max(radioGlow, 1.0));
        float alcanceGlow = dGlow * dGlow;
        float glowAt = destello * 1.15 * alcanceGlow;
        glass *= pow(glassL, 1.0 / (1.0 + glowAt)) / glassL;

        float white = mix(0.30, 0.18, oscuro) * luzToque * alcanceGlow;
        glass = mix(glass, float3(1.0), min(white, 1.0));

        return mix(sombra, half4(clamp(half3(glass), half3(0.0), half3(1.0)), 1.0), half(mask));
    }
"""
