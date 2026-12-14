package com.example.ridetrack.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ridetrack.data.ride.RideRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Exercises the real Room database in memory: schema validation, queries and ordering.
 */
@RunWith(AndroidJUnit4::class)
class RideDaoTest {

    private lateinit var database: RideTrackDatabase
    private lateinit var dao: RideDao

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, RideTrackDatabase::class.java).build()
        dao = database.rideDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun insertedRideStartsOpenAndCanBeEndedWithSummary() = runBlocking {
        val rideId = dao.insertRide(RideEntity(startedAtMillis = 1_000L))

        val inserted = dao.getRide(rideId)
        assertNotNull(inserted)
        assertNull(inserted!!.endedAtMillis)

        dao.endRide(rideId, endedAtMillis = 5_000L, distanceMeters = 123.0, maxSpeedKmh = 42)

        val ended = dao.getRide(rideId)!!
        assertEquals(5_000L, ended.endedAtMillis)
        assertEquals(123.0, ended.distanceMeters, 0.001)
        assertEquals(42, ended.maxSpeedKmh)
    }

    @Test
    fun observeRidesReturnsNewestFirst() = runBlocking {
        dao.insertRide(RideEntity(startedAtMillis = 1_000L))
        dao.insertRide(RideEntity(startedAtMillis = 3_000L))

        val order = dao.observeRides().first().map { it.ride.startedAtMillis }

        assertEquals(listOf(3_000L, 1_000L), order)
    }

    @Test
    fun pointsAreReturnedInTimeOrder() = runBlocking {
        val rideId = dao.insertRide(RideEntity(startedAtMillis = 1_000L))
        dao.insertPoint(point(rideId, timestamp = 3_000L))
        dao.insertPoint(point(rideId, timestamp = 2_000L))

        val timestamps = dao.getPoints(rideId).map { it.timestampMillis }

        assertEquals(listOf(2_000L, 3_000L), timestamps)
    }

    @Test
    fun pointsOfOtherRidesAreNotReturned() = runBlocking {
        val firstRide = dao.insertRide(RideEntity(startedAtMillis = 1_000L))
        val secondRide = dao.insertRide(RideEntity(startedAtMillis = 2_000L))
        dao.insertPoint(point(firstRide, timestamp = 1_500L))
        dao.insertPoint(point(secondRide, timestamp = 2_500L))

        assertEquals(1, dao.getPoints(firstRide).size)
        assertEquals(1, dao.getPoints(secondRide).size)
    }

    @Test
    fun closeOrphanedRidesClosesRideAndComputesSummary() = runBlocking {
        val rideWithPoints = dao.insertRide(RideEntity(startedAtMillis = 1_000L))
        dao.insertPoint(point(rideWithPoints, timestamp = 4_000L, latitude = 1.000, speedMps = 5f))
        dao.insertPoint(point(rideWithPoints, timestamp = 8_000L, latitude = 1.001, speedMps = 20f))
        val rideWithoutPoints = dao.insertRide(RideEntity(startedAtMillis = 2_000L))
        val finishedRide = dao.insertRide(
            RideEntity(
                startedAtMillis = 3_000L,
                endedAtMillis = 3_500L,
                distanceMeters = 99.0,
                maxSpeedKmh = 10
            )
        )

        RideRepository(dao).closeOrphanedRides()

        val closed = dao.getRide(rideWithPoints)!!
        assertEquals(8_000L, closed.endedAtMillis)
        // 0.001 degrees of latitude is ~111 m; 20 m/s is 72 km/h.
        assertEquals(111.2, closed.distanceMeters, 2.0)
        assertEquals(72, closed.maxSpeedKmh)
        assertEquals(2_000L, dao.getRide(rideWithoutPoints)!!.endedAtMillis)
        assertEquals(99.0, dao.getRide(finishedRide)!!.distanceMeters, 0.001)
    }

    @Test
    fun observePointsEmitsInTimeOrder() = runBlocking {
        val rideId = dao.insertRide(RideEntity(startedAtMillis = 1_000L))
        dao.insertPoint(point(rideId, timestamp = 3_000L))
        dao.insertPoint(point(rideId, timestamp = 2_000L))

        val timestamps = dao.observePoints(rideId).first().map { it.timestampMillis }

        assertEquals(listOf(2_000L, 3_000L), timestamps)
    }

    @Test
    fun deletingRideRemovesItsPoints() = runBlocking {
        val rideId = dao.insertRide(RideEntity(startedAtMillis = 1_000L))
        dao.insertPoint(point(rideId, timestamp = 2_000L))

        RideRepository(dao).deleteRide(rideId)

        assertNull(dao.getRide(rideId))
        assertTrue(dao.getPoints(rideId).isEmpty())
        assertTrue(dao.observeRides().first().isEmpty())
    }

    private fun point(
        rideId: Long,
        timestamp: Long,
        latitude: Double = 1.0,
        speedMps: Float? = null
    ) = TrackPointEntity(
        rideId = rideId,
        latitude = latitude,
        longitude = 2.0,
        altitudeMeters = null,
        speedMetersPerSecond = speedMps,
        bearingDegrees = null,
        accuracyMeters = 5f,
        timestampMillis = timestamp
    )
}
