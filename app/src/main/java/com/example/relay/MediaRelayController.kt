package com.example.relay

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.view.KeyEvent
import com.example.ble.ScooterBleManager
import com.example.model.MediaPlaybackState
import com.example.service.ClusterNotificationListenerService

/**
 * Reads active Android MediaSession metadata (Spotify, YT Music, etc.), relays track info
 * to the iQube cluster over BLE, and dispatches Play/Pause/Next/Prev controls from UI or joystick.
 */
class MediaRelayController(
    private val context: Context,
    private val bleManager: ScooterBleManager
) {

    private val mediaSessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val listenerComponent =
        ComponentName(context, ClusterNotificationListenerService::class.java)

    private var activeController: MediaController? = null

    fun refreshActiveSession() {
        val controllers = runCatching {
            mediaSessionManager?.getActiveSessions(listenerComponent).orEmpty()
        }.getOrDefault(emptyList())

        val chosen = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull()

        activeController = chosen
        if (chosen == null) {
            ClusterRelayHub.updateMedia(MediaPlaybackState(hasActiveSession = false))
            return
        }

        val metadata = chosen.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: "Unknown Track"
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val isPlaying = chosen.playbackState?.state == PlaybackState.STATE_PLAYING
        val sourceApp = chosen.packageName.substringAfterLast('.')

        val state = MediaPlaybackState(
            isPlaying = isPlaying,
            title = title,
            artist = artist,
            sourceApp = sourceApp,
            hasActiveSession = true
        )
        val previous = ClusterRelayHub.mediaState.value
        ClusterRelayHub.updateMedia(state)
        if (previous.title != state.title || previous.isPlaying != state.isPlaying) {
            bleManager.sendMediaInfo(state)
        }
    }

    fun togglePlayPause() {
        val controller = activeController
        if (controller != null) {
            val playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING
            if (playing) controller.transportControls.pause() else controller.transportControls.play()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
        refreshActiveSession()
    }

    fun skipNext() {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.skipToNext()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
        refreshActiveSession()
    }

    fun skipPrevious() {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.skipToPrevious()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
        refreshActiveSession()
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val am = audioManager ?: return
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }
}
