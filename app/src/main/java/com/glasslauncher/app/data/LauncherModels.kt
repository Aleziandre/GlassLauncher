package com.glasslauncher.app.data

import android.graphics.drawable.Drawable
import kotlinx.serialization.Serializable

data class InstalledApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: Drawable? = null
)

data class AppNotificationItem(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val postTime: Long
)

@Serializable
enum class GlassThemePreset(val displayName: String) {
    LIGHT_MIST("Light Mist"),
    DARK_SMOKE("Dark Smoke"),
    WARM_SAND("Warm Sand"),
    MIDNIGHT_GLASS("Midnight")
}

@Serializable
enum class SurfaceEffect(val displayName: String) {
    GLASSMORPHISM("Glass"),
    LIQUID_GLASS("Liquid Glass"),
    NEUMORPHISM("Neumorphic"),
    FULL_FROST("Full Frost"),
    PURE_CLEAR("Pure Clear")
}

@Serializable
enum class IconSizeOption(val displayName: String, val sizeDp: Int) {
    SMALL("Small", 22),
    MEDIUM("Medium", 28),
    LARGE("Large", 36),
    XL("XL", 44)
}

@Serializable
enum class AppAlignment(val displayName: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

@Serializable
enum class AppSortOrder(val displayName: String) {
    ALPHABETICAL_ASC("A–Z"),
    ALPHABETICAL_DESC("Z–A")
}

@Serializable
data class TaskItem(
    val id: String,
    val title: String,
    val isCompleted: Boolean = false
)

@Serializable
data class NoteItem(
    val id: String,
    val title: String,
    val body: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
enum class BuiltInWidgetType(val displayName: String) {
    VOLUME_BRIGHTNESS("Volume & Brightness"),
    CLOCK_SUMMARY("Clock & Date"),
    BATTERY_STATUS("Device Status"),
    QUICK_FOCUS("Focus Counter")
}

@Serializable
data class WidgetSizeSpec(
    val widthFraction: Float = 1.0f,
    val heightDp: Float = 180f
)

@Serializable
data class LauncherSettings(
    val themePreset: GlassThemePreset = GlassThemePreset.LIGHT_MIST,
    val surfaceEffect: SurfaceEffect = SurfaceEffect.GLASSMORPHISM,
    val frostOpacity: Float = 0.25f,
    val iconSize: IconSizeOption = IconSizeOption.LARGE,
    val appAlignment: AppAlignment = AppAlignment.LEFT,
    val sortOrder: AppSortOrder = AppSortOrder.ALPHABETICAL_ASC,
    val showAppIconsInAllApps: Boolean = true,
    val showFavoritesIcons: Boolean = true,
    val favoritePackages: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val enabledBuiltInWidgets: List<BuiltInWidgetType> = listOf(
        BuiltInWidgetType.VOLUME_BRIGHTNESS,
        BuiltInWidgetType.CLOCK_SUMMARY,
        BuiltInWidgetType.BATTERY_STATUS
    ),
    val hostedAppWidgetIds: List<Int> = emptyList(),
    val widgetSizes: Map<String, WidgetSizeSpec> = emptyMap(),
    val tasks: List<TaskItem> = defaultTasks(),
    val notes: List<NoteItem> = defaultNotes()
) {
    companion object {
        fun defaultTasks(): List<TaskItem> = listOf(
            TaskItem(id = "t1", title = "Morning run in the park", isCompleted = true),
            TaskItem(id = "t2", title = "Finalize launcher frost opacity", isCompleted = false),
            TaskItem(id = "t3", title = "Pick up espresso beans", isCompleted = false)
        )

        fun defaultNotes(): List<NoteItem> = listOf(
            NoteItem(
                id = "n1",
                title = "Ideas",
                body = "Keep the home screen calm and uncluttered. Swipe left for widgets, right for quick thoughts."
            )
        )
    }
}
