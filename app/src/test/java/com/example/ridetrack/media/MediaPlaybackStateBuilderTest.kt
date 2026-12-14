package com.example.ridetrack.media

import android.media.session.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Decides what the mini-player shows, so the visibility rules are pinned down here. */
class MediaPlaybackStateBuilderTest {

    @Test
    fun playingSessionWithoutMetadataIsStillShown() {
        val state = buildMediaPlaybackState(
            title = null,
            artist = null,
            playbackState = PlaybackState.STATE_PLAYING
        )

        assertNotNull(state)
        assertTrue(state!!.isPlaying)
        assertNull(state.title)
    }

    @Test
    fun pausedSessionWithTitleIsShown() {
        val state = buildMediaPlaybackState(
            title = "Song",
            artist = "Band",
            playbackState = PlaybackState.STATE_PAUSED
        )

        assertNotNull(state)
        assertFalse(state!!.isPlaying)
        assertEquals("Song", state.title)
        assertEquals("Band", state.artist)
    }

    @Test
    fun pausedSessionWithoutMetadataIsIgnored() {
        assertNull(
            buildMediaPlaybackState(
                title = null,
                artist = null,
                playbackState = PlaybackState.STATE_PAUSED
            )
        )
    }

    @Test
    fun unknownStateWithoutMetadataIsIgnored() {
        assertNull(buildMediaPlaybackState(title = null, artist = null, playbackState = null))
    }

    @Test
    fun blankMetadataCountsAsMissing() {
        assertNull(
            buildMediaPlaybackState(
                title = " ",
                artist = "",
                playbackState = PlaybackState.STATE_PAUSED
            )
        )
    }

    @Test
    fun blankTitleIsDroppedButArtistKept() {
        val state = buildMediaPlaybackState(
            title = "",
            artist = "Band",
            playbackState = PlaybackState.STATE_PAUSED
        )

        assertNotNull(state)
        assertNull(state!!.title)
        assertEquals("Band", state.artist)
    }
}
