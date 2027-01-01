package com.glasslauncher.app.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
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
import android.widget.LinearLayout
import android.widget.SeekBar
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
 * System-wide floating theme-matched glass bubble & radial Preset Dial that hovers over other apps.
 * - Quick Tap: expands theme-matched Quick Controls (Volume, Brightness, Media, Torch, Rotate, Home).
 * - Press & Hold: blooms a 90° Quarter-Arc Radial Preset Dial around the bubble aligned to the active theme.
 *   Slide your finger out onto any shortcut and release — OR release on the center and tap any shortcut!
 * - Drag immediately: repositions the bubble cleanly along either screen edge.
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
    private var panelBackdrop: View? = null
    private var radialDialView: RadialDialOverlayView? = null

    private var isExpanded = false
    private var isRadialOpen = false
    private var isTorchOn = false
    private var bubbleOpacity = 0.85f

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        preferences = LauncherPreferences(this)
        isRunning = true
        startForegroundSafe()

        // Live-sync theme palette, opacity, and custom radial dial shortcuts
        serviceScope.launch {
            preferences.settingsFlow.collectLatest { settings ->
                currentSettings = settings
                currentPalette = settings.themePreset.toPalette()
                bubbleOpacity = settings.floatingBubbleOpacity.coerceIn(0.35f, 1.0f)
                applyThemeToBubbleView()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        bubbleOpacity = intent?.getFloatExtra(EXTRA_OPACITY, bubbleOpacity)?.coerceIn(0.35f, 1.0f) ?: bubbleOpacity

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (bubbleView == null) {
            showCollapsedBubble()
        } else {
            applyThemeToBubbleView()
        }

        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        mainHandler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
        removeRadialDial()
        removePanel()
        removeBubble()
    }

    private fun startForegroundSafe() {
        val channelId = "glasslauncher_floating_bubble"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Floating Quick Dial",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Keeps the GlassLauncher floating quick-controls & radial shortcut dial active over other apps"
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
            .setContentTitle("GlassLauncher Dial Active")
            .setContentText("Tap for Quick Controls · Press & Hold for Radial Shortcuts")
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
        val strokeColor = withAlpha(currentPalette.accent.toArgb(), 190)
        val iconColor = currentPalette.primaryTextOnCard.toArgb()

        container.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(bgColor)
            setStroke(dp(1.8f), strokeColor)
        }
        container.alpha = bubbleOpacity
        glyph.setTextColor(iconColor)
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

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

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
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false
        var radialTriggeredThisGesture = false

        val longPressRunnable = Runnable {
            if (!moved && !isExpanded) {
                radialTriggeredThisGesture = true
                container.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                val loc = IntArray(2)
                container.getLocationOnScreen(loc)
                val anchorX = loc[0] + sizePx * 0.5f
                val anchorY = loc[1] + sizePx * 0.5f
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
                    moved = false
                    radialTriggeredThisGesture = false
                    container.animate().scaleX(0.92f).scaleY(0.92f).setDuration(90).start()
                    mainHandler.removeCallbacks(longPressRunnable)
                    mainHandler.postDelayed(longPressRunnable, HOLD_TO_DIAL_MS)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (radialTriggeredThisGesture) {
                        // Slide finger outward to highlight radial wedges live!
                        radialDialView?.updateSlidePointer(event.rawX, event.rawY)
                        return@setOnTouchListener true
                    }
                    val dx = (event.rawX - initialTouchX).roundToInt()
                    val dy = (event.rawY - initialTouchY).roundToInt()
                    if (abs(dx) > dp(8) || abs(dy) > dp(8)) {
                        moved = true
                        mainHandler.removeCallbacks(longPressRunnable)
                    }
                    if (moved) {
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
                                // User held and lifted finger on the center dial -> stay open so they can tap any wedge!
                                bubbleView?.visibility = View.GONE
                                dial.latchForTapMode()
                            }
                        } else {
                            removeRadialDial()
                        }
                        radialTriggeredThisGesture = false
                        return@setOnTouchListener true
                    }

                    if (!moved && event.action == MotionEvent.ACTION_UP) {
                        toggleExpandedPanel()
                    } else if (moved) {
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

    private fun showRadialDial(anchorX: Float, anchorY: Float) {
        removeRadialDial()
        removePanel()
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
            onActivate = { chosen ->
                removeRadialDial()
                executeDialShortcut(chosen)
            },
            onDismiss = {
                removeRadialDial()
            }
        )

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val dialParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )

        radialDialView = dialView
        runCatching { windowManager.addView(dialView, dialParams) }
    }

    private fun removeRadialDial() {
        isRadialOpen = false
        radialDialView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        radialDialView = null
        if (!isExpanded) {
            bubbleView?.visibility = View.VISIBLE
        }
    }

    private fun executeDialShortcut(item: DialShortcutItem) {
        when (item.kind) {
            DialShortcutKind.NAVIGATION -> {
                val target = item.target.uppercase()
                if (target == "HOME") {
                    val intent = Intent(this, MainActivity::class.java).apply {
                        putExtra(EXTRA_NAV_TARGET, "HOME")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    runCatching { startActivity(intent) }
                } else {
                    val intent = Intent(this, MainActivity::class.java).apply {
                        putExtra(EXTRA_NAV_TARGET, target)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    runCatching { startActivity(intent) }
                }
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
                    "CONTROLS" -> showExpandedPanel()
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

    private fun toggleExpandedPanel() {
        if (isExpanded) {
            removePanel()
        } else {
            showExpandedPanel()
        }
    }

    private fun showExpandedPanel() {
        removeRadialDial()
        removePanel()
        isExpanded = true
        bubbleView?.visibility = View.GONE

        val palette = currentPalette
        val cardTint = palette.dialogBaseTint.toArgb()
        val accentColor = palette.accent.toArgb()
        val primaryText = palette.primaryTextOnCard.toArgb()
        val secondaryText = palette.secondaryTextOnCard.toArgb()
        val scrimColor = withAlpha(palette.scrimColor.toArgb(), 130)

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val backdrop = FrameLayout(this).apply {
            setBackgroundColor(scrimColor)
            setOnClickListener { removePanel() }
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(26).toFloat()
                setColor(withAlpha(cardTint, 240))
                setStroke(dp(1.2f), withAlpha(accentColor, 105))
            }
            setOnClickListener { /* swallow clicks inside card */ }
        }

        // Header Row
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleView = TextView(this).apply {
            text = "Quick Controls"
            setTextColor(primaryText)
            textSize = 16f
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val dialEditBtn = createSmallPillButton("Dial", primaryText, accentColor) {
            removePanel()
            val intent = Intent(this, MainActivity::class.java).apply {
                putExtra(EXTRA_NAV_TARGET, "BUBBLE_SETTINGS")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            runCatching { startActivity(intent) }
        }
        val hideBtn = createSmallPillButton("Hide", primaryText, accentColor) {
            stopSelf()
        }
        val closeBtn = createSmallPillButton("✕", primaryText, accentColor) {
            removePanel()
        }
        header.addView(titleView)
        header.addView(dialEditBtn)
        header.addView(spaceX(6))
        header.addView(hideBtn)
        header.addView(spaceX(6))
        header.addView(closeBtn)
        card.addView(header)
        card.addView(spaceY(4))

        val hintView = TextView(this).apply {
            text = "Tip: Press & hold the bubble for your radial shortcut dial"
            setTextColor(secondaryText)
            textSize = 11f
        }
        card.addView(hintView)
        card.addView(spaceY(12))

        // 1. MEDIA VOLUME ROW
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val volLabel = TextView(this).apply {
            text = "Volume  ${(curVol * 100) / maxVol}%"
            setTextColor(primaryText)
            textSize = 13f
        }
        card.addView(volLabel)

        val volRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val volSeek = SeekBar(this).apply {
            max = maxVol
            progress = curVol
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        runCatching {
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0)
                        }
                    }
                    volLabel.text = "Volume  ${(progress * 100) / maxVol}%"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        val muteBtn = createSmallPillButton(if (curVol == 0) "Unmute" else "Mute", primaryText, accentColor) { btn ->
            val nowVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val target = if (nowVol > 0) 0 else (maxVol / 2).coerceAtLeast(1)
            runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
            volSeek.progress = target
            volLabel.text = "Volume  ${(target * 100) / maxVol}%"
            btn.text = if (target == 0) "Unmute" else "Mute"
        }
        volRow.addView(volSeek)
        volRow.addView(spaceX(8))
        volRow.addView(muteBtn)
        card.addView(volRow)
        card.addView(spaceY(12))

        // 2. BRIGHTNESS ROW
        val canWrite = Settings.System.canWrite(this)
        val curBright = runCatching {
            Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        }.getOrDefault(128).coerceIn(10, 255)

        val brightLabel = TextView(this).apply {
            text = if (canWrite) {
                "Brightness  ${(curBright * 100) / 255}%"
            } else {
                "Brightness  (Tap to allow system control)"
            }
            setTextColor(primaryText)
            textSize = 13f
            if (!canWrite) {
                setOnClickListener {
                    removePanel()
                    val intent = Intent(
                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:$packageName")
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    startActivity(intent)
                }
            }
        }
        card.addView(brightLabel)

        val brightSeek = SeekBar(this).apply {
            max = 245
            progress = (curBright - 10).coerceIn(0, 245)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val value = progress + 10
                    if (fromUser && Settings.System.canWrite(this@FloatingBubbleService)) {
                        applySystemBrightness(value)
                    }
                    brightLabel.text = "Brightness  ${(value * 100) / 255}%"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        card.addView(brightSeek)
        card.addView(spaceY(6))

        // Brightness Presets
        val brightPresets = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        listOf("25%" to 64, "65%" to 166, "100%" to 255).forEachIndexed { idx, (label, value) ->
            val chip = createEqualPillButton(label, primaryText, accentColor) {
                if (Settings.System.canWrite(this)) {
                    applySystemBrightness(value)
                    brightSeek.progress = (value - 10).coerceIn(0, 245)
                    brightLabel.text = "Brightness  ${(value * 100) / 255}%"
                } else {
                    removePanel()
                    val intent = Intent(
                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:$packageName")
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    startActivity(intent)
                }
            }
            brightPresets.addView(chip)
            if (idx < 2) brightPresets.addView(spaceX(6))
        }
        card.addView(brightPresets)
        card.addView(spaceY(14))

        // 3. MEDIA PLAYBACK CONTROLS
        val mediaLabel = TextView(this).apply {
            text = "Media"
            setTextColor(secondaryText)
            textSize = 12f
        }
        card.addView(mediaLabel)
        card.addView(spaceY(6))

        val mediaRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        mediaRow.addView(createEqualPillButton("⏮ Prev", primaryText, accentColor) { dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) })
        mediaRow.addView(spaceX(6))
        mediaRow.addView(createEqualPillButton("⏯ Play / Pause", primaryText, accentColor) { dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) })
        mediaRow.addView(spaceX(6))
        mediaRow.addView(createEqualPillButton("Next ⏭", primaryText, accentColor) { dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) })
        card.addView(mediaRow)
        card.addView(spaceY(12))

        // 4. QUICK UTILITIES ROW
        val utilRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        utilRow.addView(createEqualPillButton(if (isTorchOn) "Torch: ON" else "Torch", primaryText, accentColor) { btn ->
            toggleFlashlight()
            btn.text = if (isTorchOn) "Torch: ON" else "Torch"
        })
        utilRow.addView(spaceX(6))
        utilRow.addView(createEqualPillButton(if (isAutoRotateOn()) "Rotate: ON" else "Rotate: OFF", primaryText, accentColor) { btn ->
            if (Settings.System.canWrite(this)) {
                val next = if (isAutoRotateOn()) 0 else 1
                runCatching {
                    Settings.System.putInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, next)
                }
                btn.text = if (next == 1) "Rotate: ON" else "Rotate: OFF"
            } else {
                removePanel()
                val intent = Intent(
                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:$packageName")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                startActivity(intent)
            }
        })
        utilRow.addView(spaceX(6))
        utilRow.addView(createEqualPillButton("Home", primaryText, accentColor) {
            removePanel()
            val homeIntent = Intent(this, MainActivity::class.java).apply {
                putExtra(EXTRA_NAV_TARGET, "HOME")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(homeIntent)
        })
        card.addView(utilRow)

        val cardParams = FrameLayout.LayoutParams(
            (resources.displayMetrics.widthPixels * 0.88f).toInt().coerceAtMost(dp(360)),
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        backdrop.addView(card, cardParams)

        val backdropParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        panelBackdrop = backdrop
        runCatching { windowManager.addView(backdrop, backdropParams) }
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

    private fun createSmallPillButton(
        label: String,
        textColor: Int,
        accentColor: Int,
        onClick: (TextView) -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(textColor)
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(dp(11), dp(6), dp(11), dp(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(withAlpha(accentColor, 34))
                setStroke(dp(0.8f), withAlpha(accentColor, 85))
            }
            setOnClickListener { onClick(this) }
        }
    }

    private fun createEqualPillButton(
        label: String,
        textColor: Int,
        accentColor: Int,
        onClick: (TextView) -> Unit
    ): TextView {
        return createSmallPillButton(label, textColor, accentColor, onClick).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setPadding(dp(6), dp(9), dp(6), dp(9))
        }
    }

    private fun spaceX(dpVal: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(dp(dpVal), 1)
    }

    private fun spaceY(dpVal: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(dpVal))
    }

    private fun removePanel() {
        isExpanded = false
        panelBackdrop?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        panelBackdrop = null
        if (!isRadialOpen) {
            bubbleView?.visibility = View.VISIBLE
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
        const val EXTRA_OPACITY = "extra_opacity"
        const val EXTRA_NAV_TARGET = "extra_nav_target"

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

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingBubbleService::class.java))
        }
    }
}
