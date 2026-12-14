package com.example.ridetrack.domain.history

import com.example.ridetrack.domain.model.RideSummary
import com.example.ridetrack.domain.model.TrackPoint
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * One point of a ride-wide chart. [timeFraction] is the position within the ride, 0..1,
 * so every chart spans the full recorded duration regardless of GPS cadence.
 */
data class RideSample(
    val timeFraction: Float,
    val speedKmh: Float?,
    val leanAngleDegrees: Float?,
    val gForce: Float?,
    val altitudeMeters: Double?
)

/** Farthest lean reached on each side; both zero when no attitude was recorded. */
data class LeanExtremes(
    val maxLeftDegrees: Float = 0f,
    val maxRightDegrees: Float = 0f
)

const val DEFAULT_MAX_CHART_SAMPLES = 240

/**
 * Turns stored points into evenly-thinned chart samples across the whole ride.
 *
 * Points beyond [maxSamples] are stride-sampled (first and last always kept) so a long
 * ride stays cheap to draw; timestamp-relative fractions keep the x-axis proportional to
 * real time even when fixes are unevenly spaced.
 */
fun buildRideSamples(
    ride: RideSummary,
    points: List<TrackPoint>,
    maxSamples: Int = DEFAULT_MAX_CHART_SAMPLES
): List<RideSample> {
    if (points.isEmpty()) return emptyList()
    val startMillis = ride.startedAtMillis
    val endMillis = ride.endedAtMillis?.takeIf { it > startMillis } ?: points.last().timestampMillis
    val durationMillis = (endMillis - startMillis).coerceAtLeast(1L)
    val selected = if (points.size <= maxSamples) points else downsample(points, maxSamples)
    return selected.map { point ->
        RideSample(
            timeFraction = ((point.timestampMillis - startMillis).toFloat() / durationMillis)
                .coerceIn(0f, 1f),
            speedKmh = point.speedMetersPerSecond?.let { max(it, 0f) * 3.6f },
            leanAngleDegrees = point.leanAngleDegrees,
            gForce = point.gForce,
            altitudeMeters = point.altitudeMeters
        )
    }
}

fun leanExtremes(samples: List<RideSample>): LeanExtremes {
    var left = 0f
    var right = 0f
    for (sample in samples) {
        val lean = sample.leanAngleDegrees ?: continue
        if (lean < 0f) {
            left = max(left, -lean)
        } else {
            right = max(right, lean)
        }
    }
    return LeanExtremes(maxLeftDegrees = left, maxRightDegrees = right)
}

private fun downsample(points: List<TrackPoint>, maxSamples: Int): List<TrackPoint> {
    if (maxSamples < 2) return listOf(points.first())
    val step = (points.size - 1).toFloat() / (maxSamples - 1)
    return (0 until maxSamples)
        .map { index -> points[(index * step).roundToInt().coerceIn(0, points.lastIndex)] }
        .distinct()
}
