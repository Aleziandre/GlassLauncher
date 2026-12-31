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
import com.glasslauncher.app.data.FontStyleOption
import com.glasslauncher.app.data.GlassThemePreset
import com.glasslauncher.app.data.SurfaceEffect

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
    val iconTint: Color,
    val iconBadgeBg: Color,
    val iconBadgeFg: Color,
    val scrimColor: Color,
    val error: Color,
    val errorContainer: Color
)

/** Image 1 signature: Minimal Black & White Obsidian Monochrome */
val ObsidianMonoPalette = GlassPalette(
    isDark = true,
    accent = Color(0xFFFFFFFF),
    onAccent = Color(0xFF0E0E0E),
    sheetBaseTint = Color(0xFF141414),
    cardBaseTint = Color(0xFF1C1C1C),
    dialogBaseTint = Color(0xFF151515),
    borderColor = Color(0x2EFFFFFF),
    topHighlight = Color(0x24FFFFFF),
    primaryTextOnSheet = Color(0xFFF5F5F5),
    secondaryTextOnSheet = Color(0xFF9E9E9E),
    primaryTextOnCard = Color(0xFFF5F5F5),
    secondaryTextOnCard = Color(0xFFA8A8A8),
    wallpaperOverlayText = Color(0xFFF5F5F5),
    iconTint = Color(0xFFF5F5F5),
    iconBadgeBg = Color(0xFFFFFFFF),
    iconBadgeFg = Color(0xFF111111),
    scrimColor = Color(0xB3000000),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A)
)

/** Image 2 signature: Botanical Blush Ivory & Dark Espresso Ink */
val SakuraInkPalette = GlassPalette(
    isDark = false,
    accent = Color(0xFF3A1E1A),
    onAccent = Color(0xFFFFF5F2),
    sheetBaseTint = Color(0xFFF8E6E1),
    cardBaseTint = Color(0xFFFFF4F0),
    dialogBaseTint = Color(0xFFFFF7F4),
    borderColor = Color(0x383A1E1A),
    topHighlight = Color(0x66FFFFFF),
    primaryTextOnSheet = Color(0xFF2B1714),
    secondaryTextOnSheet = Color(0xFF6B4E49),
    primaryTextOnCard = Color(0xFF2B1714),
    secondaryTextOnCard = Color(0xFF6B4E49),
    wallpaperOverlayText = Color(0xFF2B1714),
    iconTint = Color(0xFF2B1714),
    iconBadgeBg = Color(0xFF3A1E1A),
    iconBadgeFg = Color(0xFFFFF3EF),
    scrimColor = Color(0x662B1714),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6)
)

/** Image 3 signature: Twilight Sunset Dusk & Peach Pill Badges */
val SunsetStreetPalette = GlassPalette(
    isDark = true,
    accent = Color(0xFFF1C0B0),
    onAccent = Color(0xFF291814),
    sheetBaseTint = Color(0xFF1B2330),
    cardBaseTint = Color(0xFF222A38),
    dialogBaseTint = Color(0xFF1C222E),
    borderColor = Color(0x47F1C0B0),
    topHighlight = Color(0x30F1C0B0),
    primaryTextOnSheet = Color(0xFFFFF7F2),
    secondaryTextOnSheet = Color(0xFFD9C3BA),
    primaryTextOnCard = Color(0xFFFFF7F2),
    secondaryTextOnCard = Color(0xFFD4C1B8),
    wallpaperOverlayText = Color(0xFFF5C9BA),
    iconTint = Color(0xFFF5C9BA),
    iconBadgeBg = Color(0xFFF1C0B0),
    iconBadgeFg = Color(0xFF251612),
    scrimColor = Color(0x9912161E),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A)
)

/** Peeked on Image 3 left: Deep Cobalt Electric Indigo Wave */
val CobaltWavePalette = GlassPalette(
    isDark = true,
    accent = Color(0xFFAEC6FF),
    onAccent = Color(0xFF0A1D4D),
    sheetBaseTint = Color(0xFF0C1538),
    cardBaseTint = Color(0xFF13204F),
    dialogBaseTint = Color(0xFF101A40),
    borderColor = Color(0x4DAEC6FF),
    topHighlight = Color(0x38AEC6FF),
    primaryTextOnSheet = Color(0xFFF0F4FF),
    secondaryTextOnSheet = Color(0xFFB3C4EB),
    primaryTextOnCard = Color(0xFFF0F4FF),
    secondaryTextOnCard = Color(0xFFB3C4EB),
    wallpaperOverlayText = Color(0xFFF4F7FF),
    iconTint = Color(0xFFF0F4FF),
    iconBadgeBg = Color(0xFFAEC6FF),
    iconBadgeFg = Color(0xFF0A183D),
    scrimColor = Color(0x99060B24),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A)
)

/** Pure Editorial White & Black Inverted Monochrome */
val PaperMinimalPalette = GlassPalette(
    isDark = false,
    accent = Color(0xFF111111),
    onAccent = Color(0xFFFFFFFF),
    sheetBaseTint = Color(0xFFF4F4F2),
    cardBaseTint = Color(0xFFFFFFFF),
    dialogBaseTint = Color(0xFFFAFAFA),
    borderColor = Color(0x26111111),
    topHighlight = Color(0x80FFFFFF),
    primaryTextOnSheet = Color(0xFF111111),
    secondaryTextOnSheet = Color(0xFF5C5C5C),
    primaryTextOnCard = Color(0xFF111111),
    secondaryTextOnCard = Color(0xFF5C5C5C),
    wallpaperOverlayText = Color(0xFF111111),
    iconTint = Color(0xFF111111),
    iconBadgeBg = Color(0xFF111111),
    iconBadgeFg = Color(0xFFFFFFFF),
    scrimColor = Color(0x59111111),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6)
)

/** Transparent Wallpaper Glass */
val WallpaperGlassPalette = GlassPalette(
    isDark = true,
    accent = Color(0xFFFFFFFF),
    onAccent = Color(0xFF141414),
    sheetBaseTint = Color(0xFF181A19),
    cardBaseTint = Color(0xFF222423),
    dialogBaseTint = Color(0xFF1A1C1B),
    borderColor = Color(0x4DFFFFFF),
    topHighlight = Color(0x40FFFFFF),
    primaryTextOnSheet = Color(0xFFFFFFFF),
    secondaryTextOnSheet = Color(0xD9FFFFFF),
    primaryTextOnCard = Color(0xFFFFFFFF),
    secondaryTextOnCard = Color(0xFFC8C8C8),
    wallpaperOverlayText = Color(0xFFFFFFFF),
    iconTint = Color(0xFFFFFFFF),
    iconBadgeBg = Color(0xD9FFFFFF),
    iconBadgeFg = Color(0xFF141414),
    scrimColor = Color(0x80000000),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A)
)

fun GlassThemePreset.toPalette(): GlassPalette = when (this) {
    GlassThemePreset.OBSIDIAN_MONO -> ObsidianMonoPalette
    GlassThemePreset.SAKURA_INK -> SakuraInkPalette
    GlassThemePreset.SUNSET_STREET -> SunsetStreetPalette
    GlassThemePreset.COBALT_WAVE -> CobaltWavePalette
    GlassThemePreset.PAPER_MINIMAL -> PaperMinimalPalette
    GlassThemePreset.WALLPAPER_GLASS -> WallpaperGlassPalette
}

val LocalGlassPalette = staticCompositionLocalOf { ObsidianMonoPalette }
val LocalFrostOpacity = staticCompositionLocalOf { 0.25f }
val LocalSurfaceEffect = staticCompositionLocalOf { SurfaceEffect.GLASSMORPHISM }
val LocalFontStyle = staticCompositionLocalOf { FontStyleOption.GEOMETRIC }

fun FontStyleOption.toTypography(): Typography {
    val family = when (this) {
        FontStyleOption.GEOMETRIC -> FontFamily.SansSerif
        FontStyleOption.THIN_MINIMAL -> FontFamily.SansSerif
        FontStyleOption.MONO_TECH -> FontFamily.Monospace
        FontStyleOption.EDITORIAL_SERIF -> FontFamily.Serif
        FontStyleOption.SOFT_ROUNDED -> FontFamily.SansSerif
        FontStyleOption.BOLD_DISPLAY -> FontFamily.SansSerif
    }

    val bodyWeight = when (this) {
        FontStyleOption.THIN_MINIMAL -> FontWeight.Light
        FontStyleOption.BOLD_DISPLAY -> FontWeight.SemiBold
        FontStyleOption.MONO_TECH -> FontWeight.Normal
        FontStyleOption.EDITORIAL_SERIF -> FontWeight.Normal
        FontStyleOption.SOFT_ROUNDED -> FontWeight.Normal
        FontStyleOption.GEOMETRIC -> FontWeight.Normal
    }

    val titleWeight = when (this) {
        FontStyleOption.THIN_MINIMAL -> FontWeight.Light
        FontStyleOption.BOLD_DISPLAY -> FontWeight.ExtraBold
        FontStyleOption.MONO_TECH -> FontWeight.Medium
        FontStyleOption.EDITORIAL_SERIF -> FontWeight.Medium
        FontStyleOption.SOFT_ROUNDED -> FontWeight.Medium
        FontStyleOption.GEOMETRIC -> FontWeight.Medium
    }

    val bodyTracking = when (this) {
        FontStyleOption.THIN_MINIMAL -> 0.8.sp
        FontStyleOption.MONO_TECH -> 0.3.sp
        FontStyleOption.SOFT_ROUNDED -> 0.4.sp
        FontStyleOption.BOLD_DISPLAY -> (-0.2).sp
        else -> 0.15.sp
    }

    return Typography(
        displayLarge = TextStyle(
            fontFamily = family,
            fontWeight = when (this) {
                FontStyleOption.THIN_MINIMAL -> FontWeight.ExtraLight
                FontStyleOption.BOLD_DISPLAY -> FontWeight.Black
                else -> FontWeight.Light
            },
            fontSize = 44.sp,
            lineHeight = 48.sp,
            letterSpacing = when (this) {
                FontStyleOption.THIN_MINIMAL -> 3.sp
                FontStyleOption.BOLD_DISPLAY -> (-1.5).sp
                else -> (-0.5).sp
            }
        ),
        headlineMedium = TextStyle(
            fontFamily = family,
            fontWeight = titleWeight,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = bodyTracking
        ),
        titleMedium = TextStyle(
            fontFamily = family,
            fontWeight = titleWeight,
            fontSize = 17.sp,
            lineHeight = 22.sp,
            letterSpacing = bodyTracking
        ),
        bodyLarge = TextStyle(
            fontFamily = family,
            fontWeight = bodyWeight,
            fontSize = 15.5.sp,
            lineHeight = 21.sp,
            letterSpacing = bodyTracking
        ),
        bodyMedium = TextStyle(
            fontFamily = family,
            fontWeight = bodyWeight,
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            letterSpacing = bodyTracking
        ),
        labelLarge = TextStyle(
            fontFamily = family,
            fontWeight = titleWeight,
            fontSize = 13.5.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.25.sp
        ),
        labelSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.7.sp
        )
    )
}

@Composable
fun GlassLauncherTheme(
    preset: GlassThemePreset,
    frostOpacity: Float,
    surfaceEffect: SurfaceEffect = SurfaceEffect.GLASSMORPHISM,
    fontStyle: FontStyleOption = FontStyleOption.GEOMETRIC,
    content: @Composable () -> Unit
) {
    val palette = preset.toPalette()
    val typography = fontStyle.toTypography()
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
        LocalSurfaceEffect provides surfaceEffect,
        LocalFontStyle provides fontStyle
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
