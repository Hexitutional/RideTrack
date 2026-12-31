package com.example.ridetrack.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.ridetrack.domain.model.LocationFix
import com.example.ridetrack.domain.ride.RideStatsAccumulator

/**
 * Adds the per-ride summary columns introduced for the history screen and fills them for
 * rides recorded before the upgrade by replaying their stored points.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE rides ADD COLUMN distanceMeters REAL NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE rides ADD COLUMN maxSpeedKmh INTEGER")
        backfillRideSummaries(db)
    }
}

/**
 * Adds per-point lean angle and G-force so the ride detail screen can chart them over
 * the whole ride. Existing points keep NULL: those values were never recorded.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE track_points ADD COLUMN leanAngleDegrees REAL")
        db.execSQL("ALTER TABLE track_points ADD COLUMN gForce REAL")
    }
}

/**
 * Adds bike profiles and links each ride to the chosen bike and ride mode (road/track).
 * Earlier rides have no bike and default to road mode.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `bikes` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`model` TEXT NOT NULL, `tyres` TEXT NOT NULL, `engineCapacityCc` INTEGER)"
        )
        db.execSQL("ALTER TABLE rides ADD COLUMN bikeId INTEGER")
        db.execSQL("ALTER TABLE rides ADD COLUMN mode TEXT NOT NULL DEFAULT 'ROAD'")
    }
}

/**
 * Flips stored lean angles as part of the v5 roll-sign change. That sign proved wrong,
 * so [MIGRATION_5_6] flips them back; together they leave v4 data unchanged.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        negateStoredLeanAngles(db)
    }
}

/**
 * Restores the original lean sign convention: rides migrated to v5 and rides recorded on
 * v5 both hold negated angles, so negating once more makes left/right correct again.
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        negateStoredLeanAngles(db)
    }
}

/**
 * Clamps stored lean angles to the physically meaningful -90..90 range. Earlier builds
 * wrapped past-horizontal rolls into ±180, leaving rides with bogus 100°+ leans.
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "UPDATE track_points SET leanAngleDegrees = " +
                "MAX(-90.0, MIN(90.0, leanAngleDegrees)) " +
                "WHERE leanAngleDegrees IS NOT NULL " +
                "AND (leanAngleDegrees > 90.0 OR leanAngleDegrees < -90.0)"
        )
    }
}

private fun negateStoredLeanAngles(db: SupportSQLiteDatabase) {
    db.execSQL(
        "UPDATE track_points SET leanAngleDegrees = -leanAngleDegrees " +
            "WHERE leanAngleDegrees IS NOT NULL"
    )
}

private fun backfillRideSummaries(db: SupportSQLiteDatabase) {
    val rideIds = mutableListOf<Long>()
    db.query("SELECT id FROM rides").use { cursor ->
        while (cursor.moveToNext()) {
            rideIds += cursor.getLong(0)
        }
    }
    for (rideId in rideIds) {
        val accumulator = RideStatsAccumulator()
        db.query(
            "SELECT latitude, longitude, altitudeMeters, speedMetersPerSecond, " +
                "bearingDegrees, accuracyMeters, timestampMillis " +
                "FROM track_points WHERE rideId = ? ORDER BY timestampMillis ASC",
            arrayOf(rideId)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                accumulator.add(
                    LocationFix(
                        latitude = cursor.getDouble(0),
                        longitude = cursor.getDouble(1),
                        altitudeMeters = if (cursor.isNull(2)) null else cursor.getDouble(2),
                        accuracyMeters = cursor.getFloat(5),
                        speedMetersPerSecond = if (cursor.isNull(3)) null else cursor.getFloat(3),
                        bearingDegrees = if (cursor.isNull(4)) null else cursor.getFloat(4),
                        timestampMillis = cursor.getLong(6)
                    )
                )
            }
        }
        val stats = accumulator.current
        db.execSQL(
            "UPDATE rides SET distanceMeters = ?, maxSpeedKmh = ? WHERE id = ?",
            arrayOf<Any?>(stats.distanceMeters, stats.maxSpeedKmh, rideId)
        )
    }
}
