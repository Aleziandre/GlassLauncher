package com.glasslauncher.app.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ServiceInfo
import android.content.pm.ShortcutInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Process
import android.provider.MediaStore
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import com.glasslauncher.app.MainActivity
import com.glasslauncher.app.data.AppNotificationItem
import com.glasslauncher.app.data.DialShortcutItem
import com.glasslauncher.app.data.DialShortcutKind
import com.glasslauncher.app.data.LauncherNotificationService
import com.glasslauncher.app.data.LauncherPreferences
import com.glasslauncher.app.data.LauncherSettings
import com.glasslauncher.app.data.RecentAppTapMode
import com.glasslauncher.app.data.SystemBrightnessHelper
import com.glasslauncher.app.ui.components.expandAndroidNotificationShade
import com.glasslauncher.app.ui.theme.GlassPalette
import com.glasslauncher.app.ui.theme.toPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * System-wide floating theme-matched glass dial & free-floating app bubbles:
 * - Quick Tap on Control Dial: opens 180° Half-Circle Quick Controls (true 0–100% perceptual brightness,
 *   volume, media, torch, rotation, Recents, Home, Settings).
 * - Press & Hold on Control Dial: opens 90° Quarter-Arc Preset Dial (up to 10 customizable shortcuts).
 * - Press & Hold on any Recent App (or Floating App Bubble): blurs the background (Android 12+ native
 *   blur) and pops curved radial option wedges directly out of the dial with real Android App Shortcuts,
 *   Live Notifications preview, and Bubble Window toggle.
 * - Floating App Bubbles: leave any app floating freely around the screen just like the shortcut bubble;
 *   tap to jump straight back to that open app, hold for its radial shortcuts & alerts, or drag to the
 *   bottom ✕ pill to remove.
 */
class FloatingBubbleService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var audioManager: AudioManager
    private lateinit var launcherApps: LauncherApps
    private lateinit var preferences: LauncherPreferences

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var currentSettings: LauncherSettings = LauncherSettings()
    private var currentPalette: GlassPalette = currentSettings.themePreset.toPalette()
    private var latestNotifications: Map<String, List<AppNotificationItem>> = emptyMap()

    private var bubbleView: FrameLayout? = null
    private var bubbleGlyph: TextView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var quickControlsView: RadialQuickControlsView? = null
    private var radialDialView: RadialDialOverlayView? = null
    private var radialDialParams: WindowManager.LayoutParams? = null

    private data class FloatingAppBubbleHolder(
        val container: FrameLayout,
        val badgeView: TextView,
        val params: WindowManager.LayoutParams
    )
    private val appBubbles = LinkedHashMap<String, FloatingAppBubbleHolder>()
    private var dismissZoneView: TextView? = null
    private var dismissZoneActive = false

    private var isQuickControlsOpen = false
    private var isRadialOpen = false
    private var isTorchOn = false
    private var bubbleOpacity = 0.85f
    private var showControlDial = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        launcherApps = getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        preferences = LauncherPreferences(this)
        isRunning = true
        startForegroundSafe()

        serviceScope.launch {
            LauncherNotificationService.notificationsByPackage.collectLatest { map ->
                latestNotifications = map
                refreshAllAppBubbleBadges()
            }
        }

        serviceScope.launch {
            preferences.settingsFlow.collectLatest { settings ->
                currentSettings = settings
                currentPalette = settings.themePreset.toPalette()
                bubbleOpacity = settings.floatingBubbleOpacity.coerceIn(0.15f, 1.0f)
                applyThemeToBubbleView()
                applyThemeToAllAppBubbles()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        when (intent?.action) {
            ACTION_STOP -> {
                showControlDial = false
                removeRadialDial()
                removeQuickControls()
                removeBubble()
                hideDismissZone()
                if (appBubbles.isEmpty()) stopSelf()
                return START_NOT_STICKY
            }

            ACTION_ADD_APP_BUBBLE -> {
                val pkg = intent.getStringExtra(EXTRA_APP_PACKAGE)
                if (!pkg.isNullOrBlank()) {
                    addOrFocusAppBubble(pkg)
                    if (currentSettings.openAppBubblesInPopup) {
                        launchAppAsPopupWindow(pkg)
                    } else {
                        launchStandardSingleTask(pkg)
                    }
                }
                return START_STICKY
            }

            else -> {
                showControlDial = true
                bubbleOpacity = intent?.getFloatExtra(EXTRA_OPACITY, bubbleOpacity)?.coerceIn(0.15f, 1.0f) ?: bubbleOpacity
                if (bubbleView == null) {
                    showCollapsedBubble()
                } else {
                    applyThemeToBubbleView()
                }
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        mainHandler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
        removeRadialDial()
        removeQuickControls()
        removeBubble()
        removeAllAppBubbles()
        hideDismissZone()
    }

    private fun startForegroundSafe() {
        val channelId = "glasslauncher_floating_bubble"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Floating Quick Dial & App Bubbles",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Keeps GlassLauncher floating quick-controls dial and floating app bubbles active"
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingBubbleService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val notification = builder
            .setContentTitle("GlassLauncher Floating Dial Active")
            .setContentText("Tap for Quick Control Dial · Press & Hold for Radial Shortcuts")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(openAppIntent)
            .addAction(
                Notification.Action.Builder(null, "Hide Dial", stopIntent).build()
            )
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun applyThemeToBubbleView() {
        val container = bubbleView ?: return
        val glyph = bubbleGlyph ?: return
        val bgAlpha = (42f + bubbleOpacity * 204f).roundToInt().coerceIn(42, 246)
        val strokeAlpha = (120f + bubbleOpacity * 105f).roundToInt().coerceIn(120, 225)
        val bgColor = withAlpha(currentPalette.dialogBaseTint.toArgb(), bgAlpha)
        val strokeColor = withAlpha(currentPalette.accent.toArgb(), strokeAlpha)
        val iconColor = currentPalette.primaryTextOnCard.toArgb()

        container.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(bgColor)
            setStroke(dp(1.8f), strokeColor)
        }
        if (!isRadialOpen && !isQuickControlsOpen) {
            container.alpha = (0.32f + bubbleOpacity * 0.68f).coerceIn(0.32f, 1.0f)
        }
        glyph.setTextColor(iconColor)
    }

    private fun applyThemeToAllAppBubbles() {
        val bgAlpha = (44f + bubbleOpacity * 202f).roundToInt().coerceIn(44, 246)
        val strokeAlpha = (120f + bubbleOpacity * 105f).roundToInt().coerceIn(120, 225)
        val bgColor = withAlpha(currentPalette.dialogBaseTint.toArgb(), bgAlpha)
        val strokeColor = withAlpha(currentPalette.accent.toArgb(), strokeAlpha)
        val accentColor = currentPalette.accent.toArgb()
        val onAccentColor = currentPalette.onAccent.toArgb()

        appBubbles.values.forEach { holder ->
            holder.container.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(bgColor)
                setStroke(dp(1.8f), strokeColor)
            }
            holder.container.alpha = (0.36f + bubbleOpacity * 0.64f).coerceIn(0.36f, 1.0f)
            holder.badgeView.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(accentColor)
                setStroke(dp(1), bgColor)
            }
            holder.badgeView.setTextColor(onAccentColor)
        }
    }

    private fun refreshAllAppBubbleBadges() {
        appBubbles.forEach { (pkg, holder) ->
            val count = latestNotifications[pkg]?.size ?: 0
            if (count > 0) {
                holder.badgeView.visibility = View.VISIBLE
                holder.badgeView.text = count.coerceAtMost(99).toString()
            } else {
                holder.badgeView.visibility = View.GONE
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showCollapsedBubble() {
        removeBubble()

        val sizePx = dp(54)
        val container = FrameLayout(this).apply {
            elevation = dp(10).toFloat()
        }

        val glyph = TextView(this).apply {
            text = "◎"
            textSize = 21f
            gravity = Gravity.CENTER
        }
        container.addView(
            glyph,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        bubbleView = container
        bubbleGlyph = glyph
        applyThemeToBubbleView()

        val metrics = resources.displayMetrics
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = metrics.widthPixels - sizePx - dp(12)
            y = (metrics.heightPixels * 0.68f).toInt()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDraggingBubble = false
        var radialTriggeredThisGesture = false

        val longPressRunnable = Runnable {
            if (!isDraggingBubble && !isQuickControlsOpen) {
                radialTriggeredThisGesture = true
                container.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                val loc = IntArray(2)
                container.getLocationOnScreen(loc)
                val anchorX = loc[0] + container.width * 0.5f
                val anchorY = loc[1] + container.height * 0.5f
                container.alpha = 0f
                showRadialDial(anchorX, anchorY)
            }
        }

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDraggingBubble = false
                    radialTriggeredThisGesture = false
                    container.animate().scaleX(0.92f).scaleY(0.92f).setDuration(90).start()
                    mainHandler.removeCallbacks(longPressRunnable)
                    mainHandler.postDelayed(longPressRunnable, HOLD_TO_DIAL_MS)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (radialTriggeredThisGesture) {
                        radialDialView?.updateSlidePointer(event.rawX, event.rawY)
                        return@setOnTouchListener true
                    }
                    val dx = (event.rawX - initialTouchX).roundToInt()
                    val dy = (event.rawY - initialTouchY).roundToInt()
                    if (!isDraggingBubble && (abs(dx) > dp(10) || abs(dy) > dp(10))) {
                        isDraggingBubble = true
                        mainHandler.removeCallbacks(longPressRunnable)
                    }
                    if (isDraggingBubble) {
                        params.x = initialX + dx
                        params.y = (initialY + dy).coerceIn(dp(42), metrics.heightPixels - sizePx - dp(54))
                        runCatching { windowManager.updateViewLayout(container, params) }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    container.animate().scaleX(1f).scaleY(1f).setDuration(110).start()

                    if (radialTriggeredThisGesture) {
                        val dial = radialDialView
                        if (event.action == MotionEvent.ACTION_UP && dial != null) {
                            dial.updateSlidePointer(event.rawX, event.rawY)
                            val chosen = dial.getHoveredShortcut()
                            if (chosen != null) {
                                container.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                removeRadialDial()
                                executeDialShortcut(chosen)
                            } else {
                                container.visibility = View.GONE
                                dial.latchForTapMode()
                            }
                        } else {
                            removeRadialDial()
                        }
                        radialTriggeredThisGesture = false
                        return@setOnTouchListener true
                    }

                    if (!isDraggingBubble && event.action == MotionEvent.ACTION_UP) {
                        toggleQuickControlsDial()
                    } else if (isDraggingBubble) {
                        val screenW = resources.displayMetrics.widthPixels
                        val targetX = if (params.x + sizePx / 2 < screenW / 2) {
                            dp(10)
                        } else {
                            screenW - sizePx - dp(10)
                        }
                        ValueAnimator.ofInt(params.x, targetX).apply {
                            duration = 200
                            interpolator = DecelerateInterpolator()
                            addUpdateListener { anim ->
                                params.x = anim.animatedValue as Int
                                runCatching { windowManager.updateViewLayout(container, params) }
                            }
                            start()
                        }
                    }
                    true
                }

                else -> false
            }
        }

        bubbleParams = params
        runCatching { windowManager.addView(container, params) }
    }

    // --- Free-Floating App Bubbles (Leave floating anywhere like the shortcut bubble!) ---

    @SuppressLint("ClickableViewAccessibility")
    private fun addOrFocusAppBubble(packageName: String) {
        recordRecentPackageAsync(packageName)
        if (packageName in appBubbles) {
            // Subtle attention pulse on already-floating bubble
            appBubbles[packageName]?.container?.let { c ->
                c.animate().scaleX(1.12f).scaleY(1.12f).setDuration(110).withEndAction {
                    c.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                }.start()
            }
            return
        }

        val sizePx = dp(54)
        val container = FrameLayout(this).apply {
            elevation = dp(10).toFloat()
            clipChildren = false
            clipToPadding = false
        }

        val appIcon = runCatching { packageManager.getApplicationIcon(packageName) }.getOrNull()
        val iconView = ImageView(this).apply {
            if (appIcon != null) setImageDrawable(appIcon)
            else setImageResource(android.R.drawable.sym_def_app_icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(11), dp(11), dp(11), dp(11))
        }
        container.addView(
            iconView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val badgeView = TextView(this).apply {
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        val notifCount = latestNotifications[packageName]?.size ?: 0
        if (notifCount > 0) {
            badgeView.visibility = View.VISIBLE
            badgeView.text = notifCount.coerceAtMost(99).toString()
        }
        container.addView(
            badgeView,
            FrameLayout.LayoutParams(dp(18), dp(18), Gravity.TOP or Gravity.END).apply {
                topMargin = dp(1)
                marginEnd = dp(1)
            }
        )

        val metrics = resources.displayMetrics
        val stackIndex = appBubbles.size
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(14)
            y = ((metrics.heightPixels * 0.24f).toInt() + stackIndex * dp(66))
                .coerceIn(dp(64), metrics.heightPixels - sizePx - dp(120))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var dragged = false
        var held = false

        val holdToRadialMenu = Runnable {
            if (!dragged) {
                held = true
                container.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                val loc = IntArray(2)
                container.getLocationOnScreen(loc)
                val anchorX = loc[0] + container.width * 0.5f
                val anchorY = loc[1] + container.height * 0.5f
                openStandaloneAppSubDial(
                    packageName = packageName,
                    anchorX = anchorX,
                    anchorY = anchorY,
                    isAlreadyFloatingBubble = true
                )
            }
        }

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    dragged = false
                    held = false
                    container.animate().scaleX(0.91f).scaleY(0.91f).setDuration(85).start()
                    mainHandler.removeCallbacks(holdToRadialMenu)
                    mainHandler.postDelayed(holdToRadialMenu, 360L)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (held) return@setOnTouchListener true
                    val dx = (event.rawX - touchX).roundToInt()
                    val dy = (event.rawY - touchY).roundToInt()
                    if (!dragged && (abs(dx) > dp(8) || abs(dy) > dp(8))) {
                        dragged = true
                        mainHandler.removeCallbacks(holdToRadialMenu)
                        showDismissZone()
                    }
                    if (dragged) {
                        val maxX = metrics.widthPixels - sizePx - dp(6)
                        val maxY = metrics.heightPixels - sizePx - dp(24)
                        params.x = (initialX + dx).coerceIn(dp(6), maxX)
                        params.y = (initialY + dy).coerceIn(dp(36), maxY)

                        val inDismiss = params.y > metrics.heightPixels - sizePx - dp(96) &&
                            abs((params.x + sizePx / 2) - metrics.widthPixels / 2) < dp(110)
                        if (inDismiss != dismissZoneActive) {
                            dismissZoneActive = inDismiss
                            updateDismissZoneHighlight(inDismiss)
                            if (inDismiss) {
                                container.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                        }
                        container.alpha = if (inDismiss) 0.48f else (0.36f + bubbleOpacity * 0.64f).coerceIn(0.36f, 1.0f)
                        runCatching { windowManager.updateViewLayout(container, params) }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(holdToRadialMenu)
                    container.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                    val wasInDismiss = dismissZoneActive
                    hideDismissZone()
                    if (held) return@setOnTouchListener true

                    if (!dragged && event.action == MotionEvent.ACTION_UP) {
                        container.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        // Default: seamlessly take the user straight back to that open app!
                        if (currentSettings.openAppBubblesInPopup) {
                            launchAppAsPopupWindow(packageName)
                        } else {
                            launchStandardSingleTask(packageName)
                        }
                    } else if (dragged) {
                        if (wasInDismiss) {
                            container.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            removeAppBubble(packageName)
                        } else {
                            container.alpha = (0.36f + bubbleOpacity * 0.64f).coerceIn(0.36f, 1.0f)
                            // Leave floating right where the user dropped it (or snap to edge if user enabled edge-snap)
                            if (currentSettings.snapAppBubblesToEdge) {
                                val screenW = resources.displayMetrics.widthPixels
                                val targetX = if (params.x + sizePx / 2 < screenW / 2) dp(10) else screenW - sizePx - dp(10)
                                ValueAnimator.ofInt(params.x, targetX).apply {
                                    duration = 190
                                    interpolator = DecelerateInterpolator()
                                    addUpdateListener { anim ->
                                        params.x = anim.animatedValue as Int
                                        runCatching { windowManager.updateViewLayout(container, params) }
                                    }
                                    start()
                                }
                            }
                        }
                    }
                    true
                }

                else -> false
            }
        }

        appBubbles[packageName] = FloatingAppBubbleHolder(container, badgeView, params)
        applyThemeToAllAppBubbles()
        runCatching { windowManager.addView(container, params) }

        val updatedPinned = appBubbles.keys.toList()
        serviceScope.launch {
            preferences.update { it.copy(pinnedBubblePackages = updatedPinned) }
        }
    }

    private fun removeAppBubble(packageName: String) {
        appBubbles.remove(packageName)?.let { holder ->
            runCatching { windowManager.removeView(holder.container) }
        }
        val updatedPinned = appBubbles.keys.toList()
        serviceScope.launch {
            preferences.update { it.copy(pinnedBubblePackages = updatedPinned) }
        }
        if (!showControlDial && appBubbles.isEmpty()) {
            stopSelf()
        }
    }

    private fun removeAllAppBubbles() {
        appBubbles.values.forEach { holder ->
            runCatching { windowManager.removeView(holder.container) }
        }
        appBubbles.clear()
    }

    private fun showDismissZone() {
        if (dismissZoneView != null) return
        dismissZoneActive = false
        val pill = TextView(this).apply {
            text = "✕  Drop to remove"
            textSize = 12.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(10), dp(18), dp(10))
            elevation = dp(12).toFloat()
            alpha = 0f
            scaleX = 0.85f
            scaleY = 0.85f
        }
        dismissZoneView = pill
        updateDismissZoneHighlight(false)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(42)
        }
        runCatching { windowManager.addView(pill, params) }
        pill.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(150).start()
    }

    private fun updateDismissZoneHighlight(active: Boolean) {
        val pill = dismissZoneView ?: return
        val bgArgb = if (active) currentPalette.error.toArgb() else currentPalette.dialogBaseTint.toArgb()
        val strokeArgb = if (active) currentPalette.error.toArgb() else currentPalette.accent.toArgb()
        val txtArgb = if (active) Color.WHITE else currentPalette.primaryTextOnCard.toArgb()
        pill.setTextColor(txtArgb)
        pill.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(24f).toFloat()
            setColor(withAlpha(bgArgb, if (active) 225 else 205))
            setStroke(dp(1.2f), withAlpha(strokeArgb, if (active) 255 else 130))
        }
        val targetScale = if (active) 1.08f else 1f
        pill.animate().scaleX(targetScale).scaleY(targetScale).setDuration(110).start()
    }

    private fun hideDismissZone() {
        dismissZoneActive = false
        dismissZoneView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        dismissZoneView = null
    }

    // --- Single-Task App Launching (Zero Duplicate Recents!) ---

    private fun launchStandardSingleTask(packageName: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            )
        } ?: return
        recordRecentPackageAsync(packageName)
        runCatching { startActivity(launch) }
    }

    private fun launchAppAsPopupWindow(packageName: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return
        recordRecentPackageAsync(packageName)
        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        )
        val metrics = resources.displayMetrics
        val marginX = dp(14)
        val topInset = (metrics.heightPixels * 0.14f).roundToInt()
        val bottomInset = (metrics.heightPixels * 0.86f).roundToInt()
        val floatingBounds = Rect(marginX, topInset, metrics.widthPixels - marginX, bottomInset)

        val options = ActivityOptions.makeBasic().apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                setLaunchBounds(floatingBounds)
            }
            runCatching {
                val method = ActivityOptions::class.java.getMethod(
                    "setLaunchWindowingMode",
                    Int::class.javaPrimitiveType
                )
                method.invoke(this, 5) // WINDOWING_MODE_FREEFORM
            }
        }
        runCatching {
            startActivity(launchIntent, options.toBundle())
        }.onFailure {
            launchStandardSingleTask(packageName)
        }
    }

    private fun recordRecentPackageAsync(packageName: String) {
        serviceScope.launch {
            preferences.update { current ->
                val updatedRecents = (listOf(packageName) + current.recentPackages.filterNot { it == packageName })
                    .take(12)
                current.copy(recentPackages = updatedRecents)
            }
        }
    }

    // --- Real Android App Shortcuts Loading for Radial Sub-Dial ---

    private fun loadShortcutsForPackage(packageName: String): List<Pair<ShortcutInfo, Drawable?>> {
        val hasHost = runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)
        if (!hasHost) return emptyList()
        return runCatching {
            val query = LauncherApps.ShortcutQuery().apply {
                setPackage(packageName)
                setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                )
            }
            val dpi = resources.displayMetrics.densityDpi
            launcherApps.getShortcuts(query, Process.myUserHandle()).orEmpty()
                .filter { it.isEnabled }
                .sortedWith(compareByDescending<ShortcutInfo> { it.isDeclaredInManifest }.thenBy { it.rank })
                .take(4)
                .map { info ->
                    val icon = runCatching { launcherApps.getShortcutIconDrawable(info, dpi) }.getOrNull()
                    info to icon
                }
        }.getOrDefault(emptyList())
    }

    // --- Radial Preset Dial (Press & Hold) ---

    private fun showRadialDial(anchorX: Float, anchorY: Float) {
        removeRadialDial()
        removeQuickControls()
        isRadialOpen = true

        val shortcuts = currentSettings.dialShortcuts.ifEmpty { LauncherSettings.defaultDialShortcuts() }
        val appIcons = LinkedHashMap<String, Drawable>()
        shortcuts.filter { it.kind == DialShortcutKind.APP }.forEach { item ->
            runCatching { packageManager.getApplicationIcon(item.target) }
                .getOrNull()
                ?.let { appIcons[item.target] = it }
        }

        val dialView = RadialDialOverlayView(
            context = this,
            rawAnchorX = anchorX,
            rawAnchorY = anchorY,
            shortcuts = shortcuts,
            appIcons = appIcons,
            palette = currentPalette,
            dialOpacity = bubbleOpacity,
            animationSpeed = currentSettings.animationSpeed,
            reducedMotion = currentSettings.reducedMotion,
            onBlurRequested = { enable -> setRadialDialBlur(enable) },
            onActivate = { chosen ->
                removeRadialDial()
                executeDialShortcut(chosen)
            },
            onDismiss = {
                removeRadialDial()
            }
        )

        val params = fullScreenOverlayParams(blurBehind = false)
        radialDialView = dialView
        radialDialParams = params
        runCatching { windowManager.addView(dialView, params) }
    }

    private fun setRadialDialBlur(enabled: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val view = radialDialView ?: return
        val params = radialDialParams ?: return
        if (enabled) {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            params.blurBehindRadius = dp(28)
        } else {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
            params.blurBehindRadius = 0
        }
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun removeRadialDial() {
        isRadialOpen = false
        radialDialView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        radialDialView = null
        radialDialParams = null
        if (!isQuickControlsOpen && showControlDial) {
            bubbleView?.visibility = View.VISIBLE
            bubbleView?.alpha = (0.32f + bubbleOpacity * 0.68f).coerceIn(0.32f, 1.0f)
        }
    }

    // --- Edge-Anchored 180° Quick Control Dial (Quick Tap) ---

    private fun toggleQuickControlsDial() {
        if (isQuickControlsOpen) {
            quickControlsView?.animateDismiss { removeQuickControls() } ?: removeQuickControls()
        } else {
            showQuickControlsDial()
        }
    }

    private fun showQuickControlsDial() {
        val metrics = resources.displayMetrics
        var anchorX = metrics.widthPixels - dp(39f).toFloat()
        var anchorY = metrics.heightPixels * 0.52f
        bubbleView?.let { bv ->
            if (bv.isAttachedToWindow && bv.width > 0 && bv.height > 0) {
                val loc = IntArray(2)
                bv.getLocationOnScreen(loc)
                anchorX = loc[0] + bv.width * 0.5f
                anchorY = loc[1] + bv.height * 0.5f
            } else {
                bubbleParams?.let { bp ->
                    anchorX = bp.x + dp(27f).toFloat()
                    anchorY = bp.y + dp(27f).toFloat()
                }
            }
        }

        removeRadialDial()
        removeQuickControls()
        isQuickControlsOpen = true
        bubbleView?.visibility = View.GONE

        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val canWrite = Settings.System.canWrite(this)
        // True perceptual AOSP brightness curve so 0% on the dial reaches real 0% system brightness!
        val curBrightFrac = SystemBrightnessHelper.readSliderFraction(this)

        val dial = RadialQuickControlsView(
            context = this,
            rawAnchorX = anchorX,
            rawAnchorY = anchorY,
            initialVolumeFraction = curVol.toFloat() / maxVol.toFloat(),
            initialBrightnessFraction = curBrightFrac,
            initialTorchOn = isTorchOn,
            initialAutoRotateOn = isAutoRotateOn(),
            canWriteSettings = canWrite,
            palette = currentPalette,
            dialOpacity = bubbleOpacity,
            showRecentsWedge = currentSettings.showRecentsInQuickDial,
            animationSpeed = currentSettings.animationSpeed,
            reducedMotion = currentSettings.reducedMotion,
            onVolumeChange = { frac ->
                val target = (frac * maxVol).roundToInt().coerceIn(0, maxVol)
                runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
            },
            onBrightnessChange = { frac ->
                SystemBrightnessHelper.applySliderFraction(this, frac)
            },
            onRequestWriteSettings = {
                removeQuickControls()
                val intent = Intent(
                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:$packageName")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                runCatching { startActivity(intent) }
            },
            onMediaPrev = { dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) },
            onMediaPlayPause = { dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
            onMediaNext = { dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) },
            onToggleTorch = {
                toggleFlashlight()
                isTorchOn
            },
            onToggleRotate = {
                if (Settings.System.canWrite(this)) {
                    val next = if (isAutoRotateOn()) 0 else 1
                    runCatching {
                        Settings.System.putInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, next)
                    }
                    next == 1
                } else {
                    removeQuickControls()
                    val intent = Intent(
                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:$packageName")
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    runCatching { startActivity(intent) }
                    null
                }
            },
            onToggleMute = {
                val now = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                val target = if (now > 0) 0 else (maxVol / 2).coerceAtLeast(1)
                runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
                target.toFloat() / maxVol.toFloat()
            },
            onOpenRecents = {
                removeQuickControls()
                showRecentAppsDial()
            },
            onOpenDialSettings = {
                removeQuickControls()
                val intent = Intent(this, MainActivity::class.java).apply {
                    putExtra(EXTRA_NAV_TARGET, "BUBBLE_SETTINGS")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                runCatching { startActivity(intent) }
            },
            onGoHome = {
                removeQuickControls()
                val homeIntent = Intent(this, MainActivity::class.java).apply {
                    putExtra(EXTRA_NAV_TARGET, "HOME")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                runCatching { startActivity(homeIntent) }
            },
            onHideBubble = {
                showControlDial = false
                removeQuickControls()
                removeBubble()
                if (appBubbles.isEmpty()) stopSelf()
            },
            onDismiss = {
                removeQuickControls()
            }
        )

        quickControlsView = dial
        runCatching { windowManager.addView(dial, fullScreenOverlayParams(blurBehind = false)) }
    }

    private fun removeQuickControls() {
        isQuickControlsOpen = false
        quickControlsView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        quickControlsView = null
        if (!isRadialOpen && showControlDial) {
            bubbleView?.visibility = View.VISIBLE
            bubbleView?.alpha = (0.32f + bubbleOpacity * 0.68f).coerceIn(0.32f, 1.0f)
        }
    }

    private fun executeDialShortcut(item: DialShortcutItem) {
        when (item.kind) {
            DialShortcutKind.NAVIGATION -> {
                val target = item.target.uppercase()
                val intent = Intent(this, MainActivity::class.java).apply {
                    putExtra(EXTRA_NAV_TARGET, target)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                runCatching { startActivity(intent) }
            }

            DialShortcutKind.APP -> {
                launchStandardSingleTask(item.target)
            }

            DialShortcutKind.ACTION -> {
                when (item.target.uppercase()) {
                    "RECENTS" -> showRecentAppsDial()
                    "GEMINI" -> launchGoogleGemini()
                    "LENS" -> launchGoogleLens()
                    "CAMERA" -> {
                        val camIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { startActivity(camIntent) }.onFailure {
                            val fallback = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { startActivity(fallback) }
                        }
                    }
                    "PLAY_PAUSE", "MUSIC" -> dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                    "CONTROLS" -> showQuickControlsDial()
                    "TORCH" -> toggleFlashlight()
                    "NOTIFICATIONS" -> expandAndroidNotificationShade(this)
                    "MUTE" -> {
                        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        val target = if (curVol > 0) 0 else (maxVol / 2).coerceAtLeast(1)
                        runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
                    }
                    "ROTATE" -> {
                        if (Settings.System.canWrite(this)) {
                            val next = if (isAutoRotateOn()) 0 else 1
                            runCatching {
                                Settings.System.putInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, next)
                            }
                        } else {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                Uri.parse("package:$packageName")
                            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                            runCatching { startActivity(intent) }
                        }
                    }
                }
            }
        }
    }

    // --- Recent Apps Dial + Integrated Radial Sub-Dial (Shortcuts, Notifications, Bubble Window) ---

    private fun buildRecentDialPayload(packages: List<String>): Pair<List<DialShortcutItem>, Map<String, Drawable>> {
        val maxItems = currentSettings.floatingRecentsMaxCount.coerceIn(4, 10)
        val recentItems = mutableListOf<DialShortcutItem>()
        val appIcons = LinkedHashMap<String, Drawable>()
        packages.take(maxItems).forEach { pkg ->
            val appInfo = runCatching { packageManager.getApplicationInfo(pkg, 0) }.getOrNull() ?: return@forEach
            val label = runCatching { packageManager.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
            runCatching { packageManager.getApplicationIcon(pkg) }.getOrNull()?.let { appIcons[pkg] = it }
            recentItems.add(
                DialShortcutItem(
                    id = "recent_$pkg",
                    kind = DialShortcutKind.APP,
                    label = label,
                    target = pkg
                )
            )
        }
        return recentItems to appIcons
    }

    private fun showRecentAppsDial() {
        val (recentItems, appIcons) = buildRecentDialPayload(currentSettings.recentPackages)
        if (recentItems.isEmpty()) {
            val intent = Intent(this, MainActivity::class.java).apply {
                putExtra(EXTRA_NAV_TARGET, "SEARCH")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            runCatching { startActivity(intent) }
            return
        }

        val metrics = resources.displayMetrics
        var anchorX = metrics.widthPixels - dp(39f).toFloat()
        var anchorY = metrics.heightPixels * 0.68f
        bubbleView?.let { bv ->
            if (bv.isAttachedToWindow && bv.width > 0 && bv.height > 0) {
                val loc = IntArray(2)
                bv.getLocationOnScreen(loc)
                anchorX = loc[0] + bv.width * 0.5f
                anchorY = loc[1] + bv.height * 0.5f
            } else {
                bubbleParams?.let { bp ->
                    anchorX = bp.x + dp(27f).toFloat()
                    anchorY = bp.y + dp(27f).toFloat()
                }
            }
        }

        removeRadialDial()
        removeQuickControls()
        isRadialOpen = true
        bubbleView?.visibility = View.GONE

        val holdOn = currentSettings.floatingRecentsHoldOptions
        val caption = if (holdOn) "RECENT APPS · HOLD FOR OPTIONS" else "RECENT APPS · TAP TO SWITCH"

        val dialView = RadialDialOverlayView(
            context = this,
            rawAnchorX = anchorX,
            rawAnchorY = anchorY,
            shortcuts = recentItems,
            appIcons = appIcons,
            palette = currentPalette,
            dialOpacity = bubbleOpacity,
            animationSpeed = currentSettings.animationSpeed,
            reducedMotion = currentSettings.reducedMotion,
            headerCaption = caption,
            holdMenuEnabled = holdOn,
            onBlurRequested = { enable -> setRadialDialBlur(enable) },
            onLongPress = { item ->
                populateAppSubDial(
                    dialView = radialDialView ?: return@RadialDialOverlayView,
                    packageName = item.target,
                    appLabel = item.label,
                    standalone = false,
                    isAlreadyFloatingBubble = item.target in appBubbles
                )
            },
            onActivate = { chosen ->
                removeRadialDial()
                if (currentSettings.floatingRecentsTapMode == RecentAppTapMode.OPEN_AS_BUBBLE) {
                    addOrFocusAppBubble(chosen.target)
                    if (currentSettings.openAppBubblesInPopup) {
                        launchAppAsPopupWindow(chosen.target)
                    } else {
                        launchStandardSingleTask(chosen.target)
                    }
                } else {
                    launchStandardSingleTask(chosen.target)
                }
            },
            onDismiss = {
                removeRadialDial()
            }
        ).apply {
            latchForTapMode()
        }

        val params = fullScreenOverlayParams(blurBehind = false)
        radialDialView = dialView
        radialDialParams = params
        runCatching { windowManager.addView(dialView, params) }
    }

    /**
     * Opens the integrated radial sub-dial directly from a Floating App Bubble with blurred background!
     */
    private fun openStandaloneAppSubDial(
        packageName: String,
        anchorX: Float,
        anchorY: Float,
        isAlreadyFloatingBubble: Boolean
    ) {
        removeRadialDial()
        removeQuickControls()
        isRadialOpen = true
        val label = resolveAppLabel(packageName)

        val dialView = RadialDialOverlayView(
            context = this,
            rawAnchorX = anchorX,
            rawAnchorY = anchorY,
            shortcuts = emptyList(),
            appIcons = emptyMap(),
            palette = currentPalette,
            dialOpacity = bubbleOpacity,
            animationSpeed = currentSettings.animationSpeed,
            reducedMotion = currentSettings.reducedMotion,
            onBlurRequested = { enable -> setRadialDialBlur(enable) },
            onActivate = {},
            onDismiss = { removeRadialDial() }
        )

        val params = fullScreenOverlayParams(blurBehind = true)
        radialDialView = dialView
        radialDialParams = params
        runCatching { windowManager.addView(dialView, params) }

        populateAppSubDial(
            dialView = dialView,
            packageName = packageName,
            appLabel = label,
            standalone = true,
            isAlreadyFloatingBubble = isAlreadyFloatingBubble
        )
    }

    /**
     * Populates the integrated radial sub-dial with:
     * - Open as Bubble Window (or Pop-Up / Remove when invoked from an existing floating bubble)
     * - Real Android App Shortcuts (up to 4)
     * - Live Notifications preview + Alerts / Clear Alerts wedges
     * (No Close App / Clear Recents buttons!)
     */
    private fun populateAppSubDial(
        dialView: RadialDialOverlayView,
        packageName: String,
        appLabel: String,
        standalone: Boolean,
        isAlreadyFloatingBubble: Boolean
    ) {
        val appIcon = runCatching { packageManager.getApplicationIcon(packageName) }.getOrNull()
        val shortcuts = loadShortcutsForPackage(packageName)
        val shortcutLookup = LinkedHashMap<String, ShortcutInfo>()
        val activeNotifs = latestNotifications[packageName].orEmpty()
        val notifPreviews = activeNotifs.map { RadialAppNotificationPreview(it.title, it.text) }

        val options = mutableListOf<RadialSubOption>()

        // 1. Bubble Window option (always available!)
        if (isAlreadyFloatingBubble) {
            options.add(
                RadialSubOption(
                    id = "popup_window",
                    label = "Pop-Up",
                    glyphKey = "POPUP"
                )
            )
            options.add(
                RadialSubOption(
                    id = "remove_bubble",
                    label = "Remove",
                    glyphKey = "REMOVE_BUBBLE"
                )
            )
        } else {
            options.add(
                RadialSubOption(
                    id = "bubble_window",
                    label = "Bubble",
                    glyphKey = "BUBBLE"
                )
            )
        }

        // 2. Live Notifications wedge (+ Clear Alerts wedge when unread alerts exist)
        options.add(
            RadialSubOption(
                id = "alerts",
                label = if (activeNotifs.isNotEmpty()) "Alerts" else "No Alerts",
                glyphKey = "NOTIF",
                badgeCount = activeNotifs.size
            )
        )
        if (activeNotifs.isNotEmpty()) {
            options.add(
                RadialSubOption(
                    id = "dismiss_alerts",
                    label = "Clear",
                    glyphKey = "DISMISS_NOTIF"
                )
            )
        }

        // 3. Real Android App Shortcuts right on the radial wedges!
        shortcuts.forEachIndexed { idx, (info, icon) ->
            val shortLbl = info.shortLabel?.toString()?.trim()
                ?.ifEmpty { info.longLabel?.toString()?.trim() }
                .orEmpty()
                .ifEmpty { "Shortcut ${idx + 1}" }
            val key = "sc_${info.id}"
            shortcutLookup[key] = info
            options.add(
                RadialSubOption(
                    id = key,
                    label = shortLbl,
                    glyphKey = "SHORTCUT",
                    icon = icon
                )
            )
        }

        // Ensure at least 3 balanced wedges even if app has no shortcuts & no alerts
        if (options.size < 3) {
            options.add(
                RadialSubOption(
                    id = "open_app",
                    label = "Open",
                    glyphKey = "OPEN"
                )
            )
        }

        dialView.enterAppSubDial(
            appLabel = appLabel,
            appIcon = appIcon,
            options = options.take(10),
            notifications = notifPreviews,
            standalone = standalone,
            onSelectOption = { chosen ->
                when (chosen.id) {
                    "bubble_window" -> {
                        removeRadialDial()
                        addOrFocusAppBubble(packageName)
                        if (currentSettings.openAppBubblesInPopup) {
                            launchAppAsPopupWindow(packageName)
                        } else {
                            launchStandardSingleTask(packageName)
                        }
                    }
                    "popup_window" -> {
                        removeRadialDial()
                        launchAppAsPopupWindow(packageName)
                    }
                    "remove_bubble" -> {
                        removeRadialDial()
                        removeAppBubble(packageName)
                    }
                    "alerts", "open_app" -> {
                        removeRadialDial()
                        launchStandardSingleTask(packageName)
                    }
                    "dismiss_alerts" -> {
                        LauncherNotificationService.dismissPackageNotifications(packageName)
                        // Refresh sub-dial cleanly so notification banner disappears smoothly
                        mainHandler.postDelayed({
                            radialDialView?.let { activeDial ->
                                populateAppSubDial(activeDial, packageName, appLabel, standalone, isAlreadyFloatingBubble)
                            }
                        }, 120L)
                    }
                    else -> {
                        val sc = shortcutLookup[chosen.id]
                        removeRadialDial()
                        if (sc != null) {
                            recordRecentPackageAsync(packageName)
                            runCatching { launcherApps.startShortcut(sc, null, null) }
                        }
                    }
                }
            },
            onTapNotification = {
                removeRadialDial()
                launchStandardSingleTask(packageName)
            }
        )
    }

    private fun resolveAppLabel(packageName: String): String {
        val custom = currentSettings.customAppLabels[packageName]?.trim()
        if (!custom.isNullOrEmpty()) return custom
        return runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(packageName)
    }

    private fun launchGoogleGemini() {
        val bardLaunch = packageManager.getLaunchIntentForPackage("com.google.android.apps.bard")?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (bardLaunch != null && runCatching { startActivity(bardLaunch) }.isSuccess) return

        val voiceAssist = Intent(Intent.ACTION_VOICE_COMMAND).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { startActivity(voiceAssist) }.isSuccess) return

        val assist = Intent(Intent.ACTION_ASSIST).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { startActivity(assist) }.isSuccess) return

        val googleApp = packageManager.getLaunchIntentForPackage("com.google.android.googlequicksearchbox")?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (googleApp != null && runCatching { startActivity(googleApp) }.isSuccess) return

        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(web) }
    }

    private fun launchGoogleLens() {
        val googleAppLens = Intent(Intent.ACTION_VIEW, Uri.parse("googleapp://lens")).apply {
            setPackage("com.google.android.googlequicksearchbox")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { startActivity(googleAppLens) }.isSuccess) return

        val standaloneLens = packageManager.getLaunchIntentForPackage("com.google.ar.lens")?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (standaloneLens != null && runCatching { startActivity(standaloneLens) }.isSuccess) return

        val lensAction = Intent("com.google.android.googlequicksearchbox.LENS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { startActivity(lensAction) }.isSuccess) return

        val assist = Intent(Intent.ACTION_ASSIST).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { startActivity(assist) }.isSuccess) return

        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://lens.google.com")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(web) }
    }

    private fun overlayWindowType(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
    }

    private fun fullScreenOverlayParams(blurBehind: Boolean): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        if (blurBehind && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
        }
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (blurBehind && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurBehindRadius = dp(28)
            }
        }
    }

    private fun isAutoRotateOn(): Boolean {
        return runCatching {
            Settings.System.getInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        }.getOrDefault(false)
    }

    private fun dispatchMediaKey(keyCode: Int) {
        runCatching {
            val down = KeyEvent(KeyEvent.ACTION_DOWN, keyCode)
            val up = KeyEvent(KeyEvent.ACTION_UP, keyCode)
            audioManager.dispatchMediaKeyEvent(down)
            audioManager.dispatchMediaKeyEvent(up)
        }
    }

    private fun toggleFlashlight() {
        runCatching {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return
            isTorchOn = !isTorchOn
            cameraManager.setTorchMode(cameraId, isTorchOn)
        }
    }

    private fun removeBubble() {
        bubbleView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        bubbleView = null
        bubbleGlyph = null
        bubbleParams = null
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()

    companion object {
        private const val NOTIFICATION_ID = 4201
        private const val HOLD_TO_DIAL_MS = 260L
        const val ACTION_STOP = "com.glasslauncher.app.action.STOP_BUBBLE"
        const val ACTION_ADD_APP_BUBBLE = "com.glasslauncher.app.action.ADD_APP_BUBBLE"
        const val EXTRA_OPACITY = "extra_opacity"
        const val EXTRA_NAV_TARGET = "extra_nav_target"
        const val EXTRA_APP_PACKAGE = "extra_app_package"
        const val EXTRA_APP_LABEL = "extra_app_label"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context, opacity: Float) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, FloatingBubbleService::class.java).apply {
                putExtra(EXTRA_OPACITY, opacity)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun addAppBubble(context: Context, packageName: String, label: String) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, FloatingBubbleService::class.java).apply {
                action = ACTION_ADD_APP_BUBBLE
                putExtra(EXTRA_APP_PACKAGE, packageName)
                putExtra(EXTRA_APP_LABEL, label)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingBubbleService::class.java).apply {
                action = ACTION_STOP
            }
            if (isRunning) {
                runCatching { context.startService(intent) }
            }
        }
    }
}
