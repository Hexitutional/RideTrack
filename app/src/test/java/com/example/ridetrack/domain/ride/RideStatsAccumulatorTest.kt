package com.example.ridetrack.domain.ride

import com.example.ridetrack.domain.model.LocationFix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Distance and speed maths are easy to get subtly wrong; these pin the behaviour down. */
class RideStatsAccumulatorTest {

    private fun fix(
        latitude: Double,
        longitude: Double,
        timestamp: Long,
        accuracy: Float = 5f,
        speedMetersPerSecond: Float? = null
    ) = LocationFix(
        latitude = latitude,
        longitude = longitude,
        altitudeMeters = null,
        accuracyMeters = accuracy,
        speedMetersPerSecond = speedMetersPerSecond,
        bearingDegrees = null,
        timestampMillis = timestamp
    )

    @Test
    fun firstFixAddsNoDistance() {
        val accumulator = RideStatsAccumulator()

        val stats = accumulator.add(fix(52.0, 4.0, timestamp = 1_000L))

        assertEquals(0.0, stats.distanceMeters, 0.001)
    }

    @Test
    fun oneDegreeOfLatitudeIsAboutOneHundredElevenKilometres() {
        val meters = distanceMeters(0.0, 0.0, 1.0, 0.0)

        assertEquals(111_195.0, meters, 500.0)
    }

    @Test
    fun consecutiveFixesAccumulateDistance() {
        val accumulator = RideStatsAccumulator()
        accumulator.add(fix(52.000, 4.000, timestamp = 1_000L))

        val stats = accumulator.add(fix(52.001, 4.000, timestamp = 4_000L))

        // 0.001 degrees of latitude is ~111 m, reached in 3 s (~133 km/h).
        assertEquals(111.2, stats.distanceMeters, 2.0)
    }

    @Test
    fun inaccurateFixesDoNotAddDistance() {
        val accumulator = RideStatsAccumulator()
        accumulator.add(fix(52.000, 4.000, timestamp = 1_000L))
        accumulator.add(fix(52.010, 4.000, timestamp = 5_000L, accuracy = 120f))

        val stats = accumulator.add(fix(52.001, 4.000, timestamp = 9_000L))

        // The 55 m outlier is ignored; distance is measured from the first good fix.
        assertEquals(111.2, stats.distanceMeters, 2.0)
    }

    @Test
    fun implausiblePositionJumpIsSkipped() {
        val accumulator = RideStatsAccumulator()
        accumulator.add(fix(52.000, 4.000, timestamp = 1_000L))

        val stats = accumulator.add(fix(53.000, 4.000, timestamp = 2_000L))

        // 111 km in one second would be 400 000 km/h: a jump, not a ride.
        assertEquals(0.0, stats.distanceMeters, 0.001)
    }

    @Test
    fun segmentsWithZeroElapsedTimeAreSkipped() {
        val accumulator = RideStatsAccumulator()
        accumulator.add(fix(52.000, 4.000, timestamp = 1_000L))

        val stats = accumulator.add(fix(52.001, 4.000, timestamp = 1_000L))

        assertEquals(0.0, stats.distanceMeters, 0.001)
    }

    @Test
    fun maxSpeedTracksTheHighestNonNullFix() {
        val accumulator = RideStatsAccumulator()
        assertNull(accumulator.current.maxSpeedKmh)

        accumulator.add(fix(52.0, 4.0, timestamp = 1_000L, speedMetersPerSecond = 10f))
        accumulator.add(fix(52.0, 4.0, timestamp = 2_000L, speedMetersPerSecond = null))
        val stats = accumulator.add(fix(52.0, 4.0, timestamp = 3_000L, speedMetersPerSecond = 5f))

        assertEquals(36, stats.maxSpeedKmh)
    }

    @Test
    fun averageSpeedIsDistanceOverElapsedTime() {
        val stats = RideStats(distanceMeters = 1_000.0)

        assertEquals(36, stats.averageSpeedKmh(elapsedMillis = 100_000L))
    }

    @Test
    fun averageSpeedIsNullBeforeOneSecondHasPassed() {
        val stats = RideStats(distanceMeters = 5.0)

        assertNull(stats.averageSpeedKmh(elapsedMillis = 500L))
    }
}
