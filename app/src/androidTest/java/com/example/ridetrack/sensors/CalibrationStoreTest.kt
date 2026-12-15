package com.example.ridetrack.sensors

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises the real SharedPreferences backing the calibration. */
@RunWith(AndroidJUnit4::class)
class CalibrationStoreTest {

    private lateinit var store: CalibrationStore

    @Before
    fun setUp() {
        store = CalibrationStore(ApplicationProvider.getApplicationContext())
        store.clear()
    }

    @After
    fun tearDown() {
        store.clear()
    }

    @Test
    fun defaultsToUncalibratedWithZeroOffset() {
        assertFalse(store.isCalibrated)
        assertEquals(0f, store.leanOffsetDegrees, 0.001f)
    }

    @Test
    fun savedOffsetIsReadBack() {
        store.saveLeanOffset(12.5f)

        assertTrue(store.isCalibrated)
        assertEquals(12.5f, store.leanOffsetDegrees, 0.001f)
    }

    @Test
    fun savedOffsetIsNormalised() {
        store.saveLeanOffset(190f)

        assertEquals(-170f, store.leanOffsetDegrees, 0.001f)
    }

    @Test
    fun v4OffsetIsUnchangedByBothSignMigrations() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("attitude_calibration", Context.MODE_PRIVATE)
        prefs.edit().clear().putFloat("lean_offset_degrees", 12.5f).commit()

        val migrated = CalibrationStore(context)
        assertEquals(12.5f, migrated.leanOffsetDegrees, 0.001f)

        val reopened = CalibrationStore(context)
        assertEquals(12.5f, reopened.leanOffsetDegrees, 0.001f)
    }

    @Test
    fun v5OffsetIsNegatedOnce() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("attitude_calibration", Context.MODE_PRIVATE)
        prefs.edit()
            .clear()
            .putFloat("lean_offset_degrees", 12.5f)
            .putBoolean("lean_sign_migrated_v2", true)
            .commit()

        val migrated = CalibrationStore(context)
        assertEquals(-12.5f, migrated.leanOffsetDegrees, 0.001f)

        val reopened = CalibrationStore(context)
        assertEquals(-12.5f, reopened.leanOffsetDegrees, 0.001f)
    }

    @Test
    fun clearRemovesCalibration() {
        store.saveLeanOffset(5f)

        store.clear()

        assertFalse(store.isCalibrated)
    }
}
