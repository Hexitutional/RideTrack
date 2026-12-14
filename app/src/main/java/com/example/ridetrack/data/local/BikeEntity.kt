package com.example.ridetrack.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A motorcycle profile the rider can attach to a ride. Everything stays on the device.
 */
@Entity(tableName = "bikes")
data class BikeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val model: String,
    val tyres: String,
    val engineCapacityCc: Int?
)
