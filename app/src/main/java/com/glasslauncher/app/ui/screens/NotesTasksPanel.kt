package com.glasslauncher.app.ui.screens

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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.glasslauncher.app.data.NoteItem
import com.glasslauncher.app.data.TaskItem
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalFrostOpacity
import com.glasslauncher.app.ui.theme.LocalGlassPalette

@Composable
fun NotesTasksPanel(
    tasks: List<TaskItem>,
    notes: List<NoteItem>,
    onAddTask: (String) -> Unit,
    onToggleTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onAddNote: (title: String, body: String) -> Unit,
    onUpdateNote: (id: String, title: String, body: String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onBackToApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val frostOpacity = LocalFrostOpacity.current
    val cardOpacity = (frostOpacity + 0.48f).coerceAtMost(0.90f)

    var newTaskText by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<NoteItem?>(null) }
    var isCreatingNote by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                    text = "Notes & Tasks",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.wallpaperOverlayText
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                // Tasks ("Today") Card
                item(key = "tasks_card") {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        baseTint = palette.cardBaseTint,
                        opacity = cardOpacity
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
                                        onCheckedChange = { onToggleTask(task.id) },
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
                                            .clickable { onToggleTask(task.id) }
                                    )
                                    IconButton(
                                        onClick = { onDeleteTask(task.id) },
                                        modifier = Modifier.size(32.dp)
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
                                    onValueChange = { newTaskText = it },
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
                                    modifier = Modifier.weight(1f)
                                )

                                IconButton(
                                    onClick = {
                                        if (newTaskText.isNotBlank()) {
                                            onAddTask(newTaskText)
                                            newTaskText = ""
                                        }
                                    },
                                    modifier = Modifier
                                        .size(44.dp)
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

                // Notes / Ideas Section Header
                item(key = "notes_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "IDEAS & NOTES",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.wallpaperOverlayText.copy(alpha = 0.9f)
                        )
                        GlassSurface(
                            modifier = Modifier.clickable { isCreatingNote = true },
                            shape = CircleShape,
                            baseTint = palette.cardBaseTint,
                            opacity = 0.80f
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
                            .clickable { editingNote = note },
                        shape = RoundedCornerShape(22.dp),
                        baseTint = palette.cardBaseTint,
                        opacity = cardOpacity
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
                                    onClick = { onDeleteNote(note.id) },
                                    modifier = Modifier.size(30.dp)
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
            }
        }

        // Note Create / Edit Frosted Dialog Overlay
        if (isCreatingNote || editingNote != null) {
            NoteEditorOverlay(
                initialTitle = editingNote?.title.orEmpty(),
                initialBody = editingNote?.body.orEmpty(),
                isNew = editingNote == null,
                onDismiss = {
                    isCreatingNote = false
                    editingNote = null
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
            .background(palette.scrimColor)
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false, onClick = {}),
            shape = RoundedCornerShape(28.dp),
            baseTint = palette.dialogBaseTint,
            opacity = 0.95f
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
                            .padding(horizontal = 18.dp, vertical = 10.dp)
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
