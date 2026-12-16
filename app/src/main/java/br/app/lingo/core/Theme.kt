package br.app.lingo.core

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Lingo 1.3.2 palette: flat, saturated "playground" colors with a darker lip under every
 * pressable surface. Decorative fills (path nodes, rings, bars) use the bright brand tones;
 * text always sits on tones checked for contrast.
 */
@Immutable
data class LingoSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val onInfo: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val surfaceCard: Color,
    val surfaceMuted: Color,
    val notebookBorder: Color,
    val heroBg: Color,
    val heroOnBg: Color,
    val heroMuted: Color,
    val heroAccent: Color,
    val heroOnAccent: Color,
    val cefrPreA1: Color,
    val cefrPreA1Text: Color,
    val cefrA1: Color,
    val cefrA1Text: Color,
    val cefrA2: Color,
    val cefrA2Text: Color,
    // 1.3.2 playful tokens
    /** Bright brand green for decorative fills (nodes, bars, rings). */
    val grass: Color,
    /** Pressable green with white or dark label, depending on the theme. */
    val action: Color,
    val onAction: Color,
    /** Selection blue. */
    val sky: Color,
    val skyContainer: Color,
    val onSkyContainer: Color,
    /** XP gold and streak flame. */
    val gold: Color,
    val goldInk: Color,
    val flame: Color,
    val flameInactive: Color,
    /** Wrong answers. */
    val coral: Color,
    val onCoral: Color,
    /** Answer sheet backgrounds and titles. */
    val correctSheet: Color,
    val correctInk: Color,
    val wrongSheet: Color,
    val wrongInk: Color,
    /** Neutral 3D surfaces: border and lip. */
    val tileBorder: Color,
    val track: Color,
    /** Unit banners rotate through these, each paired with a white label. */
    val unitColors: List<Color>
)

private val lightSemanticColors = LingoSemanticColors(
    success = Color(0xFF2E7D0F),
    onSuccess = Color.White,
    successContainer = Color(0xFFE3F8D2),
    onSuccessContainer = Color(0xFF1F5508),
    warning = Color(0xFF9A5B00),
    onWarning = Color.White,
    warningContainer = Color(0xFFFFF0C9),
    onWarningContainer = Color(0xFF5C3700),
    info = Color(0xFF0F74AA),
    onInfo = Color.White,
    infoContainer = Color(0xFFDDF3FF),
    onInfoContainer = Color(0xFF0B4F75),
    surfaceCard = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFF4F7F8),
    notebookBorder = Color(0xFFE2E7EA),
    heroBg = Color(0xFF2F7D0C),
    heroOnBg = Color.White,
    heroMuted = Color(0xFFE6F9D6),
    heroAccent = Color.White,
    heroOnAccent = Color(0xFF2E7D0F),
    cefrPreA1 = Color(0xFFF1E6FF),
    cefrPreA1Text = Color(0xFF5B2A93),
    cefrA1 = Color(0xFFE3F8D2),
    cefrA1Text = Color(0xFF1F5508),
    cefrA2 = Color(0xFFFFF0C9),
    cefrA2Text = Color(0xFF5C3700),
    grass = Color(0xFF58C21A),
    action = Color(0xFF2F7D0C),
    onAction = Color.White,
    sky = Color(0xFF1B9DE0),
    skyContainer = Color(0xFFDDF3FF),
    onSkyContainer = Color(0xFF0B5E8C),
    gold = Color(0xFFFFB800),
    goldInk = Color(0xFF9E6C00),
    flame = Color(0xFFFF8A00),
    flameInactive = Color(0xFFD5DCE0),
    coral = Color(0xFFE94848),
    onCoral = Color.White,
    correctSheet = Color(0xFFDDF7C8),
    correctInk = Color(0xFF2B7A0B),
    wrongSheet = Color(0xFFFFE0E0),
    wrongInk = Color(0xFFC0272D),
    tileBorder = Color(0xFFE2E7EA),
    track = Color(0xFFE8ECEE),
    unitColors = listOf(
        Color(0xFF3FA00C),
        Color(0xFF8A4FCF),
        Color(0xFF1C86C4),
        Color(0xFFD9467A),
        Color(0xFFCC7300)
    )
)

private val darkSemanticColors = LingoSemanticColors(
    success = Color(0xFF8BDB55),
    onSuccess = Color(0xFF0E2A04),
    successContainer = Color(0xFF203A14),
    onSuccessContainer = Color(0xFFCFF5B4),
    warning = Color(0xFFFFC94D),
    onWarning = Color(0xFF3B2600),
    warningContainer = Color(0xFF3F3214),
    onWarningContainer = Color(0xFFFFE6A8),
    info = Color(0xFF6CC6F5),
    onInfo = Color(0xFF032A40),
    infoContainer = Color(0xFF15384B),
    onInfoContainer = Color(0xFFCDEBFB),
    surfaceCard = Color(0xFF16242B),
    surfaceMuted = Color(0xFF1C2D35),
    notebookBorder = Color(0xFF2F424B),
    heroBg = Color(0xFF2F7D0B),
    heroOnBg = Color.White,
    heroMuted = Color(0xFFD7F5BF),
    heroAccent = Color(0xFFF1FBEA),
    heroOnAccent = Color(0xFF225E07),
    cefrPreA1 = Color(0xFF34274A),
    cefrPreA1Text = Color(0xFFE7D6FF),
    cefrA1 = Color(0xFF203A14),
    cefrA1Text = Color(0xFFCFF5B4),
    cefrA2 = Color(0xFF3F3214),
    cefrA2Text = Color(0xFFFFE6A8),
    grass = Color(0xFF7BD13E),
    action = Color(0xFF7BCB45),
    onAction = Color(0xFF0E2A04),
    sky = Color(0xFF3FB4F0),
    skyContainer = Color(0xFF15384B),
    onSkyContainer = Color(0xFFBFE6FB),
    gold = Color(0xFFFFC52E),
    goldInk = Color(0xFFFFC52E),
    flame = Color(0xFFFF9A1F),
    flameInactive = Color(0xFF3C5059),
    coral = Color(0xFFFF6B6B),
    onCoral = Color(0xFF3A0607),
    correctSheet = Color(0xFF1E3313),
    correctInk = Color(0xFF9BE36A),
    wrongSheet = Color(0xFF3D1C1F),
    wrongInk = Color(0xFFFF8A8A),
    tileBorder = Color(0xFF2F424B),
    track = Color(0xFF2A3B43),
    unitColors = listOf(
        Color(0xFF3E8F12),
        Color(0xFF7B47BD),
        Color(0xFF1B78AE),
        Color(0xFFC03E6C),
        Color(0xFFB36600)
    )
)

private val LocalLingoSemanticColors = staticCompositionLocalOf { lightSemanticColors }

object LingoSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
}

object LingoRadius {
    val sm = 12.dp
    val md = 16.dp
    val lg = 22.dp
    val pill = 999.dp
}

object LingoTokens {
    val colors: LingoSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalLingoSemanticColors.current

    val spacing = LingoSpacing
    val radius = LingoRadius
    val minTouchTarget = 48.dp
    val controlDepth = 4.dp
    val iconSize = 24.dp
}

private val dayScheme = lightColorScheme(
    primary = Color(0xFF2E7D0F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3F8D2),
    onPrimaryContainer = Color(0xFF1F5508),
    secondary = Color(0xFF0F74AA),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDF3FF),
    onSecondaryContainer = Color(0xFF0B4F75),
    tertiary = Color(0xFF7A3FC0),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF1E6FF),
    onTertiaryContainer = Color(0xFF3F1A70),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF26343B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF26343B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F9FA),
    surfaceContainer = Color(0xFFF1F4F6),
    surfaceContainerHigh = Color(0xFFE8ECEE),
    surfaceContainerHighest = Color(0xFFE1E6E9),
    surfaceVariant = Color(0xFFEDF1F3),
    onSurfaceVariant = Color(0xFF586971),
    outline = Color(0xFF74838A),
    outlineVariant = Color(0xFFE2E7EA),
    error = Color(0xFFC0272D),
    onError = Color.White,
    errorContainer = Color(0xFFFFE0E0),
    onErrorContainer = Color(0xFF7A0E12)
)

private val nightScheme = darkColorScheme(
    primary = Color(0xFF8BDB55),
    onPrimary = Color(0xFF0E2A04),
    primaryContainer = Color(0xFF203A14),
    onPrimaryContainer = Color(0xFFCFF5B4),
    secondary = Color(0xFF6CC6F5),
    onSecondary = Color(0xFF032A40),
    secondaryContainer = Color(0xFF15384B),
    onSecondaryContainer = Color(0xFFCDEBFB),
    tertiary = Color(0xFFCDA8FF),
    onTertiary = Color(0xFF2E0F57),
    tertiaryContainer = Color(0xFF34274A),
    onTertiaryContainer = Color(0xFFE7D6FF),
    background = Color(0xFF111C21),
    onBackground = Color(0xFFEEF4F7),
    surface = Color(0xFF111C21),
    onSurface = Color(0xFFEEF4F7),
    surfaceContainerLowest = Color(0xFF0D171B),
    surfaceContainerLow = Color(0xFF16242B),
    surfaceContainer = Color(0xFF1A2A31),
    surfaceContainerHigh = Color(0xFF223339),
    surfaceContainerHighest = Color(0xFF2A3B43),
    surfaceVariant = Color(0xFF223339),
    onSurfaceVariant = Color(0xFFA2B3BB),
    outline = Color(0xFF6C7F88),
    outlineVariant = Color(0xFF2F424B),
    error = Color(0xFFFF8A8A),
    onError = Color(0xFF3A0607),
    errorContainer = Color(0xFF5C1A1E),
    onErrorContainer = Color(0xFFFFDADA)
)

private val lingoTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 34.sp,
        letterSpacing = (-0.6).sp,
        lineHeight = 40.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 30.sp,
        letterSpacing = (-0.6).sp,
        lineHeight = 36.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 25.sp,
        letterSpacing = (-0.3).sp,
        lineHeight = 31.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 21.sp,
        lineHeight = 27.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 17.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

private val lingoShapes = Shapes(
    small = RoundedCornerShape(LingoRadius.sm),
    medium = RoundedCornerShape(LingoRadius.md),
    large = RoundedCornerShape(LingoRadius.lg),
    extraLarge = RoundedCornerShape(LingoRadius.lg)
)

@Composable
fun LingoTheme(preference: String, content: @Composable () -> Unit) {
    val dark = when (preference) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val semantic = if (dark) darkSemanticColors else lightSemanticColors
    CompositionLocalProvider(LocalLingoSemanticColors provides semantic) {
        MaterialTheme(
            colorScheme = if (dark) nightScheme else dayScheme,
            typography = lingoTypography,
            shapes = lingoShapes,
            content = content
        )
    }
}
