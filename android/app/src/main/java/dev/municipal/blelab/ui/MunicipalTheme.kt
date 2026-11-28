package dev.municipal.blelab.ui

import android.app.Activity
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import dev.municipal.blelab.R

object MunicipalColors {
    val background = Color(0xFFFFFFFF)
    val surface = Color(0xFFF9FAFB)
    val ink = Color(0xFF111827)
    val muted = Color(0xFF6B7280)
    val blue = Color(0xFF0F4C94)
    val sky = Color(0xFF45B5DB)
    val action = Color(0xFFF0901B)
    val success = Color(0xFF45803B)
    val error = Color(0xFFDC2626)
    val wash = Color(0x3345B5DB)
}

val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalReduceTransparency = staticCompositionLocalOf { false }

private val MunicipalFont = FontFamily(
    Font(R.font.helvetica_neue_roman, FontWeight.Normal),
    Font(R.font.helvetica_neue_medium, FontWeight.Medium),
    Font(R.font.helvetica_neue_bold, FontWeight.Bold),
)

private val MunicipalTypography = Typography(
    headlineLarge = TextStyle(fontFamily = MunicipalFont, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontFamily = MunicipalFont, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontFamily = MunicipalFont, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontFamily = MunicipalFont, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontFamily = MunicipalFont, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontFamily = MunicipalFont, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontFamily = MunicipalFont, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontFamily = MunicipalFont, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontFamily = MunicipalFont, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontFamily = MunicipalFont, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontFamily = MunicipalFont, fontWeight = FontWeight.Medium),
)

private val MunicipalScheme = lightColorScheme(
    primary = MunicipalColors.blue,
    onPrimary = Color.White,
    secondary = MunicipalColors.sky,
    onSecondary = MunicipalColors.ink,
    background = MunicipalColors.background,
    onBackground = MunicipalColors.ink,
    surface = MunicipalColors.surface,
    onSurface = MunicipalColors.ink,
    surfaceVariant = MunicipalColors.surface,
    onSurfaceVariant = MunicipalColors.muted,
    error = MunicipalColors.error,
    onError = Color.White,
    outline = Color(0xFFE5E7EB),
)

@Composable
fun MunicipalTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = true
            controller.isAppearanceLightNavigationBars = true
        }
    }
    MaterialTheme(colorScheme = MunicipalScheme, typography = MunicipalTypography, content = content)
}

@Composable
fun ProvideMunicipalAccessibility(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val (motion, transparency) = remember(context) {
        val resolver = context.contentResolver
        val reduceMotion = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        val reduceTransparency = Settings.Secure.getInt(resolver, "reduce_transparency", 0) == 1
        reduceMotion to reduceTransparency
    }
    CompositionLocalProvider(
        LocalReduceMotion provides motion,
        LocalReduceTransparency provides transparency,
        content = content,
    )
}

@Composable
fun MunicipalGlass(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(28.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val solid = LocalReduceTransparency.current
    Box(modifier = modifier.shadow(elevation = if (solid) 0.dp else 10.dp, shape = shape, clip = false)) {
        Box(Modifier.matchParentSize().clip(shape)) {
            if (solid) {
                Box(Modifier.fillMaxSize().background(MunicipalColors.surface))
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                renderEffect = RenderEffect.createBlurEffect(18f, 18f, Shader.TileMode.CLAMP)
                                    .asComposeRenderEffect()
                            }
                        }
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.92f),
                                    MunicipalColors.sky.copy(alpha = 0.16f),
                                    Color.White.copy(alpha = 0.86f),
                                ),
                            ),
                        ),
                )
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(12.dp)
                        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), Color.Transparent))),
                )
            }
        }
        Box(modifier = Modifier.clip(shape), content = content)
    }
}

@Composable
fun MunicipalAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduceMotion = LocalReduceMotion.current
    val alpha by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduceMotion) 0.72f else 1f,
        animationSpec = tween(if (reduceMotion) 0 else 120),
        label = "action-press",
    )
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier.heightIn(min = 48.dp).graphicsLayer { this.alpha = alpha },
        shape = RoundedCornerShape(percent = 50),
        colors = ButtonDefaults.buttonColors(
            containerColor = MunicipalColors.action,
            contentColor = MunicipalColors.ink,
            disabledContainerColor = MunicipalColors.action.copy(alpha = 0.38f),
            disabledContentColor = MunicipalColors.ink.copy(alpha = 0.38f),
        ),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CountdownRing(
    progress: Float,
    secondsLabel: String,
    caption: String,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    val shown by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(if (reduceMotion) 0 else 200),
        label = "ring",
    )
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = MunicipalColors.blue.copy(alpha = 0.15f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke,
                )
                drawArc(
                    color = MunicipalColors.blue,
                    startAngle = -90f,
                    sweepAngle = 360f * shown,
                    useCenter = false,
                    style = stroke,
                )
            }
            Text(
                secondsLabel,
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                color = MunicipalColors.ink,
            )
        }
        Text(caption, style = MaterialTheme.typography.bodySmall, color = MunicipalColors.muted)
    }
}

@Composable
fun SectionBar(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    MunicipalGlass(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(48.dp)) {
            val itemWidth = maxWidth / labels.size
            val target = itemWidth * selected
            val offset = if (reduceMotion) {
                target
            } else {
                animateDpAsState(
                    targetValue = target,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
                    label = "section",
                ).value
            }
            Box(
                Modifier
                    .offset(x = offset)
                    .padding(4.dp)
                    .width(itemWidth - 8.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MunicipalColors.blue.copy(alpha = 0.12f)),
            )
            Row(Modifier.fillMaxSize()) {
                labels.forEachIndexed { index, label ->
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(role = Role.Tab, onClick = { onSelect(index) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            color = if (index == selected) MunicipalColors.blue else MunicipalColors.muted,
                            fontWeight = if (index == selected) FontWeight.Bold else FontWeight.Medium,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}
