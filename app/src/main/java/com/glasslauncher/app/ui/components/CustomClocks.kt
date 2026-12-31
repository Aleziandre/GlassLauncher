package com.glasslauncher.app.ui.components

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glasslauncher.app.data.AppAlignment
import com.glasslauncher.app.data.ClockStyle
import com.glasslauncher.app.data.FontStyleOption
import com.glasslauncher.app.ui.theme.LocalFontStyle
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders any of the 5 adjustable Custom Clock Designs, used both on the Home screen,
 * inside the Widget Grid, and in the Theme Studio live preview cards.
 */
@Composable
fun CustomLauncherClock(
    clockStyle: ClockStyle,
    clockScale: Float = 1.0f,
    alignment: AppAlignment = AppAlignment.CENTER,
    showBattery: Boolean = true,
    fontStyle: FontStyleOption = LocalFontStyle.current,
    textColor: Color = LocalGlassPalette.current.wallpaperOverlayText,
    previewMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(Date()) }
    var batteryPct by remember { mutableIntStateOf(if (previewMode) 100 else readBatteryPct(context)) }

    if (!previewMode) {
        LaunchedEffect(Unit) {
            while (true) {
                now = Date()
                batteryPct = readBatteryPct(context)
                delay(15_000L)
            }
        }
    }

    val dayUpper = remember(now, previewMode) {
        if (previewMode) "THU" else SimpleDateFormat("EEE", Locale.getDefault()).format(now).uppercase()
    }
    val timeShort = remember(now, previewMode) {
        if (previewMode) "5:00" else SimpleDateFormat("h:mm", Locale.getDefault()).format(now)
    }
    val timeZeroPad = remember(now, previewMode) {
        if (previewMode) "05:00" else SimpleDateFormat("hh:mm", Locale.getDefault()).format(now)
    }
    val dateUpper = remember(now, previewMode) {
        if (previewMode) "AUG 30" else SimpleDateFormat("MMM d", Locale.getDefault()).format(now).uppercase()
    }
    val dateTitle = remember(now, previewMode) {
        if (previewMode) "Thu, Aug 30" else SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now)
    }

    val horizontalAlign = when (alignment) {
        AppAlignment.LEFT -> Alignment.Start
        AppAlignment.CENTER -> Alignment.CenterHorizontally
        AppAlignment.RIGHT -> Alignment.End
    }

    val family = when (fontStyle) {
        FontStyleOption.MONO_TECH -> FontFamily.Monospace
        FontStyleOption.EDITORIAL_SERIF -> FontFamily.Serif
        else -> FontFamily.SansSerif
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = horizontalAlign
    ) {
        when (clockStyle) {
            ClockStyle.SPLIT_DAY -> {
                // Exact Image 1 architectural split-day clock:
                // Giant thin uppercase weekday ("THU") cleanly sliced horizontally by "5:00   AUG 30   100%"
                val bigSize = (64f * clockScale).sp
                val stripSize = (12.5f * clockScale).sp
                val letterTrack = (10f * clockScale).sp

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(vertical = (4f * clockScale).dp)
                ) {
                    // Draw top 38% and bottom 38% of giant day text, carving out a clean center band!
                    Text(
                        text = dayUpper,
                        fontFamily = family,
                        fontWeight = FontWeight.ExtraLight,
                        fontSize = bigSize,
                        letterSpacing = letterTrack,
                        lineHeight = bigSize,
                        color = textColor,
                        modifier = Modifier.drawWithContent {
                            val topBandEnd = size.height * 0.36f
                            val bottomBandStart = size.height * 0.64f
                            clipRect(top = 0f, bottom = topBandEnd) {
                                this@drawWithContent.drawContent()
                            }
                            clipRect(top = bottomBandStart, bottom = size.height) {
                                this@drawWithContent.drawContent()
                            }
                        }
                    )

                    // Center strip running cleanly through the sliced gap
                    Row(
                        horizontalArrangement = Arrangement.spacedBy((22f * clockScale).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = timeShort,
                            fontFamily = family,
                            fontWeight = FontWeight.Normal,
                            fontSize = stripSize,
                            letterSpacing = (1.5f * clockScale).sp,
                            color = textColor.copy(alpha = 0.94f)
                        )
                        Text(
                            text = dateUpper,
                            fontFamily = family,
                            fontWeight = FontWeight.Medium,
                            fontSize = stripSize,
                            letterSpacing = (2.0f * clockScale).sp,
                            color = textColor.copy(alpha = 0.96f)
                        )
                        if (showBattery) {
                            Text(
                                text = "$batteryPct%",
                                fontFamily = family,
                                fontWeight = FontWeight.Normal,
                                fontSize = stripSize,
                                letterSpacing = (1.2f * clockScale).sp,
                                color = textColor.copy(alpha = 0.92f)
                            )
                        }
                    }
                }
            }

            ClockStyle.MINIMAL_CLASSIC -> {
                // Image 2 inspired: clean minimal time + subtle date & battery line
                Text(
                    text = timeShort,
                    fontFamily = family,
                    fontWeight = FontWeight.Medium,
                    fontSize = (40f * clockScale).sp,
                    letterSpacing = (2f * clockScale).sp,
                    color = textColor
                )
                Spacer(modifier = Modifier.height((2f * clockScale).dp))
                Text(
                    text = if (showBattery) "$dateTitle  $batteryPct%" else dateTitle,
                    fontFamily = family,
                    fontWeight = FontWeight.Normal,
                    fontSize = (12.5f * clockScale).sp,
                    letterSpacing = (0.6f * clockScale).sp,
                    color = textColor.copy(alpha = 0.85f)
                )
            }

            ClockStyle.CHUNKY_RETRO -> {
                // Image 3 inspired: chunky bold geometric display digits
                Text(
                    text = timeZeroPad,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Black,
                    fontSize = (46f * clockScale).sp,
                    letterSpacing = (-2.2f * clockScale).sp,
                    color = textColor
                )
                Spacer(modifier = Modifier.height((2f * clockScale).dp))
                Text(
                    text = if (showBattery) "$dateTitle  $batteryPct%" else dateTitle,
                    fontFamily = family,
                    fontWeight = FontWeight.Medium,
                    fontSize = (12.5f * clockScale).sp,
                    letterSpacing = (0.4f * clockScale).sp,
                    color = textColor.copy(alpha = 0.92f)
                )
            }

            ClockStyle.STACKED_ARCH -> {
                // Tall stacked hours over minutes architectural clock
                val parts = timeZeroPad.split(":")
                val hr = parts.getOrElse(0) { "05" }
                val min = parts.getOrElse(1) { "00" }
                Column(horizontalAlignment = horizontalAlign) {
                    Text(
                        text = hr,
                        fontFamily = family,
                        fontWeight = FontWeight.ExtraLight,
                        fontSize = (48f * clockScale).sp,
                        lineHeight = (44f * clockScale).sp,
                        color = textColor
                    )
                    Text(
                        text = min,
                        fontFamily = family,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (48f * clockScale).sp,
                        lineHeight = (44f * clockScale).sp,
                        color = textColor.copy(alpha = 0.86f)
                    )
                    Spacer(modifier = Modifier.height((4f * clockScale).dp))
                    Text(
                        text = if (showBattery) "$dayUpper · $dateUpper · $batteryPct%" else "$dayUpper · $dateUpper",
                        fontFamily = family,
                        fontWeight = FontWeight.Normal,
                        fontSize = (11f * clockScale).sp,
                        letterSpacing = (1.6f * clockScale).sp,
                        color = textColor.copy(alpha = 0.78f)
                    )
                }
            }

            ClockStyle.ANALOG_HAIRLINE -> {
                val cal = Calendar.getInstance().apply { time = now }
                val hours = if (previewMode) 5 else cal.get(Calendar.HOUR)
                val minutes = if (previewMode) 0 else cal.get(Calendar.MINUTE)
                val dialSize = (78f * clockScale).dp

                Column(
                    horizontalAlignment = horizontalAlign,
                    verticalArrangement = Arrangement.spacedBy((6f * clockScale).dp)
                ) {
                    Canvas(modifier = Modifier.size(dialSize)) {
                        val radius = size.minDimension / 2f
                        val c = Offset(size.width / 2f, size.height / 2f)

                        // Outer hairline ring
                        drawCircle(
                            color = textColor.copy(alpha = 0.55f),
                            radius = radius - 2f,
                            center = c,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx())
                        )

                        // 12 minimalist tick dots
                        for (i in 0 until 12) {
                            val angle = Math.toRadians((i * 30.0) - 90.0)
                            val r1 = radius - 8.dp.toPx()
                            val r2 = radius - 3.dp.toPx()
                            drawLine(
                                color = textColor.copy(alpha = if (i % 3 == 0) 0.9f else 0.4f),
                                start = Offset(c.x + (r1 * cos(angle)).toFloat(), c.y + (r1 * sin(angle)).toFloat()),
                                end = Offset(c.x + (r2 * cos(angle)).toFloat(), c.y + (r2 * sin(angle)).toFloat()),
                                strokeWidth = if (i % 3 == 0) 1.8.dp.toPx() else 1.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        // Hour hand
                        val hourAngle = Math.toRadians(((hours % 12 + minutes / 60.0) * 30.0) - 90.0)
                        val hourLen = radius * 0.48f
                        drawLine(
                            color = textColor,
                            start = c,
                            end = Offset(
                                c.x + (hourLen * cos(hourAngle)).toFloat(),
                                c.y + (hourLen * sin(hourAngle)).toFloat()
                            ),
                            strokeWidth = 2.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        // Minute hand
                        val minAngle = Math.toRadians((minutes * 6.0) - 90.0)
                        val minLen = radius * 0.72f
                        drawLine(
                            color = textColor.copy(alpha = 0.9f),
                            start = c,
                            end = Offset(
                                c.x + (minLen * cos(minAngle)).toFloat(),
                                c.y + (minLen * sin(minAngle)).toFloat()
                            ),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        // Center pivot
                        drawCircle(color = textColor, radius = 2.6.dp.toPx(), center = c)
                    }

                    Text(
                        text = if (showBattery) "$dayUpper $dateUpper · $batteryPct%" else "$dayUpper $dateUpper",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = family,
                        letterSpacing = 1.4.sp,
                        color = textColor.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

fun readBatteryPct(context: Context): Int {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    return if (level >= 0 && scale > 0) (level * 100) / scale else 100
}
