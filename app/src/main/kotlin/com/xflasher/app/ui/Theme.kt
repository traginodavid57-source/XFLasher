package com.xflasher.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// XFLasher MUI X-inspired console palette: neutral graphite layers, crisp
// hairlines, one muted blue accent, and minimal semantic tones.
val GraphiteBg = Color(0xFF0A0E13)
val GraphiteSurface = Color(0xFF10161E)
val GraphiteElevated = Color(0xFF161F2A)
val GraphiteLine = Color(0xFF222C38)
val TextPrimary = Color(0xFFE7EEF6)
val TextSecondary = Color(0xFF9CAABC)
val TextMuted = Color(0xFF6F7D8F)
val AccentBlue = Color(0xFF5E97D8)
val AccentBlueDim = Color(0xFF1B3149)
// Minimal palette: neutral graphite, one blue accent, and a single muted error tone.
val StatusOk = AccentBlue
val StatusWarn = Color(0xFFAAB4C0)
val StatusDanger = Color(0xFFD08C8C)
val StatusInfo = AccentBlue

val LightBg = Color(0xFFF5F7FA)
val LightSurface = Color(0xFFFFFFFF)
val LightElevated = Color(0xFFEDF1F6)
val LightLine = Color(0xFFD5DCE5)
val LightText = Color(0xFF141B24)
val LightSecondary = Color(0xFF526173)

private val DarkColors = darkColorScheme(
    primary = AccentBlue,
    onPrimary = Color(0xFF041326),
    primaryContainer = AccentBlueDim,
    onPrimaryContainer = Color(0xFFD8E8FF),
    secondary = Color(0xFFA9B8CA),
    onSecondary = Color(0xFF0B1520),
    secondaryContainer = Color(0xFF202C3A),
    onSecondaryContainer = Color(0xFFDCE5EF),
    tertiary = AccentBlue,
    onTertiary = Color(0xFF041326),
    background = GraphiteBg,
    onBackground = TextPrimary,
    surface = GraphiteSurface,
    onSurface = TextPrimary,
    surfaceVariant = GraphiteElevated,
    onSurfaceVariant = TextSecondary,
    outline = Color(0xFF344152),
    outlineVariant = GraphiteLine,
    error = StatusDanger,
    onError = Color(0xFF2A0606),
    errorContainer = Color(0xFF3B1717),
    onErrorContainer = Color(0xFFFFDAD6),
    surfaceContainerLowest = Color(0xFF080C11),
    surfaceContainerLow = Color(0xFF0D131A),
    surfaceContainer = GraphiteSurface,
    surfaceContainerHigh = GraphiteElevated,
    surfaceContainerHighest = Color(0xFF1B2633)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2F6FB8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E7FF),
    onPrimaryContainer = Color(0xFF0A264B),
    secondary = Color(0xFF4F5F72),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDFE6EF),
    onSecondaryContainer = LightText,
    tertiary = Color(0xFF2F6FB8),
    onTertiary = Color.White,
    background = LightBg,
    onBackground = LightText,
    surface = LightSurface,
    onSurface = LightText,
    surfaceVariant = LightElevated,
    onSurfaceVariant = LightSecondary,
    outline = Color(0xFFAAB6C5),
    outlineVariant = LightLine,
    error = Color(0xFFA65353),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightElevated,
    surfaceContainerHighest = Color(0xFFE1E7EF)
)

private val XFTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

private val XFShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

@Composable
fun XFLasherTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    // XFLasher is a root/flashing utility often used in dark recovery environments.
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = XFTypography,
        shapes = XFShapes,
        content = content
    )
}
