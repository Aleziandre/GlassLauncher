package com.glasslauncher.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BubbleChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.WarningAmber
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.glasslauncher.app.BuildConfig
import com.glasslauncher.app.data.AppAlignment
import com.glasslauncher.app.data.AppSortOrder
import com.glasslauncher.app.data.ClockStyle
import com.glasslauncher.app.data.DialShortcutItem
import com.glasslauncher.app.data.DialShortcutKind
import com.glasslauncher.app.data.FontStyleOption
import com.glasslauncher.app.data.HapticStrength
import com.glasslauncher.app.data.IconSizeOption
import com.glasslauncher.app.data.IconStyleOption
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.data.LauncherSettings
import com.glasslauncher.app.data.QuickActionType
import com.glasslauncher.app.data.RecentAppTapMode
import com.glasslauncher.app.data.RowDensityOption
import com.glasslauncher.app.data.SurfaceEffect
import com.glasslauncher.app.data.SwipeDownAction
import com.glasslauncher.app.data.UpdateCheckResult
import com.glasslauncher.app.data.UpdateChecker
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import com.glasslauncher.app.ui.theme.rememberSheetGlassOpacity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

enum class SettingsCategory(val title: String, val icon: ImageVector) {
    APPEARANCE("Appearance", Icons.Outlined.Palette),
    CLOCK_FONTS("Clock & Fonts", Icons.Outlined.Schedule),
    GESTURES("One-Hand & Layout", Icons.Outlined.TouchApp),
    BUBBLE("Floating Dial", Icons.Outlined.BubbleChart),
    ACCESSIBILITY("Motion & Access", Icons.Outlined.AccessibilityNew),
    APPS("Apps & Folders", Icons.Outlined.Apps),
    PERMISSIONS("Permissions & System", Icons.Outlined.Security)
}

/**
 * Cleanly categorized Settings Studio organized into 7 focused tabs
 * so every feature is easy to find without endless scrolling.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FrostSettingsPopover(
    settings: LauncherSettings,
    allApps: List<InstalledApp>,
    hiddenApps: List<InstalledApp>,
    hasNotificationAccess: Boolean,
    hasCalendarPermission: Boolean,
    hasOverlayPermission: Boolean,
    hasWriteSettingsPermission: Boolean,
    backupStatusMessage: String?,
    initialCategory: SettingsCategory = SettingsCategory.APPEARANCE,
    onDismiss: () -> Unit,
    onOpenThemeGallery: () -> Unit,
    onOpenHiddenSpace: () -> Unit,
    onPickWallpaperImage: () -> Unit,
    onOpenSystemWallpaperPicker: () -> Unit,
    onClearCustomWallpaper: () -> Unit,
    onSyncWallpaperNow: (onDone: (Boolean) -> Unit) -> Unit,
    onToggleFloatingBubble: (Boolean) -> Unit,
    onUpdateFloatingBubbleOpacity: (Float) -> Unit,
    onAddDialShortcut: (DialShortcutItem) -> Unit,
    onRemoveDialShortcut: (String) -> Unit,
    onMoveDialShortcut: (String, Int) -> Unit,
    onResetDialShortcuts: () -> Unit,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onUnhideApp: (String) -> Unit,
    onOpenSelfAppInfo: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenWriteSettings: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val palette = LocalGlassPalette.current
    val contentScrollState = rememberScrollState()
    val scrollScope = rememberCoroutineScope()
    var activeCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var newFolderName by remember { mutableStateOf("") }
    var syncStatus by remember { mutableStateOf<String?>(null) }
    var showAddDialPicker by remember { mutableStateOf(false) }
    var dialPickerTab by remember { mutableStateOf(DialShortcutKind.NAVIGATION) }
    var dialAppQuery by remember { mutableStateOf("") }

    fun scrollFocusedFieldIntoView() {
        scrollScope.launch {
            delay(180L)
            contentScrollState.animateScrollTo(contentScrollState.maxValue)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .clickable(onClick = onDismiss)
            .padding(horizontal = 16.dp, vertical = 14.dp),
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
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Settings",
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
                            contentDescription = "Close settings",
                            tint = palette.primaryTextOnCard
                        )
                    }
                }

                // Clean Horizontally Scrollable Category Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsCategory.entries.forEach { category ->
                        val selected = category == activeCategory
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (selected) palette.accent
                                    else palette.secondaryTextOnCard.copy(alpha = 0.13f)
                                )
                                .clickable { activeCategory = category }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = category.icon,
                                contentDescription = null,
                                tint = if (selected) palette.onAccent else palette.primaryTextOnCard,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = category.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) palette.onAccent else palette.primaryTextOnCard
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.18f))

                // Active Category Content (auto-lifts cleanly above IME keyboard!)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(contentScrollState),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (activeCategory) {
                        SettingsCategory.APPEARANCE -> {
                            ActionCard(
                                icon = Icons.Outlined.Palette,
                                title = "Browse Theme Gallery",
                                subtitle = "Active: ${settings.themePreset.displayName}",
                                onClick = {
                                    onDismiss()
                                    onOpenThemeGallery()
                                }
                            )

                            SectionLabel("Wallpaper")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ActionPillButton(
                                    icon = Icons.Outlined.Image,
                                    label = "Pick Photo",
                                    onClick = onPickWallpaperImage,
                                    modifier = Modifier.weight(1f)
                                )
                                ActionPillButton(
                                    icon = Icons.Outlined.Wallpaper,
                                    label = "System Wallpaper",
                                    onClick = {
                                        onClearCustomWallpaper()
                                        onOpenSystemWallpaperPicker()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (!settings.customWallpaperPath.isNullOrBlank()) {
                                SliderRow(
                                    label = "Wallpaper Dim (for text contrast)",
                                    valueText = "${(settings.wallpaperDim * 100).roundToInt()}%",
                                    value = settings.wallpaperDim,
                                    range = 0f..0.75f,
                                    onValueChange = { v -> onUpdateSettings { it.copy(wallpaperDim = v) } }
                                )
                                ActionPillButton(
                                    icon = Icons.Outlined.DeleteOutline,
                                    label = "Clear Custom Photo Wallpaper",
                                    onClick = onClearCustomWallpaper,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            ToggleRow(
                                label = "Sync theme & photo to Android system wallpaper",
                                checked = settings.syncSystemWallpaper,
                                onCheckedChange = { v ->
                                    onUpdateSettings { it.copy(syncSystemWallpaper = v) }
                                    if (v) {
                                        syncStatus = "Syncing system wallpaper..."
                                        onSyncWallpaperNow { ok ->
                                            syncStatus = if (ok) "System wallpaper updated!" else "Could not update system wallpaper"
                                        }
                                    }
                                }
                            )

                            if (settings.syncSystemWallpaper) {
                                ToggleRow(
                                    label = "Also update Lock Screen wallpaper",
                                    checked = settings.syncLockScreenWallpaper,
                                    onCheckedChange = { v ->
                                        onUpdateSettings { it.copy(syncLockScreenWallpaper = v) }
                                    }
                                )

                                ActionPillButton(
                                    icon = Icons.Outlined.Wallpaper,
                                    label = "Sync System Wallpaper Now",
                                    onClick = {
                                        syncStatus = "Syncing system wallpaper..."
                                        onSyncWallpaperNow { ok ->
                                            syncStatus = if (ok) "System wallpaper updated!" else "Could not update system wallpaper"
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (syncStatus != null) {
                                    Text(
                                        text = syncStatus!!,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.accent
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

                            HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.16f))

                            SectionLabel("App Widgets Theme Adaptation")
                            ToggleRow(
                                label = "Auto-adapt added app widgets to launcher theme",
                                checked = settings.adaptAppWidgetsToTheme,
                                onCheckedChange = { v ->
                                    onUpdateSettings { it.copy(adaptAppWidgetsToTheme = v) }
                                }
                            )

                            if (settings.adaptAppWidgetsToTheme) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    com.glasslauncher.app.data.AppWidgetThemeMode.entries.forEach { mode ->
                                        ChoicePill(
                                            label = mode.displayName,
                                            selected = settings.appWidgetThemeMode == mode,
                                            onClick = {
                                                onUpdateSettings { it.copy(appWidgetThemeMode = mode) }
                                            }
                                        )
                                    }
                                }

                                Text(
                                    text = settings.appWidgetThemeMode.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondaryTextOnCard
                                )

                                ToggleRow(
                                    label = "Wrap adapted app widgets in frosted glass card",
                                    checked = settings.appWidgetGlassBackdrop,
                                    onCheckedChange = { v ->
                                        onUpdateSettings { it.copy(appWidgetGlassBackdrop = v) }
                                    }
                                )
                            }
                        }

                        SettingsCategory.CLOCK_FONTS -> {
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

                            ToggleRow(
                                label = "Show next calendar event under clock",
                                checked = settings.showNextCalendarEvent,
                                onCheckedChange = { v ->
                                    onUpdateSettings { it.copy(showNextCalendarEvent = v) }
                                    if (v && !hasCalendarPermission) onRequestCalendarPermission()
                                }
                            )

                            ToggleRow(
                                label = "Show Now Playing bar on Home",
                                checked = settings.showMediaOnHome,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(showMediaOnHome = v) } }
                            )

                            HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.16f))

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
                        }

                        SettingsCategory.GESTURES -> {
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

                            ToggleRow(
                                label = "Show quick tap shortcuts in top area",
                                checked = settings.showTopShortcuts,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(showTopShortcuts = v) } }
                            )

                            ToggleRow(
                                label = "Show A–Z letter headers above apps",
                                checked = settings.showAppSectionHeaders,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(showAppSectionHeaders = v) } }
                            )

                            SliderRow(
                                label = "Top Breathing Space",
                                valueText = "${(settings.topSpaceFraction * 100).roundToInt()}%",
                                value = settings.topSpaceFraction,
                                range = 0.18f..0.70f,
                                onValueChange = { v -> onUpdateSettings { it.copy(topSpaceFraction = v) } }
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

                            SectionLabel("Double-Tap Top Space")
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

                            HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.16f))

                            SectionLabel("Swipe Left → Right on App Row")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                com.glasslauncher.app.data.AppSwipeAction.entries.forEach { action ->
                                    ChoicePill(
                                        label = action.displayName,
                                        selected = settings.appSwipeRightAction == action,
                                        onClick = { onUpdateSettings { it.copy(appSwipeRightAction = action) } }
                                    )
                                }
                            }

                            SectionLabel("Swipe Right → Left on App Row")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                com.glasslauncher.app.data.AppSwipeAction.entries.forEach { action ->
                                    ChoicePill(
                                        label = action.displayName,
                                        selected = settings.appSwipeLeftAction == action,
                                        onClick = { onUpdateSettings { it.copy(appSwipeLeftAction = action) } }
                                    )
                                }
                            }

                            Text(
                                text = "Tip: Notification swipes only trigger on apps with active alerts—swiping anywhere else smoothly switches to Widgets or Notes.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryTextOnCard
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
                        }

                        SettingsCategory.BUBBLE -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.accent.copy(alpha = 0.10f))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Floating Control Dial (Theme-Matched)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.primaryTextOnCard
                                )
                                Text(
                                    text = "Tap the floating dial over any app for Volume, Brightness & Media. Press & hold to open the curved 90° Preset Dial — slide your finger out to activate, or release on center and tap any shortcut.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.secondaryTextOnCard
                                )
                            }

                            ToggleRow(
                                label = "Enable Floating Control Dial",
                                checked = settings.floatingBubbleEnabled,
                                onCheckedChange = onToggleFloatingBubble
                            )

                            SliderRow(
                                label = "Dial Opacity",
                                valueText = "${(settings.floatingBubbleOpacity * 100).roundToInt()}%",
                                value = settings.floatingBubbleOpacity,
                                range = 0.15f..1.0f,
                                onValueChange = onUpdateFloatingBubbleOpacity
                            )

                            HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.16f))

                            // Free-Floating App Bubbles (Leave floating anywhere like the shortcut bubble!)
                            SectionLabel("Floating App Bubbles")
                            Text(
                                text = "Pin apps from Home or Recent Apps as free-floating bubbles. Tap a bubble to jump straight back to that open app, press & hold for shortcuts & alerts, or drag to the bottom ✕ to remove.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryTextOnCard
                            )

                            ToggleRow(
                                label = "Snap floating app bubbles to screen edges",
                                checked = settings.snapAppBubblesToEdge,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(snapAppBubblesToEdge = v) } }
                            )

                            ToggleRow(
                                label = "Open bubbles in Pop-Up Window (off = switch to open app)",
                                checked = settings.openAppBubblesInPopup,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(openAppBubblesInPopup = v) } }
                            )

                            if (settings.openAppBubblesInPopup) {
                                val bubbleContext = LocalContext.current
                                val freeformEnabled = remember {
                                    bubbleContext.packageManager.hasSystemFeature(
                                        android.content.pm.PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT
                                    ) || runCatching {
                                        android.provider.Settings.Global.getInt(
                                            bubbleContext.contentResolver,
                                            "enable_freeform_support",
                                            0
                                        ) == 1
                                    }.getOrDefault(false)
                                }
                                PermissionStatusRow(
                                    title = "Freeform Pop-Up Windows",
                                    subtitle = if (freeformEnabled) {
                                        "Freeform Pop-Up Active · Underlying app stays visible"
                                    } else {
                                        "Enable Freeform Windows in Developer Options"
                                    },
                                    granted = freeformEnabled,
                                    onClick = {
                                        val devIntent = android.content.Intent(
                                            android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS
                                        ).apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
                                        runCatching { bubbleContext.startActivity(devIntent) }.onFailure {
                                            val fallback = android.content.Intent(
                                                android.provider.Settings.ACTION_SETTINGS
                                            ).apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
                                            runCatching { bubbleContext.startActivity(fallback) }
                                        }
                                    }
                                )
                            }

                            HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.16f))

                            // Floating Recent Apps Controls
                            SectionLabel("Floating Recent Apps")
                            ToggleRow(
                                label = "Show Recent Apps wedge in Quick Control Dial",
                                checked = settings.showRecentsInQuickDial,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(showRecentsInQuickDial = v) } }
                            )
                            ToggleRow(
                                label = "Press & hold recent apps for radial shortcuts, alerts & bubble",
                                checked = settings.floatingRecentsHoldOptions,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(floatingRecentsHoldOptions = v) } }
                            )
                            SliderRow(
                                label = "Max Recent Apps in Dial",
                                valueText = "${settings.floatingRecentsMaxCount} apps",
                                value = settings.floatingRecentsMaxCount.toFloat(),
                                range = 4f..10f,
                                onValueChange = { v ->
                                    onUpdateSettings { it.copy(floatingRecentsMaxCount = v.roundToInt().coerceIn(4, 10)) }
                                }
                            )
                            SectionLabel("Recent App Tap Action")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RecentAppTapMode.entries.forEach { tapMode ->
                                    ChoicePill(
                                        label = tapMode.displayName,
                                        selected = settings.floatingRecentsTapMode == tapMode,
                                        onClick = { onUpdateSettings { it.copy(floatingRecentsTapMode = tapMode) } },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.16f))

                            // Radial Preset Dial Shortcuts Manager (up to 10 slots — auto 2-ring arc above 5!)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SectionLabel("Preset Dial Shortcuts (${settings.dialShortcuts.size}/10)")
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(palette.secondaryTextOnCard.copy(alpha = 0.14f))
                                            .clickable(onClick = onResetDialShortcuts)
                                            .padding(horizontal = 9.dp, vertical = 5.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Refresh,
                                                contentDescription = "Reset defaults",
                                                tint = palette.secondaryTextOnCard,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "Reset",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.primaryTextOnCard
                                            )
                                        }
                                    }
                                    if (settings.dialShortcuts.size < 10) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(palette.accent)
                                                .clickable {
                                                    showAddDialPicker = !showAddDialPicker
                                                    if (showAddDialPicker) scrollFocusedFieldIntoView()
                                                }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Add,
                                                    contentDescription = "Add dial shortcut",
                                                    tint = palette.onAccent,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = if (showAddDialPicker) "Close" else "Add",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.onAccent
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (settings.dialShortcuts.size > 5) {
                                Text(
                                    text = "Dual-ring concentric arc active (${settings.dialShortcuts.size / 2} inner + ${settings.dialShortcuts.size - settings.dialShortcuts.size / 2} outer)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent
                                )
                            }

                            // Active Dial Slots (North -> West order)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                settings.dialShortcuts.forEachIndexed { idx, item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(palette.secondaryTextOnCard.copy(alpha = 0.09f))
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${idx + 1}. ${item.label}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.primaryTextOnCard
                                            )
                                            Text(
                                                text = item.kind.displayName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.secondaryTextOnCard
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { onMoveDialShortcut(item.id, -1) },
                                                enabled = idx > 0,
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.ArrowUpward,
                                                    contentDescription = "Move earlier on arc",
                                                    tint = palette.primaryTextOnCard.copy(alpha = if (idx > 0) 0.9f else 0.25f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onMoveDialShortcut(item.id, +1) },
                                                enabled = idx < settings.dialShortcuts.lastIndex,
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.ArrowDownward,
                                                    contentDescription = "Move later on arc",
                                                    tint = palette.primaryTextOnCard.copy(alpha = if (idx < settings.dialShortcuts.lastIndex) 0.9f else 0.25f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onRemoveDialShortcut(item.id) },
                                                enabled = settings.dialShortcuts.size > 1,
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Remove shortcut",
                                                    tint = palette.error.copy(alpha = if (settings.dialShortcuts.size > 1) 0.9f else 0.25f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Expandable 3-Tab Add Shortcut Picker (Navigation | Apps | Quick Tools)
                            if (showAddDialPicker && settings.dialShortcuts.size < 10) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.accent.copy(alpha = 0.08f))
                                        .border(0.75.dp, palette.accent.copy(alpha = 0.24f), RoundedCornerShape(14.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        DialShortcutKind.entries.forEach { tab ->
                                            ChoicePill(
                                                label = tab.displayName,
                                                selected = dialPickerTab == tab,
                                                onClick = { dialPickerTab = tab },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }

                                    when (dialPickerTab) {
                                        DialShortcutKind.NAVIGATION -> {
                                            val navOptions = listOf(
                                                "Home" to "HOME",
                                                "Widgets" to "WIDGETS",
                                                "Notes" to "NOTES",
                                                "Hidden" to "HIDDEN",
                                                "Search" to "SEARCH",
                                                "Themes" to "THEMES",
                                                "Settings" to "SETTINGS"
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                navOptions.forEach { (label, target) ->
                                                    ChoicePill(
                                                        label = "+ $label",
                                                        selected = false,
                                                        onClick = {
                                                            onAddDialShortcut(
                                                                DialShortcutItem(
                                                                    id = UUID.randomUUID().toString(),
                                                                    kind = DialShortcutKind.NAVIGATION,
                                                                    label = label,
                                                                    target = target
                                                                )
                                                            )
                                                            showAddDialPicker = false
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        DialShortcutKind.ACTION -> {
                                            val toolOptions = listOf(
                                                "Recents" to "RECENTS",
                                                "Gemini" to "GEMINI",
                                                "Lens" to "LENS",
                                                "Camera" to "CAMERA",
                                                "Music" to "PLAY_PAUSE",
                                                "Controls" to "CONTROLS",
                                                "Torch" to "TORCH",
                                                "Alerts" to "NOTIFICATIONS",
                                                "Mute" to "MUTE",
                                                "Rotate" to "ROTATE"
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                toolOptions.forEach { (label, target) ->
                                                    ChoicePill(
                                                        label = "+ $label",
                                                        selected = false,
                                                        onClick = {
                                                            onAddDialShortcut(
                                                                DialShortcutItem(
                                                                    id = UUID.randomUUID().toString(),
                                                                    kind = DialShortcutKind.ACTION,
                                                                    label = label,
                                                                    target = target
                                                                )
                                                            )
                                                            showAddDialPicker = false
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        DialShortcutKind.APP -> {
                                            OutlinedTextField(
                                                value = dialAppQuery,
                                                onValueChange = { dialAppQuery = it },
                                                placeholder = { Text("Search installed apps...") },
                                                trailingIcon = if (dialAppQuery.isNotEmpty()) {
                                                    {
                                                        IconButton(onClick = { dialAppQuery = "" }) {
                                                            Icon(
                                                                imageVector = Icons.Outlined.Close,
                                                                contentDescription = "Clear search",
                                                                tint = palette.secondaryTextOnCard
                                                            )
                                                        }
                                                    }
                                                } else null,
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .onFocusChanged { if (it.isFocused) scrollFocusedFieldIntoView() }
                                            )
                                            val matching = remember(allApps, dialAppQuery) {
                                                val q = dialAppQuery.trim().lowercase()
                                                val base = if (q.isEmpty()) allApps else allApps.filter {
                                                    it.label.lowercase().contains(q)
                                                }
                                                base.take(12)
                                            }
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                                verticalArrangement = Arrangement.spacedBy(7.dp)
                                            ) {
                                                matching.forEach { app ->
                                                    ChoicePill(
                                                        label = "+ ${app.label}",
                                                        selected = false,
                                                        onClick = {
                                                            onAddDialShortcut(
                                                                DialShortcutItem(
                                                                    id = UUID.randomUUID().toString(),
                                                                    kind = DialShortcutKind.APP,
                                                                    label = app.label,
                                                                    target = app.packageName
                                                                )
                                                            )
                                                            dialAppQuery = ""
                                                            showAddDialPicker = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.16f))

                            PermissionStatusRow(
                                title = "Display Over Other Apps",
                                subtitle = if (hasOverlayPermission) "Granted · Dial can hover over YouTube & all apps" else "Required for the floating dial",
                                granted = hasOverlayPermission,
                                onClick = onOpenOverlaySettings
                            )

                            PermissionStatusRow(
                                title = "Modify System Settings (Brightness & Rotate)",
                                subtitle = if (hasWriteSettingsPermission) "Granted · Instant brightness & rotation lock" else "Tap to allow brightness control inside dial",
                                granted = hasWriteSettingsPermission,
                                onClick = onOpenWriteSettings
                            )
                        }

                        SettingsCategory.ACCESSIBILITY -> {
                            SectionLabel("Animation Feel & Fluidity")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                com.glasslauncher.app.data.AnimationStyle.entries.forEach { style ->
                                    ChoicePill(
                                        label = style.displayName,
                                        selected = settings.animationStyle == style,
                                        onClick = { onUpdateSettings { it.copy(animationStyle = style) } }
                                    )
                                }
                            }
                            Text(
                                text = settings.animationStyle.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryTextOnCard
                            )

                            SliderRow(
                                label = "Animation Speed",
                                valueText = String.format("%.2f×", settings.animationSpeed),
                                value = settings.animationSpeed,
                                range = 0.50f..2.00f,
                                onValueChange = { v -> onUpdateSettings { it.copy(animationSpeed = v) } }
                            )

                            ToggleRow(
                                label = "Reduced motion (disable spring & zoom animations)",
                                checked = settings.reducedMotion,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(reducedMotion = v) } }
                            )

                            HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.16f))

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
                        }

                        SettingsCategory.APPS -> {
                            ActionCard(
                                icon = Icons.Outlined.Lock,
                                title = "Open Hidden Space (${hiddenApps.size})",
                                subtitle = "Launch, hide, or unhide apps · Also double-tap above Notes & Tasks",
                                onClick = onOpenHiddenSpace
                            )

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

                            HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.16f))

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
                                    modifier = Modifier
                                        .weight(1f)
                                        .onFocusChanged { if (it.isFocused) scrollFocusedFieldIntoView() }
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
                                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.16f))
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

                        SettingsCategory.PERMISSIONS -> {
                            // Android 13-16 Restricted Settings Unlock Guide
                            if (!hasNotificationAccess) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                        .background(palette.accent.copy(alpha = 0.10f))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Fix \"Restricted Setting\" Lock (Android 13+)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.primaryTextOnCard
                                    )
                                    Text(
                                        text = "1. Tap \"Open App Info\" below.\n2. Tap the 3-dot menu (⋮) in the top-right (or scroll to bottom on Android 15+) → \"Allow restricted settings\".\n3. Authenticate, then come back and enable Notification Access.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.secondaryTextOnCard
                                    )
                                    ActionPillButton(
                                        icon = Icons.Outlined.Security,
                                        label = "1. Open GlassLauncher App Info",
                                        onClick = onOpenSelfAppInfo,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            PermissionStatusRow(
                                title = "Notification & Media Access",
                                subtitle = if (hasNotificationAccess) "Granted" else "Tap after unlocking Restricted Settings",
                                granted = hasNotificationAccess,
                                onClick = onOpenNotificationSettings
                            )

                            PermissionStatusRow(
                                title = "Display Over Other Apps (Floating Bubble)",
                                subtitle = if (hasOverlayPermission) "Granted" else "Tap to allow hover bubble over apps",
                                granted = hasOverlayPermission,
                                onClick = onOpenOverlaySettings
                            )

                            PermissionStatusRow(
                                title = "Modify System Settings (Brightness)",
                                subtitle = if (hasWriteSettingsPermission) "Granted" else "Tap to allow system brightness slider",
                                granted = hasWriteSettingsPermission,
                                onClick = onOpenWriteSettings
                            )

                            PermissionStatusRow(
                                title = "Calendar (Next Event Under Clock)",
                                subtitle = if (hasCalendarPermission) "Granted" else "Tap to grant calendar read permission",
                                granted = hasCalendarPermission,
                                onClick = onRequestCalendarPermission
                            )

                            HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.16f))

                            SectionLabel("Backup & Restore")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ActionPillButton(
                                    icon = Icons.Outlined.FileUpload,
                                    label = "Export JSON",
                                    onClick = onExportBackup,
                                    modifier = Modifier.weight(1f)
                                )
                                ActionPillButton(
                                    icon = Icons.Outlined.FileDownload,
                                    label = "Import JSON",
                                    onClick = onImportBackup,
                                    modifier = Modifier.weight(1f)
                                )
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
        }
    }
}

@Composable
private fun ActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.accent.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = palette.primaryTextOnCard
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondaryTextOnCard
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun ActionPillButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.accent.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = " $label",
            style = MaterialTheme.typography.labelSmall,
            color = palette.primaryTextOnCard,
            maxLines = 1
        )
    }
}

@Composable
private fun PermissionStatusRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.secondaryTextOnCard.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = palette.primaryTextOnCard
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondaryTextOnCard
            )
        }
        Icon(
            imageVector = if (granted) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
            contentDescription = if (granted) "Granted" else "Permission needed",
            tint = if (granted) palette.accent else palette.error,
            modifier = Modifier.size(20.dp)
        )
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
