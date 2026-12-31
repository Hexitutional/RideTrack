package com.example.ridetrack.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Opens genuine legacy databases (created from the exported schema JSON files, identity
 * hashes included) through Room with the real migrations, checking schema validation,
 * summary backfill and the added attitude columns.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun migratesFrom1To3BackfillingSummaries() {
        val databaseName = "migration-test.db"
        context.deleteDatabase(databaseName)
        createV1Database(context.getDatabasePath(databaseName))

        val room = Room.databaseBuilder(context, RideTrackDatabase::class.java, databaseName)
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7
            )
            .build()
        try {
            val ride = runBlocking { room.rideDao().getRide(1L) }!!
            assertEquals(8_000L, ride.endedAtMillis)
            // 0.001 degrees of latitude is ~111 m; 20 m/s is 72 km/h.
            assertEquals(111.2, ride.distanceMeters, 2.0)
            assertEquals(72, ride.maxSpeedKmh)
            // v4 defaults: earlier rides are road rides with no bike.
            assertEquals("ROAD", ride.mode)
            assertNull(ride.bikeId)

            val points = runBlocking { room.rideDao().getPoints(1L) }
            assertEquals(2, points.size)
            assertNull(points.first().leanAngleDegrees)
            assertNull(points.first().gForce)
        } finally {
            room.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun migratesFrom2To3KeepingRidesAndAddingAttitudeColumns() {
        val databaseName = "migration-2-3-test.db"
        context.deleteDatabase(databaseName)
        createV2Database(context.getDatabasePath(databaseName))

        val room = Room.databaseBuilder(context, RideTrackDatabase::class.java, databaseName)
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7
            )
            .build()
        try {
            val ride = runBlocking { room.rideDao().getRide(1L) }!!
            assertEquals(99.0, ride.distanceMeters, 0.001)
            assertEquals(10, ride.maxSpeedKmh)

            val oldPoints = runBlocking { room.rideDao().getPoints(1L) }
            assertEquals(2, oldPoints.size)
            assertNull(oldPoints.first().leanAngleDegrees)
            assertNull(oldPoints.first().gForce)

            runBlocking {
                room.rideDao().insertPoint(
                    TrackPointEntity(
                        rideId = 1L,
                        latitude = 1.0,
                        longitude = 2.0,
                        altitudeMeters = null,
                        speedMetersPerSecond = null,
                        bearingDegrees = null,
                        accuracyMeters = 5f,
                        timestampMillis = 9_000L,
                        leanAngleDegrees = 12f,
                        gForce = 1.1f
                    )
                )
            }
            val newest = runBlocking { room.rideDao().getPoints(1L) }.last()
            assertEquals(12f, newest.leanAngleDegrees)
            assertEquals(1.1f, newest.gForce)
        } finally {
            room.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun migratesFrom4ToCurrentPreservingStoredLeanSign() {
        val databaseName = "migration-4-5-test.db"
        context.deleteDatabase(databaseName)
        createAttitudeDatabase(context.getDatabasePath(databaseName), version = 4)

        val room = Room.databaseBuilder(context, RideTrackDatabase::class.java, databaseName)
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7
            )
            .build()
        try {
            val points = runBlocking { room.rideDao().getPoints(1L) }
            assertEquals(2, points.size)
            assertEquals(12f, points.first().leanAngleDegrees!!, 0.001f)
            assertNull(points.last().leanAngleDegrees)
            assertEquals(1.1f, points.first().gForce!!, 0.001f)
        } finally {
            room.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun migratesFrom5To6NegatingStoredLeanAngles() {
        val databaseName = "migration-5-6-test.db"
        context.deleteDatabase(databaseName)
        createAttitudeDatabase(context.getDatabasePath(databaseName), version = 5)

        val room = Room.databaseBuilder(context, RideTrackDatabase::class.java, databaseName)
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7
            )
            .build()
        try {
            val points = runBlocking { room.rideDao().getPoints(1L) }
            assertEquals(2, points.size)
            assertEquals(-12f, points.first().leanAngleDegrees!!, 0.001f)
            assertNull(points.last().leanAngleDegrees)
            assertEquals(1.1f, points.first().gForce!!, 0.001f)
        } finally {
            room.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun migratesFrom6To7ClampingStoredLeanAngles() {
        val databaseName = "migration-6-7-test.db"
        context.deleteDatabase(databaseName)
        createAttitudeDatabase(
            context.getDatabasePath(databaseName),
            version = 6,
            leanAngles = listOf(120.0, -110.0)
        )

        val room = Room.databaseBuilder(context, RideTrackDatabase::class.java, databaseName)
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7
            )
            .build()
        try {
            val points = runBlocking { room.rideDao().getPoints(1L) }
            assertEquals(2, points.size)
            assertEquals(90f, points[0].leanAngleDegrees!!, 0.001f)
            assertEquals(-90f, points[1].leanAngleDegrees!!, 0.001f)
            assertEquals(1.1f, points[0].gForce!!, 0.001f)
        } finally {
            room.close()
            context.deleteDatabase(databaseName)
        }
    }

    private fun createV1Database(file: File) = createLegacyDatabase(file, version = 1, hash = V1_HASH) {
        it.execSQL(
            "CREATE TABLE IF NOT EXISTS `rides` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`startedAtMillis` INTEGER NOT NULL, `endedAtMillis` INTEGER)"
        )
        it.execSQL(
            "INSERT INTO rides (id, startedAtMillis, endedAtMillis) VALUES (1, 1000, 8000)"
        )
    }

    private fun createAttitudeDatabase(
        file: File,
        version: Int,
        leanAngles: List<Double?> = listOf(12.0, null)
    ) {
        file.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `rides` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`startedAtMillis` INTEGER NOT NULL, `endedAtMillis` INTEGER, " +
                    "`distanceMeters` REAL NOT NULL DEFAULT 0, `maxSpeedKmh` INTEGER, " +
                    "`bikeId` INTEGER, `mode` TEXT NOT NULL DEFAULT 'ROAD')"
            )
            db.execSQL(
                "INSERT INTO rides (id, startedAtMillis, endedAtMillis, distanceMeters, mode) " +
                    "VALUES (1, 1000, 8000, 99.0, 'ROAD')"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `track_points` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`rideId` INTEGER NOT NULL, `latitude` REAL NOT NULL, " +
                    "`longitude` REAL NOT NULL, `altitudeMeters` REAL, " +
                    "`speedMetersPerSecond` REAL, `bearingDegrees` REAL, " +
                    "`accuracyMeters` REAL NOT NULL, `timestampMillis` INTEGER NOT NULL, " +
                    "`leanAngleDegrees` REAL, `gForce` REAL, " +
                    "FOREIGN KEY(`rideId`) REFERENCES `rides`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_track_points_rideId` " +
                    "ON `track_points` (`rideId`)"
            )
            val sampleRows = listOf(4_000L to 5.0, 8_000L to 20.0)
            sampleRows.forEachIndexed { index, (timestamp, speed) ->
                val lean = leanAngles.getOrNull(index)
                db.execSQL(
                    "INSERT INTO track_points (rideId, latitude, longitude, altitudeMeters, " +
                        "speedMetersPerSecond, bearingDegrees, accuracyMeters, timestampMillis, " +
                        "leanAngleDegrees, gForce) " +
                        "VALUES (1, ?, 2.0, NULL, ?, NULL, 5.0, ?, ?, ?)",
                    arrayOf<Any?>(
                        1.0 + index * 0.001,
                        speed,
                        timestamp,
                        lean,
                        if (lean != null) 1.1 else null
                    )
                )
            }
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `bikes` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`model` TEXT NOT NULL, `tyres` TEXT NOT NULL, `engineCapacityCc` INTEGER)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS room_master_table " +
                    "(id INTEGER PRIMARY KEY,identity_hash TEXT)"
            )
            db.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, ?)",
                arrayOf(V4_HASH)
            )
            db.version = version
        } finally {
            db.close()
        }
    }

    private fun createV2Database(file: File) = createLegacyDatabase(file, version = 2, hash = V2_HASH) {
        it.execSQL(
            "CREATE TABLE IF NOT EXISTS `rides` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`startedAtMillis` INTEGER NOT NULL, `endedAtMillis` INTEGER, " +
                "`distanceMeters` REAL NOT NULL DEFAULT 0, `maxSpeedKmh` INTEGER)"
        )
        it.execSQL(
            "INSERT INTO rides (id, startedAtMillis, endedAtMillis, distanceMeters, maxSpeedKmh) " +
                "VALUES (1, 1000, 8000, 99.0, 10)"
        )
    }

    private fun createLegacyDatabase(
        file: File,
        version: Int,
        hash: String,
        insertRides: (SQLiteDatabase) -> Unit
    ) {
        file.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `track_points` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`rideId` INTEGER NOT NULL, `latitude` REAL NOT NULL, " +
                    "`longitude` REAL NOT NULL, `altitudeMeters` REAL, " +
                    "`speedMetersPerSecond` REAL, `bearingDegrees` REAL, " +
                    "`accuracyMeters` REAL NOT NULL, `timestampMillis` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`rideId`) REFERENCES `rides`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_track_points_rideId` " +
                    "ON `track_points` (`rideId`)"
            )
            insertRides(db)
            db.execSQL(
                "INSERT INTO track_points (rideId, latitude, longitude, altitudeMeters, " +
                    "speedMetersPerSecond, bearingDegrees, accuracyMeters, timestampMillis) " +
                    "VALUES (1, 1.000, 2.0, NULL, 5.0, NULL, 5.0, 4000), " +
                    "(1, 1.001, 2.0, NULL, 20.0, NULL, 5.0, 8000)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS room_master_table " +
                    "(id INTEGER PRIMARY KEY,identity_hash TEXT)"
            )
            db.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, ?)",
                arrayOf(hash)
            )
            db.version = version
        } finally {
            db.close()
        }
    }

    private companion object {
        const val V1_HASH = "1ed0c2f775bf15cc34d781255e724808"
        const val V2_HASH = "c3d5741ae0be5a0710759d31334137b0"
        const val V4_HASH = "ce289a456d0a22095c83149a6ae9fe5a"
    }
}
