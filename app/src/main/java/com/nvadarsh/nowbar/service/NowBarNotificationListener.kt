package com.nvadarsh.nowbar.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow

data class LiveActivity(
    val id: String,
    val type: String,
    val title: String,
    val subtitle: String = "",
    val progress: Int = -1,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isPlaying: Boolean = false
)

object NowBarState {
    val activities = MutableStateFlow<List<LiveActivity>>(emptyList())
    val activeController = MutableStateFlow<MediaController?>(null)
}

class NowBarNotificationListener : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        sessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        refreshMediaSessions()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshMediaSessions()
        sbn?.let { parseOtherNotification(it) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.let { removed ->
            NowBarState.activities.value =
                NowBarState.activities.value.filterNot { it.id == removed.key }
        }
    }

    private fun refreshMediaSessions() {
        try {
            val cn = ComponentName(this, NowBarNotificationListener::class.java)
            val controllers = sessionManager?.getActiveSessions(cn).orEmpty()
            val playing = controllers.firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: controllers.firstOrNull()

            NowBarState.activeController.value = playing
            if (playing != null) {
                val meta = playing.metadata
                val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
                val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
                val dur = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
                val pos = playing.playbackState?.position ?: 0L
                val isPlaying = playing.playbackState?.state == PlaybackState.STATE_PLAYING

                if (title.isNotBlank()) {
                    val mediaItem = LiveActivity(
                        id = "media_active",
                        type = "MEDIA",
                        title = title,
                        subtitle = artist,
                        positionMs = pos,
                        durationMs = dur,
                        isPlaying = isPlaying
                    )
                    val others = NowBarState.activities.value.filterNot { it.id == "media_active" }
                    NowBarState.activities.value = listOf(mediaItem) + others
                }
            }
        } catch (_: SecurityException) { }
    }

    private fun parseOtherNotification(sbn: StatusBarNotification) {
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val progress = extras.getInt(Notification.EXTRA_PROGRESS, -1)
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, -1)

        if (max > 0 && progress in 0..max) {
            val pct = (progress * 100) / max
            val dl = LiveActivity(
                id = sbn.key,
                type = "DOWNLOAD",
                title = title.ifBlank { "Downloading" },
                subtitle = "$pct%",
                progress = pct
            )
            val current = NowBarState.activities.value.filterNot { it.id == sbn.key }
            NowBarState.activities.value = current + dl
        }
    }
}
