package com.example.ridetrack.domain.geo

import org.junit.Assert.assertEquals
import org.junit.Test

class GeoMathTest {

    @Test
    fun northByOneDegreeOfLatitude() {
        val point = destinationPoint(0.0, 0.0, bearingDegrees = 0.0, distanceMeters = 111_194.9)

        assertEquals(1.0, point.latitude, 0.001)
        assertEquals(0.0, point.longitude, 0.001)
    }

    @Test
    fun eastAlongTheEquator() {
        val point = destinationPoint(0.0, 0.0, bearingDegrees = 90.0, distanceMeters = 111_194.9)

        assertEquals(0.0, point.latitude, 0.001)
        assertEquals(1.0, point.longitude, 0.001)
    }

    @Test
    fun southDecreasesLatitude() {
        val point = destinationPoint(10.0, 20.0, bearingDegrees = 180.0, distanceMeters = 111_194.9)

        assertEquals(9.0, point.latitude, 0.001)
        assertEquals(20.0, point.longitude, 0.001)
    }

    @Test
    fun zeroDistanceStaysPut() {
        val point = destinationPoint(1.2345, 5.4321, bearingDegrees = 45.0, distanceMeters = 0.0)

        assertEquals(1.2345, point.latitude, 1e-9)
        assertEquals(5.4321, point.longitude, 1e-9)
    }
}
