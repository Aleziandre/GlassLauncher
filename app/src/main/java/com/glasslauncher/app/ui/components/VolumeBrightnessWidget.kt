package com.glasslauncher.app.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.BrightnessLow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Cardless, free-form rotary Volume Knob & Brightness control widget
 * that floats directly over the wallpaper.
 */
@Composable
fun VolumeBrightnessWidgetCard(
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }

    var volumeFraction by remember {
        mutableFloatStateOf(
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume.toFloat()
        )
    }

    var brightnessFraction by remember {
        mutableFloatStateOf(readSystemBrightnessFraction(context))
    }

    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.55f),
        offset = Offset(0f, 1.5f),
        blurRadius = 6f
    )

    fun applyVolume(newFraction: Float) {
        val clamped = newFraction.coerceIn(0f, 1f)
        val oldStep = (volumeFraction * maxVolume).roundToInt()
        val newStep = (clamped * maxVolume).roundToInt()
        volumeFraction = clamped
        if (newStep != oldStep) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            runCatching {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newStep, 0)
            }
        }
    }

    fun applyBrightness(newFraction: Float) {
        val clamped = newFraction.coerceIn(0.05f, 1f)
        brightnessFraction = clamped
        val activity = context as? Activity
        activity?.window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = clamped
            win.attributes = lp
        }
        if (Settings.System.canWrite(context)) {
            runCatching {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    (clamped * 255f).roundToInt().coerceIn(10, 255)
                )
            }
        }
    }

    // Free-form layout with NO card behind it
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Rotary Volume Knob
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            RotaryVolumeKnob(
                fraction = volumeFraction,
                onFractionChange = ::applyVolume,
                onToggleMute = {
                    if (volumeFraction > 0.01f) applyVolume(0f) else applyVolume(0.5f)
                }
            )
            Text(
                text = "Vol ${(volumeFraction * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall.copy(shadow = textShadow),
                color = Color.White
            )
        }

        // Brightness Slider + Quick Presets
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (brightnessFraction < 0.4f) {
                            Icons.Outlined.BrightnessLow
                        } else {
                            Icons.Outlined.BrightnessHigh
                        },
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Brightness",
                        style = MaterialTheme.typography.labelLarge.copy(shadow = textShadow),
                        color = Color.White
                    )
                }
                Text(
                    text = "${(brightnessFraction * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(shadow = textShadow),
                    color = Color.White.copy(alpha = 0.9f)
                )
            }

            Slider(
                value = brightnessFraction,
                onValueChange = ::applyBrightness,
                valueRange = 0.05f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.32f)
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("25%" to 0.25f, "60%" to 0.60f, "100%" to 1.0f).forEach { (label, level) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                            .clickable { applyBrightness(level) }
                            .padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(shadow = textShadow),
                            color = Color.White
                        )
                    }
                }
            }

            if (!Settings.System.canWrite(context)) {
                Text(
                    text = "Tap to allow system-wide brightness",
                    style = MaterialTheme.typography.labelSmall.copy(shadow = textShadow),
                    color = palette.accent,
                    modifier = Modifier.clickable {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_WRITE_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                        context.startActivity(intent)
                    }
                )
            }
        }
    }
}

@Composable
private fun RotaryVolumeKnob(
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    onToggleMute: () -> Unit
) {
    val palette = LocalGlassPalette.current
    val knobSize = 90.dp

    fun offsetToFraction(pos: Offset, center: Offset): Float {
        val dx = pos.x - center.x
        val dy = pos.y - center.y
        var angle = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
        if (angle < 0f) angle += 360f
        val normalized = if (angle < 90f) angle + 360f else angle
        return ((normalized - 135f) / 270f).coerceIn(0f, 1f)
    }

    Box(
        modifier = Modifier
            .size(knobSize)
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val center = Offset(size.width / 2f, size.height / 2f)
                    onFractionChange(offsetToFraction(change.position, center))
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { onToggleMute() },
                    onTap = { pos ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val dist = (pos - center).getDistance()
                        if (dist < size.width * 0.24f) {
                            onToggleMute()
                        } else {
                            onFractionChange(offsetToFraction(pos, center))
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(knobSize)) {
            val strokeWidth = 7.dp.toPx()
            val inset = strokeWidth / 2f + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            // Track arc (270° sweep)
            drawArc(
                color = Color.White.copy(alpha = 0.28f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Active volume arc
            drawArc(
                color = Color.White,
                startAngle = 135f,
                sweepAngle = 270f * fraction.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Translucent dial core
            val innerRadius = size.minDimension * 0.29f
            drawCircle(
                color = Color.Black.copy(alpha = 0.28f),
                radius = innerRadius,
                center = center
            )

            // Dial indicator dot
            val angleRad = Math.toRadians((135f + 270f * fraction.coerceIn(0f, 1f)).toDouble())
            val dotRadius = size.minDimension * 0.21f
            val dotCenter = Offset(
                x = center.x + (dotRadius * cos(angleRad)).toFloat(),
                y = center.y + (dotRadius * sin(angleRad)).toFloat()
            )
            drawCircle(
                color = palette.accent,
                radius = 3.5.dp.toPx(),
                center = dotCenter
            )
        }

        Icon(
            imageVector = if (fraction <= 0.01f) {
                Icons.AutoMirrored.Outlined.VolumeOff
            } else {
                Icons.AutoMirrored.Outlined.VolumeUp
            },
            contentDescription = "Toggle mute",
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

private fun readSystemBrightnessFraction(context: Context): Float {
    return runCatching {
        val raw = Settings.System.getInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS,
            128
        )
        (raw / 255f).coerceIn(0.05f, 1f)
    }.getOrDefault(0.5f)
}
