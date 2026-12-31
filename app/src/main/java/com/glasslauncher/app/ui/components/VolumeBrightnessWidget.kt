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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.BrightnessLow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun VolumeBrightnessWidgetCard(
    frostOpacity: Float,
    isEditing: Boolean,
    onRemove: () -> Unit,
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
        // Update immediate window brightness
        val activity = context as? Activity
        activity?.window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = clamped
            win.attributes = lp
        }
        // Persist system brightness if WRITE_SETTINGS permission is granted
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

    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        baseTint = palette.cardBaseTint,
        opacity = frostOpacity,
        cornerRadiusHint = 24.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Quick Controls",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryTextOnCard
                )
                if (isEditing) {
                    IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Remove Quick Controls widget",
                            tint = palette.error
                        )
                    }
                } else {
                    Text(
                        text = "Volume & Brightness",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryTextOnCard
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Rotary Volume Knob
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryTextOnCard
                    )
                }

                // Brightness Slider + Quick Presets
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Brightness",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.primaryTextOnCard
                            )
                        }
                        Text(
                            text = "${(brightnessFraction * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryTextOnCard
                        )
                    }

                    Slider(
                        value = brightnessFraction,
                        onValueChange = ::applyBrightness,
                        valueRange = 0.05f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.secondaryTextOnCard.copy(alpha = 0.25f)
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
                                    .background(palette.accent.copy(alpha = 0.14f))
                                    .clickable { applyBrightness(level) }
                                    .padding(vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primaryTextOnCard
                                )
                            }
                        }
                    }

                    if (!Settings.System.canWrite(context)) {
                        Text(
                            text = "Tap to allow system-wide brightness",
                            style = MaterialTheme.typography.labelSmall,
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
    }
}

@Composable
private fun RotaryVolumeKnob(
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    onToggleMute: () -> Unit
) {
    val palette = LocalGlassPalette.current
    val knobSize = 92.dp

    fun offsetToFraction(pos: Offset, center: Offset): Float {
        val dx = pos.x - center.x
        val dy = pos.y - center.y
        // Angle in degrees where 0 is 3 o'clock, clockwise positive
        var angle = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
        if (angle < 0f) angle += 360f
        // Map 135°..405° (270° sweep) to 0..1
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
            val strokeWidth = 8.dp.toPx()
            val inset = strokeWidth / 2f + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            // Track arc (270° sweep)
            drawArc(
                color = palette.secondaryTextOnCard.copy(alpha = 0.22f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Active volume arc
            drawArc(
                color = palette.accent,
                startAngle = 135f,
                sweepAngle = 270f * fraction.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Inner tactile dial face
            val innerRadius = size.minDimension * 0.30f
            drawCircle(
                color = palette.dialogBaseTint.copy(alpha = 0.92f),
                radius = innerRadius,
                center = center
            )

            // Knob indicator dot on the dial edge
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
            imageVector = if (fraction <= 0.01f) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
            contentDescription = "Toggle mute",
            tint = palette.primaryTextOnCard,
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
