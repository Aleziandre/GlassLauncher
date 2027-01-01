package com.glasslauncher.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.DeleteOutline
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glasslauncher.app.data.HapticStrength
import com.glasslauncher.app.data.NoteItem
import com.glasslauncher.app.data.TaskItem
import com.glasslauncher.app.ui.components.triggerLauncherHaptic
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import com.glasslauncher.app.ui.theme.LocalMotionConfig
import com.glasslauncher.app.ui.theme.rememberCardGlassOpacity
import com.glasslauncher.app.ui.theme.rememberSheetGlassOpacity

private enum class NotesTasksFocus {
    NONE,
    TASKS,
    NOTES
}

@Composable
fun NotesTasksPanel(
    tasks: List<TaskItem>,
    notes: List<NoteItem>,
    alignedTopOffsetDp: Dp,
    hapticStrength: HapticStrength = HapticStrength.CRISP,
    onAddTask: (String) -> Unit,
    onToggleTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onAddNote: (title: String, body: String) -> Unit,
    onUpdateNote: (id: String, title: String, body: String) -> Unit,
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
    var editingNote by remember { mutableStateOf<NoteItem?>(null) }
    var isCreatingNote by remember { mutableStateOf(false) }
    var activeFocus by remember { mutableStateOf(NotesTasksFocus.NONE) }

    val isNoteDialogOpen = isCreatingNote || editingNote != null

    fun exitFocusMode() {
        focusManager.clearFocus()
        activeFocus = NotesTasksFocus.NONE
    }

    BackHandler(enabled = isNoteDialogOpen || activeFocus != NotesTasksFocus.NONE) {
        if (isNoteDialogOpen) {
            isCreatingNote = false
            editingNote = null
        } else {
            exitFocusMode()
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
            contentPadding = PaddingValues(bottom = 110.dp)
        ) {
            // Seamless top breathing space aligned with the Home clock — double-tap here reveals Hidden Space!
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = headerAlpha },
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

            // TASKS ("Today") Card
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
                                // Tapping faded background area exits focus mode smoothly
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
                                Text(
                                    text = "${tasks.size} items",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondaryTextOnCard
                                )
                            }

                            tasks.forEach { task ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = task.isCompleted,
                                        enabled = activeFocus != NotesTasksFocus.NOTES,
                                        onCheckedChange = {
                                            activeFocus = NotesTasksFocus.TASKS
                                            onToggleTask(task.id)
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = palette.accent,
                                            checkmarkColor = palette.onAccent,
                                            uncheckedColor = palette.secondaryTextOnCard
                                        )
                                    )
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
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable(enabled = activeFocus != NotesTasksFocus.NOTES) {
                                                activeFocus = NotesTasksFocus.TASKS
                                                onToggleTask(task.id)
                                            }
                                            .padding(vertical = 8.dp)
                                    )
                                    IconButton(
                                        enabled = activeFocus != NotesTasksFocus.NOTES,
                                        onClick = {
                                            activeFocus = NotesTasksFocus.TASKS
                                            onDeleteTask(task.id)
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete task",
                                            tint = palette.secondaryTextOnCard.copy(alpha = 0.7f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            // Add Task Input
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
                                            text = "Add a task...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.secondaryTextOnCard.copy(alpha = 0.7f)
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (newTaskText.isNotBlank()) {
                                                onAddTask(newTaskText)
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
                                            onAddTask(newTaskText)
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
                        }
                    }
                }

                // IDEAS & NOTES Section Header
                item(key = "notes_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                alpha = notesAlpha
                                scaleX = notesScale
                                scaleY = notesScale
                            }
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
                        GlassSurface(
                            modifier = Modifier.clickable(enabled = activeFocus != NotesTasksFocus.TASKS) {
                                activeFocus = NotesTasksFocus.NOTES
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

                // Note Cards
                items(
                    items = notes,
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
                        cornerRadiusHint = 22.dp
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
                                    text = note.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.primaryTextOnCard,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    enabled = activeFocus != NotesTasksFocus.TASKS,
                                    onClick = {
                                        activeFocus = NotesTasksFocus.NOTES
                                        onDeleteNote(note.id)
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete note",
                                        tint = palette.secondaryTextOnCard.copy(alpha = 0.7f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (note.body.isNotBlank()) {
                                Text(
                                    text = note.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.secondaryTextOnCard
                                )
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

        // Thumb-Reachable Bottom Floating Action Pill when focused (instead of hard-to-reach top Done button!)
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
                        modifier = Modifier.clickable { isCreatingNote = true },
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

        // Smooth Note Create / Edit Overlay (tapping outside also saves or dismisses cleanly)
        AnimatedVisibility(
            visible = isNoteDialogOpen,
            enter = fadeIn(tween(220)) + scaleIn(tween(260, easing = FastOutSlowInEasing), initialScale = 0.93f),
            exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.95f)
        ) {
            NoteEditorOverlay(
                initialTitle = editingNote?.title.orEmpty(),
                initialBody = editingNote?.body.orEmpty(),
                isNew = editingNote == null,
                onDismiss = {
                    isCreatingNote = false
                    editingNote = null
                    exitFocusMode()
                },
                onSave = { title, body ->
                    val existing = editingNote
                    if (existing == null) {
                        onAddNote(title, body)
                    } else {
                        onUpdateNote(existing.id, title, body)
                    }
                    isCreatingNote = false
                    editingNote = null
                }
            )
        }
    }
}

@Composable
private fun NoteEditorOverlay(
    initialTitle: String,
    initialBody: String,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    val palette = LocalGlassPalette.current
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var body by remember(initialBody) { mutableStateOf(initialBody) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                // Tapping outside the editor saves non-empty notes automatically and exits cleanly!
                if (title.isNotBlank() || body.isNotBlank()) {
                    onSave(title, body)
                } else {
                    onDismiss()
                }
            }
            .imePadding()
            .padding(20.dp),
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
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isNew) "New Idea / Note" else "Edit Note",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryTextOnCard
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Write your thoughts...") },
                    minLines = 4,
                    maxLines = 8,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.secondaryTextOnCard)
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.accent)
                            .clickable { onSave(title, body) }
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
