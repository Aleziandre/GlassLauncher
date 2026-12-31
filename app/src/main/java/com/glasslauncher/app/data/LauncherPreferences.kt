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

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "glass_launcher_v2_prefs")

class LauncherPreferences(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val SURFACE_EFFECT = stringPreferencesKey("surface_effect")
        val USE_THEME_BACKDROP = booleanPreferencesKey("use_theme_backdrop")
        val FROST_OPACITY = floatPreferencesKey("frost_opacity")
        val CLOCK_STYLE = stringPreferencesKey("clock_style")
        val CLOCK_SCALE = floatPreferencesKey("clock_scale")
        val CLOCK_ALIGNMENT = stringPreferencesKey("clock_alignment")
        val SHOW_BATTERY_IN_CLOCK = booleanPreferencesKey("show_battery_in_clock")
        val TOP_SPACE_FRACTION = floatPreferencesKey("top_space_fraction")
        val FONT_STYLE = stringPreferencesKey("font_style")
        val ICON_STYLE = stringPreferencesKey("icon_style")
        val ICON_SIZE = stringPreferencesKey("icon_size")
        val APP_ALIGNMENT = stringPreferencesKey("app_alignment")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val FAVORITES_JSON = stringPreferencesKey("favorites_json")
        val HIDDEN_JSON = stringPreferencesKey("hidden_json")
        val BUILTIN_WIDGETS_JSON = stringPreferencesKey("builtin_widgets_json")
        val HOSTED_WIDGETS_JSON = stringPreferencesKey("hosted_widgets_json")
        val WIDGET_PLACEMENTS_JSON = stringPreferencesKey("widget_placements_json")
        val TASKS_JSON = stringPreferencesKey("tasks_json")
        val NOTES_JSON = stringPreferencesKey("notes_json")
    }

    val settingsFlow: Flow<LauncherSettings> = context.dataStore.data.map { prefs ->
        val themePreset = prefs[Keys.THEME_PRESET]
            ?.let { runCatching { GlassThemePreset.valueOf(it) }.getOrNull() }
            ?: GlassThemePreset.OBSIDIAN_MONO

        val surfaceEffect = prefs[Keys.SURFACE_EFFECT]
            ?.let { runCatching { SurfaceEffect.valueOf(it) }.getOrNull() }
            ?: SurfaceEffect.GLASSMORPHISM

        val clockStyle = prefs[Keys.CLOCK_STYLE]
            ?.let { runCatching { ClockStyle.valueOf(it) }.getOrNull() }
            ?: ClockStyle.SPLIT_DAY

        val clockAlignment = prefs[Keys.CLOCK_ALIGNMENT]
            ?.let { runCatching { AppAlignment.valueOf(it) }.getOrNull() }
            ?: AppAlignment.CENTER

        val fontStyle = prefs[Keys.FONT_STYLE]
            ?.let { runCatching { FontStyleOption.valueOf(it) }.getOrNull() }
            ?: FontStyleOption.GEOMETRIC

        val iconStyle = prefs[Keys.ICON_STYLE]
            ?.let { runCatching { IconStyleOption.valueOf(it) }.getOrNull() }
            ?: IconStyleOption.MONO_LINE

        val iconSize = prefs[Keys.ICON_SIZE]
            ?.let { runCatching { IconSizeOption.valueOf(it) }.getOrNull() }
            ?: IconSizeOption.MEDIUM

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
                BuiltInWidgetType.VOLUME_KNOB,
                BuiltInWidgetType.BRIGHTNESS_BAR,
                BuiltInWidgetType.CLOCK_WIDGET,
                BuiltInWidgetType.BATTERY_STATUS
            )

        val hostedWidgetIds = prefs[Keys.HOSTED_WIDGETS_JSON]
            ?.let { runCatching { json.decodeFromString<List<Int>>(it) }.getOrNull() }
            ?: emptyList()

        val placements = prefs[Keys.WIDGET_PLACEMENTS_JSON]
            ?.let { runCatching { json.decodeFromString<Map<String, WidgetGridPlacement>>(it) }.getOrNull() }
            ?: LauncherSettings.defaultWidgetPlacements()

        val tasks = prefs[Keys.TASKS_JSON]
            ?.let { runCatching { json.decodeFromString<List<TaskItem>>(it) }.getOrNull() }
            ?: LauncherSettings.defaultTasks()

        val notes = prefs[Keys.NOTES_JSON]
            ?.let { runCatching { json.decodeFromString<List<NoteItem>>(it) }.getOrNull() }
            ?: LauncherSettings.defaultNotes()

        LauncherSettings(
            themePreset = themePreset,
            surfaceEffect = surfaceEffect,
            useThemeBackdrop = prefs[Keys.USE_THEME_BACKDROP] ?: (themePreset != GlassThemePreset.WALLPAPER_GLASS),
            frostOpacity = (prefs[Keys.FROST_OPACITY] ?: 0.25f).coerceIn(0.10f, 0.95f),
            clockStyle = clockStyle,
            clockScale = (prefs[Keys.CLOCK_SCALE] ?: 1.0f).coerceIn(0.70f, 1.45f),
            clockAlignment = clockAlignment,
            showBatteryInClock = prefs[Keys.SHOW_BATTERY_IN_CLOCK] ?: true,
            topSpaceFraction = (prefs[Keys.TOP_SPACE_FRACTION] ?: 0.34f).coerceIn(0.18f, 0.70f),
            fontStyle = fontStyle,
            iconStyle = iconStyle,
            iconSize = iconSize,
            appAlignment = alignment,
            sortOrder = sortOrder,
            favoritePackages = favorites,
            hiddenPackages = hidden,
            enabledBuiltInWidgets = builtInWidgets,
            hostedAppWidgetIds = hostedWidgetIds,
            widgetPlacements = placements,
            tasks = tasks,
            notes = notes
        )
    }

    /**
     * Applies a full curated Theme Studio look (colors, signature clock style, font, icon treatment, backdrop)
     * in one atomic DataStore edit.
     */
    suspend fun applyFullTheme(preset: GlassThemePreset) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_PRESET] = preset.name
            when (preset) {
                GlassThemePreset.OBSIDIAN_MONO -> {
                    prefs[Keys.USE_THEME_BACKDROP] = true
                    prefs[Keys.CLOCK_STYLE] = ClockStyle.SPLIT_DAY.name
                    prefs[Keys.CLOCK_ALIGNMENT] = AppAlignment.CENTER.name
                    prefs[Keys.FONT_STYLE] = FontStyleOption.GEOMETRIC.name
                    prefs[Keys.ICON_STYLE] = IconStyleOption.MONO_LINE.name
                    prefs[Keys.SURFACE_EFFECT] = SurfaceEffect.GLASSMORPHISM.name
                    prefs[Keys.FROST_OPACITY] = 0.25f
                }
                GlassThemePreset.SAKURA_INK -> {
                    prefs[Keys.USE_THEME_BACKDROP] = true
                    prefs[Keys.CLOCK_STYLE] = ClockStyle.MINIMAL_CLASSIC.name
                    prefs[Keys.CLOCK_ALIGNMENT] = AppAlignment.LEFT.name
                    prefs[Keys.FONT_STYLE] = FontStyleOption.SOFT_ROUNDED.name
                    prefs[Keys.ICON_STYLE] = IconStyleOption.MONO_LINE.name
                    prefs[Keys.SURFACE_EFFECT] = SurfaceEffect.NEUMORPHISM.name
                    prefs[Keys.FROST_OPACITY] = 0.32f
                }
                GlassThemePreset.SUNSET_STREET -> {
                    prefs[Keys.USE_THEME_BACKDROP] = true
                    prefs[Keys.CLOCK_STYLE] = ClockStyle.CHUNKY_RETRO.name
                    prefs[Keys.CLOCK_ALIGNMENT] = AppAlignment.LEFT.name
                    prefs[Keys.FONT_STYLE] = FontStyleOption.BOLD_DISPLAY.name
                    prefs[Keys.ICON_STYLE] = IconStyleOption.TINTED_BADGE.name
                    prefs[Keys.SURFACE_EFFECT] = SurfaceEffect.GLASSMORPHISM.name
                    prefs[Keys.FROST_OPACITY] = 0.30f
                }
                GlassThemePreset.COBALT_WAVE -> {
                    prefs[Keys.USE_THEME_BACKDROP] = true
                    prefs[Keys.CLOCK_STYLE] = ClockStyle.STACKED_ARCH.name
                    prefs[Keys.CLOCK_ALIGNMENT] = AppAlignment.LEFT.name
                    prefs[Keys.FONT_STYLE] = FontStyleOption.EDITORIAL_SERIF.name
                    prefs[Keys.ICON_STYLE] = IconStyleOption.MONO_LINE.name
                    prefs[Keys.SURFACE_EFFECT] = SurfaceEffect.LIQUID_GLASS.name
                    prefs[Keys.FROST_OPACITY] = 0.28f
                }
                GlassThemePreset.PAPER_MINIMAL -> {
                    prefs[Keys.USE_THEME_BACKDROP] = true
                    prefs[Keys.CLOCK_STYLE] = ClockStyle.SPLIT_DAY.name
                    prefs[Keys.CLOCK_ALIGNMENT] = AppAlignment.CENTER.name
                    prefs[Keys.FONT_STYLE] = FontStyleOption.MONO_TECH.name
                    prefs[Keys.ICON_STYLE] = IconStyleOption.MONO_LINE.name
                    prefs[Keys.SURFACE_EFFECT] = SurfaceEffect.NEUMORPHISM.name
                    prefs[Keys.FROST_OPACITY] = 0.35f
                }
                GlassThemePreset.WALLPAPER_GLASS -> {
                    prefs[Keys.USE_THEME_BACKDROP] = false
                    prefs[Keys.CLOCK_STYLE] = ClockStyle.SPLIT_DAY.name
                    prefs[Keys.CLOCK_ALIGNMENT] = AppAlignment.CENTER.name
                    prefs[Keys.FONT_STYLE] = FontStyleOption.GEOMETRIC.name
                    prefs[Keys.ICON_STYLE] = IconStyleOption.ORIGINAL_COLOR.name
                    prefs[Keys.SURFACE_EFFECT] = SurfaceEffect.LIQUID_GLASS.name
                    prefs[Keys.FROST_OPACITY] = 0.25f
                }
            }
        }
    }

    suspend fun setThemePreset(preset: GlassThemePreset) {
        context.dataStore.edit { it[Keys.THEME_PRESET] = preset.name }
    }

    suspend fun setUseThemeBackdrop(useBackdrop: Boolean) {
        context.dataStore.edit { it[Keys.USE_THEME_BACKDROP] = useBackdrop }
    }

    suspend fun setSurfaceEffect(effect: SurfaceEffect) {
        context.dataStore.edit { it[Keys.SURFACE_EFFECT] = effect.name }
    }

    suspend fun setFrostOpacity(opacity: Float) {
        context.dataStore.edit { it[Keys.FROST_OPACITY] = opacity.coerceIn(0.10f, 0.95f) }
    }

    suspend fun setClockStyle(style: ClockStyle) {
        context.dataStore.edit { it[Keys.CLOCK_STYLE] = style.name }
    }

    suspend fun setClockScale(scale: Float) {
        context.dataStore.edit { it[Keys.CLOCK_SCALE] = scale.coerceIn(0.70f, 1.45f) }
    }

    suspend fun setClockAlignment(alignment: AppAlignment) {
        context.dataStore.edit { it[Keys.CLOCK_ALIGNMENT] = alignment.name }
    }

    suspend fun setShowBatteryInClock(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_BATTERY_IN_CLOCK] = show }
    }

    suspend fun setTopSpaceFraction(fraction: Float) {
        context.dataStore.edit { it[Keys.TOP_SPACE_FRACTION] = fraction.coerceIn(0.18f, 0.70f) }
    }

    suspend fun setFontStyle(font: FontStyleOption) {
        context.dataStore.edit { it[Keys.FONT_STYLE] = font.name }
    }

    suspend fun setIconStyle(style: IconStyleOption) {
        context.dataStore.edit { it[Keys.ICON_STYLE] = style.name }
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

    suspend fun saveWidgetPlacements(placements: Map<String, WidgetGridPlacement>) {
        context.dataStore.edit { it[Keys.WIDGET_PLACEMENTS_JSON] = json.encodeToString(placements) }
    }

    suspend fun saveTasks(tasks: List<TaskItem>) {
        context.dataStore.edit { it[Keys.TASKS_JSON] = json.encodeToString(tasks) }
    }

    suspend fun saveNotes(notes: List<NoteItem>) {
        context.dataStore.edit { it[Keys.NOTES_JSON] = json.encodeToString(notes) }
    }
}
