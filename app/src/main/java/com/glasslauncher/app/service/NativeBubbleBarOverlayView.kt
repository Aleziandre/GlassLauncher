package com.glasslauncher.app.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import com.glasslauncher.app.data.AppNotificationItem
import com.glasslauncher.app.data.BubbleWindowLaunchMode
import com.glasslauncher.app.ui.theme.GlassPalette
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Native Android-style Top Floating App Bubble Bar matching the user's reference layout:
 * - Centered top dock pill with horizontal circular app bubbles + `+` add-bubble button.
 * - Unread notification badge dots on bubbles & active accent ring around selected app.
 * - Compact `Manage` pill chip toggles an inline glass preview/controls sheet right beneath the bar
 *   (notifications, Pop-Up Window / Split / Full Screen mode switches, Developer Options helper if freeform off,
 *   Minimize bar, Close & Stop App) while leaving the underlying app completely visible!
 */
@SuppressLint("ViewConstructor")
class NativeBubbleBarOverlayView(
    context: Context,
    private val getBubblePackages: () -> List<String>,
    private val getActivePackage: () -> String?,
    private val getRecentPackages: () -> List<String>,
    private val getLaunchMode: () -> BubbleWindowLaunchMode,
    private val getPalette: () -> GlassPalette,
    private val getDialOpacity: () -> Float,
    private val getNotifications: (String) -> List<AppNotificationItem>,
    private val isFreeformSupported: () -> Boolean,
    private val loadAppLabel: (String) -> String,
    private val loadAppIcon: (String) -> Drawable?,
    private val loadAddableApps: () -> List<Pair<String, String>>,
    private val onTapBubble: (String) -> Unit,
    private val onLongPressBubble: (String, String) -> Unit,
    private val onAddBubbleApp: (String, String) -> Unit,
    private val onCloseBubble: (String) -> Unit,
    private val onDismissAlerts: (String) -> Unit,
    private val onSelectLaunchMode: (BubbleWindowLaunchMode) -> Unit,
    private val onOpenFreeformSettings: () -> Unit,
    private val onHideBubbleBar: () -> Unit,
    private val onRequestBarRelayout: (isExpanded: Boolean, dragDeltaY: Int?) -> Unit
) : LinearLayout(context) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Int): Int = (v * density).roundToInt()
    private fun dpf(v: Float): Float = v * density

    private val topPillRow = LinearLayout(context)
    private val handlePill = View(context)
    private val bubblesContainer = LinearLayout(context)
    private val manageChip = TextView(context)
    private val addBubbleBtn = TextView(context)
    private val panelContainer = FrameLayout(context)

    private var isCollapsed = false
    private var showManagePanel = false
    private var showAddPicker = false

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(8), dp(2), dp(8), dp(4))

        // Drag / double-tap collapse pill bar at very top
        handlePill.setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            isCollapsed = !isCollapsed
            if (isCollapsed) {
                showManagePanel = false
                showAddPicker = false
            }
            rebuildUi()
            onRequestBarRelayout(showManagePanel || showAddPicker, null)
        }
        setupVerticalDragOnHandle(handlePill)
        addView(
            handlePill,
            LayoutParams(dp(44), dp(5)).apply {
                bottomMargin = dp(4)
                topMargin = dp(2)
            }
        )

        // Main horizontal dock pill row: [ bubbles scroll | Manage | + ]
        topPillRow.apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            elevation = dpf(10f)
        }

        bubblesContainer.apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val scrollStrip = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(bubblesContainer)
        }
        topPillRow.addView(
            scrollStrip,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                weight = 0f
            }
        )

        manageChip.apply {
            text = "Manage"
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                showAddPicker = false
                showManagePanel = !showManagePanel
                rebuildUi()
                onRequestBarRelayout(showManagePanel || showAddPicker, null)
            }
        }
        topPillRow.addView(
            manageChip,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(6)
            }
        )

        addBubbleBtn.apply {
            text = "+"
            textSize = 20f
            gravity = Gravity.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                showManagePanel = false
                showAddPicker = !showAddPicker
                rebuildUi()
                onRequestBarRelayout(showManagePanel || showAddPicker, null)
            }
        }
        topPillRow.addView(
            addBubbleBtn,
            LayoutParams(dp(40), dp(40)).apply {
                marginStart = dp(6)
            }
        )

        addView(topPillRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        // Collapsible Manage / Add Picker glass panel rendered neatly below the bubble bar
        addView(
            panelContainer,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
        )

        rebuildUi()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupVerticalDragOnHandle(view: View) {
        var downY = 0f
        var lastY = 0f
        var dragged = false
        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downY = event.rawY
                    lastY = event.rawY
                    dragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = (event.rawY - lastY).roundToInt()
                    if (!dragged && abs(event.rawY - downY) > dp(6)) {
                        dragged = true
                    }
                    if (dragged && dy != 0) {
                        lastY = event.rawY
                        onRequestBarRelayout(showManagePanel || showAddPicker, dy)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragged) {
                        view.performClick()
                    }
                    true
                }
                else -> false
            }
        }
    }

    fun closeSubPanels() {
        if (showManagePanel || showAddPicker) {
            showManagePanel = false
            showAddPicker = false
            rebuildUi()
            onRequestBarRelayout(false, null)
        }
    }

    fun refreshContent() {
        rebuildUi()
    }

    private fun rebuildUi() {
        val palette = getPalette()
        val op = getDialOpacity().coerceIn(0.15f, 1.0f)
        val bgArgb = palette.dialogBaseTint.toArgb()
        val accentArgb = palette.accent.toArgb()
        val textArgb = palette.primaryTextOnCard.toArgb()
        val subArgb = palette.secondaryTextOnCard.toArgb()
        val errorArgb = palette.error.toArgb()

        val barAlpha = (56f + op * 188f).roundToInt().coerceIn(56, 244)
        val panelAlpha = (72f + op * 176f).roundToInt().coerceIn(72, 248)

        handlePill.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpf(4f)
            setColor(withAlpha(accentArgb, if (isCollapsed) 220 else 145))
        }

        if (isCollapsed) {
            topPillRow.visibility = View.GONE
            panelContainer.visibility = View.GONE
            return
        }
        topPillRow.visibility = View.VISIBLE

        topPillRow.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpf(30f)
            setColor(withAlpha(bgArgb, barAlpha))
            setStroke(dp(1), withAlpha(accentArgb, 95))
        }

        val bubbles = getBubblePackages().take(6)
        val activePkg = getActivePackage()
        bubblesContainer.removeAllViews()

        bubbles.forEach { pkg ->
            val isActive = pkg == activePkg
            val notifs = getNotifications(pkg)
            val label = loadAppLabel(pkg)

            val slot = FrameLayout(context).apply {
                setPadding(dp(2), dp(2), dp(2), dp(2))
            }

            val ring = FrameLayout(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(withAlpha(bgArgb, (barAlpha + 12).coerceAtMost(250)))
                    setStroke(dp(if (isActive) 2 else 1), withAlpha(if (isActive) accentArgb else textArgb, if (isActive) 250 else 75))
                }
                setPadding(dp(6), dp(6), dp(6), dp(6))
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    if (isActive) {
                        showAddPicker = false
                        showManagePanel = !showManagePanel
                        rebuildUi()
                        onRequestBarRelayout(showManagePanel || showAddPicker, null)
                    } else {
                        showManagePanel = false
                        showAddPicker = false
                        onTapBubble(pkg)
                        rebuildUi()
                        onRequestBarRelayout(false, null)
                    }
                }
                setOnLongClickListener {
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    onLongPressBubble(pkg, label)
                    true
                }
            }

            val icon = ImageView(context).apply {
                val d = loadAppIcon(pkg)
                if (d != null) setImageDrawable(d)
                else setImageResource(android.R.drawable.sym_def_app_icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            ring.addView(icon, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            slot.addView(ring, FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER))

            if (notifs.isNotEmpty()) {
                val dot = View(context).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(accentArgb)
                        setStroke(dp(1), bgArgb)
                    }
                }
                slot.addView(
                    dot,
                    FrameLayout.LayoutParams(dp(11), dp(11), Gravity.TOP or Gravity.END).apply {
                        topMargin = dp(2)
                        marginEnd = dp(2)
                    }
                )
            }

            bubblesContainer.addView(
                slot,
                LayoutParams(dp(46), dp(46)).apply {
                    marginEnd = dp(4)
                }
            )
        }

        // Manage pill visibility & styling
        val hasTarget = activePkg != null || bubbles.isNotEmpty()
        manageChip.visibility = if (hasTarget) View.VISIBLE else View.GONE
        manageChip.setTextColor(if (showManagePanel) palette.onAccent.toArgb() else textArgb)
        manageChip.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpf(16f)
            setColor(if (showManagePanel) accentArgb else withAlpha(subArgb, 48))
            setStroke(dp(1), withAlpha(accentArgb, if (showManagePanel) 220 else 65))
        }

        // `+` button styling (matching s95v0a.jpg)
        addBubbleBtn.setTextColor(if (showAddPicker) palette.onAccent.toArgb() else textArgb)
        addBubbleBtn.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (showAddPicker) accentArgb else withAlpha(accentArgb, 48))
            setStroke(dp(1), withAlpha(accentArgb, 130))
        }

        // Expandable Manage / Add App glass panel
        panelContainer.removeAllViews()
        when {
            showManagePanel -> {
                panelContainer.visibility = View.VISIBLE
                val targetPkg = activePkg ?: bubbles.firstOrNull()
                if (targetPkg != null) {
                    panelContainer.addView(
                        buildManagePanel(targetPkg, palette, bgArgb, panelAlpha, accentArgb, textArgb, subArgb, errorArgb)
                    )
                }
            }
            showAddPicker -> {
                panelContainer.visibility = View.VISIBLE
                panelContainer.addView(
                    buildAddPickerPanel(palette, bgArgb, panelAlpha, accentArgb, textArgb, subArgb)
                )
            }
            else -> panelContainer.visibility = View.GONE
        }
    }

    private fun buildManagePanel(
        pkg: String,
        palette: GlassPalette,
        bgArgb: Int,
        panelAlpha: Int,
        accentArgb: Int,
        textArgb: Int,
        subArgb: Int,
        errorArgb: Int
    ): View {
        val widthPx = (resources.displayMetrics.widthPixels * 0.88f).roundToInt()
        val label = loadAppLabel(pkg)
        val notifs = getNotifications(pkg)
        val curMode = getLaunchMode()

        val card = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpf(22f)
                setColor(withAlpha(bgArgb, panelAlpha))
                setStroke(dp(1), withAlpha(accentArgb, 110))
            }
            elevation = dpf(12f)
        }

        // Header row
        val hdr = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(10))
        }
        val icon = ImageView(context).apply {
            val d = loadAppIcon(pkg)
            if (d != null) setImageDrawable(d)
            else setImageResource(android.R.drawable.sym_def_app_icon)
        }
        hdr.addView(icon, LayoutParams(dp(28), dp(28)))
        val title = TextView(context).apply {
            text = label
            textSize = 14.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setTextColor(textArgb)
            setPadding(dp(10), 0, 0, 0)
        }
        hdr.addView(title, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        val closeCard = TextView(context).apply {
            text = "Done"
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setTextColor(accentArgb)
            setPadding(dp(8), dp(4), dp(4), dp(4))
            setOnClickListener {
                showManagePanel = false
                rebuildUi()
                onRequestBarRelayout(false, null)
            }
        }
        hdr.addView(closeCard)
        card.addView(hdr)

        // Live Notifications Preview (if any)
        if (notifs.isNotEmpty()) {
            val notifBox = LinearLayout(context).apply {
                orientation = VERTICAL
                setPadding(dp(12), dp(9), dp(12), dp(9))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpf(14f)
                    setColor(withAlpha(accentArgb, 28))
                }
            }
            notifs.take(3).forEach { n ->
                val line = listOf(n.title, n.text).filter { it.isNotBlank() }.joinToString(": ")
                if (line.isNotBlank()) {
                    notifBox.addView(TextView(context).apply {
                        text = line
                        textSize = 11.5f
                        maxLines = 2
                        setTextColor(textArgb)
                        setPadding(0, dp(2), 0, dp(2))
                    })
                }
            }
            val dismissBtn = TextView(context).apply {
                text = "Dismiss Alerts (${notifs.size})"
                textSize = 11f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                setTextColor(accentArgb)
                setPadding(0, dp(6), 0, 0)
                setOnClickListener {
                    onDismissAlerts(pkg)
                    rebuildUi()
                }
            }
            notifBox.addView(dismissBtn)
            card.addView(
                notifBox,
                LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
            )
        }

        // Launch Mode Selector Row: Pop-Up | Split | Full
        val modeLabel = TextView(context).apply {
            text = "WINDOW MODE"
            textSize = 10f
            letterSpacing = 0.08f
            setTextColor(subArgb)
            setPadding(0, 0, 0, dp(6))
        }
        card.addView(modeLabel)

        val modeRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
        }
        val modeShort = listOf(
            BubbleWindowLaunchMode.FREEFORM_POPUP to "Pop-Up",
            BubbleWindowLaunchMode.ADJACENT_SPLIT to "Split",
            BubbleWindowLaunchMode.FULL_SCREEN_SWITCH to "Full"
        )
        modeShort.forEachIndexed { i, (mode, name) ->
            val selected = mode == curMode
            val pill = TextView(context).apply {
                text = name
                textSize = 11.5f
                gravity = Gravity.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                setTextColor(if (selected) palette.onAccent.toArgb() else textArgb)
                setPadding(dp(8), dp(8), dp(8), dp(8))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpf(14f)
                    setColor(if (selected) accentArgb else withAlpha(subArgb, 38))
                }
                setOnClickListener {
                    onSelectLaunchMode(mode)
                    showManagePanel = false
                    rebuildUi()
                    onRequestBarRelayout(false, null)
                    onTapBubble(pkg)
                }
            }
            modeRow.addView(
                pill,
                LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (i < modeShort.lastIndex) marginEnd = dp(6)
                }
            )
        }
        card.addView(
            modeRow,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
        )

        // Developer Options freeform helper chip when freeform support isn't active
        if (!isFreeformSupported()) {
            val helper = TextView(context).apply {
                text = "Enable Pop-Up Windows (Developer Options) →"
                textSize = 11f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                setTextColor(accentArgb)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpf(12f)
                    setColor(withAlpha(accentArgb, 24))
                    setStroke(dp(1), withAlpha(accentArgb, 75))
                }
                setOnClickListener {
                    showManagePanel = false
                    rebuildUi()
                    onRequestBarRelayout(false, null)
                    onOpenFreeformSettings()
                }
            }
            card.addView(
                helper,
                LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) }
            )
        }

        // Bottom actions: Minimize Bar | Close & Stop App
        val bottomRow = LinearLayout(context).apply { orientation = HORIZONTAL }
        val minBtn = TextView(context).apply {
            text = "Hide Bar"
            textSize = 12f
            gravity = Gravity.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setTextColor(textArgb)
            setPadding(dp(10), dp(9), dp(10), dp(9))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpf(14f)
                setColor(withAlpha(subArgb, 36))
            }
            setOnClickListener {
                showManagePanel = false
                onHideBubbleBar()
            }
        }
        val closeAppBtn = TextView(context).apply {
            text = "✕ Close Bubble"
            textSize = 12f
            gravity = Gravity.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setTextColor(errorArgb)
            setPadding(dp(10), dp(9), dp(10), dp(9))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpf(14f)
                setColor(withAlpha(errorArgb, 34))
                setStroke(dp(1), withAlpha(errorArgb, 90))
            }
            setOnClickListener {
                showManagePanel = false
                onCloseBubble(pkg)
                rebuildUi()
                onRequestBarRelayout(false, null)
            }
        }
        bottomRow.addView(minBtn, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) })
        bottomRow.addView(closeAppBtn, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        card.addView(bottomRow)

        return FrameLayout(context).apply {
            addView(card, FrameLayout.LayoutParams(widthPx, FrameLayout.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun buildAddPickerPanel(
        palette: GlassPalette,
        bgArgb: Int,
        panelAlpha: Int,
        accentArgb: Int,
        textArgb: Int,
        subArgb: Int
    ): View {
        val widthPx = (resources.displayMetrics.widthPixels * 0.88f).roundToInt()
        val maxH = (resources.displayMetrics.heightPixels * 0.36f).roundToInt()
        val pinned = getBubblePackages().toSet()

        val card = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpf(22f)
                setColor(withAlpha(bgArgb, panelAlpha))
                setStroke(dp(1), withAlpha(accentArgb, 110))
            }
            elevation = dpf(12f)
        }

        val hdr = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        hdr.addView(TextView(context).apply {
            text = "Add App to Bubble Bar"
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setTextColor(textArgb)
        }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        hdr.addView(TextView(context).apply {
            text = "Close"
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setTextColor(accentArgb)
            setPadding(dp(8), dp(4), dp(4), dp(4))
            setOnClickListener {
                showAddPicker = false
                rebuildUi()
                onRequestBarRelayout(false, null)
            }
        })
        card.addView(hdr)

        val recent = getRecentPackages().filterNot { it in pinned }.map { it to loadAppLabel(it) }
        val others = loadAddableApps().filterNot { (p, _) -> p in pinned || recent.any { it.first == p } }
        val combined = (recent + others).take(16)

        val listCol = LinearLayout(context).apply { orientation = VERTICAL }
        combined.forEach { (pkg, name) ->
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(8), dp(8), dp(8))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpf(12f)
                    setColor(withAlpha(subArgb, 22))
                }
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    showAddPicker = false
                    onAddBubbleApp(pkg, name)
                    rebuildUi()
                    onRequestBarRelayout(false, null)
                }
            }
            val icon = ImageView(context).apply {
                val d = loadAppIcon(pkg)
                if (d != null) setImageDrawable(d)
                else setImageResource(android.R.drawable.sym_def_app_icon)
            }
            row.addView(icon, LayoutParams(dp(26), dp(26)))
            row.addView(TextView(context).apply {
                text = name
                textSize = 13f
                setTextColor(textArgb)
                setPadding(dp(10), 0, 0, 0)
            }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            row.addView(TextView(context).apply {
                text = "+ Add"
                textSize = 11f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                setTextColor(accentArgb)
            })
            listCol.addView(
                row,
                LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) }
            )
        }

        if (combined.isEmpty()) {
            listCol.addView(TextView(context).apply {
                text = "All recent apps are already pinned."
                textSize = 12f
                setTextColor(subArgb)
                setPadding(dp(8), dp(12), dp(8), dp(12))
            })
        }

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(listCol)
        }
        card.addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, maxH.coerceAtMost(dp(260))))

        return FrameLayout(context).apply {
            addView(card, FrameLayout.LayoutParams(widthPx, FrameLayout.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }
}
