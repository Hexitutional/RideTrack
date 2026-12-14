package com.example.ridetrack.data.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.ridetrack.domain.permissions.PermissionStep
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads the current permission state from the platform.
 *
 * Every query is a synchronous system call, so callers can re-check cheaply whenever the
 * app resumes — which is the only reliable way to notice a change made in Settings.
 */
@Singleton
class PermissionsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    fun isGranted(step: PermissionStep): Boolean = when (step) {
        PermissionStep.Location -> isLocationGranted()
        PermissionStep.Notifications -> isNotificationGranted()
        PermissionStep.BackgroundLocation -> isBackgroundLocationGranted()
    }

    /**
     * Approximate or precise location both count: either lets the app show a position,
     * and demanding precise access would only push riders into denying it.
     */
    private fun isLocationGranted(): Boolean =
        isGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
            isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)

    private fun isNotificationGranted(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            isGranted(Manifest.permission.POST_NOTIFICATIONS)

    private fun isBackgroundLocationGranted(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            isGranted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
