package com.rommdroid.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.rommdroid.R

object Retro {
    val Night = Color(0xFF0B0C12)
    val Panel = Color(0xFF151724)
    val PanelHi = Color(0xFF1E2133)
    val Line = Color(0xFF2C3048)
    val Ink = Color(0xFFECEAF6)
    val InkDim = Color(0xFF9A98B3)
    val Violet = Color(0xFF8C6CFF)
    val Pink = Color(0xFFFF5C8A)
    val Mint = Color(0xFF3EE6C1)
    val Amber = Color(0xFFFFC145)
    val DmgGreen = Color(0xFF8BAC0F)
    val DmgDark = Color(0xFF0F380F)
}

val PixelFont = FontFamily(Font(R.font.press_start_2p))
val LabelFont = FontFamily(Font(R.font.silkscreen))

private val scheme = darkColorScheme(
    primary = Retro.Violet,
    onPrimary = Color.White,
    secondary = Retro.Pink,
    onSecondary = Color.White,
    tertiary = Retro.Mint,
    onTertiary = Retro.Night,
    background = Retro.Night,
    onBackground = Retro.Ink,
    surface = Retro.Panel,
    onSurface = Retro.Ink,
    surfaceVariant = Retro.PanelHi,
    onSurfaceVariant = Retro.InkDim,
    surfaceContainer = Retro.Panel,
    surfaceContainerHigh = Retro.PanelHi,
    surfaceContainerHighest = Color(0xFF262A40),
    outline = Retro.Line,
    error = Color(0xFFFF6B6B),
)

private val base = Typography()
private val typography = Typography(
    displaySmall = TextStyle(fontFamily = PixelFont, fontSize = 22.sp, lineHeight = 30.sp),
    headlineSmall = TextStyle(fontFamily = PixelFont, fontSize = 16.sp, lineHeight = 24.sp),
    titleLarge = TextStyle(fontFamily = PixelFont, fontSize = 14.sp, lineHeight = 22.sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = TextStyle(fontFamily = LabelFont, fontSize = 14.sp, letterSpacing = 0.5.sp),
    labelMedium = TextStyle(fontFamily = LabelFont, fontSize = 12.sp, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontFamily = LabelFont, fontSize = 10.sp, letterSpacing = 0.5.sp),
    bodyLarge = base.bodyLarge,
    bodyMedium = base.bodyMedium,
    bodySmall = base.bodySmall,
)

@Composable
fun RomMDroidTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
