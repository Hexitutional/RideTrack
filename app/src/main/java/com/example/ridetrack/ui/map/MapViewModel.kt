package com.example.ridetrack.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ridetrack.data.bike.BikeRepository
import com.example.ridetrack.data.location.LocationRepository
import com.example.ridetrack.data.permissions.PermissionsRepository
import com.example.ridetrack.data.ride.RideRepository
import com.example.ridetrack.domain.model.AccelerometerReading
import com.example.ridetrack.domain.model.Bike
import com.example.ridetrack.domain.model.GeoPoint
import com.example.ridetrack.domain.model.LocationFix
import com.example.ridetrack.domain.model.RideMode
import com.example.ridetrack.domain.permissions.PermissionStep
import com.example.ridetrack.sensors.AccelerometerRepository
import com.example.ridetrack.sensors.AttitudeCalculator
import com.example.ridetrack.sensors.CalibrationStore
import com.example.ridetrack.service.TrackingController
import com.example.ridetrack.service.TrackingState
import com.example.ridetrack.service.TrackingStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** State of the map screen. */
data class MapUiState(
    val hasLocationPermission: Boolean = false,
    val fix: LocationFix? = null,
    /** Whether the camera tracks the rider; false after the user pans the map. */
    val following: Boolean = true
)

/**
 * What the record button is currently doing: nothing, showing the setup dialog
 * (mode + bike), or counting down before the service starts recording.
 */
sealed interface RideSetupState {
    data object Hidden : RideSetupState

    data class Choosing(
        val mode: RideMode,
        val selectedBikeId: Long?
    ) : RideSetupState

    data class Countdown(
        val mode: RideMode,
        val bikeId: Long?,
        val secondsLeft: Int
    ) : RideSetupState
}

/**
 * Owns the map's position state, the record-setup flow, and forwards ride-recording
 * commands to the service.
 *
 * The screen is responsible for keeping collection alive only while it is resumed; this
 * class stays lifecycle-free so it can be unit tested without Android.
 */
@HiltViewModel
class MapViewModel @Inject constructor(
    private val locationRepository: LocationRepository,
    private val permissionsRepository: PermissionsRepository,
    private val trackingController: TrackingController,
    private val trackingStateHolder: TrackingStateHolder,
    private val rideRepository: RideRepository,
    private val bikeRepository: BikeRepository,
    private val accelerometerRepository: AccelerometerRepository,
    private val calibrationStore: CalibrationStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MapUiState(hasLocationPermission = permissionsRepository.isGranted(PermissionStep.Location))
    )
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    /** Whether the tracking service is recording; owned by the service. */
    val trackingState: StateFlow<TrackingState> = trackingStateHolder.state

    private val _trail = MutableStateFlow<List<GeoPoint>>(emptyList())

    /**
     * Path of the ride currently being recorded, read from the database rather than from
     * the map's own fixes, so it survives leaving and re-entering the screen.
     */
    val trail: StateFlow<List<GeoPoint>> = _trail.asStateFlow()

    /** Bike profiles offered in the record setup dialog. */
    val bikes: StateFlow<List<Bike>> = bikeRepository.observeBikes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    private val _setupState = MutableStateFlow<RideSetupState>(RideSetupState.Hidden)
    val setupState: StateFlow<RideSetupState> = _setupState.asStateFlow()

    private var calibrationXTotal = 0f
    private var calibrationYTotal = 0f
    private var calibrationSampleCount = 0

    init {
        viewModelScope.launch {
            trackingStateHolder.state
                .map { it as? TrackingState.Recording }
                .distinctUntilChanged { old, new -> old?.rideId == new?.rideId }
                .collectLatest { recording ->
                    if (recording == null) {
                        _trail.value = emptyList()
                    } else {
                        rideRepository.observePoints(recording.rideId).collect { points ->
                            _trail.value = points
                        }
                    }
                }
        }
    }

    /** Re-reads permission; it may have been changed in system settings while away. */
    fun onScreenResumed() {
        _uiState.update {
            it.copy(hasLocationPermission = permissionsRepository.isGranted(PermissionStep.Location))
        }
    }

    /**
     * Cold stream of position fixes for the visible map.
     *
     * Emits nothing without permission. Collected inside `repeatOnLifecycle(RESUMED)`, so
     * leaving the screen cancels this flow and removes the location listener with it.
     */
    fun locationFixes(): Flow<LocationFix> {
        if (!permissionsRepository.isGranted(PermissionStep.Location)) return emptyFlow()
        return flow {
            locationRepository.lastKnownLocation()?.let { emit(it) }
            emitAll(locationRepository.locationUpdates())
        }
    }

    fun onFix(fix: LocationFix) {
        _uiState.update { it.copy(fix = fix) }
    }

    /** A map gesture cancels follow mode so the map stops fighting the rider's fingers. */
    fun onMapPanned() {
        _uiState.update { it.copy(following = false) }
    }

    fun onRecenter() {
        _uiState.update { it.copy(following = true) }
    }

    /** Recording stops immediately; idle opens the mode/bike dialog before counting down. */
    fun onRecordClicked() {
        if (trackingState.value is TrackingState.Recording) {
            trackingController.stopTracking()
            return
        }
        if (_setupState.value != RideSetupState.Hidden) return
        val selectedBikeId = bikeRepository.lastUsedBikeId
            ?: bikes.value.firstOrNull()?.id
        _setupState.value = RideSetupState.Choosing(
            mode = RideMode.ROAD,
            selectedBikeId = selectedBikeId?.takeIf { id -> bikes.value.any { it.id == id } }
                ?: bikes.value.firstOrNull()?.id
        )
    }

    fun onSetupModeSelected(mode: RideMode) {
        _setupState.update { state ->
            if (state is RideSetupState.Choosing) state.copy(mode = mode) else state
        }
    }

    fun onSetupBikeSelected(bikeId: Long?) {
        _setupState.update { state ->
            if (state is RideSetupState.Choosing) state.copy(selectedBikeId = bikeId) else state
        }
    }

    fun onSetupConfirm() {
        val choosing = _setupState.value as? RideSetupState.Choosing ?: return
        resetCalibrationSamples()
        _setupState.value = RideSetupState.Countdown(
            mode = choosing.mode,
            bikeId = choosing.selectedBikeId,
            secondsLeft = COUNTDOWN_SECONDS
        )
    }

    /** Cold accelerometer stream collected only while the start countdown is visible. */
    fun calibrationReadings(): Flow<AccelerometerReading> = accelerometerRepository.readings()

    /** Accumulates upright samples during the countdown so the saved offset is smooth. */
    fun onCalibrationReading(reading: AccelerometerReading) {
        if (_setupState.value !is RideSetupState.Countdown) return
        calibrationXTotal += reading.x
        calibrationYTotal += reading.y
        calibrationSampleCount++
    }

    /** Called once per second by the screen while the countdown is visible. */
    fun tickCountdown() {
        val countdown = _setupState.value as? RideSetupState.Countdown ?: return
        if (countdown.secondsLeft > 1) {
            _setupState.value = countdown.copy(secondsLeft = countdown.secondsLeft - 1)
        } else {
            AttitudeCalculator.averagedRollDegrees(
                calibrationXTotal,
                calibrationYTotal,
                calibrationSampleCount
            )?.let(calibrationStore::saveLeanOffset)
            resetCalibrationSamples()
            bikeRepository.lastUsedBikeId = countdown.bikeId
            trackingController.startTracking(countdown.mode, countdown.bikeId)
            _setupState.value = RideSetupState.Hidden
        }
    }

    fun onSetupCancelled() {
        resetCalibrationSamples()
        _setupState.value = RideSetupState.Hidden
    }

    private fun resetCalibrationSamples() {
        calibrationXTotal = 0f
        calibrationYTotal = 0f
        calibrationSampleCount = 0
    }

    companion object {
        const val COUNTDOWN_SECONDS = 5
    }
}
