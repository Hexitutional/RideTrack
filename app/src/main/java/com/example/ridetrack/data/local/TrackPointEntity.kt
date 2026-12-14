package com.example.ridetrack.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One sample of a ride's path.
 *
 * Deleting a ride cascades to its points, and `rideId` is indexed because every read is
 * "all points of one ride, in time order".
 */
@Entity(
    tableName = "track_points",
    foreignKeys = [
        ForeignKey(
            entity = RideEntity::class,
            parentColumns = ["id"],
            childColumns = ["rideId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("rideId")]
)
data class TrackPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val rideId: Long,
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double?,
    val speedMetersPerSecond: Float?,
    val bearingDegrees: Float?,
    val accuracyMeters: Float,
    val timestampMillis: Long,
    /** Rider lean at this point in degrees (positive = right), null for older points. */
    val leanAngleDegrees: Float? = null,
    /** Total acceleration in g at this point, null for older points. */
    val gForce: Float? = null
)
