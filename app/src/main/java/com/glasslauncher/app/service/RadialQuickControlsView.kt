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
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Edge-Anchored 180° Half-Circle Quick Control Dial (matches the exact radial design language
 * of the Press & Hold Preset Dial!).
 *
 * Concentric curved rings blooming directly out of the floating bubble's edge position:
 * - Center Hub: Glowing concentric dial showing live VOL / LUX value while dialing, or ✕ to close.
 * - Inner 5-Wedge Semicircle: Prev, Play/Pause, Next, Torch, Rotate (all crisp vector glyphs).
 * - Middle 4-Wedge Semicircle: Mute/Unmute, Home, Dial Settings, Hide (unified curved wedge pattern!).
 * - Outer Split Semicircle Rotary Arcs: Upper quarter-arc = Volume, Lower quarter-arc = Brightness,
 *   rimmed with precision tick marks and curved typography aligned to the active GlassLauncher theme.
 */
@SuppressLint("ViewConstructor")
class RadialQuickControlsView(
    context: Context,
    private val rawAnchorX: Float,
    private val rawAnchorY: Float,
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

    private enum class DragMode { NONE, VOLUME, BRIGHTNESS, INNER_WEDGE, MID_WEDGE }
    private var dragMode = DragMode.NONE
    private var pressedInner = -1
    private var pressedMid = -1
    private var lastHapticStep = -1

    // Edge-anchored semicircle geometry (local view coords)
    private var cx = rawAnchorX
    private var cy = rawAnchorY
    private var isRightEdge = true
    /**
     * Right edge -> fans North (270°) counter-clockwise through West (180°) to South (90°):
     *   startDeg = 270f, sweepDeg = -180f
     * Left edge  -> fans North (270°) clockwise through East (360°/0°) to South (90°):
     *   startDeg = 270f, sweepDeg = +180f
     */
    private var startDeg = 270f
    private var sweepDeg = -180f

    private var hubR = dp(33f)
    private var innerR0 = dp(48f)
    private var innerR1 = dp(104f)
    private var midR0 = dp(110f)
    private var midR1 = dp(164f)
    private var rotaryR = dp(183f)
    private var rotaryStroke = dp(17f)
    private var outerShellR = dp(196f)

    private val accentArgb = palette.accent.toArgb()
    private val cardArgb = palette.dialogBaseTint.toArgb()
    private val textArgb = palette.primaryTextOnCard.toArgb()
    private val subTextArgb = palette.secondaryTextOnCard.toArgb()
    private val scrimArgb = palette.scrimColor.toArgb()

    // Paints
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trayFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val trayStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val spokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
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
    private val hubTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val hubSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

    private val openAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = if (reducedMotion) 80L else (260f / animationSpeed.coerceIn(0.45f, 2.2f)).toLong().coerceIn(90L, 620L)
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
        trayFillPaint.pathEffect = CornerPathEffect(dp(16f))
        trayStrokePaint.pathEffect = CornerPathEffect(dp(16f))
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
        val localX = rawAnchorX - selfLoc[0]
        val localY = rawAnchorY - selfLoc[1]

        isRightEdge = localX >= w * 0.5f
        cx = if (isRightEdge) {
            localX.coerceIn(w - dp(48f), w - dp(24f))
        } else {
            localX.coerceIn(dp(24f), dp(48f))
        }

        // Size semicircle cleanly to fit both screen width and height
        val availW = if (isRightEdge) cx - dp(26f) else (w - cx) - dp(26f)
        val maxOuter = min(availW, h * 0.40f).coerceIn(dp(168f), dp(212f))
        outerShellR = maxOuter
        rotaryStroke = dp(16f)
        rotaryR = outerShellR - dp(12f)
        midR1 = rotaryR - dp(15f)
        midR0 = midR1 * 0.67f
        innerR1 = midR0 - dp(6f)
        innerR0 = (innerR1 * 0.46f).coerceAtLeast(dp(44f))
        hubR = (innerR0 - dp(9f)).coerceAtLeast(dp(30f))

        // Clamp Y so the full 180° semicircle never clips top status bar or bottom nav bar
        val padY = outerShellR + dp(34f)
        cy = localY.coerceIn(padY, (h - padY).coerceAtLeast(padY))

        startDeg = 270f
        sweepDeg = if (isRightEdge) -180f else +180f
    }

    /**
     * Returns angular progress along the 180° semicircle from North (0f) to South (180f),
     * or null if the touch lies on the closed back side of the bubble.
     */
    private fun arcProgressDeg(dx: Float, dy: Float): Float? {
        val rawDeg = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()) + 360f) % 360f
        var diff = (rawDeg - startDeg) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        val rel = if (sweepDeg >= 0f) diff else -diff
        return if (rel in -12f..192f) rel.coerceIn(0f, 180f) else null
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val dx = event.x - cx
        val dy = event.y - cy
        val dist = hypot(dx, dy)
        val arcDeg = arcProgressDeg(dx, dy)

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                if (dist <= hubR + dp(6f)) {
                    dragMode = DragMode.NONE
                    return true
                }

                if (arcDeg != null) {
                    // Outer Split Rotary Arc (Upper 0°..86° = Volume, Lower 94°..180° = Brightness)
                    if (dist in (rotaryR - rotaryStroke * 1.15f)..(outerShellR + dp(22f))) {
                        if (arcDeg <= 90f) {
                            dragMode = DragMode.VOLUME
                            lastHapticStep = -1
                            applyVolumeFromArc(arcDeg)
                            return true
                        } else {
                            if (!canWriteSettings) {
                                onRequestWriteSettings()
                                return true
                            }
                            dragMode = DragMode.BRIGHTNESS
                            lastHapticStep = -1
                            applyBrightnessFromArc(arcDeg)
                            return true
                        }
                    }

                    // Middle 4-Wedge Ring (Mute, Home, Dial, Hide)
                    if (dist in midR0..midR1) {
                        dragMode = DragMode.MID_WEDGE
                        pressedMid = ((arcDeg / 180f) * 4f).toInt().coerceIn(0, 3)
                        invalidate()
                        return true
                    }

                    // Inner 5-Wedge Ring (Prev, Play, Next, Torch, Rotate)
                    if (dist in innerR0..innerR1) {
                        dragMode = DragMode.INNER_WEDGE
                        pressedInner = ((arcDeg / 180f) * 5f).toInt().coerceIn(0, 4)
                        invalidate()
                        return true
                    }
                }

                // Tapped outside the dial -> dismiss cleanly
                onDismiss()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                when (dragMode) {
                    DragMode.VOLUME -> {
                        if (arcDeg != null) applyVolumeFromArc(arcDeg)
                        return true
                    }
                    DragMode.BRIGHTNESS -> {
                        if (arcDeg != null) applyBrightnessFromArc(arcDeg)
                        return true
                    }
                    DragMode.MID_WEDGE -> {
                        pressedMid = if (arcDeg != null && dist in midR0..midR1) {
                            ((arcDeg / 180f) * 4f).toInt().coerceIn(0, 3)
                        } else -1
                        invalidate()
                        return true
                    }
                    DragMode.INNER_WEDGE -> {
                        pressedInner = if (arcDeg != null && dist in innerR0..innerR1) {
                            ((arcDeg / 180f) * 5f).toInt().coerceIn(0, 4)
                        } else -1
                        invalidate()
                        return true
                    }
                    else -> Unit
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                when (dragMode) {
                    DragMode.INNER_WEDGE -> {
                        val idx = if (arcDeg != null && dist in innerR0..innerR1) {
                            ((arcDeg / 180f) * 5f).toInt().coerceIn(0, 4)
                        } else -1
                        if (idx == pressedInner && idx != -1) {
                            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            when (idx) {
                                0 -> onMediaPrev()
                                1 -> onMediaPlayPause()
                                2 -> onMediaNext()
                                3 -> torchOn = onToggleTorch()
                                4 -> onToggleRotate()?.let { rotateOn = it }
                            }
                        }
                    }
                    DragMode.MID_WEDGE -> {
                        val idx = if (arcDeg != null && dist in midR0..midR1) {
                            ((arcDeg / 180f) * 4f).toInt().coerceIn(0, 3)
                        } else -1
                        if (idx == pressedMid && idx != -1) {
                            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            when (idx) {
                                0 -> volumeFrac = onToggleMute().coerceIn(0f, 1f)
                                1 -> onGoHome()
                                2 -> onOpenDialSettings()
                                3 -> onHideBubble()
                            }
                        }
                    }
                    DragMode.NONE -> {
                        if (dist <= hubR + dp(6f)) {
                            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            onDismiss()
                        }
                    }
                    else -> Unit
                }
                dragMode = DragMode.NONE
                pressedInner = -1
                pressedMid = -1
                invalidate()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                dragMode = DragMode.NONE
                pressedInner = -1
                pressedMid = -1
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun applyVolumeFromArc(arcDeg: Float) {
        // Upper quarter-arc runs 82° (mid = 0%) UPWARD to 6° (top/North = 100%)
        val clamped = arcDeg.coerceIn(6f, 82f)
        val frac = ((82f - clamped) / 76f).coerceIn(0f, 1f)
        val step = (frac * 15f).roundToInt()
        if (step != lastHapticStep) {
            lastHapticStep = step
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        volumeFrac = frac
        onVolumeChange(frac)
        invalidate()
    }

    private fun applyBrightnessFromArc(arcDeg: Float) {
        // Lower quarter-arc runs 174° (bottom/South = 0%) UPWARD to 98° (mid = 100%)
        val clamped = arcDeg.coerceIn(98f, 174f)
        val frac = ((174f - clamped) / 76f).coerceIn(0f, 1f)
        val step = (frac * 15f).roundToInt()
        if (step != lastHapticStep) {
            lastHapticStep = step
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        brightnessFrac = frac
        onBrightnessChange(frac)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        val p = openProgress.coerceIn(0f, 1.12f)
        val alphaP = p.coerceIn(0f, 1f)
        val sign = if (sweepDeg >= 0f) 1f else -1f

        // 1. Translucent theme scrim
        val scrimAlpha = (Color.alpha(scrimArgb) * 0.78f * alphaP).roundToInt().coerceIn(0, 200)
        scrimPaint.color = withAlpha(scrimArgb, scrimAlpha)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)

        val scale = 0.48f + 0.52f * p
        val sInnerR0 = innerR0 * scale
        val sInnerR1 = innerR1 * scale
        val sMidR0 = midR0 * scale
        val sMidR1 = midR1 * scale
        val sRotaryR = rotaryR * scale
        val sOuterShellR = outerShellR * scale

        // 2. Unified Frosted Half-Circle Glass Shell behind all concentric rings
        val shellPath = buildAnnularWedgePath(
            cx = cx,
            cy = cy,
            rInner = (sInnerR0 - dp(5f)).coerceAtLeast(dp(26f)),
            rOuter = sOuterShellR,
            startDeg = startDeg,
            sweepDeg = sweepDeg
        )
        val shellAlpha = ((148 + frostOpacity * 82f) * alphaP).roundToInt().coerceIn(0, 232)
        trayFillPaint.color = withAlpha(cardArgb, shellAlpha)
        trayStrokePaint.strokeWidth = dp(1.15f)
        trayStrokePaint.color = withAlpha(accentArgb, (82 * alphaP).roundToInt())
        canvas.drawPath(shellPath, trayFillPaint)
        canvas.drawPath(shellPath, trayStrokePaint)

        // 3. Outer 180° Precision Tick-Mark Ruler
        val tickInner = sOuterShellR + dp(5f)
        tickPaint.strokeWidth = dp(1f)
        val tickCount = 36
        for (i in 0..tickCount) {
            val deg = startDeg + sweepDeg * (i.toFloat() / tickCount)
            val rad = Math.toRadians(deg.toDouble())
            val major = i % 6 == 0
            val len = if (major) dp(6.5f) else dp(3.5f)
            tickPaint.color = withAlpha(accentArgb, ((if (major) 145 else 60) * alphaP).roundToInt())
            canvas.drawLine(
                cx + (tickInner * cos(rad)).toFloat(),
                cy + (tickInner * sin(rad)).toFloat(),
                cx + ((tickInner + len) * cos(rad)).toFloat(),
                cy + ((tickInner + len) * sin(rad)).toFloat(),
                tickPaint
            )
        }

        // Curved Outer Arc Labels for VOL (upper quarter) and LUX (lower quarter)
        val captionR = tickInner + dp(14f)
        val captionRect = RectF(cx - captionR, cy - captionR, cx + captionR, cy + captionR)
        arcTitlePaint.textSize = dp(9f)
        arcTitlePaint.letterSpacing = 0.14f
        arcTitlePaint.color = withAlpha(textArgb, (205 * alphaP).roundToInt())
        val volCaption = "VOL ${(volumeFrac * 100).roundToInt()}%"
        val luxCaption = if (canWriteSettings) "LUX ${(brightnessFrac * 100).roundToInt()}%" else "LUX · TAP"
        drawCurvedCaption(canvas, captionRect, startDeg + sign * 8f, sign * 72f, volCaption)
        drawCurvedCaption(canvas, captionRect, startDeg + sign * 100f, sign * 72f, luxCaption)

        // 4. Outer Split Rotary Sliders (Upper = Volume, Lower = Brightness)
        val rotaryRect = RectF(cx - sRotaryR, cy - sRotaryR, cx + sRotaryR, cy + sRotaryR)
        arcTrackPaint.strokeWidth = rotaryStroke
        arcTrackPaint.color = withAlpha(textArgb, (30 * alphaP).roundToInt())

        // Volume track: 82° -> 6° along the semicircle
        val volStartCanvas = startDeg + sign * 82f
        val volMaxSweep = -sign * 76f
        canvas.drawArc(rotaryRect, volStartCanvas, volMaxSweep, false, arcTrackPaint)
        if (volumeFrac > 0.01f) {
            arcFillPaint.strokeWidth = rotaryStroke * 0.62f
            arcFillPaint.color = withAlpha(
                accentArgb,
                ((if (dragMode == DragMode.VOLUME) 252 else 205) * alphaP).roundToInt()
            )
            canvas.drawArc(rotaryRect, volStartCanvas, volMaxSweep * volumeFrac, false, arcFillPaint)
        }

        // Brightness track: 174° -> 98° along the semicircle
        val luxStartCanvas = startDeg + sign * 174f
        val luxMaxSweep = -sign * 76f
        canvas.drawArc(rotaryRect, luxStartCanvas, luxMaxSweep, false, arcTrackPaint)
        if (brightnessFrac > 0.01f) {
            arcFillPaint.strokeWidth = rotaryStroke * 0.62f
            arcFillPaint.color = withAlpha(
                accentArgb,
                ((if (dragMode == DragMode.BRIGHTNESS) 252 else 205) * alphaP).roundToInt()
            )
            canvas.drawArc(rotaryRect, luxStartCanvas, luxMaxSweep * brightnessFrac, false, arcFillPaint)
        }

        // 5. Subtle Dashed Radial Spokes from Hub to Inner Ring
        spokePaint.strokeWidth = dp(1f)
        spokePaint.color = withAlpha(accentArgb, (65 * alphaP).roundToInt())
        for (i in 0 until 5) {
            val midDeg = startDeg + sweepDeg * ((i + 0.5f) / 5f)
            val rad = Math.toRadians(midDeg.toDouble())
            val r0 = dp(35f)
            val r1 = (sInnerR0 - dp(3f)).coerceAtLeast(r0 + 1f)
            canvas.drawLine(
                cx + (r0 * cos(rad)).toFloat(),
                cy + (r0 * sin(rad)).toFloat(),
                cx + (r1 * cos(rad)).toFloat(),
                cy + (r1 * sin(rad)).toFloat(),
                spokePaint
            )
        }

        // 6. Middle 4-Wedge Curved Ring: MUTE · HOME · DIAL · HIDE (unified radial design!)
        val midLabels = arrayOf(if (volumeFrac <= 0.01f) "UNMUTE" else "MUTE", "HOME", "DIAL", "HIDE")
        val midKeys = arrayOf("MUTE", "HOME", "DIAL", "HIDE")
        val midActive = booleanArrayOf(volumeFrac <= 0.01f, false, false, false)
        val midPerSweep = sweepDeg / 4f
        val midGap = sign * 2.2f

        for (i in 0 until 4) {
            val wStart = startDeg + midPerSweep * i + midGap * 0.5f
            val wSweep = midPerSweep - midGap
            val isPressed = i == pressedMid
            val isOn = midActive[i]
            val pop = if (isPressed) dp(4f) else 0f
            val path = buildAnnularWedgePath(cx, cy, sMidR0, sMidR1 + pop, wStart, wSweep)

            drawStyledWedge(canvas, path, isPressed, isOn, alphaP)

            val midDeg = wStart + wSweep * 0.5f
            val rad = Math.toRadians(midDeg.toDouble())
            val midR = (sMidR0 + sMidR1) * 0.5f + pop * 0.5f
            val wx = cx + (midR * cos(rad)).toFloat()
            val wy = cy + (midR * sin(rad)).toFloat()
            val tint = if (isPressed || isOn) accentArgb else textArgb

            drawControlGlyph(canvas, midKeys[i], wx, wy - dp(6f), dp(8.5f), withAlpha(tint, (250 * alphaP).roundToInt()))
            labelPaint.textSize = dp(8.2f)
            labelPaint.color = withAlpha(if (isPressed || isOn) accentArgb else textArgb, (235 * alphaP).roundToInt())
            canvas.drawText(midLabels[i], wx, wy + dp(12.5f), labelPaint)
        }

        // 7. Inner 5-Wedge Curved Ring: PREV · PLAY · NEXT · TORCH · ROTATE
        val innerLabels = arrayOf("PREV", "PLAY", "NEXT", if (torchOn) "ON" else "TORCH", if (rotateOn) "ROT ON" else "ROTATE")
        val innerKeys = arrayOf("PREV", "PLAY", "NEXT", "TORCH", "ROTATE")
        val innerActive = booleanArrayOf(false, false, false, torchOn, rotateOn)
        val innerPerSweep = sweepDeg / 5f
        val innerGap = sign * 2.4f

        for (i in 0 until 5) {
            val wStart = startDeg + innerPerSweep * i + innerGap * 0.5f
            val wSweep = innerPerSweep - innerGap
            val isPressed = i == pressedInner
            val isOn = innerActive[i]
            val pop = if (isPressed) dp(3.5f) else 0f
            val path = buildAnnularWedgePath(cx, cy, sInnerR0, sInnerR1 + pop, wStart, wSweep)

            drawStyledWedge(canvas, path, isPressed, isOn, alphaP)

            val midDeg = wStart + wSweep * 0.5f
            val rad = Math.toRadians(midDeg.toDouble())
            val midR = (sInnerR0 + sInnerR1) * 0.5f + pop * 0.5f
            val wx = cx + (midR * cos(rad)).toFloat()
            val wy = cy + (midR * sin(rad)).toFloat()
            val tint = if (isPressed || isOn) accentArgb else textArgb

            drawControlGlyph(canvas, innerKeys[i], wx, wy - dp(5.5f), dp(7.6f), withAlpha(tint, (250 * alphaP).roundToInt()))
            labelPaint.textSize = dp(7.6f)
            labelPaint.color = withAlpha(if (isPressed || isOn) accentArgb else subTextArgb, (230 * alphaP).roundToInt())
            canvas.drawText(innerLabels[i], wx, wy + dp(11.5f), labelPaint)
        }

        // 8. Concentric Glowing Center Hub anchored right on the bubble!
        for (ring in 1..2) {
            val r = hubR + dp(6.5f * ring) * alphaP
            centerRingPaint.strokeWidth = dp(1.1f)
            centerRingPaint.color = withAlpha(accentArgb, ((80 - ring * 26) * alphaP).roundToInt().coerceAtLeast(0))
            canvas.drawCircle(cx, cy, r, centerRingPaint)
        }

        centerFillPaint.shader = RadialGradient(
            cx,
            cy,
            hubR,
            intArrayOf(
                withAlpha(accentArgb, (55 * alphaP).roundToInt()),
                withAlpha(cardArgb, (246 * alphaP).roundToInt())
            ),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, hubR, centerFillPaint)
        centerFillPaint.shader = null

        centerRingPaint.strokeWidth = dp(2.1f)
        centerRingPaint.color = withAlpha(accentArgb, (232 * alphaP).roundToInt())
        canvas.drawCircle(cx, cy, hubR, centerRingPaint)

        centerRingPaint.strokeWidth = dp(0.95f)
        centerRingPaint.color = withAlpha(textArgb, (85 * alphaP).roundToInt())
        canvas.drawCircle(cx, cy, hubR - dp(4.5f), centerRingPaint)

        when (dragMode) {
            DragMode.VOLUME -> {
                hubTitlePaint.textSize = dp(12.5f)
                hubTitlePaint.color = withAlpha(accentArgb, (252 * alphaP).roundToInt())
                canvas.drawText("${(volumeFrac * 100).roundToInt()}%", cx, cy + dp(2f), hubTitlePaint)
                hubSubPaint.textSize = dp(7.8f)
                hubSubPaint.color = withAlpha(subTextArgb, (215 * alphaP).roundToInt())
                canvas.drawText("VOL", cx, cy + dp(13f), hubSubPaint)
            }
            DragMode.BRIGHTNESS -> {
                hubTitlePaint.textSize = dp(12.5f)
                hubTitlePaint.color = withAlpha(accentArgb, (252 * alphaP).roundToInt())
                canvas.drawText("${(brightnessFrac * 100).roundToInt()}%", cx, cy + dp(2f), hubTitlePaint)
                hubSubPaint.textSize = dp(7.8f)
                hubSubPaint.color = withAlpha(subTextArgb, (215 * alphaP).roundToInt())
                canvas.drawText("LUX", cx, cy + dp(13f), hubSubPaint)
            }
            else -> {
                hubTitlePaint.textSize = dp(14f)
                hubTitlePaint.color = withAlpha(textArgb, (240 * alphaP).roundToInt())
                val dyText = (hubTitlePaint.descent() + hubTitlePaint.ascent()) * 0.5f
                canvas.drawText("✕", cx, cy - dyText, hubTitlePaint)
            }
        }
    }

    private fun drawStyledWedge(
        canvas: Canvas,
        path: Path,
        isPressed: Boolean,
        isOn: Boolean,
        alphaP: Float
    ) {
        if (isPressed || isOn) {
            wedgeFillPaint.color = withAlpha(accentArgb, ((if (isPressed) 105 else 54) * alphaP).roundToInt())
            wedgeStrokePaint.strokeWidth = dp(1.6f)
            wedgeStrokePaint.color = withAlpha(accentArgb, (225 * alphaP).roundToInt())
        } else {
            val fillA = ((182 + frostOpacity * 56f) * alphaP).roundToInt().coerceIn(0, 238)
            wedgeFillPaint.color = withAlpha(cardArgb, fillA)
            wedgeStrokePaint.strokeWidth = dp(0.95f)
            wedgeStrokePaint.color = withAlpha(textArgb, (54 * alphaP).roundToInt())
        }
        canvas.drawPath(path, wedgeFillPaint)
        canvas.drawPath(path, wedgeStrokePaint)
    }

    private fun drawCurvedCaption(
        canvas: Canvas,
        arcRect: RectF,
        segStartDeg: Float,
        segSweepDeg: Float,
        text: String
    ) {
        val path = Path()
        val endDeg = segStartDeg + segSweepDeg
        val midNorm = (((segStartDeg + segSweepDeg * 0.5f) % 360f) + 360f) % 360f
        // Ensure curved text reads upright from left-to-right on both top and bottom halves!
        if (midNorm in 180f..360f) {
            val s = min(segStartDeg, endDeg)
            path.addArc(arcRect, s, abs(segSweepDeg))
        } else {
            val s = kotlin.math.max(segStartDeg, endDeg)
            path.addArc(arcRect, s, -abs(segSweepDeg))
        }
        canvas.drawTextOnPath(text, path, 0f, 0f, arcTitlePaint)
    }

    private fun drawControlGlyph(
        canvas: Canvas,
        key: String,
        x: Float,
        y: Float,
        r: Float,
        color: Int
    ) {
        glyphPaint.color = color
        glyphPaint.strokeWidth = dp(1.65f)
        glyphFillPaint.color = color

        when (key) {
            "PREV" -> {
                canvas.drawLine(x - r * 0.72f, y - r * 0.65f, x - r * 0.72f, y + r * 0.65f, glyphPaint)
                val p = Path().apply {
                    moveTo(x + r * 0.68f, y - r * 0.68f)
                    lineTo(x - r * 0.42f, y)
                    lineTo(x + r * 0.68f, y + r * 0.68f)
                    close()
                }
                canvas.drawPath(p, glyphFillPaint)
            }
            "PLAY" -> {
                val p = Path().apply {
                    moveTo(x - r * 0.72f, y - r * 0.68f)
                    lineTo(x + r * 0.14f, y)
                    lineTo(x - r * 0.72f, y + r * 0.68f)
                    close()
                }
                canvas.drawPath(p, glyphFillPaint)
                canvas.drawLine(x + r * 0.38f, y - r * 0.62f, x + r * 0.38f, y + r * 0.62f, glyphPaint)
                canvas.drawLine(x + r * 0.74f, y - r * 0.62f, x + r * 0.74f, y + r * 0.62f, glyphPaint)
            }
            "NEXT" -> {
                val p = Path().apply {
                    moveTo(x - r * 0.68f, y - r * 0.68f)
                    lineTo(x + r * 0.42f, y)
                    lineTo(x - r * 0.68f, y + r * 0.68f)
                    close()
                }
                canvas.drawPath(p, glyphFillPaint)
                canvas.drawLine(x + r * 0.72f, y - r * 0.65f, x + r * 0.72f, y + r * 0.65f, glyphPaint)
            }
            "TORCH" -> {
                val p = Path().apply {
                    moveTo(x + r * 0.12f, y - r * 0.92f)
                    lineTo(x - r * 0.54f, y + r * 0.08f)
                    lineTo(x + r * 0.04f, y + r * 0.08f)
                    lineTo(x - r * 0.14f, y + r * 0.92f)
                    lineTo(x + r * 0.54f, y - r * 0.12f)
                    lineTo(x - r * 0.02f, y - r * 0.12f)
                    close()
                }
                canvas.drawPath(p, glyphPaint)
            }
            "ROTATE" -> {
                val rect = RectF(x - r * 0.72f, y - r * 0.72f, x + r * 0.72f, y + r * 0.72f)
                canvas.drawArc(rect, -35f, 275f, false, glyphPaint)
                canvas.drawLine(x + r * 0.36f, y - r * 0.74f, x + r * 0.74f, y - r * 0.30f, glyphPaint)
            }
            "MUTE" -> {
                val p = Path().apply {
                    moveTo(x - r * 0.78f, y - r * 0.28f)
                    lineTo(x - r * 0.35f, y - r * 0.28f)
                    lineTo(x + r * 0.16f, y - r * 0.72f)
                    lineTo(x + r * 0.16f, y + r * 0.72f)
                    lineTo(x - r * 0.35f, y + r * 0.28f)
                    lineTo(x - r * 0.78f, y + r * 0.28f)
                    close()
                }
                canvas.drawPath(p, glyphPaint)
                canvas.drawLine(x + r * 0.42f, y - r * 0.32f, x + r * 0.88f, y + r * 0.32f, glyphPaint)
                canvas.drawLine(x + r * 0.88f, y - r * 0.32f, x + r * 0.42f, y + r * 0.32f, glyphPaint)
            }
            "HOME" -> {
                val p = Path().apply {
                    moveTo(x - r * 0.92f, y + r * 0.08f)
                    lineTo(x, y - r * 0.86f)
                    lineTo(x + r * 0.92f, y + r * 0.08f)
                }
                canvas.drawPath(p, glyphPaint)
                canvas.drawRoundRect(
                    x - r * 0.62f,
                    y + r * 0.04f,
                    x + r * 0.62f,
                    y + r * 0.86f,
                    dp(2f),
                    dp(2f),
                    glyphPaint
                )
            }
            "DIAL" -> {
                canvas.drawLine(x - r * 0.85f, y - r * 0.38f, x + r * 0.85f, y - r * 0.38f, glyphPaint)
                canvas.drawCircle(x - r * 0.25f, y - r * 0.38f, r * 0.22f, glyphFillPaint)
                canvas.drawLine(x - r * 0.85f, y + r * 0.38f, x + r * 0.85f, y + r * 0.38f, glyphPaint)
                canvas.drawCircle(x + r * 0.30f, y + r * 0.38f, r * 0.22f, glyphFillPaint)
            }
            "HIDE" -> {
                canvas.drawCircle(x, y, r * 0.72f, glyphPaint)
                canvas.drawLine(x - r * 0.52f, y - r * 0.52f, x + r * 0.52f, y + r * 0.52f, glyphPaint)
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

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }
}
