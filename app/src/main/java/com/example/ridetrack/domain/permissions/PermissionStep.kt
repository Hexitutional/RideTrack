package com.example.ridetrack.domain.permissions

/**
 * The permissions RideTrack needs, in the order they must be requested.
 *
 * Location comes first because the app has nothing to show without it; the notification
 * permission only matters once a ride starts. Recording with the screen off is covered
 * by the location-typed foreground service, so background location is not requested.
 */
enum class PermissionStep {
    /** Foreground location: live map and recording. */
    Location,

    /** Posting the persistent notification of the tracking service (Android 13+). */
    Notifications
}
