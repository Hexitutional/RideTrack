package com.example.ridetrack.sensors

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pins down the sign and geometry assumptions of the lean-angle maths: positive = right
 * lean, a backward-tilted mount must not shift the reading, and calibration is subtracted.
 */
class AttitudeCalculatorTest {

    private val g = AttitudeCalculator.STANDARD_GRAVITY

    @Test
    fun atRestReadsOneG() {
        assertEquals(1.0f, AttitudeCalculator.gForce(0f, g, 0f), 0.001f)
    }

    @Test
    fun doubleGravityReadsTwoG() {
        assertEquals(2.0f, AttitudeCalculator.gForce(0f, 0f, 2f * g), 0.001f)
    }

    @Test
    fun uprightPhoneReadsZeroLean() {
        val raw = AttitudeCalculator.rawRollDegrees(0f, g)
        assertEquals(0f, raw, 0.01f)
    }

    @Test
    fun leaningRightIsPositive() {
        val leanRadians = Math.toRadians(20.0)
        val x = (-g * sin(leanRadians)).toFloat()
        val y = (g * cos(leanRadians)).toFloat()

        assertEquals(20f, AttitudeCalculator.rawRollDegrees(x, y), 0.1f)
    }

    @Test
    fun leaningLeftIsNegative() {
        val leanRadians = Math.toRadians(15.0)
        val x = (g * sin(leanRadians)).toFloat()
        val y = (g * cos(leanRadians)).toFloat()

        assertEquals(-15f, AttitudeCalculator.rawRollDegrees(x, y), 0.1f)
    }

    @Test
    fun mountBackTiltDoesNotChangeLean() {
        // Pitch of 30° (phone tilted back on the mount), lean of 20°.
        val pitch = Math.toRadians(30.0)
        val lean = Math.toRadians(20.0)
        val x = (-g * cos(pitch) * sin(lean)).toFloat()
        val y = (g * cos(pitch) * cos(lean)).toFloat()

        assertEquals(20f, AttitudeCalculator.rawRollDegrees(x, y), 0.1f)
    }

    @Test
    fun calibrationOffsetIsSubtracted() {
        assertEquals(0f, AttitudeCalculator.leanDegrees(12f, 12f), 0.001f)
        assertEquals(-12f, AttitudeCalculator.leanDegrees(0f, 12f), 0.001f)
    }

    @Test
    fun leanSaturatesBeyondNinetyDegrees() {
        assertEquals(90f, AttitudeCalculator.leanDegrees(170f, 20f), 0.001f)
        assertEquals(90f, AttitudeCalculator.leanDegrees(-170f, 20f), 0.001f)
        assertEquals(-90f, AttitudeCalculator.leanDegrees(170f, -20f), 0.001f)
        assertEquals(90f, AttitudeCalculator.leanDegrees(120f, 0f), 0.001f)
        assertEquals(-90f, AttitudeCalculator.leanDegrees(-120f, 0f), 0.001f)
    }

    @Test
    fun leanWrapsThenClampsInsideTheBand() {
        assertEquals(70f, AttitudeCalculator.leanDegrees(170f, 100f), 0.001f)
        assertEquals(-70f, AttitudeCalculator.leanDegrees(-170f, -100f), 0.001f)
        assertEquals(-170f, AttitudeCalculator.normalizeDegrees(190f), 0.001f)
    }

    @Test
    fun averagedRollSmoothsNoisySamples() {
        val twelve = Math.toRadians(12.0)
        val eight = Math.toRadians(8.0)
        val roll = AttitudeCalculator.averagedRollDegrees(
            xTotal = (-g * (sin(twelve) + sin(eight))).toFloat(),
            yTotal = (g * (cos(twelve) + cos(eight))).toFloat(),
            sampleCount = 2
        )

        assertEquals(10f, roll!!, 0.1f)
    }

    @Test
    fun averagedRollIsNullWithoutSamples() {
        assertEquals(null, AttitudeCalculator.averagedRollDegrees(0f, 0f, 0))
    }

    @Test
    fun sampleCombinesLeanAndG() {
        val leanRadians = Math.toRadians(20.0)
        val sample = AttitudeCalculator.sample(
            x = (-g * sin(leanRadians)).toFloat(),
            y = (g * cos(leanRadians)).toFloat(),
            z = 0f,
            calibrationOffsetDegrees = 0f
        )

        assertEquals(20f, sample.leanAngleDegrees, 0.1f)
        assertEquals(1.0f, sample.gForce, 0.01f)
    }
}
