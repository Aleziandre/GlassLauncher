package com.glasslauncher.app.service

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.CornerPathEffect
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.TextUtils
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.compose.ui.graphics.toArgb
import com.glasslauncher.app.data.DialShortcutItem
import com.glasslauncher.app.data.DialShortcutKind
import com.glasslauncher.app.ui.theme.GlassPalette
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class RadialSubOption(
    val id: String,
    val label: String,
    val glyphKey: String,
    val icon: Drawable? = null,
    val badgeCount: Int = 0
)

data class RadialAppNotificationPreview(
    val title: String,
    val text: String
)

/**
 * Theme-matched Radial Quarter-Arc Preset Dial & Integrated App Sub-Dial:
 * - Supports 1..5 shortcuts (single quarter-arc) and 6..10 shortcuts (dual concentric quarter-arc).
 * - Press & Hold on any Recent App (or directly on a Floating App Bubble) smoothly blurs the
 *   background and pops curved radial option wedges (Bubble Window, App Shortcuts, Notifications)
 *   directly out of the dial itself in the exact same concentric design language!
 */
@SuppressLint("ViewConstructor")
class RadialDialOverlayView(
    context: Context,
    private val rawAnchorX: Float,
    private val rawAnchorY: Float,
    shortcuts: List<DialShortcutItem>,
    appIcons: Map<String, Drawable>,
    private val palette: GlassPalette,
    private val dialOpacity: Float,
    private val animationSpeed: Float = 1.0f,
    private val reducedMotion: Boolean = false,
    private val headerCaption: String? = null,
    private val holdMenuEnabled: Boolean = false,
    private val onBlurRequested: ((Boolean) -> Unit)? = null,
    private val onLongPress: ((DialShortcutItem) -> Unit)? = null,
    private val onActivate: (DialShortcutItem) -> Unit,
    private val onDismiss: () -> Unit
) : View(context) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density

    private var shortcutsList: List<DialShortcutItem> = shortcuts
    private var appIconMap: Map<String, Drawable> = appIcons
    private val clampedOpacity: Float get() = dialOpacity.coerceIn(0.15f, 1.0f)

    private var openProgress: Float = 0f
    private var hoveredIndex: Int = -1
    private val hoverWeights = FloatArray(12)
    var isLatchedForTap: Boolean = false
        private set

    // Integrated Radial App Sub-Dial state (popped out from the dial with blurred background!)
    private var isSubDialOpen: Boolean = false
    private var subDialStandalone: Boolean = false
    private var subDialProgress: Float = 0f
    private var subAppLabel: String = ""
    private var subAppIcon: Drawable? = null
    private var subOptions: List<RadialSubOption> = emptyList()
    private var subNotifications: List<RadialAppNotificationPreview> = emptyList()
    private var subOnSelect: ((RadialSubOption) -> Unit)? = null
    private var subOnTapNotification: (() -> Unit)? = null
    private var subHoveredIndex: Int = -1
    private val subHoverWeights = FloatArray(12)
    private var notifBannerRect = RectF()
    private var subDialAnimator: ValueAnimator? = null

    // Hold-to-open-subdial state for Recent Apps
    private var holdTargetIdx: Int = -1
    private var holdDownX: Float = 0f
    private var holdDownY: Float = 0f
    private var holdProgress: Float = 0f
    private var longPressConsumed: Boolean = false
    private var isDismissing: Boolean = false

    private val activeCount: Int
        get() = if (isSubDialOpen) subOptions.size else shortcutsList.size
    private val isDualRing: Boolean
        get() = activeCount > 5
    private val innerRingCount: Int
        get() = if (isDualRing) activeCount / 2 else activeCount
    private val outerRingCount: Int
        get() = if (isDualRing) activeCount - innerRingCount else 0

    // Computed geometry in local view coordinates
    private var cx: Float = rawAnchorX
    private var cy: Float = rawAnchorY
    private var isLowerHalf: Boolean = true
    private var innerR: Float = dp(82f)
    private var midR: Float = dp(142f)
    private var outerR: Float = dp(200f)
    private var startAngleDeg: Float = 272f
    private var sweepAngleDeg: Float = -104f

    // Reusable Paints
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trayFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trayStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val spokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val wedgeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val wedgeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val holdArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val centerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val centerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val glyphFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val badgeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        setShadowLayer(dp(3f), 0f, dp(1f), Color.argb(140, 0, 0, 0))
    }
    private val arcTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        setShadowLayer(dp(3f), 0f, dp(1f), Color.argb(140, 0, 0, 0))
    }
    private val centerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        setShadowLayer(dp(2.5f), 0f, dp(1f), Color.argb(120, 0, 0, 0))
    }
    private val notifCardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val notifCardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val notifHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val notifTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val notifBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

    private val accentArgb = palette.accent.toArgb()
    private val onAccentArgb = palette.onAccent.toArgb()
    private val cardArgb = palette.dialogBaseTint.toArgb()
    private val textArgb = palette.primaryTextOnCard.toArgb()
    private val subTextArgb = palette.secondaryTextOnCard.toArgb()
    private val scrimArgb = palette.scrimColor.toArgb()

    private val openAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = if (reducedMotion) 80L else (260f / animationSpeed.coerceIn(0.45f, 2.2f)).toLong().coerceIn(90L, 620L)
        interpolator = OvershootInterpolator(1.08f)
        addUpdateListener { anim ->
            openProgress = (anim.animatedValue as Float).coerceAtLeast(0f)
            invalidate()
        }
    }

    private var dismissAnimator: ValueAnimator? = null
    private var holdAnimator: ValueAnimator? = null

    init {
        isClickable = true
        isFocusable = true
        wedgeFillPaint.pathEffect = CornerPathEffect(dp(10f))
        wedgeStrokePaint.pathEffect = CornerPathEffect(dp(10f))
        trayFillPaint.pathEffect = CornerPathEffect(dp(18f))
        trayStrokePaint.pathEffect = CornerPathEffect(dp(18f))
        spokePaint.pathEffect = DashPathEffect(floatArrayOf(dp(4f), dp(5f)), 0f)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        openAnimator.start()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        openAnimator.cancel()
        dismissAnimator?.cancel()
        holdAnimator?.cancel()
        subDialAnimator?.cancel()
    }

    /**
     * Pops an app's Shortcuts, Live Notifications, and Bubble Window options directly out of this dial
     * in the same concentric radial aesthetic while blurring the background.
     */
    fun enterAppSubDial(
        appLabel: String,
        appIcon: Drawable?,
        options: List<RadialSubOption>,
        notifications: List<RadialAppNotificationPreview>,
        standalone: Boolean = false,
        onSelectOption: (RadialSubOption) -> Unit,
        onTapNotification: () -> Unit
    ) {
        cancelHoldGesture()
        isSubDialOpen = true
        subDialStandalone = standalone
        subAppLabel = appLabel
        subAppIcon = appIcon
        subOptions = options
        subNotifications = notifications
        subOnSelect = onSelectOption
        subOnTapNotification = onTapNotification
        subHoveredIndex = -1
        subHoverWeights.fill(0f)
        isLatchedForTap = true
        computeGeometry(width.toFloat(), height.toFloat())
        onBlurRequested?.invoke(true)

        subDialAnimator?.cancel()
        if (reducedMotion) {
            subDialProgress = 1f
            invalidate()
        } else {
            subDialAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = (270f / animationSpeed.coerceIn(0.45f, 2.2f)).toLong().coerceIn(90L, 580L)
                interpolator = OvershootInterpolator(1.08f)
                addUpdateListener { anim ->
                    subDialProgress = (anim.animatedValue as Float).coerceAtLeast(0f)
                    invalidate()
                }
                start()
            }
        }
    }

    fun exitAppSubDial() {
        if (!isSubDialOpen) return
        if (subDialStandalone) {
            animateDismiss { onDismiss() }
            return
        }
        subHoveredIndex = -1
        subDialAnimator?.cancel()
        if (reducedMotion) {
            isSubDialOpen = false
            subDialProgress = 0f
            computeGeometry(width.toFloat(), height.toFloat())
            onBlurRequested?.invoke(false)
            invalidate()
        } else {
            val start = subDialProgress.coerceIn(0f, 1f)
            subDialAnimator = ValueAnimator.ofFloat(start, 0f).apply {
                duration = (180f / animationSpeed.coerceIn(0.45f, 2.2f)).toLong().coerceIn(70L, 340L)
                interpolator = DecelerateInterpolator()
                addUpdateListener { anim ->
                    subDialProgress = (anim.animatedValue as Float).coerceAtLeast(0f)
                    invalidate()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        isSubDialOpen = false
                        subDialProgress = 0f
                        subOptions = emptyList()
                        subNotifications = emptyList()
                        computeGeometry(width.toFloat(), height.toFloat())
                        onBlurRequested?.invoke(false)
                        invalidate()
                    }
                })
                start()
            }
        }
    }

    fun animateDismiss(onEnd: () -> Unit) {
        if (isDismissing) return
        isDismissing = true
        cancelHoldGesture()
        openAnimator.cancel()
        subDialAnimator?.cancel()
        if (reducedMotion || openProgress <= 0.05f) {
            onEnd()
            return
        }
        val start = openProgress.coerceIn(0f, 1f)
        dismissAnimator = ValueAnimator.ofFloat(start, 0f).apply {
            duration = (150f / animationSpeed.coerceIn(0.45f, 2.2f)).toLong().coerceIn(70L, 300L)
            addUpdateListener { anim ->
                openProgress = (anim.animatedValue as Float).coerceAtLeast(0f)
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    onEnd()
                }
            })
            start()
        }
    }

    private fun startHoldGesture(idx: Int, x: Float, y: Float) {
        if (!holdMenuEnabled || onLongPress == null || isSubDialOpen || idx < 0 || idx >= shortcutsList.size) return
        cancelHoldGesture()
        holdTargetIdx = idx
        holdDownX = x
        holdDownY = y
        longPressConsumed = false
        holdAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 340L
            addUpdateListener { anim ->
                holdProgress = (anim.animatedValue as Float).coerceIn(0f, 1f)
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }
                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled && holdTargetIdx in shortcutsList.indices) {
                        longPressConsumed = true
                        holdProgress = 0f
                        val targetItem = shortcutsList[holdTargetIdx]
                        holdTargetIdx = -1
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        invalidate()
                        onLongPress.invoke(targetItem)
                    }
                }
            })
            start()
        }
    }

    private fun cancelHoldGesture() {
        holdAnimator?.cancel()
        holdAnimator = null
        holdTargetIdx = -1
        holdProgress = 0f
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        computeGeometry((right - left).toFloat(), (bottom - top).toFloat())
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        computeGeometry(w.toFloat(), h.toFloat())
    }

    private fun computeGeometry(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        val selfLoc = IntArray(2)
        getLocationOnScreen(selfLoc)
        val localAnchorX = rawAnchorX - selfLoc[0]
        val localAnchorY = rawAnchorY - selfLoc[1]

        val marginX = dp(32f)
        val marginTop = dp(52f)
        val marginBottom = dp(52f)
        cx = localAnchorX.coerceIn(marginX, (w - marginX).coerceAtLeast(marginX))
        cy = localAnchorY.coerceIn(marginTop, (h - marginBottom).coerceAtLeast(marginTop))

        val isRight = cx >= w * 0.5f
        val isLower = cy >= h * 0.48f
        isLowerHalf = isLower

        val horizSpace = if (isRight) cx - dp(22f) else (w - cx) - dp(22f)
        val vertSpace = if (isLower) cy - dp(48f) else (h - cy) - dp(48f)
        val maxFitR = min(horizSpace, vertSpace).coerceIn(dp(154f), dp(228f))

        if (isDualRing) {
            outerR = maxFitR
            innerR = (outerR * 0.34f).coerceAtLeast(dp(64f))
            midR = (innerR + outerR) * 0.5f
        } else {
            outerR = maxFitR.coerceAtMost(dp(212f))
            innerR = (outerR * 0.50f).coerceAtLeast(dp(78f))
            midR = innerR
        }

        val sweep = if (isDualRing) 116f else 104f
        when {
            isRight && isLower -> {
                startAngleDeg = 272f
                sweepAngleDeg = -sweep
            }
            !isRight && isLower -> {
                startAngleDeg = 268f
                sweepAngleDeg = +sweep
            }
            isRight && !isLower -> {
                startAngleDeg = 88f
                sweepAngleDeg = +sweep
            }
            else -> {
                startAngleDeg = 92f
                sweepAngleDeg = -sweep
            }
        }
    }

    fun updateSlidePointer(rawX: Float, rawY: Float): Int {
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        return updateLocalPointer(rawX - loc[0], rawY - loc[1])
    }

    fun latchForTapMode() {
        isLatchedForTap = true
        hoveredIndex = -1
        invalidate()
    }

    fun getHoveredShortcut(): DialShortcutItem? = shortcutsList.getOrNull(hoveredIndex)

    private fun hitTestWedgeIndex(x: Float, y: Float, totalCount: Int): Int {
        if (totalCount <= 0) return -1
        val dx = x - cx
        val dy = y - cy
        val dist = hypot(dx, dy)
        if (dist < dp(42f)) return -1

        val rawDeg = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()) + 360f) % 360f
        val rel = signedDeltaInSweepDirection(rawDeg, startAngleDeg, sweepAngleDeg)
        val absSweep = abs(sweepAngleDeg)
        val tolerance = 14f

        if (rel >= -tolerance && rel <= absSweep + tolerance && dist <= outerR + dp(72f)) {
            val clamped = rel.coerceIn(0f, absSweep - 0.001f)
            return if (totalCount > 5) {
                val innerC = totalCount / 2
                val outerC = totalCount - innerC
                if (dist <= midR) {
                    ((clamped / absSweep) * innerC).toInt().coerceIn(0, innerC - 1)
                } else {
                    innerC + ((clamped / absSweep) * outerC).toInt().coerceIn(0, outerC - 1)
                }
            } else {
                ((clamped / absSweep) * totalCount).toInt().coerceIn(0, totalCount - 1)
            }
        }
        return -1
    }

    private fun updateLocalPointer(x: Float, y: Float): Int {
        if (isSubDialOpen) {
            val next = hitTestWedgeIndex(x, y, subOptions.size)
            if (next != subHoveredIndex) {
                subHoveredIndex = next
                if (next != -1) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                invalidate()
            }
            return subHoveredIndex
        } else {
            val next = hitTestWedgeIndex(x, y, shortcutsList.size)
            if (next != hoveredIndex) {
                hoveredIndex = next
                if (next != -1) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                invalidate()
            }
            return hoveredIndex
        }
    }

    private fun signedDeltaInSweepDirection(angleDeg: Float, startDeg: Float, sweepDeg: Float): Float {
        var diff = (angleDeg - startDeg) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return if (sweepDeg >= 0f) diff else -diff
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isLatchedForTap || isDismissing) return true
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                longPressConsumed = false
                if (isSubDialOpen) {
                    updateLocalPointer(event.x, event.y)
                } else {
                    val idx = updateLocalPointer(event.x, event.y)
                    if (idx != -1 && holdMenuEnabled && onLongPress != null) {
                        startHoldGesture(idx, event.x, event.y)
                    }
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (longPressConsumed) return true
                val idx = updateLocalPointer(event.x, event.y)
                if (!isSubDialOpen && holdTargetIdx != -1) {
                    val movedDist = hypot(event.x - holdDownX, event.y - holdDownY)
                    if (idx != holdTargetIdx || movedDist > dp(16f)) {
                        cancelHoldGesture()
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                val consumed = longPressConsumed
                cancelHoldGesture()
                longPressConsumed = false
                if (consumed) return true

                val distToHub = hypot(event.x - cx, event.y - cy)

                if (isSubDialOpen) {
                    // Tap inside Live Notifications Glass Pill
                    if (subNotifications.isNotEmpty() && notifBannerRect.contains(event.x, event.y)) {
                        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        subOnTapNotification?.invoke()
                        return true
                    }
                    // Tap center hub -> back to Recent Apps (or dismiss if standalone)
                    if (distToHub <= dp(36f)) {
                        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        exitAppSubDial()
                        return true
                    }
                    // Tap a popped-out radial option wedge
                    val idx = updateLocalPointer(event.x, event.y)
                    val opt = subOptions.getOrNull(idx)
                    if (opt != null) {
                        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        subOnSelect?.invoke(opt)
                    } else {
                        animateDismiss { onDismiss() }
                    }
                    return true
                }

                val idx = updateLocalPointer(event.x, event.y)
                val item = shortcutsList.getOrNull(idx)
                if (item != null) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    onActivate(item)
                } else {
                    animateDismiss { onDismiss() }
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                cancelHoldGesture()
                longPressConsumed = false
                animateDismiss { onDismiss() }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        val p = openProgress.coerceIn(0f, 1.15f)
        val alphaP = p.coerceIn(0f, 1f)
        val subP = if (isSubDialOpen) subDialProgress.coerceIn(0f, 1.15f) else 0f
        val subAlphaP = subP.coerceIn(0f, 1f)
        val op = clampedOpacity

        // Advance continuous 60/120fps hover wave weights
        var needsNextFrame = false
        val targetWeights = if (isSubDialOpen) subHoverWeights else hoverWeights
        val activeHover = if (isSubDialOpen) subHoveredIndex else hoveredIndex
        val loopCount = min(activeCount, targetWeights.size)
        for (i in 0 until loopCount) {
            val target = if (i == activeHover) 1f else 0f
            val cur = targetWeights[i]
            val delta = target - cur
            if (abs(delta) > 0.008f) {
                targetWeights[i] = if (reducedMotion) target else (cur + delta * 0.34f).coerceIn(0f, 1f)
                needsNextFrame = true
            } else {
                targetWeights[i] = target
            }
        }

        // 1. Translucent theme-matched backdrop scrim (deepens smoothly when blurred sub-dial opens!)
        val baseScrimFactor = (0.18f + op * 0.64f) + 0.24f * subAlphaP
        val baseScrimAlpha = (Color.alpha(scrimArgb) * baseScrimFactor * alphaP).roundToInt().coerceIn(0, 224)
        scrimPaint.color = withAlpha(scrimArgb, baseScrimAlpha)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)

        // When sub-dial pops out, pop scale blooms fresh from the center!
        val dialScale = if (isSubDialOpen) {
            (0.55f + 0.45f * subP) * (0.45f + 0.55f * p)
        } else {
            0.45f + 0.55f * p
        }
        val animInnerR = innerR * dialScale
        val animMidR = midR * dialScale
        val animOuterR = outerR * dialScale
        val renderAlpha = if (isSubDialOpen) alphaP * subAlphaP else alphaP

        // 2. Curved Outer Precision Tick Ruler & Arc Caption
        val tickInner = animOuterR + dp(9f)
        val tickSteps = 32
        tickPaint.strokeWidth = dp(1f)
        for (i in 0..tickSteps) {
            val frac = i.toFloat() / tickSteps
            val deg = startAngleDeg + sweepAngleDeg * frac
            val rad = Math.toRadians(deg.toDouble())
            val isMajor = i % 8 == 0
            val len = if (isMajor) dp(7f) else dp(4f)
            tickPaint.color = withAlpha(accentArgb, ((if (isMajor) 170 else 86) * renderAlpha).roundToInt())
            canvas.drawLine(
                cx + (tickInner * cos(rad)).toFloat(),
                cy + (tickInner * sin(rad)).toFloat(),
                cx + ((tickInner + len) * cos(rad)).toFloat(),
                cy + ((tickInner + len) * sin(rad)).toFloat(),
                tickPaint
            )
        }

        val labelArcR = tickInner + dp(18f)
        val arcLabelPath = Path()
        val labelRect = RectF(cx - labelArcR, cy - labelArcR, cx + labelArcR, cy + labelArcR)
        val textSweep = abs(sweepAngleDeg)
        val minAngle = min(startAngleDeg, startAngleDeg + sweepAngleDeg)
        val midAngleNorm = ((startAngleDeg + sweepAngleDeg * 0.5f) % 360f + 360f) % 360f
        if (midAngleNorm in 180f..360f) {
            arcLabelPath.addArc(labelRect, minAngle, textSweep)
        } else {
            arcLabelPath.addArc(labelRect, minAngle + textSweep, -textSweep)
        }
        arcTitlePaint.textSize = dp(9.2f)
        arcTitlePaint.letterSpacing = 0.16f
        arcTitlePaint.color = withAlpha(textArgb, (228 * renderAlpha).roundToInt())
        val caption = when {
            isSubDialOpen -> "${subAppLabel.uppercase().take(14)} · SHORTCUTS & ALERTS"
            headerCaption != null -> headerCaption
            isLatchedForTap -> "TAP A SHORTCUT"
            else -> "PRESET DIAL · SLIDE OR TAP"
        }
        canvas.drawTextOnPath(caption, arcLabelPath, 0f, 0f, arcTitlePaint)

        // 3. Outer Unified Curved Glass Tray
        val trayPadR = dp(6f)
        val trayPadAngle = if (sweepAngleDeg >= 0f) 2.5f else -2.5f
        val trayPath = buildAnnularWedgePath(
            cx = cx,
            cy = cy,
            rInner = (animInnerR - trayPadR).coerceAtLeast(dp(38f)),
            rOuter = animOuterR + trayPadR,
            startDeg = startAngleDeg - trayPadAngle,
            sweepDeg = sweepAngleDeg + trayPadAngle * 2f
        )
        val trayAlpha = ((32f + op * 196f) * renderAlpha).roundToInt().coerceIn(0, 232)
        trayFillPaint.color = withAlpha(cardArgb, trayAlpha)
        trayStrokePaint.strokeWidth = dp(1.25f)
        trayStrokePaint.color = withAlpha(accentArgb, ((85f + op * 55f) * renderAlpha).roundToInt().coerceIn(0, 195))
        canvas.drawPath(trayPath, trayFillPaint)
        canvas.drawPath(trayPath, trayStrokePaint)

        // 4. Subtle Dashed Radial Spokes
        spokePaint.strokeWidth = dp(1f)
        spokePaint.color = withAlpha(accentArgb, (82 * renderAlpha).roundToInt())
        val spokeCount = innerRingCount.coerceAtLeast(1)
        val spokeStep = sweepAngleDeg / spokeCount
        for (i in 0 until spokeCount) {
            val midDeg = startAngleDeg + spokeStep * (i + 0.5f)
            val rad = Math.toRadians(midDeg.toDouble())
            val spokeStart = dp(35f)
            val spokeEnd = (animInnerR - dp(5f)).coerceAtLeast(spokeStart + 1f)
            canvas.drawLine(
                cx + (spokeStart * cos(rad)).toFloat(),
                cy + (spokeStart * sin(rad)).toFloat(),
                cx + (spokeEnd * cos(rad)).toFloat(),
                cy + (spokeEnd * sin(rad)).toFloat(),
                spokePaint
            )
        }

        // 5. Render Wedges (either main shortcuts/recents OR integrated app sub-dial options!)
        if (isSubDialOpen) {
            if (isDualRing) {
                val gapR = dp(3.5f)
                drawSubOptionBand(canvas, 0, innerRingCount, animInnerR, (animMidR - gapR).coerceAtLeast(animInnerR + dp(20f)), renderAlpha, compact = true)
                drawSubOptionBand(canvas, innerRingCount, outerRingCount, animMidR + gapR, animOuterR, renderAlpha, compact = true)
            } else {
                drawSubOptionBand(canvas, 0, subOptions.size, animInnerR, animOuterR, renderAlpha, compact = false)
            }
            if (subNotifications.isNotEmpty()) {
                drawLiveNotificationsBanner(canvas, renderAlpha)
            } else {
                notifBannerRect.setEmpty()
            }
        } else {
            notifBannerRect.setEmpty()
            if (isDualRing) {
                val gapR = dp(3.5f)
                drawWedgeBand(canvas, 0, innerRingCount, animInnerR, (animMidR - gapR).coerceAtLeast(animInnerR + dp(20f)), alphaP, compact = true)
                drawWedgeBand(canvas, innerRingCount, outerRingCount, animMidR + gapR, animOuterR, alphaP, compact = true)
            } else {
                drawWedgeBand(canvas, 0, shortcutsList.size, animInnerR, animOuterR, alphaP, compact = false)
            }
        }

        // 6. Concentric Glowing Center Dial Hub
        val hubR = dp(31f)
        for (ring in 1..2) {
            val r = hubR + dp(7f * ring) * alphaP
            centerRingPaint.strokeWidth = dp(1.2f)
            centerRingPaint.color = withAlpha(accentArgb, ((95 - ring * 28) * alphaP).roundToInt().coerceAtLeast(0))
            canvas.drawCircle(cx, cy, r, centerRingPaint)
        }

        val hubOuterAlpha = ((68f + op * 180f) * alphaP).roundToInt().coerceIn(0, 248)
        centerFillPaint.shader = RadialGradient(
            cx,
            cy,
            hubR,
            intArrayOf(
                withAlpha(accentArgb, ((40f + op * 42f) * alphaP).roundToInt().coerceIn(0, 125)),
                withAlpha(cardArgb, hubOuterAlpha)
            ),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, hubR, centerFillPaint)
        centerFillPaint.shader = null

        centerRingPaint.strokeWidth = dp(2.2f)
        centerRingPaint.color = withAlpha(accentArgb, (238 * alphaP).roundToInt())
        canvas.drawCircle(cx, cy, hubR, centerRingPaint)

        // Hold-to-pop-out sweeping accent ring around the hub
        if (holdProgress > 0.01f && !isSubDialOpen) {
            holdArcPaint.strokeWidth = dp(3.5f)
            holdArcPaint.color = withAlpha(accentArgb, (255 * alphaP).roundToInt())
            val hr = hubR + dp(4.5f)
            canvas.drawArc(RectF(cx - hr, cy - hr, cx + hr, cy + hr), -90f, holdProgress * 360f, false, holdArcPaint)
        }

        centerRingPaint.strokeWidth = dp(1f)
        centerRingPaint.color = withAlpha(textArgb, (105 * alphaP).roundToInt())
        canvas.drawCircle(cx, cy, hubR - dp(5f), centerRingPaint)

        if (isSubDialOpen) {
            val hoveredSub = subOptions.getOrNull(subHoveredIndex)
            if (hoveredSub != null) {
                centerSubPaint.textSize = dp(8.2f)
                centerSubPaint.color = withAlpha(accentArgb, (250 * alphaP).roundToInt())
                val textOffsetY = (centerSubPaint.descent() + centerSubPaint.ascent()) * 0.5f
                canvas.drawText(hoveredSub.label.uppercase().take(8), cx, cy - textOffsetY, centerSubPaint)
            } else if (subAppIcon != null) {
                val half = dp(13f).roundToInt()
                subAppIcon?.setBounds(
                    (cx - half).roundToInt(),
                    (cy - half - dp(3f)).roundToInt(),
                    (cx + half).roundToInt(),
                    (cy + half - dp(3f)).roundToInt()
                )
                subAppIcon?.alpha = (255 * alphaP).roundToInt()
                subAppIcon?.draw(canvas)
                centerSubPaint.textSize = dp(6.8f)
                centerSubPaint.color = withAlpha(subTextArgb, (220 * alphaP).roundToInt())
                canvas.drawText(if (subDialStandalone) "✕" else "‹ BACK", cx, cy + dp(19f), centerSubPaint)
            } else {
                centerSubPaint.textSize = dp(9.5f)
                centerSubPaint.color = withAlpha(textArgb, (245 * alphaP).roundToInt())
                val textOffsetY = (centerSubPaint.descent() + centerSubPaint.ascent()) * 0.5f
                canvas.drawText(if (subDialStandalone) "✕" else "‹ BACK", cx, cy - textOffsetY, centerSubPaint)
            }
        } else {
            val hoveredItem = shortcutsList.getOrNull(hoveredIndex)
            centerSubPaint.textSize = dp(if (hoveredItem != null) 8.3f else 10f)
            centerSubPaint.color = withAlpha(if (hoveredItem != null) accentArgb else textArgb, (250 * alphaP).roundToInt())
            val centerLabel = when {
                holdProgress > 0.1f -> "HOLD…"
                hoveredItem != null -> hoveredItem.label.uppercase().take(8)
                isLatchedForTap -> "✕"
                else -> "◎"
            }
            val textOffsetY = (centerSubPaint.descent() + centerSubPaint.ascent()) * 0.5f
            canvas.drawText(centerLabel, cx, cy - textOffsetY, centerSubPaint)
        }

        if (needsNextFrame) {
            postInvalidateOnAnimation()
        }
    }

    /**
     * Draws a clean, theme-matched frosted Live Notifications pill positioned clear of the dial arc.
     */
    private fun drawLiveNotificationsBanner(canvas: Canvas, alphaP: Float) {
        val visibleNotifs = subNotifications.take(3)
        if (visibleNotifs.isEmpty()) return

        val op = clampedOpacity
        val marginX = dp(20f)
        val cardW = (width - marginX * 2f).coerceIn(dp(220f), dp(360f))
        val left = (width - cardW) * 0.5f
        val rowH = dp(38f)
        val cardH = dp(40f) + visibleNotifs.size * rowH + dp(10f)

        // Position strictly outside the radial arc so it NEVER collides with wedges!
        val arcTopEdge = cy - outerR - dp(44f)
        val arcBottomEdge = cy + outerR + dp(44f)
        val top = if (isLowerHalf) {
            if (arcTopEdge - cardH >= dp(58f)) {
                arcTopEdge - cardH
            } else {
                dp(60f)
            }
        } else {
            if (arcBottomEdge + cardH <= height - dp(44f)) {
                arcBottomEdge
            } else {
                (height - cardH - dp(44f)).coerceAtLeast(dp(60f))
            }
        }

        notifBannerRect.set(left, top, left + cardW, top + cardH)
        val corner = dp(20f)
        val fillAlpha = ((82f + op * 162f) * alphaP).roundToInt().coerceIn(0, 246)

        notifCardFillPaint.color = withAlpha(cardArgb, fillAlpha)
        notifCardStrokePaint.strokeWidth = dp(1.15f)
        notifCardStrokePaint.color = withAlpha(accentArgb, (135 * alphaP).roundToInt())
        canvas.drawRoundRect(notifBannerRect, corner, corner, notifCardFillPaint)
        canvas.drawRoundRect(notifBannerRect, corner, corner, notifCardStrokePaint)

        // Header line
        notifHeaderPaint.textSize = dp(10f)
        notifHeaderPaint.letterSpacing = 0.12f
        notifHeaderPaint.color = withAlpha(accentArgb, (240 * alphaP).roundToInt())
        val hdrText = "${subAppLabel.uppercase().take(14)} · ${subNotifications.size} ${if (subNotifications.size == 1) "NOTIFICATION" else "NOTIFICATIONS"} · TAP TO OPEN"
        val maxTextW = cardW - dp(32f)
        val ellipsizedHdr = TextUtils.ellipsize(hdrText, notifHeaderPaint, maxTextW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(ellipsizedHdr, left + dp(16f), top + dp(24f), notifHeaderPaint)

        // Notification rows
        var rowY = top + dp(44f)
        notifTitlePaint.textSize = dp(12.2f)
        notifTitlePaint.color = withAlpha(textArgb, (250 * alphaP).roundToInt())
        notifBodyPaint.textSize = dp(11.2f)
        notifBodyPaint.color = withAlpha(subTextArgb, (225 * alphaP).roundToInt())

        visibleNotifs.forEach { n ->
            val title = n.title.ifBlank { subAppLabel }
            val body = n.text
            val tStr = TextUtils.ellipsize(title, notifTitlePaint, maxTextW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(tStr, left + dp(16f), rowY, notifTitlePaint)
            if (body.isNotBlank()) {
                val bStr = TextUtils.ellipsize(body, notifBodyPaint, maxTextW, TextUtils.TruncateAt.END).toString()
                canvas.drawText(bStr, left + dp(16f), rowY + dp(15f), notifBodyPaint)
            }
            rowY += rowH
        }
    }

    private fun drawSubOptionBand(
        canvas: Canvas,
        startIdx: Int,
        count: Int,
        r0: Float,
        r1: Float,
        alphaP: Float,
        compact: Boolean
    ) {
        if (count <= 0) return
        val op = clampedOpacity
        val perSweep = sweepAngleDeg / count
        val gapDeg = if (sweepAngleDeg >= 0f) 1.8f else -1.8f

        for (i in 0 until count) {
            val globalIdx = startIdx + i
            val opt = subOptions.getOrNull(globalIdx) ?: continue
            val hFrac = if (globalIdx < subHoverWeights.size) subHoverWeights[globalIdx] else 0f
            val wStart = startAngleDeg + perSweep * i + gapDeg * 0.5f
            val wSweep = perSweep - gapDeg
            val popOut = dp(7.5f) * hFrac
            val wInner = r0 + popOut * 0.35f
            val wOuter = r1 + popOut

            val wedgePath = buildAnnularWedgePath(cx, cy, wInner, wOuter, wStart, wSweep)
            val midDeg = wStart + wSweep * 0.5f
            val midRad = Math.toRadians(midDeg.toDouble())
            val midRadR = (wInner + wOuter) * 0.5f
            val wx = cx + (midRadR * cos(midRad)).toFloat()
            val wy = cy + (midRadR * sin(midRad)).toFloat()

            val baseFillA = ((52f + op * 190f) * alphaP).roundToInt().coerceIn(0, 242)
            if (hFrac > 0.02f) {
                wedgeFillPaint.shader = RadialGradient(
                    wx,
                    wy,
                    dp(58f),
                    intArrayOf(
                        withAlpha(accentArgb, ((42f + 102f * hFrac) * alphaP).roundToInt().coerceIn(0, 185)),
                        withAlpha(cardArgb, ((baseFillA + (242 - baseFillA) * 0.5f * hFrac)).roundToInt().coerceIn(0, 244))
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
                wedgeStrokePaint.strokeWidth = dp(1.15f + 1.15f * hFrac)
                wedgeStrokePaint.color = withAlpha(accentArgb, ((110f + 140f * hFrac) * alphaP).roundToInt().coerceIn(0, 250))
            } else {
                wedgeFillPaint.shader = null
                wedgeFillPaint.color = withAlpha(cardArgb, baseFillA)
                wedgeStrokePaint.strokeWidth = dp(1.1f)
                wedgeStrokePaint.color = withAlpha(accentArgb, ((70f + op * 42f) * alphaP).roundToInt().coerceIn(0, 145))
            }

            canvas.drawPath(wedgePath, wedgeFillPaint)
            canvas.drawPath(wedgePath, wedgeStrokePaint)

            val iconSize = dp(if (compact) 18f else 22f)
            val iconCenterY = wy - dp(if (compact) 5.5f else 7f)
            val tint = if (hFrac > 0.45f) accentArgb else textArgb

            if (opt.icon != null) {
                val half = (iconSize * (0.54f + 0.08f * hFrac)).roundToInt()
                opt.icon.setBounds(
                    (wx - half).roundToInt(),
                    (iconCenterY - half).roundToInt(),
                    (wx + half).roundToInt(),
                    (iconCenterY + half).roundToInt()
                )
                opt.icon.alpha = (255 * alphaP).roundToInt()
                opt.icon.draw(canvas)
            } else {
                drawSubGlyph(
                    canvas = canvas,
                    glyphKey = opt.glyphKey,
                    x = wx,
                    y = iconCenterY,
                    radius = iconSize * (0.45f + 0.06f * hFrac),
                    color = withAlpha(tint, (255 * alphaP).roundToInt())
                )
            }

            // Optional notification count badge dot on the Alerts wedge
            if (opt.badgeCount > 0) {
                val bx = wx + iconSize * 0.48f
                val by = iconCenterY - iconSize * 0.36f
                val br = dp(7.5f)
                badgeFillPaint.color = withAlpha(accentArgb, (250 * alphaP).roundToInt())
                canvas.drawCircle(bx, by, br, badgeFillPaint)
                badgeTextPaint.textSize = dp(8.2f)
                badgeTextPaint.color = withAlpha(onAccentArgb, (255 * alphaP).roundToInt())
                val dyT = (badgeTextPaint.descent() + badgeTextPaint.ascent()) * 0.5f
                canvas.drawText(opt.badgeCount.coerceAtMost(99).toString(), bx, by - dyT, badgeTextPaint)
            }

            labelPaint.textSize = dp(if (compact) 7.8f else 9.0f)
            labelPaint.color = withAlpha(if (hFrac > 0.45f) accentArgb else textArgb, (245 * alphaP).roundToInt())
            val maxChars = if (compact) 8 else 10
            val shortLabel = opt.label.uppercase().let { if (it.length > maxChars) it.take(maxChars - 1) + "…" else it }
            canvas.drawText(shortLabel, wx, wy + dp(if (compact) 12.5f else 15f), labelPaint)
        }
    }

    private fun drawWedgeBand(
        canvas: Canvas,
        startIdx: Int,
        count: Int,
        r0: Float,
        r1: Float,
        alphaP: Float,
        compact: Boolean
    ) {
        if (count <= 0) return
        val op = clampedOpacity
        val perSweep = sweepAngleDeg / count
        val gapDeg = if (sweepAngleDeg >= 0f) 1.8f else -1.8f

        for (i in 0 until count) {
            val globalIdx = startIdx + i
            val item = shortcutsList.getOrNull(globalIdx) ?: continue
            val hFrac = if (globalIdx < hoverWeights.size) hoverWeights[globalIdx] else if (globalIdx == hoveredIndex) 1f else 0f
            val isHoldTarget = globalIdx == holdTargetIdx && holdProgress > 0.01f
            val wStart = startAngleDeg + perSweep * i + gapDeg * 0.5f
            val wSweep = perSweep - gapDeg
            val popOut = dp(7.5f) * hFrac + (if (isHoldTarget) dp(4f) * holdProgress else 0f)
            val wInner = r0 + popOut * 0.35f
            val wOuter = r1 + popOut

            val wedgePath = buildAnnularWedgePath(cx, cy, wInner, wOuter, wStart, wSweep)

            val midDeg = wStart + wSweep * 0.5f
            val midRad = Math.toRadians(midDeg.toDouble())
            val midRadR = (wInner + wOuter) * 0.5f
            val wx = cx + (midRadR * cos(midRad)).toFloat()
            val wy = cy + (midRadR * sin(midRad)).toFloat()

            val baseFillA = ((38f + op * 200f) * alphaP).roundToInt().coerceIn(0, 240)
            if (hFrac > 0.02f || isHoldTarget) {
                val glowFactor = hFrac.coerceAtLeast(if (isHoldTarget) holdProgress else 0f)
                wedgeFillPaint.shader = RadialGradient(
                    wx,
                    wy,
                    dp(58f),
                    intArrayOf(
                        withAlpha(accentArgb, ((38f + 98f * glowFactor) * alphaP).roundToInt().coerceIn(0, 180)),
                        withAlpha(cardArgb, ((baseFillA + (240 - baseFillA) * 0.48f * glowFactor)).roundToInt().coerceIn(0, 242))
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
                wedgeStrokePaint.strokeWidth = dp(1.1f + 1.15f * glowFactor)
                wedgeStrokePaint.color = withAlpha(
                    accentArgb,
                    ((95f + 150f * glowFactor) * alphaP).roundToInt().coerceIn(0, 250)
                )
            } else {
                wedgeFillPaint.shader = null
                wedgeFillPaint.color = withAlpha(cardArgb, baseFillA)
                wedgeStrokePaint.strokeWidth = dp(1.05f)
                wedgeStrokePaint.color = withAlpha(textArgb, ((64f + op * 32f) * alphaP).roundToInt().coerceIn(0, 120))
            }

            canvas.drawPath(wedgePath, wedgeFillPaint)
            canvas.drawPath(wedgePath, wedgeStrokePaint)

            val iconSize = dp(if (compact) 18f else 22f)
            val iconCenterY = wy - dp(if (compact) 5.5f else 7f)
            val tint = if (hFrac > 0.45f || isHoldTarget) accentArgb else textArgb

            val appDrawable = if (item.kind == DialShortcutKind.APP) appIconMap[item.target] else null
            if (appDrawable != null) {
                val half = (iconSize * (0.54f + 0.08f * hFrac)).roundToInt()
                appDrawable.setBounds(
                    (wx - half).roundToInt(),
                    (iconCenterY - half).roundToInt(),
                    (wx + half).roundToInt(),
                    (iconCenterY + half).roundToInt()
                )
                appDrawable.alpha = (255 * alphaP).roundToInt()
                appDrawable.draw(canvas)
            } else {
                drawShortcutGlyph(
                    canvas = canvas,
                    item = item,
                    x = wx,
                    y = iconCenterY,
                    radius = iconSize * (0.45f + 0.06f * hFrac),
                    color = withAlpha(tint, (255 * alphaP).roundToInt())
                )
            }

            labelPaint.textSize = dp(if (compact) 7.8f else 9.2f)
            labelPaint.color = withAlpha(if (hFrac > 0.45f || isHoldTarget) accentArgb else textArgb, (245 * alphaP).roundToInt())
            val maxChars = if (compact) 7 else 9
            val shortLabel = item.label.uppercase().let { if (it.length > maxChars) it.take(maxChars - 1) + "…" else it }
            canvas.drawText(shortLabel, wx, wy + dp(if (compact) 12.5f else 15f), labelPaint)
        }
    }

    private fun drawSubGlyph(
        canvas: Canvas,
        glyphKey: String,
        x: Float,
        y: Float,
        radius: Float,
        color: Int
    ) {
        glyphPaint.color = color
        glyphPaint.strokeWidth = dp(1.8f)
        glyphFillPaint.color = color

        when (glyphKey.uppercase()) {
            "BUBBLE" -> {
                canvas.drawCircle(x, y, radius * 0.78f, glyphPaint)
                canvas.drawCircle(x - radius * 0.25f, y - radius * 0.25f, radius * 0.16f, glyphFillPaint)
                canvas.drawCircle(x + radius * 0.62f, y - radius * 0.62f, radius * 0.20f, glyphFillPaint)
            }
            "POPUP" -> {
                canvas.drawRoundRect(x - radius * 0.85f, y - radius * 0.75f, x + radius * 0.85f, y + radius * 0.75f, dp(3f), dp(3f), glyphPaint)
                canvas.drawRoundRect(x - radius * 0.15f, y - radius * 0.15f, x + radius * 0.62f, y + radius * 0.52f, dp(2f), dp(2f), glyphFillPaint)
            }
            "NOTIF" -> {
                val rect = RectF(x - radius * 0.62f, y - radius * 0.78f, x + radius * 0.62f, y + radius * 0.52f)
                canvas.drawArc(rect, 180f, 180f, false, glyphPaint)
                canvas.drawLine(x - radius * 0.62f, y - radius * 0.13f, x - radius * 0.78f, y + radius * 0.48f, glyphPaint)
                canvas.drawLine(x + radius * 0.62f, y - radius * 0.13f, x + radius * 0.78f, y + radius * 0.48f, glyphPaint)
                canvas.drawLine(x - radius * 0.85f, y + radius * 0.48f, x + radius * 0.85f, y + radius * 0.48f, glyphPaint)
                canvas.drawCircle(x, y + radius * 0.76f, radius * 0.15f, glyphFillPaint)
            }
            "DISMISS_NOTIF" -> {
                val rect = RectF(x - radius * 0.56f, y - radius * 0.72f, x + radius * 0.56f, y + radius * 0.45f)
                canvas.drawArc(rect, 180f, 180f, false, glyphPaint)
                canvas.drawLine(x - radius * 0.76f, y + radius * 0.45f, x + radius * 0.76f, y + radius * 0.45f, glyphPaint)
                canvas.drawLine(x - radius * 0.78f, y - radius * 0.78f, x + radius * 0.78f, y + radius * 0.78f, glyphPaint)
            }
            "OPEN" -> {
                canvas.drawRoundRect(x - radius * 0.75f, y - radius * 0.45f, x + radius * 0.45f, y + radius * 0.75f, dp(3f), dp(3f), glyphPaint)
                canvas.drawLine(x - radius * 0.05f, y + radius * 0.05f, x + radius * 0.82f, y - radius * 0.82f, glyphPaint)
                canvas.drawLine(x + radius * 0.25f, y - radius * 0.82f, x + radius * 0.82f, y - radius * 0.82f, glyphPaint)
                canvas.drawLine(x + radius * 0.82f, y - radius * 0.82f, x + radius * 0.82f, y - radius * 0.25f, glyphPaint)
            }
            "REMOVE_BUBBLE" -> {
                canvas.drawCircle(x, y, radius * 0.78f, glyphPaint)
                canvas.drawLine(x - radius * 0.38f, y - radius * 0.38f, x + radius * 0.38f, y + radius * 0.38f, glyphPaint)
                canvas.drawLine(x + radius * 0.38f, y - radius * 0.38f, x - radius * 0.38f, y + radius * 0.38f, glyphPaint)
            }
            else -> {
                // App shortcut lightning bolt
                val p = Path().apply {
                    moveTo(x + radius * 0.14f, y - radius * 0.90f)
                    lineTo(x - radius * 0.52f, y + radius * 0.08f)
                    lineTo(x + radius * 0.04f, y + radius * 0.08f)
                    lineTo(x - radius * 0.14f, y + radius * 0.90f)
                    lineTo(x + radius * 0.52f, y - radius * 0.10f)
                    lineTo(x - radius * 0.02f, y - radius * 0.10f)
                    close()
                }
                canvas.drawPath(p, glyphPaint)
            }
        }
    }

    private fun buildAnnularWedgePath(
        cx: Float,
        cy: Float,
        rInner: Float,
        rOuter: Float,
        startDeg: Float,
        sweepDeg: Float
    ): Path {
        val path = Path()
        val outerRect = RectF(cx - rOuter, cy - rOuter, cx + rOuter, cy + rOuter)
        val innerRect = RectF(cx - rInner, cy - rInner, cx + rInner, cy + rInner)

        val startRad = Math.toRadians(startDeg.toDouble())
        val endRad = Math.toRadians((startDeg + sweepDeg).toDouble())

        path.moveTo(cx + (rOuter * cos(startRad)).toFloat(), cy + (rOuter * sin(startRad)).toFloat())
        path.arcTo(outerRect, startDeg, sweepDeg, false)
        path.lineTo(cx + (rInner * cos(endRad)).toFloat(), cy + (rInner * sin(endRad)).toFloat())
        path.arcTo(innerRect, startDeg + sweepDeg, -sweepDeg, false)
        path.close()
        return path
    }

    private fun drawShortcutGlyph(
        canvas: Canvas,
        item: DialShortcutItem,
        x: Float,
        y: Float,
        radius: Float,
        color: Int
    ) {
        glyphPaint.color = color
        glyphPaint.strokeWidth = dp(1.8f)
        glyphFillPaint.color = color

        when (item.target.uppercase()) {
            "HOME" -> {
                val p = Path().apply {
                    moveTo(x - radius, y + radius * 0.1f)
                    lineTo(x, y - radius * 0.9f)
                    lineTo(x + radius, y + radius * 0.1f)
                }
                canvas.drawPath(p, glyphPaint)
                canvas.drawRoundRect(
                    x - radius * 0.65f,
                    y + radius * 0.05f,
                    x + radius * 0.65f,
                    y + radius * 0.9f,
                    dp(2f),
                    dp(2f),
                    glyphPaint
                )
            }
            "WIDGETS" -> {
                val g = radius * 0.2f
                val s = radius * 0.72f
                canvas.drawRoundRect(x - s - g * 0.5f, y - s - g * 0.5f, x - g * 0.5f, y - g * 0.5f, dp(2f), dp(2f), glyphPaint)
                canvas.drawRoundRect(x + g * 0.5f, y - s - g * 0.5f, x + s + g * 0.5f, y - g * 0.5f, dp(2f), dp(2f), glyphPaint)
                canvas.drawRoundRect(x - s - g * 0.5f, y + g * 0.5f, x - g * 0.5f, y + s + g * 0.5f, dp(2f), dp(2f), glyphPaint)
                canvas.drawRoundRect(x + g * 0.5f, y + g * 0.5f, x + s + g * 0.5f, y + s + g * 0.5f, dp(2f), dp(2f), glyphPaint)
            }
            "NOTES" -> {
                canvas.drawRoundRect(x - radius * 0.72f, y - radius * 0.85f, x + radius * 0.72f, y + radius * 0.85f, dp(3f), dp(3f), glyphPaint)
                canvas.drawLine(x - radius * 0.35f, y - radius * 0.3f, x + radius * 0.35f, y - radius * 0.3f, glyphPaint)
                canvas.drawLine(x - radius * 0.35f, y + radius * 0.08f, x + radius * 0.35f, y + radius * 0.08f, glyphPaint)
                canvas.drawLine(x - radius * 0.35f, y + radius * 0.44f, x + radius * 0.1f, y + radius * 0.44f, glyphPaint)
            }
            "HIDDEN" -> {
                val arch = RectF(x - radius * 0.45f, y - radius * 0.88f, x + radius * 0.45f, y - radius * 0.02f)
                canvas.drawArc(arch, 180f, 180f, false, glyphPaint)
                canvas.drawRoundRect(x - radius * 0.7f, y - radius * 0.15f, x + radius * 0.7f, y + radius * 0.82f, dp(3f), dp(3f), glyphPaint)
                canvas.drawCircle(x, y + radius * 0.32f, radius * 0.14f, glyphFillPaint)
            }
            "RECENTS" -> {
                canvas.drawRoundRect(x - radius * 0.82f, y - radius * 0.52f, x + radius * 0.32f, y + radius * 0.78f, dp(3f), dp(3f), glyphPaint)
                canvas.drawRoundRect(x - radius * 0.32f, y - radius * 0.82f, x + radius * 0.82f, y + radius * 0.48f, dp(3f), dp(3f), glyphPaint)
            }
            "GEMINI" -> {
                val p = Path().apply {
                    moveTo(x, y - radius * 0.96f)
                    quadTo(x, y, x + radius * 0.96f, y)
                    quadTo(x, y, x, y + radius * 0.96f)
                    quadTo(x, y, x - radius * 0.96f, y)
                    quadTo(x, y, x, y - radius * 0.96f)
                    close()
                }
                canvas.drawPath(p, glyphFillPaint)
            }
            "LENS" -> {
                val s = radius * 0.82f
                val corner = radius * 0.36f
                canvas.drawLine(x - s, y - s + corner, x - s, y - s, glyphPaint)
                canvas.drawLine(x - s, y - s, x - s + corner, y - s, glyphPaint)
                canvas.drawLine(x + s - corner, y - s, x + s, y - s, glyphPaint)
                canvas.drawLine(x + s, y - s, x + s, y - s + corner, glyphPaint)
                canvas.drawLine(x - s, y + s - corner, x - s, y + s, glyphPaint)
                canvas.drawLine(x - s, y + s, x - s + corner, y + s, glyphPaint)
                canvas.drawCircle(x + s * 0.65f, y + s * 0.65f, radius * 0.16f, glyphFillPaint)
                canvas.drawCircle(x, y, radius * 0.34f, glyphPaint)
            }
            "SEARCH" -> {
                canvas.drawCircle(x - radius * 0.15f, y - radius * 0.15f, radius * 0.58f, glyphPaint)
                canvas.drawLine(x + radius * 0.28f, y + radius * 0.28f, x + radius * 0.85f, y + radius * 0.85f, glyphPaint)
            }
            "THEMES" -> {
                val p = Path().apply {
                    moveTo(x, y - radius)
                    quadTo(x, y, x + radius, y)
                    quadTo(x, y, x, y + radius)
                    quadTo(x, y, x - radius, y)
                    quadTo(x, y, x, y - radius)
                    close()
                }
                canvas.drawPath(p, glyphPaint)
            }
            "SETTINGS", "CONTROLS" -> {
                canvas.drawLine(x - radius * 0.85f, y - radius * 0.38f, x + radius * 0.85f, y - radius * 0.38f, glyphPaint)
                canvas.drawCircle(x - radius * 0.25f, y - radius * 0.38f, radius * 0.22f, glyphFillPaint)
                canvas.drawLine(x - radius * 0.85f, y + radius * 0.38f, x + radius * 0.85f, y + radius * 0.38f, glyphPaint)
                canvas.drawCircle(x + radius * 0.30f, y + radius * 0.38f, radius * 0.22f, glyphFillPaint)
            }
            "CAMERA" -> {
                canvas.drawRoundRect(x - radius * 0.9f, y - radius * 0.55f, x + radius * 0.9f, y + radius * 0.68f, dp(3f), dp(3f), glyphPaint)
                canvas.drawCircle(x, y + radius * 0.08f, radius * 0.34f, glyphPaint)
                canvas.drawLine(x - radius * 0.35f, y - radius * 0.78f, x + radius * 0.35f, y - radius * 0.78f, glyphPaint)
            }
            "PLAY_PAUSE", "MUSIC" -> {
                canvas.drawCircle(x - radius * 0.35f, y + radius * 0.45f, radius * 0.26f, glyphFillPaint)
                canvas.drawLine(x - radius * 0.12f, y + radius * 0.42f, x - radius * 0.12f, y - radius * 0.75f, glyphPaint)
                canvas.drawLine(x - radius * 0.12f, y - radius * 0.75f, x + radius * 0.65f, y - radius * 0.5f, glyphPaint)
                canvas.drawLine(x + radius * 0.65f, y - radius * 0.5f, x + radius * 0.65f, y + radius * 0.15f, glyphPaint)
                canvas.drawCircle(x + radius * 0.42f, y + radius * 0.22f, radius * 0.22f, glyphFillPaint)
            }
            "TORCH" -> {
                val p = Path().apply {
                    moveTo(x + radius * 0.12f, y - radius * 0.92f)
                    lineTo(x - radius * 0.52f, y + radius * 0.08f)
                    lineTo(x + radius * 0.04f, y + radius * 0.08f)
                    lineTo(x - radius * 0.14f, y + radius * 0.92f)
                    lineTo(x + radius * 0.54f, y - radius * 0.12f)
                    lineTo(x - radius * 0.02f, y - radius * 0.12f)
                    close()
                }
                canvas.drawPath(p, glyphPaint)
            }
            "NOTIFICATIONS" -> {
                val rect = RectF(x - radius * 0.62f, y - radius * 0.78f, x + radius * 0.62f, y + radius * 0.52f)
                canvas.drawArc(rect, 180f, 180f, false, glyphPaint)
                canvas.drawLine(x - radius * 0.62f, y - radius * 0.13f, x - radius * 0.78f, y + radius * 0.48f, glyphPaint)
                canvas.drawLine(x + radius * 0.62f, y - radius * 0.13f, x + radius * 0.78f, y + radius * 0.48f, glyphPaint)
                canvas.drawLine(x - radius * 0.85f, y + radius * 0.48f, x + radius * 0.85f, y + radius * 0.48f, glyphPaint)
                canvas.drawCircle(x, y + radius * 0.76f, radius * 0.15f, glyphFillPaint)
            }
            "MUTE" -> {
                val p = Path().apply {
                    moveTo(x - radius * 0.75f, y - radius * 0.25f)
                    lineTo(x - radius * 0.35f, y - radius * 0.25f)
                    lineTo(x + radius * 0.15f, y - radius * 0.68f)
                    lineTo(x + radius * 0.15f, y + radius * 0.68f)
                    lineTo(x - radius * 0.35f, y + radius * 0.25f)
                    lineTo(x - radius * 0.75f, y + radius * 0.25f)
                    close()
                }
                canvas.drawPath(p, glyphPaint)
                canvas.drawLine(x + radius * 0.42f, y - radius * 0.3f, x + radius * 0.85f, y + radius * 0.3f, glyphPaint)
                canvas.drawLine(x + radius * 0.85f, y - radius * 0.3f, x + radius * 0.42f, y + radius * 0.3f, glyphPaint)
            }
            "ROTATE" -> {
                val rect = RectF(x - radius * 0.72f, y - radius * 0.72f, x + radius * 0.72f, y + radius * 0.72f)
                canvas.drawArc(rect, -40f, 270f, false, glyphPaint)
                canvas.drawLine(x + radius * 0.4f, y - radius * 0.72f, x + radius * 0.72f, y - radius * 0.32f, glyphPaint)
            }
            else -> {
                canvas.drawCircle(x, y, radius * 0.62f, glyphPaint)
                canvas.drawCircle(x, y, radius * 0.2f, glyphFillPaint)
            }
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }
}
