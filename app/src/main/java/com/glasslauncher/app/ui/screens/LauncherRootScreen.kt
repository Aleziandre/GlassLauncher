package com.glasslauncher.app.ui.screens

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.glasslauncher.app.data.AppShortcutItem
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.ui.components.AppContextDialog
import com.glasslauncher.app.ui.components.FrostSettingsPopover
import com.glasslauncher.app.ui.components.SearchOverlay
import com.glasslauncher.app.ui.components.SettingsCategory
import com.glasslauncher.app.ui.components.ThemedWidgetPickerDialog
import com.glasslauncher.app.ui.components.TopAreaOptionsDialog
import com.glasslauncher.app.ui.theme.GlassLauncherTheme
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import com.glasslauncher.app.ui.theme.ThemeBackdrop
import com.glasslauncher.app.viewmodel.LauncherViewModel
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

@Composable
fun LauncherRootScreen(
    viewModel: LauncherViewModel,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    hasOverlayPermission: Boolean,
    hasWriteSettingsPermission: Boolean,
    backupStatusMessage: String?,
    pendingNavTarget: Pair<String, Long>?,
    onConsumeNavTarget: () -> Unit,
    onBindAndroidWidget: (AppWidgetProviderInfo) -> Unit,
    onRemoveSystemWidget: (Int) -> Unit,
    onPickWallpaperImage: () -> Unit,
    onOpenSystemWallpaperPicker: () -> Unit,
    onClearCustomWallpaper: () -> Unit,
    onToggleFloatingBubble: (Boolean) -> Unit,
    onUpdateFloatingBubbleOpacity: (Float) -> Unit,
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

    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
    val scope = rememberCoroutineScope()

    var showThemeStudio by remember { mutableStateOf(false) }
    var showCustomizeStudio by remember { mutableStateOf(false) }
    var settingsStartCategory by remember { mutableStateOf(SettingsCategory.APPEARANCE) }
    var showTopAreaOptions by remember { mutableStateOf(false) }
    var showWidgetPicker by remember { mutableStateOf(false) }
    var showSearchOverlay by remember { mutableStateOf(false) }
    var selectedContextApp by remember { mutableStateOf<InstalledApp?>(null) }
    var lastContextApp by remember { mutableStateOf<InstalledApp?>(null) }
    var contextAppShortcuts by remember { mutableStateOf<List<AppShortcutItem>>(emptyList()) }
    var hasShortcutAccess by remember { mutableStateOf(viewModel.hasShortcutAccess()) }

    if (selectedContextApp != null) {
        lastContextApp = selectedContextApp
    }

    // Handle deep navigation intents triggered by the Floating Radial Preset Dial
    LaunchedEffect(pendingNavTarget) {
        val nav = pendingNavTarget?.first?.uppercase() ?: return@LaunchedEffect
        showThemeStudio = false
        showCustomizeStudio = false
        showTopAreaOptions = false
        showWidgetPicker = false
        showSearchOverlay = false
        selectedContextApp = null
        when (nav) {
            "HOME" -> pagerState.animateScrollToPage(1)
            "WIDGETS" -> pagerState.animateScrollToPage(0)
            "NOTES" -> pagerState.animateScrollToPage(2)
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
        showWidgetPicker || showSearchOverlay || selectedContextApp != null
    val fadeDur = if (reducedMotion) 60 else 250

    val backgroundAlpha by animateFloatAsState(
        targetValue = if (isOverlayOpen) 0f else 1f,
        animationSpec = tween(durationMillis = fadeDur, easing = FastOutSlowInEasing),
        label = "backgroundFadeAlpha"
    )
    val backgroundScale by animateFloatAsState(
        targetValue = if (isOverlayOpen && !reducedMotion) 0.94f else 1f,
        animationSpec = tween(durationMillis = fadeDur, easing = FastOutSlowInEasing),
        label = "backgroundFadeScale"
    )

    BackHandler(enabled = true) {
        when {
            selectedContextApp != null -> selectedContextApp = null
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
        val view = LocalView.current
        val palette = LocalGlassPalette.current
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !palette.isDark
            controller.isAppearanceLightNavigationBars = !palette.isDark
        }

        Box(modifier = Modifier.fillMaxSize()) {
            ThemeBackdrop(
                preset = settings.themePreset,
                useThemeBackdrop = settings.useThemeBackdrop,
                customWallpaperPath = settings.customWallpaperPath,
                wallpaperDim = settings.wallpaperDim,
                modifier = Modifier.fillMaxSize()
            )

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = backgroundAlpha
                        scaleX = backgroundScale
                        scaleY = backgroundScale
                    },
                userScrollEnabled = !isOverlayOpen,
                beyondViewportPageCount = 1
            ) { page ->
                val pageOffset = (
                    (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                    ).absoluteValue.coerceIn(0f, 1f)
                val pageModifier = if (reducedMotion) {
                    Modifier
                } else {
                    Modifier.graphicsLayer {
                        val scale = 1f - (pageOffset * 0.04f)
                        scaleX = scale
                        scaleY = scale
                        alpha = 1f - (pageOffset * 0.35f)
                    }
                }

                when (page) {
                    0 -> WidgetsPanel(
                        settings = settings,
                        mediaPlayback = uiState.mediaPlayback,
                        hasNotificationAccess = uiState.hasNotificationAccess,
                        appWidgetHost = appWidgetHost,
                        appWidgetManager = appWidgetManager,
                        onToggleBuiltInWidget = viewModel::toggleBuiltInWidget,
                        onPickSystemWidget = { showWidgetPicker = true },
                        onRemoveSystemWidget = onRemoveSystemWidget,
                        onMoveOrResizeWidget = viewModel::updateWidgetPlacement,
                        onInsertTopSpace = { viewModel.insertWidgetSpaceAtTop(2) },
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
                        onOpenThemeGallery = { showThemeStudio = true },
                        onOpenCustomize = {
                            settingsStartCategory = SettingsCategory.APPEARANCE
                            showCustomizeStudio = true
                        },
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
                        onLaunchApp = viewModel::launchApp,
                        onLongPressApp = { app -> selectedContextApp = app },
                        modifier = pageModifier
                    )

                    2 -> NotesTasksPanel(
                        tasks = settings.tasks,
                        notes = settings.notes,
                        onAddTask = viewModel::addTask,
                        onToggleTask = viewModel::toggleTask,
                        onDeleteTask = viewModel::deleteTask,
                        onAddNote = viewModel::addNote,
                        onUpdateNote = viewModel::updateNote,
                        onDeleteNote = viewModel::deleteNote,
                        onBackToApps = { scope.launch { pagerState.animateScrollToPage(1) } },
                        modifier = pageModifier
                    )
                }
            }

            // Custom Searchable, Theme-Matched Widget Picker Sheet
            AnimatedVisibility(
                visible = showWidgetPicker,
                enter = if (reducedMotion) fadeIn(tween(80)) else fadeIn(tween(220)) + scaleIn(tween(260, easing = FastOutSlowInEasing), initialScale = 0.93f),
                exit = if (reducedMotion) fadeOut(tween(80)) else fadeOut(tween(160)) + scaleOut(tween(180), targetScale = 0.95f)
            ) {
                ThemedWidgetPickerDialog(
                    appWidgetManager = appWidgetManager,
                    enabledBuiltInWidgets = settings.enabledBuiltInWidgets,
                    onToggleBuiltInWidget = viewModel::toggleBuiltInWidget,
                    onSelectAndroidWidget = onBindAndroidWidget,
                    onDismiss = { showWidgetPicker = false }
                )
            }

            // Top-Area Press & Hold Home Options Sheet
            AnimatedVisibility(
                visible = showTopAreaOptions,
                enter = if (reducedMotion) fadeIn(tween(80)) else fadeIn(tween(220)) + scaleIn(tween(260, easing = FastOutSlowInEasing), initialScale = 0.93f),
                exit = if (reducedMotion) fadeOut(tween(80)) else fadeOut(tween(160)) + scaleOut(tween(180), targetScale = 0.95f)
            ) {
                TopAreaOptionsDialog(
                    floatingBubbleEnabled = settings.floatingBubbleEnabled,
                    hasCustomWallpaper = !settings.customWallpaperPath.isNullOrBlank(),
                    onDismiss = { showTopAreaOptions = false },
                    onPickWallpaperImage = onPickWallpaperImage,
                    onOpenSystemWallpaperPicker = onOpenSystemWallpaperPicker,
                    onClearCustomWallpaper = onClearCustomWallpaper,
                    onOpenThemeStudio = { showThemeStudio = true },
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
                enter = if (reducedMotion) fadeIn(tween(80)) else fadeIn(tween(240)) + scaleIn(tween(280, easing = FastOutSlowInEasing), initialScale = 0.94f),
                exit = if (reducedMotion) fadeOut(tween(80)) else fadeOut(tween(180)) + scaleOut(tween(200), targetScale = 0.96f)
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
                enter = if (reducedMotion) fadeIn(tween(80)) else fadeIn(tween(200)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { -it / 4 },
                exit = if (reducedMotion) fadeOut(tween(80)) else fadeOut(tween(160)) + slideOutVertically(tween(180)) { -it / 4 }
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
                    onLaunchApp = viewModel::launchApp,
                    onLongPressApp = { app -> selectedContextApp = app },
                    onToggleTask = viewModel::toggleTask,
                    onQuickAddTask = viewModel::addTask,
                    onQuickAddNote = { text -> viewModel.addNote("Quick Idea", text) },
                    onOpenNotesPage = { scope.launch { pagerState.animateScrollToPage(2) } }
                )
            }

            // Categorized Settings Studio
            AnimatedVisibility(
                visible = showCustomizeStudio,
                enter = if (reducedMotion) fadeIn(tween(80)) else fadeIn(tween(220)) + scaleIn(tween(260, easing = FastOutSlowInEasing), initialScale = 0.92f),
                exit = if (reducedMotion) fadeOut(tween(80)) else fadeOut(tween(160)) + scaleOut(tween(180), targetScale = 0.94f)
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

            // Long-Press App Options + Real Android App Shortcuts + Rename + Folders + Live Notifications
            AnimatedVisibility(
                visible = selectedContextApp != null,
                enter = if (reducedMotion) fadeIn(tween(80)) else fadeIn(tween(200)) + slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 4 },
                exit = if (reducedMotion) fadeOut(tween(80)) else fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 4 }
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
                        onOpenApp = { viewModel.launchApp(app) },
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
