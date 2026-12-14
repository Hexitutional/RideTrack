package com.example.ridetrack.domain.permissions

/**
 * The permissions RideTrack needs, in the order they must be requested.
 *
 * The order is a platform requirement, not a preference: background location may only
 * be asked for after foreground location has been granted.
 */
enum class PermissionStep {
    /** Foreground location: live map and recording. */
    Location,

    /** Posting the persistent notification of the tracking service (Android 13+). */
    Notifications,

    /** Location while the screen is off (Android 10+). */
    BackgroundLocation
}
