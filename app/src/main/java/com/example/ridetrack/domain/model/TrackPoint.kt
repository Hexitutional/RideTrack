package com.example.ridetrack.domain.model

/**
 * One stored point of a ride, with the fields history charts and GPX export need. Unlike
 * [LocationFix] this is historical data read back from the database.
 */
data class TrackPoint(
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double?,
    val speedMetersPerSecond: Float?,
    val timestampMillis: Long,
    /** Degrees, positive = right lean; null for points recorded before schema v3. */
    val leanAngleDegrees: Float? = null,
    /** Total acceleration in g at this point; null for points recorded before schema v3. */
    val gForce: Float? = null
)
