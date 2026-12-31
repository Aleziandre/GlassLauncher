package com.glasslauncher.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "glass_launcher_v2_prefs")

/**
 * Stores the entire LauncherSettings snapshot cleanly as JSON in DataStore,
 * enabling atomic updates, zero-boilerplate schema evolution, and one-tap Backup & Restore.
 * Automatically migrates any v2.0 legacy keys on first read.
 */
class LauncherPreferences(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private object Keys {
        val SETTINGS_SNAPSHOT_JSON = stringPreferencesKey("settings_snapshot_v21_json")
        // Legacy v2.0 keys for seamless migration
        val LEGACY_THEME_PRESET = stringPreferencesKey("theme_preset")
        val LEGACY_FAVORITES_JSON = stringPreferencesKey("favorites_json")
        val LEGACY_TASKS_JSON = stringPreferencesKey("tasks_json")
        val LEGACY_NOTES_JSON = stringPreferencesKey("notes_json")
    }

    val settingsFlow: Flow<LauncherSettings> = context.dataStore.data.map { prefs ->
        val snapshot = prefs[Keys.SETTINGS_SNAPSHOT_JSON]
        if (snapshot != null) {
            runCatching { json.decodeFromString<LauncherSettings>(snapshot) }
                .getOrElse { LauncherSettings() }
        } else {
            migrateLegacyOrDefault(prefs)
        }
    }

    private fun migrateLegacyOrDefault(prefs: Preferences): LauncherSettings {
        val themePreset = prefs[Keys.LEGACY_THEME_PRESET]
            ?.let { runCatching { GlassThemePreset.valueOf(it) }.getOrNull() }
            ?: GlassThemePreset.OBSIDIAN_MONO
        val favs = prefs[Keys.LEGACY_FAVORITES_JSON]
            ?.let { runCatching { json.decodeFromString<List<String>>(it) }.getOrNull() }
            ?: emptyList()
        val tasks = prefs[Keys.LEGACY_TASKS_JSON]
            ?.let { runCatching { json.decodeFromString<List<TaskItem>>(it) }.getOrNull() }
            ?: LauncherSettings.defaultTasks()
        val notes = prefs[Keys.LEGACY_NOTES_JSON]
            ?.let { runCatching { json.decodeFromString<List<NoteItem>>(it) }.getOrNull() }
            ?: LauncherSettings.defaultNotes()

        return LauncherSettings(
            themePreset = themePreset,
            useThemeBackdrop = themePreset != GlassThemePreset.WALLPAPER_GLASS,
            favoritePackages = favs,
            tasks = tasks,
            notes = notes
        )
    }

    suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SETTINGS_SNAPSHOT_JSON]
                ?.let { runCatching { json.decodeFromString<LauncherSettings>(it) }.getOrNull() }
                ?: migrateLegacyOrDefault(prefs)
            val updated = transform(current)
            prefs[Keys.SETTINGS_SNAPSHOT_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun exportBackupJson(): String {
        val current = settingsFlow.first()
        return json.encodeToString(current)
    }

    suspend fun importBackupJson(rawJson: String): Result<LauncherSettings> {
        return runCatching {
            val decoded = json.decodeFromString<LauncherSettings>(rawJson)
            // Keep existing hostedAppWidgetIds since AppWidget IDs are device-local
            update { current ->
                decoded.copy(hostedAppWidgetIds = current.hostedAppWidgetIds)
            }
            decoded
        }
    }

    suspend fun applyFullTheme(preset: GlassThemePreset) {
        update { current ->
            val base = current.copy(customWallpaperPath = null)
            when (preset) {
                GlassThemePreset.OBSIDIAN_MONO -> base.copy(
                    themePreset = preset,
                    useThemeBackdrop = true,
                    clockStyle = ClockStyle.SPLIT_DAY,
                    clockAlignment = AppAlignment.CENTER,
                    fontStyle = FontStyleOption.GEOMETRIC,
                    iconStyle = IconStyleOption.MONO_LINE,
                    surfaceEffect = SurfaceEffect.GLASSMORPHISM,
                    frostOpacity = 0.25f
                )
                GlassThemePreset.SAKURA_INK -> base.copy(
                    themePreset = preset,
                    useThemeBackdrop = true,
                    clockStyle = ClockStyle.MINIMAL_CLASSIC,
                    clockAlignment = AppAlignment.LEFT,
                    fontStyle = FontStyleOption.SOFT_ROUNDED,
                    iconStyle = IconStyleOption.MONO_LINE,
                    surfaceEffect = SurfaceEffect.NEUMORPHISM,
                    frostOpacity = 0.32f
                )
                GlassThemePreset.SUNSET_STREET -> base.copy(
                    themePreset = preset,
                    useThemeBackdrop = true,
                    clockStyle = ClockStyle.CHUNKY_RETRO,
                    clockAlignment = AppAlignment.LEFT,
                    fontStyle = FontStyleOption.BOLD_DISPLAY,
                    iconStyle = IconStyleOption.TINTED_BADGE,
                    surfaceEffect = SurfaceEffect.GLASSMORPHISM,
                    frostOpacity = 0.30f
                )
                GlassThemePreset.COBALT_WAVE -> base.copy(
                    themePreset = preset,
                    useThemeBackdrop = true,
                    clockStyle = ClockStyle.STACKED_ARCH,
                    clockAlignment = AppAlignment.LEFT,
                    fontStyle = FontStyleOption.EDITORIAL_SERIF,
                    iconStyle = IconStyleOption.MONO_LINE,
                    surfaceEffect = SurfaceEffect.LIQUID_GLASS,
                    frostOpacity = 0.28f
                )
                GlassThemePreset.PAPER_MINIMAL -> base.copy(
                    themePreset = preset,
                    useThemeBackdrop = true,
                    clockStyle = ClockStyle.SPLIT_DAY,
                    clockAlignment = AppAlignment.CENTER,
                    fontStyle = FontStyleOption.MONO_TECH,
                    iconStyle = IconStyleOption.MONO_LINE,
                    surfaceEffect = SurfaceEffect.NEUMORPHISM,
                    frostOpacity = 0.35f
                )
                GlassThemePreset.WALLPAPER_GLASS -> current.copy(
                    themePreset = preset,
                    useThemeBackdrop = false,
                    clockStyle = ClockStyle.SPLIT_DAY,
                    clockAlignment = AppAlignment.CENTER,
                    fontStyle = FontStyleOption.GEOMETRIC,
                    iconStyle = IconStyleOption.ORIGINAL_COLOR,
                    surfaceEffect = SurfaceEffect.LIQUID_GLASS,
                    frostOpacity = 0.25f
                )
            }
        }
    }
}
