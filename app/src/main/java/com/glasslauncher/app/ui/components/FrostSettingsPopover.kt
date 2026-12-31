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
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.glasslauncher.app.data.HapticStrength
import com.glasslauncher.app.data.IconSizeOption
import com.glasslauncher.app.data.IconStyleOption
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.data.LauncherSettings
import com.glasslauncher.app.data.QuickActionType
import com.glasslauncher.app.data.RowDensityOption
import com.glasslauncher.app.data.SurfaceEffect
import com.glasslauncher.app.data.SwipeDownAction
import com.glasslauncher.app.data.UpdateCheckResult
import com.glasslauncher.app.data.UpdateChecker
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Full Customize Studio with dedicated sections for:
 * - Theme Gallery & Backdrop / Surface Effects
 * - One-Handed Ergonomics (Thumb-Zone Rail Height/Position, Left-Handed Mode, Gestures, Bottom-Anchored Favorites)
 * - Accessibility (Label Scale, Row Density, Smart Contrast Protection, Reduced Motion, Haptic Strength)
 * - Custom Clock, Fonts, Icons
 * - Smart Features (Inline Notifications, Auto-Launch Search, Calendar Next-Up, Now Playing, Folders)
 * - Backup & Restore (JSON Export/Import) and In-App Updates
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FrostSettingsPopover(
    settings: LauncherSettings,
    hiddenApps: List<InstalledApp>,
    hasNotificationAccess: Boolean,
    hasCalendarPermission: Boolean,
    backupStatusMessage: String?,
    onDismiss: () -> Unit,
    onOpenThemeGallery: () -> Unit,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onUnhideApp: (String) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val palette = LocalGlassPalette.current
    var newFolderName by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onDismiss)
            .padding(horizontal = 16.dp, vertical = 42.dp),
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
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

                // Theme Gallery Button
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
                            text = "Active: ${settings.themePreset.displayName}",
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

                // ==========================================
                // 1. ONE-HANDED ERGONOMICS & GESTURES
                // ==========================================
                GroupHeader("ONE-HANDED ERGONOMICS")

                SliderRow(
                    label = "Alphabet Slider Height (Thumb Reach)",
                    valueText = "${(settings.alphabetRailHeightFraction * 100).roundToInt()}%",
                    value = settings.alphabetRailHeightFraction,
                    range = 0.34f..0.78f,
                    onValueChange = { v -> onUpdateSettings { it.copy(alphabetRailHeightFraction = v) } }
                )

                SliderRow(
                    label = "Alphabet Slider Bottom Offset",
                    valueText = "${settings.alphabetRailBottomOffsetDp}dp",
                    value = settings.alphabetRailBottomOffsetDp.toFloat(),
                    range = 8f..120f,
                    onValueChange = { v -> onUpdateSettings { it.copy(alphabetRailBottomOffsetDp = v.roundToInt()) } }
                )

                ToggleRow(
                    label = "Left-handed mode (flip slider to left edge)",
                    checked = settings.leftHandedMode,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(leftHandedMode = v) } }
                )

                ToggleRow(
                    label = "Bottom-anchor favorites (thumb zone)",
                    checked = settings.bottomAnchorFavorites,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(bottomAnchorFavorites = v) } }
                )

                SectionLabel("Bottom-Corner Quick Button")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionType.entries.forEach { action ->
                        ChoicePill(
                            label = action.displayName,
                            selected = settings.bottomQuickAction == action,
                            onClick = { onUpdateSettings { it.copy(bottomQuickAction = action) } }
                        )
                    }
                }

                SectionLabel("Swipe Down Gesture")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SwipeDownAction.entries.forEach { action ->
                        ChoicePill(
                            label = action.displayName,
                            selected = settings.swipeDownAction == action,
                            onClick = { onUpdateSettings { it.copy(swipeDownAction = action) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                SectionLabel("Double-Tap Empty Space")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionType.entries.forEach { action ->
                        ChoicePill(
                            label = action.displayName,
                            selected = settings.doubleTapAction == action,
                            onClick = { onUpdateSettings { it.copy(doubleTapAction = action) } }
                        )
                    }
                }

                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.2f))

                // ==========================================
                // 2. ACCESSIBILITY (VISUAL, MOTOR & MOTION)
                // ==========================================
                GroupHeader("ACCESSIBILITY")

                SliderRow(
                    label = "App Label Text Size",
                    valueText = "${(settings.labelScale * 100).roundToInt()}%",
                    value = settings.labelScale,
                    range = 0.85f..1.40f,
                    onValueChange = { v -> onUpdateSettings { it.copy(labelScale = v) } }
                )

                SectionLabel("Row Touch Target Density")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RowDensityOption.entries.forEach { density ->
                        ChoicePill(
                            label = density.displayName,
                            selected = settings.rowDensity == density,
                            onClick = { onUpdateSettings { it.copy(rowDensity = density) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                ToggleRow(
                    label = "Smart contrast protection (shadow & scrim)",
                    checked = settings.contrastProtection,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(contrastProtection = v) } }
                )

                ToggleRow(
                    label = "Reduced motion (disable wave & zoom animations)",
                    checked = settings.reducedMotion,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(reducedMotion = v) } }
                )

                SectionLabel("Haptic / Vibration Feedback")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HapticStrength.entries.forEach { strength ->
                        ChoicePill(
                            label = strength.displayName,
                            selected = settings.hapticStrength == strength,
                            onClick = { onUpdateSettings { it.copy(hapticStrength = strength) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.2f))

                // ==========================================
                // 3. CLOCK, FONTS & ICONS
                // ==========================================
                GroupHeader("CLOCK, FONTS & ICONS")

                SectionLabel("Clock Design")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClockStyle.entries.forEach { style ->
                        ChoicePill(
                            label = style.displayName,
                            selected = settings.clockStyle == style,
                            onClick = { onUpdateSettings { it.copy(clockStyle = style) } }
                        )
                    }
                }

                SliderRow(
                    label = "Clock Size",
                    valueText = "${(settings.clockScale * 100).roundToInt()}%",
                    value = settings.clockScale,
                    range = 0.70f..1.45f,
                    onValueChange = { v -> onUpdateSettings { it.copy(clockScale = v) } }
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
                            onClick = { onUpdateSettings { it.copy(clockAlignment = align) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                ToggleRow(
                    label = "Show battery % in clock",
                    checked = settings.showBatteryInClock,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showBatteryInClock = v) } }
                )

                SectionLabel("Font Style")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FontStyleOption.entries.forEach { font ->
                        ChoicePill(
                            label = font.displayName,
                            selected = settings.fontStyle == font,
                            onClick = { onUpdateSettings { it.copy(fontStyle = font) } }
                        )
                    }
                }

                SectionLabel("Icon Style")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconStyleOption.entries.forEach { style ->
                        ChoicePill(
                            label = style.displayName,
                            selected = settings.iconStyle == style,
                            onClick = { onUpdateSettings { it.copy(iconStyle = style) } }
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
                            onClick = { onUpdateSettings { it.copy(iconSize = sizeOption) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                ToggleRow(
                    label = "Use theme art backdrop (off = system wallpaper)",
                    checked = settings.useThemeBackdrop,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(useThemeBackdrop = v) } }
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
                            onClick = { onUpdateSettings { it.copy(surfaceEffect = effect) } }
                        )
                    }
                }

                SliderRow(
                    label = "Glass / Frost Opacity",
                    valueText = "${(settings.frostOpacity * 100).roundToInt()}%",
                    value = settings.frostOpacity,
                    range = 0.10f..0.95f,
                    onValueChange = { v -> onUpdateSettings { it.copy(frostOpacity = v) } }
                )

                SliderRow(
                    label = "Top Breathing Space",
                    valueText = "${(settings.topSpaceFraction * 100).roundToInt()}%",
                    value = settings.topSpaceFraction,
                    range = 0.18f..0.70f,
                    onValueChange = { v -> onUpdateSettings { it.copy(topSpaceFraction = v) } }
                )

                SectionLabel("App List Alignment & Sort")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppAlignment.entries.forEach { align ->
                        ChoicePill(
                            label = align.displayName,
                            selected = settings.appAlignment == align,
                            onClick = { onUpdateSettings { it.copy(appAlignment = align) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppSortOrder.entries.forEach { order ->
                        ChoicePill(
                            label = order.displayName,
                            selected = settings.sortOrder == order,
                            onClick = { onUpdateSettings { it.copy(sortOrder = order) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.2f))

                // ==========================================
                // 4. SMART PRODUCTIVITY & FOLDERS
                // ==========================================
                GroupHeader("SMART PRODUCTIVITY")

                ToggleRow(
                    label = "Inline notification previews (swipe right to clear)",
                    checked = settings.showInlineNotifications,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showInlineNotifications = v) } }
                )

                ToggleRow(
                    label = "Auto-launch when Search narrows to 1 app",
                    checked = settings.autoLaunchSingleSearchResult,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoLaunchSingleSearchResult = v) } }
                )

                ToggleRow(
                    label = "Show Now Playing bar on Home",
                    checked = settings.showMediaOnHome,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showMediaOnHome = v) } }
                )

                ToggleRow(
                    label = "Show next calendar event under clock",
                    checked = settings.showNextCalendarEvent,
                    onCheckedChange = { v ->
                        onUpdateSettings { it.copy(showNextCalendarEvent = v) }
                        if (v && !hasCalendarPermission) onRequestCalendarPermission()
                    }
                )

                if (!hasNotificationAccess) {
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
                                text = "Enable Notification & Media Access",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.primaryTextOnCard
                            )
                            Text(
                                text = "Required for inline notification previews & Now Playing",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryTextOnCard
                            )
                        }
                    }
                }

                // Minimal Folders Manager
                SectionLabel("App Folders (${settings.folders.size})")
                settings.folders.forEach { folder ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.secondaryTextOnCard.copy(alpha = 0.08f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${folder.name} (${folder.packageNames.size} apps)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.primaryTextOnCard
                        )
                        IconButton(
                            onClick = { onDeleteFolder(folder.id) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete folder ${folder.name}",
                                tint = palette.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        placeholder = { Text("Create folder (e.g. Work)...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (newFolderName.isNotBlank()) {
                                onCreateFolder(newFolderName)
                                newFolderName = ""
                            }
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CreateNewFolder,
                            contentDescription = "Create folder",
                            tint = palette.onAccent
                        )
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

                // ==========================================
                // 5. BACKUP & RESTORE + UPDATES
                // ==========================================
                GroupHeader("BACKUP & UPDATES")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.accent.copy(alpha = 0.14f))
                            .clickable(onClick = onExportBackup)
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileUpload,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = " Export JSON",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryTextOnCard
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.accent.copy(alpha = 0.14f))
                            .clickable(onClick = onImportBackup)
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = " Import JSON",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryTextOnCard
                        )
                    }
                }

                if (!backupStatusMessage.isNullOrBlank()) {
                    Text(
                        text = backupStatusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent
                    )
                }

                UpdateSection()
            }
        }
    }
}

@Composable
private fun GroupHeader(text: String) {
    val palette = LocalGlassPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = palette.accent
    )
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
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.onAccent else palette.primaryTextOnCard,
            maxLines = 1
        )
    }
}
