package dev.municipal.blelab.ui

import android.app.Activity
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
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

internal fun colorSrgb(valor: Int): Color = Color(valor or 0xff000000.toInt())

val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalReduceTransparency = staticCompositionLocalOf { false }

private val MunicipalFont = FontFamily(
    Font(R.font.helvetica_neue_roman, FontWeight.Normal),
    Font(R.font.helvetica_neue_medium, FontWeight.Medium),
    Font(R.font.helvetica_neue_bold, FontWeight.Bold),
)

private fun TextStyle.municipal() = copy(fontFamily = MunicipalFont)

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

@Composable
fun MunicipalTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
    }
    MaterialTheme(colorScheme = esquemaMunicipal, typography = MunicipalTypography) {
        Surface(Modifier.fillMaxSize(), color = MunicipalColors.background, contentColor = MunicipalColors.ink, content = content)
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
    Box(modifier.background(MunicipalColors.background).drawWithCache {
        val radius = maxOf(size.width * 0.72f, size.height * 0.42f, 1f)
        val sky = Brush.radialGradient(
            0f to MunicipalColors.sky.copy(alpha = 0.10f),
            0.52f to MunicipalColors.sky.copy(alpha = 0.04f),
            1f to MunicipalColors.sky.copy(alpha = 0f),
            center = Offset(size.width * 0.12f, size.height * 0.12f),
            radius = radius,
        )
        val blue = Brush.radialGradient(
            0f to MunicipalColors.blue.copy(alpha = 0.12f),
            1f to MunicipalColors.blue.copy(alpha = 0f),
            center = Offset(size.width * 0.92f, size.height * 0.84f),
            radius = radius,
        )
        onDrawBehind {
            if (!solid) {
                drawRect(sky)
                drawRect(blue)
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
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val gutter = if (maxWidth < 360.dp) 12.dp else 20.dp
        val pinAction = maxHeight < 520.dp || LocalDensity.current.fontScale >= 1.3f
        Column(
            Modifier.padding(horizontal = gutter).widthIn(max = 560.dp).fillMaxWidth().fillMaxHeight(),
        ) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val viewport = maxHeight
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = viewport)
                        .padding(vertical = if (pinAction) 8.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(
                        if (pinAction) 12.dp else 16.dp,
                        Alignment.CenterVertically,
                    ),
                ) {
                    content()
                    if (!pinAction) action()
                }
            }
            if (pinAction) {
                Box(Modifier.padding(vertical = 8.dp)) { action() }
            }
        }
    }
}

@Composable
fun MunicipalGlass(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .background(MunicipalColors.surface, shape)
            .border(1.dp, MunicipalColors.sky.copy(alpha = 0.25f), shape),
        content = content,
    )
}

@Composable
fun MunicipalAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    acentuada: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (acentuada) MunicipalColors.action else MunicipalColors.sky,
            contentColor = MunicipalColors.surface,
            disabledContainerColor = MunicipalColors.surface,
            disabledContentColor = MunicipalColors.muted,
        ),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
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
                drawArc(MunicipalColors.sky.copy(alpha = 0.25f), -90f, 360f, false, style = stroke)
                drawArc(MunicipalColors.sky, -90f, 360f * shown, false, style = stroke)
            }
            Text(
                secondsLabel,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontSize = if (compact) 17.sp else 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                color = MunicipalColors.ink,
            )
        }
        Text(caption, style = MaterialTheme.typography.bodyMedium, color = MunicipalColors.muted)
    }
}

@Composable
fun SectionBar(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val labels = listOf("Kiosco", "Marcar", "Laboratorio")
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelLarge
    BoxWithConstraints(modifier.widthIn(max = 460.dp).fillMaxWidth()) {
        val tabWidth = (maxWidth - 8.dp) / labels.size - 8.dp
        val labelWidth = textMeasurer.measure(
            labels.last(),
            style = labelStyle.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            softWrap = false,
        ).size.width
        val fit = with(density) { (tabWidth.toPx() / labelWidth).coerceIn(0.4f, 1f) }
        val fittedStyle = with(density) {
            labelStyle.copy(
                fontSize = (labelStyle.fontSize.toPx() * fit).toSp(),
                lineHeight = (labelStyle.lineHeight.toPx() * fit).toSp(),
            )
        }
        MunicipalGlass(Modifier.fillMaxWidth(), RoundedCornerShape(28.dp)) {
            Row(Modifier.fillMaxWidth().padding(4.dp).selectableGroup()) {
                labels.forEachIndexed { index, label ->
                    val isSelected = index == selected
                    val selection by animateColorAsState(
                        if (isSelected) MunicipalColors.sky else MunicipalColors.surface,
                        tween(duracionTransicion(reduceMotion)),
                        label = "section",
                    )
                    val tint by animateColorAsState(
                        if (isSelected) MunicipalColors.surface else MunicipalColors.muted,
                        tween(duracionTransicion(reduceMotion)), label = "texto de sección",
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(selection)
                            .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(index) })
                            .padding(horizontal = 2.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (index == 2) {
                            Icon(Icons.Outlined.Science, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                        } else {
                            val icon = if (index == 0) R.drawable.ic_beacon else R.drawable.ic_qr_mark
                            Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            label,
                            color = tint,
                            style = fittedStyle,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
