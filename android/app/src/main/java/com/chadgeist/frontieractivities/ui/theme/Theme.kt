package com.chadgeist.frontieractivities.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Preserved tokens for specialized Toolbox modules (tuned for clean legibility)
val Ridge950 = Color(0xFF0F172A)
val Ridge900 = Color(0xFF1E293B)
val Ridge800 = Color(0xFF1E3A5F)
val Ridge700 = Color(0xFF2563EB)

val Copper500 = Color(0xFFB45309)
val Copper400 = Color(0xFFD97706)
val Copper100 = Color(0xFFFEF3C7)

val EmeraldAccent = Color(0xFF15803D)
val AmberWarn = Color(0xFFB45309)
val CoralUrgent = Color(0xFFB91C1C)

// Google Pixel Clean Light Scheme (Google Calendar / Tasks / Contacts inspired)
private val PixelCleanLightColors = lightColorScheme(
    primary = Color(0xFF0B57D0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF146C2E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC4EED0),
    onSecondaryContainer = Color(0xFF072711),
    tertiary = Color(0xFF7A4F01),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDEA8),
    onTertiaryContainer = Color(0xFF271900),
    background = Color(0xFFF8FAFD),
    onBackground = Color(0xFF1F1F1F),
    surface = Color(0xFFF8FAFD),
    onSurface = Color(0xFF1F1F1F),
    surfaceVariant = Color(0xFFE1E6EF),
    onSurfaceVariant = Color(0xFF444746),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF0F4F9),
    surfaceContainerHigh = Color(0xFFE9EEF6),
    surfaceContainerHighest = Color(0xFFDDE3EA),
    outline = Color(0xFF747775),
    outlineVariant = Color(0xFFE0E5EC),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

// Google Pixel Clean Dark Scheme (Calm neutral charcoal, never swampy or neon)
private val PixelCleanDarkColors = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF0842A0),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFF6DD58C),
    onSecondary = Color(0xFF0A3818),
    secondaryContainer = Color(0xFF0F5223),
    onSecondaryContainer = Color(0xFFC4EED0),
    tertiary = Color(0xFFFFBA38),
    onTertiary = Color(0xFF412D00),
    tertiaryContainer = Color(0xFF5D4200),
    onTertiaryContainer = Color(0xFFFFDEA8),
    background = Color(0xFF131314),
    onBackground = Color(0xFFE3E3E3),
    surface = Color(0xFF131314),
    onSurface = Color(0xFFE3E3E3),
    surfaceVariant = Color(0xFF444746),
    onSurfaceVariant = Color(0xFFC4C7C5),
    surfaceContainerLowest = Color(0xFF0E0E0F),
    surfaceContainerLow = Color(0xFF1B1B1D),
    surfaceContainer = Color(0xFF1F2022),
    surfaceContainerHigh = Color(0xFF282A2C),
    surfaceContainerHighest = Color(0xFF333538),
    outline = Color(0xFF8E918F),
    outlineVariant = Color(0xFF343638),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

// Optional Field Lighting Modes (kept available in Settings -> Field Appearance)
private val CampfireNightColors = darkColorScheme(
    primary = Color(0xFFF09A3E),
    onPrimary = Color(0xFF160D06),
    primaryContainer = Color(0xFF3E2614),
    onPrimaryContainer = Color(0xFFFCE4C8),
    secondary = Color(0xFFE3AA71),
    onSecondary = Color(0xFF160D06),
    secondaryContainer = Color(0xFF2F2014),
    onSecondaryContainer = Color(0xFFFAE2C4),
    background = Color(0xFF0C0907),
    onBackground = Color(0xFFF7E8D8),
    surface = Color(0xFF0C0907),
    onSurface = Color(0xFFF7E8D8),
    surfaceVariant = Color(0xFF271D16),
    onSurfaceVariant = Color(0xFFBFA58E),
    surfaceContainerLowest = Color(0xFF070504),
    surfaceContainerLow = Color(0xFF16110D),
    surfaceContainer = Color(0xFF1F1712),
    surfaceContainerHigh = Color(0xFF291F18),
    surfaceContainerHighest = Color(0xFF34271E),
    outline = Color(0xFF463325),
    outlineVariant = Color(0xFF463325).copy(alpha = 0.55f),
)

private val RedNightVisionColors = darkColorScheme(
    primary = Color(0xFFFF3B30),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF3A0808),
    onPrimaryContainer = Color(0xFFFFB4AB),
    secondary = Color(0xFFE03126),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF2B0606),
    onSecondaryContainer = Color(0xFFFF9E94),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFF6B61),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFFF6B61),
    surfaceVariant = Color(0xFF1F0505),
    onSurfaceVariant = Color(0xFFD94A42),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0E0202),
    surfaceContainer = Color(0xFF160404),
    surfaceContainerHigh = Color(0xFF210606),
    surfaceContainerHighest = Color(0xFF2C0909),
    outline = Color(0xFF5C1414),
    outlineVariant = Color(0xFF5C1414).copy(alpha = 0.6f),
)

private val SunlightMaxContrastColors = lightColorScheme(
    primary = Color(0xFF061A2E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFF14532D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCFCE7),
    onSecondaryContainer = Color(0xFF000000),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF0F172A),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF8FAFC),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    surfaceContainerHighest = Color(0xFFCBD5E1),
    outline = Color(0xFF000000),
    outlineVariant = Color(0xFF1E293B),
)

// Clean, airy Google Pixel typography — uniform Sans-Serif, calm weights, generous readability
private val ActivitiesTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.15.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.15.sp,
    ),
)

private val ActivitiesShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalWinterGloveMode = androidx.compose.runtime.compositionLocalOf { false }

@Composable
fun FrontierActivitiesTheme(
    themeMode: String = "pixel_system",
    dynamicColor: Boolean = true,
    winterGloveMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        "pixel_light", "daylight", "sunlight" -> false
        "pixel_dark", "ridge", "campfire", "rednight" -> true
        else -> systemDark
    }
    val colorScheme = when {
        themeMode == "rednight" -> RedNightVisionColors
        themeMode == "sunlight" -> SunlightMaxContrastColors
        themeMode == "campfire" -> CampfireNightColors
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> PixelCleanDarkColors
        else -> PixelCleanLightColors
    }
    val baseDensity = androidx.compose.ui.platform.LocalDensity.current
    val effectiveDensity = if (winterGloveMode) {
        androidx.compose.ui.unit.Density(
            density = baseDensity.density * 1.12f,
            fontScale = baseDensity.fontScale * 1.08f,
        )
    } else {
        baseDensity
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalWinterGloveMode provides winterGloveMode,
        androidx.compose.ui.platform.LocalDensity provides effectiveDensity,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ActivitiesTypography,
            shapes = ActivitiesShapes,
            content = content,
        )
    }
}
