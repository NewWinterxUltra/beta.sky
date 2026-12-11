package sky.friends.app.ui

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Пружины Material 3 Expressive: «пружинистые» для пространства, мягкие для эффектов */
object Motion {
    fun <T> fastSpatial() = spring<T>(dampingRatio = 0.6f, stiffness = 800f)
    fun <T> spatial() = spring<T>(dampingRatio = 0.7f, stiffness = 380f)
    fun <T> slowSpatial() = spring<T>(dampingRatio = 0.8f, stiffness = 200f)
    fun <T> effects() = spring<T>(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)
}

private val Violet = Color(0xFF5430FF)

private val LightScheme = lightColorScheme(
    primary = Violet, onPrimary = Color.White,
    primaryContainer = Color(0xFFE4DFFF), onPrimaryContainer = Color(0xFF1A0063),
    secondary = Color(0xFF5E5A7D), secondaryContainer = Color(0xFFE4DFF9), onSecondaryContainer = Color(0xFF1B1736),
    tertiary = Color(0xFF7E4E6B), tertiaryContainer = Color(0xFFFFD8EC), onTertiaryContainer = Color(0xFF320B26),
    background = Color(0xFFFCF8FF), surface = Color(0xFFFCF8FF),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF6F2FC), surfaceContainer = Color(0xFFF0ECF6),
    surfaceContainerHigh = Color(0xFFEBE6F1), surfaceContainerHighest = Color(0xFFE5E1EB),
)
private val DarkScheme = darkColorScheme(
    primary = Color(0xFFC7BFFF), onPrimary = Color(0xFF2A0092),
    primaryContainer = Color(0xFF3F14E0), onPrimaryContainer = Color(0xFFE4DFFF),
    secondaryContainer = Color(0xFF46425F), tertiaryContainer = Color(0xFF643752),
    background = Color(0xFF131218), surface = Color(0xFF131218),
    surfaceContainerLowest = Color(0xFF0E0D13), surfaceContainerLow = Color(0xFF1C1B21), surfaceContainer = Color(0xFF201F25),
    surfaceContainerHigh = Color(0xFF2A2930), surfaceContainerHighest = Color(0xFF35343B),
)

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(36.dp),
)

private fun type(): Typography {
    val t = Typography()
    return t.copy(
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-1).sp),
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun SkyTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val scheme: ColorScheme = if (Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
    } else if (dark) DarkScheme else LightScheme
    MaterialTheme(colorScheme = scheme, shapes = ExpressiveShapes, typography = type()) {
        // цвет текста по умолчанию — под тему (в тёмной — светлый)
        androidx.compose.material3.Surface(color = scheme.background, contentColor = scheme.onBackground) { content() }
    }
}

/**
 * Кнопка Expressive: при нажатии «таблетка» превращается в скруглённый квадрат
 * и чуть сжимается на пружине.
 */
@Composable
fun MorphButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.primary,
    content: Color = MaterialTheme.colorScheme.onPrimary,
    height: Dp = 56.dp,
    enabled: Boolean = true,
    pressedRadius: Dp = 14.dp,
    body: @Composable RowScope.() -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val radius by animateDpAsState(if (pressed) pressedRadius else height / 2, Motion.fastSpatial(), label = "r")
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, Motion.fastSpatial(), label = "s")
    Row(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (enabled) 1f else 0.45f }
            .clip(RoundedCornerShape(radius))
            .background(container)
            .clickable(src, ripple(), enabled = enabled, onClick = onClick)
            .defaultMinSize(minHeight = height)
            .padding(PaddingValues(horizontal = 24.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides content) {
            androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp)) { body() }
        }
    }
}

/** Круглая кнопка-иконка, которая при нажатии становится квадратной (как в звонилке Pixel) */
@Composable
fun MorphIcon(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    container: Color = MaterialTheme.colorScheme.secondaryContainer,
    content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    selected: Boolean = false,
    icon: @Composable () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val radius by animateDpAsState(when { pressed -> size * 0.22f; selected -> size * 0.3f; else -> size / 2 }, Motion.fastSpatial(), label = "r")
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, Motion.fastSpatial(), label = "s")
    Box(
        modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(radius)).background(container)
            .clickable(src, ripple(), onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { CompositionLocalProvider(LocalContentColor provides content) { icon() } }
}

val Mono = TextStyle(fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
