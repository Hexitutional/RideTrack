package com.example.ridetrack.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.ridetrack.domain.model.RideMode
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sends start/stop commands to [TrackingService] without exposing service intents to
 * the UI layer.
 */
@Singleton
class TrackingController @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    fun startTracking(mode: RideMode, bikeId: Long?) {
        val intent = Intent(context, TrackingService::class.java)
            .setAction(TrackingService.ACTION_START)
            .putExtra(TrackingService.EXTRA_MODE, mode.name)
        if (bikeId != null) {
            intent.putExtra(TrackingService.EXTRA_BIKE_ID, bikeId)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopTracking() {
        val intent = Intent(context, TrackingService::class.java)
            .setAction(TrackingService.ACTION_STOP)
        context.startService(intent)
    }
}
