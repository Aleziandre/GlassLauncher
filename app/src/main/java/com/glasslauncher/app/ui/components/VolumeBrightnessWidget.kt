package com.glasslauncher.app.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Standalone, cardless, grid-resizable Rotary Volume Knob widget.
 * Scales cleanly to any grid cell span (1x1 up to 4x4).
 */
@Composable
fun VolumeKnobWidget(
    interactive: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val ink = palette.wallpaperOverlayText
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

    fun offsetToFraction(pos: Offset, center: Offset): Float {
        val dx = pos.x - center.x
        val dy = pos.y - center.y
        var angle = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
        if (angle < 0f) angle += 360f
        val normalized = if (angle < 90f) angle + 360f else angle
        return ((normalized - 135f) / 270f).coerceIn(0f, 1f)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        val dialSize = (min(maxWidth.value, maxHeight.value) - 24f).coerceIn(58f, 150f).dp

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(dialSize)
                    .then(
                        if (interactive) {
                            Modifier
                                .pointerInput(Unit) {
                                    detectDragGestures { change, _ ->
                                        change.consume()
                                        val c = Offset(size.width / 2f, size.height / 2f)
                                        applyVolume(offsetToFraction(change.position, c))
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            if (volumeFraction > 0.01f) applyVolume(0f) else applyVolume(0.5f)
                                        },
                                        onTap = { pos ->
                                            val c = Offset(size.width / 2f, size.height / 2f)
                                            if ((pos - c).getDistance() < size.width * 0.25f) {
                                                if (volumeFraction > 0.01f) applyVolume(0f) else applyVolume(0.5f)
                                            } else {
                                                applyVolume(offsetToFraction(pos, c))
                                            }
                                        }
                                    )
                                }
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(dialSize)) {
                    val strokeW = (size.minDimension * 0.075f).coerceIn(4.dp.toPx(), 8.dp.toPx())
                    val inset = strokeW / 2f + 4.dp.toPx()
                    val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                    val topLeft = Offset(inset, inset)

                    drawArc(
                        color = ink.copy(alpha = 0.22f),
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    drawArc(
                        color = ink,
                        startAngle = 135f,
                        sweepAngle = 270f * volumeFraction.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    val innerR = size.minDimension * 0.28f
                    drawCircle(
                        color = ink.copy(alpha = 0.08f),
                        radius = innerR,
                        center = center
                    )

                    val angleRad = Math.toRadians((135f + 270f * volumeFraction.coerceIn(0f, 1f)).toDouble())
                    val dotR = size.minDimension * 0.21f
                    drawCircle(
                        color = ink,
                        radius = 3.dp.toPx(),
                        center = Offset(
                            center.x + (dotR * cos(angleRad)).toFloat(),
                            center.y + (dotR * sin(angleRad)).toFloat()
                        )
                    )
                }

                Icon(
                    imageVector = if (volumeFraction <= 0.01f) {
                        Icons.AutoMirrored.Outlined.VolumeOff
                    } else {
                        Icons.AutoMirrored.Outlined.VolumeUp
                    },
                    contentDescription = "Volume",
                    tint = ink,
                    modifier = Modifier.size((dialSize.value * 0.24f).coerceIn(14f, 26f).dp)
                )
            }

            Text(
                text = "VOL ${(volumeFraction * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = ink.copy(alpha = 0.85f)
            )
        }
    }
}

/**
 * Standalone, cardless, grid-resizable Brightness control widget.
 */
@Composable
fun BrightnessWidget(
    interactive: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val ink = palette.wallpaperOverlayText
    val context = LocalContext.current

    var brightnessFraction by remember {
        mutableFloatStateOf(readSystemBrightnessFraction(context))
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

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        val showPresets = maxHeight >= 112.dp && maxWidth >= 120.dp

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (brightnessFraction < 0.4f) {
                            Icons.Outlined.BrightnessLow
                        } else {
                            Icons.Outlined.BrightnessHigh
                        },
                        contentDescription = null,
                        tint = ink,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "LIGHT",
                        style = MaterialTheme.typography.labelSmall,
                        color = ink
                    )
                }
                Text(
                    text = "${(brightnessFraction * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = ink.copy(alpha = 0.85f)
                )
            }

            Slider(
                value = brightnessFraction,
                enabled = interactive,
                onValueChange = ::applyBrightness,
                valueRange = 0.05f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = ink,
                    activeTrackColor = ink,
                    inactiveTrackColor = ink.copy(alpha = 0.24f)
                )
            )

            if (showPresets) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("25%" to 0.25f, "65%" to 0.65f, "100%" to 1.0f).forEach { (label, level) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .border(0.75.dp, ink.copy(alpha = 0.30f), CircleShape)
                                .background(ink.copy(alpha = 0.08f))
                                .clickable(enabled = interactive) { applyBrightness(level) }
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = ink
                            )
                        }
                    }
                }

                if (!Settings.System.canWrite(context) && interactive) {
                    Text(
                        text = "Allow system brightness",
                        style = MaterialTheme.typography.labelSmall,
                        color = ink.copy(alpha = 0.72f),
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
