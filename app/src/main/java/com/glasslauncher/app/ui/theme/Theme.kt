package com.glasslauncher.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.glasslauncher.app.data.GlassThemePreset

@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val accent: Color,
    val onAccent: Color,
    val sheetBaseTint: Color,
    val cardBaseTint: Color,
    val dialogBaseTint: Color,
    val borderColor: Color,
    val topHighlight: Color,
    val primaryTextOnSheet: Color,
    val secondaryTextOnSheet: Color,
    val primaryTextOnCard: Color,
    val secondaryTextOnCard: Color,
    val wallpaperOverlayText: Color,
    val scrimColor: Color,
    val error: Color,
    val errorContainer: Color
)

val LightMistPalette = GlassPalette(
    isDark = false,
    accent = Color(0xFF163830),
    onAccent = Color(0xFFFFFFFF),
    sheetBaseTint = Color(0xFF2F3130),
    cardBaseTint = Color(0xFFFFFFFF),
    dialogBaseTint = Color(0xFFFAF9F7),
    borderColor = Color(0x73FFFFFF),
    topHighlight = Color(0x59FFFFFF),
    primaryTextOnSheet = Color(0xFFFFFFFF),
    secondaryTextOnSheet = Color(0xD9FFFFFF),
    primaryTextOnCard = Color(0xFF1A1C1B),
    secondaryTextOnCard = Color(0xFF414845),
    wallpaperOverlayText = Color(0xFFFFFFFF),
    scrimColor = Color(0x592F3130),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6)
)

val DarkSmokePalette = GlassPalette(
    isDark = true,
    accent = Color(0xFFAACEC2),
    onAccent = Color(0xFF14362E),
    sheetBaseTint = Color(0xFF121413),
    cardBaseTint = Color(0xFF1E201F),
    dialogBaseTint = Color(0xFF1A1C1B),
    borderColor = Color(0x4DFFFFFF),
    topHighlight = Color(0x38FFFFFF),
    primaryTextOnSheet = Color(0xFFE3E2E1),
    secondaryTextOnSheet = Color(0xFFC1C8C4),
    primaryTextOnCard = Color(0xFFE3E2E1),
    secondaryTextOnCard = Color(0xFFC1C8C4),
    wallpaperOverlayText = Color(0xFFFFFFFF),
    scrimColor = Color(0x800D0F0E),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A)
)

val WarmSandPalette = GlassPalette(
    isDark = false,
    accent = Color(0xFF4A2923),
    onAccent = Color(0xFFFFFFFF),
    sheetBaseTint = Color(0xFF3E3530),
    cardBaseTint = Color(0xFFFAF5EF),
    dialogBaseTint = Color(0xFFFAF5EF),
    borderColor = Color(0x73FFF6EC),
    topHighlight = Color(0x59FFF6EC),
    primaryTextOnSheet = Color(0xFFFFFBF7),
    secondaryTextOnSheet = Color(0xD9FFF5EB),
    primaryTextOnCard = Color(0xFF241B17),
    secondaryTextOnCard = Color(0xFF5D4C45),
    wallpaperOverlayText = Color(0xFFFFFFFF),
    scrimColor = Color(0x593E3530),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6)
)

val MidnightGlassPalette = GlassPalette(
    isDark = true,
    accent = Color(0xFF9BC4FF),
    onAccent = Color(0xFF0A2242),
    sheetBaseTint = Color(0xFF0B1320),
    cardBaseTint = Color(0xFF131D2E),
    dialogBaseTint = Color(0xFF101928),
    borderColor = Color(0x4D9BC4FF),
    topHighlight = Color(0x40FFFFFF),
    primaryTextOnSheet = Color(0xFFEAF1FC),
    secondaryTextOnSheet = Color(0xFFB5C5DC),
    primaryTextOnCard = Color(0xFFEAF1FC),
    secondaryTextOnCard = Color(0xFFB5C5DC),
    wallpaperOverlayText = Color(0xFFFFFFFF),
    scrimColor = Color(0x80060B14),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A)
)

fun GlassThemePreset.toPalette(): GlassPalette = when (this) {
    GlassThemePreset.LIGHT_MIST -> LightMistPalette
    GlassThemePreset.DARK_SMOKE -> DarkSmokePalette
    GlassThemePreset.WARM_SAND -> WarmSandPalette
    GlassThemePreset.MIDNIGHT_GLASS -> MidnightGlassPalette
}

val LocalGlassPalette = staticCompositionLocalOf { LightMistPalette }
val LocalFrostOpacity = staticCompositionLocalOf { 0.25f }
val LocalSurfaceEffect = staticCompositionLocalOf { com.glasslauncher.app.data.SurfaceEffect.GLASSMORPHISM }

private val GlassTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = (-1).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp
    )
)

@Composable
fun GlassLauncherTheme(
    preset: GlassThemePreset,
    frostOpacity: Float,
    surfaceEffect: com.glasslauncher.app.data.SurfaceEffect = com.glasslauncher.app.data.SurfaceEffect.GLASSMORPHISM,
    content: @Composable () -> Unit
) {
    val palette = preset.toPalette()
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            surface = palette.dialogBaseTint,
            onSurface = palette.primaryTextOnCard,
            surfaceVariant = palette.cardBaseTint,
            onSurfaceVariant = palette.secondaryTextOnCard,
            error = palette.error,
            errorContainer = palette.errorContainer
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            surface = palette.dialogBaseTint,
            onSurface = palette.primaryTextOnCard,
            surfaceVariant = palette.cardBaseTint,
            onSurfaceVariant = palette.secondaryTextOnCard,
            error = palette.error,
            errorContainer = palette.errorContainer
        )
    }

    CompositionLocalProvider(
        LocalGlassPalette provides palette,
        LocalFrostOpacity provides frostOpacity,
        LocalSurfaceEffect provides surfaceEffect
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GlassTypography,
            content = content
        )
    }
}
