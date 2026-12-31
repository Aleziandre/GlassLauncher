package com.glasslauncher.app.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Niagara-style interactive wave alphabet scrubber.
 * Dragging vertically along the right edge bends nearby letters outward in a smooth Gaussian wave,
 * displays a floating circular letter indicator bubble, and triggers crisp vibration ticks on each letter.
 */
@Composable
fun AlphabetIndexRail(
    letters: List<Char>,
    activeLetter: Char?,
    onLetterSelected: (Char) -> Unit,
    onScrubStateChanged: (isScrubbing: Boolean, scrubbedLetter: Char?) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    if (letters.isEmpty()) return

    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current

    var railHeightPx by remember { mutableIntStateOf(1) }
    var isScrubbing by remember { mutableStateOf(false) }
    var touchYPx by remember { mutableFloatStateOf(-1f) }
    var lastTriggeredIndex by remember { mutableIntStateOf(-1) }

    val waveFactor by animateFloatAsState(
        targetValue = if (isScrubbing) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "alphabetWaveFactor"
    )

    val maxWavePx = with(density) { 86.dp.toPx() }
    val sigmaPx = with(density) { 82.dp.toPx() }
    val bubbleExtraOffsetPx = with(density) { 52.dp.toPx() }
    val bubbleSizePx = with(density) { 46.dp.toPx() }

    fun handleTouchAt(yPx: Float) {
        val clampedY = yPx.coerceIn(0f, railHeightPx.toFloat().coerceAtLeast(1f))
        touchYPx = clampedY
        val idx = ((clampedY / railHeightPx.toFloat()) * letters.size)
            .toInt()
            .coerceIn(0, letters.lastIndex)

        if (idx != lastTriggeredIndex) {
            lastTriggeredIndex = idx
            triggerTickVibration(context, view)
            val chosen = letters[idx]
            onLetterSelected(chosen)
            onScrubStateChanged(true, chosen)
        }
    }

    Box(
        modifier = modifier
            .width(156.dp)
            .fillMaxHeight(0.76f)
            .onSizeChanged { railHeightPx = it.height.coerceAtLeast(1) },
        contentAlignment = Alignment.CenterEnd
    ) {
        // Floating circular bubble showing the actively scrubbed letter (like Niagara's "( E )")
        val currentScrubbedChar = letters.getOrNull(lastTriggeredIndex)
        AnimatedVisibility(
            visible = isScrubbing && currentScrubbedChar != null,
            enter = fadeIn() + scaleIn(initialScale = 0.7f),
            exit = fadeOut() + scaleOut(targetScale = 0.7f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset {
                    val y = (touchYPx - bubbleSizePx / 2f)
                        .coerceIn(0f, (railHeightPx - bubbleSizePx).coerceAtLeast(0f))
                    IntOffset(
                        x = -(maxWavePx + bubbleExtraOffsetPx).roundToInt(),
                        y = y.roundToInt()
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(palette.accent),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = currentScrubbedChar?.toString().orEmpty(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.onAccent
                )
            }
        }

        // Interactive vertical letter column (touch zone on the right edge)
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(44.dp)
                .pointerInput(letters) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isScrubbing = true
                        lastTriggeredIndex = -1
                        handleTouchAt(down.position.y)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) {
                                break
                            }
                            change.consume()
                            handleTouchAt(change.position.y)
                        }

                        isScrubbing = false
                        onScrubStateChanged(false, null)
                    }
                }
                .padding(end = 6.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            val itemHeight = railHeightPx.toFloat() / letters.size.coerceAtLeast(1)

            letters.forEachIndexed { index, letter ->
                val itemCenterY = (index + 0.5f) * itemHeight
                val dist = if (touchYPx >= 0f) (itemCenterY - touchYPx) else 10_000f
                val gaussian = exp(-(dist * dist) / (2f * sigmaPx * sigmaPx))
                val xDisplacement = -maxWavePx * gaussian * waveFactor
                val letterScale = 1f + (0.42f * gaussian * waveFactor)
                val isSelected = (isScrubbing && index == lastTriggeredIndex) ||
                    (!isScrubbing && letter == activeLetter)

                Text(
                    text = letter.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected || gaussian > 0.45f) FontWeight.Bold else FontWeight.Medium,
                        shadow = if (palette.isDark) {
                            Shadow(
                                color = Color.Black.copy(alpha = 0.50f),
                                offset = Offset(0f, 1.5f),
                                blurRadius = 4f
                            )
                        } else {
                            Shadow.None
                        }
                    ),
                    color = if (isSelected) {
                        palette.wallpaperOverlayText
                    } else {
                        palette.wallpaperOverlayText.copy(
                            alpha = (0.45f + 0.55f * gaussian * waveFactor).coerceAtMost(1f)
                        )
                    },
                    modifier = Modifier
                        .graphicsLayer {
                            translationX = xDisplacement
                            scaleX = letterScale
                            scaleY = letterScale
                        }
                        .padding(horizontal = 4.dp)
                )
            }
        }
    }
}

private fun triggerTickVibration(context: Context, view: android.view.View) {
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
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else {
                vibrator.vibrate(VibrationEffect.createOneShot(10L, 80))
            }
            true
        } else {
            false
        }
    }.getOrDefault(false)

    if (!vibrated) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
}
