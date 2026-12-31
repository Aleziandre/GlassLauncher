package com.glasslauncher.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "glass_launcher_prefs")

class LauncherPreferences(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val SURFACE_EFFECT = stringPreferencesKey("surface_effect")
        val FROST_OPACITY = floatPreferencesKey("frost_opacity")
        val ICON_SIZE = stringPreferencesKey("icon_size")
        val APP_ALIGNMENT = stringPreferencesKey("app_alignment")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val SHOW_ALL_APP_ICONS = booleanPreferencesKey("show_all_app_icons")
        val SHOW_FAV_ICONS = booleanPreferencesKey("show_fav_icons")
        val FAVORITES_JSON = stringPreferencesKey("favorites_json")
        val HIDDEN_JSON = stringPreferencesKey("hidden_json")
        val BUILTIN_WIDGETS_JSON = stringPreferencesKey("builtin_widgets_json")
        val HOSTED_WIDGETS_JSON = stringPreferencesKey("hosted_widgets_json")
        val WIDGET_SIZES_JSON = stringPreferencesKey("widget_sizes_json")
        val TASKS_JSON = stringPreferencesKey("tasks_json")
        val NOTES_JSON = stringPreferencesKey("notes_json")
    }

    val settingsFlow: Flow<LauncherSettings> = context.dataStore.data.map { prefs ->
        val themePreset = prefs[Keys.THEME_PRESET]
            ?.let { runCatching { GlassThemePreset.valueOf(it) }.getOrNull() }
            ?: GlassThemePreset.LIGHT_MIST

        val surfaceEffect = prefs[Keys.SURFACE_EFFECT]
            ?.let { runCatching { SurfaceEffect.valueOf(it) }.getOrNull() }
            ?: SurfaceEffect.GLASSMORPHISM

        val iconSize = prefs[Keys.ICON_SIZE]
            ?.let { runCatching { IconSizeOption.valueOf(it) }.getOrNull() }
            ?: IconSizeOption.LARGE

        val alignment = prefs[Keys.APP_ALIGNMENT]
            ?.let { runCatching { AppAlignment.valueOf(it) }.getOrNull() }
            ?: AppAlignment.LEFT

        val sortOrder = prefs[Keys.SORT_ORDER]
            ?.let { runCatching { AppSortOrder.valueOf(it) }.getOrNull() }
            ?: AppSortOrder.ALPHABETICAL_ASC

        val favorites = prefs[Keys.FAVORITES_JSON]
            ?.let { runCatching { json.decodeFromString<List<String>>(it) }.getOrNull() }
            ?: emptyList()

        val hidden = prefs[Keys.HIDDEN_JSON]
            ?.let { runCatching { json.decodeFromString<Set<String>>(it) }.getOrNull() }
            ?: emptySet()

        val builtInWidgets = prefs[Keys.BUILTIN_WIDGETS_JSON]
            ?.let { runCatching { json.decodeFromString<List<BuiltInWidgetType>>(it) }.getOrNull() }
            ?: listOf(
                BuiltInWidgetType.VOLUME_BRIGHTNESS,
                BuiltInWidgetType.CLOCK_SUMMARY,
                BuiltInWidgetType.BATTERY_STATUS
            )

        val hostedWidgetIds = prefs[Keys.HOSTED_WIDGETS_JSON]
            ?.let { runCatching { json.decodeFromString<List<Int>>(it) }.getOrNull() }
            ?: emptyList()

        val widgetSizes = prefs[Keys.WIDGET_SIZES_JSON]
            ?.let { runCatching { json.decodeFromString<Map<String, WidgetSizeSpec>>(it) }.getOrNull() }
            ?: emptyMap()

        val tasks = prefs[Keys.TASKS_JSON]
            ?.let { runCatching { json.decodeFromString<List<TaskItem>>(it) }.getOrNull() }
            ?: LauncherSettings.defaultTasks()

        val notes = prefs[Keys.NOTES_JSON]
            ?.let { runCatching { json.decodeFromString<List<NoteItem>>(it) }.getOrNull() }
            ?: LauncherSettings.defaultNotes()

        LauncherSettings(
            themePreset = themePreset,
            surfaceEffect = surfaceEffect,
            frostOpacity = (prefs[Keys.FROST_OPACITY] ?: 0.25f).coerceIn(0.10f, 0.95f),
            iconSize = iconSize,
            appAlignment = alignment,
            sortOrder = sortOrder,
            showAppIconsInAllApps = prefs[Keys.SHOW_ALL_APP_ICONS] ?: true,
            showFavoritesIcons = prefs[Keys.SHOW_FAV_ICONS] ?: true,
            favoritePackages = favorites,
            hiddenPackages = hidden,
            enabledBuiltInWidgets = builtInWidgets,
            hostedAppWidgetIds = hostedWidgetIds,
            widgetSizes = widgetSizes,
            tasks = tasks,
            notes = notes
        )
    }

    suspend fun setThemePreset(preset: GlassThemePreset) {
        context.dataStore.edit { it[Keys.THEME_PRESET] = preset.name }
    }

    suspend fun setSurfaceEffect(effect: SurfaceEffect) {
        context.dataStore.edit { it[Keys.SURFACE_EFFECT] = effect.name }
    }

    suspend fun setFrostOpacity(opacity: Float) {
        context.dataStore.edit { it[Keys.FROST_OPACITY] = opacity.coerceIn(0.10f, 0.95f) }
    }

    suspend fun setIconSize(size: IconSizeOption) {
        context.dataStore.edit { it[Keys.ICON_SIZE] = size.name }
    }

    suspend fun setAppAlignment(alignment: AppAlignment) {
        context.dataStore.edit { it[Keys.APP_ALIGNMENT] = alignment.name }
    }

    suspend fun setSortOrder(order: AppSortOrder) {
        context.dataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun setShowAppIconsInAllApps(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_ALL_APP_ICONS] = show }
    }

    suspend fun saveFavorites(packages: List<String>) {
        context.dataStore.edit { it[Keys.FAVORITES_JSON] = json.encodeToString(packages) }
    }

    suspend fun saveHiddenPackages(packages: Set<String>) {
        context.dataStore.edit { it[Keys.HIDDEN_JSON] = json.encodeToString(packages) }
    }

    suspend fun saveBuiltInWidgets(widgets: List<BuiltInWidgetType>) {
        context.dataStore.edit { it[Keys.BUILTIN_WIDGETS_JSON] = json.encodeToString(widgets) }
    }

    suspend fun saveHostedWidgetIds(ids: List<Int>) {
        context.dataStore.edit { it[Keys.HOSTED_WIDGETS_JSON] = json.encodeToString(ids) }
    }

    suspend fun saveWidgetSizes(sizes: Map<String, WidgetSizeSpec>) {
        context.dataStore.edit { it[Keys.WIDGET_SIZES_JSON] = json.encodeToString(sizes) }
    }

    suspend fun saveTasks(tasks: List<TaskItem>) {
        context.dataStore.edit { it[Keys.TASKS_JSON] = json.encodeToString(tasks) }
    }

    suspend fun saveNotes(notes: List<NoteItem>) {
        context.dataStore.edit { it[Keys.NOTES_JSON] = json.encodeToString(notes) }
    }
}
