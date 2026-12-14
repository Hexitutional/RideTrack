package com.example.ridetrack.ui.permissions

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.ridetrack.R
import com.example.ridetrack.domain.permissions.PermissionStep
import com.example.ridetrack.ui.util.findComponentActivity
import com.example.ridetrack.ui.util.openAppSettings

/**
 * Explains one permission at a time and asks for it.
 *
 * Two platform behaviours drive the design: a permanently denied permission never shows
 * a dialog again (so the only way forward is system settings), and on Android 11+ the
 * "allow all the time" location option cannot be granted from an in-app dialog at all.
 * Both cases swap the primary button to "Open settings".
 */
@Composable
fun PermissionsScreen(
    step: PermissionStep,
    steps: List<PermissionStep>,
    sdkInt: Int,
    onCheck: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context.findComponentActivity()
    val requested = remember(step) { permissionsFor(step) }

    // Set when a denial means Android will no longer show the dialog.
    var blocked by remember(step) { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.any { it }
        onCheck()
        blocked = !granted && activity != null &&
            requested.none { activity.shouldShowRequestPermissionRationale(it) }
    }

    // Granting from system settings happens outside the app, so re-read on every resume.
    DisposableEffect(activity, onCheck) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onCheck()
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }

    // Android 11+ hides "Allow all the time" from the dialog, so settings is the only route.
    val needsSettings = blocked ||
        (step == PermissionStep.BackgroundLocation && sdkInt >= Build.VERSION_CODES.R)

    Column(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(
                R.string.permissions_step,
                steps.indexOf(step) + 1,
                steps.size
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(24.dp))
        Icon(
            imageVector = iconFor(step),
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(titleFor(step)),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(bodyFor(step)),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (blocked) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.permissions_blocked_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = {
                if (needsSettings) {
                    activity?.openAppSettings()
                } else {
                    launcher.launch(requested.toTypedArray())
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) {
            Text(
                text = stringResource(
                    if (needsSettings) R.string.permissions_open_settings else R.string.permissions_allow
                )
            )
        }
        TextButton(
            onClick = onSkip,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) {
            Text(stringResource(R.string.permissions_not_now))
        }
    }
}

private fun iconFor(step: PermissionStep) = when (step) {
    PermissionStep.Location -> Icons.Filled.LocationOn
    PermissionStep.Notifications -> Icons.Filled.Notifications
    PermissionStep.BackgroundLocation -> Icons.Filled.Settings
}

private fun titleFor(step: PermissionStep) = when (step) {
    PermissionStep.Location -> R.string.permissions_location_title
    PermissionStep.Notifications -> R.string.permissions_notifications_title
    PermissionStep.BackgroundLocation -> R.string.permissions_background_title
}

private fun bodyFor(step: PermissionStep) = when (step) {
    PermissionStep.Location -> R.string.permissions_location_body
    PermissionStep.Notifications -> R.string.permissions_notifications_body
    PermissionStep.BackgroundLocation -> R.string.permissions_background_body
}

private fun permissionsFor(step: PermissionStep): List<String> = when (step) {
    // Both are requested so the rider can pick approximate accuracy on Android 12+.
    PermissionStep.Location -> listOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    PermissionStep.Notifications -> listOf(Manifest.permission.POST_NOTIFICATIONS)
    PermissionStep.BackgroundLocation -> listOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
}
