package com.example.ridetrack.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Data access for rides and their points. All writes are suspending. */
@Dao
interface RideDao {

    @Insert
    suspend fun insertRide(ride: RideEntity): Long

    @Query(
        "UPDATE rides SET endedAtMillis = :endedAtMillis, distanceMeters = :distanceMeters, " +
            "maxSpeedKmh = :maxSpeedKmh WHERE id = :rideId"
    )
    suspend fun endRide(
        rideId: Long,
        endedAtMillis: Long,
        distanceMeters: Double,
        maxSpeedKmh: Int?
    )

    @Insert
    suspend fun insertPoint(point: TrackPointEntity)

    @Query("SELECT * FROM rides WHERE id = :rideId")
    suspend fun getRide(rideId: Long): RideEntity?

    @Query(
        "SELECT rides.*, bikes.model AS bikeModel FROM rides " +
            "LEFT JOIN bikes ON bikes.id = rides.bikeId WHERE rides.id = :rideId"
    )
    suspend fun getRideRow(rideId: Long): RideRow?

    @Query(
        "SELECT rides.*, bikes.model AS bikeModel FROM rides " +
            "LEFT JOIN bikes ON bikes.id = rides.bikeId ORDER BY rides.startedAtMillis DESC"
    )
    fun observeRides(): Flow<List<RideRow>>

    @Query("SELECT * FROM rides WHERE endedAtMillis IS NULL")
    suspend fun getOpenRides(): List<RideEntity>

    /** Removes the ride; its track points are deleted by the cascade foreign key. */
    @Query("DELETE FROM rides WHERE id = :rideId")
    suspend fun deleteRide(rideId: Long)

    @Query("SELECT * FROM track_points WHERE rideId = :rideId ORDER BY timestampMillis ASC")
    suspend fun getPoints(rideId: Long): List<TrackPointEntity>

    @Query("SELECT * FROM track_points WHERE rideId = :rideId ORDER BY timestampMillis ASC")
    fun observePoints(rideId: Long): Flow<List<TrackPointEntity>>
}
