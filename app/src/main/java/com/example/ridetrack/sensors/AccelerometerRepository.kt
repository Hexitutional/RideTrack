package com.example.ridetrack.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.ridetrack.domain.model.AccelerometerReading
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Accelerometer samples as a cold [Flow]: the listener is registered on first collection
 * and always unregistered when collection ends, so no sensor stays on in the background.
 *
 * Uses [SensorManager.SENSOR_DELAY_UI] (~15 Hz): lean and G change slowly enough, and a
 * slower rate matters for battery on long rides. Completes empty on devices without an
 * accelerometer.
 */
@Singleton
class AccelerometerRepository @Inject constructor(
    @param:ApplicationContext context: Context
) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    fun readings(): Flow<AccelerometerReading> = callbackFlow {
        val sensor = accelerometer
        if (sensor == null) {
            close()
            return@callbackFlow
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val values = event.values
                trySend(AccelerometerReading(x = values[0], y = values[1], z = values[2]))
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val registered = sensorManager.registerListener(
            listener,
            sensor,
            SensorManager.SENSOR_DELAY_UI
        )
        if (!registered) {
            close()
            return@callbackFlow
        }
        awaitClose { sensorManager.unregisterListener(listener) }
    }
}
