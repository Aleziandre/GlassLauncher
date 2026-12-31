package com.glasslauncher.app.ui.components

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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glasslauncher.app.data.HapticStrength
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Thumb-Zone Niagara-style interactive wave alphabet scrubber:
 * - Compacted into the lower thumb arc by default (configurable heightFraction & bottom offset)
 *   so even '★' and 'A' are effortless to reach one-handed.
 * - Supports Left-Handed Mode (flips to the left edge and bends the wave rightward).
 * - Respects Reduced Motion and configurable Haptic Strength (Off / Subtle / Crisp).
 * - Exposes TalkBack live-region announcements when scrubbing.
 */
@Composable
fun AlphabetIndexRail(
    letters: List<Char>,
    activeLetter: Char?,
    heightFraction: Float = 0.50f,
    isLeftHanded: Boolean = false,
    reducedMotion: Boolean = false,
    hapticStrength: HapticStrength = HapticStrength.CRISP,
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
        targetValue = if (isScrubbing && !reducedMotion) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "alphabetWaveFactor"
    )

    val maxWavePx = with(density) { 80.dp.toPx() }
    val sigmaPx = with(density) { 68.dp.toPx() }
    val bubbleExtraOffsetPx = with(density) { 50.dp.toPx() }
    val bubbleSizePx = with(density) { 46.dp.toPx() }
    val directionSign = if (isLeftHanded) 1f else -1f

    fun handleTouchAt(yPx: Float) {
        val clampedY = yPx.coerceIn(0f, railHeightPx.toFloat().coerceAtLeast(1f))
        touchYPx = clampedY
        val idx = ((clampedY / railHeightPx.toFloat()) * letters.size)
            .toInt()
            .coerceIn(0, letters.lastIndex)

        if (idx != lastTriggeredIndex) {
            lastTriggeredIndex = idx
            triggerLauncherHaptic(context, view, hapticStrength, isHeavy = false)
            val chosen = letters[idx]
            onLetterSelected(chosen)
            onScrubStateChanged(true, chosen)
        }
    }

    val currentScrubbedChar = letters.getOrNull(lastTriggeredIndex)

    Box(
        modifier = modifier
            .width(156.dp)
            .fillMaxHeight(heightFraction.coerceIn(0.34f, 0.78f))
            .onSizeChanged { railHeightPx = it.height.coerceAtLeast(1) }
            .semantics {
                contentDescription = if (isScrubbing && currentScrubbedChar != null) {
                    if (currentScrubbedChar == '★') "Favorites" else "Letter $currentScrubbedChar"
                } else {
                    "Alphabet index slider"
                }
                if (isScrubbing) {
                    liveRegion = LiveRegionMode.Polite
                }
            },
        contentAlignment = if (isLeftHanded) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        // Floating circular bubble showing the actively scrubbed letter
        AnimatedVisibility(
            visible = isScrubbing && currentScrubbedChar != null,
            enter = if (reducedMotion) fadeIn() else fadeIn() + scaleIn(initialScale = 0.7f),
            exit = if (reducedMotion) fadeOut() else fadeOut() + scaleOut(targetScale = 0.7f),
            modifier = Modifier
                .align(if (isLeftHanded) Alignment.TopStart else Alignment.TopEnd)
                .offset {
                    val y = (touchYPx - bubbleSizePx / 2f)
                        .coerceIn(0f, (railHeightPx - bubbleSizePx).coerceAtLeast(0f))
                    val xMag = if (reducedMotion) {
                        bubbleExtraOffsetPx + 24f
                    } else {
                        maxWavePx + bubbleExtraOffsetPx
                    }
                    IntOffset(
                        x = (directionSign * xMag).roundToInt(),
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

        // Interactive vertical letter column inside the thumb zone
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(44.dp)
                .pointerInput(letters, hapticStrength) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isScrubbing = true
                        lastTriggeredIndex = -1
                        handleTouchAt(down.position.y)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) break
                            change.consume()
                            handleTouchAt(change.position.y)
                        }

                        isScrubbing = false
                        onScrubStateChanged(false, null)
                    }
                }
                .padding(
                    start = if (isLeftHanded) 6.dp else 0.dp,
                    end = if (isLeftHanded) 0.dp else 6.dp
                ),
            horizontalAlignment = if (isLeftHanded) Alignment.Start else Alignment.End,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            val itemHeight = railHeightPx.toFloat() / letters.size.coerceAtLeast(1)

            letters.forEachIndexed { index, letter ->
                val itemCenterY = (index + 0.5f) * itemHeight
                val dist = if (touchYPx >= 0f) (itemCenterY - touchYPx) else 10_000f
                val gaussian = exp(-(dist * dist) / (2f * sigmaPx * sigmaPx))
                val xDisplacement = directionSign * maxWavePx * gaussian * waveFactor
                val letterScale = 1f + (0.42f * gaussian * waveFactor)
                val isSelected = (isScrubbing && index == lastTriggeredIndex) ||
                    (!isScrubbing && letter == activeLetter)

                Text(
                    text = letter.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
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
                            alpha = (0.48f + 0.52f * gaussian * waveFactor).coerceAtMost(1f)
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
