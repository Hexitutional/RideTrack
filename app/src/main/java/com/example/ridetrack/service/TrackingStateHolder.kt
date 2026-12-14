package com.example.ridetrack.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single authority for the current [TrackingState]. Only [TrackingService] writes;
 * ViewModels read.
 */
@Singleton
class TrackingStateHolder @Inject constructor() {

    private val _state = MutableStateFlow<TrackingState>(TrackingState.Idle)
    val state: StateFlow<TrackingState> = _state.asStateFlow()

    internal fun update(state: TrackingState) {
        _state.value = state
    }

    /**
     * Updates the active [TrackingState.Recording] in place; no-op when idle. Two producers
     * (location stats and attitude) write here, so both must transform the current value
     * rather than overwrite it from a stale copy.
     */
    internal fun updateRecording(transform: (TrackingState.Recording) -> TrackingState.Recording) {
        val current = _state.value as? TrackingState.Recording ?: return
        _state.value = transform(current)
    }
}
