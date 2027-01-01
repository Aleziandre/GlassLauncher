package com.glasslauncher.app.service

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
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import androidx.compose.ui.graphics.toArgb
import com.glasslauncher.app.data.DialShortcutItem
import com.glasslauncher.app.data.DialShortcutKind
import com.glasslauncher.app.ui.theme.GlassPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Theme-matched 90°–108° Quarter-Arc Radial Preset Dial overlay:
 * - Automatically orients into the open screen quadrant (e.g., North-to-West when anchored bottom-right).
 * - Supports BOTH Press-Hold-and-Slide release AND Press-Hold-Release-then-Tap activation!
 * - Aligns live with the active GlassLauncher theme palette & frost opacity.
 */
@SuppressLint("ViewConstructor")
class RadialDialOverlayView(
    context: Context,
    private val rawAnchorX: Float,
    private val rawAnchorY: Float,
    private val shortcuts: List<DialShortcutItem>,
    private val appIcons: Map<String, Drawable>,
    private val palette: GlassPalette,
    private val frostOpacity: Float,
    private val animationSpeed: Float = 1.0f,
    private val reducedMotion: Boolean = false,
    private val onActivate: (DialShortcutItem) -> Unit,
    private val onDismiss: () -> Unit
) : View(context) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density

    private var openProgress: Float = 0f
    private var hoveredIndex: Int = -1
    var isLatchedForTap: Boolean = false
        private set

    // Computed layout geometry (in local view coordinates!)
    private var cx: Float = rawAnchorX
    private var cy: Float = rawAnchorY
    private var innerR: Float = dp(92f)
    private var outerR: Float = dp(174f)
    private var startAngleDeg: Float = 274f
    private var sweepAngleDeg: Float = -106f

    // Reusable Paints
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trayFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trayStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val spokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val wedgeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val wedgeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val centerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val centerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val glyphFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val arcTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val centerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    private val accentArgb = palette.accent.toArgb()
    private val onAccentArgb = palette.onAccent.toArgb()
    private val cardArgb = palette.dialogBaseTint.toArgb()
    private val textArgb = palette.primaryTextOnCard.toArgb()
    private val subTextArgb = palette.secondaryTextOnCard.toArgb()
    private val scrimArgb = palette.scrimColor.toArgb()

    private val openAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = if (reducedMotion) 80L else (250f / animationSpeed.coerceIn(0.45f, 2.2f)).toLong().coerceIn(90L, 620L)
        interpolator = OvershootInterpolator(1.06f)
        addUpdateListener { anim ->
            openProgress = (anim.animatedValue as Float).coerceAtLeast(0f)
            invalidate()
        }
    }

    init {
        isClickable = true
        isFocusable = true
        wedgeFillPaint.pathEffect = CornerPathEffect(dp(11f))
        wedgeStrokePaint.pathEffect = CornerPathEffect(dp(11f))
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
        // Convert screen coordinates to exact local view coordinates so status bar / cutout insets NEVER shift the hub!
        val selfLoc = IntArray(2)
        getLocationOnScreen(selfLoc)
        val localAnchorX = rawAnchorX - selfLoc[0]
        val localAnchorY = rawAnchorY - selfLoc[1]

        val marginX = dp(32f)
        val marginTop = dp(48f)
        val marginBottom = dp(48f)
        cx = localAnchorX.coerceIn(marginX, (w - marginX).coerceAtLeast(marginX))
        cy = localAnchorY.coerceIn(marginTop, (h - marginBottom).coerceAtLeast(marginTop))

        val isRight = cx >= w * 0.5f
        val isLower = cy >= h * 0.48f

        val horizSpace = if (isRight) cx - dp(22f) else (w - cx) - dp(22f)
        val vertSpace = if (isLower) cy - dp(48f) else (h - cy) - dp(48f)
        val maxFitR = min(horizSpace, vertSpace).coerceIn(dp(146f), dp(212f))

        outerR = maxFitR
        innerR = (outerR * 0.53f).coerceAtLeast(dp(82f))

        val sweep = 104f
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

    /** Called continuously by FloatingBubbleService while user holds & slides from the bubble. */
    fun updateSlidePointer(rawX: Float, rawY: Float): Int {
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        val localX = rawX - loc[0]
        val localY = rawY - loc[1]
        return updateLocalPointer(localX, localY)
    }

    /** Transitions from hold-drag into latched tap mode if user released on the center dial. */
    fun latchForTapMode() {
        isLatchedForTap = true
        hoveredIndex = -1
        invalidate()
    }

    fun getHoveredShortcut(): DialShortcutItem? {
        return shortcuts.getOrNull(hoveredIndex)
    }

    private fun updateLocalPointer(x: Float, y: Float): Int {
        if (shortcuts.isEmpty()) return -1
        val dx = x - cx
        val dy = y - cy
        val dist = hypot(dx, dy)

        // Dead zone over center dial lets user release to latch for tap mode or cancel
        if (dist < dp(46f)) {
            if (hoveredIndex != -1) {
                hoveredIndex = -1
                invalidate()
            }
            return -1
        }

        // Convert pointer vector into degrees [0, 360)
        val rawDeg = ((Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()) + 360f) % 360f

        // Signed angular offset from startAngleDeg in the direction of sweepAngleDeg
        val rel = signedDeltaInSweepDirection(rawDeg, startAngleDeg, sweepAngleDeg)
        val absSweep = abs(sweepAngleDeg)
        val tolerance = 14f

        val nextIdx = if (rel >= -tolerance && rel <= absSweep + tolerance && dist <= outerR + dp(72f)) {
            val clamped = rel.coerceIn(0f, absSweep - 0.001f)
            ((clamped / absSweep) * shortcuts.size).toInt().coerceIn(0, shortcuts.lastIndex)
        } else {
            -1
        }

        if (nextIdx != hoveredIndex) {
            hoveredIndex = nextIdx
            if (nextIdx != -1) {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
            invalidate()
        }
        return hoveredIndex
    }

    private fun signedDeltaInSweepDirection(angleDeg: Float, startDeg: Float, sweepDeg: Float): Float {
        var diff = (angleDeg - startDeg) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return if (sweepDeg >= 0f) diff else -diff
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isLatchedForTap) return true
        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                updateLocalPointer(event.x, event.y)
                return true
            }
            MotionEvent.ACTION_UP -> {
                val idx = updateLocalPointer(event.x, event.y)
                val item = shortcuts.getOrNull(idx)
                if (item != null) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    onActivate(item)
                } else {
                    onDismiss()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                onDismiss()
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

        // 1. Translucent theme-matched backdrop scrim
        val baseScrimAlpha = (Color.alpha(scrimArgb) * 0.78f * alphaP).roundToInt().coerceIn(0, 210)
        scrimPaint.color = withAlpha(scrimArgb, baseScrimAlpha)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)

        val animatedInnerR = innerR * (0.45f + 0.55f * p)
        val animatedOuterR = outerR * (0.45f + 0.55f * p)
        val count = shortcuts.size.coerceAtLeast(1)

        // 2. Curved Outer Precision Tick Ruler & "PRESET DIAL" caption
        val tickInner = animatedOuterR + dp(10f)
        val tickOuter = animatedOuterR + dp(15f)
        val tickSteps = 32
        tickPaint.strokeWidth = dp(1f)
        for (i in 0..tickSteps) {
            val frac = i.toFloat() / tickSteps
            val deg = startAngleDeg + sweepAngleDeg * frac
            val rad = Math.toRadians(deg.toDouble())
            val isMajor = i % 8 == 0
            val len = if (isMajor) dp(7f) else dp(4f)
            tickPaint.color = withAlpha(accentArgb, ((if (isMajor) 140 else 65) * alphaP).roundToInt())
            canvas.drawLine(
                cx + (tickInner * cos(rad)).toFloat(),
                cy + (tickInner * sin(rad)).toFloat(),
                cx + ((tickInner + len) * cos(rad)).toFloat(),
                cy + ((tickInner + len) * sin(rad)).toFloat(),
                tickPaint
            )
        }

        // Subtle curved arc label outside the tick scale
        val labelArcR = tickOuter + dp(13f)
        val arcLabelPath = Path()
        val labelRect = RectF(cx - labelArcR, cy - labelArcR, cx + labelArcR, cy + labelArcR)
        val textSweep = abs(sweepAngleDeg)
        val minAngle = min(startAngleDeg, startAngleDeg + sweepAngleDeg)
        // Draw left-to-right along the top/bottom curve so text is always upright!
        val midAngleNorm = ((startAngleDeg + sweepAngleDeg * 0.5f) % 360f + 360f) % 360f
        if (midAngleNorm in 180f..360f) {
            arcLabelPath.addArc(labelRect, minAngle, textSweep)
        } else {
            arcLabelPath.addArc(labelRect, minAngle + textSweep, -textSweep)
        }
        arcTitlePaint.textSize = dp(9.5f)
        arcTitlePaint.letterSpacing = 0.16f
        arcTitlePaint.color = withAlpha(textArgb, (185 * alphaP).roundToInt())
        val caption = if (isLatchedForTap) "TAP A SHORTCUT" else "PRESET DIAL · SLIDE OR TAP"
        canvas.drawTextOnPath(caption, arcLabelPath, 0f, 0f, arcTitlePaint)

        // 3. Outer Unified Curved Glass Tray behind all wedges
        val trayPadR = dp(6f)
        val trayPadAngle = if (sweepAngleDeg >= 0f) 2.5f else -2.5f
        val trayPath = buildAnnularWedgePath(
            cx = cx,
            cy = cy,
            rInner = (animatedInnerR - trayPadR).coerceAtLeast(dp(44f)),
            rOuter = animatedOuterR + trayPadR,
            startDeg = startAngleDeg - trayPadAngle,
            sweepDeg = sweepAngleDeg + trayPadAngle * 2f
        )
        val trayAlpha = ((130 + frostOpacity * 85f) * alphaP).roundToInt().coerceIn(0, 225)
        trayFillPaint.color = withAlpha(cardArgb, trayAlpha)
        trayStrokePaint.strokeWidth = dp(1.1f)
        trayStrokePaint.color = withAlpha(accentArgb, (72 * alphaP).roundToInt())
        canvas.drawPath(trayPath, trayFillPaint)
        canvas.drawPath(trayPath, trayStrokePaint)

        // 4. Subtle Dashed Radial Spokes from center dial to each wedge center
        spokePaint.strokeWidth = dp(1f)
        spokePaint.color = withAlpha(accentArgb, (68 * alphaP).roundToInt())
        val perWedgeSweep = sweepAngleDeg / count
        for (i in 0 until count) {
            val midDeg = startAngleDeg + perWedgeSweep * (i + 0.5f)
            val rad = Math.toRadians(midDeg.toDouble())
            val spokeStart = dp(36f)
            val spokeEnd = (animatedInnerR - dp(6f)).coerceAtLeast(spokeStart + 1f)
            canvas.drawLine(
                cx + (spokeStart * cos(rad)).toFloat(),
                cy + (spokeStart * sin(rad)).toFloat(),
                cx + (spokeEnd * cos(rad)).toFloat(),
                cy + (spokeEnd * sin(rad)).toFloat(),
                spokePaint
            )
        }

        // 5. Individual Curved Glass Wedges
        val gapDeg = if (sweepAngleDeg >= 0f) 1.8f else -1.8f
        for (i in 0 until count) {
            val item = shortcuts[i]
            val isHovered = i == hoveredIndex
            val wStart = startAngleDeg + perWedgeSweep * i + gapDeg * 0.5f
            val wSweep = perWedgeSweep - gapDeg
            val popOut = if (isHovered) dp(7f) else 0f
            val wInner = animatedInnerR + popOut * 0.4f
            val wOuter = animatedOuterR + popOut

            val wedgePath = buildAnnularWedgePath(cx, cy, wInner, wOuter, wStart, wSweep)

            if (isHovered) {
                val midDeg = wStart + wSweep * 0.5f
                val midRad = Math.toRadians(midDeg.toDouble())
                val midR = (wInner + wOuter) * 0.5f
                val gx = cx + (midR * cos(midRad)).toFloat()
                val gy = cy + (midR * sin(midRad)).toFloat()
                wedgeFillPaint.shader = RadialGradient(
                    gx,
                    gy,
                    dp(58f),
                    intArrayOf(
                        withAlpha(accentArgb, (115 * alphaP).roundToInt()),
                        withAlpha(cardArgb, (235 * alphaP).roundToInt())
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
                wedgeStrokePaint.strokeWidth = dp(2.0f)
                wedgeStrokePaint.color = withAlpha(accentArgb, (240 * alphaP).roundToInt())
            } else {
                wedgeFillPaint.shader = null
                val cardAlpha = ((175 + frostOpacity * 60f) * alphaP).roundToInt().coerceIn(0, 238)
                wedgeFillPaint.color = withAlpha(cardArgb, cardAlpha)
                wedgeStrokePaint.strokeWidth = dp(1.0f)
                wedgeStrokePaint.color = withAlpha(textArgb, (55 * alphaP).roundToInt())
            }

            canvas.drawPath(wedgePath, wedgeFillPaint)
            canvas.drawPath(wedgePath, wedgeStrokePaint)

            // Icon + Uppercase Label centered in the wedge
            val midDeg = wStart + wSweep * 0.5f
            val midRad = Math.toRadians(midDeg.toDouble())
            val midR = (wInner + wOuter) * 0.5f
            val wx = cx + (midR * cos(midRad)).toFloat()
            val wy = cy + (midR * sin(midRad)).toFloat()

            val iconSize = dp(22f)
            val iconCenterY = wy - dp(7f)
            val tint = if (isHovered) accentArgb else textArgb

            val appDrawable = if (item.kind == DialShortcutKind.APP) appIcons[item.target] else null
            if (appDrawable != null) {
                val half = (iconSize * 0.54f).roundToInt()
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
                    radius = iconSize * 0.45f,
                    color = withAlpha(tint, (255 * alphaP).roundToInt())
                )
            }

            labelPaint.textSize = dp(9.2f)
            labelPaint.color = withAlpha(if (isHovered) accentArgb else textArgb, (240 * alphaP).roundToInt())
            val shortLabel = item.label.uppercase().let { if (it.length > 9) it.take(8) + "…" else it }
            canvas.drawText(shortLabel, wx, wy + dp(15f), labelPaint)
        }

        // 6. Concentric Glowing Center Dial Hub (faithful to concept image!)
        val hubR = dp(31f)
        // Outer soft wave rings
        for (ring in 1..2) {
            val r = hubR + dp(7f * ring) * alphaP
            centerRingPaint.strokeWidth = dp(1.2f)
            centerRingPaint.color = withAlpha(accentArgb, ((85 - ring * 28) * alphaP).roundToInt().coerceAtLeast(0))
            canvas.drawCircle(cx, cy, r, centerRingPaint)
        }

        // Luminous hub core
        centerFillPaint.shader = RadialGradient(
            cx,
            cy,
            hubR,
            intArrayOf(
                withAlpha(accentArgb, (55 * alphaP).roundToInt()),
                withAlpha(cardArgb, (242 * alphaP).roundToInt())
            ),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, hubR, centerFillPaint)
        centerFillPaint.shader = null

        centerRingPaint.strokeWidth = dp(2.2f)
        centerRingPaint.color = withAlpha(accentArgb, (230 * alphaP).roundToInt())
        canvas.drawCircle(cx, cy, hubR, centerRingPaint)

        centerRingPaint.strokeWidth = dp(1f)
        centerRingPaint.color = withAlpha(textArgb, (90 * alphaP).roundToInt())
        canvas.drawCircle(cx, cy, hubR - dp(5f), centerRingPaint)

        // Center text: shows hovered shortcut name for crisp confirmation, or "CLOSE"/"◎"
        val hoveredItem = shortcuts.getOrNull(hoveredIndex)
        centerSubPaint.textSize = dp(if (hoveredItem != null) 8.5f else 10f)
        centerSubPaint.color = withAlpha(if (hoveredItem != null) accentArgb else textArgb, (245 * alphaP).roundToInt())
        val centerLabel = when {
            hoveredItem != null -> hoveredItem.label.uppercase().take(8)
            isLatchedForTap -> "✕"
            else -> "◎"
        }
        val textOffsetY = (centerSubPaint.descent() + centerSubPaint.ascent()) * 0.5f
        canvas.drawText(centerLabel, cx, cy - textOffsetY, centerSubPaint)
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
        glyphPaint.strokeWidth = dp(1.85f)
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
            "SEARCH" -> {
                canvas.drawCircle(x - radius * 0.15f, y - radius * 0.15f, radius * 0.58f, glyphPaint)
                canvas.drawLine(x + radius * 0.28f, y + radius * 0.28f, x + radius * 0.85f, y + radius * 0.85f, glyphPaint)
            }
            "THEMES" -> {
                // 4-point sparkle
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
                // Music note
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
