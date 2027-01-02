package com.glasslauncher.app.ui.screens

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.graphics.Rect
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.glasslauncher.app.data.AppShortcutItem
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.ui.components.AppContextDialog
import com.glasslauncher.app.ui.components.FrostSettingsPopover
import com.glasslauncher.app.ui.components.HiddenSpaceDialog
import com.glasslauncher.app.ui.components.SearchOverlay
import com.glasslauncher.app.ui.components.SettingsCategory
import com.glasslauncher.app.ui.components.ThemedAppIcon
import com.glasslauncher.app.ui.components.ThemedWidgetPickerDialog
import com.glasslauncher.app.ui.components.TopAreaOptionsDialog
import com.glasslauncher.app.ui.theme.GlassLauncherTheme
import com.glasslauncher.app.ui.theme.LauncherMotionConfig
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import com.glasslauncher.app.ui.theme.LocalMotionConfig
import com.glasslauncher.app.ui.theme.ThemeBackdrop
import com.glasslauncher.app.viewmodel.LauncherViewModel
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

@Composable
fun LauncherRootScreen(
    viewModel: LauncherViewModel,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    hasOverlayPermission: Boolean,
    hasWriteSettingsPermission: Boolean,
    backupStatusMessage: String?,
    pendingNavTarget: Pair<String, Long>?,
    resumePulse: Int,
    onConsumeNavTarget: () -> Unit,
    onBindAndroidWidget: (AppWidgetProviderInfo) -> Unit,
    onRemoveSystemWidget: (Int) -> Unit,
    onPickWallpaperImage: () -> Unit,
    onOpenSystemWallpaperPicker: () -> Unit,
    onClearCustomWallpaper: () -> Unit,
    onToggleFloatingBubble: (Boolean) -> Unit,
    onUpdateFloatingBubbleOpacity: (Float) -> Unit,
    onOpenAppInFloatingBubble: (InstalledApp) -> Unit,
    onOpenSelfAppInfo: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenWriteSettings: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val settings = uiState.settings
    val reducedMotion = settings.reducedMotion
    val density = LocalDensity.current

    val motionConfig = remember(settings.animationStyle, settings.animationSpeed, settings.reducedMotion) {
        LauncherMotionConfig(
            style = settings.animationStyle,
            speed = settings.animationSpeed,
            reducedMotion = settings.reducedMotion
        )
    }

    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
    val scope = rememberCoroutineScope()

    var showThemeStudio by remember { mutableStateOf(false) }
    var showCustomizeStudio by remember { mutableStateOf(false) }
    var settingsStartCategory by remember { mutableStateOf(SettingsCategory.APPEARANCE) }
    var showTopAreaOptions by remember { mutableStateOf(false) }
    var showHiddenSpace by remember { mutableStateOf(false) }
    var showWidgetPicker by remember { mutableStateOf(false) }
    var showSearchOverlay by remember { mutableStateOf(false) }
    var selectedContextApp by remember { mutableStateOf<InstalledApp?>(null) }
    var lastContextApp by remember { mutableStateOf<InstalledApp?>(null) }
    var contextAppShortcuts by remember { mutableStateOf<List<AppShortcutItem>>(emptyList()) }
    var hasShortcutAccess by remember { mutableStateOf(viewModel.hasShortcutAccess()) }

    // Synchronized resting Clock vertical position (in px) so Notes & Tasks aligns seamlessly with Home!
    var clockTopOffsetPx by remember { mutableFloatStateOf(-1f) }

    // App-Origin Launch & Fold-Back Return Morph state
    var lastLaunchedApp by remember { mutableStateOf<InstalledApp?>(null) }
    var lastLaunchedBounds by remember { mutableStateOf<Rect?>(null) }
    var isPlayingReturnMorph by remember { mutableStateOf(false) }
    val returnMorphProgress = remember { Animatable(1f) }

    if (selectedContextApp != null) {
        lastContextApp = selectedContextApp
    }

    // Play silky fold-back animation into the exact launched app row when returning from an app!
    LaunchedEffect(resumePulse) {
        if (resumePulse > 0 && lastLaunchedApp != null && lastLaunchedBounds != null && !reducedMotion) {
            isPlayingReturnMorph = true
            returnMorphProgress.snapTo(0f)
            returnMorphProgress.animateTo(
                targetValue = 1f,
                animationSpec = motionConfig.floatSpec(360)
            )
            isPlayingReturnMorph = false
            lastLaunchedBounds = null
            lastLaunchedApp = null
        }
    }

    // Handle deep navigation intents triggered by the Floating Radial Preset Dial
    LaunchedEffect(pendingNavTarget) {
        val nav = pendingNavTarget?.first?.uppercase() ?: return@LaunchedEffect
        showThemeStudio = false
        showCustomizeStudio = false
        showTopAreaOptions = false
        showHiddenSpace = false
        showWidgetPicker = false
        showSearchOverlay = false
        selectedContextApp = null
        when (nav) {
            "HOME" -> pagerState.animateScrollToPage(1)
            "WIDGETS" -> pagerState.animateScrollToPage(0)
            "NOTES" -> pagerState.animateScrollToPage(2)
            "HIDDEN" -> showHiddenSpace = true
            "SEARCH" -> {
                pagerState.scrollToPage(1)
                showSearchOverlay = true
            }
            "THEMES" -> showThemeStudio = true
            "SETTINGS" -> {
                settingsStartCategory = SettingsCategory.APPEARANCE
                showCustomizeStudio = true
            }
            "BUBBLE_SETTINGS" -> {
                settingsStartCategory = SettingsCategory.BUBBLE
                showCustomizeStudio = true
            }
        }
        onConsumeNavTarget()
    }

    // Load real Android App Shortcuts dynamically whenever an app is long-pressed
    LaunchedEffect(selectedContextApp) {
        val target = selectedContextApp
        hasShortcutAccess = viewModel.hasShortcutAccess()
        contextAppShortcuts = if (target != null) {
            viewModel.loadAppShortcuts(target.packageName)
        } else {
            emptyList()
        }
    }

    val isOverlayOpen = showThemeStudio || showCustomizeStudio || showTopAreaOptions ||
        showHiddenSpace || showWidgetPicker || showSearchOverlay || selectedContextApp != null

    val backgroundAlpha by animateFloatAsState(
        targetValue = if (isOverlayOpen) 0f else 1f,
        animationSpec = motionConfig.floatSpec(250),
        label = "backgroundFadeAlpha"
    )
    val backgroundScale by animateFloatAsState(
        targetValue = if (isOverlayOpen && !reducedMotion) 0.94f else 1f,
        animationSpec = motionConfig.floatSpec(270),
        label = "backgroundFadeScale"
    )

    BackHandler(enabled = true) {
        when {
            selectedContextApp != null -> selectedContextApp = null
            showHiddenSpace -> showHiddenSpace = false
            showWidgetPicker -> showWidgetPicker = false
            showTopAreaOptions -> showTopAreaOptions = false
            showSearchOverlay -> showSearchOverlay = false
            showCustomizeStudio -> showCustomizeStudio = false
            showThemeStudio -> showThemeStudio = false
            pagerState.currentPage != 1 -> scope.launch { pagerState.animateScrollToPage(1) }
        }
    }

    GlassLauncherTheme(
        preset = settings.themePreset,
        frostOpacity = settings.frostOpacity,
        surfaceEffect = settings.surfaceEffect,
        fontStyle = settings.fontStyle
    ) {
        CompositionLocalProvider(LocalMotionConfig provides motionConfig) {
            val rootView = LocalView.current
            val palette = LocalGlassPalette.current
            SideEffect {
                val window = (rootView.context as? android.app.Activity)?.window ?: return@SideEffect
                val controller = WindowCompat.getInsetsController(window, rootView)
                controller.isAppearanceLightStatusBars = !palette.isDark
                controller.isAppearanceLightNavigationBars = !palette.isDark
            }

            fun launchAppWithOrigin(app: InstalledApp, bounds: Rect?) {
                lastLaunchedApp = app
                lastLaunchedBounds = bounds
                viewModel.launchApp(app, rootView, bounds)
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val screenWidthPx = with(density) { maxWidth.toPx() }
                val screenHeightPx = with(density) { maxHeight.toPx() }

                // Fallback clock top alignment before first measurement
                val effectiveTopFraction = if (settings.bottomAnchorFavorites) {
                    settings.topSpaceFraction.coerceAtLeast(0.48f)
                } else {
                    settings.topSpaceFraction
                }
                val fallbackClockTopDp = (maxHeight * effectiveTopFraction - 170.dp).coerceAtLeast(24.dp)
                val alignedNotesTopDp = if (clockTopOffsetPx >= 0f) {
                    with(density) { clockTopOffsetPx.toDp() }
                } else {
                    fallbackClockTopDp
                }

                ThemeBackdrop(
                    preset = settings.themePreset,
                    useThemeBackdrop = settings.useThemeBackdrop,
                    customWallpaperPath = settings.customWallpaperPath,
                    wallpaperDim = settings.wallpaperDim,
                    modifier = Modifier.fillMaxSize()
                )

                val returnScaleBoost = if (isPlayingReturnMorph && !reducedMotion) {
                    val t = returnMorphProgress.value.coerceIn(0f, 1f)
                    0.94f + 0.06f * t
                } else {
                    1f
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = backgroundAlpha
                            scaleX = backgroundScale * returnScaleBoost
                            scaleY = backgroundScale * returnScaleBoost
                        },
                    userScrollEnabled = !isOverlayOpen,
                    beyondViewportPageCount = 1
                ) { page ->
                    val signedOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                    val pageTransform = motionConfig.computePagerTransform(signedOffset)
                    val pageModifier = if (reducedMotion) {
                        Modifier
                    } else {
                        Modifier.graphicsLayer {
                            scaleX = pageTransform.scale
                            scaleY = pageTransform.scale
                            alpha = pageTransform.alpha
                            translationX = size.width * pageTransform.translationXFraction
                        }
                    }

                    when (page) {
                        0 -> WidgetsPanel(
                            settings = settings,
                            mediaPlayback = uiState.mediaPlayback,
                            upcomingEvents = uiState.upcomingCalendarEvents,
                            hasNotificationAccess = uiState.hasNotificationAccess,
                            hasCalendarPermission = uiState.hasCalendarPermission,
                            appWidgetHost = appWidgetHost,
                            appWidgetManager = appWidgetManager,
                            onToggleBuiltInWidget = viewModel::toggleBuiltInWidget,
                            onPickSystemWidget = { showWidgetPicker = true },
                            onRemoveSystemWidget = onRemoveSystemWidget,
                            onMoveOrResizeWidget = viewModel::updateWidgetPlacement,
                            onInsertTopSpace = { viewModel.insertWidgetSpaceAtTop(2) },
                            onCompactGrid = viewModel::compactWidgetGrid,
                            onToggleAdaptAppWidgets = viewModel::toggleAdaptAppWidgetsToTheme,
                            onSetAppWidgetThemeMode = viewModel::setAppWidgetThemeMode,
                            onToggleAppWidgetGlassBackdrop = viewModel::toggleAppWidgetGlassBackdrop,
                            onSetHostedWidgetOverride = viewModel::setHostedWidgetThemeOverride,
                            onCompleteFocusSession = viewModel::recordCompletedFocusSession,
                            onSetFocusDurationMinutes = viewModel::setFocusDurationMinutes,
                            onToggleTask = viewModel::toggleTask,
                            onToggleNoteChecklistItem = viewModel::toggleNoteChecklistItem,
                            onOpenNotesTasksPage = { scope.launch { pagerState.animateScrollToPage(2) } },
                            onRequestCalendarPermission = onRequestCalendarPermission,
                            onMediaPrev = viewModel::mediaSkipPrevious,
                            onMediaTogglePlayPause = viewModel::mediaTogglePlayPause,
                            onMediaNext = viewModel::mediaSkipNext,
                            onOpenNotificationAccess = {
                                settingsStartCategory = SettingsCategory.PERMISSIONS
                                showCustomizeStudio = true
                            },
                            onBackToApps = { scope.launch { pagerState.animateScrollToPage(1) } },
                            modifier = pageModifier
                        )

                        1 -> HomePanel(
                            uiState = uiState,
                            onClockTopMeasured = { topPx -> clockTopOffsetPx = topPx },
                            onOpenThemeGallery = { showThemeStudio = true },
                            onOpenCustomize = {
                                settingsStartCategory = SettingsCategory.APPEARANCE
                                showCustomizeStudio = true
                            },
                            onOpenHiddenSpace = { showHiddenSpace = true },
                            onOpenTopOptions = { showTopAreaOptions = true },
                            onOpenSearch = { showSearchOverlay = true },
                            onPickWallpaper = onPickWallpaperImage,
                            onToggleFloatingBubble = {
                                onToggleFloatingBubble(!settings.floatingBubbleEnabled)
                            },
                            onRequestCalendarPermission = onRequestCalendarPermission,
                            onOpenNotificationAccess = {
                                settingsStartCategory = SettingsCategory.PERMISSIONS
                                showCustomizeStudio = true
                            },
                            onMediaPrev = viewModel::mediaSkipPrevious,
                            onMediaTogglePlayPause = viewModel::mediaTogglePlayPause,
                            onMediaNext = viewModel::mediaSkipNext,
                            onDismissNotification = viewModel::dismissNotifications,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onOpenAppInfo = viewModel::openAppInfo,
                            onLaunchApp = ::launchAppWithOrigin,
                            onLongPressApp = { app -> selectedContextApp = app },
                            modifier = pageModifier
                        )

                        2 -> NotesTasksPanel(
                            tasks = settings.tasks,
                            notes = settings.notes,
                            alignedTopOffsetDp = alignedNotesTopDp,
                            hapticStrength = settings.hapticStrength,
                            onAddTask = viewModel::addTask,
                            onToggleTask = viewModel::toggleTask,
                            onUpdateTask = viewModel::updateTask,
                            onDeleteTask = viewModel::deleteTask,
                            onClearCompletedTasks = viewModel::clearCompletedTasks,
                            onResetDailyTasks = viewModel::resetDailyTasks,
                            onAddNote = viewModel::addNote,
                            onUpdateNote = viewModel::updateNote,
                            onToggleNotePin = viewModel::toggleNotePin,
                            onToggleNoteChecklistItem = viewModel::toggleNoteChecklistItem,
                            onConvertNoteToTasks = viewModel::convertNoteToTasks,
                            onDeleteNote = viewModel::deleteNote,
                            onOpenHiddenSpace = { showHiddenSpace = true },
                            onBackToApps = { scope.launch { pagerState.animateScrollToPage(1) } },
                            modifier = pageModifier
                        )
                    }
                }

                // Silky iOS / Material-style Fold-Back Morph returning cleanly into the exact app row!
                if (isPlayingReturnMorph && !reducedMotion) {
                    val targetBounds = lastLaunchedBounds
                    val app = lastLaunchedApp
                    if (targetBounds != null && app != null) {
                        val t = returnMorphProgress.value.coerceIn(0f, 1f)
                        val curLeft = targetBounds.left * t
                        val curTop = targetBounds.top * t
                        val curWidth = screenWidthPx + (targetBounds.width() - screenWidthPx) * t
                        val curHeight = screenHeightPx + (targetBounds.height() - screenHeightPx) * t
                        val cornerDp = (34f - 20f * t).coerceAtLeast(12f).dp
                        val morphAlpha = (1f - ((t - 0.65f) / 0.35f).coerceIn(0f, 1f)) * 0.90f

                        Box(
                            modifier = Modifier
                                .offset { IntOffset(curLeft.roundToInt(), curTop.roundToInt()) }
                                .width(with(density) { curWidth.coerceAtLeast(1f).toDp() })
                                .height(with(density) { curHeight.coerceAtLeast(1f).toDp() })
                                .graphicsLayer { alpha = morphAlpha }
                                .clip(RoundedCornerShape(cornerDp))
                                .background(palette.dialogBaseTint.copy(alpha = 0.88f))
                                .border(1.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(cornerDp)),
                            contentAlignment = Alignment.Center
                        ) {
                            ThemedAppIcon(
                                drawable = app.icon,
                                contentDescription = null,
                                iconStyle = settings.iconStyle,
                                size = (64f - 32f * t).coerceAtLeast(24f).dp
                            )
                        }
                    }
                }

                // Custom Searchable, Theme-Matched Widget Picker Sheet
                AnimatedVisibility(
                    visible = showWidgetPicker,
                    enter = motionConfig.overlayEnter(0.93f),
                    exit = motionConfig.overlayExit(0.95f)
                ) {
                    ThemedWidgetPickerDialog(
                        appWidgetManager = appWidgetManager,
                        enabledBuiltInWidgets = settings.enabledBuiltInWidgets,
                        adaptAppWidgetsToTheme = settings.adaptAppWidgetsToTheme,
                        onToggleAdaptAppWidgets = viewModel::toggleAdaptAppWidgetsToTheme,
                        onToggleBuiltInWidget = viewModel::toggleBuiltInWidget,
                        onSelectAndroidWidget = onBindAndroidWidget,
                        onDismiss = { showWidgetPicker = false }
                    )
                }

                // Private Hidden Space Vault
                AnimatedVisibility(
                    visible = showHiddenSpace,
                    enter = motionConfig.overlayEnter(0.93f),
                    exit = motionConfig.overlayExit(0.95f)
                ) {
                    HiddenSpaceDialog(
                        hiddenApps = uiState.hiddenApps,
                        visibleApps = uiState.visibleApps,
                        iconStyle = settings.iconStyle,
                        onLaunchApp = { app -> launchAppWithOrigin(app, null) },
                        onToggleHidden = viewModel::toggleHidden,
                        onDismiss = { showHiddenSpace = false }
                    )
                }

                // Top-Area Press & Hold Home Options Sheet
                AnimatedVisibility(
                    visible = showTopAreaOptions,
                    enter = motionConfig.overlayEnter(0.93f),
                    exit = motionConfig.overlayExit(0.95f)
                ) {
                    TopAreaOptionsDialog(
                        floatingBubbleEnabled = settings.floatingBubbleEnabled,
                        hasCustomWallpaper = !settings.customWallpaperPath.isNullOrBlank(),
                        hiddenAppCount = uiState.hiddenApps.size,
                        onDismiss = { showTopAreaOptions = false },
                        onPickWallpaperImage = onPickWallpaperImage,
                        onOpenSystemWallpaperPicker = onOpenSystemWallpaperPicker,
                        onClearCustomWallpaper = onClearCustomWallpaper,
                        onOpenThemeStudio = { showThemeStudio = true },
                        onOpenHiddenSpace = { showHiddenSpace = true },
                        onOpenSettings = {
                            settingsStartCategory = SettingsCategory.APPEARANCE
                            showCustomizeStudio = true
                        },
                        onToggleFloatingBubble = {
                            onToggleFloatingBubble(!settings.floatingBubbleEnabled)
                        },
                        onOpenWidgets = { scope.launch { pagerState.animateScrollToPage(0) } }
                    )
                }

                // Full-Screen Theme Studio Gallery Carousel
                AnimatedVisibility(
                    visible = showThemeStudio,
                    enter = motionConfig.overlayEnter(0.94f),
                    exit = motionConfig.overlayExit(0.96f)
                ) {
                    ThemeStudioScreen(
                        currentPreset = settings.themePreset,
                        onApplyTheme = viewModel::applyFullTheme,
                        onOpenCustomize = {
                            showThemeStudio = false
                            settingsStartCategory = SettingsCategory.APPEARANCE
                            showCustomizeStudio = true
                        },
                        onClose = { showThemeStudio = false }
                    )
                }

                // Unified Smart Search Overlay
                AnimatedVisibility(
                    visible = showSearchOverlay,
                    enter = motionConfig.sheetSlideEnter(fromTop = true),
                    exit = motionConfig.sheetSlideExit(toTop = true)
                ) {
                    SearchOverlay(
                        allApps = uiState.allApps,
                        recentApps = uiState.recentApps,
                        tasks = settings.tasks,
                        notes = settings.notes,
                        iconSize = settings.iconSize,
                        iconStyle = settings.iconStyle,
                        labelScale = settings.labelScale,
                        autoLaunchSingleResult = settings.autoLaunchSingleSearchResult,
                        hapticStrength = settings.hapticStrength,
                        onDismiss = { showSearchOverlay = false },
                        onLaunchApp = { app -> launchAppWithOrigin(app, null) },
                        onLongPressApp = { app -> selectedContextApp = app },
                        onToggleTask = viewModel::toggleTask,
                        onQuickAddTask = { text -> viewModel.addTask(text) },
                        onQuickAddNote = { text -> viewModel.addNote("Quick Idea", text) },
                        onOpenNotesPage = { scope.launch { pagerState.animateScrollToPage(2) } }
                    )
                }

                // Categorized Settings Studio
                AnimatedVisibility(
                    visible = showCustomizeStudio,
                    enter = motionConfig.overlayEnter(0.92f),
                    exit = motionConfig.overlayExit(0.94f)
                ) {
                    FrostSettingsPopover(
                        settings = settings,
                        allApps = uiState.allApps,
                        hiddenApps = uiState.hiddenApps,
                        hasNotificationAccess = uiState.hasNotificationAccess,
                        hasCalendarPermission = uiState.hasCalendarPermission,
                        hasOverlayPermission = hasOverlayPermission,
                        hasWriteSettingsPermission = hasWriteSettingsPermission,
                        backupStatusMessage = backupStatusMessage,
                        initialCategory = settingsStartCategory,
                        onDismiss = { showCustomizeStudio = false },
                        onOpenThemeGallery = { showThemeStudio = true },
                        onOpenHiddenSpace = {
                            showCustomizeStudio = false
                            showHiddenSpace = true
                        },
                        onPickWallpaperImage = onPickWallpaperImage,
                        onOpenSystemWallpaperPicker = onOpenSystemWallpaperPicker,
                        onClearCustomWallpaper = onClearCustomWallpaper,
                        onSyncWallpaperNow = viewModel::syncWallpaperToSystem,
                        onToggleFloatingBubble = onToggleFloatingBubble,
                        onUpdateFloatingBubbleOpacity = onUpdateFloatingBubbleOpacity,
                        onAddDialShortcut = viewModel::addDialShortcut,
                        onRemoveDialShortcut = viewModel::removeDialShortcut,
                        onMoveDialShortcut = viewModel::moveDialShortcut,
                        onResetDialShortcuts = viewModel::resetDialShortcuts,
                        onUpdateSettings = viewModel::updateSettings,
                        onCreateFolder = { name -> viewModel.createFolder(name) },
                        onDeleteFolder = viewModel::deleteFolder,
                        onUnhideApp = viewModel::toggleHidden,
                        onOpenSelfAppInfo = onOpenSelfAppInfo,
                        onOpenNotificationSettings = viewModel::openNotificationSettings,
                        onOpenOverlaySettings = onOpenOverlaySettings,
                        onOpenWriteSettings = onOpenWriteSettings,
                        onRequestCalendarPermission = onRequestCalendarPermission,
                        onExportBackup = onExportBackup,
                        onImportBackup = onImportBackup
                    )
                }

                // Long-Press App Options + Floating Bubble + Real Android App Shortcuts
                AnimatedVisibility(
                    visible = selectedContextApp != null,
                    enter = motionConfig.sheetSlideEnter(fromTop = false),
                    exit = motionConfig.sheetSlideExit(toTop = false)
                ) {
                    lastContextApp?.let { app ->
                        val notifications = uiState.notificationsByPackage[app.packageName].orEmpty()
                        val isFavorite = app.packageName in settings.favoritePackages
                        AppContextDialog(
                            app = app,
                            isFavorite = isFavorite,
                            folders = settings.folders,
                            shortcuts = contextAppShortcuts,
                            hasShortcutAccess = hasShortcutAccess,
                            notifications = notifications,
                            hasNotificationAccess = uiState.hasNotificationAccess,
                            onDismiss = { selectedContextApp = null },
                            onOpenApp = { launchAppWithOrigin(app, null) },
                            onOpenInFloatingBubble = { onOpenAppInFloatingBubble(app) },
                            onLaunchShortcut = viewModel::launchShortcut,
                            onOpenDefaultHomeSettings = viewModel::openDefaultHomeSettings,
                            onToggleFavorite = { viewModel.toggleFavorite(app.packageName) },
                            onRenameApp = { newName -> viewModel.renameApp(app.packageName, newName) },
                            onToggleInFolder = { folderId -> viewModel.toggleAppInFolder(folderId, app.packageName) },
                            onCreateFolderWithApp = { folderName -> viewModel.createFolder(folderName, app.packageName) },
                            onDismissNotifications = { viewModel.dismissNotifications(app.packageName) },
                            onHideApp = { viewModel.toggleHidden(app.packageName) },
                            onOpenAppInfo = { viewModel.openAppInfo(app.packageName) },
                            onUninstall = { viewModel.requestUninstall(app.packageName) },
                            onGrantNotificationAccess = {
                                settingsStartCategory = SettingsCategory.PERMISSIONS
                                showCustomizeStudio = true
                            }
                        )
                    }
                }
            }
        }
    }
}
