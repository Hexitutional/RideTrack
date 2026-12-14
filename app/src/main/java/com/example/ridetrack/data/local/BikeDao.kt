package com.example.ridetrack.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Data access for bike profiles. Deleting a bike detaches it from past rides. */
@Dao
interface BikeDao {

    @Insert
    suspend fun insert(bike: BikeEntity): Long

    @Update
    suspend fun update(bike: BikeEntity)

    @Query("DELETE FROM bikes WHERE id = :bikeId")
    suspend fun deleteById(bikeId: Long)

    @Query("UPDATE rides SET bikeId = NULL WHERE bikeId = :bikeId")
    suspend fun clearRideReferences(bikeId: Long)

    /** Removes the bike but keeps its rides, now recorded without a bike attached. */
    @Transaction
    suspend fun deleteAndDetach(bikeId: Long) {
        clearRideReferences(bikeId)
        deleteById(bikeId)
    }

    @Query("SELECT * FROM bikes ORDER BY model COLLATE NOCASE ASC")
    fun observeBikes(): Flow<List<BikeEntity>>

    @Query("SELECT * FROM bikes WHERE id = :bikeId")
    suspend fun getBike(bikeId: Long): BikeEntity?
}
