package com.glasslauncher.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BubbleChart
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import com.glasslauncher.app.ui.theme.rememberSheetGlassOpacity

/**
 * Frosted quick-options sheet opened by pressing & holding the top breathing area on Home.
 */
@Composable
fun TopAreaOptionsDialog(
    floatingBubbleEnabled: Boolean,
    hasCustomWallpaper: Boolean,
    hiddenAppCount: Int,
    onDismiss: () -> Unit,
    onPickWallpaperImage: () -> Unit,
    onOpenSystemWallpaperPicker: () -> Unit,
    onClearCustomWallpaper: () -> Unit,
    onOpenThemeStudio: () -> Unit,
    onOpenHiddenSpace: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleFloatingBubble: () -> Unit,
    onOpenWidgets: () -> Unit
) {
    val palette = LocalGlassPalette.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onDismiss)
            .padding(horizontal = 20.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false, onClick = {}),
            shape = RoundedCornerShape(28.dp),
            baseTint = palette.dialogBaseTint,
            opacity = rememberSheetGlassOpacity(),
            cornerRadiusHint = 28.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Home Options",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryTextOnCard
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close home options",
                            tint = palette.primaryTextOnCard
                        )
                    }
                }

                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.2f))

                TopOptionRow(
                    icon = Icons.Outlined.Image,
                    title = "Pick Wallpaper Photo",
                    subtitle = "Choose any photo from your gallery",
                    onClick = {
                        onDismiss()
                        onPickWallpaperImage()
                    }
                )

                TopOptionRow(
                    icon = Icons.Outlined.Wallpaper,
                    title = "System Wallpaper Picker",
                    subtitle = if (hasCustomWallpaper) "Clear photo & pick Android / live wallpaper" else "Choose Android or live wallpaper",
                    onClick = {
                        onDismiss()
                        if (hasCustomWallpaper) onClearCustomWallpaper()
                        onOpenSystemWallpaperPicker()
                    }
                )

                TopOptionRow(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "Theme Studio",
                    subtitle = "Browse monochrome & glass themes",
                    onClick = {
                        onDismiss()
                        onOpenThemeStudio()
                    }
                )

                TopOptionRow(
                    icon = Icons.Outlined.Lock,
                    title = "Hidden Space ($hiddenAppCount)",
                    subtitle = "Private apps vault (also double-tap above Notes)",
                    onClick = {
                        onDismiss()
                        onOpenHiddenSpace()
                    }
                )

                TopOptionRow(
                    icon = Icons.Outlined.BubbleChart,
                    title = if (floatingBubbleEnabled) "Turn Off Floating Dial" else "Turn On Floating Dial",
                    subtitle = "Quick control dial & radial shortcuts over any app",
                    onClick = {
                        onDismiss()
                        onToggleFloatingBubble()
                    }
                )

                TopOptionRow(
                    icon = Icons.Outlined.Widgets,
                    title = "Widgets Grid",
                    subtitle = "Arrange & resize widgets side-by-side",
                    onClick = {
                        onDismiss()
                        onOpenWidgets()
                    }
                )

                TopOptionRow(
                    icon = Icons.Outlined.Settings,
                    title = "Launcher Settings",
                    subtitle = "Clocks, fonts, gestures, permissions & backup",
                    onClick = {
                        onDismiss()
                        onOpenSettings()
                    }
                )
            }
        }
    }
}

@Composable
private fun TopOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.primaryTextOnCard
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondaryTextOnCard
            )
        }
    }
}
