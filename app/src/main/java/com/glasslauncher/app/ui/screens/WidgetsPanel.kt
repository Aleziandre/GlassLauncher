package com.glasslauncher.app.ui.screens

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.util.SizeF
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.glasslauncher.app.data.BuiltInWidgetType
import com.glasslauncher.app.data.WidgetSizeSpec
import com.glasslauncher.app.ui.components.VolumeBrightnessWidgetCard
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetsPanel(
    enabledBuiltInWidgets: List<BuiltInWidgetType>,
    hostedAppWidgetIds: List<Int>,
    widgetSizes: Map<String, WidgetSizeSpec>,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    onToggleBuiltInWidget: (BuiltInWidgetType) -> Unit,
    onPickSystemWidget: () -> Unit,
    onRemoveSystemWidget: (Int) -> Unit,
    onResizeWidget: (widgetKey: String, widthFraction: Float, heightDp: Float) -> Unit,
    onBackToApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    var isEditing by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Widgets",
                style = MaterialTheme.typography.headlineMedium.copy(
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.5f),
                        offset = Offset(0f, 1.5f),
                        blurRadius = 6f
                    )
                ),
                color = palette.wallpaperOverlayText
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassSurface(
                    modifier = Modifier.clickable { isEditing = !isEditing },
                    shape = CircleShape,
                    baseTint = if (isEditing) palette.accent else palette.cardBaseTint,
                    opacity = if (isEditing) 0.90f else 0.72f,
                    cornerRadiusHint = 18.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit widgets",
                            tint = if (isEditing) palette.onAccent else palette.primaryTextOnCard,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isEditing) "Done" else "Resize / Edit",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isEditing) palette.onAccent else palette.primaryTextOnCard
                        )
                    }
                }

                GlassSurface(
                    modifier = Modifier.clickable(onClick = onBackToApps),
                    shape = CircleShape,
                    baseTint = palette.cardBaseTint,
                    opacity = 0.75f,
                    cornerRadiusHint = 18.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Apps",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primaryTextOnCard
                        )
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = "Back to apps",
                            tint = palette.primaryTextOnCard,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Widget Customization Bar when in Edit Mode
        if (isEditing) {
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                baseTint = palette.dialogBaseTint,
                opacity = 0.92f,
                cornerRadiusHint = 22.dp
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Drag handles on any widget to resize · Long-press any widget anytime",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryTextOnCard
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BuiltInWidgetType.entries.forEach { widgetType ->
                            val enabled = widgetType in enabledBuiltInWidgets
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (enabled) palette.accent
                                        else palette.secondaryTextOnCard.copy(alpha = 0.14f)
                                    )
                                    .clickable { onToggleBuiltInWidget(widgetType) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = widgetType.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (enabled) palette.onAccent else palette.primaryTextOnCard,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.accent.copy(alpha = 0.14f))
                            .clickable(onClick = onPickSystemWidget)
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = "Add Android App Widget",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryTextOnCard
                        )
                    }
                }
            }
        }

        // Cardless, Free-Form Resizable Widget Canvas
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(
                items = enabledBuiltInWidgets,
                key = { "builtin_${it.name}" }
            ) { widgetType ->
                val widgetKey = "builtin_${widgetType.name}"
                val defaultHeight = when (widgetType) {
                    BuiltInWidgetType.VOLUME_BRIGHTNESS -> 148f
                    BuiltInWidgetType.CLOCK_SUMMARY -> 112f
                    BuiltInWidgetType.BATTERY_STATUS -> 104f
                    BuiltInWidgetType.QUICK_FOCUS -> 108f
                }
                val sizeSpec = widgetSizes[widgetKey] ?: WidgetSizeSpec(1.0f, defaultHeight)

                FreeFormResizableWidget(
                    widgetKey = widgetKey,
                    sizeSpec = sizeSpec,
                    isEditing = isEditing,
                    onEnterEditMode = { isEditing = true },
                    onRemove = { onToggleBuiltInWidget(widgetType) },
                    onSizeCommitted = { w, h -> onResizeWidget(widgetKey, w, h) }
                ) { _, _ ->
                    when (widgetType) {
                        BuiltInWidgetType.VOLUME_BRIGHTNESS -> VolumeBrightnessWidgetCard()
                        BuiltInWidgetType.CLOCK_SUMMARY -> CardlessClockWidget()
                        BuiltInWidgetType.BATTERY_STATUS -> CardlessBatteryWidget()
                        BuiltInWidgetType.QUICK_FOCUS -> CardlessFocusWidget(isEditing = isEditing)
                    }
                }
            }

            // Real Hosted Android AppWidgets — NO card behind them, free-form resizable!
            items(
                items = hostedAppWidgetIds,
                key = { "hosted_$it" }
            ) { widgetId ->
                val widgetKey = "hosted_$widgetId"
                val context = LocalContext.current
                val providerInfo = remember(widgetId) { appWidgetManager.getAppWidgetInfo(widgetId) }
                val defaultHeight = remember(providerInfo) {
                    val h = providerInfo?.minHeight?.div(context.resources.displayMetrics.density) ?: 160f
                    h.coerceIn(110f, 340f)
                }
                val sizeSpec = widgetSizes[widgetKey] ?: WidgetSizeSpec(1.0f, defaultHeight)

                FreeFormResizableWidget(
                    widgetKey = widgetKey,
                    sizeSpec = sizeSpec,
                    isEditing = isEditing,
                    onEnterEditMode = { isEditing = true },
                    onRemove = { onRemoveSystemWidget(widgetId) },
                    onSizeCommitted = { w, h -> onResizeWidget(widgetKey, w, h) }
                ) { widthDp, heightDp ->
                    CardlessHostedAndroidWidget(
                        widgetId = widgetId,
                        widthDp = widthDp,
                        heightDp = heightDp,
                        appWidgetHost = appWidgetHost,
                        appWidgetManager = appWidgetManager
                    )
                }
            }

            if (enabledBuiltInWidgets.isEmpty() && hostedAppWidgetIds.isEmpty()) {
                item(key = "empty_widgets") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isEditing = true }
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No widgets added",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "Tap Resize / Edit to add free-form Android or quick-control widgets.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Free-form, cardless wrapper that renders widgets directly over the wallpaper.
 * Long-pressing or entering Edit mode reveals Android-style resize handles
 * (right edge, bottom edge, and bottom-right corner) plus a remove button.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FreeFormResizableWidget(
    widgetKey: String,
    sizeSpec: WidgetSizeSpec,
    isEditing: Boolean,
    onEnterEditMode: () -> Unit,
    onRemove: () -> Unit,
    onSizeCommitted: (widthFraction: Float, heightDp: Float) -> Unit,
    content: @Composable (widthDp: Float, heightDp: Float) -> Unit
) {
    val palette = LocalGlassPalette.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    var currentWidthFraction by remember(widgetKey, sizeSpec.widthFraction) {
        mutableFloatStateOf(sizeSpec.widthFraction)
    }
    var currentHeightDp by remember(widgetKey, sizeSpec.heightDp) {
        mutableFloatStateOf(sizeSpec.heightDp)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val maxWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val widgetWidthDp = (maxWidth.value * currentWidthFraction).coerceAtLeast(130f)

        Box(
            modifier = Modifier
                .width(widgetWidthDp.dp)
                .height(currentHeightDp.dp)
                .then(
                    if (isEditing) {
                        Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .border(
                                width = 1.5.dp,
                                color = Color.White.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .background(Color.White.copy(alpha = 0.08f))
                    } else {
                        Modifier.combinedClickable(
                            onClick = {},
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onEnterEditMode()
                            }
                        )
                    }
                )
        ) {
            content(widgetWidthDp, currentHeightDp)

            if (isEditing) {
                // Remove button (top-right)
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(palette.dialogBaseTint.copy(alpha = 0.90f))
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Remove widget",
                        tint = palette.error,
                        modifier = Modifier.size(16.dp)
                    )
                }

                // Right-edge width resize handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 2.dp)
                        .width(10.dp)
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f))
                        .pointerInput(widgetKey, maxWidthPx) {
                            detectDragGestures(
                                onDragEnd = { onSizeCommitted(currentWidthFraction, currentHeightDp) }
                            ) { change, dragAmount ->
                                change.consume()
                                currentWidthFraction = (currentWidthFraction + dragAmount.x / maxWidthPx)
                                    .coerceIn(0.45f, 1.0f)
                            }
                        }
                )

                // Bottom-edge height resize handle
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 2.dp)
                        .width(38.dp)
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f))
                        .pointerInput(widgetKey) {
                            detectDragGestures(
                                onDragEnd = { onSizeCommitted(currentWidthFraction, currentHeightDp) }
                            ) { change, dragAmount ->
                                change.consume()
                                val deltaDp = with(density) { dragAmount.y.toDp().value }
                                currentHeightDp = (currentHeightDp + deltaDp).coerceIn(96f, 480f)
                            }
                        }
                )

                // Bottom-right corner free-form diagonal resize handle
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(palette.accent)
                        .pointerInput(widgetKey, maxWidthPx) {
                            detectDragGestures(
                                onDragEnd = { onSizeCommitted(currentWidthFraction, currentHeightDp) }
                            ) { change, dragAmount ->
                                change.consume()
                                val deltaDpY = with(density) { dragAmount.y.toDp().value }
                                currentWidthFraction = (currentWidthFraction + dragAmount.x / maxWidthPx)
                                    .coerceIn(0.45f, 1.0f)
                                currentHeightDp = (currentHeightDp + deltaDpY).coerceIn(96f, 480f)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInFull,
                        contentDescription = "Resize widget",
                        tint = palette.onAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CardlessClockWidget() {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(15_000L)
        }
    }
    val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(now)
    val fullDate = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now)
    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.55f),
        offset = Offset(0f, 1.5f),
        blurRadius = 6f
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = fullDate,
                style = MaterialTheme.typography.bodyMedium.copy(shadow = textShadow),
                color = Color.White.copy(alpha = 0.92f)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = time,
            style = MaterialTheme.typography.displayLarge.copy(shadow = textShadow),
            color = Color.White
        )
    }
}

@Composable
private fun CardlessBatteryWidget() {
    val context = LocalContext.current
    val batteryInfo = remember { readBatteryStatus(context) }
    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.55f),
        offset = Offset(0f, 1.5f),
        blurRadius = 6f
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (batteryInfo.second) {
                    Icons.Outlined.BatteryChargingFull
                } else {
                    Icons.Outlined.BatteryStd
                },
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = "${batteryInfo.first}%",
                style = MaterialTheme.typography.headlineMedium.copy(shadow = textShadow),
                color = Color.White
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = if (batteryInfo.second) "Charging" else "On battery",
            style = MaterialTheme.typography.bodyMedium.copy(shadow = textShadow),
            color = Color.White.copy(alpha = 0.88f)
        )
    }
}

@Composable
private fun CardlessFocusWidget(isEditing: Boolean) {
    var sessions by remember { mutableIntStateOf(0) }
    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.55f),
        offset = Offset(0f, 1.5f),
        blurRadius = 6f
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = !isEditing) { sessions++ }
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.SelfImprovement,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "$sessions focus blocks",
                style = MaterialTheme.typography.headlineMedium.copy(shadow = textShadow),
                color = Color.White
            )
        }
        Text(
            text = "Tap to log a calm session",
            style = MaterialTheme.typography.bodyMedium.copy(shadow = textShadow),
            color = Color.White.copy(alpha = 0.85f)
        )
    }
}

@Composable
private fun CardlessHostedAndroidWidget(
    widgetId: Int,
    widthDp: Float,
    heightDp: Float,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager
) {
    val providerInfo = remember(widgetId) { appWidgetManager.getAppWidgetInfo(widgetId) }

    if (providerInfo != null) {
        AndroidView(
            factory = { ctx ->
                appWidgetHost.createView(ctx, widgetId, providerInfo).apply {
                    setAppWidget(widgetId, providerInfo)
                    updateHostViewSize(this, widthDp, heightDp)
                }
            },
            update = { hostView ->
                updateHostViewSize(hostView, widthDp, heightDp)
            },
            modifier = Modifier.fillMaxSize()
        )
    } else {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Widget unavailable",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f)
            )
        }
    }
}

private fun updateHostViewSize(hostView: AppWidgetHostView, widthDp: Float, heightDp: Float) {
    val w = widthDp.toInt().coerceAtLeast(100)
    val h = heightDp.toInt().coerceAtLeast(80)
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hostView.updateAppWidgetSize(android.os.Bundle.EMPTY, listOf(SizeF(w.toFloat(), h.toFloat())))
        } else {
            @Suppress("DEPRECATION")
            hostView.updateAppWidgetSize(null, w, h, w, h)
        }
    }
}

private fun readBatteryStatus(context: Context): Pair<Int, Boolean> {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL
    return pct to isCharging
}
