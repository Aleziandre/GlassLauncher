package com.glasslauncher.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.glasslauncher.app.BuildConfig
import com.glasslauncher.app.data.AppAlignment
import com.glasslauncher.app.data.AppSortOrder
import com.glasslauncher.app.data.GlassThemePreset
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.data.LauncherSettings
import com.glasslauncher.app.data.UpdateCheckResult
import com.glasslauncher.app.data.UpdateChecker
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FrostSettingsPopover(
    settings: LauncherSettings,
    hiddenApps: List<InstalledApp>,
    hasNotificationAccess: Boolean,
    onDismiss: () -> Unit,
    onOpacityChange: (Float) -> Unit,
    onThemeChange: (GlassThemePreset) -> Unit,
    onSurfaceEffectChange: (com.glasslauncher.app.data.SurfaceEffect) -> Unit,
    onIconSizeChange: (com.glasslauncher.app.data.IconSizeOption) -> Unit,
    onAlignmentChange: (AppAlignment) -> Unit,
    onSortOrderChange: (AppSortOrder) -> Unit,
    onShowAllAppIconsChange: (Boolean) -> Unit,
    onUnhideApp: (String) -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    val palette = LocalGlassPalette.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onDismiss)
            .padding(horizontal = 20.dp, vertical = 56.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false, onClick = {}),
            shape = RoundedCornerShape(28.dp),
            baseTint = palette.dialogBaseTint,
            opacity = 0.94f,
            cornerRadiusHint = 28.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Frost & Theme",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryTextOnCard
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close frost settings",
                            tint = palette.primaryTextOnCard
                        )
                    }
                }

                // Frost Opacity Slider
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Glass Opacity",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.primaryTextOnCard
                        )
                        Text(
                            text = "${(settings.frostOpacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryTextOnCard
                        )
                    }
                    Slider(
                        value = settings.frostOpacity,
                        onValueChange = onOpacityChange,
                        valueRange = 0.10f..0.95f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.secondaryTextOnCard.copy(alpha = 0.25f)
                        )
                    )
                }

                // Surface Effect (Glass, Liquid Glass, Neumorphic, Full Frost, Pure Clear)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Surface Effect",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryTextOnCard
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.glasslauncher.app.data.SurfaceEffect.entries.forEach { effect ->
                            ChoicePill(
                                label = effect.displayName,
                                selected = settings.surfaceEffect == effect,
                                onClick = { onSurfaceEffectChange(effect) }
                            )
                        }
                    }
                }

                // Theme Presets
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Color Theme",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryTextOnCard
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassThemePreset.entries.forEach { preset ->
                            ChoicePill(
                                label = preset.displayName,
                                selected = settings.themePreset == preset,
                                onClick = { onThemeChange(preset) }
                            )
                        }
                    }
                }

                // Icon Size Selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Icon Size",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryTextOnCard
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.glasslauncher.app.data.IconSizeOption.entries.forEach { sizeOption ->
                            ChoicePill(
                                label = sizeOption.displayName,
                                selected = settings.iconSize == sizeOption,
                                onClick = { onIconSizeChange(sizeOption) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // App List Alignment
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "App List Alignment",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryTextOnCard
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppAlignment.entries.forEach { align ->
                            ChoicePill(
                                label = align.displayName,
                                selected = settings.appAlignment == align,
                                onClick = { onAlignmentChange(align) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Sort Order
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Sort Order",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryTextOnCard
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppSortOrder.entries.forEach { order ->
                            ChoicePill(
                                label = order.displayName,
                                selected = settings.sortOrder == order,
                                onClick = { onSortOrderChange(order) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Toggle Icons in All Apps
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Show icons in All Apps",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.primaryTextOnCard
                    )
                    Switch(
                        checked = settings.showAppIconsInAllApps,
                        onCheckedChange = onShowAllAppIconsChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent
                        )
                    )
                }

                if (!hasNotificationAccess) {
                    HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.2f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.accent.copy(alpha = 0.12f))
                            .clickable(onClick = onOpenNotificationSettings)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Notification Previews",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.primaryTextOnCard
                            )
                            Text(
                                text = "Tap to allow unread badges & long-press alerts",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryTextOnCard
                            )
                        }
                    }
                }

                if (hiddenApps.isNotEmpty()) {
                    HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.2f))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Hidden Apps (${hiddenApps.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryTextOnCard
                        )
                        hiddenApps.forEach { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onUnhideApp(app.packageName) }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.primaryTextOnCard
                                )
                                Icon(
                                    imageVector = Icons.Outlined.Visibility,
                                    contentDescription = "Unhide ${app.label}",
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // App Version & In-App Update Check
                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.2f))
                UpdateSection()
            }
        }
    }
}

@Composable
private fun UpdateSection() {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isChecking by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("v${BuildConfig.VERSION_NAME} · Tap to check for updates") }
    var downloadUrl by remember { mutableStateOf<String?>(null) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.accent.copy(alpha = 0.12f))
            .clickable(enabled = !isChecking) {
                val url = downloadUrl
                if (url != null) {
                    UpdateChecker.openDownloadUrl(context, url)
                } else {
                    isChecking = true
                    statusText = "Checking for updates..."
                    scope.launch {
                        when (val result = UpdateChecker.checkForUpdate(BuildConfig.VERSION_NAME)) {
                            is UpdateCheckResult.UpdateAvailable -> {
                                downloadUrl = result.apkDownloadUrl
                                statusText = "v${result.latestVersion} available · Tap to download APK"
                            }
                            is UpdateCheckResult.UpToDate -> {
                                statusText = "Up to date (v${result.currentVersion})"
                            }
                            is UpdateCheckResult.Error -> {
                                statusText = result.message
                            }
                        }
                        isChecking = false
                    }
                }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (downloadUrl != null) "Download Update" else "Check for Updates",
                style = MaterialTheme.typography.labelLarge,
                color = palette.primaryTextOnCard
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondaryTextOnCard
            )
        }
        Icon(
            imageVector = Icons.Outlined.SystemUpdate,
            contentDescription = "Check for updates",
            tint = palette.accent,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                if (selected) palette.accent
                else palette.secondaryTextOnCard.copy(alpha = 0.14f)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) palette.onAccent else palette.primaryTextOnCard
        )
    }
}
