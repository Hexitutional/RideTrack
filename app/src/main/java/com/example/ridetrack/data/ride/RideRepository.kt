package com.example.ridetrack.data.ride

import com.example.ridetrack.data.local.RideDao
import com.example.ridetrack.data.local.RideEntity
import com.example.ridetrack.data.local.RideRow
import com.example.ridetrack.data.local.TrackPointEntity
import com.example.ridetrack.domain.model.AttitudeSample
import com.example.ridetrack.domain.model.GeoPoint
import com.example.ridetrack.domain.model.LocationFix
import com.example.ridetrack.domain.model.RideMode
import com.example.ridetrack.domain.model.RideSummary
import com.example.ridetrack.domain.model.TrackPoint
import com.example.ridetrack.domain.ride.RideStats
import com.example.ridetrack.domain.ride.RideStatsAccumulator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Persistence for recorded rides. Storage is local only. */
@Singleton
class RideRepository @Inject constructor(
    private val rideDao: RideDao
) {

    suspend fun startRide(
        startedAtMillis: Long,
        mode: RideMode = RideMode.ROAD,
        bikeId: Long? = null
    ): Long = rideDao.insertRide(
        RideEntity(
            startedAtMillis = startedAtMillis,
            bikeId = bikeId,
            mode = mode.name
        )
    )

    /** Closes the ride and stores its summary statistics. */
    suspend fun endRide(rideId: Long, endedAtMillis: Long, stats: RideStats? = null) {
        rideDao.endRide(
            rideId = rideId,
            endedAtMillis = endedAtMillis,
            distanceMeters = stats?.distanceMeters ?: 0.0,
            maxSpeedKmh = stats?.maxSpeedKmh
        )
    }

    /** Stores one sample, with the latest rider attitude when the sensors had a reading. */
    suspend fun appendPoint(rideId: Long, fix: LocationFix, attitude: AttitudeSample? = null) {
        rideDao.insertPoint(fix.toTrackPoint(rideId, attitude))
    }

    /** All rides, newest first, each including its bike's model name when attached. */
    fun observeRides(): Flow<List<RideSummary>> =
        rideDao.observeRides().map { rows -> rows.map { it.toSummary() } }

    suspend fun getRideSummary(rideId: Long): RideSummary? =
        rideDao.getRideRow(rideId)?.toSummary()

    /** Permanently removes the ride and, via cascade, its track points. */
    suspend fun deleteRide(rideId: Long) {
        rideDao.deleteRide(rideId)
    }

    suspend fun getTrackPoints(rideId: Long): List<TrackPoint> =
        rideDao.getPoints(rideId).map { it.toTrackPoint() }

    /** The stored path of [rideId] in time order, for drawing the trail on the map. */
    fun observePoints(rideId: Long): Flow<List<GeoPoint>> =
        rideDao.observePoints(rideId).map { points ->
            points.map { GeoPoint(latitude = it.latitude, longitude = it.longitude) }
        }

    /**
     * Closes any ride left open by a process kill. Call once per process start. The
     * summary is recomputed from the stored points because the service never got to
     * write its final statistics.
     */
    suspend fun closeOrphanedRides() {
        for (ride in rideDao.getOpenRides()) {
            val points = rideDao.getPoints(ride.id)
            val accumulator = RideStatsAccumulator()
            points.forEach { accumulator.add(it.toLocationFix()) }
            val stats = accumulator.current
            val endedAtMillis = points.lastOrNull()?.timestampMillis ?: ride.startedAtMillis
            rideDao.endRide(ride.id, endedAtMillis, stats.distanceMeters, stats.maxSpeedKmh)
        }
    }
}

internal fun LocationFix.toTrackPoint(rideId: Long, attitude: AttitudeSample? = null): TrackPointEntity =
    TrackPointEntity(
        rideId = rideId,
        latitude = latitude,
        longitude = longitude,
        altitudeMeters = altitudeMeters,
        speedMetersPerSecond = speedMetersPerSecond,
        bearingDegrees = bearingDegrees,
        accuracyMeters = accuracyMeters,
        timestampMillis = timestampMillis,
        leanAngleDegrees = attitude?.leanAngleDegrees,
        gForce = attitude?.gForce
    )

private fun RideRow.toSummary(): RideSummary = RideSummary(
    id = ride.id,
    startedAtMillis = ride.startedAtMillis,
    endedAtMillis = ride.endedAtMillis,
    distanceMeters = ride.distanceMeters,
    maxSpeedKmh = ride.maxSpeedKmh,
    mode = RideMode.entries.firstOrNull { it.name == ride.mode } ?: RideMode.ROAD,
    bikeId = ride.bikeId,
    bikeModel = bikeModel
)

private fun TrackPointEntity.toTrackPoint(): TrackPoint = TrackPoint(
    latitude = latitude,
    longitude = longitude,
    altitudeMeters = altitudeMeters,
    speedMetersPerSecond = speedMetersPerSecond,
    timestampMillis = timestampMillis,
    leanAngleDegrees = leanAngleDegrees,
    gForce = gForce
)

private fun TrackPointEntity.toLocationFix(): LocationFix = LocationFix(
    latitude = latitude,
    longitude = longitude,
    altitudeMeters = altitudeMeters,
    accuracyMeters = accuracyMeters,
    speedMetersPerSecond = speedMetersPerSecond,
    bearingDegrees = bearingDegrees,
    timestampMillis = timestampMillis
)
