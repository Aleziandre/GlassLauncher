package com.glasslauncher.app.ui.screens

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import androidx.activity.compose.BackHandler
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
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.ui.components.AppContextDialog
import com.glasslauncher.app.ui.components.FrostSettingsPopover
import com.glasslauncher.app.ui.theme.GlassLauncherTheme
import com.glasslauncher.app.viewmodel.LauncherViewModel
import kotlinx.coroutines.launch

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
    var selectedContextApp by remember { mutableStateOf<InstalledApp?>(null) }

    // Pressing Back closes overlays or returns to the center Home page (never exits launcher)
    BackHandler(enabled = true) {
        when {
            selectedContextApp != null -> selectedContextApp = null
            showFrostSettings -> showFrostSettings = false
            pagerState.currentPage != 1 -> scope.launch { pagerState.animateScrollToPage(1) }
        }
    }

    GlassLauncherTheme(
        preset = settings.themePreset,
        frostOpacity = settings.frostOpacity
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1
            ) { page ->
                when (page) {
                    0 -> WidgetsPanel(
                        enabledBuiltInWidgets = settings.enabledBuiltInWidgets,
                        hostedAppWidgetIds = settings.hostedAppWidgetIds,
                        appWidgetHost = appWidgetHost,
                        appWidgetManager = appWidgetManager,
                        onToggleBuiltInWidget = viewModel::toggleBuiltInWidget,
                        onPickSystemWidget = onPickSystemWidget,
                        onRemoveSystemWidget = onRemoveSystemWidget,
                        onBackToApps = { scope.launch { pagerState.animateScrollToPage(1) } }
                    )

                    1 -> HomePanel(
                        uiState = uiState,
                        currentPage = pagerState.currentPage,
                        onOpenWidgets = { scope.launch { pagerState.animateScrollToPage(0) } },
                        onOpenNotes = { scope.launch { pagerState.animateScrollToPage(2) } },
                        onOpenSettings = { showFrostSettings = !showFrostSettings },
                        onLaunchApp = viewModel::launchApp,
                        onLongPressApp = { app -> selectedContextApp = app }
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
                        onBackToApps = { scope.launch { pagerState.animateScrollToPage(1) } }
                    )
                }
            }

            // Frost Opacity & Theme Popover
            if (showFrostSettings) {
                FrostSettingsPopover(
                    settings = settings,
                    hiddenApps = uiState.hiddenApps,
                    hasNotificationAccess = uiState.hasNotificationAccess,
                    onDismiss = { showFrostSettings = false },
                    onOpacityChange = viewModel::setFrostOpacity,
                    onThemeChange = viewModel::setThemePreset,
                    onAlignmentChange = viewModel::setAppAlignment,
                    onSortOrderChange = viewModel::setSortOrder,
                    onShowAllAppIconsChange = viewModel::setShowAppIconsInAllApps,
                    onUnhideApp = viewModel::toggleHidden,
                    onOpenNotificationSettings = viewModel::openNotificationSettings
                )
            }

            // Long-press App Options & Notifications Popover
            selectedContextApp?.let { app ->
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
