package com.example.ridetrack.domain.geo

import com.example.ridetrack.domain.model.GeoPoint
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private const val EARTH_RADIUS_METERS = 6_371_000.0

/**
 * Point reached by travelling [distanceMeters] on a great circle from
 * ([latitude], [longitude]) along [bearingDegrees] (0 = north, clockwise).
 *
 * Used to aim the riding camera ahead of the rider so the road in front fills the screen.
 */
fun destinationPoint(
    latitude: Double,
    longitude: Double,
    bearingDegrees: Double,
    distanceMeters: Double
): GeoPoint {
    val angularDistance = distanceMeters / EARTH_RADIUS_METERS
    val bearingRadians = Math.toRadians(bearingDegrees)
    val latitudeRadians = Math.toRadians(latitude)
    val destinationLatitude = asin(
        sin(latitudeRadians) * cos(angularDistance) +
            cos(latitudeRadians) * sin(angularDistance) * cos(bearingRadians)
    )
    val destinationLongitude = Math.toRadians(longitude) + atan2(
        sin(bearingRadians) * sin(angularDistance) * cos(latitudeRadians),
        cos(angularDistance) - sin(latitudeRadians) * sin(destinationLatitude)
    )
    return GeoPoint(
        latitude = Math.toDegrees(destinationLatitude),
        longitude = Math.toDegrees(destinationLongitude)
    )
}
