package com.glasslauncher.app.data

import android.content.Context
import android.provider.Settings
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Perceptual (gamma/HLG) system brightness converter matching Android AOSP's
 * BrightnessUtils curve so 0% on GlassLauncher's dial & widget truly reaches
 * 0% on Android's system brightness slider instead of stopping halfway.
 */
object SystemBrightnessHelper {

    private const val R = 0.5f
    private const val A = 0.17883277f
    private const val B = 0.28466892f
    private const val C = 0.55991073f

    /** Converts perceptual slider position (0f..1f) -> linear backlight level (0f..1f). */
    fun gammaToLinear(sliderFraction: Float): Float {
        val t = sliderFraction.coerceIn(0f, 1f)
        if (t <= 0.002f) return 0f
        val ret = if (t <= R) {
            val scaled = t / R
            (scaled * scaled) / 12f
        } else {
            (exp(((t - C) / A).toDouble()).toFloat() + B) / 12f
        }
        return ret.coerceIn(0f, 1f)
    }

    /** Converts linear backlight level (0f..1f) -> perceptual slider position (0f..1f). */
    fun linearToGamma(linearFraction: Float): Float {
        val v = linearFraction.coerceIn(0f, 1f)
        if (v <= 0.0005f) return 0f
        val norm = v * 12f
        val ret = if (norm <= 1f) {
            R * sqrt(norm)
        } else {
            A * ln((norm - B).coerceAtLeast(1e-5f)) + C
        }
        return ret.coerceIn(0f, 1f)
    }

    fun readSliderFraction(context: Context): Float {
        val cr = context.contentResolver
        val floatVal = runCatching {
            Settings.System.getFloat(cr, "screen_brightness_float", -1f)
        }.getOrDefault(-1f)
        if (floatVal >= 0f) {
            return linearToGamma(floatVal)
        }
        val rawInt = runCatching {
            Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128)
        }.getOrDefault(128).coerceIn(0, 255)
        return linearToGamma(rawInt / 255f)
    }

    fun applySliderFraction(context: Context, sliderFraction: Float) {
        if (!Settings.System.canWrite(context)) return
        val clamped = sliderFraction.coerceIn(0f, 1f)
        val linear = gammaToLinear(clamped)
        val intVal = if (clamped <= 0.005f) 0 else (linear * 255f).roundToInt().coerceIn(0, 255)
        val cr = context.contentResolver

        runCatching {
            Settings.System.putInt(
                cr,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(
                cr,
                Settings.System.SCREEN_BRIGHTNESS,
                intVal
            )
        }
        // On Android 11–17+ (e.g. Pixel), also update screen_brightness_float for true 0% low-end precision
        runCatching {
            Settings.System.putFloat(cr, "screen_brightness_float", linear)
        }
    }
}
