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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.glasslauncher.app.data.AppNotificationItem
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalGlassPalette

@Composable
fun AppContextDialog(
    app: InstalledApp,
    isFavorite: Boolean,
    notifications: List<AppNotificationItem>,
    hasNotificationAccess: Boolean,
    onDismiss: () -> Unit,
    onOpenApp: () -> Unit,
    onToggleFavorite: () -> Unit,
    onHideApp: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    onGrantNotificationAccess: () -> Unit
) {
    val palette = LocalGlassPalette.current
    var showNotificationsExpanded by remember { mutableStateOf(false) }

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
            .background(palette.scrimColor)
            .clickable(onClick = onDismiss)
            .padding(horizontal = 20.dp, vertical = 28.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false, onClick = {}),
            shape = RoundedCornerShape(28.dp),
            baseTint = palette.dialogBaseTint,
            opacity = 0.92f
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

                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.2f))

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

                ContextMenuRow(
                    icon = Icons.Outlined.Notifications,
                    label = when {
                        !hasNotificationAccess -> "Enable Notification Access"
                        notifications.isEmpty() -> "Open App Notifications"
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
            .padding(horizontal = 10.dp, vertical = 12.dp),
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
