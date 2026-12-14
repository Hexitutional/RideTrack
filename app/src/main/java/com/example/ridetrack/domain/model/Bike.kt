package com.example.ridetrack.domain.model

/** A motorcycle profile used to label rides. Stored locally only. */
data class Bike(
    val id: Long,
    val model: String,
    val tyres: String,
    val engineCapacityCc: Int?
)
