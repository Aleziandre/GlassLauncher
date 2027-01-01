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
import com.glasslauncher.app.data.DialShortcutItem
import com.glasslauncher.app.data.DialShortcutKind
import com.glasslauncher.app.data.LauncherPreferences
import com.glasslauncher.app.data.LauncherSettings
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
 * System-wide floating theme-matched glass dial & floating app bubbles:
 * - Quick Tap on Control Dial: opens the circular Radial Quick Controls Dial (Volume/Brightness arcs + Media/Torch/Rotate).
 * - Press & Hold on Control Dial: blooms the 90° Quarter-Arc Radial Preset Dial anchored pixel-exact to the bubble
 *   (slide out to activate OR release on center and tap any shortcut).
 * - Drag immediately (>10dp before hold): repositions the dial smoothly along either screen edge.
 * - Floating App Bubbles: pin any app from long-press menu as a draggable floating orb that opens the app
 *   in a floating freeform window (where supported) or instant switch-in over any screen!
 */
class FloatingBubbleService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var audioManager: AudioManager
    private lateinit var preferences: LauncherPreferences

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var currentSettings: LauncherSettings = LauncherSettings()
    private var currentPalette: GlassPalette = currentSettings.themePreset.toPalette()

    private var bubbleView: FrameLayout? = null
    private var bubbleGlyph: TextView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var quickControlsView: RadialQuickControlsView? = null
    private var radialDialView: RadialDialOverlayView? = null

    private val appBubbles = LinkedHashMap<String, Pair<FrameLayout, WindowManager.LayoutParams>>()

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
        preferences = LauncherPreferences(this)
        isRunning = true
        startForegroundSafe()

        serviceScope.launch {
            preferences.settingsFlow.collectLatest { settings ->
                currentSettings = settings
                currentPalette = settings.themePreset.toPalette()
                bubbleOpacity = settings.floatingBubbleOpacity.coerceIn(0.35f, 1.0f)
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
                if (appBubbles.isEmpty()) stopSelf()
                return START_NOT_STICKY
            }

            ACTION_ADD_APP_BUBBLE -> {
                val pkg = intent.getStringExtra(EXTRA_APP_PACKAGE)
                val label = intent.getStringExtra(EXTRA_APP_LABEL).orEmpty()
                if (!pkg.isNullOrBlank()) {
                    addOrFocusAppBubble(pkg, label)
                    launchAppAsFloatingWindow(pkg)
                }
                return START_STICKY
            }

            else -> {
                showControlDial = true
                bubbleOpacity = intent?.getFloatExtra(EXTRA_OPACITY, bubbleOpacity)?.coerceIn(0.35f, 1.0f) ?: bubbleOpacity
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
        val bgColor = withAlpha(currentPalette.dialogBaseTint.toArgb(), 228)
        val strokeColor = withAlpha(currentPalette.accent.toArgb(), 195)
        val iconColor = currentPalette.primaryTextOnCard.toArgb()

        container.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(bgColor)
            setStroke(dp(1.8f), strokeColor)
        }
        if (!isRadialOpen && !isQuickControlsOpen) {
            container.alpha = bubbleOpacity
        }
        glyph.setTextColor(iconColor)
    }

    private fun applyThemeToAllAppBubbles() {
        val bgColor = withAlpha(currentPalette.dialogBaseTint.toArgb(), 235)
        val strokeColor = withAlpha(currentPalette.accent.toArgb(), 205)
        appBubbles.values.forEach { (container, _) ->
            container.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(bgColor)
                setStroke(dp(1.8f), strokeColor)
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

        val overlayType = overlayWindowType()
        val metrics = resources.displayMetrics
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayType,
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
                // Anchor pixel-exact at the bubble's true on-screen center!
                val loc = IntArray(2)
                container.getLocationOnScreen(loc)
                val anchorX = loc[0] + container.width * 0.5f
                val anchorY = loc[1] + container.height * 0.5f
                // Hide collapsed bubble visually (keep View.VISIBLE so touch stream stays uninterrupted!)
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
                    container.animate().scaleX(0.93f).scaleY(0.93f).setDuration(90).start()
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
                    // Strictly keep bubble frozen in place until user intentionally drags past slop!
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
                                // Released on center -> latch open so user can tap any wedge!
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

    // --- Floating App Bubble (from Long-Press App Menu) ---

    @SuppressLint("ClickableViewAccessibility")
    private fun addOrFocusAppBubble(packageName: String, label: String) {
        if (packageName in appBubbles) return

        val sizePx = dp(52)
        val container = FrameLayout(this).apply {
            elevation = dp(10).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(withAlpha(currentPalette.dialogBaseTint.toArgb(), 235))
                setStroke(dp(1.8f), withAlpha(currentPalette.accent.toArgb(), 205))
            }
        }

        val appIcon = runCatching { packageManager.getApplicationIcon(packageName) }.getOrNull()
        val iconView = ImageView(this).apply {
            if (appIcon != null) {
                setImageDrawable(appIcon)
            } else {
                setImageResource(android.R.drawable.sym_def_app_icon)
            }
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
        var dismissed = false

        val longPressDismiss = Runnable {
            if (!dragged) {
                dismissed = true
                container.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                removeAppBubble(packageName)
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
                    dismissed = false
                    container.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).start()
                    mainHandler.removeCallbacks(longPressDismiss)
                    mainHandler.postDelayed(longPressDismiss, 550L)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (dismissed) return@setOnTouchListener true
                    val dx = (event.rawX - touchX).roundToInt()
                    val dy = (event.rawY - touchY).roundToInt()
                    if (!dragged && (abs(dx) > dp(8) || abs(dy) > dp(8))) {
                        dragged = true
                        mainHandler.removeCallbacks(longPressDismiss)
                    }
                    if (dragged) {
                        params.x = initialX + dx
                        params.y = (initialY + dy).coerceIn(dp(40), metrics.heightPixels - sizePx - dp(24))
                        // Subtle fade cue when dragged down into the bottom dismiss zone
                        val inDismissZone = params.y > metrics.heightPixels - sizePx - dp(72)
                        container.alpha = if (inDismissZone) 0.45f else 1f
                        runCatching { windowManager.updateViewLayout(container, params) }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressDismiss)
                    container.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                    if (dismissed) return@setOnTouchListener true

                    if (!dragged && event.action == MotionEvent.ACTION_UP) {
                        container.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        launchAppAsFloatingWindow(packageName)
                    } else if (dragged) {
                        if (params.y > metrics.heightPixels - sizePx - dp(72)) {
                            container.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            removeAppBubble(packageName)
                        } else {
                            container.alpha = 1f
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
        runCatching { windowManager.addView(container, params) }
    }

    private fun removeAppBubble(packageName: String) {
        appBubbles.remove(packageName)?.let { (view, _) ->
            runCatching { windowManager.removeView(view) }
        }
        if (!showControlDial && appBubbles.isEmpty()) {
            stopSelf()
        }
    }

    private fun removeAllAppBubbles() {
        appBubbles.values.forEach { (view, _) ->
            runCatching { windowManager.removeView(view) }
        }
        appBubbles.clear()
    }

    private fun launchAppAsFloatingWindow(packageName: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return
        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                Intent.FLAG_ACTIVITY_MULTIPLE_TASK
        )
        val metrics = resources.displayMetrics
        val marginX = (metrics.widthPixels * 0.08f).roundToInt()
        val marginY = (metrics.heightPixels * 0.14f).roundToInt()
        val floatingBounds = Rect(
            marginX,
            marginY,
            metrics.widthPixels - marginX,
            metrics.heightPixels - marginY
        )

        val options = ActivityOptions.makeBasic().apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                setLaunchBounds(floatingBounds)
            }
            // Request Android Freeform Windowing Mode (WINDOWING_MODE_FREEFORM = 5) on devices that support it
            runCatching {
                val method = ActivityOptions::class.java.getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
                method.invoke(this, 5)
            }
        }

        runCatching {
            startActivity(launchIntent, options.toBundle())
        }.onFailure {
            val fallback = packageManager.getLaunchIntentForPackage(packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (fallback != null) {
                runCatching { startActivity(fallback) }
            }
        }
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
            frostOpacity = currentSettings.frostOpacity,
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

        val dialParams = fullScreenOverlayParams()
        radialDialView = dialView
        runCatching { windowManager.addView(dialView, dialParams) }
    }

    private fun removeRadialDial() {
        isRadialOpen = false
        radialDialView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        radialDialView = null
        if (!isQuickControlsOpen) {
            bubbleView?.visibility = View.VISIBLE
            bubbleView?.alpha = bubbleOpacity
        }
    }

    // --- Circular Radial Quick Controls Dial (Quick Tap) ---

    private fun toggleQuickControlsDial() {
        if (isQuickControlsOpen) {
            removeQuickControls()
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
            frostOpacity = currentSettings.frostOpacity,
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
        runCatching { windowManager.addView(dial, fullScreenOverlayParams()) }
    }

    private fun removeQuickControls() {
        isQuickControlsOpen = false
        quickControlsView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        quickControlsView = null
        if (!isRadialOpen && showControlDial) {
            bubbleView?.visibility = View.VISIBLE
            bubbleView?.alpha = bubbleOpacity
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
                val launch = packageManager.getLaunchIntentForPackage(item.target)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (launch != null) {
                    runCatching { startActivity(launch) }
                }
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

    private fun showRecentAppsDial() {
        val recentPkgs = currentSettings.recentPackages.take(6)
        if (recentPkgs.isEmpty()) {
            // If no recent apps recorded yet, open Home search cleanly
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

        val recentItems = mutableListOf<DialShortcutItem>()
        val appIcons = LinkedHashMap<String, Drawable>()
        recentPkgs.forEach { pkg ->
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
        if (recentItems.isEmpty()) return

        removeRadialDial()
        removeQuickControls()
        isRadialOpen = true
        bubbleView?.visibility = View.GONE

        val dialView = RadialDialOverlayView(
            context = this,
            rawAnchorX = anchorX,
            rawAnchorY = anchorY,
            shortcuts = recentItems,
            appIcons = appIcons,
            palette = currentPalette,
            frostOpacity = currentSettings.frostOpacity,
            animationSpeed = currentSettings.animationSpeed,
            reducedMotion = currentSettings.reducedMotion,
            headerCaption = "RECENT APPS · TAP TO SWITCH",
            onActivate = { chosen ->
                removeRadialDial()
                executeDialShortcut(chosen)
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

    private fun launchGoogleGemini() {
        // 1. Try launching the Google Gemini app directly
        val bardLaunch = packageManager.getLaunchIntentForPackage("com.google.android.apps.bard")?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (bardLaunch != null && runCatching { startActivity(bardLaunch) }.isSuccess) return

        // 2. Try invoking the system Voice / Gemini Assistant overlay directly over the active app!
        val voiceAssist = Intent(Intent.ACTION_VOICE_COMMAND).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { startActivity(voiceAssist) }.isSuccess) return

        val assist = Intent(Intent.ACTION_ASSIST).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { startActivity(assist) }.isSuccess) return

        // 3. Fallback to Google app or Gemini web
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
        // 1. Direct Google Lens URI inside the Google app (works on virtually all Android devices!)
        val googleAppLens = Intent(Intent.ACTION_VIEW, Uri.parse("googleapp://lens")).apply {
            setPackage("com.google.android.googlequicksearchbox")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { startActivity(googleAppLens) }.isSuccess) return

        // 2. Standalone Google Lens app if installed
        val standaloneLens = packageManager.getLaunchIntentForPackage("com.google.ar.lens")?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (standaloneLens != null && runCatching { startActivity(standaloneLens) }.isSuccess) return

        // 3. Google Lens action / System Screen Search (Circle to Search / Assist)
        val lensAction = Intent("com.google.android.googlequicksearchbox.LENS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { startActivity(lensAction) }.isSuccess) return

        val assist = Intent(Intent.ACTION_ASSIST).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { startActivity(assist) }.isSuccess) return

        // 4. Web fallback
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
