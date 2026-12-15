package com.example.ridetrack.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.ridetrack.R
import com.example.ridetrack.ui.util.findComponentActivity

/**
 * Settings destination: bike profiles and the Notification-access entry point for music
 * controls. Lean calibration happens automatically during each ride's start countdown.
 */
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val bikes by viewModel.bikes.collectAsState()
    val activity = LocalContext.current.findComponentActivity()

    LaunchedEffect(activity, viewModel) {
        activity?.lifecycle?.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.onScreenResumed()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        BikesSection(
            bikes = bikes,
            onSave = viewModel::saveBike,
            onDelete = viewModel::deleteBike
        )
        Text(
            text = stringResource(R.string.settings_music_title),
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = stringResource(R.string.settings_music_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(
                if (state.musicAccessGranted) R.string.settings_music_granted
                else R.string.settings_music_not_granted
            ),
            style = MaterialTheme.typography.labelMedium,
            color = if (state.musicAccessGranted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        Button(
            onClick = {
                activity?.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) {
            Text(stringResource(R.string.settings_music_open_settings))
        }
    }
}
