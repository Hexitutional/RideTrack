package com.example.ridetrack.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ridetrack.data.bike.BikeRepository
import com.example.ridetrack.domain.model.AccelerometerReading
import com.example.ridetrack.domain.model.AttitudeSample
import com.example.ridetrack.domain.model.Bike
import com.example.ridetrack.media.MediaSessionRepository
import com.example.ridetrack.sensors.AccelerometerRepository
import com.example.ridetrack.sensors.AttitudeCalculator
import com.example.ridetrack.sensors.CalibrationStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** State of the Settings screen: lean calibration and music access. */
data class SettingsUiState(
    val isCalibrated: Boolean = false,
    val liveAttitude: AttitudeSample? = null,
    val musicAccessGranted: Boolean = false
)

/**
 * Owns Settings: bike profiles, live attitude readout, saving the upright reference,
 * and reporting whether Notification access (needed for music controls) is enabled.
 *
 * The screen collects [attitudeReadings] only while resumed, so the accelerometer is
 * registered only while the rider is actually looking at the calibration panel.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val accelerometerRepository: AccelerometerRepository,
    private val calibrationStore: CalibrationStore,
    private val mediaSessionRepository: MediaSessionRepository,
    private val bikeRepository: BikeRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            isCalibrated = calibrationStore.isCalibrated,
            musicAccessGranted = mediaSessionRepository.hasNotificationAccess()
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    /** Saved bike profiles, sorted by model. */
    val bikes: StateFlow<List<Bike>> = bikeRepository.observeBikes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    /** Latest raw roll, kept so calibration stores the raw reading rather than a delta. */
    private var latestRawRollDegrees: Float? = null

    /** Re-reads system state; access may have been toggled in system settings. */
    fun onScreenResumed() {
        _uiState.update {
            it.copy(musicAccessGranted = mediaSessionRepository.hasNotificationAccess())
        }
    }

    fun attitudeReadings(): Flow<AccelerometerReading> = accelerometerRepository.readings()

    /** Recomputes the displayed attitude against the currently saved calibration. */
    fun onReading(reading: AccelerometerReading) {
        val rawRoll = AttitudeCalculator.rawRollDegrees(reading.x, reading.y)
        latestRawRollDegrees = rawRoll
        val sample = AttitudeSample(
            leanAngleDegrees = AttitudeCalculator.leanDegrees(
                rawRollDegrees = rawRoll,
                calibrationOffsetDegrees = calibrationStore.leanOffsetDegrees
            ),
            gForce = AttitudeCalculator.gForce(reading.x, reading.y, reading.z)
        )
        _uiState.update { it.copy(liveAttitude = sample) }
    }

    /**
     * Treats the current tilt as "upright". Saving the raw roll (not the already-offset
     * lean) means recalibrating replaces the reference instead of stacking offsets.
     */
    fun onCalibrate() {
        val rawRoll = latestRawRollDegrees ?: return
        calibrationStore.saveLeanOffset(rawRoll)
        _uiState.update { it.copy(isCalibrated = true) }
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
