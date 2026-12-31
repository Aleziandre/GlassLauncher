package com.glasslauncher.app.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import com.glasslauncher.app.data.HapticStrength

fun triggerLauncherHaptic(
    context: Context,
    view: View?,
    strength: HapticStrength,
    isHeavy: Boolean = false
) {
    if (strength == HapticStrength.OFF) return

    val vibrated = runCatching {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator?.hasVibrator() == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val effectId = when {
                    isHeavy && strength == HapticStrength.CRISP -> VibrationEffect.EFFECT_HEAVY_CLICK
                    strength == HapticStrength.CRISP -> VibrationEffect.EFFECT_TICK
                    else -> VibrationEffect.EFFECT_TICK
                }
                if (strength == HapticStrength.SUBTLE) {
                    vibrator.vibrate(VibrationEffect.createOneShot(7L, 45))
                } else {
                    vibrator.vibrate(VibrationEffect.createPredefined(effectId))
                }
            } else {
                val duration = if (strength == HapticStrength.SUBTLE) 7L else if (isHeavy) 18L else 11L
                val amp = if (strength == HapticStrength.SUBTLE) 45 else 100
                vibrator.vibrate(VibrationEffect.createOneShot(duration, amp))
            }
            true
        } else {
            false
        }
    }.getOrDefault(false)

    if (!vibrated && view != null) {
        view.performHapticFeedback(
            if (isHeavy) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.CLOCK_TICK
        )
    }
}

@SuppressLint("WrongConstant")
fun expandAndroidNotificationShade(context: Context) {
    runCatching {
        val statusBarService = context.getSystemService("statusbar")
        val statusBarManager = Class.forName("android.app.StatusBarManager")
        val expand = statusBarManager.getMethod("expandNotificationsPanel")
        expand.invoke(statusBarService)
    }
}
