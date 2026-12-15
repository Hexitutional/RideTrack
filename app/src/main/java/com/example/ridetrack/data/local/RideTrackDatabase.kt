package com.example.ridetrack.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Local ride store. Nothing here leaves the device; the file is created by
 * [com.example.ridetrack.di.DatabaseModule].
 */
@Database(
    entities = [RideEntity::class, TrackPointEntity::class, BikeEntity::class],
    version = 6
)
abstract class RideTrackDatabase : RoomDatabase() {
    abstract fun rideDao(): RideDao
    abstract fun bikeDao(): BikeDao
}
