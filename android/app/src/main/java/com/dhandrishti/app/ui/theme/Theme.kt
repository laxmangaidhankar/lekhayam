package com.dhandrishti.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Calm monochrome look: off-white page, white outlined cards, black accents, serif headings.
// Colour is kept only for money meaning (green = received, red = udhaar) and the camera boxes.
val Ink = Color(0xFF111111)
val Paper = Color(0xFFFFFFFF)
val Canvas = Color(0xFFF4F4F2)
val Muted = Color(0xFF8A8A86)
val Hairline = Color(0xFFDCDCD8)
val Saffron = Color(0xFFB34700)
val Leaf = Color(0xFF1E7B3C)
val Alarm = Color(0xFFB3261E)
val Amber = Color(0xFF8A5A00)
val Sky = Color(0xFF0B4F8A)

private val Colors = lightColorScheme(
    primary = Ink, onPrimary = Paper,
    primaryContainer = Color(0xFFE9E9E6), onPrimaryContainer = Ink,
    secondary = Ink, onSecondary = Paper,
    secondaryContainer = Color(0xFFE9E9E6), onSecondaryContainer = Ink,
    tertiary = Sky, onTertiary = Paper,
    error = Alarm, onError = Paper,
    background = Canvas, onBackground = Ink,
    surface = Canvas, onSurface = Ink,
    surfaceVariant = Paper, onSurfaceVariant = Color(0xFF4A4A47),
    surfaceContainer = Paper, surfaceContainerLow = Paper, surfaceContainerHigh = Paper, surfaceContainerHighest = Color(0xFFEDEDEA),
    outline = Ink, outlineVariant = Hairline,
)

private val Serif = FontFamily.Serif

private val Type = Typography(
    displayLarge = TextStyle(fontFamily = Serif, fontSize = 44.sp, fontWeight = FontWeight.Normal, lineHeight = 50.sp),
    displayMedium = TextStyle(fontFamily = Serif, fontSize = 36.sp, fontWeight = FontWeight.Normal, lineHeight = 42.sp),
    headlineLarge = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 38.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = Serif, fontSize = 30.sp, fontWeight = FontWeight.Normal, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp),
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp),
    titleMedium = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp),
    bodyLarge = TextStyle(fontSize = 18.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp),
    bodySmall = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp),
)

@Composable
fun DhanDrishtiTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Colors, typography = Type, content = content)
