package com.example.ridetrack.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.ridetrack.MainActivity
import com.example.ridetrack.R
import com.example.ridetrack.data.location.LocationRepository
import com.example.ridetrack.data.ride.RideRepository
import com.example.ridetrack.domain.model.AttitudeSample
import com.example.ridetrack.domain.model.RideMode
import com.example.ridetrack.domain.ride.RideStatsAccumulator
import com.example.ridetrack.sensors.AccelerometerRepository
import com.example.ridetrack.sensors.AttitudeCalculator
import com.example.ridetrack.sensors.CalibrationStore
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Foreground service that records a ride: it owns the open `rides` row and appends a
 * `track_points` row for every location fix until stopped.
 *
 * Foreground is not optional here — Android kills background location collection, and
 * the persistent notification is what tells the rider that recording is still on.
 */
@AndroidEntryPoint
class TrackingService : Service() {

    @Inject
    lateinit var locationRepository: LocationRepository

    @Inject
    lateinit var rideRepository: RideRepository

    @Inject
    lateinit var stateHolder: TrackingStateHolder

    @Inject
    lateinit var accelerometerRepository: AccelerometerRepository

    @Inject
    lateinit var calibrationStore: CalibrationStore

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var trackingJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val mode = RideMode.entries
                    .firstOrNull { it.name == intent.getStringExtra(EXTRA_MODE) }
                    ?: RideMode.ROAD
                val bikeId = intent.getLongExtra(EXTRA_BIKE_ID, NO_BIKE_ID).takeIf { it > 0L }
                startTracking(mode, bikeId)
            }

            ACTION_STOP -> stopTracking()
            else -> Unit
        }
        // Not sticky: a ride cannot be resumed meaningfully after the process was killed.
        return START_NOT_STICKY
    }

    private fun startTracking(mode: RideMode, bikeId: Long?) {
        // A double tap on "Start ride" must not open two rides.
        if (trackingJob?.isActive == true) return
        if (!locationRepository.hasLocationPermission()) {
            stopSelf()
            return
        }
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } catch (_: SecurityException) {
            // Android 14+ throws if the location permission was revoked mid-flow.
            stopSelf()
            return
        }
        trackingJob = serviceScope.launch {
            val thisJob = coroutineContext[Job]
            val startedAt = System.currentTimeMillis()
            val rideId = rideRepository.startRide(startedAt, mode, bikeId)
            stateHolder.update(TrackingState.Recording(rideId, startedAt))
            val accumulator = RideStatsAccumulator()
            // Latest sensor sample, attached to each stored point. Both producers run on
            // the main dispatcher, so plain access is safe.
            var latestAttitude: AttitudeSample? = null
            try {
                // Sensor child job: cancelled with the tracking job, which unregisters
                // the accelerometer listener via the flow's awaitClose.
                launch {
                    val leanOffset = calibrationStore.leanOffsetDegrees
                    accelerometerRepository.readings().collect { reading ->
                        val sample = AttitudeCalculator.sample(
                            x = reading.x,
                            y = reading.y,
                            z = reading.z,
                            calibrationOffsetDegrees = leanOffset
                        )
                        latestAttitude = sample
                        stateHolder.updateRecording { it.copy(attitude = sample) }
                    }
                }
                locationRepository.locationUpdates().collect { fix ->
                    rideRepository.appendPoint(rideId, fix, latestAttitude)
                    val stats = accumulator.add(fix)
                    stateHolder.updateRecording { it.copy(stats = stats, latestFix = fix) }
                }
            } finally {
                // Runs on stop, natural flow completion and cancellation alike, so the
                // ride never stays open and the notification never outlives it.
                // NonCancellable because the scope may already be cancelling.
                withContext(NonCancellable) {
                    rideRepository.endRide(
                        rideId = rideId,
                        endedAtMillis = System.currentTimeMillis(),
                        stats = accumulator.current
                    )
                    // A newer job (rapid stop then start) now owns the service; only the
                    // current owner may reset state and leave foreground.
                    if (trackingJob == thisJob) {
                        trackingJob = null
                        stateHolder.update(TrackingState.Idle)
                        ServiceCompat.stopForeground(
                            this@TrackingService,
                            ServiceCompat.STOP_FOREGROUND_REMOVE
                        )
                        stopSelf()
                    }
                }
            }
        }
    }

    private fun stopTracking() {
        val job = trackingJob
        if (job == null) {
            stopSelf()
            return
        }
        // The job's finally block ends the ride and leaves foreground.
        serviceScope.launch { job.cancelAndJoin() }
    }

    override fun onDestroy() {
        trackingJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            REQUEST_OPEN,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, TrackingService::class.java).setAction(ACTION_STOP)
        val stopPendingIntent = PendingIntent.getService(
            this,
            REQUEST_STOP,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_track)
            .setContentTitle(getString(R.string.tracking_notification_title))
            .setContentText(getString(R.string.tracking_notification_text))
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, getString(R.string.tracking_notification_stop), stopPendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.tracking_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.tracking_channel_description)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    companion object {
        const val ACTION_START = "com.example.ridetrack.action.START_TRACKING"
        const val ACTION_STOP = "com.example.ridetrack.action.STOP_TRACKING"
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_BIKE_ID = "extra_bike_id"

        private const val NO_BIKE_ID = -1L
        private const val CHANNEL_ID = "ride_recording"
        private const val NOTIFICATION_ID = 1
        private const val REQUEST_OPEN = 0
        private const val REQUEST_STOP = 1
    }
}
