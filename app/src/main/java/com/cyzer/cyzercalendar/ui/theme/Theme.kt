package com.cyzer.cyzercalendar.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ObsidianColorScheme = darkColorScheme(
    primary            = CyzerColors.Accent,
    onPrimary          = Color.Black,
    primaryContainer   = CyzerColors.SurfaceHighlight,
    onPrimaryContainer = CyzerColors.TextPrimary,
    secondary          = CyzerColors.TextSecondary,
    onSecondary        = Color.Black,
    background         = CyzerColors.Background,
    onBackground       = CyzerColors.TextPrimary,
    surface            = CyzerColors.Surface,
    onSurface          = CyzerColors.TextPrimary,
    surfaceVariant     = CyzerColors.SurfaceHighlight,
    onSurfaceVariant   = CyzerColors.TextSecondary,
    outline            = CyzerColors.Outline,
    outlineVariant     = CyzerColors.SurfaceHighlight,
    tertiary           = CyzerColors.Warning,
    onTertiary         = Color.Black,
    error              = CyzerColors.Danger,
    onError            = Color.Black
)

/** Shared shape language: soft rounded M3 surfaces (suite parity). */
val CyzerCalendarShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small      = RoundedCornerShape(10.dp),
    medium     = RoundedCornerShape(14.dp),
    large      = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val MaterialDefaults = Typography()

/**
 * Cyzer identity v3.0: Inter carries headings, body copy, buttons and labels;
 * JetBrains Mono is reserved for the wordmark, counters, numbers, dates,
 * versions and metadata. Every Material style is mapped so no component falls
 * back to Roboto.
 */
val CalendarTypography = Typography(
    displayLarge = MaterialDefaults.displayLarge.copy(fontFamily = InterFontFamily),
    displayMedium = MaterialDefaults.displayMedium.copy(fontFamily = InterFontFamily),
    displaySmall = MaterialDefaults.displaySmall.copy(fontFamily = InterFontFamily),
    headlineLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
        color = CyzerColors.TextPrimary
    ),
    headlineMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
        color = CyzerColors.TextPrimary
    ),
    headlineSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.1).sp,
        color = CyzerColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        color = CyzerColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        color = CyzerColors.TextPrimary
    ),
    titleSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = CyzerColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = CyzerColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = CyzerColors.TextPrimary
    ),
    bodySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = CyzerColors.TextSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.6.sp,
        color = CyzerColors.TextSecondary
    )
)

@Composable
fun CyzerCalendarTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ObsidianColorScheme,
        typography = CalendarTypography,
        shapes = CyzerCalendarShapes,
        content = content
    )
}
