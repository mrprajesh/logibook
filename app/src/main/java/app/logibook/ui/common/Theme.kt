package app.logibook.ui.common

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Colours beyond Material's slots, from the Voice Diary design. */
@Immutable
data class LogiColors(
    val auto: Color,
    val highlight: Color,
    val highlightInk: Color,
    val rule: Color,
    val muted: Color,
)

private val LightLogi = LogiColors(
    auto = Color(0xFFF59E0B), highlight = Color(0xFFFDE68A), highlightInk = Color(0xFF1B2433),
    rule = Color(0xFFDFE4EC), muted = Color(0xFF5D6879),
)
private val DarkLogi = LogiColors(
    auto = Color(0xFFFB923C), highlight = Color(0xFF5C4A12), highlightInk = Color(0xFFFFF4CC),
    rule = Color(0xFF273142), muted = Color(0xFF9AA5B6),
)

private val Light = lightColorScheme(
    primary = Color(0xFF28477A), onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6F7), onPrimaryContainer = Color(0xFF14284A),
    secondaryContainer = Color(0xFFDCE6F7), onSecondaryContainer = Color(0xFF14284A),
    tertiary = Color(0xFFF59E0B),
    background = Color(0xFFF3F5F8), onBackground = Color(0xFF1B2433),
    surface = Color(0xFFF3F5F8), onSurface = Color(0xFF1B2433),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFEDF0F5), surfaceContainerHigh = Color(0xFFE6EAF1),
    onSurfaceVariant = Color(0xFF5D6879), outline = Color(0xFFB8C0CC), outlineVariant = Color(0xFFDFE4EC),
    error = Color(0xFFB42318),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF8FB0E6), onPrimary = Color(0xFF0F141D),
    primaryContainer = Color(0xFF233A60), onPrimaryContainer = Color(0xFFDCE6F7),
    secondaryContainer = Color(0xFF233A60), onSecondaryContainer = Color(0xFFDCE6F7),
    tertiary = Color(0xFFFB923C),
    background = Color(0xFF0F141D), onBackground = Color(0xFFE6EAF1),
    surface = Color(0xFF0F141D), onSurface = Color(0xFFE6EAF1),
    surfaceContainerLowest = Color(0xFF171E2A), surfaceContainerLow = Color(0xFF171E2A),
    surfaceContainer = Color(0xFF1C2431), surfaceContainerHigh = Color(0xFF222B3A),
    onSurfaceVariant = Color(0xFF9AA5B6), outline = Color(0xFF3A4558), outlineVariant = Color(0xFF273142),
    error = Color(0xFFF28B82),
)

val Serif = FontFamily.Serif
val Mono = FontFamily.Monospace

private val AppTypography = Typography().let { t ->
    t.copy(
        headlineSmall = t.headlineSmall.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold),
        headlineMedium = t.headlineMedium.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold),
        headlineLarge = t.headlineLarge.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold),
        displaySmall = t.displaySmall.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold),
    )
}

/** Small uppercase mono caption, used for day headers and metadata. */
val MetaStyle = TextStyle(fontFamily = Mono, fontSize = 11.sp, letterSpacing = 0.8.sp)

val LocalLogiColors = staticCompositionLocalOf { LightLogi }

/** Light, dark, or follow the phone (the default). */
enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun LogiBookTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = mode.isDark()
    CompositionLocalProvider(LocalLogiColors provides if (dark) DarkLogi else LightLogi) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, typography = AppTypography, content = content)
    }
}
