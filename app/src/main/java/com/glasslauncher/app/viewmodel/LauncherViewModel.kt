package com.glasslauncher.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glasslauncher.app.data.AppAlignment
import com.glasslauncher.app.data.AppFolder
import com.glasslauncher.app.data.AppNotificationItem
import com.glasslauncher.app.data.AppRepository
import com.glasslauncher.app.data.AppSortOrder
import com.glasslauncher.app.data.AppWidgetThemeMode
import com.glasslauncher.app.data.BuiltInWidgetType
import com.glasslauncher.app.data.CalendarEventPreview
import com.glasslauncher.app.data.CalendarRepository
import com.glasslauncher.app.data.ClockStyle
import com.glasslauncher.app.data.FontStyleOption
import com.glasslauncher.app.data.GlassThemePreset
import com.glasslauncher.app.data.HapticStrength
import com.glasslauncher.app.data.HostedWidgetThemeOverride
import com.glasslauncher.app.data.IconSizeOption
import com.glasslauncher.app.data.IconStyleOption
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.data.LauncherNotificationService
import com.glasslauncher.app.data.LauncherPreferences
import com.glasslauncher.app.data.LauncherSettings
import com.glasslauncher.app.data.MediaPlaybackInfo
import com.glasslauncher.app.data.NoteCategoryTag
import com.glasslauncher.app.data.NoteChecklistItem
import com.glasslauncher.app.data.NoteItem
import com.glasslauncher.app.data.QuickActionType
import com.glasslauncher.app.data.RowDensityOption
import com.glasslauncher.app.data.SurfaceEffect
import com.glasslauncher.app.data.SwipeDownAction
import com.glasslauncher.app.data.TaskItem
import com.glasslauncher.app.data.TaskPriority
import com.glasslauncher.app.data.TaskScheduleTag
import com.glasslauncher.app.data.WidgetGridPlacement
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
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
    val upcomingCalendarEvents: List<CalendarEventPreview> = emptyList(),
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
    private val upcomingEventsFlow = MutableStateFlow<List<CalendarEventPreview>>(emptyList())

    private val auxiliaryFlow = combine(
        LauncherNotificationService.notificationsByPackage,
        LauncherNotificationService.mediaPlayback,
        upcomingEventsFlow,
        notificationAccessFlow,
        calendarPermissionFlow
    ) { notifications, media, upcomingEvents, hasNotif, hasCal ->
        AuxData(notifications, media, upcomingEvents, hasNotif, hasCal)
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
            nextCalendarEvent = aux.upcomingEvents.firstOrNull(),
            upcomingCalendarEvents = aux.upcomingEvents,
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
        autoResetDailyTasksIfNewDay()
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
        autoResetDailyTasksIfNewDay()
    }

    fun refreshCalendarEvent() {
        viewModelScope.launch {
            calendarPermissionFlow.value = calendarRepository.hasCalendarPermission()
            upcomingEventsFlow.value = calendarRepository.loadUpcomingEvents(limit = 4)
        }
    }

    private fun autoResetDailyTasksIfNewDay() {
        val todayKey = currentLocalDayKey()
        viewModelScope.launch {
            preferences.update { current ->
                var changed = false
                val updated = current.tasks.map { task ->
                    if (task.scheduleTag == TaskScheduleTag.DAILY &&
                        task.isCompleted &&
                        task.completedEpochDay in 1 until todayKey
                    ) {
                        changed = true
                        task.copy(isCompleted = false, completedEpochDay = 0L)
                    } else {
                        task
                    }
                }
                if (changed) current.copy(tasks = updated) else current
            }
        }
    }

    fun launchApp(
        app: InstalledApp,
        sourceView: android.view.View? = null,
        sourceBounds: android.graphics.Rect? = null
    ) {
        appRepository.launchApp(app, sourceView, sourceBounds)
        recordRecentPackage(app.packageName)
    }

    private fun recordRecentPackage(packageName: String) {
        viewModelScope.launch {
            preferences.update { current ->
                val updatedRecents = (listOf(packageName) + current.recentPackages.filterNot { it == packageName })
                    .take(12)
                current.copy(recentPackages = updatedRecents)
            }
        }
    }

    fun openAppInfo(packageName: String) = appRepository.openAppInfo(packageName)

    fun requestUninstall(packageName: String) = appRepository.requestUninstall(packageName)

    fun hasShortcutAccess(): Boolean = appRepository.hasShortcutAccess()

    suspend fun loadAppShortcuts(packageName: String): List<com.glasslauncher.app.data.AppShortcutItem> =
        appRepository.loadAppShortcuts(packageName)

    fun launchShortcut(shortcut: com.glasslauncher.app.data.AppShortcutItem) {
        appRepository.launchShortcut(shortcut)
        recordRecentPackage(shortcut.packageName)
    }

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

    // --- Grid Widgets Management & App Widget Auto-Theme Adaptation ---

    fun toggleAdaptAppWidgetsToTheme() {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(adaptAppWidgetsToTheme = !current.adaptAppWidgetsToTheme)
            }
        }
    }

    fun setAppWidgetThemeMode(mode: AppWidgetThemeMode) {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(appWidgetThemeMode = mode)
            }
        }
    }

    fun toggleAppWidgetGlassBackdrop() {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(appWidgetGlassBackdrop = !current.appWidgetGlassBackdrop)
            }
        }
    }

    fun setHostedWidgetThemeOverride(widgetKey: String, override: HostedWidgetThemeOverride) {
        viewModelScope.launch {
            preferences.update { current ->
                val nextMap = if (override == HostedWidgetThemeOverride.AUTO) {
                    current.hostedWidgetThemeOverrides - widgetKey
                } else {
                    current.hostedWidgetThemeOverrides + (widgetKey to override)
                }
                current.copy(hostedWidgetThemeOverrides = nextMap)
            }
        }
    }

    fun recordCompletedFocusSession() {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(completedFocusSessions = current.completedFocusSessions + 1)
            }
        }
    }

    fun setFocusDurationMinutes(minutes: Int) {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(focusDurationMinutes = minutes.coerceIn(1, 120))
            }
        }
    }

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
                    val activeMap = buildActivePlacementMap(current, excludeKey = key)
                    val (colSpan, rowSpan) = defaultSpanForBuiltIn(widget)
                    val saved = current.widgetPlacements[key]
                    val placement = if (saved != null && !overlapsAny(saved, activeMap.values)) {
                        saved
                    } else {
                        val spot = findFirstOpenSlot(activeMap, colSpan, rowSpan)
                        WidgetGridPlacement(key, spot.first, spot.second, colSpan, rowSpan)
                    }
                    current.copy(
                        enabledBuiltInWidgets = enabled,
                        widgetPlacements = current.widgetPlacements + (key to placement)
                    )
                }
            }
        }
    }

    fun addHostedAppWidgetId(widgetId: Int, preferredColSpan: Int = 4, preferredRowSpan: Int = 2) {
        viewModelScope.launch {
            preferences.update { current ->
                if (widgetId in current.hostedAppWidgetIds) return@update current
                val updatedIds = current.hostedAppWidgetIds + widgetId
                val key = "hosted_$widgetId"
                val colSpan = preferredColSpan.coerceIn(1, GRID_COLS)
                val rowSpan = preferredRowSpan.coerceIn(1, 5)
                val activeMap = buildActivePlacementMap(current, excludeKey = key)
                val spot = findFirstOpenSlot(activeMap, colSpan, rowSpan)
                current.copy(
                    hostedAppWidgetIds = updatedIds,
                    widgetPlacements = current.widgetPlacements + (
                        key to WidgetGridPlacement(key, spot.first, spot.second, colSpan, rowSpan)
                    )
                )
            }
        }
    }

    fun removeHostedAppWidgetId(widgetId: Int) {
        viewModelScope.launch {
            val key = "hosted_$widgetId"
            preferences.update { current ->
                current.copy(
                    hostedAppWidgetIds = current.hostedAppWidgetIds.filterNot { it == widgetId },
                    widgetPlacements = current.widgetPlacements - key,
                    hostedWidgetThemeOverrides = current.hostedWidgetThemeOverrides - key
                )
            }
        }
    }

    /**
     * Moves or resizes [widgetKey] to the requested grid rect and reflows any colliding
     * widgets cleanly above or below like a queue, guaranteeing zero overlapping widgets.
     */
    fun updateWidgetPlacement(widgetKey: String, col: Int, row: Int, colSpan: Int, rowSpan: Int) {
        viewModelScope.launch {
            preferences.update { current ->
                val clampedColSpan = colSpan.coerceIn(1, GRID_COLS)
                val clampedRowSpan = rowSpan.coerceIn(1, 6)
                val clampedCol = col.coerceIn(0, GRID_COLS - clampedColSpan)
                val clampedRow = row.coerceIn(0, GRID_MAX_ROWS - clampedRowSpan)

                val allActive = buildActivePlacementMap(current)
                val oldPlacement = allActive[widgetKey]
                val others = allActive.filterKeys { it != widgetKey }
                val target = WidgetGridPlacement(widgetKey, clampedCol, clampedRow, clampedColSpan, clampedRowSpan)

                val reflowed = reflowGridQueue(
                    moved = target,
                    oldPlacement = oldPlacement,
                    others = others
                )

                current.copy(widgetPlacements = current.widgetPlacements + reflowed)
            }
        }
    }

    /**
     * Shifts every active widget down by [rows] so the user can effortlessly place new widgets
     * at the very top of the canvas.
     */
    fun insertWidgetSpaceAtTop(rows: Int = 2) {
        viewModelScope.launch {
            preferences.update { current ->
                val active = buildActivePlacementMap(current)
                val shifted = active.mapValues { (_, p) ->
                    p.copy(row = (p.row + rows).coerceAtMost(GRID_MAX_ROWS - p.rowSpan))
                }
                current.copy(widgetPlacements = current.widgetPlacements + shifted)
            }
        }
    }

    /**
     * Packs all active widgets neatly upward to remove empty vertical gaps while preserving
     * each widget's horizontal column and top-to-bottom ordering.
     */
    fun compactWidgetGrid() {
        viewModelScope.launch {
            preferences.update { current ->
                val active = buildActivePlacementMap(current)
                val sorted = active.values.sortedWith(
                    compareBy<WidgetGridPlacement> { it.row }.thenBy { it.col }
                )
                val packed = ArrayList<WidgetGridPlacement>(sorted.size)
                val packedMap = LinkedHashMap<String, WidgetGridPlacement>()
                for (w in sorted) {
                    var targetRow = 0
                    while (targetRow < w.row) {
                        val probe = w.copy(row = targetRow)
                        if (!overlapsAny(probe, packed)) break
                        targetRow++
                    }
                    val finalPlacement = w.copy(row = targetRow)
                    packed.add(finalPlacement)
                    packedMap[finalPlacement.widgetKey] = finalPlacement
                }
                current.copy(widgetPlacements = current.widgetPlacements + packedMap)
            }
        }
    }

    // --- Radial Preset Dial Shortcuts Management ---

    fun addDialShortcut(item: com.glasslauncher.app.data.DialShortcutItem) {
        viewModelScope.launch {
            preferences.update { current ->
                if (current.dialShortcuts.size >= 10) return@update current
                current.copy(dialShortcuts = current.dialShortcuts + item)
            }
        }
    }

    fun removeDialShortcut(id: String) {
        viewModelScope.launch {
            preferences.update { current ->
                if (current.dialShortcuts.size <= 1) return@update current
                current.copy(dialShortcuts = current.dialShortcuts.filterNot { it.id == id })
            }
        }
    }

    fun moveDialShortcut(id: String, delta: Int) {
        viewModelScope.launch {
            preferences.update { current ->
                val list = current.dialShortcuts.toMutableList()
                val idx = list.indexOfFirst { it.id == id }
                if (idx == -1) return@update current
                val target = (idx + delta).coerceIn(0, list.lastIndex)
                if (target == idx) return@update current
                val item = list.removeAt(idx)
                list.add(target, item)
                current.copy(dialShortcuts = list)
            }
        }
    }

    fun resetDialShortcuts() {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(dialShortcuts = LauncherSettings.defaultDialShortcuts())
            }
        }
    }

    // --- Tasks & Notes Management ---

    fun addTask(
        title: String,
        priority: TaskPriority = TaskPriority.NORMAL,
        scheduleTag: TaskScheduleTag = TaskScheduleTag.TODAY
    ) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(
                    tasks = current.tasks + TaskItem(
                        id = UUID.randomUUID().toString(),
                        title = trimmed,
                        isCompleted = false,
                        priority = priority,
                        scheduleTag = scheduleTag,
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun toggleTask(taskId: String) {
        val todayKey = currentLocalDayKey()
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(
                    tasks = current.tasks.map { task ->
                        if (task.id == taskId) {
                            val nextCompleted = !task.isCompleted
                            task.copy(
                                isCompleted = nextCompleted,
                                completedEpochDay = if (nextCompleted) todayKey else 0L
                            )
                        } else {
                            task
                        }
                    }
                )
            }
        }
    }

    fun updateTask(
        taskId: String,
        title: String,
        priority: TaskPriority,
        scheduleTag: TaskScheduleTag
    ) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(
                    tasks = current.tasks.map { task ->
                        if (task.id == taskId) {
                            task.copy(
                                title = clean,
                                priority = priority,
                                scheduleTag = scheduleTag
                            )
                        } else {
                            task
                        }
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

    fun clearCompletedTasks() {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(
                    tasks = current.tasks.filterNot {
                        it.isCompleted && it.scheduleTag != TaskScheduleTag.DAILY
                    }
                )
            }
        }
    }

    fun resetDailyTasks() {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(
                    tasks = current.tasks.map { task ->
                        if (task.scheduleTag == TaskScheduleTag.DAILY && task.isCompleted) {
                            task.copy(isCompleted = false, completedEpochDay = 0L)
                        } else {
                            task
                        }
                    }
                )
            }
        }
    }

    fun addNote(
        title: String,
        body: String,
        isPinned: Boolean = false,
        tag: NoteCategoryTag = NoteCategoryTag.IDEA,
        isChecklist: Boolean = false,
        checklistItems: List<NoteChecklistItem> = emptyList()
    ) {
        val cleanTitle = title.trim().ifEmpty {
            if (isChecklist) "Checklist" else "Untitled Idea"
        }
        val cleanBody = body.trim()
        if (cleanBody.isEmpty() && title.trim().isEmpty() && checklistItems.isEmpty()) return
        viewModelScope.launch {
            preferences.update { current ->
                val newNote = NoteItem(
                    id = UUID.randomUUID().toString(),
                    title = cleanTitle,
                    body = cleanBody,
                    updatedAt = System.currentTimeMillis(),
                    isPinned = isPinned,
                    tag = tag,
                    isChecklist = isChecklist,
                    checklistItems = checklistItems
                )
                current.copy(notes = listOf(newNote) + current.notes)
            }
        }
    }

    fun updateNote(
        noteId: String,
        title: String,
        body: String,
        isPinned: Boolean = false,
        tag: NoteCategoryTag = NoteCategoryTag.IDEA,
        isChecklist: Boolean = false,
        checklistItems: List<NoteChecklistItem> = emptyList()
    ) {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(
                    notes = current.notes.map { note ->
                        if (note.id == noteId) {
                            note.copy(
                                title = title.trim().ifEmpty {
                                    if (isChecklist) "Checklist" else "Untitled Idea"
                                },
                                body = body.trim(),
                                updatedAt = System.currentTimeMillis(),
                                isPinned = isPinned,
                                tag = tag,
                                isChecklist = isChecklist,
                                checklistItems = checklistItems
                            )
                        } else {
                            note
                        }
                    }
                )
            }
        }
    }

    fun toggleNotePin(noteId: String) {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(
                    notes = current.notes.map { note ->
                        if (note.id == noteId) note.copy(isPinned = !note.isPinned) else note
                    }
                )
            }
        }
    }

    fun toggleNoteChecklistItem(noteId: String, itemId: String) {
        viewModelScope.launch {
            preferences.update { current ->
                current.copy(
                    notes = current.notes.map { note ->
                        if (note.id != noteId) {
                            note
                        } else {
                            val updatedItems = note.checklistItems.map { item ->
                                if (item.id == itemId) item.copy(isChecked = !item.isChecked) else item
                            }
                            note.copy(
                                checklistItems = updatedItems,
                                updatedAt = System.currentTimeMillis()
                            )
                        }
                    }
                )
            }
        }
    }

    fun convertNoteToTasks(note: NoteItem) {
        val candidateLines: List<String> = if (note.isChecklist && note.checklistItems.isNotEmpty()) {
            note.checklistItems.filterNot { it.isChecked }.map { it.text.trim() }
        } else {
            note.body.lines()
                .map { it.trim().removePrefix("- ").removePrefix("* ").removePrefix("• ") }
                .filter { it.isNotEmpty() }
                .ifEmpty { listOf(note.title.trim()) }
        }.filter { it.isNotEmpty() }

        if (candidateLines.isEmpty()) return
        viewModelScope.launch {
            preferences.update { current ->
                val existingActiveTitles = current.tasks
                    .filterNot { it.isCompleted }
                    .map { it.title.lowercase() }
                    .toSet()
                val additions = candidateLines
                    .filterNot { it.lowercase() in existingActiveTitles }
                    .map { line ->
                        TaskItem(
                            id = UUID.randomUUID().toString(),
                            title = line,
                            isCompleted = false,
                            priority = TaskPriority.NORMAL,
                            scheduleTag = TaskScheduleTag.TODAY,
                            createdAt = System.currentTimeMillis()
                        )
                    }
                if (additions.isEmpty()) current else current.copy(tasks = current.tasks + additions)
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
        val upcomingEvents: List<CalendarEventPreview>,
        val hasNotif: Boolean,
        val hasCal: Boolean
    )

    companion object {
        const val GRID_COLS = 4
        const val GRID_MAX_ROWS = 120

        private fun currentLocalDayKey(): Long {
            val cal = Calendar.getInstance()
            return cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
        }

        fun defaultSpanForBuiltIn(type: BuiltInWidgetType): Pair<Int, Int> = when (type) {
            BuiltInWidgetType.CLOCK_WIDGET,
            BuiltInWidgetType.TODAY_TASKS,
            BuiltInWidgetType.AGENDA_CALENDAR -> 4 to 2
            BuiltInWidgetType.MEDIA_PLAYER,
            BuiltInWidgetType.QUICK_TOGGLES -> 4 to 1
            BuiltInWidgetType.BATTERY_STATUS,
            BuiltInWidgetType.QUICK_FOCUS -> 2 to 1
            BuiltInWidgetType.VOLUME_KNOB,
            BuiltInWidgetType.BRIGHTNESS_BAR,
            BuiltInWidgetType.PINNED_NOTE,
            BuiltInWidgetType.DAY_PROGRESS -> 2 to 2
        }

        fun overlaps(a: WidgetGridPlacement, b: WidgetGridPlacement): Boolean {
            val xOverlap = a.col < (b.col + b.colSpan) && (a.col + a.colSpan) > b.col
            val yOverlap = a.row < (b.row + b.rowSpan) && (a.row + a.rowSpan) > b.row
            return xOverlap && yOverlap
        }

        private fun overlapsAny(
            candidate: WidgetGridPlacement,
            others: Collection<WidgetGridPlacement>
        ): Boolean = others.any { overlaps(candidate, it) }

        fun buildActivePlacementMap(
            settings: LauncherSettings,
            excludeKey: String? = null
        ): Map<String, WidgetGridPlacement> {
            val map = LinkedHashMap<String, WidgetGridPlacement>()
            settings.enabledBuiltInWidgets.forEach { type ->
                val key = "builtin_${type.name}"
                if (key == excludeKey) return@forEach
                val saved = settings.widgetPlacements[key]
                val placement = if (saved != null && !overlapsAny(saved, map.values)) {
                    saved
                } else {
                    val (colSpan, rowSpan) = defaultSpanForBuiltIn(type)
                    val spot = findFirstOpenSlot(map, colSpan, rowSpan)
                    WidgetGridPlacement(
                        widgetKey = key,
                        col = spot.first,
                        row = spot.second,
                        colSpan = colSpan,
                        rowSpan = rowSpan
                    )
                }
                map[key] = placement
            }
            settings.hostedAppWidgetIds.forEach { id ->
                val key = "hosted_$id"
                if (key == excludeKey) return@forEach
                val saved = settings.widgetPlacements[key]
                val placement = if (saved != null && !overlapsAny(saved, map.values)) {
                    saved
                } else {
                    val spot = findFirstOpenSlot(map, 4, 2)
                    WidgetGridPlacement(
                        widgetKey = key,
                        col = spot.first,
                        row = spot.second,
                        colSpan = 4,
                        rowSpan = 2
                    )
                }
                map[key] = placement
            }
            return map
        }

        /**
         * Queue-style grid reflow:
         * - Locks [moved] at its target grid rectangle.
         * - If [moved] shifted downward onto another widget, tries sliding that displaced widget
         *   cleanly ABOVE [moved] into the vacated queue slot first.
         * - Otherwise pushes colliding widgets cleanly BELOW [moved] and cascades any secondary
         *   collisions downward top-to-bottom so zero widgets ever overlap.
         */
        fun reflowGridQueue(
            moved: WidgetGridPlacement,
            oldPlacement: WidgetGridPlacement?,
            others: Map<String, WidgetGridPlacement>
        ): Map<String, WidgetGridPlacement> {
            val placed = mutableListOf(moved)
            val result = LinkedHashMap<String, WidgetGridPlacement>()
            result[moved.widgetKey] = moved

            val movedDown = oldPlacement != null && moved.row > oldPlacement.row
            val sortedOthers = others.values.sortedWith(compareBy<WidgetGridPlacement> { it.row }.thenBy { it.col })

            for (w in sortedOthers) {
                var candidate = w
                val hitsMoved = overlaps(candidate, moved)

                if (hitsMoved && movedDown) {
                    val aboveRow = moved.row - candidate.rowSpan
                    if (aboveRow >= 0) {
                        val upCandidate = candidate.copy(row = aboveRow)
                        if (!overlapsAny(upCandidate, placed)) {
                            placed.add(upCandidate)
                            result[upCandidate.widgetKey] = upCandidate
                            continue
                        }
                    }
                    if (oldPlacement.row + candidate.rowSpan <= moved.row) {
                        val oldSpotCandidate = candidate.copy(row = oldPlacement.row)
                        if (!overlapsAny(oldSpotCandidate, placed)) {
                            placed.add(oldSpotCandidate)
                            result[oldSpotCandidate.widgetKey] = oldSpotCandidate
                            continue
                        }
                    }
                }

                while (true) {
                    val colliders = placed.filter { overlaps(candidate, it) }
                    if (colliders.isEmpty()) break
                    val nextRow = colliders.maxOf { it.row + it.rowSpan }
                    if (nextRow + candidate.rowSpan > GRID_MAX_ROWS) {
                        val open = findFirstOpenSlot(result, candidate.colSpan, candidate.rowSpan)
                        candidate = candidate.copy(col = open.first, row = open.second)
                        break
                    }
                    candidate = candidate.copy(row = nextRow)
                }

                placed.add(candidate)
                result[candidate.widgetKey] = candidate
            }

            return result
        }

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
            val bottom = placements.values.maxOfOrNull { it.row + it.rowSpan } ?: 0
            return 0 to bottom.coerceAtMost(GRID_MAX_ROWS - rowSpan)
        }
    }
}

