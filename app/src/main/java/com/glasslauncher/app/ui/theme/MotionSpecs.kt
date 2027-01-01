package com.glasslauncher.app.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.glasslauncher.app.data.AnimationStyle
import kotlin.math.roundToInt

/**
 * Centralized fluid motion configuration driven by user preferences
 * (Animation Style + Animation Speed 0.5x..2.0x + Reduced Motion).
 */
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
            AnimationStyle.FLUID_SPRING -> 1.08f
            AnimationStyle.SILKY_EASE -> 1.18f
            AnimationStyle.SNAPPY -> 0.72f
            AnimationStyle.MINIMAL -> 0.85f
        }
        return ((baseMs * styleFactor) / effectiveSpeed).roundToInt().coerceIn(65, 900)
    }

    fun floatSpec(baseMs: Int = 280): FiniteAnimationSpec<Float> {
        if (reducedMotion || style == AnimationStyle.MINIMAL) {
            return tween(durationMillis = durationMs(baseMs), easing = FastOutSlowInEasing)
        }
        return when (style) {
            AnimationStyle.FLUID_SPRING -> spring(
                dampingRatio = 0.76f,
                stiffness = (Spring.StiffnessLow * 1.45f * effectiveSpeed).coerceIn(140f, 1200f)
            )
            AnimationStyle.SILKY_EASE -> tween(
                durationMillis = durationMs(baseMs),
                easing = SilkyDecelerateEasing
            )
            AnimationStyle.SNAPPY -> spring(
                dampingRatio = 0.88f,
                stiffness = (Spring.StiffnessMedium * 1.35f * effectiveSpeed).coerceIn(320f, 1800f)
            )
            AnimationStyle.MINIMAL -> tween(durationMs(baseMs), easing = FastOutSlowInEasing)
        }
    }

    fun overlayEnter(initialScale: Float = 0.92f): EnterTransition {
        if (reducedMotion || style == AnimationStyle.MINIMAL) {
            return fadeIn(tween(durationMs(160)))
        }
        val d = durationMs(290)
        return fadeIn(tween(durationMs(220), easing = SilkyDecelerateEasing)) +
            scaleIn(
                animationSpec = if (style == AnimationStyle.FLUID_SPRING) {
                    spring(
                        dampingRatio = 0.78f,
                        stiffness = (360f * effectiveSpeed).coerceIn(160f, 1200f)
                    )
                } else {
                    tween(d, easing = SilkyDecelerateEasing)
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
            animationSpec = if (style == AnimationStyle.FLUID_SPRING) {
                spring(
                    dampingRatio = 0.80f,
                    stiffness = (380f * effectiveSpeed).coerceIn(160f, 1200f)
                )
            } else {
                tween(durationMs(280), easing = SilkyDecelerateEasing)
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
    }
}

val LocalMotionConfig = staticCompositionLocalOf { LauncherMotionConfig() }
