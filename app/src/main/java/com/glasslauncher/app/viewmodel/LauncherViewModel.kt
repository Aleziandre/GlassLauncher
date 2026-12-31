package com.glasslauncher.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glasslauncher.app.data.AppAlignment
import com.glasslauncher.app.data.AppNotificationItem
import com.glasslauncher.app.data.AppRepository
import com.glasslauncher.app.data.AppSortOrder
import com.glasslauncher.app.data.BuiltInWidgetType
import com.glasslauncher.app.data.ClockStyle
import com.glasslauncher.app.data.FontStyleOption
import com.glasslauncher.app.data.GlassThemePreset
import com.glasslauncher.app.data.IconSizeOption
import com.glasslauncher.app.data.IconStyleOption
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.data.LauncherNotificationService
import com.glasslauncher.app.data.LauncherPreferences
import com.glasslauncher.app.data.LauncherSettings
import com.glasslauncher.app.data.NoteItem
import com.glasslauncher.app.data.SurfaceEffect
import com.glasslauncher.app.data.TaskItem
import com.glasslauncher.app.data.WidgetGridPlacement
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class LauncherUiState(
    val settings: LauncherSettings = LauncherSettings(),
    val allApps: List<InstalledApp> = emptyList(),
    val favoriteApps: List<InstalledApp> = emptyList(),
    val visibleApps: List<InstalledApp> = emptyList(),
    val hiddenApps: List<InstalledApp> = emptyList(),
    val notificationsByPackage: Map<String, List<AppNotificationItem>> = emptyMap(),
    val hasNotificationAccess: Boolean = false,
    val isLoadingApps: Boolean = true
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val appRepository = AppRepository(application)
    private val preferences = LauncherPreferences(application)

    private val installedAppsFlow = MutableStateFlow<List<InstalledApp>>(emptyList())
    private val isLoadingFlow = MutableStateFlow(true)
    private val notificationAccessFlow = MutableStateFlow(
        LauncherNotificationService.isNotificationAccessGranted(application)
    )

    val uiState: StateFlow<LauncherUiState> = combine(
        preferences.settingsFlow,
        installedAppsFlow,
        LauncherNotificationService.notificationsByPackage,
        notificationAccessFlow,
        isLoadingFlow
    ) { settings, installedApps, notifications, hasNotifAccess, loading ->
        val appByPkg = installedApps.associateBy { it.packageName }
        val favoriteApps = settings.favoritePackages.mapNotNull { appByPkg[it] }
        val visibleBase = installedApps.filterNot { it.packageName in settings.hiddenPackages }
        val sortedVisible = when (settings.sortOrder) {
            AppSortOrder.ALPHABETICAL_ASC -> visibleBase.sortedBy { it.label.lowercase() }
            AppSortOrder.ALPHABETICAL_DESC -> visibleBase.sortedByDescending { it.label.lowercase() }
        }
        val hiddenApps = installedApps.filter { it.packageName in settings.hiddenPackages }

        LauncherUiState(
            settings = settings,
            allApps = installedApps,
            favoriteApps = favoriteApps,
            visibleApps = sortedVisible,
            hiddenApps = hiddenApps,
            notificationsByPackage = notifications,
            hasNotificationAccess = hasNotifAccess,
            isLoadingApps = loading
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LauncherUiState()
    )

    init {
        refreshApps()
    }

    fun refreshApps() {
        viewModelScope.launch {
            isLoadingFlow.value = true
            installedAppsFlow.value = appRepository.loadInstalledApps()
            isLoadingFlow.value = false
        }
    }

    fun refreshNotificationAccess() {
        notificationAccessFlow.value =
            LauncherNotificationService.isNotificationAccessGranted(getApplication())
    }

    fun launchApp(app: InstalledApp) = appRepository.launchApp(app)

    fun openAppInfo(packageName: String) = appRepository.openAppInfo(packageName)

    fun requestUninstall(packageName: String) = appRepository.requestUninstall(packageName)

    fun openNotificationSettings() {
        LauncherNotificationService.openNotificationAccessSettings(getApplication())
    }

    // --- Theme Studio & Customization ---

    fun applyFullTheme(preset: GlassThemePreset) {
        viewModelScope.launch { preferences.applyFullTheme(preset) }
    }

    fun setThemePreset(preset: GlassThemePreset) {
        viewModelScope.launch { preferences.setThemePreset(preset) }
    }

    fun setUseThemeBackdrop(useBackdrop: Boolean) {
        viewModelScope.launch { preferences.setUseThemeBackdrop(useBackdrop) }
    }

    fun setSurfaceEffect(effect: SurfaceEffect) {
        viewModelScope.launch { preferences.setSurfaceEffect(effect) }
    }

    fun setFrostOpacity(opacity: Float) {
        viewModelScope.launch { preferences.setFrostOpacity(opacity) }
    }

    fun setClockStyle(style: ClockStyle) {
        viewModelScope.launch { preferences.setClockStyle(style) }
    }

    fun setClockScale(scale: Float) {
        viewModelScope.launch { preferences.setClockScale(scale) }
    }

    fun setClockAlignment(alignment: AppAlignment) {
        viewModelScope.launch { preferences.setClockAlignment(alignment) }
    }

    fun setShowBatteryInClock(show: Boolean) {
        viewModelScope.launch { preferences.setShowBatteryInClock(show) }
    }

    fun setTopSpaceFraction(fraction: Float) {
        viewModelScope.launch { preferences.setTopSpaceFraction(fraction) }
    }

    fun setFontStyle(font: FontStyleOption) {
        viewModelScope.launch { preferences.setFontStyle(font) }
    }

    fun setIconStyle(style: IconStyleOption) {
        viewModelScope.launch { preferences.setIconStyle(style) }
    }

    fun setIconSize(size: IconSizeOption) {
        viewModelScope.launch { preferences.setIconSize(size) }
    }

    fun setAppAlignment(alignment: AppAlignment) {
        viewModelScope.launch { preferences.setAppAlignment(alignment) }
    }

    fun setSortOrder(order: AppSortOrder) {
        viewModelScope.launch { preferences.setSortOrder(order) }
    }

    // --- Favorites & Hidden Apps ---

    fun toggleFavorite(packageName: String) {
        viewModelScope.launch {
            val current = uiState.value.settings.favoritePackages.toMutableList()
            if (packageName in current) {
                current.remove(packageName)
            } else {
                current.add(packageName)
            }
            preferences.saveFavorites(current)
        }
    }

    fun toggleHidden(packageName: String) {
        viewModelScope.launch {
            val current = uiState.value.settings.hiddenPackages.toMutableSet()
            if (packageName in current) {
                current.remove(packageName)
            } else {
                current.add(packageName)
                val favs = uiState.value.settings.favoritePackages.filterNot { it == packageName }
                preferences.saveFavorites(favs)
            }
            preferences.saveHiddenPackages(current)
        }
    }

    // --- Grid Widgets Management ---

    fun toggleBuiltInWidget(widget: BuiltInWidgetType) {
        viewModelScope.launch {
            val settings = uiState.value.settings
            val current = settings.enabledBuiltInWidgets.toMutableList()
            val key = "builtin_${widget.name}"
            if (widget in current) {
                current.remove(widget)
                preferences.saveBuiltInWidgets(current)
            } else {
                current.add(widget)
                preferences.saveBuiltInWidgets(current)
                if (key !in settings.widgetPlacements) {
                    val activeKeys = current.map { "builtin_${it.name}" } +
                        settings.hostedAppWidgetIds.map { "hosted_$it" }
                    val colSpan = if (widget == BuiltInWidgetType.CLOCK_WIDGET) 4 else 2
                    val rowSpan = if (widget == BuiltInWidgetType.BATTERY_STATUS || widget == BuiltInWidgetType.QUICK_FOCUS) 1 else 2
                    val spot = findFirstOpenSlot(
                        placements = settings.widgetPlacements.filterKeys { it in activeKeys && it != key },
                        colSpan = colSpan,
                        rowSpan = rowSpan
                    )
                    val updated = settings.widgetPlacements + (
                        key to WidgetGridPlacement(key, spot.first, spot.second, colSpan, rowSpan)
                    )
                    preferences.saveWidgetPlacements(updated)
                }
            }
        }
    }

    fun addHostedAppWidgetId(widgetId: Int) {
        viewModelScope.launch {
            val settings = uiState.value.settings
            val current = settings.hostedAppWidgetIds.toMutableList()
            if (widgetId !in current) {
                current.add(widgetId)
                preferences.saveHostedWidgetIds(current)
                val key = "hosted_$widgetId"
                val activeKeys = settings.enabledBuiltInWidgets.map { "builtin_${it.name}" } +
                    current.map { "hosted_$it" }
                val spot = findFirstOpenSlot(
                    placements = settings.widgetPlacements.filterKeys { it in activeKeys && it != key },
                    colSpan = 2,
                    rowSpan = 2
                )
                val updated = settings.widgetPlacements + (
                    key to WidgetGridPlacement(key, spot.first, spot.second, colSpan = 2, rowSpan = 2)
                )
                preferences.saveWidgetPlacements(updated)
            }
        }
    }

    fun removeHostedAppWidgetId(widgetId: Int) {
        viewModelScope.launch {
            val settings = uiState.value.settings
            val current = settings.hostedAppWidgetIds.filterNot { it == widgetId }
            preferences.saveHostedWidgetIds(current)
            preferences.saveWidgetPlacements(settings.widgetPlacements - "hosted_$widgetId")
        }
    }

    fun updateWidgetPlacement(widgetKey: String, col: Int, row: Int, colSpan: Int, rowSpan: Int) {
        viewModelScope.launch {
            val clampedColSpan = colSpan.coerceIn(1, GRID_COLS)
            val clampedRowSpan = rowSpan.coerceIn(1, 5)
            val clampedCol = col.coerceIn(0, GRID_COLS - clampedColSpan)
            val clampedRow = row.coerceIn(0, GRID_MAX_ROWS - clampedRowSpan)

            val settings = uiState.value.settings
            val activeKeys = settings.enabledBuiltInWidgets.map { "builtin_${it.name}" }.toSet() +
                settings.hostedAppWidgetIds.map { "hosted_$it" }.toSet()

            val others = settings.widgetPlacements.filterKeys { it in activeKeys && it != widgetKey }
            val candidate = WidgetGridPlacement(widgetKey, clampedCol, clampedRow, clampedColSpan, clampedRowSpan)

            val finalPlacement = if (!overlapsAny(candidate, others.values)) {
                candidate
            } else {
                // Find closest non-overlapping cell near target
                val open = findNearestOpenSlot(others, clampedCol, clampedRow, clampedColSpan, clampedRowSpan)
                candidate.copy(col = open.first, row = open.second)
            }

            val updated = settings.widgetPlacements + (widgetKey to finalPlacement)
            preferences.saveWidgetPlacements(updated)
        }
    }

    // --- Tasks & Notes Management ---

    fun addTask(title: String) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val updated = uiState.value.settings.tasks + TaskItem(
                id = UUID.randomUUID().toString(),
                title = trimmed,
                isCompleted = false
            )
            preferences.saveTasks(updated)
        }
    }

    fun toggleTask(taskId: String) {
        viewModelScope.launch {
            val updated = uiState.value.settings.tasks.map { task ->
                if (task.id == taskId) task.copy(isCompleted = !task.isCompleted) else task
            }
            preferences.saveTasks(updated)
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            val updated = uiState.value.settings.tasks.filterNot { it.id == taskId }
            preferences.saveTasks(updated)
        }
    }

    fun addNote(title: String, body: String) {
        val cleanTitle = title.trim().ifEmpty { "Untitled Idea" }
        val cleanBody = body.trim()
        if (cleanBody.isEmpty() && title.trim().isEmpty()) return
        viewModelScope.launch {
            val updated = listOf(
                NoteItem(
                    id = UUID.randomUUID().toString(),
                    title = cleanTitle,
                    body = cleanBody,
                    updatedAt = System.currentTimeMillis()
                )
            ) + uiState.value.settings.notes
            preferences.saveNotes(updated)
        }
    }

    fun updateNote(noteId: String, title: String, body: String) {
        viewModelScope.launch {
            val updated = uiState.value.settings.notes.map { note ->
                if (note.id == noteId) {
                    note.copy(
                        title = title.trim().ifEmpty { "Untitled Idea" },
                        body = body.trim(),
                        updatedAt = System.currentTimeMillis()
                    )
                } else {
                    note
                }
            }
            preferences.saveNotes(updated)
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            val updated = uiState.value.settings.notes.filterNot { it.id == noteId }
            preferences.saveNotes(updated)
        }
    }

    companion object {
        const val GRID_COLS = 4
        const val GRID_MAX_ROWS = 10

        fun overlaps(a: WidgetGridPlacement, b: WidgetGridPlacement): Boolean {
            val xOverlap = a.col < (b.col + b.colSpan) && (a.col + a.colSpan) > b.col
            val yOverlap = a.row < (b.row + b.rowSpan) && (a.row + a.rowSpan) > b.row
            return xOverlap && yOverlap
        }

        private fun overlapsAny(
            candidate: WidgetGridPlacement,
            others: Collection<WidgetGridPlacement>
        ): Boolean = others.any { overlaps(candidate, it) }

        private fun findFirstOpenSlot(
            placements: Map<String, WidgetGridPlacement>,
            colSpan: Int,
            rowSpan: Int
        ): Pair<Int, Int> {
            for (r in 0..(GRID_MAX_ROWS - rowSpan)) {
                for (c in 0..(GRID_COLS - colSpan)) {
                    val probe = WidgetGridPlacement("probe", c, r, colSpan, rowSpan)
                    if (!overlapsAny(probe, placements.values)) {
                        return c to r
                    }
                }
            }
            return 0 to (GRID_MAX_ROWS - rowSpan).coerceAtLeast(0)
        }

        private fun findNearestOpenSlot(
            placements: Map<String, WidgetGridPlacement>,
            targetCol: Int,
            targetRow: Int,
            colSpan: Int,
            rowSpan: Int
        ): Pair<Int, Int> {
            var best: Pair<Int, Int>? = null
            var bestDist = Int.MAX_VALUE
            for (r in 0..(GRID_MAX_ROWS - rowSpan)) {
                for (c in 0..(GRID_COLS - colSpan)) {
                    val probe = WidgetGridPlacement("probe", c, r, colSpan, rowSpan)
                    if (!overlapsAny(probe, placements.values)) {
                        val dist = (c - targetCol) * (c - targetCol) + (r - targetRow) * (r - targetRow)
                        if (dist < bestDist) {
                            bestDist = dist
                            best = c to r
                        }
                    }
                }
            }
            return best ?: (targetCol to targetRow)
        }
    }
}
