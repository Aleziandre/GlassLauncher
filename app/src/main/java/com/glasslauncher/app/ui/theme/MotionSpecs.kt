package com.glasslauncher.app.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import com.glasslauncher.app.data.AnimationStyle
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/**
 * Centralized fluid motion configuration driven by user preferences
 * (Animation Style + Animation Speed 0.45x..2.2x + Reduced Motion).
 */
@Immutable
data class PagerPageTransform(
    val scale: Float,
    val alpha: Float,
    val translationXFraction: Float
)

@Immutable
data class LauncherMotionConfig(
    val style: AnimationStyle = AnimationStyle.FLUID_SPRING,
    val speed: Float = 1.0f,
    val reducedMotion: Boolean = false
) {
    private val effectiveSpeed: Float
        get() = speed.coerceIn(0.45f, 2.2f)

    fun durationMs(baseMs: Int): Int {
        if (reducedMotion) return (baseMs * 0.28f).roundToInt().coerceIn(50, 120)
        val styleFactor = when (style) {
            AnimationStyle.FLUID_SPRING -> 1.06f
            AnimationStyle.LIQUID_BOUNCE -> 1.12f
            AnimationStyle.VELVET_GLIDE -> 1.24f
            AnimationStyle.SILKY_EASE -> 1.18f
            AnimationStyle.SNAPPY -> 0.70f
            AnimationStyle.MINIMAL -> 0.85f
        }
        return ((baseMs * styleFactor) / effectiveSpeed).roundToInt().coerceIn(60, 920)
    }

    fun floatSpec(baseMs: Int = 280): FiniteAnimationSpec<Float> {
        if (reducedMotion || style == AnimationStyle.MINIMAL) {
            return tween(durationMillis = durationMs(baseMs), easing = FastOutSlowInEasing)
        }
        return when (style) {
            AnimationStyle.FLUID_SPRING -> spring(
                dampingRatio = 0.78f,
                stiffness = (Spring.StiffnessLow * 1.48f * effectiveSpeed).coerceIn(140f, 1250f)
            )
            AnimationStyle.LIQUID_BOUNCE -> spring(
                dampingRatio = 0.62f,
                stiffness = (340f * effectiveSpeed).coerceIn(150f, 1300f)
            )
            AnimationStyle.VELVET_GLIDE -> tween(
                durationMillis = durationMs(baseMs),
                easing = VelvetQuinticEasing
            )
            AnimationStyle.SILKY_EASE -> tween(
                durationMillis = durationMs(baseMs),
                easing = SilkyDecelerateEasing
            )
            AnimationStyle.SNAPPY -> spring(
                dampingRatio = 0.88f,
                stiffness = (Spring.StiffnessMedium * 1.38f * effectiveSpeed).coerceIn(320f, 1850f)
            )
            AnimationStyle.MINIMAL -> tween(durationMs(baseMs), easing = FastOutSlowInEasing)
        }
    }

    fun intOffsetSpec(baseMs: Int = 300): FiniteAnimationSpec<IntOffset> {
        if (reducedMotion || style == AnimationStyle.MINIMAL) {
            return tween(durationMillis = durationMs(baseMs), easing = FastOutSlowInEasing)
        }
        return when (style) {
            AnimationStyle.FLUID_SPRING -> spring(
                dampingRatio = 0.80f,
                stiffness = (Spring.StiffnessMediumLow * effectiveSpeed).coerceIn(160f, 1400f),
                visibilityThreshold = IntOffset.VisibilityThreshold
            )
            AnimationStyle.LIQUID_BOUNCE -> spring(
                dampingRatio = 0.64f,
                stiffness = (340f * effectiveSpeed).coerceIn(150f, 1300f),
                visibilityThreshold = IntOffset.VisibilityThreshold
            )
            AnimationStyle.SNAPPY -> spring(
                dampingRatio = 0.90f,
                stiffness = (Spring.StiffnessMedium * 1.35f * effectiveSpeed).coerceIn(360f, 1900f),
                visibilityThreshold = IntOffset.VisibilityThreshold
            )
            AnimationStyle.VELVET_GLIDE -> tween(
                durationMillis = durationMs(baseMs),
                easing = VelvetQuinticEasing
            )
            AnimationStyle.SILKY_EASE -> tween(
                durationMillis = durationMs(baseMs),
                easing = SilkyDecelerateEasing
            )
            AnimationStyle.MINIMAL -> tween(durationMs(baseMs), easing = FastOutSlowInEasing)
        }
    }

    fun pressScaleSpec(): FiniteAnimationSpec<Float> {
        if (reducedMotion || style == AnimationStyle.MINIMAL) {
            return tween(durationMillis = 70, easing = FastOutSlowInEasing)
        }
        val damping = when (style) {
            AnimationStyle.LIQUID_BOUNCE -> 0.54f
            AnimationStyle.SNAPPY -> 0.84f
            else -> 0.68f
        }
        val stiffness = when (style) {
            AnimationStyle.SNAPPY -> Spring.StiffnessHigh
            else -> Spring.StiffnessMedium
        }
        return spring(
            dampingRatio = damping,
            stiffness = (stiffness * effectiveSpeed).coerceIn(320f, 3200f)
        )
    }

    fun computePagerTransform(signedOffset: Float): PagerPageTransform {
        if (reducedMotion) return PagerPageTransform(1f, 1f, 0f)
        val absOffset = signedOffset.absoluteValue.coerceIn(0f, 1f)
        return when (style) {
            AnimationStyle.LIQUID_BOUNCE -> PagerPageTransform(
                scale = 1f - absOffset * 0.055f,
                alpha = 1f - absOffset * 0.34f,
                translationXFraction = -signedOffset * 0.08f
            )
            AnimationStyle.VELVET_GLIDE -> PagerPageTransform(
                scale = 1f - absOffset * 0.048f,
                alpha = 1f - absOffset * 0.42f,
                translationXFraction = -signedOffset * 0.14f
            )
            AnimationStyle.FLUID_SPRING, AnimationStyle.SILKY_EASE -> PagerPageTransform(
                scale = 1f - absOffset * 0.04f,
                alpha = 1f - absOffset * 0.32f,
                translationXFraction = -signedOffset * 0.06f
            )
            AnimationStyle.SNAPPY -> PagerPageTransform(
                scale = 1f - absOffset * 0.025f,
                alpha = 1f - absOffset * 0.22f,
                translationXFraction = -signedOffset * 0.03f
            )
            AnimationStyle.MINIMAL -> PagerPageTransform(
                scale = 1f,
                alpha = 1f - absOffset * 0.18f,
                translationXFraction = 0f
            )
        }
    }

    fun overlayEnter(initialScale: Float = 0.92f): EnterTransition {
        if (reducedMotion || style == AnimationStyle.MINIMAL) {
            return fadeIn(tween(durationMs(160)))
        }
        val d = durationMs(290)
        return fadeIn(tween(durationMs(220), easing = SilkyDecelerateEasing)) +
            scaleIn(
                animationSpec = when (style) {
                    AnimationStyle.LIQUID_BOUNCE -> spring(
                        dampingRatio = 0.62f,
                        stiffness = (340f * effectiveSpeed).coerceIn(150f, 1300f)
                    )
                    AnimationStyle.FLUID_SPRING -> spring(
                        dampingRatio = 0.78f,
                        stiffness = (360f * effectiveSpeed).coerceIn(160f, 1200f)
                    )
                    AnimationStyle.SNAPPY -> spring(
                        dampingRatio = 0.88f,
                        stiffness = (520f * effectiveSpeed).coerceIn(300f, 1800f)
                    )
                    AnimationStyle.VELVET_GLIDE -> tween(d, easing = VelvetQuinticEasing)
                    else -> tween(d, easing = SilkyDecelerateEasing)
                },
                initialScale = initialScale
            )
    }

    fun overlayExit(targetScale: Float = 0.95f): ExitTransition {
        if (reducedMotion || style == AnimationStyle.MINIMAL) {
            return fadeOut(tween(durationMs(120)))
        }
        val d = durationMs(200)
        return fadeOut(tween(d, easing = FastOutSlowInEasing)) +
            scaleOut(tween(d, easing = FastOutSlowInEasing), targetScale = targetScale)
    }

    fun sheetSlideEnter(fromTop: Boolean = false): EnterTransition {
        if (reducedMotion || style == AnimationStyle.MINIMAL) {
            return fadeIn(tween(durationMs(150)))
        }
        return fadeIn(tween(durationMs(210))) + slideInVertically(
            animationSpec = when (style) {
                AnimationStyle.LIQUID_BOUNCE -> spring(
                    dampingRatio = 0.64f,
                    stiffness = (340f * effectiveSpeed).coerceIn(150f, 1300f)
                )
                AnimationStyle.FLUID_SPRING -> spring(
                    dampingRatio = 0.80f,
                    stiffness = (380f * effectiveSpeed).coerceIn(160f, 1200f)
                )
                AnimationStyle.SNAPPY -> spring(
                    dampingRatio = 0.88f,
                    stiffness = (540f * effectiveSpeed).coerceIn(320f, 1850f)
                )
                AnimationStyle.VELVET_GLIDE -> tween(durationMs(310), easing = VelvetQuinticEasing)
                else -> tween(durationMs(280), easing = SilkyDecelerateEasing)
            }
        ) { full -> if (fromTop) -full / 4 else full / 4 }
    }

    fun sheetSlideExit(toTop: Boolean = false): ExitTransition {
        if (reducedMotion || style == AnimationStyle.MINIMAL) {
            return fadeOut(tween(durationMs(120)))
        }
        val d = durationMs(190)
        return fadeOut(tween(d)) + slideOutVertically(
            animationSpec = tween(d, easing = FastOutSlowInEasing)
        ) { full -> if (toTop) -full / 4 else full / 4 }
    }

    companion object {
        val SilkyDecelerateEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
        val VelvetQuinticEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    }
}

val LocalMotionConfig = staticCompositionLocalOf { LauncherMotionConfig() }

@Composable
fun Modifier.fluentPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.968f
): Modifier {
    val motion = LocalMotionConfig.current
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed) pressedScale else 1f,
        animationSpec = motion.pressScaleSpec(),
        label = "fluentPressScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
