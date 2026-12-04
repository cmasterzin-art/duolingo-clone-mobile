package br.app.lingo.core

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val day = lightColorScheme(
    primary=Color(0xff165e51), onPrimary=Color.White,
    primaryContainer=Color(0xffc6ecdc), onPrimaryContainer=Color(0xff103f33),
    secondary=Color(0xff80531e), secondaryContainer=Color(0xffffe1b6),
    onSecondaryContainer=Color(0xff432b0f), background=Color(0xfffafaf4),
    surface=Color(0xfffafaf4), surfaceContainer=Color(0xffefefe8),
    surfaceVariant=Color(0xffe5e9e0), onSurface=Color(0xff1a251f),
    onSurfaceVariant=Color(0xff424e46), outlineVariant=Color(0xffbfc9bd)
)
private val night = darkColorScheme(
    primary=Color(0xff9bd5be), onPrimary=Color(0xff08372c),
    primaryContainer=Color(0xff235343), onPrimaryContainer=Color(0xffc6ecdc),
    secondary=Color(0xffebc084), secondaryContainer=Color(0xff5b411e),
    onSecondaryContainer=Color(0xffffe2b5), background=Color(0xff101813),
    surface=Color(0xff101813), surfaceContainer=Color(0xff1e2822),
    surfaceVariant=Color(0xff344037), onSurface=Color(0xffe4ebe3),
    onSurfaceVariant=Color(0xffbecabe), outlineVariant=Color(0xff48574d)
)
private val type = Typography(
    headlineLarge=TextStyle(fontFamily=FontFamily.Serif,fontSize=38.sp,lineHeight=43.sp),
    headlineMedium=TextStyle(fontFamily=FontFamily.Serif,fontSize=30.sp,lineHeight=36.sp),
    titleLarge=TextStyle(fontWeight=FontWeight.SemiBold,fontSize=21.sp,lineHeight=27.sp),
    labelLarge=TextStyle(fontWeight=FontWeight.SemiBold,fontSize=14.sp,lineHeight=20.sp)
)
@Composable
fun LingoTheme(preference: String, content: @Composable () -> Unit) {
    val dark = when(preference) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme=if(dark) night else day, typography=type, content=content)
}
