package com.example.ridetrack.domain.model

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * One position sample from the location provider.
 *
 * Coordinates live in memory only for as long as they are needed; they are never logged
 * or sent anywhere without an explicit user action.
 */
data class LocationFix(
    val latitude: Double,
    val longitude: Double,
    /** Height above the WGS84 ellipsoid in metres, or `null` when not reported. */
    val altitudeMeters: Double?,
    val accuracyMeters: Float,
    /** Ground speed in m/s, or `null` when the provider has no speed fix yet. */
    val speedMetersPerSecond: Float?,
    val bearingDegrees: Float?,
    val timestampMillis: Long
) {
    /**
     * Speed in km/h, or `null` when unavailable. Negative values are reported by some
     * providers and are clamped to zero rather than shown as a backwards speed.
     */
    val speedKmh: Int?
        get() = speedMetersPerSecond?.let { max(it, 0f).times(3.6f).roundToInt() }
}
