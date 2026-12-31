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
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.glasslauncher.app.MainActivity
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * System-wide floating monochrome glass bubble that hovers over other apps (e.g. YouTube, Chrome, Games).
 * Tap the bubble to expand instant Volume, Brightness, Media Play/Pause/Skip, Flashlight,
 * Rotation Lock, and Home controls without leaving the active app.
 */
class FloatingBubbleService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var audioManager: AudioManager

    private var bubbleView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var panelBackdrop: View? = null

    private var isExpanded = false
    private var isTorchOn = false
    private var bubbleOpacity = 0.85f

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        isRunning = true
        startForegroundSafe()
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
            bubbleView?.alpha = bubbleOpacity
        }

        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        removePanel()
        removeBubble()
    }

    private fun startForegroundSafe() {
        val channelId = "glasslauncher_floating_bubble"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Floating Quick Bubble",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Keeps the GlassLauncher floating volume & brightness bubble active over other apps"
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
            .setContentTitle("GlassLauncher Bubble Active")
            .setContentText("Tap bubble over any app for Volume, Brightness & Media")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(openAppIntent)
            .addAction(
                Notification.Action.Builder(null, "Hide Bubble", stopIntent).build()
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

    @SuppressLint("ClickableViewAccessibility")
    private fun showCollapsedBubble() {
        removeBubble()

        val sizePx = dp(52)
        val container = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(215, 22, 22, 24))
                setStroke(dp(1.5f), Color.argb(145, 255, 255, 255))
            }
            elevation = dp(10).toFloat()
            alpha = bubbleOpacity
        }

        val glyph = TextView(this).apply {
            text = "◎"
            setTextColor(Color.WHITE)
            textSize = 20f
            gravity = Gravity.CENTER
        }
        container.addView(
            glyph,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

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
            x = metrics.widthPixels - sizePx - dp(10)
            y = (metrics.heightPixels * 0.42f).toInt()
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    container.animate().scaleX(0.92f).scaleY(0.92f).setDuration(90).start()
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).roundToInt()
                    val dy = (event.rawY - initialTouchY).roundToInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) {
                        moved = true
                    }
                    params.x = initialX + dx
                    params.y = (initialY + dy).coerceIn(dp(36), metrics.heightPixels - sizePx - dp(48))
                    runCatching { windowManager.updateViewLayout(container, params) }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    container.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
                    if (!moved && event.action == MotionEvent.ACTION_UP) {
                        toggleExpandedPanel()
                    } else {
                        // Smoothly snap bubble to nearest left or right screen edge
                        val screenW = resources.displayMetrics.widthPixels
                        val targetX = if (params.x + sizePx / 2 < screenW / 2) {
                            dp(8)
                        } else {
                            screenW - sizePx - dp(8)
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
        bubbleView = container
        runCatching { windowManager.addView(container, params) }
    }

    private fun toggleExpandedPanel() {
        if (isExpanded) {
            removePanel()
        } else {
            showExpandedPanel()
        }
    }

    private fun showExpandedPanel() {
        removePanel()
        isExpanded = true
        bubbleView?.visibility = View.GONE

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        // Full-screen translucent tap-to-dismiss backdrop
        val backdrop = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(115, 0, 0, 0))
            setOnClickListener { removePanel() }
        }

        // Monochrome Frosted Control Card
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(26).toFloat()
                setColor(Color.argb(238, 20, 20, 22))
                setStroke(dp(1), Color.argb(85, 255, 255, 255))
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
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(Typeface.SANS_SERIF, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val hideBtn = createSmallPillButton("Hide") {
            stopSelf()
        }
        val closeBtn = createSmallPillButton("✕") {
            removePanel()
        }
        header.addView(titleView)
        header.addView(hideBtn)
        header.addView(spaceX(6))
        header.addView(closeBtn)
        card.addView(header)
        card.addView(spaceY(14))

        // 1. MEDIA VOLUME ROW
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val volLabel = TextView(this).apply {
            text = "Volume  ${(curVol * 100) / maxVol}%"
            setTextColor(Color.argb(220, 255, 255, 255))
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
        val muteBtn = createSmallPillButton(if (curVol == 0) "Unmute" else "Mute") { btn ->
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
            setTextColor(Color.argb(220, 255, 255, 255))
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
            val chip = createEqualPillButton(label) {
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

        // 3. MEDIA PLAYBACK CONTROLS (works over YouTube, Spotify, etc. even without Notification Listener!)
        val mediaLabel = TextView(this).apply {
            text = "Media"
            setTextColor(Color.argb(175, 255, 255, 255))
            textSize = 12f
        }
        card.addView(mediaLabel)
        card.addView(spaceY(6))

        val mediaRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        mediaRow.addView(createEqualPillButton("⏮ Prev") { dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) })
        mediaRow.addView(spaceX(6))
        mediaRow.addView(createEqualPillButton("⏯ Play / Pause") { dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) })
        mediaRow.addView(spaceX(6))
        mediaRow.addView(createEqualPillButton("Next ⏭") { dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) })
        card.addView(mediaRow)
        card.addView(spaceY(12))

        // 4. QUICK UTILITIES ROW (Flashlight, Rotate Lock, Home)
        val utilRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        utilRow.addView(createEqualPillButton(if (isTorchOn) "Torch: ON" else "Torch") { btn ->
            toggleFlashlight()
            btn.text = if (isTorchOn) "Torch: ON" else "Torch"
        })
        utilRow.addView(spaceX(6))
        utilRow.addView(createEqualPillButton(if (isAutoRotateOn()) "Rotate: ON" else "Rotate: OFF") { btn ->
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
        utilRow.addView(createEqualPillButton("Home") {
            removePanel()
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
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

    private fun createSmallPillButton(label: String, onClick: (TextView) -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(Color.argb(38, 255, 255, 255))
                setStroke(dp(0.8f), Color.argb(70, 255, 255, 255))
            }
            setOnClickListener { onClick(this) }
        }
    }

    private fun createEqualPillButton(label: String, onClick: (TextView) -> Unit): TextView {
        return createSmallPillButton(label, onClick).apply {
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
        bubbleView?.visibility = View.VISIBLE
    }

    private fun removeBubble() {
        bubbleView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        bubbleView = null
        bubbleParams = null
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()

    companion object {
        private const val NOTIFICATION_ID = 4201
        const val ACTION_STOP = "com.glasslauncher.app.action.STOP_BUBBLE"
        const val EXTRA_OPACITY = "extra_opacity"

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
