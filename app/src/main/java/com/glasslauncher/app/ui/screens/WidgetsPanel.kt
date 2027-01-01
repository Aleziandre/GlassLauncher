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
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.VerticalAlignBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.glasslauncher.app.data.AppAlignment
import com.glasslauncher.app.data.BuiltInWidgetType
import com.glasslauncher.app.data.LauncherSettings
import com.glasslauncher.app.data.MediaPlaybackInfo
import com.glasslauncher.app.data.WidgetGridPlacement
import com.glasslauncher.app.ui.components.BrightnessWidget
import com.glasslauncher.app.ui.components.CustomLauncherClock
import com.glasslauncher.app.ui.components.MediaControlWidget
import com.glasslauncher.app.ui.components.VolumeKnobWidget
import com.glasslauncher.app.ui.components.triggerLauncherHaptic
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import com.glasslauncher.app.ui.theme.rememberSheetGlassOpacity
import com.glasslauncher.app.viewmodel.LauncherViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val GRID_COLUMNS = LauncherViewModel.GRID_COLS
private const val GRID_ROWS = LauncherViewModel.GRID_MAX_ROWS

/**
 * Infinite-feeling 4-Column Movable & Resizable Queue Grid Widget Canvas:
 * - Smooth vertical scrolling even in Edit mode (normal swipes scroll freely; drag via top-left handle
 *   or hold-and-drag on any widget, with auto-scrolling near viewport edges!).
 * - Queue-like live reflow: moving a widget above or below another cleanly shifts displaced widgets
 *   with smooth spring animations and zero overlaps.
 * - Virtually infinite vertical growth (120 rows) + "+ Top Space" to insert room above all widgets.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun WidgetsPanel(
    settings: LauncherSettings,
    mediaPlayback: MediaPlaybackInfo?,
    hasNotificationAccess: Boolean,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    onToggleBuiltInWidget: (BuiltInWidgetType) -> Unit,
    onPickSystemWidget: () -> Unit,
    onRemoveSystemWidget: (Int) -> Unit,
    onMoveOrResizeWidget: (widgetKey: String, col: Int, row: Int, colSpan: Int, rowSpan: Int) -> Unit,
    onInsertTopSpace: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaTogglePlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onBackToApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val ink = palette.wallpaperOverlayText
    val density = LocalDensity.current
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var isEditing by remember { mutableStateOf(false) }
    var showQuickToggles by remember { mutableStateOf(false) }
    var selectedWidgetKey by remember { mutableStateOf<String?>(null) }
    var draggingWidgetKey by remember { mutableStateOf<String?>(null) }
    var ghostPlacement by remember { mutableStateOf<WidgetGridPlacement?>(null) }
    var activeDragOffsetX by remember { mutableFloatStateOf(0f) }
    var activeDragOffsetY by remember { mutableFloatStateOf(0f) }
    var autoScrollVelocityPx by remember { mutableFloatStateOf(0f) }

    val basePlacementMap: Map<String, WidgetGridPlacement> = remember(
        settings.enabledBuiltInWidgets,
        settings.hostedAppWidgetIds,
        settings.widgetPlacements
    ) {
        LauncherViewModel.buildActivePlacementMap(settings)
    }

    // Live queue reflow preview while dragging/resizing so displaced widgets glide cleanly out of the way!
    val displayPlacementMap: Map<String, WidgetGridPlacement> = remember(
        basePlacementMap,
        draggingWidgetKey,
        ghostPlacement
    ) {
        val activeDragKey = draggingWidgetKey
        val ghost = ghostPlacement
        if (activeDragKey != null && ghost != null) {
            val oldP = basePlacementMap[activeDragKey]
            val others = basePlacementMap.filterKeys { it != activeDragKey }
            LauncherViewModel.reflowGridQueue(ghost, oldP, others)
        } else {
            basePlacementMap
        }
    }

    val activeEntries: List<Pair<String, WidgetGridPlacement>> = remember(displayPlacementMap) {
        displayPlacementMap.entries.map { it.key to it.value }
    }

    val selectedEntry = remember(selectedWidgetKey, basePlacementMap) {
        selectedWidgetKey?.let { k -> basePlacementMap[k]?.let { k to it } }
    }

    // Smooth edge auto-scroll while carrying a widget near the top or bottom of the viewport
    LaunchedEffect(draggingWidgetKey, autoScrollVelocityPx) {
        val vel = autoScrollVelocityPx
        if (draggingWidgetKey != null && vel != 0f) {
            while (draggingWidgetKey != null && autoScrollVelocityPx != 0f) {
                val prev = scrollState.value
                val target = (prev + autoScrollVelocityPx.roundToInt()).coerceIn(0, scrollState.maxValue)
                if (target != prev) {
                    scrollState.scrollTo(target)
                    activeDragOffsetY += (target - prev)
                }
                delay(16L)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .combinedClickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (isEditing && selectedWidgetKey != null) {
                        selectedWidgetKey = null
                    }
                },
                onLongClick = {
                    triggerLauncherHaptic(context, view, settings.hapticStrength, isHeavy = true)
                    isEditing = !isEditing
                    if (!isEditing) {
                        selectedWidgetKey = null
                        draggingWidgetKey = null
                        ghostPlacement = null
                    }
                }
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Minimal Header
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
                        .background(ink.copy(alpha = 0.12f))
                        .border(0.75.dp, ink.copy(alpha = 0.28f), CircleShape)
                        .clickable(onClick = onPickSystemWidget)
                        .padding(horizontal = 11.dp, vertical = 7.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Search and add widget",
                            tint = ink,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelSmall,
                            color = ink
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isEditing) palette.accent else ink.copy(alpha = 0.12f))
                        .border(0.75.dp, ink.copy(alpha = 0.28f), CircleShape)
                        .clickable {
                            isEditing = !isEditing
                            if (!isEditing) {
                                selectedWidgetKey = null
                                draggingWidgetKey = null
                                ghostPlacement = null
                            }
                        }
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
                            text = if (isEditing) "Done" else "Edit",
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
                        .padding(horizontal = 10.dp, vertical = 7.dp)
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

        // Compact Edit Mode Toolbar (keeps maximum vertical room for effortless scrolling!)
        if (isEditing) {
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                baseTint = palette.dialogBaseTint,
                opacity = rememberSheetGlassOpacity(),
                cornerRadiusHint = 18.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedEntry != null) {
                        val (selKey, selPlacement) = selectedEntry
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Col ${selPlacement.col + 1}, Row ${selPlacement.row + 1} (${selPlacement.colSpan}×${selPlacement.rowSpan})",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primaryTextOnCard
                            )
                            Text(
                                text = "Drag handle or hold widget to move",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryTextOnCard
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                AccessibleGridButton(Icons.AutoMirrored.Outlined.ArrowBack, "Move left") {
                                    triggerLauncherHaptic(context, view, settings.hapticStrength)
                                    onMoveOrResizeWidget(selKey, selPlacement.col - 1, selPlacement.row, selPlacement.colSpan, selPlacement.rowSpan)
                                }
                                AccessibleGridButton(Icons.Outlined.ArrowUpward, "Move up") {
                                    triggerLauncherHaptic(context, view, settings.hapticStrength)
                                    onMoveOrResizeWidget(selKey, selPlacement.col, selPlacement.row - 1, selPlacement.colSpan, selPlacement.rowSpan)
                                }
                                AccessibleGridButton(Icons.Outlined.ArrowDownward, "Move down") {
                                    triggerLauncherHaptic(context, view, settings.hapticStrength)
                                    onMoveOrResizeWidget(selKey, selPlacement.col, selPlacement.row + 1, selPlacement.colSpan, selPlacement.rowSpan)
                                }
                                AccessibleGridButton(Icons.AutoMirrored.Outlined.ArrowForward, "Move right") {
                                    triggerLauncherHaptic(context, view, settings.hapticStrength)
                                    onMoveOrResizeWidget(selKey, selPlacement.col + 1, selPlacement.row, selPlacement.colSpan, selPlacement.rowSpan)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                AccessibleTextGridButton("W−") {
                                    triggerLauncherHaptic(context, view, settings.hapticStrength)
                                    onMoveOrResizeWidget(selKey, selPlacement.col, selPlacement.row, selPlacement.colSpan - 1, selPlacement.rowSpan)
                                }
                                AccessibleTextGridButton("W+") {
                                    triggerLauncherHaptic(context, view, settings.hapticStrength)
                                    onMoveOrResizeWidget(selKey, selPlacement.col, selPlacement.row, selPlacement.colSpan + 1, selPlacement.rowSpan)
                                }
                                AccessibleTextGridButton("H−") {
                                    triggerLauncherHaptic(context, view, settings.hapticStrength)
                                    onMoveOrResizeWidget(selKey, selPlacement.col, selPlacement.row, selPlacement.colSpan, selPlacement.rowSpan - 1)
                                }
                                AccessibleTextGridButton("H+") {
                                    triggerLauncherHaptic(context, view, settings.hapticStrength)
                                    onMoveOrResizeWidget(selKey, selPlacement.col, selPlacement.row, selPlacement.colSpan, selPlacement.rowSpan + 1)
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Scroll freely anywhere · Drag handle (⋮⋮) or hold a widget to queue-reorder",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryTextOnCard
                        )
                    }

                    // Slim Action Row: Search & Add | + Top Space | Built-Ins Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1.3f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(palette.accent.copy(alpha = 0.16f))
                                .clickable(onClick = onPickSystemWidget)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Add Widget",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primaryTextOnCard
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1.1f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(palette.secondaryTextOnCard.copy(alpha = 0.14f))
                                .clickable {
                                    triggerLauncherHaptic(context, view, settings.hapticStrength)
                                    onInsertTopSpace()
                                    scope.launch { scrollState.animateScrollTo(0) }
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VerticalAlignBottom,
                                contentDescription = "Insert space at top",
                                tint = palette.primaryTextOnCard,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "+ Top Space",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primaryTextOnCard
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(palette.secondaryTextOnCard.copy(alpha = 0.14f))
                                .clickable { showQuickToggles = !showQuickToggles }
                                .padding(horizontal = 9.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Built-in",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primaryTextOnCard
                            )
                            Icon(
                                imageVector = if (showQuickToggles) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = "Toggle built-in chips",
                                tint = palette.secondaryTextOnCard,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = showQuickToggles) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            BuiltInWidgetType.entries.forEach { widgetType ->
                                val enabled = widgetType in settings.enabledBuiltInWidgets
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(
                                            if (enabled) palette.accent
                                            else palette.secondaryTextOnCard.copy(alpha = 0.15f)
                                        )
                                        .clickable { onToggleBuiltInWidget(widgetType) }
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = widgetType.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (enabled) palette.onAccent else palette.primaryTextOnCard
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Infinite-feeling Scrollable 4-Column Interactive Grid Canvas
        val visibleRows = remember(activeEntries, ghostPlacement, isEditing) {
            val maxEntryRow = activeEntries.maxOfOrNull { it.second.row + it.second.rowSpan } ?: 6
            val maxGhostRow = ghostPlacement?.let { it.row + it.rowSpan } ?: 0
            val maxUsedRow = maxOf(maxEntryRow, maxGhostRow)
            if (isEditing) {
                (maxUsedRow + 6).coerceIn(12, GRID_ROWS)
            } else {
                (maxUsedRow + 2).coerceIn(7, GRID_ROWS)
            }
        }
        val rowHeightDp = 84.dp
        val cellGapDp = 10.dp

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(scrollState, enabled = draggingWidgetKey == null)
        ) {
            val totalWidthDp = maxWidth
            val viewportHeightPx = with(density) { maxHeight.toPx() }
            val colWidthDp = (totalWidthDp - cellGapDp * (GRID_COLUMNS - 1)) / GRID_COLUMNS
            val colPitchPx = with(density) { (colWidthDp + cellGapDp).toPx() }.coerceAtLeast(1f)
            val rowPitchPx = with(density) { (rowHeightDp + cellGapDp).toPx() }.coerceAtLeast(1f)
            val canvasHeightDp = rowHeightDp * visibleRows + cellGapDp * (visibleRows - 1) + 48.dp

            fun updateAutoScrollForWidgetY(widgetCenterCanvasY: Float) {
                val edgeZone = with(density) { 72.dp.toPx() }
                val relativeY = widgetCenterCanvasY - scrollState.value
                autoScrollVelocityPx = when {
                    relativeY < edgeZone -> -with(density) { 10.dp.toPx() }
                    relativeY > viewportHeightPx - edgeZone -> with(density) { 10.dp.toPx() }
                    else -> 0f
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(canvasHeightDp)
                    .combinedClickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (isEditing && selectedWidgetKey != null) {
                                selectedWidgetKey = null
                            }
                        },
                        onLongClick = {
                            triggerLauncherHaptic(context, view, settings.hapticStrength, isHeavy = true)
                            isEditing = !isEditing
                            if (!isEditing) {
                                selectedWidgetKey = null
                                draggingWidgetKey = null
                                ghostPlacement = null
                            }
                        }
                    )
            ) {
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
                                // Soft fade on the lowest empty rows to convey infinite expansion
                                val alphaFactor = if (r >= visibleRows - 2) 0.09f else 0.16f
                                drawRoundRect(
                                    color = ink.copy(alpha = alphaFactor),
                                    topLeft = Offset(x, y),
                                    size = Size(wCell, hCell),
                                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                                    style = Stroke(width = 1.dp.toPx(), pathEffect = dash)
                                )
                            }
                        }
                    }
                }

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
                            .background(palette.accent.copy(alpha = 0.20f))
                            .border(1.5.dp, palette.accent.copy(alpha = 0.88f), RoundedCornerShape(18.dp))
                    )
                }

                activeEntries.forEach { (widgetKey, placement) ->
                    key(widgetKey) {
                        val originalPlacement = basePlacementMap[widgetKey] ?: placement
                        var resizeDeltaX by remember(widgetKey, originalPlacement) { mutableFloatStateOf(0f) }
                        var resizeDeltaY by remember(widgetKey, originalPlacement) { mutableFloatStateOf(0f) }
                        var isResizingThis by remember(widgetKey) { mutableStateOf(false) }

                        val isDraggingThis = draggingWidgetKey == widgetKey
                        val isSelected = isEditing && selectedWidgetKey == widgetKey

                        val targetBaseX = (colWidthDp + cellGapDp) * placement.col
                        val targetBaseY = (rowHeightDp + cellGapDp) * placement.row
                        val animatedBaseX by animateDpAsState(
                            targetValue = if (isDraggingThis) (colWidthDp + cellGapDp) * originalPlacement.col else targetBaseX,
                            animationSpec = spring(
                                dampingRatio = 0.84f,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "widgetX_$widgetKey"
                        )
                        val animatedBaseY by animateDpAsState(
                            targetValue = if (isDraggingThis) (rowHeightDp + cellGapDp) * originalPlacement.row else targetBaseY,
                            animationSpec = spring(
                                dampingRatio = 0.84f,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "widgetY_$widgetKey"
                        )

                        val baseW = colWidthDp * originalPlacement.colSpan + cellGapDp * (originalPlacement.colSpan - 1)
                        val baseH = rowHeightDp * originalPlacement.rowSpan + cellGapDp * (originalPlacement.rowSpan - 1)

                        val liveW = (baseW + with(density) { resizeDeltaX.toDp() }).coerceAtLeast(colWidthDp)
                        val liveH = (baseH + with(density) { resizeDeltaY.toDp() }).coerceAtLeast(rowHeightDp)

                        val effectiveDragX = if (isDraggingThis && !isResizingThis) activeDragOffsetX else 0f
                        val effectiveDragY = if (isDraggingThis && !isResizingThis) activeDragOffsetY else 0f

                        fun beginMoveDrag() {
                            selectedWidgetKey = widgetKey
                            draggingWidgetKey = widgetKey
                            activeDragOffsetX = 0f
                            activeDragOffsetY = 0f
                            autoScrollVelocityPx = 0f
                            triggerLauncherHaptic(context, view, settings.hapticStrength, isHeavy = true)
                            ghostPlacement = originalPlacement
                        }

                        fun updateMoveDrag(dx: Float, dy: Float) {
                            activeDragOffsetX += dx
                            activeDragOffsetY += dy
                            val dCol = (activeDragOffsetX / colPitchPx).roundToInt()
                            val dRow = (activeDragOffsetY / rowPitchPx).roundToInt()
                            val nextCol = (originalPlacement.col + dCol).coerceIn(0, GRID_COLUMNS - originalPlacement.colSpan)
                            val nextRow = (originalPlacement.row + dRow).coerceIn(0, GRID_ROWS - originalPlacement.rowSpan)
                            val prevGhost = ghostPlacement
                            if (prevGhost == null || prevGhost.col != nextCol || prevGhost.row != nextRow) {
                                triggerLauncherHaptic(context, view, settings.hapticStrength, isHeavy = false)
                                ghostPlacement = originalPlacement.copy(col = nextCol, row = nextRow)
                            }
                            val centerY = with(density) {
                                ((rowHeightDp + cellGapDp) * originalPlacement.row + baseH / 2).toPx()
                            } + activeDragOffsetY
                            updateAutoScrollForWidgetY(centerY)
                        }

                        fun finishMoveDrag(commit: Boolean) {
                            autoScrollVelocityPx = 0f
                            val dCol = (activeDragOffsetX / colPitchPx).roundToInt()
                            val dRow = (activeDragOffsetY / rowPitchPx).roundToInt()
                            val newCol = (originalPlacement.col + dCol).coerceIn(0, GRID_COLUMNS - originalPlacement.colSpan)
                            val newRow = (originalPlacement.row + dRow).coerceIn(0, GRID_ROWS - originalPlacement.rowSpan)
                            activeDragOffsetX = 0f
                            activeDragOffsetY = 0f
                            draggingWidgetKey = null
                            ghostPlacement = null
                            if (commit) {
                                onMoveOrResizeWidget(widgetKey, newCol, newRow, originalPlacement.colSpan, originalPlacement.rowSpan)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .zIndex(if (isDraggingThis || isResizingThis) 10f else if (isSelected) 5f else 1f)
                                .offset {
                                    IntOffset(
                                        x = (with(density) { animatedBaseX.toPx() } + effectiveDragX).roundToInt(),
                                        y = (with(density) { animatedBaseY.toPx() } + effectiveDragY).roundToInt()
                                    )
                                }
                                .width(liveW)
                                .height(liveH)
                                .then(
                                    if (isEditing) {
                                        Modifier
                                            .clip(RoundedCornerShape(18.dp))
                                            .border(
                                                width = if (isSelected || isDraggingThis) 2.dp else 1.dp,
                                                color = if (isSelected || isDraggingThis) palette.accent else ink.copy(alpha = 0.42f),
                                                shape = RoundedCornerShape(18.dp)
                                            )
                                            .background(ink.copy(alpha = if (isSelected || isDraggingThis) 0.14f else 0.06f))
                                            .clickable { selectedWidgetKey = widgetKey }
                                            // Hold-and-drag on the widget body so normal swipes scroll the canvas effortlessly!
                                            .pointerInput(widgetKey, originalPlacement, colPitchPx, rowPitchPx) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = { beginMoveDrag() },
                                                    onDragEnd = { finishMoveDrag(commit = true) },
                                                    onDragCancel = { finishMoveDrag(commit = false) }
                                                ) { change, dragAmount ->
                                                    change.consume()
                                                    updateMoveDrag(dragAmount.x, dragAmount.y)
                                                }
                                            }
                                    } else {
                                        Modifier.combinedClickable(
                                            onClick = {},
                                            onLongClick = {
                                                triggerLauncherHaptic(context, view, settings.hapticStrength, isHeavy = true)
                                                isEditing = true
                                                selectedWidgetKey = widgetKey
                                            }
                                        )
                                    }
                                )
                        ) {
                            when {
                                widgetKey.startsWith("builtin_") -> {
                                    val enumName = widgetKey.removePrefix("builtin_")
                                    val builtIn = runCatching { BuiltInWidgetType.valueOf(enumName) }.getOrNull()
                                    when (builtIn) {
                                        BuiltInWidgetType.VOLUME_KNOB -> VolumeKnobWidget(interactive = !isEditing)
                                        BuiltInWidgetType.BRIGHTNESS_BAR -> BrightnessWidget(interactive = !isEditing)
                                        BuiltInWidgetType.MEDIA_PLAYER -> MediaControlWidget(
                                            media = mediaPlayback,
                                            hasNotificationAccess = hasNotificationAccess,
                                            interactive = !isEditing,
                                            onPrevious = onMediaPrev,
                                            onTogglePlayPause = onMediaTogglePlayPause,
                                            onNext = onMediaNext,
                                            onRequestAccess = onOpenNotificationAccess,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        BuiltInWidgetType.CLOCK_WIDGET -> {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                val autoScale = minOf(
                                                    liveW.value / 320f,
                                                    liveH.value / 172f
                                                ).coerceIn(0.42f, 1.15f)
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
                                            interactive = !isEditing,
                                            appWidgetHost = appWidgetHost,
                                            appWidgetManager = appWidgetManager
                                        )
                                    }
                                }
                            }

                            if (isEditing) {
                                // Instant-drag handle pill in top-left corner (zero wait!)
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(4.dp)
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(palette.dialogBaseTint.copy(alpha = 0.86f))
                                        .border(0.75.dp, ink.copy(alpha = 0.30f), CircleShape)
                                        .pointerInput(widgetKey, originalPlacement, colPitchPx, rowPitchPx) {
                                            detectDragGestures(
                                                onDragStart = { beginMoveDrag() },
                                                onDragEnd = { finishMoveDrag(commit = true) },
                                                onDragCancel = { finishMoveDrag(commit = false) }
                                            ) { change, dragAmount ->
                                                change.consume()
                                                updateMoveDrag(dragAmount.x, dragAmount.y)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DragIndicator,
                                        contentDescription = "Drag to move",
                                        tint = ink.copy(alpha = 0.90f),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        if (selectedWidgetKey == widgetKey) selectedWidgetKey = null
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
                                        .padding(4.dp)
                                        .size(28.dp)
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

                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent)
                                        .pointerInput(widgetKey, originalPlacement, colPitchPx, rowPitchPx) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    selectedWidgetKey = widgetKey
                                                    draggingWidgetKey = widgetKey
                                                    isResizingThis = true
                                                    triggerLauncherHaptic(context, view, settings.hapticStrength)
                                                    ghostPlacement = originalPlacement
                                                },
                                                onDragEnd = {
                                                    val dCols = (resizeDeltaX / colPitchPx).roundToInt()
                                                    val dRows = (resizeDeltaY / rowPitchPx).roundToInt()
                                                    val newColSpan = (originalPlacement.colSpan + dCols).coerceIn(1, GRID_COLUMNS - originalPlacement.col)
                                                    val newRowSpan = (originalPlacement.rowSpan + dRows).coerceIn(1, 6)
                                                    resizeDeltaX = 0f
                                                    resizeDeltaY = 0f
                                                    isResizingThis = false
                                                    draggingWidgetKey = null
                                                    ghostPlacement = null
                                                    onMoveOrResizeWidget(widgetKey, originalPlacement.col, originalPlacement.row, newColSpan, newRowSpan)
                                                },
                                                onDragCancel = {
                                                    resizeDeltaX = 0f
                                                    resizeDeltaY = 0f
                                                    isResizingThis = false
                                                    draggingWidgetKey = null
                                                    ghostPlacement = null
                                                }
                                            ) { change, dragAmount ->
                                                change.consume()
                                                resizeDeltaX += dragAmount.x
                                                resizeDeltaY += dragAmount.y
                                                val dCols = (resizeDeltaX / colPitchPx).roundToInt()
                                                val dRows = (resizeDeltaY / rowPitchPx).roundToInt()
                                                val nextColSpan = (originalPlacement.colSpan + dCols).coerceIn(1, GRID_COLUMNS - originalPlacement.col)
                                                val nextRowSpan = (originalPlacement.rowSpan + dRows).coerceIn(1, 6)
                                                ghostPlacement = originalPlacement.copy(
                                                    colSpan = nextColSpan,
                                                    rowSpan = nextRowSpan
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
}

@Composable
private fun AccessibleGridButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    val palette = LocalGlassPalette.current
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.accent.copy(alpha = 0.16f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = palette.primaryTextOnCard,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun AccessibleTextGridButton(
    label: String,
    onClick: () -> Unit
) {
    val palette = LocalGlassPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.accent.copy(alpha = 0.16f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.primaryTextOnCard
        )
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

/**
 * Intercepts native Android widget touch events while in Edit mode so vertical scrolling,
 * tapping to select, and hold-to-drag work smoothly right over large Calendar/Media widgets!
 */
private class EditAwareWidgetContainer(context: Context) : FrameLayout(context) {
    var interactiveMode: Boolean = true

    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean {
        return !interactiveMode
    }
}

@Composable
private fun CardlessHostedAndroidWidget(
    widgetId: Int,
    widthDp: Float,
    heightDp: Float,
    interactive: Boolean,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager
) {
    val ink = LocalGlassPalette.current.wallpaperOverlayText
    val providerInfo = remember(widgetId) { appWidgetManager.getAppWidgetInfo(widgetId) }

    if (providerInfo != null) {
        AndroidView(
            factory = { ctx ->
                val hostView = appWidgetHost.createView(ctx, widgetId, providerInfo).apply {
                    setAppWidget(widgetId, providerInfo)
                    updateHostViewSize(this, widthDp, heightDp)
                }
                EditAwareWidgetContainer(ctx).apply {
                    interactiveMode = interactive
                    addView(
                        hostView,
                        FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                        )
                    )
                }
            },
            update = { container ->
                container.interactiveMode = interactive
                val hostView = container.getChildAt(0) as? AppWidgetHostView
                if (hostView != null) {
                    updateHostViewSize(hostView, widthDp, heightDp)
                }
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
