package com.glasslauncher.app.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glasslauncher.app.data.IconStyleOption
import com.glasslauncher.app.ui.theme.LocalGlassPalette

/**
 * Renders an installed Android app icon styled cleanly to match the active theme:
 * - MONO_LINE: Crisp monochrome white/ink icon (exact Image 1 & 2 minimal look)
 * - TINTED_BADGE: Theme-colored rounded squircle badge with contrasting glyph (exact Image 3 look)
 * - ORIGINAL_COLOR: Standard full-color Android app icon
 * - NONE: Hidden (text-only ultra-minimal list)
 */
@Composable
fun ThemedAppIcon(
    drawable: Drawable?,
    contentDescription: String?,
    iconStyle: IconStyleOption,
    size: Dp,
    modifier: Modifier = Modifier
) {
    if (iconStyle == IconStyleOption.NONE || drawable == null) return

    val palette = LocalGlassPalette.current
    val corner = (size.value * 0.28f).dp

    when (iconStyle) {
        IconStyleOption.ORIGINAL_COLOR -> {
            val bitmap = remember(drawable) { drawableToBitmap(drawable, preferForegroundOnly = false) }
            Image(
                bitmap = bitmap,
                contentDescription = contentDescription,
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(corner))
            )
        }

        IconStyleOption.MONO_LINE -> {
            val bitmap = remember(drawable) { drawableToBitmap(drawable, preferForegroundOnly = true) }
            val monoFilter = remember(palette.iconTint) {
                buildMonochromeTintFilter(palette.iconTint)
            }
            Box(
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(corner))
                    .border(
                        width = 1.dp,
                        color = palette.iconTint.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(corner)
                    )
                    .background(palette.iconTint.copy(alpha = 0.05f)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = bitmap,
                    contentDescription = contentDescription,
                    colorFilter = monoFilter,
                    modifier = Modifier
                        .size(size)
                        .padding((size.value * 0.14f).dp)
                )
            }
        }

        IconStyleOption.TINTED_BADGE -> {
            val bitmap = remember(drawable) { drawableToBitmap(drawable, preferForegroundOnly = true) }
            val fgFilter = remember(palette.iconBadgeFg) {
                buildMonochromeTintFilter(palette.iconBadgeFg)
            }
            Box(
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(corner))
                    .background(palette.iconBadgeBg),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = bitmap,
                    contentDescription = contentDescription,
                    colorFilter = fgFilter,
                    modifier = Modifier
                        .size(size)
                        .padding((size.value * 0.18f).dp)
                )
            }
        }

        IconStyleOption.NONE -> Unit
    }
}

private fun drawableToBitmap(drawable: Drawable, preferForegroundOnly: Boolean) = run {
    val targetDrawable: Drawable = if (
        preferForegroundOnly &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        drawable is AdaptiveIconDrawable
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && drawable.monochrome != null) {
            drawable.monochrome!!
        } else {
            drawable.foreground ?: drawable
        }
    } else {
        drawable
    }

    val sizePx = 128
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    targetDrawable.setBounds(0, 0, sizePx, sizePx)
    targetDrawable.draw(canvas)
    bmp.asImageBitmap()
}

private fun buildMonochromeTintFilter(targetColor: Color): ColorFilter {
    // Maps alpha-preserving luminance cleanly onto targetColor so adaptive & standard icons look monochrome
    val r = targetColor.red
    val g = targetColor.green
    val b = targetColor.blue
    val matrix = ColorMatrix(
        floatArrayOf(
            0f, 0f, 0f, 0f, r * 255f,
            0f, 0f, 0f, 0f, g * 255f,
            0f, 0f, 0f, 0f, b * 255f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    return ColorFilter.colorMatrix(matrix)
}
