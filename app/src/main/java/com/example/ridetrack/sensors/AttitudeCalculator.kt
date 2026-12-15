package com.example.ridetrack.sensors

import com.example.ridetrack.domain.model.AttitudeSample
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Pure accelerometer maths for lean angle and G-force.
 *
 * Assumes the phone is mounted upright, portrait, screen facing the rider, so the device
 * Z axis runs roughly along the bike. Leaning then rotates gravity within the X-Y plane,
 * and the mount's static back-tilt drops out of the atan2 ratio, leaving only a constant
 * offset that calibration removes. A phone lying flat cannot resolve lean this way.
 */
object AttitudeCalculator {

    const val STANDARD_GRAVITY = 9.80665f

    /** Total acceleration in g, gravity included: 1.0 at rest. */
    fun gForce(x: Float, y: Float, z: Float): Float =
        sqrt(x * x + y * y + z * z) / STANDARD_GRAVITY

    /**
     * Roll in degrees before calibration. Positive means the phone (and bike) tilted
     * toward its right edge, i.e. leaning right.
     */
    fun rawRollDegrees(x: Float, y: Float): Float =
        Math.toDegrees(atan2(-x.toDouble(), y.toDouble())).toFloat()

    /** Lean relative to the calibrated upright, wrapped to -180..180. */
    fun leanDegrees(rawRollDegrees: Float, calibrationOffsetDegrees: Float): Float =
        normalizeDegrees(rawRollDegrees - calibrationOffsetDegrees)

    /**
     * Raw roll for a still mount, averaged over accumulated X/Y samples so vibration and
     * bumps cancel out without wrap-around issues near ±180°. Null when there are none.
     */
    fun averagedRollDegrees(xTotal: Float, yTotal: Float, sampleCount: Int): Float? {
        if (sampleCount <= 0) return null
        return rawRollDegrees(xTotal / sampleCount, yTotal / sampleCount)
    }

    fun sample(x: Float, y: Float, z: Float, calibrationOffsetDegrees: Float): AttitudeSample =
        AttitudeSample(
            leanAngleDegrees = leanDegrees(rawRollDegrees(x, y), calibrationOffsetDegrees),
            gForce = gForce(x, y, z)
        )

    fun normalizeDegrees(degrees: Float): Float {
        var result = degrees
        while (result > 180f) result -= 360f
        while (result < -180f) result += 360f
        return result
    }
}
