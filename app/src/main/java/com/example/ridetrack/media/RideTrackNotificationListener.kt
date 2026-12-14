package com.example.ridetrack.media

import android.service.notification.NotificationListenerService

/**
 * Exists only to grant [MediaSessionRepository] access to other apps' media sessions.
 *
 * Android exposes media sessions to the active notification listener, which the user
 * enables under Notification access. No notification callbacks are overridden: RideTrack
 * must not read notification content, only media-session metadata.
 */
class RideTrackNotificationListener : NotificationListenerService()
