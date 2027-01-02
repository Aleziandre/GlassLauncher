package com.glasslauncher.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glasslauncher.app.data.HapticStrength
import com.glasslauncher.app.data.NoteCategoryTag
import com.glasslauncher.app.data.NoteChecklistItem
import com.glasslauncher.app.data.NoteItem
import com.glasslauncher.app.data.TaskItem
import com.glasslauncher.app.data.TaskPriority
import com.glasslauncher.app.data.TaskScheduleTag
import com.glasslauncher.app.ui.components.triggerLauncherHaptic
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import com.glasslauncher.app.ui.theme.LocalMotionConfig
import com.glasslauncher.app.ui.theme.rememberCardGlassOpacity
import com.glasslauncher.app.ui.theme.rememberSheetGlassOpacity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private enum class NotesTasksFocus {
    NONE,
    TASKS,
    NOTES
}

private enum class TaskFilterTab(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    TODAY("Today"),
    DAILY("Daily"),
    HIGH("High !")
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun NotesTasksPanel(
    tasks: List<TaskItem>,
    notes: List<NoteItem>,
    alignedTopOffsetDp: Dp,
    hapticStrength: HapticStrength = HapticStrength.CRISP,
    onAddTask: (title: String, priority: TaskPriority, scheduleTag: TaskScheduleTag) -> Unit,
    onToggleTask: (String) -> Unit,
    onUpdateTask: (id: String, title: String, priority: TaskPriority, scheduleTag: TaskScheduleTag) -> Unit,
    onDeleteTask: (String) -> Unit,
    onClearCompletedTasks: () -> Unit,
    onResetDailyTasks: () -> Unit,
    onAddNote: (
        title: String,
        body: String,
        isPinned: Boolean,
        tag: NoteCategoryTag,
        isChecklist: Boolean,
        checklistItems: List<NoteChecklistItem>
    ) -> Unit,
    onUpdateNote: (
        id: String,
        title: String,
        body: String,
        isPinned: Boolean,
        tag: NoteCategoryTag,
        isChecklist: Boolean,
        checklistItems: List<NoteChecklistItem>
    ) -> Unit,
    onToggleNotePin: (String) -> Unit,
    onToggleNoteChecklistItem: (noteId: String, itemId: String) -> Unit,
    onConvertNoteToTasks: (NoteItem) -> Unit,
    onDeleteNote: (String) -> Unit,
    onOpenHiddenSpace: () -> Unit,
    onBackToApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val motion = LocalMotionConfig.current
    val context = LocalContext.current
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val cardOpacity = rememberCardGlassOpacity()

    var newTaskText by remember { mutableStateOf("") }
    var draftTaskPriority by remember { mutableStateOf(TaskPriority.NORMAL) }
    var draftTaskSchedule by remember { mutableStateOf(TaskScheduleTag.TODAY) }
    var taskFilter by remember { mutableStateOf(TaskFilterTab.ALL) }
    var editingTaskId by remember { mutableStateOf<String?>(null) }
    var editingTaskTitle by remember { mutableStateOf("") }

    var noteTagFilter by remember { mutableStateOf<NoteCategoryTag?>(null) }
    var onlyPinnedNotes by remember { mutableStateOf(false) }
    var showSearchBox by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var editingNote by remember { mutableStateOf<NoteItem?>(null) }
    var isCreatingNote by remember { mutableStateOf(false) }
    var createAsChecklist by remember { mutableStateOf(false) }
    var activeFocus by remember { mutableStateOf(NotesTasksFocus.NONE) }

    val isNoteDialogOpen = isCreatingNote || editingNote != null

    fun exitFocusMode() {
        focusManager.clearFocus()
        editingTaskId = null
        activeFocus = NotesTasksFocus.NONE
    }

    BackHandler(enabled = isNoteDialogOpen || activeFocus != NotesTasksFocus.NONE || showSearchBox) {
        when {
            isNoteDialogOpen -> {
                isCreatingNote = false
                editingNote = null
            }
            editingTaskId != null -> editingTaskId = null
            activeFocus != NotesTasksFocus.NONE -> exitFocusMode()
            showSearchBox -> {
                showSearchBox = false
                searchQuery = ""
            }
        }
    }

    val tasksAlpha by animateFloatAsState(
        targetValue = when {
            isNoteDialogOpen -> 0f
            activeFocus == NotesTasksFocus.NOTES -> 0.08f
            else -> 1f
        },
        animationSpec = motion.floatSpec(260),
        label = "tasksFocusAlpha"
    )
    val tasksScale by animateFloatAsState(
        targetValue = if (activeFocus == NotesTasksFocus.NOTES || isNoteDialogOpen) 0.95f else 1f,
        animationSpec = motion.floatSpec(270),
        label = "tasksFocusScale"
    )

    val notesAlpha by animateFloatAsState(
        targetValue = when {
            isNoteDialogOpen -> 0f
            activeFocus == NotesTasksFocus.TASKS -> 0.08f
            else -> 1f
        },
        animationSpec = motion.floatSpec(260),
        label = "notesFocusAlpha"
    )
    val notesScale by animateFloatAsState(
        targetValue = if (activeFocus == NotesTasksFocus.TASKS || isNoteDialogOpen) 0.95f else 1f,
        animationSpec = motion.floatSpec(270),
        label = "notesFocusScale"
    )

    val headerAlpha by animateFloatAsState(
        targetValue = if (isNoteDialogOpen) 0f else 1f,
        animationSpec = motion.floatSpec(220),
        label = "notesHeaderAlpha"
    )

    val qLower = searchQuery.trim().lowercase()

    // Ordered & filtered Tasks (Active high-priority tasks first, completed neatly settled at bottom)
    val filteredTasks = remember(tasks, taskFilter, qLower) {
        tasks
            .filter { t ->
                val matchesQuery = qLower.isEmpty() || t.title.lowercase().contains(qLower)
                val matchesTab = when (taskFilter) {
                    TaskFilterTab.ALL -> true
                    TaskFilterTab.ACTIVE -> !t.isCompleted
                    TaskFilterTab.TODAY -> t.scheduleTag == TaskScheduleTag.TODAY || t.scheduleTag == TaskScheduleTag.DAILY
                    TaskFilterTab.DAILY -> t.scheduleTag == TaskScheduleTag.DAILY
                    TaskFilterTab.HIGH -> t.priority == TaskPriority.HIGH
                }
                matchesQuery && matchesTab
            }
            .sortedWith(
                compareBy<TaskItem> { it.isCompleted }
                    .thenByDescending { it.priority.ordinal }
            )
    }

    val totalTaskCount = tasks.size
    val completedTaskCount = remember(tasks) { tasks.count { it.isCompleted } }
    val completedNonDailyCount = remember(tasks) {
        tasks.count { it.isCompleted && it.scheduleTag != TaskScheduleTag.DAILY }
    }
    val completedDailyCount = remember(tasks) {
        tasks.count { it.isCompleted && it.scheduleTag == TaskScheduleTag.DAILY }
    }
    val taskProgress by animateFloatAsState(
        targetValue = if (totalTaskCount == 0) 0f else (completedTaskCount.toFloat() / totalTaskCount.toFloat()).coerceIn(0f, 1f),
        animationSpec = motion.floatSpec(280),
        label = "taskCompletionProgress"
    )

    // Ordered & filtered Notes (Pinned first, then newest updatedAt)
    val filteredNotes = remember(notes, noteTagFilter, onlyPinnedNotes, qLower) {
        notes
            .filter { n ->
                val matchesPin = !onlyPinnedNotes || n.isPinned
                val matchesTag = noteTagFilter == null || n.tag == noteTagFilter
                val matchesQuery = qLower.isEmpty() ||
                    n.title.lowercase().contains(qLower) ||
                    n.body.lowercase().contains(qLower) ||
                    n.checklistItems.any { it.text.lowercase().contains(qLower) }
                matchesPin && matchesTag && matchesQuery
            }
            .sortedWith(
                compareByDescending<NoteItem> { it.isPinned }
                    .thenByDescending { it.updatedAt }
            )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = activeFocus != NotesTasksFocus.NONE && !isNoteDialogOpen,
                onClick = ::exitFocusMode
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = activeFocus != NotesTasksFocus.NONE,
                    onClick = ::exitFocusMode
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 120.dp)
        ) {
            // Seamless top breathing space aligned with the Home clock — double-tap reveals Hidden Space!
            item(key = "clock_aligned_spacer") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(alignedTopOffsetDp.coerceAtLeast(72.dp))
                        .pointerInput(hapticStrength) {
                            detectTapGestures(
                                onTap = {
                                    if (activeFocus != NotesTasksFocus.NONE) exitFocusMode()
                                },
                                onDoubleTap = {
                                    triggerLauncherHaptic(context, view, hapticStrength, isHeavy = true)
                                    onOpenHiddenSpace()
                                }
                            )
                        }
                )
            }

            // Scrollable Header aligned right at the Clock's top edge
            item(key = "notes_tasks_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = headerAlpha },
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassSurface(
                            modifier = Modifier.clickable(onClick = onBackToApps),
                            shape = CircleShape,
                            baseTint = palette.cardBaseTint,
                            opacity = rememberSheetGlassOpacity(),
                            cornerRadiusHint = 18.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ChevronLeft,
                                    contentDescription = "Back to apps",
                                    tint = palette.primaryTextOnCard,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Apps",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primaryTextOnCard
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (showSearchBox) palette.accent
                                        else palette.wallpaperOverlayText.copy(alpha = 0.12f)
                                    )
                                    .clickable {
                                        showSearchBox = !showSearchBox
                                        if (!showSearchBox) searchQuery = ""
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (showSearchBox) Icons.Outlined.Close else Icons.Outlined.Search,
                                    contentDescription = "Search tasks and notes",
                                    tint = if (showSearchBox) palette.onAccent else palette.wallpaperOverlayText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Text(
                                text = when (activeFocus) {
                                    NotesTasksFocus.TASKS -> "Tasks"
                                    NotesTasksFocus.NOTES -> "Notes & Ideas"
                                    NotesTasksFocus.NONE -> "Notes & Tasks"
                                },
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.wallpaperOverlayText
                            )
                        }
                    }

                    AnimatedVisibility(visible = showSearchBox) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    text = "Filter tasks, ideas & checklists...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.secondaryTextOnCard.copy(alpha = 0.72f)
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Clear query",
                                            tint = palette.secondaryTextOnCard,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = palette.cardBaseTint.copy(alpha = cardOpacity),
                                unfocusedContainerColor = palette.cardBaseTint.copy(alpha = cardOpacity),
                                focusedTextColor = palette.primaryTextOnCard,
                                unfocusedTextColor = palette.primaryTextOnCard,
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.borderColor
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // TASKS ("Today") Card — Priorities, Daily Habits, Live Progress, Inline Edit & Filters
            item(key = "tasks_card") {
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = tasksAlpha
                            scaleX = tasksScale
                            scaleY = tasksScale
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (activeFocus == NotesTasksFocus.NOTES) {
                                exitFocusMode()
                            } else {
                                activeFocus = NotesTasksFocus.TASKS
                            }
                        },
                    shape = RoundedCornerShape(24.dp),
                    baseTint = palette.cardBaseTint,
                    opacity = cardOpacity,
                    cornerRadiusHint = 24.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Card Header + Clear Done / Reset Daily Quick Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Tasks & Habits",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.primaryTextOnCard
                                )
                                Text(
                                    text = if (totalTaskCount == 0) {
                                        "Ready for today"
                                    } else {
                                        "$completedTaskCount of $totalTaskCount done"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondaryTextOnCard
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (completedDailyCount > 0) {
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(palette.secondaryTextOnCard.copy(alpha = 0.14f))
                                            .clickable(enabled = activeFocus != NotesTasksFocus.NOTES) {
                                                triggerLauncherHaptic(context, view, hapticStrength)
                                                onResetDailyTasks()
                                            }
                                            .padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Refresh,
                                            contentDescription = "Reset daily tasks",
                                            tint = palette.accent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Daily",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.primaryTextOnCard
                                        )
                                    }
                                }

                                if (completedNonDailyCount > 0) {
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(palette.secondaryTextOnCard.copy(alpha = 0.14f))
                                            .clickable(enabled = activeFocus != NotesTasksFocus.NOTES) {
                                                triggerLauncherHaptic(context, view, hapticStrength)
                                                onClearCompletedTasks()
                                            }
                                            .padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DoneAll,
                                            contentDescription = "Clear completed tasks",
                                            tint = palette.accent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Clear ($completedNonDailyCount)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.primaryTextOnCard
                                        )
                                    }
                                }
                            }
                        }

                        // Thin Progress Bar
                        if (totalTaskCount > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(palette.secondaryTextOnCard.copy(alpha = 0.16f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(taskProgress)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(palette.accent)
                                )
                            }
                        }

                        // Filter Chips when focused or filtered
                        AnimatedVisibility(visible = activeFocus == NotesTasksFocus.TASKS || taskFilter != TaskFilterTab.ALL) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TaskFilterTab.entries.forEach { tab ->
                                    val selected = taskFilter == tab
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) palette.accent
                                                else palette.secondaryTextOnCard.copy(alpha = 0.13f)
                                            )
                                            .clickable {
                                                activeFocus = NotesTasksFocus.TASKS
                                                taskFilter = tab
                                            }
                                            .padding(horizontal = 11.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) palette.onAccent else palette.primaryTextOnCard
                                        )
                                    }
                                }
                            }
                        }

                        // Task Rows
                        filteredTasks.forEach { task ->
                            val isEditingThisTask = editingTaskId == task.id
                            if (isEditingThisTask) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = editingTaskTitle,
                                        onValueChange = { editingTaskTitle = it },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(
                                            onDone = {
                                                if (editingTaskTitle.isNotBlank()) {
                                                    onUpdateTask(task.id, editingTaskTitle.trim(), task.priority, task.scheduleTag)
                                                }
                                                editingTaskId = null
                                            }
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            if (editingTaskTitle.isNotBlank()) {
                                                onUpdateTask(task.id, editingTaskTitle.trim(), task.priority, task.scheduleTag)
                                            }
                                            editingTaskId = null
                                        },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(palette.accent)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = "Save task",
                                            tint = palette.onAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = task.isCompleted,
                                        enabled = activeFocus != NotesTasksFocus.NOTES,
                                        onCheckedChange = {
                                            triggerLauncherHaptic(context, view, hapticStrength)
                                            activeFocus = NotesTasksFocus.TASKS
                                            onToggleTask(task.id)
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = palette.accent,
                                            checkmarkColor = palette.onAccent,
                                            uncheckedColor = palette.secondaryTextOnCard
                                        )
                                    )

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .combinedClickable(
                                                enabled = activeFocus != NotesTasksFocus.NOTES,
                                                onClick = {
                                                    triggerLauncherHaptic(context, view, hapticStrength)
                                                    activeFocus = NotesTasksFocus.TASKS
                                                    onToggleTask(task.id)
                                                },
                                                onLongClick = {
                                                    triggerLauncherHaptic(context, view, hapticStrength, isHeavy = true)
                                                    activeFocus = NotesTasksFocus.TASKS
                                                    editingTaskId = task.id
                                                    editingTaskTitle = task.title
                                                }
                                            )
                                            .padding(vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                textDecoration = if (task.isCompleted) {
                                                    TextDecoration.LineThrough
                                                } else {
                                                    TextDecoration.None
                                                }
                                            ),
                                            color = if (task.isCompleted) {
                                                palette.secondaryTextOnCard
                                            } else {
                                                palette.primaryTextOnCard
                                            }
                                        )
                                    }

                                    // Interactive Priority & Schedule Tag Chips (tap to cycle!)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (task.priority != TaskPriority.NORMAL || activeFocus == NotesTasksFocus.TASKS) {
                                            val isHigh = task.priority == TaskPriority.HIGH
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(
                                                        when (task.priority) {
                                                            TaskPriority.HIGH -> palette.accent
                                                            TaskPriority.MEDIUM -> palette.accent.copy(alpha = 0.20f)
                                                            TaskPriority.NORMAL -> palette.secondaryTextOnCard.copy(alpha = 0.12f)
                                                        }
                                                    )
                                                    .clickable(enabled = activeFocus != NotesTasksFocus.NOTES) {
                                                        triggerLauncherHaptic(context, view, hapticStrength)
                                                        val entries = TaskPriority.entries
                                                        val nextP = entries[(task.priority.ordinal + 1) % entries.size]
                                                        onUpdateTask(task.id, task.title, nextP, task.scheduleTag)
                                                    }
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = task.priority.badge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isHigh) palette.onAccent else palette.primaryTextOnCard
                                                )
                                            }
                                        }

                                        if (task.scheduleTag != TaskScheduleTag.TODAY || activeFocus == NotesTasksFocus.TASKS) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(palette.secondaryTextOnCard.copy(alpha = 0.12f))
                                                    .clickable(enabled = activeFocus != NotesTasksFocus.NOTES) {
                                                        triggerLauncherHaptic(context, view, hapticStrength)
                                                        val entries = TaskScheduleTag.entries
                                                        val nextS = entries[(task.scheduleTag.ordinal + 1) % entries.size]
                                                        onUpdateTask(task.id, task.title, task.priority, nextS)
                                                    }
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = task.scheduleTag.displayName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.secondaryTextOnCard
                                                )
                                            }
                                        }

                                        if (activeFocus == NotesTasksFocus.TASKS) {
                                            IconButton(
                                                onClick = {
                                                    editingTaskId = task.id
                                                    editingTaskTitle = task.title
                                                },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Edit,
                                                    contentDescription = "Edit task",
                                                    tint = palette.secondaryTextOnCard.copy(alpha = 0.75f),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }

                                        IconButton(
                                            enabled = activeFocus != NotesTasksFocus.NOTES,
                                            onClick = {
                                                activeFocus = NotesTasksFocus.TASKS
                                                onDeleteTask(task.id)
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Delete task",
                                                tint = palette.secondaryTextOnCard.copy(alpha = 0.7f),
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Add Task Input + Optional Priority & Schedule Tag Selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newTaskText,
                                onValueChange = {
                                    activeFocus = NotesTasksFocus.TASKS
                                    newTaskText = it
                                },
                                enabled = activeFocus != NotesTasksFocus.NOTES,
                                placeholder = {
                                    Text(
                                        text = "Add a task or daily habit...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.secondaryTextOnCard.copy(alpha = 0.7f)
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (newTaskText.isNotBlank()) {
                                            onAddTask(newTaskText, draftTaskPriority, draftTaskSchedule)
                                            newTaskText = ""
                                        } else {
                                            exitFocusMode()
                                        }
                                    }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = palette.primaryTextOnCard,
                                    unfocusedTextColor = palette.primaryTextOnCard,
                                    focusedBorderColor = palette.accent,
                                    unfocusedBorderColor = palette.secondaryTextOnCard.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .onFocusChanged { state ->
                                        if (state.isFocused) {
                                            activeFocus = NotesTasksFocus.TASKS
                                        }
                                    }
                            )

                            IconButton(
                                enabled = activeFocus != NotesTasksFocus.NOTES,
                                onClick = {
                                    activeFocus = NotesTasksFocus.TASKS
                                    if (newTaskText.isNotBlank()) {
                                        triggerLauncherHaptic(context, view, hapticStrength)
                                        onAddTask(newTaskText, draftTaskPriority, draftTaskSchedule)
                                        newTaskText = ""
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = "Add task",
                                    tint = palette.onAccent
                                )
                            }
                        }

                        // Compact Priority & Schedule Pills for New Tasks (visible in focus mode)
                        AnimatedVisibility(visible = activeFocus == NotesTasksFocus.TASKS) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TaskPriority.entries.forEach { p ->
                                    val selected = draftTaskPriority == p
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) palette.accent
                                                else palette.secondaryTextOnCard.copy(alpha = 0.12f)
                                            )
                                            .clickable { draftTaskPriority = p }
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "${p.badge} ${p.displayName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) palette.onAccent else palette.primaryTextOnCard
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(4.dp))

                                TaskScheduleTag.entries.forEach { s ->
                                    val selected = draftTaskSchedule == s
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) palette.accent.copy(alpha = 0.24f)
                                                else palette.secondaryTextOnCard.copy(alpha = 0.10f)
                                            )
                                            .border(
                                                0.75.dp,
                                                if (selected) palette.accent else palette.borderColor.copy(alpha = 0.2f),
                                                CircleShape
                                            )
                                            .clickable { draftTaskSchedule = s }
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = s.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.primaryTextOnCard
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // IDEAS & NOTES Section Header + New Note / New Checklist Buttons + Tag Filters
            item(key = "notes_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = notesAlpha
                            scaleX = notesScale
                            scaleY = notesScale
                        },
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (activeFocus == NotesTasksFocus.TASKS) {
                                    exitFocusMode()
                                } else {
                                    activeFocus = NotesTasksFocus.NOTES
                                }
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "IDEAS & NOTES",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.wallpaperOverlayText.copy(alpha = 0.9f)
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassSurface(
                                modifier = Modifier.clickable(enabled = activeFocus != NotesTasksFocus.TASKS) {
                                    activeFocus = NotesTasksFocus.NOTES
                                    createAsChecklist = true
                                    isCreatingNote = true
                                },
                                shape = CircleShape,
                                baseTint = palette.cardBaseTint,
                                opacity = cardOpacity,
                                cornerRadiusHint = 18.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Checklist,
                                        contentDescription = "New checklist",
                                        tint = palette.accent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Checklist",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.primaryTextOnCard
                                    )
                                }
                            }

                            GlassSurface(
                                modifier = Modifier.clickable(enabled = activeFocus != NotesTasksFocus.TASKS) {
                                    activeFocus = NotesTasksFocus.NOTES
                                    createAsChecklist = false
                                    isCreatingNote = true
                                },
                                shape = CircleShape,
                                baseTint = palette.cardBaseTint,
                                opacity = cardOpacity,
                                cornerRadiusHint = 18.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = "New note",
                                        tint = palette.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "New Note",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.primaryTextOnCard
                                    )
                                }
                            }
                        }
                    }

                    // Tag & Pin Filter Chips (shown when Notes exist > 1 or focused)
                    if (notes.size > 1 || activeFocus == NotesTasksFocus.NOTES || onlyPinnedNotes || noteTagFilter != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val allSelected = !onlyPinnedNotes && noteTagFilter == null
                            FilterTagChip("All", allSelected) {
                                onlyPinnedNotes = false
                                noteTagFilter = null
                            }
                            FilterTagChip("Pinned", onlyPinnedNotes) {
                                onlyPinnedNotes = !onlyPinnedNotes
                            }
                            NoteCategoryTag.entries.forEach { cat ->
                                val selected = noteTagFilter == cat
                                FilterTagChip(cat.displayName, selected) {
                                    noteTagFilter = if (selected) null else cat
                                }
                            }
                        }
                    }
                }
            }

            // Note Cards (Interactive Checklists, Pin to Top, Convert to Tasks, Relative Timestamp)
            items(
                items = filteredNotes,
                key = { "note_${it.id}" }
            ) { note ->
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = notesAlpha
                            scaleX = notesScale
                            scaleY = notesScale
                        }
                        .clickable {
                            if (activeFocus == NotesTasksFocus.TASKS) {
                                exitFocusMode()
                            } else {
                                activeFocus = NotesTasksFocus.NOTES
                                editingNote = note
                            }
                        },
                    shape = RoundedCornerShape(22.dp),
                    baseTint = palette.cardBaseTint,
                    opacity = cardOpacity,
                    borderColor = if (note.isPinned) palette.accent.copy(alpha = 0.48f) else palette.borderColor,
                    cornerRadiusHint = 22.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = note.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.primaryTextOnCard,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(palette.secondaryTextOnCard.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = note.tag.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.secondaryTextOnCard
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    enabled = activeFocus != NotesTasksFocus.TASKS,
                                    onClick = {
                                        triggerLauncherHaptic(context, view, hapticStrength)
                                        onToggleNotePin(note.id)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PushPin,
                                        contentDescription = if (note.isPinned) "Unpin note" else "Pin note",
                                        tint = if (note.isPinned) palette.accent else palette.secondaryTextOnCard.copy(alpha = 0.55f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                IconButton(
                                    enabled = activeFocus != NotesTasksFocus.TASKS,
                                    onClick = {
                                        triggerLauncherHaptic(context, view, hapticStrength)
                                        onConvertNoteToTasks(note)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AddTask,
                                        contentDescription = "Send lines to Tasks",
                                        tint = palette.secondaryTextOnCard.copy(alpha = 0.72f),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }

                                IconButton(
                                    enabled = activeFocus != NotesTasksFocus.TASKS,
                                    onClick = {
                                        activeFocus = NotesTasksFocus.NOTES
                                        onDeleteNote(note.id)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete note",
                                        tint = palette.secondaryTextOnCard.copy(alpha = 0.7f),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }

                        if (note.isChecklist && note.checklistItems.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                note.checklistItems.forEach { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(enabled = activeFocus != NotesTasksFocus.TASKS) {
                                                triggerLauncherHaptic(context, view, hapticStrength)
                                                onToggleNoteChecklistItem(note.id, item.id)
                                            }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (item.isChecked) {
                                                Icons.Outlined.CheckBox
                                            } else {
                                                Icons.Outlined.CheckBoxOutlineBlank
                                            },
                                            contentDescription = null,
                                            tint = if (item.isChecked) palette.secondaryTextOnCard else palette.accent,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Text(
                                            text = item.text,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                                            ),
                                            color = if (item.isChecked) palette.secondaryTextOnCard else palette.primaryTextOnCard
                                        )
                                    }
                                }
                            }
                        } else if (note.body.isNotBlank()) {
                            Text(
                                text = note.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.secondaryTextOnCard
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatRelativeNoteTime(note.updatedAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryTextOnCard.copy(alpha = 0.65f)
                            )
                            if (note.isChecklist && note.checklistItems.isNotEmpty()) {
                                val done = note.checklistItems.count { it.isChecked }
                                Text(
                                    text = "$done/${note.checklistItems.size} checked",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent
                                )
                            }
                        }
                    }
                }
            }

            // Generous tappable empty space below cards so tapping outside always dismisses focus mode cleanly
            if (activeFocus != NotesTasksFocus.NONE) {
                item(key = "tap_outside_zone") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = ::exitFocusMode
                            )
                    )
                }
            }
        }

        // Thumb-Reachable Bottom Floating Action Pill when focused
        AnimatedVisibility(
            visible = activeFocus != NotesTasksFocus.NONE && !isNoteDialogOpen,
            enter = motion.sheetSlideEnter(fromTop = false),
            exit = motion.sheetSlideExit(toTop = false),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 18.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeFocus == NotesTasksFocus.NOTES) {
                    GlassSurface(
                        modifier = Modifier.clickable {
                            createAsChecklist = false
                            isCreatingNote = true
                        },
                        shape = CircleShape,
                        baseTint = palette.cardBaseTint,
                        opacity = rememberSheetGlassOpacity(),
                        cornerRadiusHint = 22.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Add idea",
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "New Idea",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.primaryTextOnCard
                            )
                        }
                    }
                }

                GlassSurface(
                    modifier = Modifier.clickable(onClick = ::exitFocusMode),
                    shape = CircleShape,
                    baseTint = palette.accent,
                    opacity = rememberSheetGlassOpacity().coerceAtLeast(0.62f),
                    cornerRadiusHint = 22.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Done editing",
                            tint = palette.onAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onAccent
                        )
                    }
                }
            }
        }

        // Smooth Note / Checklist Create & Edit Overlay (tapping outside saves automatically!)
        AnimatedVisibility(
            visible = isNoteDialogOpen,
            enter = fadeIn(tween(220)) + scaleIn(tween(260, easing = FastOutSlowInEasing), initialScale = 0.93f),
            exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.95f)
        ) {
            NoteEditorOverlay(
                existingNote = editingNote,
                defaultChecklistMode = createAsChecklist,
                hapticStrength = hapticStrength,
                onDismiss = {
                    isCreatingNote = false
                    editingNote = null
                    exitFocusMode()
                },
                onConvertToTasks = { draft ->
                    onConvertNoteToTasks(draft)
                },
                onSave = { title, body, isPinned, tag, isChecklist, checklistItems ->
                    val existing = editingNote
                    if (existing == null) {
                        onAddNote(title, body, isPinned, tag, isChecklist, checklistItems)
                    } else {
                        onUpdateNote(existing.id, title, body, isPinned, tag, isChecklist, checklistItems)
                    }
                    isCreatingNote = false
                    editingNote = null
                }
            )
        }
    }
}

@Composable
private fun FilterTagChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalGlassPalette.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(
                if (selected) palette.accent
                else palette.cardBaseTint.copy(alpha = 0.55f)
            )
            .border(
                0.75.dp,
                if (selected) palette.accent else palette.borderColor,
                CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.onAccent else palette.primaryTextOnCard
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteEditorOverlay(
    existingNote: NoteItem?,
    defaultChecklistMode: Boolean,
    hapticStrength: HapticStrength,
    onDismiss: () -> Unit,
    onConvertToTasks: (NoteItem) -> Unit,
    onSave: (
        title: String,
        body: String,
        isPinned: Boolean,
        tag: NoteCategoryTag,
        isChecklist: Boolean,
        checklistItems: List<NoteChecklistItem>
    ) -> Unit
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val view = LocalView.current

    var title by remember(existingNote) { mutableStateOf(existingNote?.title.orEmpty()) }
    var body by remember(existingNote) { mutableStateOf(existingNote?.body.orEmpty()) }
    var isPinned by remember(existingNote) { mutableStateOf(existingNote?.isPinned ?: false) }
    var isChecklist by remember(existingNote, defaultChecklistMode) {
        mutableStateOf(existingNote?.isChecklist ?: defaultChecklistMode)
    }
    var tag by remember(existingNote, defaultChecklistMode) {
        mutableStateOf(
            existingNote?.tag ?: if (defaultChecklistMode) NoteCategoryTag.LIST else NoteCategoryTag.IDEA
        )
    }
    val checklistItems = remember(existingNote) {
        mutableStateListOf<NoteChecklistItem>().apply {
            addAll(existingNote?.checklistItems.orEmpty())
        }
    }
    var newChecklistText by remember { mutableStateOf("") }

    fun flushPendingChecklistInput() {
        val clean = newChecklistText.trim()
        if (clean.isNotEmpty()) {
            checklistItems.add(NoteChecklistItem(UUID.randomUUID().toString(), clean, false))
            newChecklistText = ""
        }
    }

    fun hasMeaningfulContent(): Boolean {
        return title.isNotBlank() || body.isNotBlank() || checklistItems.isNotEmpty() || newChecklistText.isNotBlank()
    }

    fun buildPlainExportText(): String {
        val sb = StringBuilder()
        if (title.isNotBlank()) sb.appendLine(title.trim())
        if (isChecklist) {
            checklistItems.forEach { item ->
                sb.appendLine("${if (item.isChecked) "[x]" else "[ ]"} ${item.text}")
            }
        } else if (body.isNotBlank()) {
            sb.append(body.trim())
        }
        return sb.toString().trim()
    }

    fun commitSave() {
        flushPendingChecklistInput()
        if (hasMeaningfulContent()) {
            onSave(title, body, isPinned, tag, isChecklist, checklistItems.toList())
        } else {
            onDismiss()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = ::commitSave
            )
            .imePadding()
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false, onClick = {}),
            shape = RoundedCornerShape(28.dp),
            baseTint = palette.dialogBaseTint,
            opacity = rememberSheetGlassOpacity(),
            cornerRadiusHint = 28.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                // Editor Top Bar: Title + Pin / Mode Toggle / Copy / Share
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (existingNote == null) {
                            if (isChecklist) "New Checklist" else "New Idea / Note"
                        } else {
                            "Edit Note"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryTextOnCard
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Switch between Text Note & Interactive Checklist!
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (isChecklist) palette.accent.copy(alpha = 0.20f)
                                    else palette.secondaryTextOnCard.copy(alpha = 0.14f)
                                )
                                .clickable {
                                    triggerLauncherHaptic(context, view, hapticStrength)
                                    if (!isChecklist && checklistItems.isEmpty() && body.isNotBlank()) {
                                        body.lines()
                                            .map { it.trim().removePrefix("- ").removePrefix("* ") }
                                            .filter { it.isNotEmpty() }
                                            .forEach { line ->
                                                checklistItems.add(
                                                    NoteChecklistItem(UUID.randomUUID().toString(), line, false)
                                                )
                                            }
                                    } else if (isChecklist && body.isBlank() && checklistItems.isNotEmpty()) {
                                        body = checklistItems.joinToString("\n") { "- ${it.text}" }
                                    }
                                    isChecklist = !isChecklist
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isChecklist) Icons.Outlined.Checklist else Icons.Outlined.Notes,
                                    contentDescription = "Toggle checklist mode",
                                    tint = palette.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isChecklist) "Checklist" else "Text",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primaryTextOnCard
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                triggerLauncherHaptic(context, view, hapticStrength)
                                isPinned = !isPinned
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PushPin,
                                contentDescription = "Pin note",
                                tint = if (isPinned) palette.accent else palette.secondaryTextOnCard,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val text = buildPlainExportText()
                                if (text.isNotEmpty()) {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("GlassLauncher Note", text))
                                    triggerLauncherHaptic(context, view, hapticStrength)
                                }
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy note",
                                tint = palette.secondaryTextOnCard,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val text = buildPlainExportText()
                                if (text.isNotEmpty()) {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, title.ifBlank { "Note" })
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Note"))
                                    }
                                }
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = "Share note",
                                tint = palette.secondaryTextOnCard,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                // Category Tag Pills
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NoteCategoryTag.entries.forEach { cat ->
                        val selected = tag == cat
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (selected) palette.accent
                                    else palette.secondaryTextOnCard.copy(alpha = 0.13f)
                                )
                                .clickable { tag = cat }
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = cat.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) palette.onAccent else palette.primaryTextOnCard
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (isChecklist) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        checklistItems.forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = item.isChecked,
                                    onCheckedChange = { checked ->
                                        checklistItems[idx] = item.copy(isChecked = checked)
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = palette.accent,
                                        checkmarkColor = palette.onAccent,
                                        uncheckedColor = palette.secondaryTextOnCard
                                    )
                                )
                                Text(
                                    text = item.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (item.isChecked) palette.secondaryTextOnCard else palette.primaryTextOnCard,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { checklistItems.removeAt(idx) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Remove item",
                                        tint = palette.secondaryTextOnCard,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newChecklistText,
                                onValueChange = { newChecklistText = it },
                                placeholder = { Text("Add checklist item...") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = { flushPendingChecklistInput() }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = ::flushPendingChecklistInput,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = "Add item",
                                    tint = palette.onAccent
                                )
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Write your thoughts...") },
                        minLines = 4,
                        maxLines = 8,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 1-Tap "→ To Tasks" converts note lines / checklist items into actionable Tasks!
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.secondaryTextOnCard.copy(alpha = 0.14f))
                            .clickable {
                                flushPendingChecklistInput()
                                if (hasMeaningfulContent()) {
                                    triggerLauncherHaptic(context, view, hapticStrength)
                                    val tempNote = NoteItem(
                                        id = existingNote?.id ?: "draft",
                                        title = title.ifBlank { "Idea" },
                                        body = body,
                                        isPinned = isPinned,
                                        tag = tag,
                                        isChecklist = isChecklist,
                                        checklistItems = checklistItems.toList()
                                    )
                                    onConvertToTasks(tempNote)
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddTask,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Send to Tasks",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primaryTextOnCard
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancel", color = palette.secondaryTextOnCard)
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.accent)
                                .clickable(onClick = ::commitSave)
                                .padding(horizontal = 20.dp, vertical = 11.dp)
                        ) {
                            Text(
                                text = "Save",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.onAccent
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatRelativeNoteTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    val diffMs = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
    val mins = diffMs / 60_000L
    val hours = mins / 60L
    return when {
        mins < 1L -> "Updated just now"
        mins < 60L -> "Updated ${mins}m ago"
        hours < 24L -> "Updated ${hours}h ago"
        else -> "Updated ${SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMs))}"
    }
}
