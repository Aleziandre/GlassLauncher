package com.glasslauncher.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glasslauncher.app.data.AppAlignment
import com.glasslauncher.app.data.ClockStyle
import com.glasslauncher.app.data.FontStyleOption
import com.glasslauncher.app.data.GlassThemePreset
import com.glasslauncher.app.data.IconStyleOption
import com.glasslauncher.app.ui.components.CustomLauncherClock
import com.glasslauncher.app.ui.theme.ThemeBackdrop
import com.glasslauncher.app.ui.theme.toPalette
import com.glasslauncher.app.ui.theme.toTypography
import kotlin.math.absoluteValue

private data class ThemePreviewSpec(
    val preset: GlassThemePreset,
    val clockStyle: ClockStyle,
    val clockAlignment: AppAlignment,
    val fontStyle: FontStyleOption,
    val iconStyle: IconStyleOption
)

private val previewSpecs = listOf(
    ThemePreviewSpec(
        preset = GlassThemePreset.OBSIDIAN_MONO,
        clockStyle = ClockStyle.SPLIT_DAY,
        clockAlignment = AppAlignment.CENTER,
        fontStyle = FontStyleOption.GEOMETRIC,
        iconStyle = IconStyleOption.MONO_LINE
    ),
    ThemePreviewSpec(
        preset = GlassThemePreset.SAKURA_INK,
        clockStyle = ClockStyle.MINIMAL_CLASSIC,
        clockAlignment = AppAlignment.LEFT,
        fontStyle = FontStyleOption.SOFT_ROUNDED,
        iconStyle = IconStyleOption.MONO_LINE
    ),
    ThemePreviewSpec(
        preset = GlassThemePreset.SUNSET_STREET,
        clockStyle = ClockStyle.CHUNKY_RETRO,
        clockAlignment = AppAlignment.LEFT,
        fontStyle = FontStyleOption.BOLD_DISPLAY,
        iconStyle = IconStyleOption.TINTED_BADGE
    ),
    ThemePreviewSpec(
        preset = GlassThemePreset.COBALT_WAVE,
        clockStyle = ClockStyle.STACKED_ARCH,
        clockAlignment = AppAlignment.LEFT,
        fontStyle = FontStyleOption.EDITORIAL_SERIF,
        iconStyle = IconStyleOption.MONO_LINE
    ),
    ThemePreviewSpec(
        preset = GlassThemePreset.PAPER_MINIMAL,
        clockStyle = ClockStyle.SPLIT_DAY,
        clockAlignment = AppAlignment.CENTER,
        fontStyle = FontStyleOption.MONO_TECH,
        iconStyle = IconStyleOption.MONO_LINE
    ),
    ThemePreviewSpec(
        preset = GlassThemePreset.WALLPAPER_GLASS,
        clockStyle = ClockStyle.ANALOG_HAIRLINE,
        clockAlignment = AppAlignment.CENTER,
        fontStyle = FontStyleOption.THIN_MINIMAL,
        iconStyle = IconStyleOption.TINTED_BADGE
    )
)

private val samplePreviewApps: List<Pair<ImageVector, String>> = listOf(
    Icons.Outlined.ChatBubbleOutline to "WhatsApp",
    Icons.Outlined.PlayArrow to "YouTube",
    Icons.Outlined.MusicNote to "Spotify",
    Icons.Outlined.PhotoCamera to "Instagram",
    Icons.Outlined.Call to "Phone",
    Icons.Outlined.PhotoLibrary to "Photos",
    Icons.Outlined.Email to "Gmail",
    Icons.Outlined.Place to "Maps"
)

/**
 * Full-screen Theme Studio gallery modeled after the reference carousel:
 * - Circular top-left back button + top-right Customize studio button
 * - Peek-enabled horizontal carousel of live phone theme cards
 * - Bottom centered "✓ Apply theme" pill button
 */
@Composable
fun ThemeStudioScreen(
    currentPreset: GlassThemePreset,
    onApplyTheme: (GlassThemePreset) -> Unit,
    onOpenCustomize: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val initialIdx = previewSpecs.indexOfFirst { it.preset == currentPreset }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialIdx, pageCount = { previewSpecs.size })
    val focusedSpec = previewSpecs[pagerState.currentPage]
    val focusedPalette = focusedSpec.preset.toPalette()

    val pillBg = if (focusedSpec.preset == GlassThemePreset.OBSIDIAN_MONO || focusedSpec.preset == GlassThemePreset.PAPER_MINIMAL) {
        Color(0xFFEAEAEA)
    } else if (focusedSpec.preset == GlassThemePreset.COBALT_WAVE) {
        Color(0xFFD6E2FF)
    } else {
        Color(0xFFD9C3BE)
    }
    val pillFg = Color(0xFF1F1A19)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF3E3C3C),
                        Color(0xFF282729),
                        Color(0xFF19191C)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Back circle + Customize pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = pillFg,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Theme title in center
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = focusedSpec.preset.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = focusedSpec.preset.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                        .clickable(onClick = onOpenCustomize)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "Customize",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Studio",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }

            // Center Carousel of Phone Preview Cards with Side Peek
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = 50.dp),
                pageSpacing = 18.dp,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                val spec = previewSpecs[page]
                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                    .absoluteValue.coerceIn(0f, 1f)
                val scale = 1f - (pageOffset * 0.08f)
                val alpha = 1f - (pageOffset * 0.28f)

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    ThemePhonePreviewCard(
                        spec = spec,
                        isActive = spec.preset == currentPreset,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.49f)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                this.alpha = alpha
                            }
                    )
                }
            }

            // Bottom Apply Theme pill + subtle customize hint
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(pillBg)
                        .clickable {
                            onApplyTheme(focusedSpec.preset)
                            onClose()
                        }
                        .padding(horizontal = 28.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = pillFg,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (focusedSpec.preset == currentPreset) "Applied · Re-apply" else "Apply theme",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = pillFg
                        )
                    }
                }

                // Page dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    previewSpecs.forEachIndexed { idx, _ ->
                        Box(
                            modifier = Modifier
                                .height(5.dp)
                                .width(if (idx == pagerState.currentPage) 18.dp else 5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx == pagerState.currentPage) pillBg
                                    else Color.White.copy(alpha = 0.28f)
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePhonePreviewCard(
    spec: ThemePreviewSpec,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = spec.preset.toPalette()
    val typo = spec.fontStyle.toTypography()
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .shadow(18.dp, shape)
            .clip(shape)
            .background(
                if (spec.preset == GlassThemePreset.WALLPAPER_GLASS) {
                    Brush.linearGradient(
                        listOf(Color(0xFF1F3834), Color(0xFF121C1B), Color(0xFF28201E))
                    )
                } else {
                    Brush.linearGradient(listOf(palette.sheetBaseTint, palette.sheetBaseTint))
                }
            )
            .then(
                if (isActive) {
                    Modifier.border(1.5.dp, Color.White.copy(alpha = 0.55f), shape)
                } else {
                    Modifier.border(0.75.dp, Color.White.copy(alpha = 0.14f), shape)
                }
            )
    ) {
        // Real theme backdrop art
        ThemeBackdrop(
            preset = spec.preset,
            useThemeBackdrop = spec.preset != GlassThemePreset.WALLPAPER_GLASS,
            modifier = Modifier.fillMaxSize()
        )

        // Miniature Home content preview
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            CustomLauncherClock(
                clockStyle = spec.clockStyle,
                clockScale = 0.58f,
                alignment = spec.clockAlignment,
                showBattery = true,
                fontStyle = spec.fontStyle,
                textColor = palette.wallpaperOverlayText,
                previewMode = true
            )

            Spacer(modifier = Modifier.height(6.dp))

            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                samplePreviewApps.forEach { (iconVec, name) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        when (spec.iconStyle) {
                            IconStyleOption.TINTED_BADGE -> {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(palette.iconBadgeBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = iconVec,
                                        contentDescription = null,
                                        tint = palette.iconBadgeFg,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                            else -> {
                                Icon(
                                    imageVector = iconVec,
                                    contentDescription = null,
                                    tint = palette.iconTint,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Text(
                            text = name,
                            style = typo.bodyMedium.copy(fontSize = 11.sp),
                            color = palette.primaryTextOnSheet
                        )
                    }
                }
            }
        }
    }
}
