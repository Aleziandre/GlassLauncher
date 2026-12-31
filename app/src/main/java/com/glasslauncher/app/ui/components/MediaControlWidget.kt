package com.glasslauncher.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glasslauncher.app.data.MediaPlaybackInfo
import com.glasslauncher.app.ui.theme.LocalGlassPalette

/**
 * Cardless, monochrome-friendly Now Playing Media Controls bar
 * usable both inline on Home and as a resizable widget on the 4-column Widget Grid.
 */
@Composable
fun MediaControlWidget(
    media: MediaPlaybackInfo?,
    hasNotificationAccess: Boolean,
    interactive: Boolean,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onRequestAccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val ink = palette.wallpaperOverlayText

    if (media == null) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .clickable(enabled = interactive && !hasNotificationAccess, onClick = onRequestAccess)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.MusicNote,
                contentDescription = null,
                tint = ink.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hasNotificationAccess) "Nothing playing" else "Now Playing",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ink.copy(alpha = 0.85f),
                    maxLines = 1
                )
                Text(
                    text = if (hasNotificationAccess) "Start audio in any music app" else "Tap to enable media controls",
                    style = MaterialTheme.typography.labelSmall,
                    color = ink.copy(alpha = 0.58f),
                    maxLines = 1
                )
            }
        }
        return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .semantics {
                contentDescription = "Now playing ${media.title} by ${media.artist}"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.MusicNote,
            contentDescription = null,
            tint = ink.copy(alpha = 0.88f),
            modifier = Modifier.size(18.dp)
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = media.title,
                style = MaterialTheme.typography.bodyMedium,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = media.artist,
                style = MaterialTheme.typography.labelSmall,
                color = ink.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                enabled = interactive,
                onClick = onPrevious,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.SkipPrevious,
                    contentDescription = "Previous track",
                    tint = ink,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .border(1.dp, ink.copy(alpha = 0.45f), CircleShape)
                    .background(ink.copy(alpha = 0.12f))
                    .clickable(enabled = interactive, onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (media.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (media.isPlaying) "Pause" else "Play",
                    tint = ink,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                enabled = interactive,
                onClick = onNext,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.SkipNext,
                    contentDescription = "Next track",
                    tint = ink,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
