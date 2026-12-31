package com.glasslauncher.app.ui.screens

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.glasslauncher.app.data.AppAlignment
import com.glasslauncher.app.data.BuiltInWidgetType
import com.glasslauncher.app.data.LauncherSettings
import com.glasslauncher.app.data.WidgetGridPlacement
import com.glasslauncher.app.ui.components.BrightnessWidget
import com.glasslauncher.app.ui.components.CustomLauncherClock
import com.glasslauncher.app.ui.components.VolumeKnobWidget
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import com.glasslauncher.app.viewmodel.LauncherViewModel
import kotlin.math.roundToInt

private const val GRID_COLUMNS = LauncherViewModel.GRID_COLS
private const val GRID_ROWS = LauncherViewModel.GRID_MAX_ROWS

/**
 * 4-Column Movable & Side-by-Side Resizable Grid Widget Canvas.
 * Widgets are cardless by default, can sit side-by-side in any grid cells,
 * and can be dragged to move or resized via edge/corner handles in Edit Grid mode.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun WidgetsPanel(
    settings: LauncherSettings,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    onToggleBuiltInWidget: (BuiltInWidgetType) -> Unit,
    onPickSystemWidget: () -> Unit,
    onRemoveSystemWidget: (Int) -> Unit,
    onMoveOrResizeWidget: (widgetKey: String, col: Int, row: Int, colSpan: Int, rowSpan: Int) -> Unit,
    onBackToApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val ink = palette.wallpaperOverlayText
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    var isEditing by remember { mutableStateOf(false) }

    // Active drag/resize preview ghost cell
    var ghostPlacement by remember { mutableStateOf<WidgetGridPlacement?>(null) }

    val activeEntries: List<Pair<String, WidgetGridPlacement>> = remember(
        settings.enabledBuiltInWidgets,
        settings.hostedAppWidgetIds,
        settings.widgetPlacements
    ) {
        val result = mutableListOf<Pair<String, WidgetGridPlacement>>()
        settings.enabledBuiltInWidgets.forEachIndexed { idx, type ->
            val key = "builtin_${type.name}"
            val placement = settings.widgetPlacements[key] ?: WidgetGridPlacement(
                widgetKey = key,
                col = (idx % 2) * 2,
                row = (idx / 2) * 2,
                colSpan = if (type == BuiltInWidgetType.CLOCK_WIDGET) 4 else 2,
                rowSpan = 2
            )
            result.add(key to placement)
        }
        settings.hostedAppWidgetIds.forEachIndexed { idx, id ->
            val key = "hosted_$id"
            val placement = settings.widgetPlacements[key] ?: WidgetGridPlacement(
                widgetKey = key,
                col = (idx % 2) * 2,
                row = 4 + (idx / 2) * 2,
                colSpan = 2,
                rowSpan = 2
            )
            result.add(key to placement)
        }
        result
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Minimal Monochrome Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Widgets",
                style = MaterialTheme.typography.headlineMedium,
                color = ink
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isEditing) palette.accent else ink.copy(alpha = 0.12f))
                        .border(0.75.dp, ink.copy(alpha = 0.28f), CircleShape)
                        .clickable { isEditing = !isEditing }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit grid",
                            tint = if (isEditing) palette.onAccent else ink,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isEditing) "Done" else "Edit Grid",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isEditing) palette.onAccent else ink
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ink.copy(alpha = 0.10f))
                        .border(0.75.dp, ink.copy(alpha = 0.22f), CircleShape)
                        .clickable(onClick = onBackToApps)
                        .padding(horizontal = 11.dp, vertical = 7.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Apps",
                            style = MaterialTheme.typography.labelSmall,
                            color = ink
                        )
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = "Back to apps",
                            tint = ink,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // Widget Picker & Instructions Bar in Edit Grid Mode
        if (isEditing) {
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                baseTint = palette.dialogBaseTint,
                opacity = 0.94f,
                cornerRadiusHint = 20.dp
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Drag any widget to place it next to another · Drag corners to resize on the 4-col grid",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryTextOnCard
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BuiltInWidgetType.entries.forEach { widgetType ->
                            val enabled = widgetType in settings.enabledBuiltInWidgets
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (enabled) palette.accent
                                        else palette.secondaryTextOnCard.copy(alpha = 0.15f)
                                    )
                                    .clickable { onToggleBuiltInWidget(widgetType) }
                                    .padding(horizontal = 11.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = widgetType.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (enabled) palette.onAccent else palette.primaryTextOnCard
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accent.copy(alpha = 0.14f))
                            .clickable(onClick = onPickSystemWidget)
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add Android App Widget",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryTextOnCard
                        )
                    }
                }
            }
        }

        // Scrollable 4-Column Interactive Grid Canvas
        val visibleRows = remember(activeEntries, isEditing) {
            val maxUsedRow = activeEntries.maxOfOrNull { it.second.row + it.second.rowSpan } ?: 4
            if (isEditing) (maxUsedRow + 3).coerceIn(7, GRID_ROWS) else (maxUsedRow + 1).coerceIn(5, GRID_ROWS)
        }
        val rowHeightDp = 84.dp
        val cellGapDp = 10.dp

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState(), enabled = !isEditing || ghostPlacement == null)
        ) {
            val totalWidthDp = maxWidth
            val colWidthDp = (totalWidthDp - cellGapDp * (GRID_COLUMNS - 1)) / GRID_COLUMNS
            val colPitchPx = with(density) { (colWidthDp + cellGapDp).toPx() }.coerceAtLeast(1f)
            val rowPitchPx = with(density) { (rowHeightDp + cellGapDp).toPx() }.coerceAtLeast(1f)
            val canvasHeightDp = rowHeightDp * visibleRows + cellGapDp * (visibleRows - 1)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(canvasHeightDp)
            ) {
                // Dotted hairline grid guidelines visible during Edit Mode
                if (isEditing) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val gapPx = cellGapDp.toPx()
                        val wCell = (size.width - gapPx * (GRID_COLUMNS - 1)) / GRID_COLUMNS
                        val hCell = rowHeightDp.toPx()
                        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                        for (r in 0 until visibleRows) {
                            for (c in 0 until GRID_COLUMNS) {
                                val x = c * (wCell + gapPx)
                                val y = r * (hCell + gapPx)
                                drawRoundRect(
                                    color = ink.copy(alpha = 0.16f),
                                    topLeft = Offset(x, y),
                                    size = Size(wCell, hCell),
                                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                                    style = Stroke(width = 1.dp.toPx(), pathEffect = dash)
                                )
                            }
                        }
                    }
                }

                // Live target snap highlight when moving or resizing
                ghostPlacement?.let { ghost ->
                    val gx = (colWidthDp + cellGapDp) * ghost.col
                    val gy = (rowHeightDp + cellGapDp) * ghost.row
                    val gw = colWidthDp * ghost.colSpan + cellGapDp * (ghost.colSpan - 1)
                    val gh = rowHeightDp * ghost.rowSpan + cellGapDp * (ghost.rowSpan - 1)

                    Box(
                        modifier = Modifier
                            .offset(x = gx, y = gy)
                            .width(gw)
                            .height(gh)
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.accent.copy(alpha = 0.18f))
                            .border(1.5.dp, palette.accent.copy(alpha = 0.85f), RoundedCornerShape(18.dp))
                    )
                }

                // Render every grid widget
                activeEntries.forEach { (widgetKey, placement) ->
                    var dragOffsetX by remember(widgetKey, placement) { mutableFloatStateOf(0f) }
                    var dragOffsetY by remember(widgetKey, placement) { mutableFloatStateOf(0f) }
                    var resizeDeltaX by remember(widgetKey, placement) { mutableFloatStateOf(0f) }
                    var resizeDeltaY by remember(widgetKey, placement) { mutableFloatStateOf(0f) }
                    var isDraggingThis by remember(widgetKey) { mutableStateOf(false) }

                    val baseX = (colWidthDp + cellGapDp) * placement.col
                    val baseY = (rowHeightDp + cellGapDp) * placement.row
                    val baseW = colWidthDp * placement.colSpan + cellGapDp * (placement.colSpan - 1)
                    val baseH = rowHeightDp * placement.rowSpan + cellGapDp * (placement.rowSpan - 1)

                    val liveW = (baseW + with(density) { resizeDeltaX.toDp() }).coerceAtLeast(colWidthDp)
                    val liveH = (baseH + with(density) { resizeDeltaY.toDp() }).coerceAtLeast(rowHeightDp)

                    Box(
                        modifier = Modifier
                            .zIndex(if (isDraggingThis) 10f else 1f)
                            .offset {
                                IntOffset(
                                    x = (with(density) { baseX.toPx() } + dragOffsetX).roundToInt(),
                                    y = (with(density) { baseY.toPx() } + dragOffsetY).roundToInt()
                                )
                            }
                            .width(liveW)
                            .height(liveH)
                            .then(
                                if (isEditing) {
                                    Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .border(
                                            width = 1.25.dp,
                                            color = ink.copy(alpha = if (isDraggingThis) 0.95f else 0.45f),
                                            shape = RoundedCornerShape(18.dp)
                                        )
                                        .background(ink.copy(alpha = if (isDraggingThis) 0.14f else 0.06f))
                                        .pointerInput(widgetKey, placement, colPitchPx, rowPitchPx) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    isDraggingThis = true
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    ghostPlacement = placement
                                                },
                                                onDragEnd = {
                                                    val dCol = (dragOffsetX / colPitchPx).roundToInt()
                                                    val dRow = (dragOffsetY / rowPitchPx).roundToInt()
                                                    val newCol = (placement.col + dCol).coerceIn(0, GRID_COLUMNS - placement.colSpan)
                                                    val newRow = (placement.row + dRow).coerceIn(0, GRID_ROWS - placement.rowSpan)
                                                    dragOffsetX = 0f
                                                    dragOffsetY = 0f
                                                    isDraggingThis = false
                                                    ghostPlacement = null
                                                    onMoveOrResizeWidget(widgetKey, newCol, newRow, placement.colSpan, placement.rowSpan)
                                                },
                                                onDragCancel = {
                                                    dragOffsetX = 0f
                                                    dragOffsetY = 0f
                                                    isDraggingThis = false
                                                    ghostPlacement = null
                                                }
                                            ) { change, dragAmount ->
                                                change.consume()
                                                dragOffsetX += dragAmount.x
                                                dragOffsetY += dragAmount.y
                                                val dCol = (dragOffsetX / colPitchPx).roundToInt()
                                                val dRow = (dragOffsetY / rowPitchPx).roundToInt()
                                                ghostPlacement = placement.copy(
                                                    col = (placement.col + dCol).coerceIn(0, GRID_COLUMNS - placement.colSpan),
                                                    row = (placement.row + dRow).coerceIn(0, GRID_ROWS - placement.rowSpan)
                                                )
                                            }
                                        }
                                } else {
                                    Modifier.combinedClickable(
                                        onClick = {},
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            isEditing = true
                                        }
                                    )
                                }
                            )
                    ) {
                        // Widget content — cardless directly over theme backdrop / wallpaper
                        when {
                            widgetKey.startsWith("builtin_") -> {
                                val enumName = widgetKey.removePrefix("builtin_")
                                val builtIn = runCatching { BuiltInWidgetType.valueOf(enumName) }.getOrNull()
                                when (builtIn) {
                                    BuiltInWidgetType.VOLUME_KNOB -> VolumeKnobWidget(interactive = !isEditing)
                                    BuiltInWidgetType.BRIGHTNESS_BAR -> BrightnessWidget(interactive = !isEditing)
                                    BuiltInWidgetType.CLOCK_WIDGET -> {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val autoScale = (liveW.value / 320f).coerceIn(0.60f, 1.15f)
                                            CustomLauncherClock(
                                                clockStyle = settings.clockStyle,
                                                clockScale = settings.clockScale * autoScale,
                                                alignment = AppAlignment.CENTER,
                                                showBattery = settings.showBatteryInClock,
                                                fontStyle = settings.fontStyle,
                                                textColor = ink
                                            )
                                        }
                                    }
                                    BuiltInWidgetType.BATTERY_STATUS -> CardlessBatteryGridWidget()
                                    BuiltInWidgetType.QUICK_FOCUS -> CardlessFocusGridWidget(interactive = !isEditing)
                                    null -> Unit
                                }
                            }

                            widgetKey.startsWith("hosted_") -> {
                                val id = widgetKey.removePrefix("hosted_").toIntOrNull()
                                if (id != null) {
                                    CardlessHostedAndroidWidget(
                                        widgetId = id,
                                        widthDp = liveW.value,
                                        heightDp = liveH.value,
                                        appWidgetHost = appWidgetHost,
                                        appWidgetManager = appWidgetManager
                                    )
                                }
                            }
                        }

                        // Edit Grid Overlays: Move indicator, Remove button, Corner Resize handle
                        if (isEditing) {
                            Icon(
                                imageVector = Icons.Outlined.DragIndicator,
                                contentDescription = "Drag to move",
                                tint = ink.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                                    .size(18.dp)
                            )

                            IconButton(
                                onClick = {
                                    if (widgetKey.startsWith("builtin_")) {
                                        runCatching {
                                            BuiltInWidgetType.valueOf(widgetKey.removePrefix("builtin_"))
                                        }.getOrNull()?.let(onToggleBuiltInWidget)
                                    } else {
                                        widgetKey.removePrefix("hosted_").toIntOrNull()?.let(onRemoveSystemWidget)
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(3.dp)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(palette.dialogBaseTint.copy(alpha = 0.92f))
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Remove widget",
                                    tint = palette.error,
                                    modifier = Modifier.size(15.dp)
                                )
                            }

                            // Bottom-right grid cell resize handle
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent)
                                    .pointerInput(widgetKey, placement, colPitchPx, rowPitchPx) {
                                        detectDragGestures(
                                            onDragStart = {
                                                isDraggingThis = true
                                                ghostPlacement = placement
                                            },
                                            onDragEnd = {
                                                val dCols = (resizeDeltaX / colPitchPx).roundToInt()
                                                val dRows = (resizeDeltaY / rowPitchPx).roundToInt()
                                                val newColSpan = (placement.colSpan + dCols).coerceIn(1, GRID_COLUMNS - placement.col)
                                                val newRowSpan = (placement.rowSpan + dRows).coerceIn(1, 5)
                                                resizeDeltaX = 0f
                                                resizeDeltaY = 0f
                                                isDraggingThis = false
                                                ghostPlacement = null
                                                onMoveOrResizeWidget(widgetKey, placement.col, placement.row, newColSpan, newRowSpan)
                                            },
                                            onDragCancel = {
                                                resizeDeltaX = 0f
                                                resizeDeltaY = 0f
                                                isDraggingThis = false
                                                ghostPlacement = null
                                            }
                                        ) { change, dragAmount ->
                                            change.consume()
                                            resizeDeltaX += dragAmount.x
                                            resizeDeltaY += dragAmount.y
                                            val dCols = (resizeDeltaX / colPitchPx).roundToInt()
                                            val dRows = (resizeDeltaY / rowPitchPx).roundToInt()
                                            ghostPlacement = placement.copy(
                                                colSpan = (placement.colSpan + dCols).coerceIn(1, GRID_COLUMNS - placement.col),
                                                rowSpan = (placement.rowSpan + dRows).coerceIn(1, 5)
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.OpenInFull,
                                    contentDescription = "Resize widget on grid",
                                    tint = palette.onAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CardlessBatteryGridWidget() {
    val palette = LocalGlassPalette.current
    val ink = palette.wallpaperOverlayText
    val context = LocalContext.current
    val batteryInfo = remember { readBatteryStatus(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (batteryInfo.second) {
                    Icons.Outlined.BatteryChargingFull
                } else {
                    Icons.Outlined.BatteryStd
                },
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "${batteryInfo.first}%",
                style = MaterialTheme.typography.titleMedium,
                color = ink
            )
        }
        Text(
            text = if (batteryInfo.second) "Charging" else "Battery",
            style = MaterialTheme.typography.labelSmall,
            color = ink.copy(alpha = 0.72f)
        )
    }
}

@Composable
private fun CardlessFocusGridWidget(interactive: Boolean) {
    val palette = LocalGlassPalette.current
    val ink = palette.wallpaperOverlayText
    var sessions by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = interactive) { sessions++ }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.SelfImprovement,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "$sessions focus",
                style = MaterialTheme.typography.titleMedium,
                color = ink
            )
        }
        Text(
            text = "Tap to log",
            style = MaterialTheme.typography.labelSmall,
            color = ink.copy(alpha = 0.72f)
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
    val ink = LocalGlassPalette.current.wallpaperOverlayText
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
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Widget unavailable",
                style = MaterialTheme.typography.labelSmall,
                color = ink.copy(alpha = 0.7f)
            )
        }
    }
}

private fun updateHostViewSize(hostView: AppWidgetHostView, widthDp: Float, heightDp: Float) {
    val w = widthDp.toInt().coerceAtLeast(80)
    val h = heightDp.toInt().coerceAtLeast(72)
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hostView.updateAppWidgetSize(Bundle.EMPTY, listOf(SizeF(w.toFloat(), h.toFloat())))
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
