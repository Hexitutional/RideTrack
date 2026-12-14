package com.example.ridetrack.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Speed is the one number the rider glances at, so its conversion is pinned down here. */
class LocationFixTest {

    private fun fixWithSpeed(speed: Float?) = LocationFix(
        latitude = 0.0,
        longitude = 0.0,
        altitudeMeters = null,
        accuracyMeters = 5f,
        speedMetersPerSecond = speed,
        bearingDegrees = null,
        timestampMillis = 0L
    )

    @Test
    fun speedIsNullWhenTheProviderHasNoFix() {
        assertNull(fixWithSpeed(null).speedKmh)
    }

    @Test
    fun convertsMetersPerSecondToKmh() {
        assertEquals(36, fixWithSpeed(10f).speedKmh)
    }

    @Test
    fun roundsToTheNearestKmh() {
        assertEquals(50, fixWithSpeed(13.9f).speedKmh) // 50.04 km/h
    }

    @Test
    fun zeroSpeedIsShownAsZero() {
        assertEquals(0, fixWithSpeed(0f).speedKmh)
    }

    @Test
    fun negativeSpeedIsClampedToZero() {
        assertEquals(0, fixWithSpeed(-2f).speedKmh)
    }
}
