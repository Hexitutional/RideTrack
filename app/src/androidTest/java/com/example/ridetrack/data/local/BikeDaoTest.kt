package com.example.ridetrack.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Bike profile CRUD and how bikes join with rides. */
@RunWith(AndroidJUnit4::class)
class BikeDaoTest {

    private lateinit var database: RideTrackDatabase
    private lateinit var bikeDao: BikeDao
    private lateinit var rideDao: RideDao

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, RideTrackDatabase::class.java).build()
        bikeDao = database.bikeDao()
        rideDao = database.rideDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun bikesAreListedAlphabeticallyAndCanBeUpdated() = runBlocking {
        val yamahaId = bikeDao.insert(
            BikeEntity(model = "Yamaha", tyres = "Road 6", engineCapacityCc = 900)
        )
        bikeDao.insert(BikeEntity(model = "Aprilia", tyres = "", engineCapacityCc = null))

        assertEquals(
            listOf("Aprilia", "Yamaha"),
            bikeDao.observeBikes().first().map { it.model }
        )

        bikeDao.update(
            BikeEntity(id = yamahaId, model = "Yamaha MT-09", tyres = "S22", engineCapacityCc = 890)
        )

        val updated = bikeDao.getBike(yamahaId)!!
        assertEquals("Yamaha MT-09", updated.model)
        assertEquals(890, updated.engineCapacityCc)
    }

    @Test
    fun deletingBikeDetachesRidesButKeepsThem() = runBlocking {
        val bikeId = bikeDao.insert(
            BikeEntity(model = "Honda", tyres = "Pilot", engineCapacityCc = 600)
        )
        val rideId = rideDao.insertRide(
            RideEntity(startedAtMillis = 1_000L, bikeId = bikeId, mode = "TRACK")
        )

        val before = rideDao.getRideRow(rideId)!!
        assertEquals("Honda", before.bikeModel)
        assertEquals("TRACK", before.ride.mode)

        bikeDao.deleteAndDetach(bikeId)

        val after = rideDao.getRideRow(rideId)!!
        assertNull(after.bikeModel)
        assertNull(after.ride.bikeId)
        assertEquals("TRACK", after.ride.mode)
        assertNotNull(rideDao.getRide(rideId))
        assertNull(bikeDao.getBike(bikeId))
    }
}
