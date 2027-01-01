package com.glasslauncher.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glasslauncher.app.data.AppAlignment
import com.glasslauncher.app.data.AppFolder
import com.glasslauncher.app.data.AppNotificationItem
import com.glasslauncher.app.data.AppRepository
import com.glasslauncher.app.data.AppSortOrder
import com.glasslauncher.app.data.BuiltInWidgetType
import com.glasslauncher.app.data.CalendarEventPreview
import com.glasslauncher.app.data.CalendarRepository
import com.glasslauncher.app.data.ClockStyle
import com.glasslauncher.app.data.FontStyleOption
import com.glasslauncher.app.data.GlassThemePreset
import com.glasslauncher.app.data.HapticStrength
import com.glasslauncher.app.data.IconSizeOption
import com.glasslauncher.app.data.IconStyleOption
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.data.LauncherNotificationService
import com.glasslauncher.app.data.LauncherPreferences
import com.glasslauncher.app.data.LauncherSettings
import com.glasslauncher.app.data.MediaPlaybackInfo
import com.glasslauncher.app.data.NoteItem
import com.glasslauncher.app.data.QuickActionType
import com.glasslauncher.app.data.RowDensityOption
import com.glasslauncher.app.data.SurfaceEffect
import com.glasslauncher.app.data.SwipeDownAction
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
    val recentApps: List<InstalledApp> = emptyList(),
    val visibleApps: List<InstalledApp> = emptyList(),
    val hiddenApps: List<InstalledApp> = emptyList(),
    val notificationsByPackage: Map<String, List<AppNotificationItem>> = emptyMap(),
    val mediaPlayback: MediaPlaybackInfo? = null,
    val nextCalendarEvent: CalendarEventPreview? = null,
    val hasNotificationAccess: Boolean = false,
    val hasCalendarPermission: Boolean = false,
    val isLoadingApps: Boolean = true
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val appRepository = AppRepository(application)
    private val calendarRepository = CalendarRepository(application)
    private val preferences = LauncherPreferences(application)

    private val installedAppsFlow = MutableStateFlow<List<InstalledApp>>(emptyList())
    private val isLoadingFlow = MutableStateFlow(true)
    private val notificationAccessFlow = MutableStateFlow(
        LauncherNotificationService.isNotificationAccessGranted(application)
    )
    private val calendarPermissionFlow = MutableStateFlow(
        calendarRepository.hasCalendarPermission()
    )
    private val nextEventFlow = MutableStateFlow<CalendarEventPreview?>(null)

    private val auxiliaryFlow = combine(
        LauncherNotificationService.notificationsByPackage,
        LauncherNotificationService.mediaPlayback,
        nextEventFlow,
        notificationAccessFlow,
        calendarPermissionFlow
    ) { notifications, media, nextEvent, hasNotif, hasCal ->
        AuxData(notifications, media, nextEvent, hasNotif, hasCal)
    }

    val uiState: StateFlow<LauncherUiState> = combine(
        preferences.settingsFlow,
        installedAppsFlow,
        auxiliaryFlow,
        isLoadingFlow
    ) { settings, rawInstalledApps, aux, loading ->
        // Apply custom renamed app labels cleanly before sorting
        val labeledApps = rawInstalledApps.map { app ->
            val custom = settings.customAppLabels[app.packageName]?.trim()
            if (!custom.isNullOrEmpty()) {
                app.copy(label = custom, originalLabel = app.label)
            } else {
                app.copy(originalLabel = app.label)
            }
        }

        val appByPkg = labeledApps.associateBy { it.packageName }
        val favoriteApps = settings.favoritePackages.mapNotNull { appByPkg[it] }
        val recentApps = settings.recentPackages.mapNotNull { appByPkg[it] }.take(5)
        val visibleBase = labeledApps.filterNot { it.packageName in settings.hiddenPackages }
        val sortedVisible = when (settings.sortOrder) {
            AppSortOrder.ALPHABETICAL_ASC -> visibleBase.sortedBy { it.label.lowercase() }
            AppSortOrder.ALPHABETICAL_DESC -> visibleBase.sortedByDescending { it.label.lowercase() }
        }
        val hiddenApps = labeledApps.filter { it.packageName in settings.hiddenPackages }

        LauncherUiState(
            settings = settings,
            allApps = labeledApps,
            favoriteApps = favoriteApps,
            recentApps = recentApps,
            visibleApps = sortedVisible,
            hiddenApps = hiddenApps,
            notificationsByPackage = aux.notifications,
            mediaPlayback = aux.media,
            nextCalendarEvent = aux.nextEvent,
            hasNotificationAccess = aux.hasNotif,
            hasCalendarPermission = aux.hasCal,
            isLoadingApps = loading
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LauncherUiState()
    )

    init {
        refreshApps()
        refreshCalendarEvent()
    }

    fun refreshApps() {
        viewModelScope.launch {
            isLoadingFlow.value = true
            installedAppsFlow.value = appRepository.loadInstalledApps()
            isLoadingFlow.value = false
        }
    }

    fun refreshPermissionsAndLiveInfo() {
        notificationAccessFlow.value =
            LauncherNotificationService.isNotificationAccessGranted(getApplication())
        calendarPermissionFlow.value = calendarRepository.hasCalendarPermission()
        LauncherNotificationService.refreshMedia()
        refreshCalendarEvent()
    }

    fun refreshCalendarEvent() {
        viewModelScope.launch {
            calendarPermissionFlow.value = calendarRepository.hasCalendarPermission()
            nextEventFlow.value = calendarRepository.loadNextUpcomingEvent()
        }
    }

    fun launchApp(app: InstalledApp) {
        appRepository.launchApp(app)
        // Record in recent apps list (most recent first, max 6)
        viewModelScope.launch {
            preferences.update { current ->
                val updatedRecents = (listOf(app.packageName) + current.recentPackages.filterNot { it == app.packageName })
                    .take(6)
                current.copy(recentPackages = updatedRecents)
            }
        }
    }

    fun openAppInfo(packageName: String) = appRepository.openAppInfo(packageName)

    fun requestUninstall(packageName: String) = appRepository.requestUninstall(packageName)

    fun hasShortcutAccess(): Boolean = appRepository.hasShortcutAccess()

    suspend fun loadAppShortcuts(packageName: String): List<com.glasslauncher.app.data.AppShortcutItem> =
        appRepository.loadAppShortcuts(packageName)

    fun launchShortcut(shortcut: com.glasslauncher.app.data.AppShortcutItem) =
        appRepository.launchShortcut(shortcut)

    fun openDefaultHomeSettings() = appRepository.openDefaultHomeSettings()

    fun openNotificationSettings() {
        LauncherNotificationService.openNotificationAccessSettings(getApplication())
    }

    fun dismissNotifications(packageName: String) {
        LauncherNotificationService.dismissPackageNotifications(packageName)
    }

    // --- Media Controls ---
    fun mediaTogglePlayPause() = LauncherNotificationService.mediaTogglePlayPause()
    fun mediaSkipNext() = LauncherNotificationService.mediaSkipNext()
    fun mediaSkipPrevious() = LauncherNotificationService.mediaSkipPrevious()

    // --- Backup & Restore ---
    suspend fun exportBackupJson(): String = preferences.exportBackupJson()
    suspend fun importBackupJson(rawJson: String): Result<LauncherSettings> =
        preferences.importBackupJson(rawJson)

    // --- Theme Studio & Customization ---

    fun applyFullTheme(preset: GlassThemePreset) {
        viewModelScope.launch {
            preferences.applyFullTheme(preset)
            val current = uiState.value.settings
            if (current.syncSystemWallpaper && preset != GlassThemePreset.WALLPAPER_GLASS) {
                com.glasslauncher.app.data.SystemWallpaperSync.syncThemeWallpaper(
                    context = getApplication(),
                    preset = preset,
                    includeLockScreen = current.syncLockScreenWallpaper
                )
            }
        }
    }

    fun syncWallpaperToSystem(onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val s = uiState.value.settings
            val res = when {
                !s.customWallpaperPath.isNullOrBlank() -> {
                    com.glasslauncher.app.data.SystemWallpaperSync.syncCustomPhotoWallpaper(
                        context = getApplication(),
                        photoPath = s.customWallpaperPath,
                        dimAlpha = s.wallpaperDim,
                        includeLockScreen = s.syncLockScreenWallpaper
                    )
                }
                s.useThemeBackdrop && s.themePreset != GlassThemePreset.WALLPAPER_GLASS -> {
                    com.glasslauncher.app.data.SystemWallpaperSync.syncThemeWallpaper(
                        context = getApplication(),
                        preset = s.themePreset,
                        includeLockScreen = s.syncLockScreenWallpaper
                    )
                }
                else -> Result.success(Unit)
            }
            onResult(res.isSuccess)
        }
    }

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { preferences.update(transform) }
    }

    // --- App Renaming ---
    fun renameApp(packageName: String, newName: String) {
        val clean = newName.trim()
        viewModelScope.launch {
            preferences.update { current ->
                val updated = if (clean.isEmpty()) {
                    current.customAppLabels - packageName
                } else {
                    current.customAppLabels + (packageName to clean)
                }
                current.copy(customAppLabels = updated)
            }
        }
    }

    // --- Folders ---
    fun createFolder(name: String, initialPackage: String? = null) {
        val clean = name.trim().ifEmpty { "Folder" }
        viewModelScope.launch {
            preferences.update { current ->
                val newFolder = AppFolder(
                    id = UUID.randomUUID().toString(),
                    name = clean,
                    packageNames = listOfNotNull(initialPackage)
                )
                current.copy(folders = current.folders + newFolder)
            }
        }
    }

    fun toggleAppInFolder(folderId: String, packageName: String) {
        viewModelScope.launch {
            preferences.update { current ->
                val updated = current.folders.map { folder ->
                    if (folder.id != folderId) {
                        folder
                    } else {
                        val list = if (packageName in folder.packageNames) {
                            folder.packageNames.filterNot { it == packageName }
                        } else {
                            folder.packageNames + packageName
                        }
                        folder.copy(packageNames = list)
                    }
                }
                current.copy(folders = updated)
            }
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(folders = current.folders.filterNot { it.id == folderId })
            }
        }
    }

    // --- Favorites & Hidden Apps ---

    fun toggleFavorite(packageName: String) {
        viewModelScope.launch {
            preferences.update { current ->
                val list = current.favoritePackages.toMutableList()
                if (packageName in list) list.remove(packageName) else list.add(packageName)
                current.copy(favoritePackages = list)
            }
        }
    }

    fun toggleHidden(packageName: String) {
        viewModelScope.launch {
            preferences.update { current ->
                val hidden = current.hiddenPackages.toMutableSet()
                val favs = current.favoritePackages.toMutableList()
                if (packageName in hidden) {
                    hidden.remove(packageName)
                } else {
                    hidden.add(packageName)
                    favs.remove(packageName)
                }
                current.copy(hiddenPackages = hidden, favoritePackages = favs)
            }
        }
    }

    // --- Grid Widgets Management ---

    fun toggleBuiltInWidget(widget: BuiltInWidgetType) {
        viewModelScope.launch {
            preferences.update { current ->
                val enabled = current.enabledBuiltInWidgets.toMutableList()
                val key = "builtin_${widget.name}"
                if (widget in enabled) {
                    enabled.remove(widget)
                    current.copy(enabledBuiltInWidgets = enabled)
                } else {
                    enabled.add(widget)
                    val newPlacements = if (key in current.widgetPlacements) {
                        current.widgetPlacements
                    } else {
                        val activeKeys = enabled.map { "builtin_${it.name}" } +
                            current.hostedAppWidgetIds.map { "hosted_$it" }
                        val colSpan = when (widget) {
                            BuiltInWidgetType.CLOCK_WIDGET, BuiltInWidgetType.MEDIA_PLAYER -> 4
                            else -> 2
                        }
                        val rowSpan = when (widget) {
                            BuiltInWidgetType.BATTERY_STATUS,
                            BuiltInWidgetType.QUICK_FOCUS,
                            BuiltInWidgetType.MEDIA_PLAYER -> 1
                            else -> 2
                        }
                        val spot = findFirstOpenSlot(
                            placements = current.widgetPlacements.filterKeys { it in activeKeys && it != key },
                            colSpan = colSpan,
                            rowSpan = rowSpan
                        )
                        current.widgetPlacements + (
                            key to WidgetGridPlacement(key, spot.first, spot.second, colSpan, rowSpan)
                        )
                    }
                    current.copy(
                        enabledBuiltInWidgets = enabled,
                        widgetPlacements = newPlacements
                    )
                }
            }
        }
    }

    fun addHostedAppWidgetId(widgetId: Int) {
        viewModelScope.launch {
            preferences.update { current ->
                if (widgetId in current.hostedAppWidgetIds) return@update current
                val updatedIds = current.hostedAppWidgetIds + widgetId
                val key = "hosted_$widgetId"
                val activeKeys = current.enabledBuiltInWidgets.map { "builtin_${it.name}" } +
                    updatedIds.map { "hosted_$it" }
                val spot = findFirstOpenSlot(
                    placements = current.widgetPlacements.filterKeys { it in activeKeys && it != key },
                    colSpan = 2,
                    rowSpan = 2
                )
                current.copy(
                    hostedAppWidgetIds = updatedIds,
                    widgetPlacements = current.widgetPlacements + (
                        key to WidgetGridPlacement(key, spot.first, spot.second, 2, 2)
                    )
                )
            }
        }
    }

    fun removeHostedAppWidgetId(widgetId: Int) {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(
                    hostedAppWidgetIds = current.hostedAppWidgetIds.filterNot { it == widgetId },
                    widgetPlacements = current.widgetPlacements - "hosted_$widgetId"
                )
            }
        }
    }

    fun updateWidgetPlacement(widgetKey: String, col: Int, row: Int, colSpan: Int, rowSpan: Int) {
        viewModelScope.launch {
            preferences.update { current ->
                val clampedColSpan = colSpan.coerceIn(1, GRID_COLS)
                val clampedRowSpan = rowSpan.coerceIn(1, 5)
                val clampedCol = col.coerceIn(0, GRID_COLS - clampedColSpan)
                val clampedRow = row.coerceIn(0, GRID_MAX_ROWS - clampedRowSpan)

                val activeKeys = current.enabledBuiltInWidgets.map { "builtin_${it.name}" }.toSet() +
                    current.hostedAppWidgetIds.map { "hosted_$it" }.toSet()

                val others = current.widgetPlacements.filterKeys { it in activeKeys && it != widgetKey }
                val candidate = WidgetGridPlacement(widgetKey, clampedCol, clampedRow, clampedColSpan, clampedRowSpan)

                val finalPlacement = if (!overlapsAny(candidate, others.values)) {
                    candidate
                } else {
                    val open = findNearestOpenSlot(others, clampedCol, clampedRow, clampedColSpan, clampedRowSpan)
                    candidate.copy(col = open.first, row = open.second)
                }

                current.copy(widgetPlacements = current.widgetPlacements + (widgetKey to finalPlacement))
            }
        }
    }

    // --- Tasks & Notes Management ---

    fun addTask(title: String) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(
                    tasks = current.tasks + TaskItem(
                        id = UUID.randomUUID().toString(),
                        title = trimmed,
                        isCompleted = false
                    )
                )
            }
        }
    }

    fun toggleTask(taskId: String) {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(
                    tasks = current.tasks.map { task ->
                        if (task.id == taskId) task.copy(isCompleted = !task.isCompleted) else task
                    }
                )
            }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(tasks = current.tasks.filterNot { it.id == taskId })
            }
        }
    }

    fun addNote(title: String, body: String) {
        val cleanTitle = title.trim().ifEmpty { "Untitled Idea" }
        val cleanBody = body.trim()
        if (cleanBody.isEmpty() && title.trim().isEmpty()) return
        viewModelScope.launch {
            preferences.update { current ->
                val newNote = NoteItem(
                    id = UUID.randomUUID().toString(),
                    title = cleanTitle,
                    body = cleanBody,
                    updatedAt = System.currentTimeMillis()
                )
                current.copy(notes = listOf(newNote) + current.notes)
            }
        }
    }

    fun updateNote(noteId: String, title: String, body: String) {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(
                    notes = current.notes.map { note ->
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
                )
            }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(notes = current.notes.filterNot { it.id == noteId })
            }
        }
    }

    private data class AuxData(
        val notifications: Map<String, List<AppNotificationItem>>,
        val media: MediaPlaybackInfo?,
        val nextEvent: CalendarEventPreview?,
        val hasNotif: Boolean,
        val hasCal: Boolean
    )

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
