package com.example.ridetrack.domain.model

/** Raw accelerometer sample in device axes (m/s²), gravity included. */
data class AccelerometerReading(
    val x: Float,
    val y: Float,
    val z: Float
)

/**
 * Rider attitude derived from the accelerometer.
 */
data class AttitudeSample(
    /** Degrees, positive = leaning to the rider's right, saturated to -90..90. */
    val leanAngleDegrees: Float,
    /** Total acceleration in units of standard gravity (1.0 at rest). */
    val gForce: Float
)
