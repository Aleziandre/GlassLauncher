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
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import androidx.compose.ui.graphics.toArgb
import com.glasslauncher.app.ui.theme.GlassPalette
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Circular Radial Quick Controls Dial (replaces the old rectangular card when tapping the floating dial!).
 * Matches the exact frosted concentric glass, tick-mark ruler, and curved wedge visual language
 * of the Preset Dial and adapts live to the active GlassLauncher theme.
 *
 * - Left Outer Rotary Arc: Drag smoothly to adjust Volume (0–100%).
 * - Right Outer Rotary Arc: Drag smoothly to adjust Brightness (0–100%).
 * - Inner 6-Wedge Radial Ring: Prev, Play/Pause, Next, Torch, Rotate, Edit Dial.
 * - Center Hub: Shows live VOL / LIGHT readout while dialing, or tap ✕ to close.
 * - Compact Bottom Glass Pills: Mute · Home · Hide.
 */
@SuppressLint("ViewConstructor")
class RadialQuickControlsView(
    context: Context,
    initialVolumeFraction: Float,
    initialBrightnessFraction: Float,
    initialTorchOn: Boolean,
    initialAutoRotateOn: Boolean,
    private val canWriteSettings: Boolean,
    private val palette: GlassPalette,
    private val frostOpacity: Float,
    private val animationSpeed: Float = 1.0f,
    private val reducedMotion: Boolean = false,
    private val onVolumeChange: (Float) -> Unit,
    private val onBrightnessChange: (Float) -> Unit,
    private val onRequestWriteSettings: () -> Unit,
    private val onMediaPrev: () -> Unit,
    private val onMediaPlayPause: () -> Unit,
    private val onMediaNext: () -> Unit,
    private val onToggleTorch: () -> Boolean,
    private val onToggleRotate: () -> Boolean?,
    private val onToggleMute: () -> Float,
    private val onOpenDialSettings: () -> Unit,
    private val onGoHome: () -> Unit,
    private val onHideBubble: () -> Unit,
    private val onDismiss: () -> Unit
) : View(context) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density

    private var openProgress = 0f
    private var volumeFrac = initialVolumeFraction.coerceIn(0f, 1f)
    private var brightnessFrac = initialBrightnessFraction.coerceIn(0f, 1f)
    private var torchOn = initialTorchOn
    private var rotateOn = initialAutoRotateOn

    private enum class DragMode { NONE, VOLUME, BRIGHTNESS, WEDGE, PILL }
    private var dragMode = DragMode.NONE
    private var pressedWedge = -1
    private var pressedPill = -1
    private var lastHapticStep = -1

    // Geometry
    private var cx = 0f
    private var cy = 0f
    private var hubR = dp(40f)
    private var innerWedgeR0 = dp(49f)
    private var innerWedgeR1 = dp(104f)
    private var outerArcR = dp(132f)
    private var outerArcStroke = dp(22f)
    private val pillRects = Array(3) { RectF() }

    private val accentArgb = palette.accent.toArgb()
    private val cardArgb = palette.dialogBaseTint.toArgb()
    private val textArgb = palette.primaryTextOnCard.toArgb()
    private val subTextArgb = palette.secondaryTextOnCard.toArgb()
    private val scrimArgb = palette.scrimColor.toArgb()

    // Paints
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val circleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val circleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val arcTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val arcFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val wedgeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val wedgeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val spokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

    private val openAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = if (reducedMotion) 80L else (270f / animationSpeed.coerceIn(0.45f, 2.2f)).toLong().coerceIn(90L, 650L)
        interpolator = OvershootInterpolator(1.06f)
        addUpdateListener { anim ->
            openProgress = (anim.animatedValue as Float).coerceAtLeast(0f)
            invalidate()
        }
    }

    init {
        isClickable = true
        isFocusable = true
        wedgeFillPaint.pathEffect = CornerPathEffect(dp(10f))
        wedgeStrokePaint.pathEffect = CornerPathEffect(dp(10f))
        spokePaint.pathEffect = DashPathEffect(floatArrayOf(dp(3.5f), dp(4.5f)), 0f)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        openAnimator.start()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        openAnimator.cancel()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        cx = w * 0.5f
        cy = h * 0.48f

        val maxDialR = min(w * 0.44f, h * 0.30f).coerceIn(dp(134f), dp(164f))
        outerArcR = maxDialR - dp(18f)
        outerArcStroke = dp(20f)
        innerWedgeR1 = outerArcR - dp(21f)
        innerWedgeR0 = (innerWedgeR1 * 0.46f).coerceAtLeast(dp(44f))
        hubR = innerWedgeR0 - dp(6f)

        // Bottom 3 glass pill rects (Mute · Home · Hide)
        val pillY = cy + maxDialR + dp(24f)
        val pillH = dp(36f)
        val pillW = dp(86f)
        val gap = dp(10f)
        val totalW = pillW * 3 + gap * 2
        val startX = cx - totalW * 0.5f
        for (i in 0 until 3) {
            val l = startX + i * (pillW + gap)
            pillRects[i].set(l, pillY, l + pillW, pillY + pillH)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        val dx = x - cx
        val dy = y - cy
        val dist = hypot(dx, dy)
        val deg = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()) + 360f) % 360f

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                // Check bottom pills first
                for (i in pillRects.indices) {
                    if (pillRects[i].contains(x, y)) {
                        dragMode = DragMode.PILL
                        pressedPill = i
                        invalidate()
                        return true
                    }
                }

                // Check center hub tap (close)
                if (dist <= hubR) {
                    dragMode = DragMode.NONE
                    return true
                }

                // Check outer rotary arcs (Left = Volume [105°..255°], Right = Brightness [285°..360° or 0°..75°])
                if (dist in (outerArcR - outerArcStroke * 0.9f)..(outerArcR + outerArcStroke * 1.1f)) {
                    if (deg in 102f..258f) {
                        dragMode = DragMode.VOLUME
                        lastHapticStep = -1
                        applyVolumeFromAngle(deg)
                        return true
                    } else if (deg >= 282f || deg <= 78f) {
                        if (!canWriteSettings) {
                            onRequestWriteSettings()
                            return true
                        }
                        dragMode = DragMode.BRIGHTNESS
                        lastHapticStep = -1
                        applyBrightnessFromAngle(deg)
                        return true
                    }
                }

                // Check inner 6 wedges
                if (dist in innerWedgeR0..innerWedgeR1) {
                    dragMode = DragMode.WEDGE
                    pressedWedge = wedgeIndexFromAngle(deg)
                    invalidate()
                    return true
                }

                // Tapped outside the dial -> dismiss!
                if (dist > outerArcR + outerArcStroke * 1.25f) {
                    onDismiss()
                    return true
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                when (dragMode) {
                    DragMode.VOLUME -> {
                        applyVolumeFromAngle(deg)
                        return true
                    }
                    DragMode.BRIGHTNESS -> {
                        applyBrightnessFromAngle(deg)
                        return true
                    }
                    DragMode.WEDGE -> {
                        pressedWedge = if (dist in innerWedgeR0..innerWedgeR1) wedgeIndexFromAngle(deg) else -1
                        invalidate()
                        return true
                    }
                    else -> Unit
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                when (dragMode) {
                    DragMode.PILL -> {
                        if (pressedPill in 0..2 && pillRects[pressedPill].contains(x, y)) {
                            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            when (pressedPill) {
                                0 -> volumeFrac = onToggleMute().coerceIn(0f, 1f)
                                1 -> onGoHome()
                                2 -> onHideBubble()
                            }
                        }
                    }
                    DragMode.WEDGE -> {
                        val idx = if (dist in innerWedgeR0..innerWedgeR1) wedgeIndexFromAngle(deg) else -1
                        if (idx == pressedWedge && idx != -1) {
                            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            triggerWedge(idx)
                        }
                    }
                    DragMode.NONE -> {
                        if (dist <= hubR) {
                            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            onDismiss()
                        }
                    }
                    else -> Unit
                }
                dragMode = DragMode.NONE
                pressedWedge = -1
                pressedPill = -1
                invalidate()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                dragMode = DragMode.NONE
                pressedWedge = -1
                pressedPill = -1
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun applyVolumeFromAngle(deg: Float) {
        // Left arc runs bottom (115°) -> top (245°), so moving upward increases volume 0% -> 100%!
        val clamped = deg.coerceIn(115f, 245f)
        val frac = ((clamped - 115f) / 130f).coerceIn(0f, 1f)
        val step = (frac * 15f).roundToInt()
        if (step != lastHapticStep) {
            lastHapticStep = step
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        volumeFrac = frac
        onVolumeChange(frac)
        invalidate()
    }

    private fun applyBrightnessFromAngle(deg: Float) {
        // Right arc runs bottom (+65°) -> top (-65° / 295°), so moving upward increases brightness 0% -> 100%!
        val signed = if (deg > 180f) deg - 360f else deg // -180..+180
        val clamped = signed.coerceIn(-65f, 65f)
        val frac = ((65f - clamped) / 130f).coerceIn(0f, 1f)
        val step = (frac * 15f).roundToInt()
        if (step != lastHapticStep) {
            lastHapticStep = step
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        brightnessFrac = frac
        onBrightnessChange(frac)
        invalidate()
    }

    /**
     * 6 equal 60° wedges starting at 180° (going clockwise):
     * 0: 180..240 (Prev), 1: 240..300 (Play/Pause), 2: 300..360 (Next),
     * 3: 0..60 (Dial Settings), 4: 60..120 (Rotate), 5: 120..180 (Torch)
     */
    private fun wedgeIndexFromAngle(deg: Float): Int {
        val shifted = (deg - 180f + 360f) % 360f
        return ((shifted / 60f).toInt()).coerceIn(0, 5)
    }

    private fun triggerWedge(idx: Int) {
        when (idx) {
            0 -> onMediaPrev()
            1 -> onMediaPlayPause()
            2 -> onMediaNext()
            3 -> onOpenDialSettings()
            4 -> {
                val res = onToggleRotate()
                if (res != null) rotateOn = res
            }
            5 -> {
                torchOn = onToggleTorch()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        val p = openProgress.coerceIn(0f, 1.12f)
        val alphaP = p.coerceIn(0f, 1f)

        // 1. Translucent theme scrim
        scrimPaint.color = withAlpha(scrimArgb, (145 * alphaP).roundToInt())
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)

        canvas.save()
        val scale = 0.72f + 0.28f * p
        canvas.scale(scale, scale, cx, cy)

        // 2. Unified Frosted Circular Dial Shell
        val shellR = outerArcR + outerArcStroke * 0.85f
        val shellAlpha = ((175 + frostOpacity * 60f) * alphaP).roundToInt().coerceIn(0, 238)
        circleFillPaint.color = withAlpha(cardArgb, shellAlpha)
        canvas.drawCircle(cx, cy, shellR, circleFillPaint)

        circleStrokePaint.strokeWidth = dp(1.25f)
        circleStrokePaint.color = withAlpha(accentArgb, (90 * alphaP).roundToInt())
        canvas.drawCircle(cx, cy, shellR, circleStrokePaint)

        // 3. Outer 360° Precision Tick Ruler
        val tickInner = shellR + dp(5f)
        tickPaint.strokeWidth = dp(1f)
        for (i in 0 until 48) {
            val deg = i * 7.5f
            val rad = Math.toRadians(deg.toDouble())
            val major = i % 4 == 0
            val len = if (major) dp(6f) else dp(3.2f)
            tickPaint.color = withAlpha(accentArgb, ((if (major) 130 else 52) * alphaP).roundToInt())
            canvas.drawLine(
                cx + (tickInner * cos(rad)).toFloat(),
                cy + (tickInner * sin(rad)).toFloat(),
                cx + ((tickInner + len) * cos(rad)).toFloat(),
                cy + ((tickInner + len) * sin(rad)).toFloat(),
                tickPaint
            )
        }

        // Top & Bottom Arc Captions
        subPaint.textSize = dp(9.5f)
        subPaint.letterSpacing = 0.16f
        subPaint.color = withAlpha(subTextArgb, (215 * alphaP).roundToInt())
        canvas.drawText("QUICK CONTROL DIAL", cx, cy - shellR - dp(18f), subPaint)

        // 4. Left Rotary Arc — VOLUME (115° -> 245°)
        val arcRect = RectF(cx - outerArcR, cy - outerArcR, cx + outerArcR, cy + outerArcR)
        arcTrackPaint.strokeWidth = outerArcStroke
        arcTrackPaint.color = withAlpha(textArgb, (28 * alphaP).roundToInt())
        canvas.drawArc(arcRect, 115f, 130f, false, arcTrackPaint)

        val volSweep = 130f * volumeFrac
        arcFillPaint.strokeWidth = outerArcStroke * 0.62f
        arcFillPaint.color = withAlpha(
            accentArgb,
            ((if (dragMode == DragMode.VOLUME) 250 else 195) * alphaP).roundToInt()
        )
        if (volSweep > 1f) {
            canvas.drawArc(arcRect, 115f, volSweep, false, arcFillPaint)
        }

        // Left Arc Header ("VOL 28%")
        val volDeg = 180.0
        val volLabelR = outerArcR
        titlePaint.textSize = dp(8.8f)
        titlePaint.color = withAlpha(textArgb, (230 * alphaP).roundToInt())
        canvas.drawText("VOL", cx - shellR - dp(18f), cy - dp(4f), titlePaint)
        subPaint.textSize = dp(9f)
        subPaint.letterSpacing = 0.02f
        subPaint.color = withAlpha(accentArgb, (230 * alphaP).roundToInt())
        canvas.drawText("${(volumeFrac * 100).roundToInt()}%", cx - shellR - dp(18f), cy + dp(9f), subPaint)

        // 5. Right Rotary Arc — BRIGHTNESS (+65° -> -65°)
        canvas.drawArc(arcRect, -65f, 130f, false, arcTrackPaint)
        val brightSweep = -130f * brightnessFrac
        arcFillPaint.color = withAlpha(
            accentArgb,
            ((if (dragMode == DragMode.BRIGHTNESS) 250 else 195) * alphaP).roundToInt()
        )
        if (kotlin.math.abs(brightSweep) > 1f) {
            canvas.drawArc(arcRect, 65f, brightSweep, false, arcFillPaint)
        }

        // Right Arc Header ("LUX 45%")
        titlePaint.color = withAlpha(textArgb, (230 * alphaP).roundToInt())
        canvas.drawText("LUX", cx + shellR + dp(18f), cy - dp(4f), titlePaint)
        subPaint.color = withAlpha(accentArgb, (230 * alphaP).roundToInt())
        val luxText = if (canWriteSettings) "${(brightnessFrac * 100).roundToInt()}%" else "ALLOW"
        canvas.drawText(luxText, cx + shellR + dp(18f), cy + dp(9f), subPaint)

        // 6. Inner 6-Wedge Radial Action Ring
        val labels = arrayOf("PREV", "PLAY", "NEXT", "DIAL", if (rotateOn) "ROT ON" else "ROTATE", if (torchOn) "ON" else "TORCH")
        val symbols = arrayOf("⏮", "⏯", "⏭", "⚙", "⟳", "⚡")
        val activeStates = booleanArrayOf(false, false, false, false, rotateOn, torchOn)

        for (i in 0 until 6) {
            val startDeg = 180f + i * 60f + 2.5f
            val sweepDeg = 55f
            val isPressed = i == pressedWedge
            val isOn = activeStates[i]
            val pop = if (isPressed) dp(4f) else 0f
            val path = buildWedgePath(cx, cy, innerWedgeR0, innerWedgeR1 + pop, startDeg, sweepDeg)

            if (isPressed || isOn) {
                wedgeFillPaint.color = withAlpha(accentArgb, ((if (isPressed) 95 else 48) * alphaP).roundToInt())
                wedgeStrokePaint.strokeWidth = dp(1.5f)
                wedgeStrokePaint.color = withAlpha(accentArgb, (215 * alphaP).roundToInt())
            } else {
                wedgeFillPaint.color = withAlpha(textArgb, (18 * alphaP).roundToInt())
                wedgeStrokePaint.strokeWidth = dp(0.9f)
                wedgeStrokePaint.color = withAlpha(textArgb, (55 * alphaP).roundToInt())
            }
            canvas.drawPath(path, wedgeFillPaint)
            canvas.drawPath(path, wedgeStrokePaint)

            val midRad = Math.toRadians((startDeg + sweepDeg * 0.5f).toDouble())
            val midR = (innerWedgeR0 + innerWedgeR1) * 0.5f + pop * 0.5f
            val wx = cx + (midR * cos(midRad)).toFloat()
            val wy = cy + (midR * sin(midRad)).toFloat()

            labelPaint.textSize = dp(14f)
            labelPaint.color = withAlpha(if (isPressed || isOn) accentArgb else textArgb, (240 * alphaP).roundToInt())
            canvas.drawText(symbols[i], wx, wy + dp(1f), labelPaint)

            labelPaint.textSize = dp(8.2f)
            labelPaint.color = withAlpha(if (isPressed || isOn) accentArgb else subTextArgb, (225 * alphaP).roundToInt())
            canvas.drawText(labels[i], wx, wy + dp(13f), labelPaint)
        }

        // 7. Concentric Glowing Center Hub
        circleFillPaint.shader = RadialGradient(
            cx,
            cy,
            hubR,
            intArrayOf(
                withAlpha(accentArgb, (55 * alphaP).roundToInt()),
                withAlpha(cardArgb, (248 * alphaP).roundToInt())
            ),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, hubR, circleFillPaint)
        circleFillPaint.shader = null

        circleStrokePaint.strokeWidth = dp(2.0f)
        circleStrokePaint.color = withAlpha(accentArgb, (225 * alphaP).roundToInt())
        canvas.drawCircle(cx, cy, hubR, circleStrokePaint)

        when (dragMode) {
            DragMode.VOLUME -> {
                titlePaint.textSize = dp(14f)
                titlePaint.color = withAlpha(accentArgb, (250 * alphaP).roundToInt())
                canvas.drawText("${(volumeFrac * 100).roundToInt()}%", cx, cy + dp(3f), titlePaint)
                subPaint.textSize = dp(8.5f)
                subPaint.color = withAlpha(subTextArgb, (210 * alphaP).roundToInt())
                canvas.drawText("VOLUME", cx, cy + dp(16f), subPaint)
            }
            DragMode.BRIGHTNESS -> {
                titlePaint.textSize = dp(14f)
                titlePaint.color = withAlpha(accentArgb, (250 * alphaP).roundToInt())
                canvas.drawText("${(brightnessFrac * 100).roundToInt()}%", cx, cy + dp(3f), titlePaint)
                subPaint.textSize = dp(8.5f)
                subPaint.color = withAlpha(subTextArgb, (210 * alphaP).roundToInt())
                canvas.drawText("LIGHT", cx, cy + dp(16f), subPaint)
            }
            else -> {
                titlePaint.textSize = dp(16f)
                titlePaint.color = withAlpha(textArgb, (240 * alphaP).roundToInt())
                canvas.drawText("✕", cx, cy + dp(5f), titlePaint)
            }
        }

        canvas.restore()

        // 8. Compact Bottom Glass Pills (Mute · Home · Hide)
        val pillLabels = arrayOf(if (volumeFrac <= 0.01f) "Unmute" else "Mute", "Home", "Hide")
        for (i in pillRects.indices) {
            val r = pillRects[i]
            val pressed = i == pressedPill
            circleFillPaint.color = withAlpha(if (pressed) accentArgb else cardArgb, ((if (pressed) 130 else 220) * alphaP).roundToInt())
            circleStrokePaint.strokeWidth = dp(1f)
            circleStrokePaint.color = withAlpha(accentArgb, ((if (pressed) 220 else 90) * alphaP).roundToInt())
            canvas.drawRoundRect(r, dp(18f), dp(18f), circleFillPaint)
            canvas.drawRoundRect(r, dp(18f), dp(18f), circleStrokePaint)

            titlePaint.textSize = dp(11.5f)
            titlePaint.color = withAlpha(textArgb, (240 * alphaP).roundToInt())
            val dyText = (titlePaint.descent() + titlePaint.ascent()) * 0.5f
            canvas.drawText(pillLabels[i], r.centerX(), r.centerY() - dyText, titlePaint)
        }
    }

    private fun buildWedgePath(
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

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }
}
