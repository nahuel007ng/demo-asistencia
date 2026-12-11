package dev.municipal.blelab.ui

import android.app.Activity
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import dev.municipal.blelab.R

object MunicipalColors {
    val background = colorSrgb(PaletaOscura.fondo)
    val surface = colorSrgb(PaletaOscura.superficie)
    val ink = colorSrgb(PaletaOscura.texto)
    val muted = colorSrgb(PaletaOscura.secundario)
    val blue = colorSrgb(PaletaOscura.institucional)
    val sky = colorSrgb(PaletaOscura.primario)
    val action = colorSrgb(PaletaOscura.acento)
    val error = colorSrgb(PaletaOscura.error)
}

@Immutable
internal data class ColoresMunicipales(
    val fondo: Color,
    val superficie: Color,
    val texto: Color,
    val secundario: Color,
    val institucional: Color,
    val primario: Color,
    val enlace: Color,
    val acento: Color,
    val error: Color,
    val bordeSuperficie: Color,
    val textoSobrePrimario: Color,
)

internal val coloresOscuros by lazy {
    ColoresMunicipales(
        fondo = colorSrgb(PaletaOscura.fondo),
        superficie = colorSrgb(PaletaOscura.superficie),
        texto = colorSrgb(PaletaOscura.texto),
        secundario = colorSrgb(PaletaOscura.secundario),
        institucional = colorSrgb(PaletaOscura.institucional),
        primario = colorSrgb(PaletaOscura.primario),
        enlace = colorSrgb(PaletaOscura.primario),
        acento = colorSrgb(PaletaOscura.acento),
        error = colorSrgb(PaletaOscura.error),
        bordeSuperficie = colorSrgb(PaletaOscura.primario).copy(alpha = 0.25f),
        textoSobrePrimario = colorSrgb(PaletaOscura.superficie),
    )
}

internal val coloresClaros by lazy {
    ColoresMunicipales(
        fondo = colorSrgb(PaletaClara.fondo),
        superficie = colorSrgb(PaletaClara.superficie),
        texto = colorSrgb(PaletaClara.texto),
        secundario = colorSrgb(PaletaClara.secundario),
        institucional = colorSrgb(PaletaClara.institucional),
        primario = colorSrgb(PaletaClara.primario),
        enlace = colorSrgb(PaletaClara.enlace),
        acento = colorSrgb(PaletaClara.acento),
        error = colorSrgb(PaletaClara.error),
        bordeSuperficie = colorSrgb(PaletaClara.bordeSuperficie),
        textoSobrePrimario = colorSrgb(PaletaClara.fondo),
    )
}

internal data class EstadoTemaMunicipal(
    val oscuro: Boolean,
    val colores: ColoresMunicipales,
    val cambiarModo: (Boolean) -> Unit,
)

internal val LocalTemaMunicipal = staticCompositionLocalOf { EstadoTemaMunicipal(true, coloresOscuros) {} }
internal val LocalEspacioBarraInferior = staticCompositionLocalOf { 0.dp }

internal object TemaMunicipal {
    val colores: ColoresMunicipales
        @Composable @ReadOnlyComposable get() = LocalTemaMunicipal.current.colores

    val oscuro: Boolean
        @Composable @ReadOnlyComposable get() = LocalTemaMunicipal.current.oscuro

    val cambiarModo: (Boolean) -> Unit
        @Composable @ReadOnlyComposable get() = LocalTemaMunicipal.current.cambiarModo
}

internal fun colorSrgb(valor: Int): Color = Color(valor or 0xff000000.toInt())

val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalReduceTransparency = staticCompositionLocalOf { false }

private val MunicipalFont = FontFamily(
    Font(R.font.helvetica_neue_roman, FontWeight.Normal),
    Font(R.font.helvetica_neue_medium, FontWeight.Medium),
    Font(R.font.helvetica_neue_bold, FontWeight.Bold),
)

private fun TextStyle.municipal() = copy(
    fontFamily = MunicipalFont,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.Both,
    ),
)

private val MunicipalTypography = with(Typography()) {
    Typography(
        headlineLarge = headlineLarge.municipal().copy(fontWeight = FontWeight.Bold),
        headlineMedium = headlineMedium.municipal().copy(fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.municipal().copy(fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.municipal().copy(fontWeight = FontWeight.Bold),
        titleMedium = titleMedium.municipal(),
        titleSmall = titleSmall.municipal(),
        bodyLarge = bodyLarge.municipal(),
        bodyMedium = bodyMedium.municipal(),
        bodySmall = bodySmall.municipal(),
        labelLarge = labelLarge.municipal(),
        labelMedium = labelMedium.municipal(),
        labelSmall = labelSmall.municipal(),
    )
}

internal val esquemaMunicipal by lazy {
    darkColorScheme(
        primary = MunicipalColors.sky,
        onPrimary = MunicipalColors.surface,
        primaryContainer = MunicipalColors.blue,
        onPrimaryContainer = MunicipalColors.ink,
        secondary = MunicipalColors.action,
        onSecondary = MunicipalColors.surface,
        secondaryContainer = MunicipalColors.surface,
        onSecondaryContainer = MunicipalColors.ink,
        background = MunicipalColors.background,
        onBackground = MunicipalColors.ink,
        surface = MunicipalColors.surface,
        onSurface = MunicipalColors.ink,
        surfaceVariant = MunicipalColors.surface,
        onSurfaceVariant = MunicipalColors.muted,
        error = MunicipalColors.error,
        onError = MunicipalColors.ink,
        errorContainer = MunicipalColors.error,
        onErrorContainer = MunicipalColors.ink,
        surfaceContainer = MunicipalColors.surface,
        surfaceContainerHigh = MunicipalColors.surface,
        surfaceContainerHighest = MunicipalColors.surface,
        surfaceTint = Color.Transparent,
        outline = MunicipalColors.muted,
    )
}

internal val esquemaMunicipalClaro by lazy {
    lightColorScheme(
        primary = colorSrgb(PaletaClara.primario),
        onPrimary = colorSrgb(PaletaClara.fondo),
        primaryContainer = colorSrgb(PaletaClara.enlace),
        onPrimaryContainer = colorSrgb(PaletaClara.texto),
        secondary = colorSrgb(PaletaClara.acento),
        onSecondary = colorSrgb(PaletaClara.fondo),
        secondaryContainer = colorSrgb(PaletaClara.superficie),
        onSecondaryContainer = colorSrgb(PaletaClara.texto),
        background = colorSrgb(PaletaClara.fondo),
        onBackground = colorSrgb(PaletaClara.texto),
        surface = colorSrgb(PaletaClara.superficie),
        onSurface = colorSrgb(PaletaClara.texto),
        surfaceVariant = colorSrgb(PaletaClara.superficie),
        onSurfaceVariant = colorSrgb(PaletaClara.secundario),
        error = colorSrgb(PaletaClara.error),
        onError = colorSrgb(PaletaClara.fondo),
        errorContainer = colorSrgb(PaletaClara.error),
        onErrorContainer = colorSrgb(PaletaClara.fondo),
        surfaceContainer = colorSrgb(PaletaClara.superficie),
        surfaceContainerHigh = colorSrgb(PaletaClara.superficie),
        surfaceContainerHighest = colorSrgb(PaletaClara.superficie),
        surfaceTint = Color.Transparent,
        outline = colorSrgb(PaletaClara.secundario),
    )
}

internal fun esquemaMunicipal(oscuro: Boolean) = if (oscuro) esquemaMunicipal else esquemaMunicipalClaro

@Composable
fun MunicipalTheme(
    oscuro: Boolean = true,
    alCambiarModo: (Boolean) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !oscuro
            controller.isAppearanceLightNavigationBars = !oscuro
        }
    }
    val colores = if (oscuro) coloresOscuros else coloresClaros
    CompositionLocalProvider(LocalTemaMunicipal provides EstadoTemaMunicipal(oscuro, colores, alCambiarModo)) {
        MaterialTheme(colorScheme = esquemaMunicipal(oscuro), typography = MunicipalTypography) {
            Surface(Modifier.fillMaxSize(), color = colores.fondo, contentColor = colores.texto) {
                FondoCristal(Modifier.fillMaxSize(), fondo = { MunicipalBackdrop(it) }) { content() }
            }
        }
    }
}

@Composable
fun ProvideMunicipalAccessibility(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    fun reducirMovimiento() = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    var movimientoReducido by remember(resolver) { mutableStateOf(reducirMovimiento()) }
    val transparenciaReducida = remember(resolver) { Settings.Secure.getInt(resolver, "reduce_transparency", 0) == 1 }
    DisposableEffect(resolver) {
        val observador = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { movimientoReducido = reducirMovimiento() }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observador)
        onDispose { resolver.unregisterContentObserver(observador) }
    }
    CompositionLocalProvider(
        LocalReduceMotion provides movimientoReducido,
        LocalReduceTransparency provides transparenciaReducida,
        content = content,
    )
}

@Composable
fun MunicipalBackdrop(modifier: Modifier = Modifier) {
    val solid = LocalReduceTransparency.current
    val oscuro = TemaMunicipal.oscuro
    val colores = TemaMunicipal.colores
    Box(modifier.background(colores.fondo).drawWithCache {
        val radius = maxOf(size.width * 0.72f, size.height * 0.42f, 1f)
        val superior = Brush.radialGradient(
            0f to colores.enlace.copy(alpha = if (oscuro) 0.10f else 0.08f),
            0.52f to colores.enlace.copy(alpha = if (oscuro) 0.04f else 0.03f),
            1f to colores.enlace.copy(alpha = 0f),
            center = Offset(size.width * 0.12f, size.height * 0.12f),
            radius = radius,
        )
        val inferior = Brush.radialGradient(
            0f to colores.institucional.copy(alpha = if (oscuro) 0.12f else 0.06f),
            1f to colores.institucional.copy(alpha = 0f),
            center = Offset(size.width * 0.92f, size.height * 0.84f),
            radius = radius,
        )
        onDrawBehind {
            if (!solid) {
                drawRect(superior)
                drawRect(inferior)
            }
        }
    })
}

@Composable
fun MunicipalPage(
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val espacioBarra = LocalEspacioBarraInferior.current
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val gutter = if (maxWidth < 360.dp) 12.dp else 20.dp
        val pinAction = maxHeight < 520.dp || LocalDensity.current.fontScale >= 1.3f
        val margenVertical = if (pinAction) 8.dp else 16.dp
        Column(
            Modifier.padding(horizontal = gutter).widthIn(max = 560.dp).fillMaxWidth().fillMaxHeight(),
        ) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(top = margenVertical, bottom = margenVertical + if (pinAction) 0.dp else espacioBarra),
                verticalArrangement = Arrangement.spacedBy(if (pinAction) 12.dp else 16.dp),
            ) {
                content()
                if (!pinAction) action()
            }
            if (pinAction) {
                Box(Modifier.padding(top = 8.dp, bottom = 8.dp + espacioBarra)) { action() }
            }
        }
    }
}

@Composable
fun MunicipalGlass(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    refractarFondo: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val colores = TemaMunicipal.colores
    val oscuro = TemaMunicipal.oscuro
    val sombra = if (oscuro) Modifier else Modifier.shadow(
        elevation = 2.dp,
        shape = shape,
        ambientColor = Color(0x14002454),
        spotColor = Color(0x1A002454),
    )
    if (refractarFondo) {
        FondoCristal(modifier, fondo = { lienzo ->
            Box(lienzo.then(sombra).background(colores.superficie, shape).border(1.dp, colores.bordeSuperficie, shape))
        }, contenido = content)
    } else {
        Box(
            modifier.then(sombra).background(colores.superficie, shape).border(1.dp, colores.bordeSuperficie, shape),
            content = content,
        )
    }
}

@Composable
fun CountdownRing(
    progress: Float,
    secondsLabel: String,
    caption: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val reduceMotion = LocalReduceMotion.current
    val colores = TemaMunicipal.colores
    val shown by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(duracionTransicion(reduceMotion)),
        label = "ring",
    )
    Row(
        modifier.clearAndSetSemantics { contentDescription = "$secondsLabel $caption" },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(if (compact) 56.dp else 68.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(5.dp)) {
                val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                drawArc(colores.primario.copy(alpha = 0.25f), -90f, 360f, false, style = stroke)
                drawArc(colores.primario, -90f, 360f * shown, false, style = stroke)
            }
            Text(
                secondsLabel,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontSize = if (compact) 17.sp else 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                color = colores.texto,
            )
        }
        Text(caption, style = MaterialTheme.typography.bodyMedium, color = colores.secundario)
    }
}
