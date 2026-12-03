package com.oneplusdesk.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val OnePlusRed = Color(0xFFEB0028)
val OnePlusRedSoft = Color(0x33EB0028)
val DeskBackground = Color(0xFF0A0A0E)
val DeskSurface = Color(0xFF14151C)
val DeskSurfaceElevated = Color(0xFF1C1E27)
val DeskGlassSurface = Color(0xDD12131A)
val DeskGlassSurfaceLight = Color(0xCC1C1E28)
val DeskTaskbarSurface = Color(0xE60D0E14)
val DeskBorderSubtle = Color(0x26FFFFFF)
val DeskBorderHighlight = Color(0x44FFFFFF)
val DeskTextPrimary = Color(0xFFF5F6FA)
val DeskTextSecondary = Color(0xFFA0A5B5)
val DeskSuccessGreen = Color(0xFF22C55E)
val DeskWarningAmber = Color(0xFFF59E0B)

private val OnePlusDarkColorScheme = darkColorScheme(
    primary = OnePlusRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4A0712),
    onPrimaryContainer = Color(0xFFFFD9DE),
    secondary = Color(0xFF2B2E3B),
    onSecondary = DeskTextPrimary,
    background = DeskBackground,
    onBackground = DeskTextPrimary,
    surface = DeskSurface,
    onSurface = DeskTextPrimary,
    surfaceVariant = DeskSurfaceElevated,
    onSurfaceVariant = DeskTextSecondary,
    outline = Color(0xFF323646),
    error = Color(0xFFFF5252),
    onError = Color.White
)

private val DeskTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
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

@Composable
fun OnePlusDeskTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OnePlusDarkColorScheme,
        typography = DeskTypography,
        content = content
    )
}
