package com.glasslauncher.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Reusable frosted glass container inspired by iOS translucent glass UI.
 * Combines a configurable translucent tint, subtle vertical frost sheen gradient,
 * and a crisp specular rim border.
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
    content: @Composable BoxScope.() -> Unit
) {
    val clampedOpacity = opacity.coerceIn(0.10f, 0.95f)
    val frostGradient = Brush.verticalGradient(
        colors = listOf(
            topHighlight.copy(alpha = (topHighlight.alpha * 0.65f).coerceAtMost(0.45f)),
            baseTint.copy(alpha = clampedOpacity),
            baseTint.copy(alpha = (clampedOpacity + 0.08f).coerceAtMost(0.95f))
        )
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(frostGradient)
            .border(
                border = BorderStroke(borderWidth, borderColor),
                shape = shape
            ),
        content = content
    )
}
