package com.glasslauncher.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glasslauncher.app.data.IconStyleOption
import com.glasslauncher.app.data.InstalledApp
import com.glasslauncher.app.ui.theme.GlassSurface
import com.glasslauncher.app.ui.theme.LocalGlassPalette
import com.glasslauncher.app.ui.theme.rememberSheetGlassOpacity

/**
 * Private theme-matched Hidden Space vault for launching, hiding, and unhiding apps.
 * Accessible by double-tapping the top breathing area above Notes & Tasks, double-tapping
 * the Home top space (when assigned), long-pressing the Home top space, or from Settings / Dial.
 */
@Composable
fun HiddenSpaceDialog(
    hiddenApps: List<InstalledApp>,
    visibleApps: List<InstalledApp>,
    iconStyle: IconStyleOption,
    onLaunchApp: (InstalledApp) -> Unit,
    onToggleHidden: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalGlassPalette.current
    var showAddPicker by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredVisible = remember(visibleApps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) visibleApps else visibleApps.filter { it.label.lowercase().contains(q) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .clickable(onClick = onDismiss)
            .padding(horizontal = 18.dp, vertical = 24.dp),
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Hidden Space",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryTextOnCard
                            )
                            Text(
                                text = "${hiddenApps.size} hidden · Double-tap above Notes & Tasks anytime",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryTextOnCard
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close hidden space",
                            tint = palette.primaryTextOnCard
                        )
                    }
                }

                // Mode Switcher Pills: Hidden Vault vs Add Apps to Hide
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (!showAddPicker) palette.accent else palette.secondaryTextOnCard.copy(alpha = 0.14f))
                            .clickable { showAddPicker = false }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Hidden (${hiddenApps.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (!showAddPicker) palette.onAccent else palette.primaryTextOnCard
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (showAddPicker) palette.accent else palette.secondaryTextOnCard.copy(alpha = 0.14f))
                            .clickable { showAddPicker = true }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = if (showAddPicker) palette.onAccent else palette.primaryTextOnCard,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Hide Apps",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (showAddPicker) palette.onAccent else palette.primaryTextOnCard
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.secondaryTextOnCard.copy(alpha = 0.18f))

                if (!showAddPicker) {
                    if (hiddenApps.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VisibilityOff,
                                contentDescription = null,
                                tint = palette.secondaryTextOnCard.copy(alpha = 0.6f),
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = "No hidden apps yet",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.primaryTextOnCard
                            )
                            Text(
                                text = "Tap 'Hide Apps' above, or press & hold any app on Home → Hide App.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryTextOnCard
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(hiddenApps, key = { it.packageName }) { app ->
                                Row(
                                    modifier = Modifier
                                        .animateItem()
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.secondaryTextOnCard.copy(alpha = 0.08f))
                                        .clickable {
                                            onDismiss()
                                            onLaunchApp(app)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        ThemedAppIcon(
                                            drawable = app.icon,
                                            contentDescription = app.label,
                                            iconStyle = iconStyle,
                                            size = 30.dp
                                        )
                                        Column {
                                            Text(
                                                text = app.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.primaryTextOnCard,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Tap to open privately",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.secondaryTextOnCard
                                            )
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .border(0.75.dp, palette.accent.copy(alpha = 0.45f), CircleShape)
                                            .background(palette.accent.copy(alpha = 0.14f))
                                            .clickable { onToggleHidden(app.packageName) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Visibility,
                                                contentDescription = "Unhide ${app.label}",
                                                tint = palette.accent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Unhide",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.primaryTextOnCard
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search apps to hide...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = palette.secondaryTextOnCard
                            )
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Clear search",
                                        tint = palette.secondaryTextOnCard
                                    )
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 310.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredVisible, key = { it.packageName }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onToggleHidden(app.packageName) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    ThemedAppIcon(
                                        drawable = app.icon,
                                        contentDescription = app.label,
                                        iconStyle = iconStyle,
                                        size = 26.dp
                                    )
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.primaryTextOnCard,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "Hide",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
