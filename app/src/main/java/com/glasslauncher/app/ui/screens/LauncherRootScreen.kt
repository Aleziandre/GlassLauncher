package com.glasslauncher.app.ui.screens

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.ui.components.AppContextDialog
import com.glasslauncher.app.ui.components.FrostSettingsPopover
import com.glasslauncher.app.ui.components.SearchOverlay
import com.glasslauncher.app.ui.theme.GlassLauncherTheme
import com.glasslauncher.app.viewmodel.LauncherViewModel
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

@Composable
fun LauncherRootScreen(
    viewModel: LauncherViewModel,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    onPickSystemWidget: () -> Unit,
    onRemoveSystemWidget: (Int) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val settings = uiState.settings

    // 3-pane horizontal swipe layout:
    // Page 0: Widgets (swipe left-to-right from Home)
    // Page 1: Home (default)
    // Page 2: Notes & Tasks (swipe right-to-left from Home)
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
    val scope = rememberCoroutineScope()

    var showFrostSettings by remember { mutableStateOf(false) }
    var showSearchOverlay by remember { mutableStateOf(false) }
    var selectedContextApp by remember { mutableStateOf<InstalledApp?>(null) }
    var lastContextApp by remember { mutableStateOf<InstalledApp?>(null) }
    if (selectedContextApp != null) {
        lastContextApp = selectedContextApp
    }

    val isOverlayOpen = showFrostSettings || showSearchOverlay || selectedContextApp != null

    // Smoothly fade away the entire background when Settings, Search, or App Options is opened
    val backgroundAlpha by animateFloatAsState(
        targetValue = if (isOverlayOpen) 0f else 1f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "backgroundFadeAlpha"
    )
    val backgroundScale by animateFloatAsState(
        targetValue = if (isOverlayOpen) 0.94f else 1f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "backgroundFadeScale"
    )

    // Pressing Back closes overlays or returns to the center Home page
    BackHandler(enabled = true) {
        when {
            selectedContextApp != null -> selectedContextApp = null
            showSearchOverlay -> showSearchOverlay = false
            showFrostSettings -> showFrostSettings = false
            pagerState.currentPage != 1 -> scope.launch { pagerState.animateScrollToPage(1) }
        }
    }

    GlassLauncherTheme(
        preset = settings.themePreset,
        frostOpacity = settings.frostOpacity,
        surfaceEffect = settings.surfaceEffect
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Main 3-pane launcher content (fades smoothly away when an overlay is active)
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
                val pageModifier = Modifier.graphicsLayer {
                    val scale = 1f - (pageOffset * 0.04f)
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - (pageOffset * 0.35f)
                }

                when (page) {
                    0 -> WidgetsPanel(
                        enabledBuiltInWidgets = settings.enabledBuiltInWidgets,
                        hostedAppWidgetIds = settings.hostedAppWidgetIds,
                        widgetSizes = settings.widgetSizes,
                        appWidgetHost = appWidgetHost,
                        appWidgetManager = appWidgetManager,
                        onToggleBuiltInWidget = viewModel::toggleBuiltInWidget,
                        onPickSystemWidget = onPickSystemWidget,
                        onRemoveSystemWidget = onRemoveSystemWidget,
                        onResizeWidget = viewModel::updateWidgetSize,
                        onBackToApps = { scope.launch { pagerState.animateScrollToPage(1) } },
                        modifier = pageModifier
                    )

                    1 -> HomePanel(
                        uiState = uiState,
                        currentPage = pagerState.currentPage,
                        onOpenWidgets = { scope.launch { pagerState.animateScrollToPage(0) } },
                        onOpenNotes = { scope.launch { pagerState.animateScrollToPage(2) } },
                        onOpenSettings = { showFrostSettings = !showFrostSettings },
                        onOpenSearch = { showSearchOverlay = true },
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

            // Swipe-Down Search Bar Overlay (slides down smoothly from top)
            AnimatedVisibility(
                visible = showSearchOverlay,
                enter = fadeIn(tween(220)) + slideInVertically(tween(280, easing = FastOutSlowInEasing)) { -it / 4 },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { -it / 4 }
            ) {
                SearchOverlay(
                    allApps = uiState.allApps,
                    iconSize = settings.iconSize,
                    onDismiss = { showSearchOverlay = false },
                    onLaunchApp = viewModel::launchApp,
                    onLongPressApp = { app -> selectedContextApp = app }
                )
            }

            // Frost Opacity, Surface Effect & Theme Settings Popover
            AnimatedVisibility(
                visible = showFrostSettings,
                enter = fadeIn(tween(240)) + scaleIn(tween(280, easing = FastOutSlowInEasing), initialScale = 0.92f),
                exit = fadeOut(tween(180)) + scaleOut(tween(200), targetScale = 0.94f)
            ) {
                FrostSettingsPopover(
                    settings = settings,
                    hiddenApps = uiState.hiddenApps,
                    hasNotificationAccess = uiState.hasNotificationAccess,
                    onDismiss = { showFrostSettings = false },
                    onOpacityChange = viewModel::setFrostOpacity,
                    onThemeChange = viewModel::setThemePreset,
                    onSurfaceEffectChange = viewModel::setSurfaceEffect,
                    onIconSizeChange = viewModel::setIconSize,
                    onAlignmentChange = viewModel::setAppAlignment,
                    onSortOrderChange = viewModel::setSortOrder,
                    onShowAllAppIconsChange = viewModel::setShowAppIconsInAllApps,
                    onUnhideApp = viewModel::toggleHidden,
                    onOpenNotificationSettings = viewModel::openNotificationSettings
                )
            }

            // Long-press App Options & Notifications Popover
            AnimatedVisibility(
                visible = selectedContextApp != null,
                enter = fadeIn(tween(220)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 4 },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 4 }
            ) {
                lastContextApp?.let { app ->
                    val notifications = uiState.notificationsByPackage[app.packageName].orEmpty()
                    val isFavorite = app.packageName in settings.favoritePackages
                    AppContextDialog(
                        app = app,
                        isFavorite = isFavorite,
                        notifications = notifications,
                        hasNotificationAccess = uiState.hasNotificationAccess,
                        onDismiss = { selectedContextApp = null },
                        onOpenApp = { viewModel.launchApp(app) },
                        onToggleFavorite = { viewModel.toggleFavorite(app.packageName) },
                        onHideApp = { viewModel.toggleHidden(app.packageName) },
                        onOpenAppInfo = { viewModel.openAppInfo(app.packageName) },
                        onUninstall = { viewModel.requestUninstall(app.packageName) },
                        onGrantNotificationAccess = viewModel::openNotificationSettings
                    )
                }
            }
        }
    }
}
