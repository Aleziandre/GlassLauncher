package com.glasslauncher.app.data

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

/**
 * Listens for active Android notifications and active MediaSessions so GlassLauncher can:
 * - Display unread badges & Niagara-style inline notification previews
 * - Dismiss notifications when swiping right on an app row
 * - Control active music/podcast playback (Play/Pause/Next/Prev) from Home & the Widget Grid
 */
class LauncherNotificationService : NotificationListenerService() {

    private var activeMediaController: MediaController? = null

    private val mediaCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishMediaState(activeMediaController)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishMediaState(activeMediaController)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instanceRef = WeakReference(this)
        refreshActiveNotifications()
        refreshActiveMediaSession()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        detachMediaController()
        instanceRef = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        refreshActiveNotifications()
        refreshActiveMediaSession()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        refreshActiveNotifications()
        refreshActiveMediaSession()
    }

    fun dismissNotificationsForPackage(packageName: String) {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        active
            .filter { it.packageName == packageName && it.isClearable }
            .forEach { sbn ->
                runCatching { cancelNotification(sbn.key) }
            }
        refreshActiveNotifications()
    }

    fun refreshActiveMediaSession() {
        val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        val component = ComponentName(this, LauncherNotificationService::class.java)
        val controllers = runCatching { manager.getActiveSessions(component) }.getOrNull().orEmpty()
        val chosen = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull()

        if (chosen?.sessionToken != activeMediaController?.sessionToken) {
            detachMediaController()
            activeMediaController = chosen
            runCatching { chosen?.registerCallback(mediaCallback) }
        }
        publishMediaState(chosen)
    }

    private fun detachMediaController() {
        runCatching { activeMediaController?.unregisterCallback(mediaCallback) }
        activeMediaController = null
    }

    private fun publishMediaState(controller: MediaController?) {
        if (controller == null) {
            _mediaPlayback.value = null
            return
        }
        val meta = controller.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.trim().orEmpty()
            .ifEmpty { meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?.trim().orEmpty() }
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING

        _mediaPlayback.value = if (title.isBlank() && artist.isBlank()) {
            null
        } else {
            MediaPlaybackInfo(
                title = title.ifBlank { "Now Playing" },
                artist = artist.ifBlank { controller.packageName },
                packageName = controller.packageName,
                isPlaying = isPlaying
            )
        }
    }

    private fun togglePlayPauseInternal() {
        val controller = activeMediaController ?: run {
            refreshActiveMediaSession()
            activeMediaController
        } ?: return
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        if (isPlaying) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
    }

    private fun skipNextInternal() {
        activeMediaController?.transportControls?.skipToNext()
    }

    private fun skipPreviousInternal() {
        activeMediaController?.transportControls?.skipToPrevious()
    }

    private fun refreshActiveNotifications() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val grouped = active
            .filter { !it.isOngoing || it.notification.category == Notification.CATEGORY_TRANSPORT }
            .mapNotNull { sbn ->
                val extras = sbn.notification.extras
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
                if (title.isEmpty() && text.isEmpty()) return@mapNotNull null
                AppNotificationItem(
                    key = sbn.key,
                    packageName = sbn.packageName,
                    title = title,
                    text = text,
                    postTime = sbn.postTime
                )
            }
            .sortedByDescending { it.postTime }
            .groupBy { it.packageName }

        _notificationsByPackage.value = grouped
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<LauncherNotificationService>? = null

        private val _notificationsByPackage =
            MutableStateFlow<Map<String, List<AppNotificationItem>>>(emptyMap())
        val notificationsByPackage: StateFlow<Map<String, List<AppNotificationItem>>> =
            _notificationsByPackage.asStateFlow()

        private val _mediaPlayback = MutableStateFlow<MediaPlaybackInfo?>(null)
        val mediaPlayback: StateFlow<MediaPlaybackInfo?> = _mediaPlayback.asStateFlow()

        fun dismissPackageNotifications(packageName: String) {
            instanceRef?.get()?.dismissNotificationsForPackage(packageName)
        }

        fun mediaTogglePlayPause() {
            instanceRef?.get()?.togglePlayPauseInternal()
        }

        fun mediaSkipNext() {
            instanceRef?.get()?.skipNextInternal()
        }

        fun mediaSkipPrevious() {
            instanceRef?.get()?.skipPreviousInternal()
        }

        fun refreshMedia() {
            instanceRef?.get()?.refreshActiveMediaSession()
        }

        fun isNotificationAccessGranted(context: Context): Boolean {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val componentName = ComponentName(context, LauncherNotificationService::class.java)
            return enabledListeners.contains(componentName.flattenToString()) ||
                enabledListeners.contains(componentName.flattenToShortString())
        }

        fun openNotificationAccessSettings(context: Context) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
