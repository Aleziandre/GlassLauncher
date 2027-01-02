package com.glasslauncher.app.ui.components

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glasslauncher.app.data.BuiltInWidgetType
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import com.glasslauncher.app.ui.theme.rememberSheetGlassOpacity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class ResolvedWidgetEntry(
    val providerInfo: AppWidgetProviderInfo,
    val widgetLabel: String,
    val appLabel: String,
    val spanText: String,
    val previewDrawable: Drawable?
)

/**
 * Custom, searchable, theme-matched Widget Picker sheet replacing Android's stock unsearchable picker.
 * Searches across both GlassLauncher's cardless built-in widgets and every installed Android AppWidget.
 */
@Composable
fun ThemedWidgetPickerDialog(
    appWidgetManager: AppWidgetManager,
    enabledBuiltInWidgets: List<BuiltInWidgetType>,
    adaptAppWidgetsToTheme: Boolean,
    onToggleAdaptAppWidgets: () -> Unit,
    onToggleBuiltInWidget: (BuiltInWidgetType) -> Unit,
    onSelectAndroidWidget: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var providers by remember { mutableStateOf<List<ResolvedWidgetEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        providers = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val density = context.resources.displayMetrics.density
            appWidgetManager.installedProviders
                .mapNotNull { info ->
                    runCatching {
                        val widgetLabel = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                        val appInfo = pm.getApplicationInfo(info.provider.packageName, 0)
                        val appLabel = pm.getApplicationLabel(appInfo)?.toString()?.trim().orEmpty()
                        val cols = ((info.minWidth / density) / 76f).toInt().coerceIn(1, 4)
                        val rows = ((info.minHeight / density) / 76f).toInt().coerceIn(1, 4)
                        val drawable = runCatching {
                            info.loadPreviewImage(context, 0)
                        }.getOrNull() ?: runCatching {
                            info.loadIcon(context, 0)
                        }.getOrNull() ?: runCatching {
                            pm.getApplicationIcon(info.provider.packageName)
                        }.getOrNull()

                        ResolvedWidgetEntry(
                            providerInfo = info,
                            widgetLabel = widgetLabel.ifBlank { appLabel },
                            appLabel = appLabel.ifBlank { info.provider.packageName },
                            spanText = "${cols}×${rows}",
                            previewDrawable = drawable
                        )
                    }.getOrNull()
                }
                .sortedWith(compareBy({ it.appLabel.lowercase() }, { it.widgetLabel.lowercase() }))
        }
        isLoading = false
    }

    val q = query.trim().lowercase()
    val filteredBuiltIn = remember(q) {
        if (q.isEmpty()) BuiltInWidgetType.entries
        else BuiltInWidgetType.entries.filter {
            it.displayName.lowercase().contains(q) || builtInSubtitle(it).lowercase().contains(q)
        }
    }
    val filteredAndroid = remember(q, providers) {
        if (q.isEmpty()) providers
        else providers.filter {
            it.widgetLabel.lowercase().contains(q) || it.appLabel.lowercase().contains(q)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onDismiss)
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 38.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .clickable(enabled = false, onClick = {}),
            shape = RoundedCornerShape(28.dp),
            baseTint = palette.dialogBaseTint,
            opacity = rememberSheetGlassOpacity(),
            cornerRadiusHint = 28.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Add Widget",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryTextOnCard
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close widget picker",
                            tint = palette.primaryTextOnCard
                        )
                    }
                }

                // Live Search Box styled to match the active launcher theme
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(palette.secondaryTextOnCard.copy(alpha = 0.13f))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(19.dp)
                    )
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = {
                            Text(
                                text = "Search widgets or apps...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.secondaryTextOnCard.copy(alpha = 0.72f)
                            )
                        },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedTextColor = palette.primaryTextOnCard,
                            unfocusedTextColor = palette.primaryTextOnCard,
                            cursorColor = palette.accent
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Clear search",
                                tint = palette.secondaryTextOnCard,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Auto-Adapt App Widgets to Launcher Theme Toggle Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (adaptAppWidgetsToTheme) palette.accent.copy(alpha = 0.18f)
                            else palette.secondaryTextOnCard.copy(alpha = 0.09f)
                        )
                        .clickable(onClick = onToggleAdaptAppWidgets)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Adapt App Widgets to Theme",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryTextOnCard
                        )
                        Text(
                            text = if (adaptAppWidgetsToTheme) {
                                "Active · Third-party app widgets recolor to match launcher"
                            } else {
                                "Off · Tap to harmonize third-party widget colors with theme"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryTextOnCard
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (adaptAppWidgetsToTheme) palette.accent
                                else palette.secondaryTextOnCard.copy(alpha = 0.18f)
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (adaptAppWidgetsToTheme) "ON" else "OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (adaptAppWidgetsToTheme) palette.onAccent else palette.primaryTextOnCard
                        )
                    }
                }

                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.16f))

                // Results List
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (filteredBuiltIn.isNotEmpty()) {
                        item(key = "hdr_builtin") {
                            Text(
                                text = "GLASSLAUNCHER WIDGETS (${filteredBuiltIn.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryTextOnCard,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        items(filteredBuiltIn, key = { "bi_${it.name}" }) { builtIn ->
                            val enabled = builtIn in enabledBuiltInWidgets
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.secondaryTextOnCard.copy(alpha = 0.08f))
                                    .clickable { onToggleBuiltInWidget(builtIn) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(palette.accent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Widgets,
                                            contentDescription = null,
                                            tint = palette.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = builtIn.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.primaryTextOnCard
                                        )
                                        Text(
                                            text = builtInSubtitle(builtIn),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.secondaryTextOnCard,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(if (enabled) palette.accent else palette.secondaryTextOnCard.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (enabled) Icons.Outlined.Check else Icons.Outlined.Add,
                                        contentDescription = if (enabled) "Added" else "Add",
                                        tint = if (enabled) palette.onAccent else palette.primaryTextOnCard,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    item(key = "hdr_android") {
                        Text(
                            text = if (isLoading) "LOADING APP WIDGETS..." else "ANDROID APP WIDGETS (${filteredAndroid.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryTextOnCard,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp)
                        )
                    }

                    items(
                        items = filteredAndroid,
                        key = { "aw_${it.providerInfo.provider.flattenToShortString()}" }
                    ) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.secondaryTextOnCard.copy(alpha = 0.07f))
                                .clickable {
                                    onDismiss()
                                    onSelectAndroidWidget(entry.providerInfo)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            WidgetPreviewThumb(
                                drawable = entry.previewDrawable,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.secondaryTextOnCard.copy(alpha = 0.10f))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.widgetLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.primaryTextOnCard,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${entry.appLabel} · ${entry.spanText}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondaryTextOnCard,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Add ${entry.widgetLabel}",
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (!isLoading && filteredBuiltIn.isEmpty() && filteredAndroid.isEmpty()) {
                        item(key = "no_widgets_match") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No widgets matching \"$query\"",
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
}

@Composable
private fun WidgetPreviewThumb(
    drawable: Drawable?,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    if (drawable == null) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Outlined.Widgets,
                contentDescription = null,
                tint = palette.secondaryTextOnCard,
                modifier = Modifier.size(20.dp)
            )
        }
        return
    }
    val bitmap = remember(drawable) {
        runCatching {
            val w = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(128) ?: 96
            val h = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(128) ?: 96
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bmp.asImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = modifier.padding(4.dp)
        )
    } else {
        Box(modifier = modifier)
    }
}

private fun builtInSubtitle(type: BuiltInWidgetType): String = when (type) {
    BuiltInWidgetType.VOLUME_KNOB -> "Tactile rotary media volume dial"
    BuiltInWidgetType.BRIGHTNESS_BAR -> "True 0–100% perceptual brightness slider"
    BuiltInWidgetType.MEDIA_PLAYER -> "Live Now Playing track & playback controls"
    BuiltInWidgetType.CLOCK_WIDGET -> "Resizable custom launcher clock"
    BuiltInWidgetType.BATTERY_STATUS -> "Live battery %, charging bar & temperature"
    BuiltInWidgetType.QUICK_FOCUS -> "Interactive Pomodoro focus timer & counter"
    BuiltInWidgetType.AGENDA_CALENDAR -> "Next upcoming calendar events at a glance"
    BuiltInWidgetType.TODAY_TASKS -> "Check off Today's Tasks right from Widgets"
    BuiltInWidgetType.PINNED_NOTE -> "Pinned idea or interactive checklist note"
    BuiltInWidgetType.QUICK_TOGGLES -> "Flashlight, Ringer, Wi-Fi & Bluetooth hub"
    BuiltInWidgetType.DAY_PROGRESS -> "Day elapsed %, task ratio & focus rhythm"
}

