package com.example.ridetrack.domain.model

/**
 * A latitude/longitude pair for drawing the recorded trail. Deliberately lighter than
 * [LocationFix]: the map only needs the geometry of stored points.
 */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)
