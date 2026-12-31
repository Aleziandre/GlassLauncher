package com.glasslauncher.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glasslauncher.app.data.AppAlignment
import com.glasslauncher.app.data.AppNotificationItem
import com.glasslauncher.app.data.AppRepository
import com.glasslauncher.app.data.AppSortOrder
import com.glasslauncher.app.data.BuiltInWidgetType
import com.glasslauncher.app.data.GlassThemePreset
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.data.LauncherNotificationService
import com.glasslauncher.app.data.LauncherPreferences
import com.glasslauncher.app.data.LauncherSettings
import com.glasslauncher.app.data.NoteItem
import com.glasslauncher.app.data.TaskItem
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

    // --- Theme & Layout Preferences ---

    fun setThemePreset(preset: GlassThemePreset) {
        viewModelScope.launch { preferences.setThemePreset(preset) }
    }

    fun setSurfaceEffect(effect: com.glasslauncher.app.data.SurfaceEffect) {
        viewModelScope.launch { preferences.setSurfaceEffect(effect) }
    }

    fun setFrostOpacity(opacity: Float) {
        viewModelScope.launch { preferences.setFrostOpacity(opacity) }
    }

    fun setIconSize(size: com.glasslauncher.app.data.IconSizeOption) {
        viewModelScope.launch { preferences.setIconSize(size) }
    }

    fun setAppAlignment(alignment: AppAlignment) {
        viewModelScope.launch { preferences.setAppAlignment(alignment) }
    }

    fun setSortOrder(order: AppSortOrder) {
        viewModelScope.launch { preferences.setSortOrder(order) }
    }

    fun setShowAppIconsInAllApps(show: Boolean) {
        viewModelScope.launch { preferences.setShowAppIconsInAllApps(show) }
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
                // Also remove from favorites if hiding
                val favs = uiState.value.settings.favoritePackages.filterNot { it == packageName }
                preferences.saveFavorites(favs)
            }
            preferences.saveHiddenPackages(current)
        }
    }

    // --- Widgets Management ---

    fun toggleBuiltInWidget(widget: BuiltInWidgetType) {
        viewModelScope.launch {
            val current = uiState.value.settings.enabledBuiltInWidgets.toMutableList()
            if (widget in current) {
                current.remove(widget)
            } else {
                current.add(widget)
            }
            preferences.saveBuiltInWidgets(current)
        }
    }

    fun addHostedAppWidgetId(widgetId: Int) {
        viewModelScope.launch {
            val current = uiState.value.settings.hostedAppWidgetIds.toMutableList()
            if (widgetId !in current) {
                current.add(widgetId)
                preferences.saveHostedWidgetIds(current)
            }
        }
    }

    fun removeHostedAppWidgetId(widgetId: Int) {
        viewModelScope.launch {
            val current = uiState.value.settings.hostedAppWidgetIds.filterNot { it == widgetId }
            preferences.saveHostedWidgetIds(current)
            val updatedSizes = uiState.value.settings.widgetSizes - "hosted_$widgetId"
            preferences.saveWidgetSizes(updatedSizes)
        }
    }

    fun updateWidgetSize(widgetKey: String, widthFraction: Float, heightDp: Float) {
        viewModelScope.launch {
            val clamped = com.glasslauncher.app.data.WidgetSizeSpec(
                widthFraction = widthFraction.coerceIn(0.45f, 1.0f),
                heightDp = heightDp.coerceIn(96f, 480f)
            )
            val updated = uiState.value.settings.widgetSizes + (widgetKey to clamped)
            preferences.saveWidgetSizes(updated)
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

    fun updateTaskTitle(taskId: String, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val updated = uiState.value.settings.tasks.map { task ->
                if (task.id == taskId) task.copy(title = trimmed) else task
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
}
