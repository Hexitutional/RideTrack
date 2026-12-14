package com.example.ridetrack.data.ride

import com.example.ridetrack.domain.model.AttitudeSample
import com.example.ridetrack.domain.model.LocationFix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The mapping is what ends up in the database, so every field is checked here. */
class LocationFixMappingTest {

    @Test
    fun pointKeepsEveryFieldOfTheFix() {
        val fix = LocationFix(
            latitude = 52.1,
            longitude = 4.3,
            altitudeMeters = 12.5,
            accuracyMeters = 4f,
            speedMetersPerSecond = 8f,
            bearingDegrees = 90f,
            timestampMillis = 1234L
        )

        val point = fix.toTrackPoint(rideId = 7L)

        assertEquals(7L, point.rideId)
        assertEquals(52.1, point.latitude, 0.0)
        assertEquals(4.3, point.longitude, 0.0)
        assertEquals(12.5, point.altitudeMeters!!, 0.0)
        assertEquals(4f, point.accuracyMeters)
        assertEquals(8f, point.speedMetersPerSecond)
        assertEquals(90f, point.bearingDegrees)
        assertEquals(1234L, point.timestampMillis)
    }

    @Test
    fun missingOptionalValuesStayNull() {
        val fix = LocationFix(
            latitude = 0.0,
            longitude = 0.0,
            altitudeMeters = null,
            accuracyMeters = 1f,
            speedMetersPerSecond = null,
            bearingDegrees = null,
            timestampMillis = 0L
        )

        val point = fix.toTrackPoint(rideId = 1L)

        assertNull(point.altitudeMeters)
        assertNull(point.speedMetersPerSecond)
        assertNull(point.bearingDegrees)
    }

    @Test
    fun attitudeIsStoredOnThePoint() {
        val fix = LocationFix(
            latitude = 52.1,
            longitude = 4.3,
            altitudeMeters = null,
            accuracyMeters = 4f,
            speedMetersPerSecond = 8f,
            bearingDegrees = 90f,
            timestampMillis = 1234L
        )

        val point = fix.toTrackPoint(
            rideId = 7L,
            attitude = AttitudeSample(leanAngleDegrees = -12.5f, gForce = 1.2f)
        )

        assertEquals(-12.5f, point.leanAngleDegrees)
        assertEquals(1.2f, point.gForce)
    }

    @Test
    fun missingAttitudeLeavesPointFieldsNull() {
        val fix = LocationFix(
            latitude = 0.0,
            longitude = 0.0,
            altitudeMeters = null,
            accuracyMeters = 1f,
            speedMetersPerSecond = null,
            bearingDegrees = null,
            timestampMillis = 0L
        )

        val point = fix.toTrackPoint(rideId = 1L)

        assertNull(point.leanAngleDegrees)
        assertNull(point.gForce)
    }
}
