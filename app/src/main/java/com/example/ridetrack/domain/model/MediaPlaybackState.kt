package com.example.ridetrack.domain.model

import android.graphics.Bitmap

/**
 * What RideTrack knows about the music player another app is running: enough to show a
 * mini-player and send play/pause/skip commands. Never includes notification content.
 */
data class MediaPlaybackState(
    val title: String?,
    val artist: String?,
    val isPlaying: Boolean,
    /** Album cover from the media session metadata, or null when the app provides none. */
    val artwork: Bitmap? = null
)
