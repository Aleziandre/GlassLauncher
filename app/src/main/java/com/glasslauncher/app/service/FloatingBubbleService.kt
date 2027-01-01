package com.glasslauncher.app.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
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
import com.glasslauncher.app.data.AppBubbleStyle
import com.glasslauncher.app.data.AppNotificationItem
import com.glasslauncher.app.data.BubbleWindowLaunchMode
import com.glasslauncher.app.data.DialShortcutItem
import com.glasslauncher.app.data.DialShortcutKind
import com.glasslauncher.app.data.LauncherNotificationService
import com.glasslauncher.app.data.LauncherPreferences
import com.glasslauncher.app.data.LauncherSettings
import com.glasslauncher.app.data.RecentAppTapMode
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
 * System-wide floating theme-matched glass dial, Native Android-style top App Bubble Bar,
 * edge floating app orbs, and Recent Apps dial with press-and-hold Close / App Info menu.
 */
class FloatingBubbleService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var audioManager: AudioManager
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
    private var recentOptionsView: RecentAppOptionsOverlayView? = null

    private var nativeBubbleBarView: NativeBubbleBarOverlayView? = null
    private var nativeBubbleBarParams: WindowManager.LayoutParams? = null
    private var nativeBubbleBarY: Int = -1
    private var activeBubblePackage: String? = null
    private val activeBubblePackages = mutableListOf<String>()

    private val appBubbles = LinkedHashMap<String, Pair<FrameLayout, WindowManager.LayoutParams>>()

    private var isQuickControlsOpen = false
    private var isRadialOpen = false
    private var isShowingRecentsDial = false
    private var isTorchOn = false
    private var bubbleOpacity = 0.85f
    private var showControlDial = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        preferences = LauncherPreferences(this)
        isRunning = true
        nativeBubbleBarY = dp(38)
        startForegroundSafe()

        serviceScope.launch {
            LauncherNotificationService.notificationsByPackage.collectLatest { map ->
                latestNotifications = map
                nativeBubbleBarView?.refreshContent()
            }
        }

        serviceScope.launch {
            preferences.settingsFlow.collectLatest { settings ->
                val prevStyle = currentSettings.appBubbleStyle
                currentSettings = settings
                currentPalette = settings.themePreset.toPalette()
                bubbleOpacity = settings.floatingBubbleOpacity.coerceIn(0.15f, 1.0f)

                // Keep activeBubblePackages synced with persisted pinned bubbles
                if (settings.pinnedBubblePackages.isNotEmpty() || activeBubblePackages.isNotEmpty()) {
                    activeBubblePackages.clear()
                    activeBubblePackages.addAll(settings.pinnedBubblePackages.distinct().take(6))
                    if (activeBubblePackage != null && activeBubblePackage !in activeBubblePackages) {
                        activeBubblePackage = activeBubblePackages.firstOrNull()
                    }
                }

                applyThemeToBubbleView()
                applyThemeToAllAppBubbles()

                if (prevStyle != settings.appBubbleStyle) {
                    syncAppBubblePresentation()
                } else {
                    nativeBubbleBarView?.refreshContent()
                }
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
                removeRecentOptionsMenu()
                removeRadialDial()
                removeQuickControls()
                removeBubble()
                if (appBubbles.isEmpty() && nativeBubbleBarView == null) stopSelf()
                return START_NOT_STICKY
            }

            ACTION_ADD_APP_BUBBLE -> {
                val pkg = intent.getStringExtra(EXTRA_APP_PACKAGE)
                val label = intent.getStringExtra(EXTRA_APP_LABEL).orEmpty()
                if (!pkg.isNullOrBlank()) {
                    addOrFocusAppBubble(pkg, label)
                    launchAppFromFloating(pkg, currentSettings.bubbleWindowLaunchMode)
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
        removeRecentOptionsMenu()
        removeRadialDial()
        removeQuickControls()
        removeBubble()
        removeAllAppBubbles()
        removeNativeBubbleBar()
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
        val bgAlpha = (48f + bubbleOpacity * 198f).roundToInt().coerceIn(48, 246)
        val strokeAlpha = (120f + bubbleOpacity * 105f).roundToInt().coerceIn(120, 225)
        val bgColor = withAlpha(currentPalette.dialogBaseTint.toArgb(), bgAlpha)
        val strokeColor = withAlpha(currentPalette.accent.toArgb(), strokeAlpha)
        appBubbles.values.forEach { (container, _) ->
            container.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(bgColor)
                setStroke(dp(1.8f), strokeColor)
            }
            container.alpha = (0.38f + bubbleOpacity * 0.62f).coerceIn(0.38f, 1.0f)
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

    // --- App Bubbles Routing (Native Top Bubble Bar OR Edge Floating Orbs) ---

    private fun syncAppBubblePresentation() {
        val packages = activeBubblePackages.toList()
        if (currentSettings.appBubbleStyle == AppBubbleStyle.NATIVE_BUBBLE_BAR) {
            removeAllAppBubbles()
            if (packages.isNotEmpty()) {
                ensureNativeBubbleBar()
                nativeBubbleBarView?.refreshContent()
            } else {
                removeNativeBubbleBar()
            }
        } else {
            removeNativeBubbleBar()
            removeAllAppBubbles()
            packages.forEach { pkg ->
                addEdgeAppOrb(pkg)
            }
        }
    }

    private fun addOrFocusAppBubble(packageName: String, label: String) {
        activeBubblePackage = packageName
        if (packageName !in activeBubblePackages) {
            activeBubblePackages.add(0, packageName)
            if (activeBubblePackages.size > 6) {
                activeBubblePackages.removeAt(activeBubblePackages.lastIndex)
            }
            val updated = activeBubblePackages.toList()
            serviceScope.launch {
                preferences.update { it.copy(pinnedBubblePackages = updated) }
            }
        }
        recordRecentPackageAsync(packageName)

        if (currentSettings.appBubbleStyle == AppBubbleStyle.NATIVE_BUBBLE_BAR) {
            removeAllAppBubbles()
            ensureNativeBubbleBar()
            nativeBubbleBarView?.refreshContent()
        } else {
            removeNativeBubbleBar()
            addEdgeAppOrb(packageName)
        }
    }

    private fun ensureNativeBubbleBar() {
        if (nativeBubbleBarView != null) return

        val barView = NativeBubbleBarOverlayView(
            context = this,
            getBubblePackages = { activeBubblePackages.toList() },
            getActivePackage = { activeBubblePackage },
            getRecentPackages = { currentSettings.recentPackages },
            getLaunchMode = { currentSettings.bubbleWindowLaunchMode },
            getPalette = { currentPalette },
            getDialOpacity = { bubbleOpacity },
            getNotifications = { pkg -> latestNotifications[pkg].orEmpty() },
            isFreeformSupported = { isFreeformWindowingAvailable() },
            loadAppLabel = { pkg -> resolveAppLabel(pkg) },
            loadAppIcon = { pkg -> runCatching { packageManager.getApplicationIcon(pkg) }.getOrNull() },
            loadAddableApps = { loadLaunchableAppPairs() },
            onTapBubble = { pkg ->
                activeBubblePackage = pkg
                launchAppFromFloating(pkg, currentSettings.bubbleWindowLaunchMode)
            },
            onLongPressBubble = { pkg, label ->
                showRecentAppOptionsMenu(pkg, label)
            },
            onAddBubbleApp = { pkg, label ->
                addOrFocusAppBubble(pkg, label)
                launchAppFromFloating(pkg, currentSettings.bubbleWindowLaunchMode)
            },
            onCloseBubble = { pkg ->
                closeAppFromFloatingRecents(pkg, goHomeFirst = false)
            },
            onDismissAlerts = { pkg ->
                LauncherNotificationService.dismissPackageNotifications(pkg)
            },
            onSelectLaunchMode = { mode ->
                serviceScope.launch {
                    preferences.update { it.copy(bubbleWindowLaunchMode = mode) }
                }
            },
            onOpenFreeformSettings = {
                openDeveloperFreeformSettings()
            },
            onHideBubbleBar = {
                clearAllPinnedBubbles()
            },
            onRequestBarRelayout = { isExpanded, dragDeltaY ->
                val v = nativeBubbleBarView ?: return@NativeBubbleBarOverlayView
                val p = nativeBubbleBarParams ?: return@NativeBubbleBarOverlayView
                if (dragDeltaY != null) {
                    val maxY = (resources.displayMetrics.heightPixels * 0.72f).roundToInt()
                    nativeBubbleBarY = (nativeBubbleBarY + dragDeltaY).coerceIn(dp(26), maxY)
                    p.y = nativeBubbleBarY
                }
                p.width = if (isExpanded) {
                    WindowManager.LayoutParams.MATCH_PARENT
                } else {
                    WindowManager.LayoutParams.WRAP_CONTENT
                }
                runCatching { windowManager.updateViewLayout(v, p) }
            }
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = nativeBubbleBarY.coerceAtLeast(dp(26))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        nativeBubbleBarView = barView
        nativeBubbleBarParams = params
        runCatching { windowManager.addView(barView, params) }
    }

    private fun removeNativeBubbleBar() {
        nativeBubbleBarView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        nativeBubbleBarView = null
        nativeBubbleBarParams = null
    }

    private fun clearAllPinnedBubbles() {
        activeBubblePackages.clear()
        activeBubblePackage = null
        removeNativeBubbleBar()
        removeAllAppBubbles()
        serviceScope.launch {
            preferences.update { it.copy(pinnedBubblePackages = emptyList()) }
        }
        if (!showControlDial) stopSelf()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addEdgeAppOrb(packageName: String) {
        if (packageName in appBubbles) return

        val sizePx = dp(52)
        val container = FrameLayout(this).apply {
            elevation = dp(10).toFloat()
        }

        val appIcon = runCatching { packageManager.getApplicationIcon(packageName) }.getOrNull()
        val iconView = ImageView(this).apply {
            if (appIcon != null) setImageDrawable(appIcon)
            else setImageResource(android.R.drawable.sym_def_app_icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        container.addView(
            iconView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val metrics = resources.displayMetrics
        val stackOffset = appBubbles.size * dp(62)
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = ((metrics.heightPixels * 0.28f).toInt() + stackOffset)
                .coerceIn(dp(56), metrics.heightPixels - sizePx - dp(80))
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

        val longPressMenu = Runnable {
            if (!dragged) {
                held = true
                container.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                showRecentAppOptionsMenu(packageName, resolveAppLabel(packageName))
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
                    container.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).start()
                    mainHandler.removeCallbacks(longPressMenu)
                    mainHandler.postDelayed(longPressMenu, 480L)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (held) return@setOnTouchListener true
                    val dx = (event.rawX - touchX).roundToInt()
                    val dy = (event.rawY - touchY).roundToInt()
                    if (!dragged && (abs(dx) > dp(8) || abs(dy) > dp(8))) {
                        dragged = true
                        mainHandler.removeCallbacks(longPressMenu)
                    }
                    if (dragged) {
                        params.x = initialX + dx
                        params.y = (initialY + dy).coerceIn(dp(40), metrics.heightPixels - sizePx - dp(24))
                        val inDismissZone = params.y > metrics.heightPixels - sizePx - dp(72)
                        container.alpha = if (inDismissZone) 0.45f else (0.38f + bubbleOpacity * 0.62f).coerceIn(0.38f, 1.0f)
                        runCatching { windowManager.updateViewLayout(container, params) }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressMenu)
                    container.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                    if (held) return@setOnTouchListener true

                    if (!dragged && event.action == MotionEvent.ACTION_UP) {
                        container.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        launchAppFromFloating(packageName, currentSettings.bubbleWindowLaunchMode)
                    } else if (dragged) {
                        if (params.y > metrics.heightPixels - sizePx - dp(72)) {
                            container.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            removeAppBubble(packageName)
                        } else {
                            container.alpha = (0.38f + bubbleOpacity * 0.62f).coerceIn(0.38f, 1.0f)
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
                    true
                }

                else -> false
            }
        }

        appBubbles[packageName] = container to params
        applyThemeToAllAppBubbles()
        runCatching { windowManager.addView(container, params) }
    }

    private fun removeAppBubble(packageName: String) {
        activeBubblePackages.remove(packageName)
        if (activeBubblePackage == packageName) {
            activeBubblePackage = activeBubblePackages.firstOrNull()
        }
        val updated = activeBubblePackages.toList()
        serviceScope.launch {
            preferences.update { it.copy(pinnedBubblePackages = updated) }
        }
        appBubbles.remove(packageName)?.let { (view, _) ->
            runCatching { windowManager.removeView(view) }
        }
        if (activeBubblePackages.isEmpty()) {
            removeNativeBubbleBar()
        } else {
            nativeBubbleBarView?.refreshContent()
        }
        if (!showControlDial && appBubbles.isEmpty() && nativeBubbleBarView == null) {
            stopSelf()
        }
    }

    private fun removeAllAppBubbles() {
        appBubbles.values.forEach { (view, _) ->
            runCatching { windowManager.removeView(view) }
        }
        appBubbles.clear()
    }

    /**
     * Launches an app from a bubble or floating dial WITHOUT FLAG_ACTIVITY_MULTIPLE_TASK so Android
     * reuses/focuses the existing task cleanly and NEVER creates duplicate entries in system Recents!
     */
    private fun launchAppFromFloating(packageName: String, mode: BubbleWindowLaunchMode) {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return
        recordRecentPackageAsync(packageName)

        when (mode) {
            BubbleWindowLaunchMode.FREEFORM_POPUP -> {
                launchIntent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                )
                val metrics = resources.displayMetrics
                val topInset = (nativeBubbleBarY.coerceAtLeast(dp(38)) + dp(68))
                    .coerceAtMost((metrics.heightPixels * 0.25f).roundToInt())
                val floatingBounds = Rect(
                    dp(12),
                    topInset,
                    metrics.widthPixels - dp(12),
                    metrics.heightPixels - dp(86)
                )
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

            BubbleWindowLaunchMode.ADJACENT_SPLIT -> {
                launchIntent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                        Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                )
                runCatching { startActivity(launchIntent) }.onFailure {
                    launchStandardSingleTask(packageName)
                }
            }

            BubbleWindowLaunchMode.FULL_SCREEN_SWITCH -> {
                launchStandardSingleTask(packageName)
            }
        }
    }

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

    private fun recordRecentPackageAsync(packageName: String) {
        serviceScope.launch {
            preferences.update { current ->
                val updatedRecents = (listOf(packageName) + current.recentPackages.filterNot { it == packageName })
                    .take(12)
                current.copy(recentPackages = updatedRecents)
            }
        }
    }

    private fun isFreeformWindowingAvailable(): Boolean {
        val hasFeature = packageManager.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)
        val devSetting = runCatching {
            Settings.Global.getInt(contentResolver, "enable_freeform_support", 0) == 1
        }.getOrDefault(false)
        return hasFeature || devSetting
    }

    private fun openDeveloperFreeformSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }.onFailure {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { startActivity(fallback) }
        }
    }

    // --- Radial Preset Dial (Press & Hold) ---

    private fun showRadialDial(anchorX: Float, anchorY: Float) {
        removeRecentOptionsMenu()
        removeRadialDial()
        removeQuickControls()
        isRadialOpen = true
        isShowingRecentsDial = false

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
            onActivate = { chosen ->
                removeRadialDial()
                executeDialShortcut(chosen)
            },
            onDismiss = {
                removeRadialDial()
            }
        )

        radialDialView = dialView
        runCatching { windowManager.addView(dialView, fullScreenOverlayParams()) }
    }

    private fun removeRadialDial() {
        isRadialOpen = false
        isShowingRecentsDial = false
        radialDialView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        radialDialView = null
        if (!isQuickControlsOpen && recentOptionsView == null) {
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

        removeRecentOptionsMenu()
        removeRadialDial()
        removeQuickControls()
        isQuickControlsOpen = true
        bubbleView?.visibility = View.GONE

        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val canWrite = Settings.System.canWrite(this)
        val curBright = runCatching {
            Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        }.getOrDefault(128).coerceIn(10, 255)

        val dial = RadialQuickControlsView(
            context = this,
            rawAnchorX = anchorX,
            rawAnchorY = anchorY,
            initialVolumeFraction = curVol.toFloat() / maxVol.toFloat(),
            initialBrightnessFraction = (curBright - 10f) / 245f,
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
                if (Settings.System.canWrite(this)) {
                    val value = (10 + frac * 245f).roundToInt().coerceIn(10, 255)
                    applySystemBrightness(value)
                }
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
                if (appBubbles.isEmpty() && nativeBubbleBarView == null) stopSelf()
            },
            onDismiss = {
                removeQuickControls()
            }
        )

        quickControlsView = dial
        runCatching { windowManager.addView(dial, fullScreenOverlayParams()) }
    }

    private fun removeQuickControls() {
        isQuickControlsOpen = false
        quickControlsView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        quickControlsView = null
        if (!isRadialOpen && recentOptionsView == null && showControlDial) {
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

    // --- Recent Apps Dial + Long-Press Context Menu & Close ---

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

        removeRecentOptionsMenu()
        removeRadialDial()
        removeQuickControls()
        isRadialOpen = true
        isShowingRecentsDial = true
        bubbleView?.visibility = View.GONE

        val holdOn = currentSettings.floatingRecentsHoldOptions
        val caption = if (holdOn) "RECENT APPS · TAP OR HOLD" else "RECENT APPS · TAP TO SWITCH"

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
            onLongPress = { item ->
                showRecentAppOptionsMenu(item.target, item.label)
            },
            onActivate = { chosen ->
                removeRadialDial()
                if (currentSettings.floatingRecentsTapMode == RecentAppTapMode.OPEN_AS_BUBBLE) {
                    addOrFocusAppBubble(chosen.target, chosen.label)
                    launchAppFromFloating(chosen.target, currentSettings.bubbleWindowLaunchMode)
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

        radialDialView = dialView
        runCatching { windowManager.addView(dialView, fullScreenOverlayParams()) }
    }

    private fun showRecentAppOptionsMenu(packageName: String, label: String) {
        removeRecentOptionsMenu()
        val appIcon = runCatching { packageManager.getApplicationIcon(packageName) }.getOrNull()
        val menu = RecentAppOptionsOverlayView(
            context = this,
            appLabel = label.ifBlank { resolveAppLabel(packageName) },
            appIcon = appIcon,
            palette = currentPalette,
            dialOpacity = bubbleOpacity,
            animationSpeed = currentSettings.animationSpeed,
            reducedMotion = currentSettings.reducedMotion,
            onCloseApp = { goHomeFirst ->
                removeRecentOptionsMenu()
                closeAppFromFloatingRecents(packageName, goHomeFirst)
            },
            onOpenAsBubble = {
                removeRecentOptionsMenu()
                removeRadialDial()
                addOrFocusAppBubble(packageName, label)
                launchAppFromFloating(packageName, currentSettings.bubbleWindowLaunchMode)
            },
            onAppInfo = {
                removeRecentOptionsMenu()
                removeRadialDial()
                val infoIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { startActivity(infoIntent) }
            },
            onClearAllRecents = {
                removeRecentOptionsMenu()
                clearAllFloatingRecents()
            },
            onDismiss = {
                removeRecentOptionsMenu()
            }
        )
        recentOptionsView = menu
        runCatching { windowManager.addView(menu, fullScreenOverlayParams()) }
    }

    private fun removeRecentOptionsMenu() {
        recentOptionsView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        recentOptionsView = null
        if (!isRadialOpen && !isQuickControlsOpen && showControlDial) {
            bubbleView?.visibility = View.VISIBLE
            bubbleView?.alpha = (0.32f + bubbleOpacity * 0.68f).coerceIn(0.32f, 1.0f)
        }
    }

    private fun closeAppFromFloatingRecents(packageName: String, goHomeFirst: Boolean) {
        val remaining = currentSettings.recentPackages.filterNot { it == packageName }
        activeBubblePackages.remove(packageName)
        if (activeBubblePackage == packageName) {
            activeBubblePackage = activeBubblePackages.firstOrNull()
        }
        val remainingBubbles = activeBubblePackages.toList()

        serviceScope.launch {
            preferences.update { cur ->
                cur.copy(
                    recentPackages = cur.recentPackages.filterNot { it == packageName },
                    pinnedBubblePackages = remainingBubbles
                )
            }
        }

        // Remove active edge orb or refresh native bubble bar
        appBubbles.remove(packageName)?.let { (v, _) ->
            runCatching { windowManager.removeView(v) }
        }
        if (remainingBubbles.isEmpty()) {
            removeNativeBubbleBar()
        } else {
            nativeBubbleBarView?.refreshContent()
        }

        // Pause media if playing from the closed app
        if (LauncherNotificationService.mediaPlayback.value?.packageName == packageName &&
            LauncherNotificationService.mediaPlayback.value?.isPlaying == true
        ) {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
        }

        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        runCatching { am.killBackgroundProcesses(packageName) }

        if (goHomeFirst) {
            removeRadialDial()
            val homeIntent = Intent(this, MainActivity::class.java).apply {
                putExtra(EXTRA_NAV_TARGET, "HOME")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            runCatching { startActivity(homeIntent) }
            // Second sweep after the app moves out of foreground into background
            mainHandler.postDelayed({
                runCatching { am.killBackgroundProcesses(packageName) }
            }, 260L)
        } else if (isShowingRecentsDial && radialDialView != null) {
            val (updatedItems, updatedIcons) = buildRecentDialPayload(remaining)
            if (updatedItems.isEmpty()) {
                removeRadialDial()
            } else {
                radialDialView?.updateShortcutsLive(updatedItems, updatedIcons)
            }
        }
    }

    private fun clearAllFloatingRecents() {
        val toKill = currentSettings.recentPackages.toList()
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        toKill.forEach { pkg ->
            runCatching { am.killBackgroundProcesses(pkg) }
        }
        serviceScope.launch {
            preferences.update { it.copy(recentPackages = emptyList()) }
        }
        removeRadialDial()
    }

    private fun resolveAppLabel(packageName: String): String {
        val custom = currentSettings.customAppLabels[packageName]?.trim()
        if (!custom.isNullOrEmpty()) return custom
        return runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(packageName)
    }

    private fun loadLaunchableAppPairs(): List<Pair<String, String>> {
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val selfPkg = packageName
        return runCatching {
            packageManager.queryIntentActivities(mainIntent, 0)
                .asSequence()
                .map { ri ->
                    val pkg = ri.activityInfo.packageName
                    val label = ri.loadLabel(packageManager)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                    pkg to label
                }
                .filter { (pkg, _) -> pkg != selfPkg }
                .distinctBy { it.first }
                .sortedBy { it.second.lowercase() }
                .toList()
        }.getOrDefault(emptyList())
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

    private fun fullScreenOverlayParams(): WindowManager.LayoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        overlayWindowType(),
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    ).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun applySystemBrightness(value: Int) {
        runCatching {
            Settings.System.putInt(
                contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(
                contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                value.coerceIn(10, 255)
            )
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
