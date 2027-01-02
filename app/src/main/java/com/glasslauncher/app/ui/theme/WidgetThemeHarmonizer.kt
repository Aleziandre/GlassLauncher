package com.glasslauncher.app.ui.theme

import android.appwidget.AppWidgetHostView
import android.content.res.Configuration
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.os.Build
import android.util.SparseIntArray
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.glasslauncher.app.data.AppWidgetThemeMode
import com.glasslauncher.app.data.GlassThemePreset
import com.glasslauncher.app.data.HostedWidgetThemeOverride

/**
 * Adapts third-party hosted Android AppWidgets (both Material You / Jetpack Glance widgets
 * and legacy RemoteViews widgets) to match GlassLauncher's active theme palette:
 *
 * 1. Android 12+ (API 31+) native `AppWidgetHostView.setColorResources(SparseIntArray)`
 *    remaps `@android:color/system_accent1..3_*` and `system_neutral1..2_*` directly
 *    to tonal ramps derived from [GlassPalette] (automatically mirroring polarity if the
 *    launcher's light/dark theme differs from Android's system night mode).
 * 2. Alpha-preserving hardware `ColorMatrixColorFilter` duotone harmonizer re-tints hardcoded
 *    non-Material-You widget colors into the active theme's dark/light endpoints without ever
 *    tinting transparent widget corners (`A = 0` remains strictly `0`).
 * 3. Per-widget [HostedWidgetThemeOverride] lets users invert stubborn white legacy widgets
 *    (`INVERT_DARK`) or keep specific photo/media widgets in `ORIGINAL` color.
 */
object WidgetThemeHarmonizer {

    data class AppliedThemeSignature(
        val effectiveEnabled: Boolean,
        val preset: GlassThemePreset,
        val mode: AppWidgetThemeMode,
        val override: HostedWidgetThemeOverride,
        val systemIsNight: Boolean
    )

    fun resolveSignature(
        hostView: AppWidgetHostView,
        globalEnabled: Boolean,
        preset: GlassThemePreset,
        mode: AppWidgetThemeMode,
        override: HostedWidgetThemeOverride
    ): AppliedThemeSignature {
        val effectiveEnabled = when (override) {
            HostedWidgetThemeOverride.ORIGINAL -> false
            HostedWidgetThemeOverride.INVERT_DARK -> true
            HostedWidgetThemeOverride.AUTO -> globalEnabled
        }
        val uiMode = hostView.context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val systemIsNight = uiMode == Configuration.UI_MODE_NIGHT_YES
        return AppliedThemeSignature(
            effectiveEnabled = effectiveEnabled,
            preset = preset,
            mode = mode,
            override = override,
            systemIsNight = systemIsNight
        )
    }

    fun applyToHostView(
        hostView: AppWidgetHostView,
        signature: AppliedThemeSignature,
        previousSignature: AppliedThemeSignature?,
        palette: GlassPalette
    ) {
        if (signature == previousSignature) return

        if (!signature.effectiveEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && previousSignature?.effectiveEnabled == true) {
                runCatching { hostView.resetColorResources() }
            }
            hostView.setLayerType(View.LAYER_TYPE_NONE, null)
            return
        }

        // Layer 1: Native Android 12+ Material You RemoteViews dynamic color resource injection
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val prevColorKey = previousSignature?.let {
                Triple(it.effectiveEnabled, it.preset, it.systemIsNight)
            }
            val nextColorKey = Triple(true, signature.preset, signature.systemIsNight)
            if (prevColorKey != nextColorKey) {
                val mirrorPolarity = signature.systemIsNight != palette.isDark
                val mapping = buildDynamicColorResources(palette, mirrorPolarity)
                runCatching { hostView.setColorResources(mapping) }
            }
        }

        // Layer 2: Alpha-safe hardware ColorMatrix duotone harmonizer for legacy / hardcoded widgets
        val filter = buildHarmonizerColorFilter(
            preset = signature.preset,
            palette = palette,
            mode = signature.mode,
            override = signature.override
        )
        if (filter != null) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = filter
            }
            hostView.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
        } else {
            hostView.setLayerType(View.LAYER_TYPE_NONE, null)
        }
    }

    private fun buildHarmonizerColorFilter(
        preset: GlassThemePreset,
        palette: GlassPalette,
        mode: AppWidgetThemeMode,
        override: HostedWidgetThemeOverride
    ): ColorMatrixColorFilter? {
        if (override == HostedWidgetThemeOverride.ORIGINAL) return null
        if (override == HostedWidgetThemeOverride.AUTO && mode == AppWidgetThemeMode.DYNAMIC_PALETTE_ONLY) {
            return null
        }

        // Define dark (L=0) and light (L=1) theme endpoints
        val darkColor: Color
        val lightColor: Color
        if (palette.isDark) {
            darkColor = lerp(palette.dialogBaseTint, palette.cardBaseTint, 0.5f)
            lightColor = lerp(palette.primaryTextOnCard, palette.accent, 0.34f)
        } else {
            darkColor = lerp(palette.primaryTextOnCard, palette.accent, 0.25f)
            lightColor = palette.cardBaseTint
        }

        val dR = darkColor.red
        val dG = darkColor.green
        val dB = darkColor.blue

        val lR = lightColor.red
        val lG = lightColor.green
        val lB = lightColor.blue

        val sR = lR - dR
        val sG = lG - dG
        val sB = lB - dB

        val lumR = 0.2126f
        val lumG = 0.7152f
        val lumB = 0.0722f

        val invert = override == HostedWidgetThemeOverride.INVERT_DARK
        val duotone = if (!invert) {
            floatArrayOf(
                sR * lumR, sR * lumG, sR * lumB, dR, 0f,
                sG * lumR, sG * lumG, sG * lumB, dG, 0f,
                sB * lumR, sB * lumG, sB * lumB, dB, 0f,
                0f,        0f,        0f,        1f, 0f
            )
        } else {
            // Alpha-safe luminance inversion: L_inv = A - L -> maps white cards to darkColor & black text to lightColor
            floatArrayOf(
                -sR * lumR, -sR * lumG, -sR * lumB, lR, 0f,
                -sG * lumR, -sG * lumG, -sG * lumB, lG, 0f,
                -sB * lumR, -sB * lumG, -sB * lumB, lB, 0f,
                0f,         0f,         0f,         1f, 0f
            )
        }

        val blend = when {
            invert -> 1.0f
            mode == AppWidgetThemeMode.MONO_CHAMELEON -> 1.0f
            preset == GlassThemePreset.OBSIDIAN_MONO || preset == GlassThemePreset.PAPER_MINIMAL -> 0.88f
            else -> 0.74f
        }

        val identity = floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )

        val combined = FloatArray(20) { i ->
            identity[i] * (1f - blend) + duotone[i] * blend
        }
        return ColorMatrixColorFilter(ColorMatrix(combined))
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun buildDynamicColorResources(
        palette: GlassPalette,
        mirrorPolarity: Boolean
    ): SparseIntArray {
        val map = SparseIntArray(65)

        val accentHsl = FloatArray(3)
        ColorUtils.colorToHSL(palette.accent.toArgb(), accentHsl)

        val neutralHsl = FloatArray(3)
        ColorUtils.colorToHSL(palette.cardBaseTint.toArgb(), neutralHsl)

        val isMonochrome = accentHsl[1] < 0.04f && neutralHsl[1] < 0.04f
        val accentHue = accentHsl[0]
        val accentSat = if (isMonochrome) 0f else accentHsl[1].coerceIn(0.18f, 0.78f)
        val accent2Sat = if (isMonochrome) 0f else (accentSat * 0.45f).coerceIn(0.08f, 0.42f)
        val accent3Hue = (accentHue + 24f) % 360f
        val accent3Sat = if (isMonochrome) 0f else (accentSat * 0.55f).coerceIn(0.10f, 0.50f)
        val neutral1Sat = if (isMonochrome) 0f else (neutralHsl[1] * 0.35f).coerceAtMost(0.16f)
        val neutral2Sat = if (isMonochrome) 0f else (neutralHsl[1] * 0.50f).coerceAtMost(0.24f)

        putRamp(map, ACCENT_1_IDS, accentHue, accentSat, mirrorPolarity)
        putRamp(map, ACCENT_2_IDS, accentHue, accent2Sat, mirrorPolarity)
        putRamp(map, ACCENT_3_IDS, accent3Hue, accent3Sat, mirrorPolarity)
        putRamp(map, NEUTRAL_1_IDS, neutralHsl[0], neutral1Sat, mirrorPolarity)
        putRamp(map, NEUTRAL_2_IDS, neutralHsl[0], neutral2Sat, mirrorPolarity)

        return map
    }

    private fun putRamp(
        out: SparseIntArray,
        resIds: IntArray,
        hue: Float,
        saturation: Float,
        mirrorPolarity: Boolean
    ) {
        val hsl = floatArrayOf(hue, saturation, 0.5f)
        for (i in TONE_STOPS.indices) {
            val rawTone = TONE_STOPS[i]
            val effectiveTone = if (mirrorPolarity) 1000 - rawTone else rawTone
            // Tone 0 -> lightness 1.0 (white), Tone 1000 -> lightness 0.0 (black)
            val lightness = (1f - (effectiveTone / 1000f)).coerceIn(0f, 1f)
            hsl[2] = lightness
            out.put(resIds[i], ColorUtils.HSLToColor(hsl))
        }
    }

    private val TONE_STOPS = intArrayOf(0, 10, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000)

    @RequiresApi(Build.VERSION_CODES.S)
    private val ACCENT_1_IDS = intArrayOf(
        android.R.color.system_accent1_0,
        android.R.color.system_accent1_10,
        android.R.color.system_accent1_50,
        android.R.color.system_accent1_100,
        android.R.color.system_accent1_200,
        android.R.color.system_accent1_300,
        android.R.color.system_accent1_400,
        android.R.color.system_accent1_500,
        android.R.color.system_accent1_600,
        android.R.color.system_accent1_700,
        android.R.color.system_accent1_800,
        android.R.color.system_accent1_900,
        android.R.color.system_accent1_1000
    )

    @RequiresApi(Build.VERSION_CODES.S)
    private val ACCENT_2_IDS = intArrayOf(
        android.R.color.system_accent2_0,
        android.R.color.system_accent2_10,
        android.R.color.system_accent2_50,
        android.R.color.system_accent2_100,
        android.R.color.system_accent2_200,
        android.R.color.system_accent2_300,
        android.R.color.system_accent2_400,
        android.R.color.system_accent2_500,
        android.R.color.system_accent2_600,
        android.R.color.system_accent2_700,
        android.R.color.system_accent2_800,
        android.R.color.system_accent2_900,
        android.R.color.system_accent2_1000
    )

    @RequiresApi(Build.VERSION_CODES.S)
    private val ACCENT_3_IDS = intArrayOf(
        android.R.color.system_accent3_0,
        android.R.color.system_accent3_10,
        android.R.color.system_accent3_50,
        android.R.color.system_accent3_100,
        android.R.color.system_accent3_200,
        android.R.color.system_accent3_300,
        android.R.color.system_accent3_400,
        android.R.color.system_accent3_500,
        android.R.color.system_accent3_600,
        android.R.color.system_accent3_700,
        android.R.color.system_accent3_800,
        android.R.color.system_accent3_900,
        android.R.color.system_accent3_1000
    )

    @RequiresApi(Build.VERSION_CODES.S)
    private val NEUTRAL_1_IDS = intArrayOf(
        android.R.color.system_neutral1_0,
        android.R.color.system_neutral1_10,
        android.R.color.system_neutral1_50,
        android.R.color.system_neutral1_100,
        android.R.color.system_neutral1_200,
        android.R.color.system_neutral1_300,
        android.R.color.system_neutral1_400,
        android.R.color.system_neutral1_500,
        android.R.color.system_neutral1_600,
        android.R.color.system_neutral1_700,
        android.R.color.system_neutral1_800,
        android.R.color.system_neutral1_900,
        android.R.color.system_neutral1_1000
    )

    @RequiresApi(Build.VERSION_CODES.S)
    private val NEUTRAL_2_IDS = intArrayOf(
        android.R.color.system_neutral2_0,
        android.R.color.system_neutral2_10,
        android.R.color.system_neutral2_50,
        android.R.color.system_neutral2_100,
        android.R.color.system_neutral2_200,
        android.R.color.system_neutral2_300,
        android.R.color.system_neutral2_400,
        android.R.color.system_neutral2_500,
        android.R.color.system_neutral2_600,
        android.R.color.system_neutral2_700,
        android.R.color.system_neutral2_800,
        android.R.color.system_neutral2_900,
        android.R.color.system_neutral2_1000
    )
}
