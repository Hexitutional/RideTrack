package com.example.ridetrack.domain.history

import com.example.ridetrack.domain.model.RideSummary
import com.example.ridetrack.domain.model.TrackPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Chart sample preparation: time axis, unit conversion, thinning and lean extremes. */
class RideSamplesTest {

    private val ride = RideSummary(
        id = 1L,
        startedAtMillis = 0L,
        endedAtMillis = 10_000L,
        distanceMeters = 0.0,
        maxSpeedKmh = null
    )

    private fun point(
        time: Long,
        speedMps: Float? = null,
        lean: Float? = null,
        g: Float? = null,
        altitude: Double? = null
    ) = TrackPoint(
        latitude = 0.0,
        longitude = 0.0,
        altitudeMeters = altitude,
        speedMetersPerSecond = speedMps,
        timestampMillis = time,
        leanAngleDegrees = lean,
        gForce = g
    )

    @Test
    fun emptyPointsProduceNoSamples() {
        assertTrue(buildRideSamples(ride, emptyList()).isEmpty())
    }

    @Test
    fun timeFractionSpansTheWholeRide() {
        val samples = buildRideSamples(
            ride,
            listOf(point(0L), point(2_500L), point(10_000L))
        )

        assertEquals(listOf(0f, 0.25f, 1f), samples.map { it.timeFraction })
    }

    @Test
    fun speedIsConvertedToKmh() {
        val samples = buildRideSamples(ride, listOf(point(0L, speedMps = 10f)))

        assertEquals(36f, samples.single().speedKmh!!, 0.01f)
    }

    @Test
    fun missingValuesStayNull() {
        val sample = buildRideSamples(ride, listOf(point(0L))).single()

        assertNull(sample.speedKmh)
        assertNull(sample.leanAngleDegrees)
        assertNull(sample.gForce)
        assertNull(sample.altitudeMeters)
    }

    @Test
    fun longRidesAreDownsampledKeepingEndpoints() {
        val points = (0..100).map { point(it * 100L) }

        val samples = buildRideSamples(ride, points, maxSamples = 10)

        assertEquals(10, samples.size)
        assertEquals(0f, samples.first().timeFraction)
        assertEquals(1f, samples.last().timeFraction)
    }

    @Test
    fun fallbackDurationUsesLastPointWhenRideHasNoEnd() {
        val openRide = ride.copy(endedAtMillis = null)

        val samples = buildRideSamples(openRide, listOf(point(0L), point(5_000L)))

        assertEquals(listOf(0f, 1f), samples.map { it.timeFraction })
    }

    @Test
    fun leanExtremesSeparateLeftAndRight() {
        val samples = listOf(
            RideSample(0f, null, -12f, null, null),
            RideSample(0.1f, null, 5f, null, null),
            RideSample(0.2f, null, -30f, null, null),
            RideSample(0.3f, null, 20f, null, null),
            RideSample(0.4f, null, null, 1f, null)
        )

        val extremes = leanExtremes(samples)

        assertEquals(30f, extremes.maxLeftDegrees, 0.001f)
        assertEquals(20f, extremes.maxRightDegrees, 0.001f)
    }

    @Test
    fun leanExtremesAreZeroWithoutAttitude() {
        val extremes = leanExtremes(listOf(RideSample(0f, 10f, null, null, null)))

        assertEquals(0f, extremes.maxLeftDegrees, 0.001f)
        assertEquals(0f, extremes.maxRightDegrees, 0.001f)
    }
}
