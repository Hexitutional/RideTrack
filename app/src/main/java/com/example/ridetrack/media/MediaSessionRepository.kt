package com.example.ridetrack.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import androidx.core.app.NotificationManagerCompat
import com.example.ridetrack.domain.model.MediaPlaybackState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads and controls other apps' media sessions through [MediaSessionManager].
 *
 * Requires the user to enable RideTrack under Notification access. When that has not
 * happened, [playerState] simply completes without emitting and control calls are no-ops.
 */
@Singleton
class MediaSessionRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    private val sessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val listenerComponent =
        ComponentName(context, RideTrackNotificationListener::class.java)

    @Volatile
    private var currentController: MediaController? = null

    /** Whether the user enabled RideTrack under Notification access. */
    fun hasNotificationAccess(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)

    /**
     * Cold stream of the active media session: a playing session wins over paused ones,
     * otherwise the first active session is used. Emits `null` when nothing is playing
     * and re-emits whenever playback state or metadata changes.
     */
    fun playerState(): Flow<MediaPlaybackState?> = callbackFlow {
        if (!hasNotificationAccess()) {
            close()
            return@callbackFlow
        }

        var observed: MediaController? = null
        var observedCallback: MediaController.Callback? = null

        fun detach() {
            observedCallback?.let { callback -> observed?.unregisterCallback(callback) }
            observedCallback = null
            observed = null
        }

        fun publish(controller: MediaController) {
            val metadata = controller.metadata
            val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            trySend(
                buildMediaPlaybackState(
                    title = title,
                    artist = artist,
                    playbackState = controller.playbackState?.state,
                    artwork = extractArtwork(metadata)
                )
            )
        }

        fun observe(controllers: List<MediaController>) {
            val best = controllers.firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: controllers.firstOrNull()
            if (best == null) {
                detach()
                currentController = null
                trySend(null)
                return
            }
            if (best.sessionToken == observed?.sessionToken) {
                publish(best)
                return
            }
            detach()
            observed = best
            currentController = best
            val callback = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    publish(best)
                }

                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    publish(best)
                }
            }
            observedCallback = callback
            best.registerCallback(callback)
            publish(best)
        }

        val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            observe(controllers ?: emptyList())
        }
        try {
            sessionManager.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent)
            observe(sessionManager.getActiveSessions(listenerComponent))
        } catch (_: SecurityException) {
            // Access revoked between the check and the call.
            close()
            return@callbackFlow
        }

        awaitClose {
            sessionManager.removeOnActiveSessionsChangedListener(sessionsListener)
            detach()
            currentController = null
        }
    }

    fun togglePlayPause() {
        val controller = currentController ?: return
        val transport = controller.transportControls ?: return
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        try {
            if (isPlaying) transport.pause() else transport.play()
        } catch (_: SecurityException) {
            // Access was revoked; nothing sensible to do beyond ignoring the tap.
        }
    }

    fun skipNext() {
        try {
            currentController?.transportControls?.skipToNext()
        } catch (_: SecurityException) {
            // See togglePlayPause.
        }
    }

    fun skipPrevious() {
        try {
            currentController?.transportControls?.skipToPrevious()
        } catch (_: SecurityException) {
            // See togglePlayPause.
        }
    }

    /**
     * Cover art from session metadata: a bitmap when the player embeds one, otherwise the
     * artwork URI decoded through our content resolver.
     */
    private fun extractArtwork(metadata: MediaMetadata?): Bitmap? {
        if (metadata == null) return null
        metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)?.let { return it }
        metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)?.let { return it }
        metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)?.let { return it }
        val uriString = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: return null
        return try {
            context.contentResolver.openInputStream(Uri.parse(uriString))?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

/**
 * Decides what to show for a session. A session without metadata is only worth showing
 * while it is actually playing; paused media apps with nothing to display are ignored.
 */
internal fun buildMediaPlaybackState(
    title: String?,
    artist: String?,
    playbackState: Int?,
    artwork: Bitmap? = null
): MediaPlaybackState? {
    val isPlaying = playbackState == PlaybackState.STATE_PLAYING
    val cleanTitle = title?.takeIf { it.isNotBlank() }
    val cleanArtist = artist?.takeIf { it.isNotBlank() }
    if (cleanTitle == null && cleanArtist == null && !isPlaying) return null
    return MediaPlaybackState(
        title = cleanTitle,
        artist = cleanArtist,
        isPlaying = isPlaying,
        artwork = artwork
    )
}
