package com.glasslauncher.app.data

import android.graphics.drawable.Drawable
import kotlinx.serialization.Serializable

data class InstalledApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    val originalLabel: String = label,
    val icon: Drawable? = null
)

data class AppNotificationItem(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val postTime: Long
)

data class MediaPlaybackInfo(
    val title: String,
    val artist: String,
    val packageName: String,
    val isPlaying: Boolean
)

data class CalendarEventPreview(
    val title: String,
    val timeLabel: String,
    val dayLabel: String = "Today",
    val startMillis: Long = 0L
)

@Serializable
enum class GlassThemePreset(
    val displayName: String,
    val subtitle: String
) {
    OBSIDIAN_MONO("Obsidian Mono", "Minimal black & white"),
    SAKURA_INK("Sakura Ink", "Botanical blush & espresso"),
    SUNSET_STREET("Sunset Street", "Warm twilight dusk"),
    COBALT_WAVE("Cobalt Wave", "Deep indigo glass"),
    PAPER_MINIMAL("Paper Minimal", "Crisp light monochrome"),
    WALLPAPER_GLASS("Wallpaper Glass", "Your live wallpaper")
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
enum class ClockStyle(val displayName: String) {
    SPLIT_DAY("Split Day"),
    MINIMAL_CLASSIC("Minimal"),
    CHUNKY_RETRO("Chunky"),
    STACKED_ARCH("Stacked"),
    ANALOG_HAIRLINE("Analog")
}

@Serializable
enum class FontStyleOption(val displayName: String) {
    GEOMETRIC("Geometric"),
    THIN_MINIMAL("Thin"),
    MONO_TECH("Mono"),
    EDITORIAL_SERIF("Serif"),
    SOFT_ROUNDED("Soft"),
    BOLD_DISPLAY("Bold")
}

@Serializable
enum class IconStyleOption(val displayName: String) {
    MONO_LINE("Monochrome"),
    TINTED_BADGE("Tinted Badge"),
    ORIGINAL_COLOR("Full Color"),
    NONE("Text Only")
}

@Serializable
enum class IconSizeOption(val displayName: String, val sizeDp: Int) {
    SMALL("Small", 22),
    MEDIUM("Medium", 28),
    LARGE("Large", 34),
    XL("XL", 42)
}

@Serializable
enum class RowDensityOption(val displayName: String, val verticalPaddingDp: Int) {
    COMPACT("Compact", 6),
    COMFORTABLE("Comfortable", 10),
    LARGE("Large (56dp)", 15)
}

@Serializable
enum class HapticStrength(val displayName: String) {
    OFF("Off"),
    SUBTLE("Subtle"),
    CRISP("Crisp")
}

@Serializable
enum class QuickActionType(val displayName: String) {
    SEARCH("Search"),
    THEME_STUDIO("Themes"),
    CUSTOMIZE("Customize"),
    HIDDEN_APPS("Hidden Space"),
    NONE("Hidden")
}

data class AppShortcutItem(
    val id: String,
    val packageName: String,
    val label: String,
    val icon: Drawable? = null,
    val shortcutInfo: android.content.pm.ShortcutInfo
)

@Serializable
enum class AppSwipeAction(val displayName: String) {
    EXPAND_NOTIFICATION("Expand Notification"),
    DISMISS_NOTIFICATION("Dismiss Notification"),
    OPEN_SHORTCUTS("App Shortcuts & Menu"),
    PIN_FAVORITE("Pin / Unpin Favorite"),
    APP_INFO("App Info"),
    NONE("Off (Swipe Page)")
}

@Serializable
enum class SwipeDownAction(val displayName: String) {
    OPEN_SEARCH("Open Search"),
    NOTIFICATION_SHADE("Notifications")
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
data class AppFolder(
    val id: String,
    val name: String,
    val packageNames: List<String> = emptyList()
)

@Serializable
enum class TaskPriority(val displayName: String, val badge: String) {
    NORMAL("Normal", "·"),
    MEDIUM("Medium", "●"),
    HIGH("High", "!")
}

@Serializable
enum class TaskScheduleTag(val displayName: String) {
    TODAY("Today"),
    TOMORROW("Tomorrow"),
    UPCOMING("Soon"),
    DAILY("Daily")
}

@Serializable
data class TaskItem(
    val id: String,
    val title: String,
    val isCompleted: Boolean = false,
    val priority: TaskPriority = TaskPriority.NORMAL,
    val scheduleTag: TaskScheduleTag = TaskScheduleTag.TODAY,
    val completedEpochDay: Long = 0L,
    val createdAt: Long = 0L
)

@Serializable
enum class NoteCategoryTag(val displayName: String) {
    IDEA("Idea"),
    WORK("Work"),
    PERSONAL("Personal"),
    LIST("List")
}

@Serializable
data class NoteChecklistItem(
    val id: String,
    val text: String,
    val isChecked: Boolean = false
)

@Serializable
data class NoteItem(
    val id: String,
    val title: String,
    val body: String,
    val updatedAt: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false,
    val tag: NoteCategoryTag = NoteCategoryTag.IDEA,
    val isChecklist: Boolean = false,
    val checklistItems: List<NoteChecklistItem> = emptyList()
)

@Serializable
enum class BuiltInWidgetType(val displayName: String) {
    VOLUME_KNOB("Volume Knob"),
    BRIGHTNESS_BAR("Brightness"),
    MEDIA_PLAYER("Now Playing"),
    CLOCK_WIDGET("Custom Clock"),
    BATTERY_STATUS("Battery"),
    QUICK_FOCUS("Focus Timer"),
    AGENDA_CALENDAR("Upcoming Agenda"),
    TODAY_TASKS("Today's Tasks"),
    PINNED_NOTE("Sticky Note"),
    QUICK_TOGGLES("Quick System Hub"),
    DAY_PROGRESS("Daily Rhythm")
}

@Serializable
enum class AppWidgetThemeMode(val displayName: String, val subtitle: String) {
    SMART_HARMONIZE("Smart Harmonize", "Material You dynamic palette + balanced theme duotone tint"),
    MONO_CHAMELEON("Full Chameleon", "Pure monochrome / theme ink across all app widgets"),
    DYNAMIC_PALETTE_ONLY("Material You Only", "Recolors Android 12+ dynamic widgets while keeping photos natural")
}

@Serializable
enum class HostedWidgetThemeOverride(val displayName: String) {
    AUTO("Auto"),
    INVERT_DARK("Invert"),
    ORIGINAL("Original")
}

@Serializable
enum class DialShortcutKind(val displayName: String) {
    NAVIGATION("Navigation"),
    APP("App"),
    ACTION("Quick Tool")
}

@Serializable
data class DialShortcutItem(
    val id: String,
    val kind: DialShortcutKind,
    val label: String,
    val target: String
)

@Serializable
enum class AnimationStyle(val displayName: String, val subtitle: String) {
    FLUID_SPRING("Fluid Spring", "Balanced iOS & Material spring physics"),
    LIQUID_BOUNCE("Liquid Bounce", "Playful tactile elasticity & micro-overshoot"),
    VELVET_GLIDE("Velvet Glide", "Cinema-smooth quintic deceleration & parallax"),
    SILKY_EASE("Silky Ease", "Ultra-smooth decelerated glide"),
    SNAPPY("Snappy", "Crisp, instant high-stiffness response"),
    MINIMAL("Minimal", "Subtle low-motion crossfades")
}

@Serializable
enum class AppBubbleStyle(val displayName: String, val subtitle: String) {
    NATIVE_BUBBLE_BAR("Native Bubble Bar", "Top bubble row + floating window (background app stays visible)"),
    EDGE_FLOATING_ORB("Edge Floating Orb", "Compact draggable circle docked to screen edge")
}

@Serializable
enum class BubbleWindowLaunchMode(val displayName: String, val subtitle: String) {
    FREEFORM_POPUP("Floating Pop-Up", "Opens in floating window bounds so underlying app stays visible"),
    ADJACENT_SPLIT("Adjacent / Split", "Opens alongside active app without duplicating tasks"),
    FULL_SCREEN_SWITCH("Quick Switch", "Switches full-screen while keeping top bubble bar visible")
}

@Serializable
enum class RecentAppTapMode(val displayName: String) {
    SWITCH_APP("Switch to App"),
    OPEN_AS_BUBBLE("Open as Bubble")
}

@Serializable
data class WidgetGridPlacement(
    val widgetKey: String,
    val col: Int = 0,
    val row: Int = 0,
    val colSpan: Int = 2,
    val rowSpan: Int = 2
)

@Serializable
data class LauncherSettings(
    val themePreset: GlassThemePreset = GlassThemePreset.OBSIDIAN_MONO,
    val surfaceEffect: SurfaceEffect = SurfaceEffect.GLASSMORPHISM,
    val useThemeBackdrop: Boolean = true,
    val syncSystemWallpaper: Boolean = true,
    val syncLockScreenWallpaper: Boolean = false,
    val customWallpaperPath: String? = null,
    val wallpaperDim: Float = 0.28f,
    val frostOpacity: Float = 0.25f,
    val clockStyle: ClockStyle = ClockStyle.SPLIT_DAY,
    val clockScale: Float = 1.0f,
    val clockAlignment: AppAlignment = AppAlignment.CENTER,
    val showBatteryInClock: Boolean = true,
    val showNextCalendarEvent: Boolean = true,
    val showMediaOnHome: Boolean = true,
    val showTopShortcuts: Boolean = true,
    val showAppSectionHeaders: Boolean = true,
    val topSpaceFraction: Float = 0.36f,
    val bottomAnchorFavorites: Boolean = false,
    val fontStyle: FontStyleOption = FontStyleOption.GEOMETRIC,
    val labelScale: Float = 1.0f,
    val rowDensity: RowDensityOption = RowDensityOption.COMFORTABLE,
    val iconStyle: IconStyleOption = IconStyleOption.MONO_LINE,
    val iconSize: IconSizeOption = IconSizeOption.MEDIUM,
    val appAlignment: AppAlignment = AppAlignment.LEFT,
    val sortOrder: AppSortOrder = AppSortOrder.ALPHABETICAL_ASC,
    // Floating Overlay Tool Bubble & Radial Preset Dial
    val floatingBubbleEnabled: Boolean = false,
    val floatingBubbleOpacity: Float = 0.82f,
    val dialShortcuts: List<DialShortcutItem> = defaultDialShortcuts(),
    val appBubbleStyle: AppBubbleStyle = AppBubbleStyle.EDGE_FLOATING_ORB,
    val bubbleWindowLaunchMode: BubbleWindowLaunchMode = BubbleWindowLaunchMode.FULL_SCREEN_SWITCH,
    val snapAppBubblesToEdge: Boolean = false,
    val openAppBubblesInPopup: Boolean = false,
    val pinnedBubblePackages: List<String> = emptyList(),
    val showRecentsInQuickDial: Boolean = true,
    val floatingRecentsHoldOptions: Boolean = true,
    val floatingRecentsMaxCount: Int = 6,
    val floatingRecentsTapMode: RecentAppTapMode = RecentAppTapMode.SWITCH_APP,
    // One-Handed Ergonomics & Accessibility
    val leftHandedMode: Boolean = false,
    val alphabetRailHeightFraction: Float = 0.50f,
    val alphabetRailBottomOffsetDp: Int = 28,
    val bottomQuickAction: QuickActionType = QuickActionType.SEARCH,
    val swipeDownAction: SwipeDownAction = SwipeDownAction.OPEN_SEARCH,
    val doubleTapAction: QuickActionType = QuickActionType.THEME_STUDIO,
    val appSwipeRightAction: AppSwipeAction = AppSwipeAction.EXPAND_NOTIFICATION,
    val appSwipeLeftAction: AppSwipeAction = AppSwipeAction.NONE,
    val contrastProtection: Boolean = false,
    val reducedMotion: Boolean = false,
    val animationStyle: AnimationStyle = AnimationStyle.FLUID_SPRING,
    val animationSpeed: Float = 1.0f,
    val hapticStrength: HapticStrength = HapticStrength.CRISP,
    // Productivity & Smart Launcher
    val showInlineNotifications: Boolean = true,
    val autoLaunchSingleSearchResult: Boolean = true,
    val favoritePackages: List<String> = emptyList(),
    val recentPackages: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val customAppLabels: Map<String, String> = emptyMap(),
    val folders: List<AppFolder> = emptyList(),
    // Theme-Adaptive App Widgets & Built-in Widget State
    val adaptAppWidgetsToTheme: Boolean = false,
    val appWidgetThemeMode: AppWidgetThemeMode = AppWidgetThemeMode.SMART_HARMONIZE,
    val appWidgetGlassBackdrop: Boolean = false,
    val hostedWidgetThemeOverrides: Map<String, HostedWidgetThemeOverride> = emptyMap(),
    val completedFocusSessions: Int = 0,
    val focusDurationMinutes: Int = 25,
    val enabledBuiltInWidgets: List<BuiltInWidgetType> = listOf(
        BuiltInWidgetType.VOLUME_KNOB,
        BuiltInWidgetType.BRIGHTNESS_BAR,
        BuiltInWidgetType.MEDIA_PLAYER,
        BuiltInWidgetType.CLOCK_WIDGET,
        BuiltInWidgetType.BATTERY_STATUS,
        BuiltInWidgetType.TODAY_TASKS
    ),
    val hostedAppWidgetIds: List<Int> = emptyList(),
    val widgetPlacements: Map<String, WidgetGridPlacement> = defaultWidgetPlacements(),
    val tasks: List<TaskItem> = defaultTasks(),
    val notes: List<NoteItem> = defaultNotes()
) {
    companion object {
        fun defaultDialShortcuts(): List<DialShortcutItem> = listOf(
            DialShortcutItem("dial_home", DialShortcutKind.NAVIGATION, "Home", "HOME"),
            DialShortcutItem("dial_widgets", DialShortcutKind.NAVIGATION, "Widgets", "WIDGETS"),
            DialShortcutItem("dial_notes", DialShortcutKind.NAVIGATION, "Notes", "NOTES"),
            DialShortcutItem("dial_camera", DialShortcutKind.ACTION, "Camera", "CAMERA"),
            DialShortcutItem("dial_music", DialShortcutKind.ACTION, "Music", "PLAY_PAUSE")
        )

        fun defaultWidgetPlacements(): Map<String, WidgetGridPlacement> = mapOf(
            "builtin_${BuiltInWidgetType.VOLUME_KNOB.name}" to WidgetGridPlacement(
                widgetKey = "builtin_${BuiltInWidgetType.VOLUME_KNOB.name}",
                col = 0, row = 0, colSpan = 2, rowSpan = 2
            ),
            "builtin_${BuiltInWidgetType.BRIGHTNESS_BAR.name}" to WidgetGridPlacement(
                widgetKey = "builtin_${BuiltInWidgetType.BRIGHTNESS_BAR.name}",
                col = 2, row = 0, colSpan = 2, rowSpan = 2
            ),
            "builtin_${BuiltInWidgetType.MEDIA_PLAYER.name}" to WidgetGridPlacement(
                widgetKey = "builtin_${BuiltInWidgetType.MEDIA_PLAYER.name}",
                col = 0, row = 2, colSpan = 4, rowSpan = 1
            ),
            "builtin_${BuiltInWidgetType.CLOCK_WIDGET.name}" to WidgetGridPlacement(
                widgetKey = "builtin_${BuiltInWidgetType.CLOCK_WIDGET.name}",
                col = 0, row = 3, colSpan = 4, rowSpan = 2
            ),
            "builtin_${BuiltInWidgetType.BATTERY_STATUS.name}" to WidgetGridPlacement(
                widgetKey = "builtin_${BuiltInWidgetType.BATTERY_STATUS.name}",
                col = 0, row = 5, colSpan = 2, rowSpan = 1
            ),
            "builtin_${BuiltInWidgetType.QUICK_FOCUS.name}" to WidgetGridPlacement(
                widgetKey = "builtin_${BuiltInWidgetType.QUICK_FOCUS.name}",
                col = 2, row = 5, colSpan = 2, rowSpan = 1
            ),
            "builtin_${BuiltInWidgetType.TODAY_TASKS.name}" to WidgetGridPlacement(
                widgetKey = "builtin_${BuiltInWidgetType.TODAY_TASKS.name}",
                col = 0, row = 6, colSpan = 4, rowSpan = 2
            ),
            "builtin_${BuiltInWidgetType.AGENDA_CALENDAR.name}" to WidgetGridPlacement(
                widgetKey = "builtin_${BuiltInWidgetType.AGENDA_CALENDAR.name}",
                col = 0, row = 8, colSpan = 4, rowSpan = 2
            ),
            "builtin_${BuiltInWidgetType.PINNED_NOTE.name}" to WidgetGridPlacement(
                widgetKey = "builtin_${BuiltInWidgetType.PINNED_NOTE.name}",
                col = 0, row = 10, colSpan = 2, rowSpan = 2
            ),
            "builtin_${BuiltInWidgetType.DAY_PROGRESS.name}" to WidgetGridPlacement(
                widgetKey = "builtin_${BuiltInWidgetType.DAY_PROGRESS.name}",
                col = 2, row = 10, colSpan = 2, rowSpan = 2
            ),
            "builtin_${BuiltInWidgetType.QUICK_TOGGLES.name}" to WidgetGridPlacement(
                widgetKey = "builtin_${BuiltInWidgetType.QUICK_TOGGLES.name}",
                col = 0, row = 12, colSpan = 4, rowSpan = 1
            )
        )

        fun defaultTasks(): List<TaskItem> = listOf(
            TaskItem(
                id = "t1",
                title = "Morning run in the park",
                isCompleted = true,
                priority = TaskPriority.MEDIUM,
                scheduleTag = TaskScheduleTag.DAILY
            ),
            TaskItem(
                id = "t2",
                title = "Customize monochrome launcher theme",
                isCompleted = false,
                priority = TaskPriority.HIGH,
                scheduleTag = TaskScheduleTag.TODAY
            ),
            TaskItem(
                id = "t3",
                title = "Pick up espresso beans",
                isCompleted = false,
                priority = TaskPriority.NORMAL,
                scheduleTag = TaskScheduleTag.TODAY
            )
        )

        fun defaultNotes(): List<NoteItem> = listOf(
            NoteItem(
                id = "n1",
                title = "Ideas",
                body = "Swipe right for your widget grid, left for tasks & notes, down to search apps.",
                isPinned = true,
                tag = NoteCategoryTag.IDEA
            )
        )
    }
}
