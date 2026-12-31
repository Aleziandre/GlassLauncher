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
import androidx.compose.material.icons.outlined.Palette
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
import com.glasslauncher.app.data.ClockStyle
import com.glasslauncher.app.data.FontStyleOption
import com.glasslauncher.app.data.IconSizeOption
import com.glasslauncher.app.data.IconStyleOption
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.data.LauncherSettings
import com.glasslauncher.app.data.SurfaceEffect
import com.glasslauncher.app.data.UpdateCheckResult
import com.glasslauncher.app.data.UpdateChecker
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Detailed Customization Studio panel for fine-tuning Clock design/size/alignment,
 * Fonts, Icon style & size, Surface Effects, Frost Opacity, Wallpaper vs Theme Backdrop,
 * Hidden Apps, and in-app Updates.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FrostSettingsPopover(
    settings: LauncherSettings,
    hiddenApps: List<InstalledApp>,
    hasNotificationAccess: Boolean,
    onDismiss: () -> Unit,
    onOpenThemeGallery: () -> Unit,
    onUseThemeBackdropChange: (Boolean) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onSurfaceEffectChange: (SurfaceEffect) -> Unit,
    onClockStyleChange: (ClockStyle) -> Unit,
    onClockScaleChange: (Float) -> Unit,
    onClockAlignmentChange: (AppAlignment) -> Unit,
    onShowBatteryInClockChange: (Boolean) -> Unit,
    onTopSpaceFractionChange: (Float) -> Unit,
    onFontStyleChange: (FontStyleOption) -> Unit,
    onIconStyleChange: (IconStyleOption) -> Unit,
    onIconSizeChange: (IconSizeOption) -> Unit,
    onAlignmentChange: (AppAlignment) -> Unit,
    onSortOrderChange: (AppSortOrder) -> Unit,
    onUnhideApp: (String) -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    val palette = LocalGlassPalette.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onDismiss)
            .padding(horizontal = 18.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false, onClick = {}),
            shape = RoundedCornerShape(28.dp),
            baseTint = palette.dialogBaseTint,
            opacity = 0.96f,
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
                        text = "Customize Studio",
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
                            contentDescription = "Close customize studio",
                            tint = palette.primaryTextOnCard
                        )
                    }
                }

                // Quick jump to Full-Screen Theme Gallery Carousel
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.accent.copy(alpha = 0.14f))
                        .clickable {
                            onDismiss()
                            onOpenThemeGallery()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Browse Theme Gallery",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryTextOnCard
                        )
                        Text(
                            text = "Current: ${settings.themePreset.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryTextOnCard
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // CLOCK DESIGN & SIZE
                SectionLabel("Clock Design")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClockStyle.entries.forEach { style ->
                        ChoicePill(
                            label = style.displayName,
                            selected = settings.clockStyle == style,
                            onClick = { onClockStyleChange(style) }
                        )
                    }
                }

                SliderRow(
                    label = "Clock Size",
                    valueText = "${(settings.clockScale * 100).roundToInt()}%",
                    value = settings.clockScale,
                    range = 0.70f..1.45f,
                    onValueChange = onClockScaleChange
                )

                SectionLabel("Clock Alignment")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppAlignment.entries.forEach { align ->
                        ChoicePill(
                            label = align.displayName,
                            selected = settings.clockAlignment == align,
                            onClick = { onClockAlignmentChange(align) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                ToggleRow(
                    label = "Show battery % in clock",
                    checked = settings.showBatteryInClock,
                    onCheckedChange = onShowBatteryInClockChange
                )

                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.2f))

                // FONT FAMILY
                SectionLabel("Font Style")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FontStyleOption.entries.forEach { font ->
                        ChoicePill(
                            label = font.displayName,
                            selected = settings.fontStyle == font,
                            onClick = { onFontStyleChange(font) }
                        )
                    }
                }

                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.2f))

                // ICON STYLE & SIZE
                SectionLabel("Icon Style")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconStyleOption.entries.forEach { style ->
                        ChoicePill(
                            label = style.displayName,
                            selected = settings.iconStyle == style,
                            onClick = { onIconStyleChange(style) }
                        )
                    }
                }

                SectionLabel("Icon Size")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconSizeOption.entries.forEach { sizeOption ->
                        ChoicePill(
                            label = sizeOption.displayName,
                            selected = settings.iconSize == sizeOption,
                            onClick = { onIconSizeChange(sizeOption) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.2f))

                // SURFACE EFFECTS, BACKDROP & OPACITY
                ToggleRow(
                    label = "Use theme art backdrop (off = system wallpaper)",
                    checked = settings.useThemeBackdrop,
                    onCheckedChange = onUseThemeBackdropChange
                )

                SectionLabel("Surface Effect")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SurfaceEffect.entries.forEach { effect ->
                        ChoicePill(
                            label = effect.displayName,
                            selected = settings.surfaceEffect == effect,
                            onClick = { onSurfaceEffectChange(effect) }
                        )
                    }
                }

                SliderRow(
                    label = "Glass / Frost Opacity",
                    valueText = "${(settings.frostOpacity * 100).roundToInt()}%",
                    value = settings.frostOpacity,
                    range = 0.10f..0.95f,
                    onValueChange = onOpacityChange
                )

                SliderRow(
                    label = "Top Breathing Space",
                    valueText = "${(settings.topSpaceFraction * 100).roundToInt()}%",
                    value = settings.topSpaceFraction,
                    range = 0.18f..0.70f,
                    onValueChange = onTopSpaceFractionChange
                )

                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.2f))

                // APP LIST ALIGNMENT & SORT
                SectionLabel("App List Alignment")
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

                SectionLabel("Sort Order")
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
                        SectionLabel("Hidden Apps (${hiddenApps.size})")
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

                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.2f))
                UpdateSection()
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val palette = LocalGlassPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = palette.secondaryTextOnCard
    )
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.primaryTextOnCard,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent
            )
        )
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val palette = LocalGlassPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.primaryTextOnCard
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondaryTextOnCard
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.secondaryTextOnCard.copy(alpha = 0.25f)
            )
        )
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
            .padding(horizontal = 13.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) palette.onAccent else palette.primaryTextOnCard
        )
    }
}
