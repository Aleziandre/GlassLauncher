package com.glasslauncher.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glasslauncher.app.data.HapticStrength
import com.glasslauncher.app.data.IconSizeOption
import com.glasslauncher.app.data.IconStyleOption
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.data.NoteItem
import com.glasslauncher.app.data.TaskItem
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import com.glasslauncher.app.ui.theme.rememberCardGlassOpacity
import com.glasslauncher.app.ui.theme.rememberSheetGlassOpacity

/**
 * Unified Smart Search Overlay:
 * - Shows Recent Apps pills before typing
 * - Searches across Apps, Tasks, and Notes simultaneously
 * - Auto-launches when typing narrows to a single app match (optional toggle)
 * - Offers one-tap "+ Add as Task" and "+ Save as Note" right from the search query
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun SearchOverlay(
    allApps: List<InstalledApp>,
    recentApps: List<InstalledApp>,
    tasks: List<TaskItem>,
    notes: List<NoteItem>,
    iconSize: IconSizeOption,
    iconStyle: IconStyleOption,
    labelScale: Float,
    autoLaunchSingleResult: Boolean,
    hapticStrength: HapticStrength,
    onDismiss: () -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onLongPressApp: (InstalledApp) -> Unit,
    onToggleTask: (String) -> Unit,
    onQuickAddTask: (String) -> Unit,
    onQuickAddNote: (String) -> Unit,
    onOpenNotesPage: () -> Unit
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val view = LocalView.current
    var query by remember { mutableStateOf("") }
    var hasAutoLaunched by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val animatedIconDp by animateDpAsState(targetValue = iconSize.sizeDp.dp, label = "searchIconSize")

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val cleanQuery = query.trim()
    val qLower = cleanQuery.lowercase()

    val filteredApps = remember(qLower, allApps) {
        if (qLower.isEmpty()) {
            allApps.take(10)
        } else {
            allApps.filter {
                it.label.lowercase().contains(qLower) ||
                    it.originalLabel.lowercase().contains(qLower)
            }
        }
    }

    val filteredTasks = remember(qLower, tasks) {
        if (qLower.isEmpty()) emptyList()
        else tasks.filter { it.title.lowercase().contains(qLower) }
    }

    val filteredNotes = remember(qLower, notes) {
        if (qLower.isEmpty()) emptyList()
        else notes.filter { note ->
            note.title.lowercase().contains(qLower) ||
                note.body.lowercase().contains(qLower) ||
                note.checklistItems.any { it.text.lowercase().contains(qLower) }
        }
    }

    // Auto-launch when typing (>= 2 chars) uniquely identifies a single app and no notes/tasks match
    LaunchedEffect(cleanQuery, filteredApps.size, filteredTasks.size, filteredNotes.size, autoLaunchSingleResult) {
        if (autoLaunchSingleResult &&
            !hasAutoLaunched &&
            cleanQuery.length >= 2 &&
            filteredApps.size == 1 &&
            filteredTasks.isEmpty() &&
            filteredNotes.isEmpty()
        ) {
            hasAutoLaunched = true
            val match = filteredApps.first()
            onDismiss()
            onLaunchApp(match)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Frosted Search Bar
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                baseTint = palette.dialogBaseTint,
                opacity = rememberSheetGlassOpacity(),
                cornerRadiusHint = 28.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier
                            .padding(start = 10.dp)
                            .size(22.dp)
                    )
                    TextField(
                        value = query,
                        onValueChange = {
                            query = it
                            hasAutoLaunched = false
                        },
                        placeholder = {
                            Text(
                                text = "Search apps, notes, tasks...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.secondaryTextOnCard.copy(alpha = 0.7f)
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                filteredApps.firstOrNull()?.let { first ->
                                    onDismiss()
                                    onLaunchApp(first)
                                }
                            }
                        ),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedTextColor = palette.primaryTextOnCard,
                            unfocusedTextColor = palette.primaryTextOnCard,
                            cursorColor = palette.accent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                    )
                    IconButton(onClick = {
                        if (query.isNotEmpty()) query = "" else onDismiss()
                    }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close search",
                            tint = palette.primaryTextOnCard
                        )
                    }
                }
            }

            // Recent Apps Strip before typing
            if (cleanQuery.isEmpty() && recentApps.isNotEmpty()) {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    baseTint = palette.dialogBaseTint,
                    opacity = rememberCardGlassOpacity(),
                    cornerRadiusHint = 22.dp
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "RECENT",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryTextOnCard
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            recentApps.forEach { app ->
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(palette.accent.copy(alpha = 0.13f))
                                        .clickable {
                                            onDismiss()
                                            onLaunchApp(app)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    ThemedAppIcon(
                                        drawable = app.icon,
                                        contentDescription = null,
                                        iconStyle = iconStyle,
                                        size = 18.dp
                                    )
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.primaryTextOnCard,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Unified Results Card (Apps + Tasks + Notes + Quick Capture)
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                baseTint = palette.dialogBaseTint,
                opacity = rememberSheetGlassOpacity(),
                cornerRadiusHint = 26.dp
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 8.dp, horizontal = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Quick-Add Actions when user typed something
                    if (cleanQuery.isNotEmpty()) {
                        item(key = "quick_capture") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.accent.copy(alpha = 0.14f))
                                        .clickable {
                                            onQuickAddTask(cleanQuery)
                                            onDismiss()
                                            onOpenNotesPage()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AddTask,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Add Task",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.primaryTextOnCard,
                                        maxLines = 1
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.accent.copy(alpha = 0.14f))
                                        .clickable {
                                            onQuickAddNote(cleanQuery)
                                            onDismiss()
                                            onOpenNotesPage()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.NoteAdd,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Save Note",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.primaryTextOnCard,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Apps Matches
                    if (filteredApps.isNotEmpty()) {
                        if (cleanQuery.isNotEmpty()) {
                            item(key = "hdr_apps") {
                                Text(
                                    text = "APPS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondaryTextOnCard,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        items(
                            items = filteredApps,
                            key = { "search_${it.packageName}_${it.activityName}" }
                        ) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .combinedClickable(
                                        onClick = {
                                            onDismiss()
                                            onLaunchApp(app)
                                        },
                                        onLongClick = {
                                            triggerLauncherHaptic(context, view, hapticStrength, isHeavy = true)
                                            onDismiss()
                                            onLongPressApp(app)
                                        }
                                    )
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ThemedAppIcon(
                                    drawable = app.icon,
                                    contentDescription = app.label,
                                    iconStyle = iconStyle,
                                    size = animatedIconDp
                                )
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = (15.5f * labelScale).sp
                                    ),
                                    color = palette.primaryTextOnCard,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Tasks Matches
                    if (filteredTasks.isNotEmpty()) {
                        item(key = "hdr_tasks") {
                            HorizontalDivider(
                                color = palette.secondaryTextOnCard.copy(alpha = 0.16f),
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            Text(
                                text = "TASKS",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryTextOnCard,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        items(items = filteredTasks, key = { "stask_${it.id}" }) { task ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onToggleTask(task.id) }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (task.isCompleted) {
                                        Icons.Outlined.CheckCircle
                                    } else {
                                        Icons.Outlined.RadioButtonUnchecked
                                    },
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = palette.primaryTextOnCard,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Notes Matches
                    if (filteredNotes.isNotEmpty()) {
                        item(key = "hdr_notes") {
                            HorizontalDivider(
                                color = palette.secondaryTextOnCard.copy(alpha = 0.16f),
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            Text(
                                text = "NOTES & IDEAS",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryTextOnCard,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        items(items = filteredNotes, key = { "snote_${it.id}" }) { note ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onDismiss()
                                        onOpenNotesPage()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = note.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.primaryTextOnCard,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (note.body.isNotBlank()) {
                                        Text(
                                            text = note.body,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.secondaryTextOnCard,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredApps.isEmpty() && filteredTasks.isEmpty() && filteredNotes.isEmpty()) {
                        item(key = "empty_search") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No matches for \"$cleanQuery\"",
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
