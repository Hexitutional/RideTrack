package com.example.ridetrack.ui.music

import androidx.lifecycle.ViewModel
import com.example.ridetrack.domain.model.MediaPlaybackState
import com.example.ridetrack.media.MediaSessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/** State of the mini-player bar. */
data class MiniPlayerUiState(
    val player: MediaPlaybackState? = null
)

/**
 * Drives the mini-player. The screen collects [playerState] only while resumed, so the
 * media-session listener is not held while the app is in the background.
 */
@HiltViewModel
class MiniPlayerViewModel @Inject constructor(
    private val mediaSessionRepository: MediaSessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MiniPlayerUiState())
    val uiState: StateFlow<MiniPlayerUiState> = _uiState.asStateFlow()

    /** Cold stream of the active media session; completes immediately without access. */
    fun playerState(): Flow<MediaPlaybackState?> = mediaSessionRepository.playerState()

    fun onPlayerState(player: MediaPlaybackState?) {
        _uiState.update { it.copy(player = player) }
    }

    fun togglePlayPause() {
        mediaSessionRepository.togglePlayPause()
    }

    fun skipNext() {
        mediaSessionRepository.skipNext()
    }

    fun skipPrevious() {
        mediaSessionRepository.skipPrevious()
    }
}
