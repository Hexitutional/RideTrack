package com.example.ridetrack.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ridetrack.data.bike.BikeRepository
import com.example.ridetrack.domain.model.Bike
import com.example.ridetrack.media.MediaSessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** State of the Settings screen: music access. */
data class SettingsUiState(
    val musicAccessGranted: Boolean = false
)

/**
 * Owns Settings: bike profiles and reporting whether Notification access (needed for
 * music controls) is enabled. Lean calibration lives in the start-ride countdown.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val mediaSessionRepository: MediaSessionRepository,
    private val bikeRepository: BikeRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            musicAccessGranted = mediaSessionRepository.hasNotificationAccess()
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    /** Saved bike profiles, sorted by model. */
    val bikes: StateFlow<List<Bike>> = bikeRepository.observeBikes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    /** Re-reads system state; access may have been toggled in system settings. */
    fun onScreenResumed() {
        _uiState.update {
            it.copy(musicAccessGranted = mediaSessionRepository.hasNotificationAccess())
        }
    }

    fun saveBike(id: Long?, model: String, tyres: String, engineCapacityCc: Int?) {
        viewModelScope.launch {
            bikeRepository.saveBike(id, model, tyres, engineCapacityCc)
        }
    }

    fun deleteBike(bikeId: Long) {
        viewModelScope.launch {
            bikeRepository.deleteBike(bikeId)
        }
    }
}
