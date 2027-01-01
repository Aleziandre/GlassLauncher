package com.glasslauncher.app.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import com.glasslauncher.app.ui.theme.GlassPalette
import kotlin.math.roundToInt

/**
 * Theme-matched frosted context menu overlay triggered by pressing and holding
 * any recent app in the floating Recent Apps Dial or any bubble in the Native Bubble Bar.
 */
@SuppressLint("ViewConstructor")
class RecentAppOptionsOverlayView(
    context: Context,
    private val appLabel: String,
    private val appIcon: Drawable?,
    private val palette: GlassPalette,
    private val dialOpacity: Float,
    private val animationSpeed: Float = 1.0f,
    private val reducedMotion: Boolean = false,
    private val onCloseApp: (goHomeFirst: Boolean) -> Unit,
    private val onOpenAsBubble: () -> Unit,
    private val onAppInfo: () -> Unit,
    private val onClearAllRecents: () -> Unit,
    private val onDismiss: () -> Unit
) : FrameLayout(context) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Int): Int = (v * density).roundToInt()
    private fun dpf(v: Float): Float = v * density

    private val cardView: LinearLayout
    private var isClosing = false

    init {
        val op = dialOpacity.coerceIn(0.15f, 1.0f)
        val scrimArgb = palette.scrimColor.toArgb()
        val scrimAlpha = (Color.alpha(scrimArgb) * (0.28f + op * 0.56f)).roundToInt().coerceIn(45, 210)
        setBackgroundColor(withAlpha(scrimArgb, scrimAlpha))
        isClickable = true
        isFocusable = true
        setOnClickListener { animateOut(onDismiss) }

        val cardBgArgb = palette.dialogBaseTint.toArgb()
        val accentArgb = palette.accent.toArgb()
        val primaryTextArgb = palette.primaryTextOnCard.toArgb()
        val secondaryTextArgb = palette.secondaryTextOnCard.toArgb()
        val errorArgb = palette.error.toArgb()

        val cardAlpha = (84f + op * 164f).roundToInt().coerceIn(84, 248)

        cardView = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(16))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpf(24f)
                setColor(withAlpha(cardBgArgb, cardAlpha))
                setStroke(dp(1), withAlpha(accentArgb, 110))
            }
            elevation = dpf(14f)
            isClickable = true
        }

        // Header: App icon + App name + close X
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(12))
        }

        val iconImg = ImageView(context).apply {
            if (appIcon != null) setImageDrawable(appIcon)
            else setImageResource(android.R.drawable.sym_def_app_icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        header.addView(iconImg, LinearLayout.LayoutParams(dp(40), dp(40)))

        val titleCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
        }
        val titleView = TextView(context).apply {
            text = appLabel.ifBlank { "App Options" }
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setTextColor(primaryTextArgb)
            maxLines = 1
        }
        val subView = TextView(context).apply {
            text = "Recent app controls"
            textSize = 11.5f
            setTextColor(secondaryTextArgb)
        }
        titleCol.addView(titleView)
        titleCol.addView(subView)
        header.addView(titleCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val closeBtn = TextView(context).apply {
            text = "✕"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(secondaryTextArgb)
            setOnClickListener { animateOut(onDismiss) }
        }
        header.addView(closeBtn, LinearLayout.LayoutParams(dp(34), dp(34)))
        cardView.addView(header)

        // Divider
        val divider = android.view.View(context).apply {
            setBackgroundColor(withAlpha(secondaryTextArgb, 50))
        }
        cardView.addView(
            divider,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                bottomMargin = dp(10)
            }
        )

        fun addActionPill(
            glyph: String,
            label: String,
            subtitle: String? = null,
            tintArgb: Int = primaryTextArgb,
            pillBgArgb: Int = withAlpha(secondaryTextArgb, 30),
            strokeArgb: Int = withAlpha(accentArgb, 40),
            onClick: () -> Unit
        ) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(11), dp(14), dp(11))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpf(14f)
                    setColor(pillBgArgb)
                    setStroke(dp(1), strokeArgb)
                }
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    animateOut(onClick)
                }
            }

            val glyphView = TextView(context).apply {
                text = glyph
                textSize = 14f
                gravity = Gravity.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                setTextColor(tintArgb)
            }
            row.addView(glyphView, LinearLayout.LayoutParams(dp(26), LinearLayout.LayoutParams.WRAP_CONTENT))

            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(8), 0, 0, 0)
            }
            val lbl = TextView(context).apply {
                text = label
                textSize = 13.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                setTextColor(tintArgb)
            }
            col.addView(lbl)
            if (!subtitle.isNullOrBlank()) {
                val sub = TextView(context).apply {
                    text = subtitle
                    textSize = 11f
                    setTextColor(withAlpha(primaryTextArgb, 180))
                }
                col.addView(sub)
            }
            row.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

            cardView.addView(
                row,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            )
        }

        addActionPill(
            glyph = "✕",
            label = "Close App",
            subtitle = "Stop background process & remove from recents",
            tintArgb = errorArgb,
            pillBgArgb = withAlpha(errorArgb, 36),
            strokeArgb = withAlpha(errorArgb, 95),
            onClick = { onCloseApp(false) }
        )

        addActionPill(
            glyph = "⌂",
            label = "Close App & Go Home",
            subtitle = "Return home, stop app & clear from recents",
            tintArgb = primaryTextArgb,
            onClick = { onCloseApp(true) }
        )

        addActionPill(
            glyph = "◎",
            label = "Open as Bubble Window",
            subtitle = "Pin to top bubble bar keeping current app visible",
            tintArgb = accentArgb,
            pillBgArgb = withAlpha(accentArgb, 32),
            strokeArgb = withAlpha(accentArgb, 85),
            onClick = onOpenAsBubble
        )

        addActionPill(
            glyph = "ⓘ",
            label = "App Info / Force Stop",
            subtitle = "System settings to force stop foreground tasks",
            tintArgb = primaryTextArgb,
            onClick = onAppInfo
        )

        addActionPill(
            glyph = "⌫",
            label = "Clear All Recent Apps",
            tintArgb = secondaryTextArgb,
            pillBgArgb = withAlpha(secondaryTextArgb, 22),
            strokeArgb = withAlpha(secondaryTextArgb, 45),
            onClick = onClearAllRecents
        )

        val cardParams = LayoutParams(
            (resources.displayMetrics.widthPixels * 0.86f).roundToInt(),
            LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        addView(cardView, cardParams)

        // Fluid pop-in entrance
        if (!reducedMotion) {
            alpha = 0f
            cardView.scaleX = 0.86f
            cardView.scaleY = 0.86f
            val d = (220f / animationSpeed.coerceIn(0.45f, 2.2f)).toLong().coerceIn(80L, 460L)
            animate().alpha(1f).setDuration(d).start()
            cardView.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(d)
                .setInterpolator(OvershootInterpolator(1.08f))
                .start()
        }
    }

    private fun animateOut(after: () -> Unit) {
        if (isClosing) return
        isClosing = true
        if (reducedMotion) {
            after()
            return
        }
        val d = (140f / animationSpeed.coerceIn(0.45f, 2.2f)).toLong().coerceIn(60L, 260L)
        animate().alpha(0f).setDuration(d).withEndAction { after() }.start()
        cardView.animate().scaleX(0.92f).scaleY(0.92f).setDuration(d).start()
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }
}
