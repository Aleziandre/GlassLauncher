package com.glasslauncher.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BubbleChart
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glasslauncher.app.data.AppFolder
import com.glasslauncher.app.data.AppNotificationItem
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import com.glasslauncher.app.ui.theme.rememberSheetGlassOpacity

@Composable
fun AppContextDialog(
    app: InstalledApp,
    isFavorite: Boolean,
    folders: List<AppFolder>,
    shortcuts: List<com.glasslauncher.app.data.AppShortcutItem>,
    hasShortcutAccess: Boolean,
    notifications: List<AppNotificationItem>,
    hasNotificationAccess: Boolean,
    onDismiss: () -> Unit,
    onOpenApp: () -> Unit,
    onOpenInFloatingBubble: () -> Unit,
    onLaunchShortcut: (com.glasslauncher.app.data.AppShortcutItem) -> Unit,
    onOpenDefaultHomeSettings: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRenameApp: (String) -> Unit,
    onToggleInFolder: (folderId: String) -> Unit,
    onCreateFolderWithApp: (folderName: String) -> Unit,
    onDismissNotifications: () -> Unit,
    onHideApp: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    onGrantNotificationAccess: () -> Unit
) {
    val palette = LocalGlassPalette.current
    var showNotificationsExpanded by remember { mutableStateOf(false) }
    var showRenameEditor by remember { mutableStateOf(false) }
    var renameText by remember(app.packageName) { mutableStateOf(app.label) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    val notificationSummary = when {
        !hasNotificationAccess -> "Enable notification access to preview alerts"
        notifications.isEmpty() -> "No new notifications"
        else -> {
            val first = notifications.first()
            val snippet = listOf(first.title, first.text).filter { it.isNotBlank() }.joinToString(": ")
            if (notifications.size == 1) snippet else "${notifications.size} unread · $snippet"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .clickable(onClick = onDismiss)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        contentAlignment = Alignment.BottomCenter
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
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.primaryTextOnCard,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = notificationSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondaryTextOnCard,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close app options",
                            tint = palette.primaryTextOnCard
                        )
                    }
                }

                // Real Android App Shortcuts (Camera selfie/video, Messages chats, YouTube search, etc.)
                if (shortcuts.isNotEmpty()) {
                    HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.2f))
                    Text(
                        text = "SHORTCUTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryTextOnCard,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.accent.copy(alpha = 0.08f))
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        shortcuts.forEach { shortcut ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onDismiss()
                                        onLaunchShortcut(shortcut)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (shortcut.icon != null) {
                                    ThemedAppIcon(
                                        drawable = shortcut.icon,
                                        contentDescription = null,
                                        iconStyle = com.glasslauncher.app.data.IconStyleOption.ORIGINAL_COLOR,
                                        size = 24.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = shortcut.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.primaryTextOnCard,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else if (!hasShortcutAccess) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accent.copy(alpha = 0.09f))
                            .clickable {
                                onDismiss()
                                onOpenDefaultHomeSettings()
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Set GlassLauncher as default Home to unlock app shortcuts",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent
                        )
                    }
                }

                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.2f))

                // Expanded Notifications Preview
                if (showNotificationsExpanded && notifications.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.accent.copy(alpha = 0.10f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        notifications.take(4).forEach { notif ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (notif.title.isNotBlank()) {
                                    Text(
                                        text = notif.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.primaryTextOnCard,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (notif.text.isNotBlank()) {
                                    Text(
                                        text = notif.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.secondaryTextOnCard,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Inline Rename App Editor
                if (showRenameEditor) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.accent.copy(alpha = 0.09f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = renameText,
                            onValueChange = { renameText = it },
                            label = { Text("Custom app name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = {
                                onRenameApp("")
                                showRenameEditor = false
                                onDismiss()
                            }) {
                                Text("Reset", color = palette.secondaryTextOnCard)
                            }
                            TextButton(onClick = {
                                onRenameApp(renameText)
                                showRenameEditor = false
                                onDismiss()
                            }) {
                                Text("Save", color = palette.accent)
                            }
                        }
                    }
                }

                // Inline Add-to-Folder Picker
                if (showFolderPicker) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.accent.copy(alpha = 0.09f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Assign to Folder",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryTextOnCard
                        )
                        folders.forEach { folder ->
                            val isInFolder = app.packageName in folder.packageNames
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onToggleInFolder(folder.id) }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.primaryTextOnCard
                                )
                                if (isInFolder) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = "In folder",
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newFolderName,
                                onValueChange = { newFolderName = it },
                                placeholder = { Text("New folder name...") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    if (newFolderName.isNotBlank()) {
                                        onCreateFolderWithApp(newFolderName)
                                        newFolderName = ""
                                        showFolderPicker = false
                                        onDismiss()
                                    }
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CreateNewFolder,
                                    contentDescription = "Create folder",
                                    tint = palette.onAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                ContextMenuRow(
                    icon = Icons.Outlined.Notifications,
                    label = when {
                        !hasNotificationAccess -> "Enable Notification Access"
                        notifications.isEmpty() -> "Open App"
                        showNotificationsExpanded -> "Hide Notifications"
                        else -> "View Notifications (${notifications.size})"
                    },
                    iconTint = palette.accent,
                    textColor = palette.primaryTextOnCard,
                    onClick = {
                        when {
                            !hasNotificationAccess -> {
                                onDismiss()
                                onGrantNotificationAccess()
                            }
                            notifications.isEmpty() -> {
                                onDismiss()
                                onOpenApp()
                            }
                            else -> showNotificationsExpanded = !showNotificationsExpanded
                        }
                    }
                )

                if (notifications.isNotEmpty()) {
                    ContextMenuRow(
                        icon = Icons.Outlined.NotificationsOff,
                        label = "Dismiss Notifications",
                        iconTint = palette.secondaryTextOnCard,
                        textColor = palette.primaryTextOnCard,
                        onClick = {
                            onDismissNotifications()
                            onDismiss()
                        }
                    )
                }

                ContextMenuRow(
                    icon = Icons.Outlined.BubbleChart,
                    label = "Open as Floating Bubble",
                    iconTint = palette.accent,
                    textColor = palette.primaryTextOnCard,
                    onClick = {
                        onDismiss()
                        onOpenInFloatingBubble()
                    }
                )

                ContextMenuRow(
                    icon = Icons.Outlined.PushPin,
                    label = if (isFavorite) "Unpin from Favorites" else "Pin to Favorites",
                    iconTint = palette.secondaryTextOnCard,
                    textColor = palette.primaryTextOnCard,
                    onClick = {
                        onToggleFavorite()
                        onDismiss()
                    }
                )

                ContextMenuRow(
                    icon = Icons.Outlined.Folder,
                    label = if (showFolderPicker) "Close Folder Picker" else "Add to Folder",
                    iconTint = palette.secondaryTextOnCard,
                    textColor = palette.primaryTextOnCard,
                    onClick = { showFolderPicker = !showFolderPicker }
                )

                ContextMenuRow(
                    icon = Icons.Outlined.DriveFileRenameOutline,
                    label = if (showRenameEditor) "Cancel Rename" else "Rename App",
                    iconTint = palette.secondaryTextOnCard,
                    textColor = palette.primaryTextOnCard,
                    onClick = { showRenameEditor = !showRenameEditor }
                )

                ContextMenuRow(
                    icon = Icons.Outlined.VisibilityOff,
                    label = "Hide App",
                    iconTint = palette.secondaryTextOnCard,
                    textColor = palette.primaryTextOnCard,
                    onClick = {
                        onHideApp()
                        onDismiss()
                    }
                )

                ContextMenuRow(
                    icon = Icons.Outlined.Info,
                    label = "App Info",
                    iconTint = palette.secondaryTextOnCard,
                    textColor = palette.primaryTextOnCard,
                    onClick = {
                        onDismiss()
                        onOpenAppInfo()
                    }
                )

                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.2f))

                ContextMenuRow(
                    icon = Icons.Outlined.Delete,
                    label = "Uninstall",
                    iconTint = palette.error,
                    textColor = palette.error,
                    onClick = {
                        onDismiss()
                        onUninstall()
                    }
                )

                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}

@Composable
private fun ContextMenuRow(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor
        )
    }
}
