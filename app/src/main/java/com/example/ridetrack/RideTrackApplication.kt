package com.example.ridetrack

import android.app.Application
import com.example.ridetrack.data.ride.RideRepository
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import javax.inject.Inject

/**
 * Application entry point. Hilt builds the dependency graph that the rest of the
 * app injects from; it must stay the `android:name` of `<application>`.
 */
@HiltAndroidApp
class RideTrackApplication : Application() {

    @Inject
    lateinit var rideRepository: RideRepository

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // MapLibre needs its shared native library initialised before any MapView is
        // constructed; doing it here keeps the first map screen from racing it.
        MapLibre.getInstance(this)
        // The service is START_NOT_STICKY, so a fresh process cannot be mid-recording.
        // Any ride still open was orphaned by a process kill and must be closed.
        applicationScope.launch { rideRepository.closeOrphanedRides() }
    }
}
