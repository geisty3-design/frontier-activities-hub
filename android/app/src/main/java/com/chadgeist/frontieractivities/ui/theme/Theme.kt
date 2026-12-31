package com.chadgeist.frontieractivities.ui.theme

import android.os.Build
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

// Hawk Mountain Ridge Slate-Teal & Warm Copper-Gold Expressive Palette
val Ridge950 = Color(0xFF071317)
val Ridge900 = Color(0xFF0D2128)
val Ridge800 = Color(0xFF14343E)
val Ridge700 = Color(0xFF1D4A57)

val Copper500 = Color(0xFFE8951C)
val Copper400 = Color(0xFFFBBF24)
val Copper100 = Color(0xFFFEF3C7)

val EmeraldAccent = Color(0xFF6EE7B7)
val AmberWarn = Color(0xFFFBBF24)
val CoralUrgent = Color(0xFFFCA5A5)

private val RidgeDarkColors = darkColorScheme(
    primary = Copper400,
    onPrimary = Ridge950,
    primaryContainer = Ridge700,
    onPrimaryContainer = Color(0xFFD9F3F8),
    secondary = EmeraldAccent,
    onSecondary = Ridge950,
    secondaryContainer = Color(0xFF17383E),
    onSecondaryContainer = Color(0xFFD1FAE5),
    background = Color(0xFF081418),
    onBackground = Color(0xFFEDF6F8),
    surface = Color(0xFF081418),
    onSurface = Color(0xFFEDF6F8),
    surfaceVariant = Color(0xFF193139),
    onSurfaceVariant = Color(0xFF9AB6BF),
    surfaceContainerLowest = Color(0xFF040B0E),
    surfaceContainerLow = Color(0xFF0F2026),
    surfaceContainer = Color(0xFF152B33),
    surfaceContainerHigh = Color(0xFF1C3741),
    surfaceContainerHighest = Color(0xFF244551),
    outline = Color(0xFF294D5A),
    outlineVariant = Color(0xFF294D5A).copy(alpha = 0.55f),
)

// Zero-blue-light Campfire / Evening Field Night-Vision scheme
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

// Crisp Outdoor Daylight Trail scheme for sunny parking lots & camp fields
private val DaylightTrailColors = lightColorScheme(
    primary = Ridge800,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EFF5),
    onPrimaryContainer = Ridge950,
    secondary = Color(0xFFB4690E),
    onSecondary = Color.White,
    secondaryContainer = Copper100,
    onSecondaryContainer = Ridge950,
    background = Color(0xFFF2F6F8),
    onBackground = Color(0xFF0D1D22),
    surface = Color(0xFFF2F6F8),
    onSurface = Color(0xFF0D1D22),
    surfaceVariant = Color(0xFFDCE7EC),
    onSurfaceVariant = Color(0xFF455E67),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFE7EFF3),
    surfaceContainerHigh = Color(0xFFDCE7EC),
    surfaceContainerHighest = Color(0xFFCEDDE4),
    outline = Color(0xFFBDD0D8),
    outlineVariant = Color(0xFFBDD0D8).copy(alpha = 0.55f),
)

private val ActivitiesTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.7).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 25.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 15.5.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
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
        fontSize = 13.5.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.5.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.25.sp,
    ),
)

private val ActivitiesShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

// True Red-Light Night-Vision Camporee scheme (zero-blue/zero-green #000000 OLED black + crimson red)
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

// Direct-Sunlight Max-Contrast Outdoor scheme (pure #FFFFFF + jet #000000 ink for July Day Camp fields)
private val SunlightMaxContrastColors = lightColorScheme(
    primary = Color(0xFF061A2E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE082),
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFF9A3412),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFEDD5),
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

val LocalWinterGloveMode = androidx.compose.runtime.compositionLocalOf { false }

@Composable
fun FrontierActivitiesTheme(
    themeMode: String = "ridge",
    dynamicColor: Boolean = false,
    winterGloveMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val isLight = themeMode == "daylight" || themeMode == "sunlight"
    val colorScheme = when {
        themeMode == "rednight" -> RedNightVisionColors
        themeMode == "sunlight" -> SunlightMaxContrastColors
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isLight) dynamicLightColorScheme(context) else dynamicDarkColorScheme(context)
        }
        themeMode == "campfire" -> CampfireNightColors
        themeMode == "daylight" -> DaylightTrailColors
        else -> RidgeDarkColors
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

