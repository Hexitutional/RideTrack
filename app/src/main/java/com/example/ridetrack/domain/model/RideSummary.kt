package com.example.ridetrack.domain.model

/**
 * A recorded ride's summary, as shown in the history list and detail screen. Timestamps
 * are wall-clock epoch millis.
 */
data class RideSummary(
    val id: Long,
    val startedAtMillis: Long,
    val endedAtMillis: Long?,
    val distanceMeters: Double,
    val maxSpeedKmh: Int?,
    val mode: RideMode = RideMode.ROAD,
    val bikeId: Long? = null,
    /** Model name of the attached bike, or null when none was selected or it was removed. */
    val bikeModel: String? = null
) {
    val durationMillis: Long?
        get() = endedAtMillis?.let { it - startedAtMillis }
}
