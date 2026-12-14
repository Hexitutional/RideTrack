package com.example.ridetrack.service

import com.example.ridetrack.domain.model.AttitudeSample
import com.example.ridetrack.domain.model.LocationFix
import com.example.ridetrack.domain.ride.RideStats

/**
 * Whether a ride is being recorded, shared between [TrackingService] and the UI.
 *
 * Lives in memory only: it describes the running service, not stored data. [Recording.stats],
 * [Recording.attitude] and [Recording.latestFix] are the live progress of the ride being
 * written to the database; the map uses [Recording.latestFix] instead of running its own
 * location listener while recording.
 */
sealed interface TrackingState {
    data object Idle : TrackingState

    data class Recording(
        val rideId: Long,
        val startedAtMillis: Long,
        val stats: RideStats = RideStats(),
        val attitude: AttitudeSample? = null,
        val latestFix: LocationFix? = null
    ) : TrackingState
}
