package com.glasslauncher.app.ui.screens

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.glasslauncher.app.data.BuiltInWidgetType
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalFrostOpacity
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun WidgetsPanel(
    enabledBuiltInWidgets: List<BuiltInWidgetType>,
    hostedAppWidgetIds: List<Int>,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    onToggleBuiltInWidget: (BuiltInWidgetType) -> Unit,
    onPickSystemWidget: () -> Unit,
    onRemoveSystemWidget: (Int) -> Unit,
    onBackToApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val frostOpacity = LocalFrostOpacity.current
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
                style = MaterialTheme.typography.headlineMedium,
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
                    opacity = if (isEditing) 0.90f else 0.75f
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
                            text = if (isEditing) "Done" else "Edit",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isEditing) palette.onAccent else palette.primaryTextOnCard
                        )
                    }
                }

                GlassSurface(
                    modifier = Modifier.clickable(onClick = onBackToApps),
                    shape = CircleShape,
                    baseTint = palette.cardBaseTint,
                    opacity = 0.78f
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
                opacity = 0.90f
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Customize Widgets",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryTextOnCard
                    )

                    androidx.compose.foundation.layout.FlowRow(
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

                    // Add real Android system widget button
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

        // Scrollable Widget Cards
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(
                items = enabledBuiltInWidgets,
                key = { "builtin_${it.name}" }
            ) { widgetType ->
                when (widgetType) {
                    BuiltInWidgetType.VOLUME_BRIGHTNESS -> com.glasslauncher.app.ui.components.VolumeBrightnessWidgetCard(
                        frostOpacity = (frostOpacity + 0.45f).coerceAtMost(0.88f),
                        isEditing = isEditing,
                        onRemove = { onToggleBuiltInWidget(widgetType) }
                    )
                    BuiltInWidgetType.CLOCK_SUMMARY -> ClockSummaryWidgetCard(
                        frostOpacity = (frostOpacity + 0.45f).coerceAtMost(0.88f),
                        isEditing = isEditing,
                        onRemove = { onToggleBuiltInWidget(widgetType) }
                    )
                    BuiltInWidgetType.BATTERY_STATUS -> BatteryWidgetCard(
                        frostOpacity = (frostOpacity + 0.45f).coerceAtMost(0.88f),
                        isEditing = isEditing,
                        onRemove = { onToggleBuiltInWidget(widgetType) }
                    )
                    BuiltInWidgetType.QUICK_FOCUS -> FocusCounterWidgetCard(
                        frostOpacity = (frostOpacity + 0.45f).coerceAtMost(0.88f),
                        isEditing = isEditing,
                        onRemove = { onToggleBuiltInWidget(widgetType) }
                    )
                }
            }

            // Real Hosted Android AppWidgets
            items(
                items = hostedAppWidgetIds,
                key = { "hosted_$it" }
            ) { widgetId ->
                HostedAndroidWidgetCard(
                    widgetId = widgetId,
                    appWidgetHost = appWidgetHost,
                    appWidgetManager = appWidgetManager,
                    frostOpacity = (frostOpacity + 0.45f).coerceAtMost(0.88f),
                    isEditing = isEditing,
                    onRemove = { onRemoveSystemWidget(widgetId) }
                )
            }

            if (enabledBuiltInWidgets.isEmpty() && hostedAppWidgetIds.isEmpty()) {
                item(key = "empty_widgets") {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isEditing = true },
                        shape = RoundedCornerShape(24.dp),
                        baseTint = palette.cardBaseTint,
                        opacity = 0.78f
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No widgets added",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryTextOnCard
                            )
                            Text(
                                text = "Tap Edit to toggle built-in cards or add any Android app widget.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.secondaryTextOnCard
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClockSummaryWidgetCard(
    frostOpacity: Float,
    isEditing: Boolean,
    onRemove: () -> Unit
) {
    val palette = LocalGlassPalette.current
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(15_000L)
        }
    }
    val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(now)
    val fullDate = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now)

    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        baseTint = palette.cardBaseTint,
        opacity = frostOpacity
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Today",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryTextOnCard
                )
                if (isEditing) {
                    IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Remove Clock widget",
                            tint = palette.error
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = time,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.primaryTextOnCard
            )
            Text(
                text = fullDate,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryTextOnCard
            )
        }
    }
}

@Composable
private fun BatteryWidgetCard(
    frostOpacity: Float,
    isEditing: Boolean,
    onRemove: () -> Unit
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val batteryInfo = remember { readBatteryStatus(context) }

    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        baseTint = palette.cardBaseTint,
        opacity = frostOpacity
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Device Status",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryTextOnCard
                )
                if (isEditing) {
                    IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Remove Device Status widget",
                            tint = palette.error
                        )
                    }
                } else {
                    Icon(
                        imageVector = if (batteryInfo.second) {
                            Icons.Outlined.BatteryChargingFull
                        } else {
                            Icons.Outlined.BatteryStd
                        },
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = "${batteryInfo.first}%",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.primaryTextOnCard
            )
            Text(
                text = if (batteryInfo.second) "Charging · Minimal mode active" else "On battery · Minimal mode active",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryTextOnCard
            )
        }
    }
}

@Composable
private fun FocusCounterWidgetCard(
    frostOpacity: Float,
    isEditing: Boolean,
    onRemove: () -> Unit
) {
    val palette = LocalGlassPalette.current
    var sessions by remember { mutableIntStateOf(0) }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { if (!isEditing) sessions++ },
        shape = RoundedCornerShape(24.dp),
        baseTint = palette.cardBaseTint,
        opacity = frostOpacity
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Focus Counter",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryTextOnCard
                )
                if (isEditing) {
                    IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Remove Focus widget",
                            tint = palette.error
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Outlined.SelfImprovement,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = "$sessions sessions",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.primaryTextOnCard
            )
            Text(
                text = "Tap card to log a calm focus block",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryTextOnCard
            )
        }
    }
}

@Composable
private fun HostedAndroidWidgetCard(
    widgetId: Int,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    frostOpacity: Float,
    isEditing: Boolean,
    onRemove: () -> Unit
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val providerInfo = remember(widgetId) { appWidgetManager.getAppWidgetInfo(widgetId) }

    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        baseTint = palette.cardBaseTint,
        opacity = frostOpacity
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            if (providerInfo != null) {
                val minHeightDp = (providerInfo.minHeight / context.resources.displayMetrics.density)
                    .coerceIn(110f, 320f)
                AndroidView(
                    factory = { ctx ->
                        appWidgetHost.createView(ctx, widgetId, providerInfo).apply {
                            setAppWidget(widgetId, providerInfo)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(minHeightDp.dp)
                )
            } else {
                Text(
                    text = "Widget unavailable",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryTextOnCard,
                    modifier = Modifier.padding(12.dp)
                )
            }

            if (isEditing) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(palette.dialogBaseTint.copy(alpha = 0.85f))
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Remove Android widget",
                        tint = palette.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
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
