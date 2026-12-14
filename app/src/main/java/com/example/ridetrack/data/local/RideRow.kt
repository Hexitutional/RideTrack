package com.example.ridetrack.data.local

import androidx.room.Embedded

/** A ride joined with its bike's model name for list/detail display. */
data class RideRow(
    @Embedded val ride: RideEntity,
    val bikeModel: String?
)
