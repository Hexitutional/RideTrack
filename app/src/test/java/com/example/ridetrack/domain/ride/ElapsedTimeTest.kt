package com.example.ridetrack.domain.ride

import org.junit.Assert.assertEquals
import org.junit.Test

class ElapsedTimeTest {

    @Test
    fun zeroIsZeroMinutes() {
        assertEquals("0:00", ElapsedTime.format(0L))
    }

    @Test
    fun secondsAreZeroPadded() {
        assertEquals("1:05", ElapsedTime.format(65_000L))
    }

    @Test
    fun partialSecondsAreTruncated() {
        assertEquals("0:59", ElapsedTime.format(59_999L))
    }

    @Test
    fun switchesToHoursFromOneHour() {
        assertEquals("1:00:00", ElapsedTime.format(3_600_000L))
        assertEquals("1:01:01", ElapsedTime.format(3_661_000L))
    }

    @Test
    fun negativeInputIsClampedToZero() {
        assertEquals("0:00", ElapsedTime.format(-5_000L))
    }
}
