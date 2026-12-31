package com.glasslauncher.app.ui.theme

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import com.glasslauncher.app.data.GlassThemePreset
import java.io.File

/**
 * Renders either:
 * 1. The user's picked custom wallpaper photo (with adjustable dim scrim), OR
 * 2. The signature artistic canvas for the active Theme Studio preset, OR
 * 3. Completely transparent so the live Android system wallpaper shines through.
 */
@Composable
fun ThemeBackdrop(
    preset: GlassThemePreset,
    useThemeBackdrop: Boolean,
    customWallpaperPath: String? = null,
    wallpaperDim: Float = 0.28f,
    modifier: Modifier = Modifier
) {
    // 1. User-picked custom wallpaper image takes priority when set
    if (!customWallpaperPath.isNullOrBlank()) {
        val imageBitmap = remember(customWallpaperPath) {
            runCatching {
                val file = File(customWallpaperPath)
                if (file.exists()) {
                    BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                } else {
                    null
                }
            }.getOrNull()
        }
        if (imageBitmap != null) {
            Box(modifier = modifier.fillMaxSize()) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (wallpaperDim > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = wallpaperDim.coerceIn(0f, 0.80f)))
                    )
                }
            }
            return
        }
    }

    if (!useThemeBackdrop || preset == GlassThemePreset.WALLPAPER_GLASS) {
        return
    }

    when (preset) {
        GlassThemePreset.OBSIDIAN_MONO -> {
            // Image 1 exact feel: smooth matte charcoal top fading into deep obsidian black
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xFF232323),
                                0.35f to Color(0xFF171717),
                                0.72f to Color(0xFF0E0E0E),
                                1.0f to Color(0xFF070707)
                            )
                        )
                    )
            )
        }

        GlassThemePreset.SAKURA_INK -> {
            // Image 2 inspired: soft ivory-to-blush gradient + delicate dark espresso botanical stems
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xFFFAF1EE),
                                0.48f to Color(0xFFF6DDD6),
                                1.0f to Color(0xFFF2CFC6)
                            )
                        )
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val ink = Color(0xFF361A15)
                    val w = size.width
                    val h = size.height

                    // Tall right botanical stem
                    val stem1 = Path().apply {
                        moveTo(w * 0.72f, h)
                        cubicTo(w * 0.68f, h * 0.72f, w * 0.76f, h * 0.45f, w * 0.80f, h * 0.28f)
                    }
                    drawPath(stem1, color = ink, style = Stroke(width = w * 0.018f, cap = StrokeCap.Round))

                    // Second slender stem
                    val stem2 = Path().apply {
                        moveTo(w * 0.61f, h)
                        cubicTo(w * 0.66f, h * 0.78f, w * 0.59f, h * 0.52f, w * 0.65f, h * 0.37f)
                    }
                    drawPath(stem2, color = ink, style = Stroke(width = w * 0.012f, cap = StrokeCap.Round))

                    // Delicate stylized ink poppy petals (upper bloom)
                    val bloom1Center = Offset(w * 0.79f, h * 0.26f)
                    for (i in -3..3) {
                        val petal = Path().apply {
                            moveTo(bloom1Center.x, bloom1Center.y + h * 0.025f)
                            quadraticTo(
                                bloom1Center.x + i * w * 0.055f,
                                bloom1Center.y - h * 0.075f,
                                bloom1Center.x + i * w * 0.032f,
                                bloom1Center.y - h * 0.015f
                            )
                        }
                        drawPath(petal, color = ink.copy(alpha = 0.85f), style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                    }

                    // Lower bloom petals
                    val bloom2Center = Offset(w * 0.64f, h * 0.36f)
                    for (i in -2..2) {
                        val petal = Path().apply {
                            moveTo(bloom2Center.x, bloom2Center.y + h * 0.02f)
                            quadraticTo(
                                bloom2Center.x + i * w * 0.048f,
                                bloom2Center.y - h * 0.055f,
                                bloom2Center.x + i * w * 0.026f,
                                bloom2Center.y - h * 0.01f
                            )
                        }
                        drawPath(petal, color = ink.copy(alpha = 0.82f), style = Stroke(width = 2.8f, cap = StrokeCap.Round))
                    }
                }
            }
        }

        GlassThemePreset.SUNSET_STREET -> {
            // Image 3 inspired: atmospheric dusk sky fading to warm sunset glow and deep silhouetted horizon
            Box(modifier = modifier.fillMaxSize()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Twilight-to-sunset sky gradient
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xFF1F4E6C),
                                0.36f to Color(0xFF47859B),
                                0.62f to Color(0xFFD99573),
                                0.78f to Color(0xFF3A2D36),
                                1.0f to Color(0xFF12151C)
                            )
                        )
                    )

                    // Warm sun glow near horizon
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFF6C28B).copy(alpha = 0.65f),
                                Color(0xFFE07A5F).copy(alpha = 0.25f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.64f, h * 0.68f),
                            radius = w * 0.55f
                        ),
                        center = Offset(w * 0.64f, h * 0.68f),
                        radius = w * 0.55f
                    )

                    // Minimalist silhouetted city skyline blocks
                    val silhouette = Color(0xFF141821).copy(alpha = 0.86f)
                    val leftBuildings = Path().apply {
                        moveTo(0f, h)
                        lineTo(0f, h * 0.42f)
                        lineTo(w * 0.24f, h * 0.48f)
                        lineTo(w * 0.24f, h * 0.62f)
                        lineTo(w * 0.42f, h * 0.66f)
                        lineTo(w * 0.42f, h * 0.78f)
                        lineTo(w * 0.52f, h * 0.80f)
                        lineTo(w * 0.52f, h)
                        close()
                    }
                    drawPath(leftBuildings, color = silhouette)

                    val rightBuildings = Path().apply {
                        moveTo(w, h)
                        lineTo(w, h * 0.56f)
                        lineTo(w * 0.76f, h * 0.62f)
                        lineTo(w * 0.76f, h * 0.76f)
                        lineTo(w * 0.68f, h * 0.78f)
                        lineTo(w * 0.68f, h)
                        close()
                    }
                    drawPath(rightBuildings, color = silhouette)

                    // Subtle dark scrim on left so app list is always crystal-clear
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color(0x880B0F17),
                                Color(0x330B0F17),
                                Color.Transparent
                            )
                        )
                    )
                }
            }
        }

        GlassThemePreset.COBALT_WAVE -> {
            // Deep indigo-to-cobalt glowing abstract waves (peeked left of Image 3)
            Box(modifier = modifier.fillMaxSize()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF060B28),
                                Color(0xFF0E1B5E),
                                Color(0xFF070C2B)
                            )
                        )
                    )

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF4F7BFF).copy(alpha = 0.68f),
                                Color(0xFF2846C4).copy(alpha = 0.25f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.88f, h * 0.36f),
                            radius = w * 0.75f
                        ),
                        center = Offset(w * 0.88f, h * 0.36f),
                        radius = w * 0.75f
                    )

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF7B9DFF).copy(alpha = 0.45f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.15f, h * 0.78f),
                            radius = w * 0.65f
                        ),
                        center = Offset(w * 0.15f, h * 0.78f),
                        radius = w * 0.65f
                    )
                }
            }
        }

        GlassThemePreset.PAPER_MINIMAL -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFFAF9F7),
                                Color(0xFFF0EFEC),
                                Color(0xFFEAE9E6)
                            )
                        )
                    )
            )
        }

        GlassThemePreset.WALLPAPER_GLASS -> Unit
    }
}
