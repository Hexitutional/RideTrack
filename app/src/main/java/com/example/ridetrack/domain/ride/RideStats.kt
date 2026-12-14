package com.example.ridetrack.domain.ride

import com.example.ridetrack.domain.model.LocationFix
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Running statistics of a ride, derived from the fixes actually being recorded. */
data class RideStats(
    val distanceMeters: Double = 0.0,
    val maxSpeedKmh: Int? = null
)

/** Average speed for the ride so far, or `null` until at least a second has passed. */
fun RideStats.averageSpeedKmh(elapsedMillis: Long): Int? {
    if (elapsedMillis < 1_000L) return null
    return (distanceMeters / (elapsedMillis / 1_000.0) * 3.6).roundToInt()
}

/**
 * Accumulates [RideStats] fix by fix.
 *
 * GPS noise is filtered so the distance does not inflate while standing still: fixes with
 * poor accuracy are ignored, and a segment implying an impossible speed is treated as a
 * position jump and skipped. Max speed still considers every fix that reports one.
 */
class RideStatsAccumulator(
    private val maxAccuracyMeters: Float = MAX_ACCURACY_METERS,
    private val maxPlausibleSpeedKmh: Double = MAX_PLAUSIBLE_SPEED_KMH
) {

    private var stats = RideStats()
    private var previousGoodFix: LocationFix? = null

    /** Latest accumulated values. */
    val current: RideStats
        get() = stats

    /** Feeds one fix and returns the updated statistics. */
    fun add(fix: LocationFix): RideStats {
        val maxSpeedKmh = listOfNotNull(stats.maxSpeedKmh, fix.speedKmh).maxOrNull()
        var distanceMeters = stats.distanceMeters

        if (fix.accuracyMeters <= maxAccuracyMeters) {
            val previous = previousGoodFix
            if (previous != null) {
                val segment = distanceMeters(
                    previous.latitude,
                    previous.longitude,
                    fix.latitude,
                    fix.longitude
                )
                val elapsedSeconds = (fix.timestampMillis - previous.timestampMillis) / 1_000.0
                val impliedKmh = if (elapsedSeconds > 0) {
                    segment / elapsedSeconds * 3.6
                } else {
                    Double.POSITIVE_INFINITY
                }
                if (impliedKmh <= maxPlausibleSpeedKmh) {
                    distanceMeters += segment
                }
            }
            previousGoodFix = fix
        }

        stats = RideStats(distanceMeters = distanceMeters, maxSpeedKmh = maxSpeedKmh)
        return stats
    }

    companion object {
        /** Fixes less accurate than this cannot contribute a trustworthy segment. */
        const val MAX_ACCURACY_METERS = 50f

        /** Faster than this between two samples is a GPS jump, not a motorcycle. */
        const val MAX_PLAUSIBLE_SPEED_KMH = 200.0
    }
}

/** Great-circle distance between two coordinates in metres (Haversine). */
fun distanceMeters(latitude1: Double, longitude1: Double, latitude2: Double, longitude2: Double): Double {
    val earthRadiusMeters = 6_371_000.0
    val deltaLat = Math.toRadians(latitude2 - latitude1)
    val deltaLon = Math.toRadians(longitude2 - longitude1)
    val a = sin(deltaLat / 2).pow(2) +
        cos(Math.toRadians(latitude1)) * cos(Math.toRadians(latitude2)) * sin(deltaLon / 2).pow(2)
    return 2 * earthRadiusMeters * asin(sqrt(a))
}
