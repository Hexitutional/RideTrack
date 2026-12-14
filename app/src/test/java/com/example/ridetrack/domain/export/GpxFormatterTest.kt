package com.example.ridetrack.domain.export

import com.example.ridetrack.domain.model.RideSummary
import com.example.ridetrack.domain.model.TrackPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GpxFormatterTest {

    private val ride = RideSummary(
        id = 1L,
        startedAtMillis = 1_700_000_000_000L, // 2023-11-14T22:13:20Z
        endedAtMillis = 1_700_000_060_000L,
        distanceMeters = 500.0,
        maxSpeedKmh = 60
    )

    private fun point(
        latitude: Double,
        longitude: Double,
        altitudeMeters: Double?,
        timestampMillis: Long
    ) = TrackPoint(
        latitude = latitude,
        longitude = longitude,
        altitudeMeters = altitudeMeters,
        speedMetersPerSecond = null,
        timestampMillis = timestampMillis
    )

    @Test
    fun headerDeclaresGpx11() {
        val gpx = GpxFormatter.format(ride, emptyList())

        assertTrue(gpx.contains("<gpx version=\"1.1\" creator=\"RideTrack\""))
        assertTrue(gpx.contains("xmlns=\"http://www.topografix.com/GPX/1/1\""))
    }

    @Test
    fun metadataUsesRideStartInUtc() {
        val gpx = GpxFormatter.format(ride, emptyList())

        assertTrue(gpx.contains("<metadata><time>2023-11-14T22:13:20Z</time></metadata>"))
    }

    @Test
    fun trackNameIncludesUtcStart() {
        val gpx = GpxFormatter.format(ride, emptyList())

        assertTrue(gpx.contains("<name>RideTrack 2023-11-14 22:13</name>"))
    }

    @Test
    fun rendersTrackPointWithCoordinatesAndTime() {
        val gpx = GpxFormatter.format(
            ride,
            listOf(point(5.4493898, 100.2956462, null, 1_700_000_010_000L))
        )

        assertTrue(gpx.contains("<trkpt lat=\"5.4493898\" lon=\"100.2956462\">"))
        assertTrue(gpx.contains("<time>2023-11-14T22:13:30Z</time>"))
        assertFalse(gpx.contains("<ele>"))
    }

    @Test
    fun elevationIsWrittenOnlyWhenPresent() {
        val gpx = GpxFormatter.format(
            ride,
            listOf(point(1.0, 2.0, altitudeMeters = 12.34, timestampMillis = 0L))
        )

        assertTrue(gpx.contains("<ele>12.3</ele>"))
    }

    @Test
    fun escapingCoversXmlSpecialCharacters() {
        assertEquals(
            "a &amp; b &lt;c&gt; &quot;d&quot; &apos;e&apos;",
            GpxFormatter.escape("a & b <c> \"d\" 'e'")
        )
    }
}
