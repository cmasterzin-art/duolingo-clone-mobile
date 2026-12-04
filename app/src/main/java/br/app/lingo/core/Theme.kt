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
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.app.lingo.R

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
    val cefrA2Text: Color
)

private val lightSemanticColors = LingoSemanticColors(
    success = Color(0xFF276749),
    onSuccess = Color.White,
    successContainer = Color(0xFFD2EFE2),
    onSuccessContainer = Color(0xFF0E3B31),
    warning = Color(0xFF78511B),
    onWarning = Color.White,
    warningContainer = Color(0xFFFCE8C7),
    onWarningContainer = Color(0xFF472C0B),
    info = Color(0xFF235769),
    onInfo = Color.White,
    infoContainer = Color(0xFFD6EBF2),
    onInfoContainer = Color(0xFF10323E),
    surfaceCard = Color(0xFFFFFCF9),
    surfaceMuted = Color(0xFFF2EAF2),
    notebookBorder = Color(0xFFDDD0DF),
    heroBg = Color(0xFF4A295E),
    heroOnBg = Color(0xFFFFFFFF),
    heroMuted = Color(0xFFEAD9F0),
    heroAccent = Color(0xFFFFD28C),
    heroOnAccent = Color(0xFF432800),
    cefrPreA1 = Color(0xFFEFE5F3),
    cefrPreA1Text = Color(0xFF432752),
    cefrA1 = Color(0xFFD2EFE2),
    cefrA1Text = Color(0xFF0E3B31),
    cefrA2 = Color(0xFFFCE8C7),
    cefrA2Text = Color(0xFF472C0B)
)

private val darkSemanticColors = LingoSemanticColors(
    success = Color(0xFF8CD4B9),
    onSuccess = Color(0xFF08372C),
    successContainer = Color(0xFF1C4839),
    onSuccessContainer = Color(0xFFCDEEE0),
    warning = Color(0xFFEBC084),
    onWarning = Color(0xFF452A08),
    warningContainer = Color(0xFF4D3516),
    onWarningContainer = Color(0xFFFCE2BA),
    info = Color(0xFF8FCBDF),
    onInfo = Color(0xFF0E323F),
    infoContainer = Color(0xFF1C404D),
    onInfoContainer = Color(0xFFD0ECF5),
    surfaceCard = Color(0xFF2B2230),
    surfaceMuted = Color(0xFF382D3E),
    notebookBorder = Color(0xFF52435A),
    heroBg = Color(0xFF362146),
    heroOnBg = Color(0xFFFFF9FF),
    heroMuted = Color(0xFFE6D0EC),
    heroAccent = Color(0xFFFFD28C),
    heroOnAccent = Color(0xFF432800),
    cefrPreA1 = Color(0xFF43334C),
    cefrPreA1Text = Color(0xFFF0E1F3),
    cefrA1 = Color(0xFF1C4839),
    cefrA1Text = Color(0xFFCDEEE0),
    cefrA2 = Color(0xFF4D3516),
    cefrA2Text = Color(0xFFFCE2BA)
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
    val sm = 14.dp
    val md = 16.dp
    val lg = 26.dp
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
    primary = Color(0xFF6C3988),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDDAF8),
    onPrimaryContainer = Color(0xFF3C184E),
    secondary = Color(0xFF78511B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE1B6),
    onSecondaryContainer = Color(0xFF432B0F),
    tertiary = Color(0xFF235769),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD6EBF2),
    onTertiaryContainer = Color(0xFF10323E),
    background = Color(0xFFFAF7F3),
    onBackground = Color(0xFF251C2A),
    surface = Color(0xFFFAF7F3),
    onSurface = Color(0xFF251C2A),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFCF9),
    surfaceContainer = Color(0xFFF5EDF5),
    surfaceContainerHigh = Color(0xFFEDE3EF),
    surfaceVariant = Color(0xFFEEE5EF),
    onSurfaceVariant = Color(0xFF5D5263),
    outline = Color(0xFF7D6C82),
    outlineVariant = Color(0xFFD6C8D9),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val nightScheme = darkColorScheme(
    primary = Color(0xFFDFB6F1),
    onPrimary = Color(0xFF3F1C50),
    primaryContainer = Color(0xFF533464),
    onPrimaryContainer = Color(0xFFF3DDFB),
    secondary = Color(0xFFEBC084),
    onSecondary = Color(0xFF452A08),
    secondaryContainer = Color(0xFF5B411E),
    onSecondaryContainer = Color(0xFFFFE2B5),
    tertiary = Color(0xFF8FCBDF),
    onTertiary = Color(0xFF0E323F),
    tertiaryContainer = Color(0xFF1C404D),
    onTertiaryContainer = Color(0xFFD0ECF5),
    background = Color(0xFF1D1722),
    onBackground = Color(0xFFF2E9F4),
    surface = Color(0xFF1D1722),
    onSurface = Color(0xFFF2E9F4),
    surfaceContainerLowest = Color(0xFF18111D),
    surfaceContainerLow = Color(0xFF251D2B),
    surfaceContainer = Color(0xFF2A2030),
    surfaceContainerHigh = Color(0xFF34283B),
    surfaceVariant = Color(0xFF48394F),
    onSurfaceVariant = Color(0xFFD0C1D3),
    outline = Color(0xFFA998AF),
    outlineVariant = Color(0xFF56455E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

@OptIn(ExperimentalTextApi::class)
private val lingoTitleFont = FontFamily(
    Font(
        R.font.nunito_variable,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Bold.weight))
    ),
    Font(
        R.font.nunito_variable,
        weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.ExtraBold.weight))
    )
)

private val lingoTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = lingoTitleFont,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 36.sp,
        letterSpacing = (-0.8).sp,
        lineHeight = 42.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = lingoTitleFont,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 29.sp,
        letterSpacing = (-0.5).sp,
        lineHeight = 34.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = lingoTitleFont,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 29.sp
    ),
    titleLarge = TextStyle(
        fontFamily = lingoTitleFont,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = lingoTitleFont,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = lingoTitleFont,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = lingoTitleFont,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 19.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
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
