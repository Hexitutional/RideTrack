package com.example.ridetrack.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A recorded ride. [startedAtMillis] and [endedAtMillis] are wall-clock epoch millis;
 * the path itself lives in [TrackPointEntity] rows keyed by [id].
 *
 * [distanceMeters] and [maxSpeedKmh] are summaries written when the ride ends, so the
 * history list does not have to load every point. Rows created before schema v2 are
 * backfilled by [MIGRATION_1_2].
 */
@Entity(tableName = "rides")
data class RideEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startedAtMillis: Long,
    val endedAtMillis: Long? = null,
    @ColumnInfo(defaultValue = "0") val distanceMeters: Double = 0.0,
    val maxSpeedKmh: Int? = null,
    val bikeId: Long? = null,
    @ColumnInfo(defaultValue = "'ROAD'") val mode: String = "ROAD"
)
