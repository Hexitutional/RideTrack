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

    init {
        // v5 shipped with an inverted roll sign: v2 flipped offsets for that convention,
        // and v3 flips them back now the original sign is restored. A v4 offset therefore
        // passes through both untouched, while a v5 offset is corrected once.
        val needsV2 = !prefs.getBoolean(KEY_SIGN_MIGRATED_V2, false)
        val needsV3 = !prefs.getBoolean(KEY_SIGN_MIGRATED_V3, false)
        if (needsV2 || needsV3) {
            val editor = prefs.edit()
            if (prefs.contains(KEY_LEAN_OFFSET)) {
                var offset = prefs.getFloat(KEY_LEAN_OFFSET, 0f)
                if (needsV2) offset = -offset
                if (needsV3) offset = -offset
                editor.putFloat(KEY_LEAN_OFFSET, AttitudeCalculator.normalizeDegrees(offset))
            }
            editor.putBoolean(KEY_SIGN_MIGRATED_V2, true)
            editor.putBoolean(KEY_SIGN_MIGRATED_V3, true)
            editor.apply()
        }
    }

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
        private const val KEY_SIGN_MIGRATED_V2 = "lean_sign_migrated_v2"
        private const val KEY_SIGN_MIGRATED_V3 = "lean_sign_migrated_v3"
    }
}
