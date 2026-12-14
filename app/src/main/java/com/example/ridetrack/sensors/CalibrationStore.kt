package com.example.ridetrack.sensors

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists the calibration offset captured when the rider stands the bike upright.
 *
 * SharedPreferences is enough for one float and avoids pulling in DataStore for it.
 */
@Singleton
class CalibrationStore @Inject constructor(
    @param:ApplicationContext context: Context
) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Whether the bike-stand calibration has been saved at least once. */
    val isCalibrated: Boolean
        get() = prefs.contains(KEY_LEAN_OFFSET)

    /** The raw roll reading taken as "upright", in degrees. */
    val leanOffsetDegrees: Float
        get() = prefs.getFloat(KEY_LEAN_OFFSET, 0f)

    fun saveLeanOffset(degrees: Float) {
        prefs.edit().putFloat(KEY_LEAN_OFFSET, AttitudeCalculator.normalizeDegrees(degrees)).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_LEAN_OFFSET).apply()
    }

    companion object {
        private const val PREFS_NAME = "attitude_calibration"
        private const val KEY_LEAN_OFFSET = "lean_offset_degrees"
    }
}
