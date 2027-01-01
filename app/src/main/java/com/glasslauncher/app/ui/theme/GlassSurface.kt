package com.glasslauncher.app.ui.theme

import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glasslauncher.app.data.SurfaceEffect

/**
 * Adaptive surface container supporting 5 distinct visual material styles:
 * - GLASSMORPHISM: Clean iOS frosted glass with subtle frost gradient & rim border
 * - LIQUID_GLASS: Glossy 3D specular dome sheen with prismatic blue-white edge refraction
 * - NEUMORPHISM: Soft sculpted dual-shadow extruded matte surface
 * - FULL_FROST: High-diffusion dense milky frosted glass
 * - PURE_CLEAR: Ultra-minimal crystal transparent glass with hairline specular edge
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    baseTint: Color = LocalGlassPalette.current.sheetBaseTint,
    opacity: Float = LocalFrostOpacity.current,
    borderColor: Color = LocalGlassPalette.current.borderColor,
    topHighlight: Color = LocalGlassPalette.current.topHighlight,
    borderWidth: Dp = 1.dp,
    effectOverride: SurfaceEffect? = null,
    cornerRadiusHint: Dp = 28.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalGlassPalette.current
    val effect = effectOverride ?: LocalSurfaceEffect.current
    val clampedOpacity = opacity.coerceIn(0.04f, 0.98f)

    when (effect) {
        SurfaceEffect.GLASSMORPHISM -> {
            val highlightAlpha = (topHighlight.alpha * (0.20f + clampedOpacity * 0.95f)).coerceIn(0.02f, 0.52f)
            val frostGradient = Brush.verticalGradient(
                colors = listOf(
                    topHighlight.copy(alpha = highlightAlpha),
                    baseTint.copy(alpha = clampedOpacity),
                    baseTint.copy(alpha = (clampedOpacity * 1.08f).coerceAtMost(0.98f))
                )
            )
            Box(
                modifier = modifier
                    .clip(shape)
                    .background(frostGradient)
                    .border(BorderStroke(borderWidth, borderColor), shape),
                content = content
            )
        }

        SurfaceEffect.LIQUID_GLASS -> {
            // Glossy 3D Liquid Glass: specular top dome highlight + subtle prismatic chromatic rim
            val sheenScale = 0.25f + clampedOpacity * 0.75f
            val bodyMid = (0.05f + clampedOpacity * 0.86f).coerceIn(0.05f, 0.92f)
            val bodyBot = (0.07f + clampedOpacity * 0.90f).coerceIn(0.07f, 0.95f)
            val liquidFill = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = (if (palette.isDark) 0.28f else 0.68f) * sheenScale),
                    0.18f to baseTint.copy(alpha = bodyMid),
                    0.78f to baseTint.copy(alpha = bodyBot),
                    1.0f to Color(0xFF9EB8FF).copy(alpha = (if (palette.isDark) 0.26f else 0.34f) * sheenScale)
                )
            )
            val prismaticBorder = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.88f),
                    Color(0xFFC9DBFF).copy(alpha = 0.65f),
                    Color(0xFF8AA8FF).copy(alpha = 0.78f),
                    Color.White.copy(alpha = 0.75f)
                )
            )
            Box(
                modifier = modifier
                    .drawBehind {
                        val radiusPx = cornerRadiusHint.toPx()
                        drawIntoCanvas { canvas ->
                            val shadowPaint = Paint().apply {
                                isAntiAlias = true
                                color = android.graphics.Color.TRANSPARENT
                                setShadowLayer(
                                    18.dp.toPx(),
                                    0f,
                                    8.dp.toPx(),
                                    Color.Black.copy(alpha = (if (palette.isDark) 0.42f else 0.18f) * sheenScale).toArgb()
                                )
                            }
                            canvas.nativeCanvas.drawRoundRect(
                                0f,
                                0f,
                                size.width,
                                size.height,
                                radiusPx,
                                radiusPx,
                                shadowPaint
                            )
                        }
                    }
                    .clip(shape)
                    .background(liquidFill)
                    .border(BorderStroke(1.5.dp, prismaticBorder), shape),
                content = content
            )
        }

        SurfaceEffect.NEUMORPHISM -> {
            // Sculpted matte Neumorphism with dual outer light + dark shadows
            val surfaceAlpha = (0.14f + clampedOpacity * 0.84f).coerceIn(0.14f, 0.98f)
            val shadowScale = 0.35f + clampedOpacity * 0.65f
            val surfaceColor = baseTint.copy(alpha = surfaceAlpha)
            val lightShadow = if (palette.isDark) {
                Color.White.copy(alpha = 0.10f * shadowScale)
            } else {
                Color.White.copy(alpha = 0.85f * shadowScale)
            }
            val darkShadow = if (palette.isDark) {
                Color.Black.copy(alpha = 0.65f * shadowScale)
            } else {
                Color(0xFFA8A8A4).copy(alpha = 0.48f * shadowScale)
            }

            Box(
                modifier = modifier
                    .drawBehind {
                        val radiusPx = cornerRadiusHint.toPx()
                        val offsetPx = 5.dp.toPx()
                        val blurPx = 12.dp.toPx()
                        drawIntoCanvas { canvas ->
                            val lightPaint = Paint().apply {
                                isAntiAlias = true
                                color = surfaceColor.toArgb()
                                setShadowLayer(blurPx, -offsetPx, -offsetPx, lightShadow.toArgb())
                            }
                            val darkPaint = Paint().apply {
                                isAntiAlias = true
                                color = surfaceColor.toArgb()
                                setShadowLayer(blurPx, offsetPx, offsetPx, darkShadow.toArgb())
                            }
                            canvas.nativeCanvas.drawRoundRect(
                                0f, 0f, size.width, size.height, radiusPx, radiusPx, darkPaint
                            )
                            canvas.nativeCanvas.drawRoundRect(
                                0f, 0f, size.width, size.height, radiusPx, radiusPx, lightPaint
                            )
                        }
                    }
                    .clip(shape)
                    .background(surfaceColor)
                    .border(
                        BorderStroke(
                            1.dp,
                            Brush.linearGradient(
                                listOf(
                                    lightShadow.copy(alpha = 0.6f),
                                    darkShadow.copy(alpha = 0.25f)
                                )
                            )
                        ),
                        shape
                    ),
                content = content
            )
        }

        SurfaceEffect.FULL_FROST -> {
            // Dense high-diffusion milky frost scaling cleanly across slider range
            val heavyOpacity = (0.18f + clampedOpacity * 0.80f).coerceIn(0.18f, 0.98f)
            val denseGradient = Brush.verticalGradient(
                colors = listOf(
                    topHighlight.copy(alpha = (0.12f + clampedOpacity * 0.36f).coerceAtMost(0.50f)),
                    baseTint.copy(alpha = heavyOpacity),
                    baseTint.copy(alpha = (heavyOpacity + 0.04f).coerceAtMost(0.98f))
                )
            )
            Box(
                modifier = modifier
                    .clip(shape)
                    .background(denseGradient)
                    .border(BorderStroke(1.25.dp, borderColor.copy(alpha = 0.75f)), shape),
                content = content
            )
        }

        SurfaceEffect.PURE_CLEAR -> {
            // Ultra-minimal completely clear / zero-frost crystal glass
            val clearMid = (clampedOpacity * 0.18f).coerceIn(0.01f, 0.18f)
            val clearFill = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.06f + clearMid * 0.35f),
                    baseTint.copy(alpha = clearMid),
                    Color.Transparent
                )
            )
            Box(
                modifier = modifier
                    .clip(shape)
                    .background(clearFill)
                    .border(BorderStroke(0.9.dp, Color.White.copy(alpha = 0.42f)), shape),
                content = content
            )
        }
    }
}

@Composable
fun rememberSheetGlassOpacity(): Float = (0.08f + LocalFrostOpacity.current * 0.92f).coerceIn(0.10f, 0.97f)

@Composable
fun rememberCardGlassOpacity(): Float = (0.04f + LocalFrostOpacity.current * 0.94f).coerceIn(0.06f, 0.95f)
