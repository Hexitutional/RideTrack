package com.example.ridetrack.ui.history

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.example.ridetrack.R
import com.example.ridetrack.domain.history.RideSample
import com.example.ridetrack.domain.history.buildRideSamples
import com.example.ridetrack.domain.model.GeoPoint
import com.example.ridetrack.domain.ride.ElapsedTime
import com.example.ridetrack.domain.ride.RideStats
import com.example.ridetrack.domain.ride.averageSpeedKmh
import com.example.ridetrack.ui.components.LabeledValue
import com.example.ridetrack.ui.components.rideModeLabelRes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Detail screen for one recorded ride: route preview, summary statistics and GPX export
 * through the system document picker (no storage permission, explicit user action).
 */
@Composable
fun RideDetailScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RideDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/gpx+xml")
    ) { uri ->
        if (uri != null) viewModel.exportTo(uri)
    }

    LaunchedEffect(state.deleted) {
        if (state.deleted) onBack()
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.detail_back)
                )
            }
            Text(
                text = stringResource(R.string.detail_title),
                style = MaterialTheme.typography.titleLarge
            )
        }

        val ride = state.ride
        when {
            state.loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }

            ride == null -> Text(
                text = stringResource(R.string.detail_not_found),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp)
            )

            else -> RideDetailContent(
                state = state,
                onExportClick = { exportLauncher.launch(viewModel.exportFileName()) },
                onDeleteConfirmed = viewModel::deleteRide
            )
        }
    }
}

@Composable
private fun RideDetailContent(
    state: RideDetailUiState,
    onExportClick: () -> Unit,
    onDeleteConfirmed: () -> Unit
) {
    val ride = state.ride ?: return
    var showDeleteDialog by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("EEE d MMM yyyy, HH:mm", Locale.getDefault()) }
    val unavailable = stringResource(R.string.map_speed_unavailable)
    val durationText = ride.durationMillis?.let { ElapsedTime.format(it) } ?: unavailable
    val distanceText = stringResource(R.string.hud_distance_format, ride.distanceMeters / 1_000.0)
    val avgText = RideStats(distanceMeters = ride.distanceMeters)
        .averageSpeedKmh(ride.durationMillis ?: 0L)
        ?.let { stringResource(R.string.hud_speed_format, it) }
        ?: unavailable
    val maxText = ride.maxSpeedKmh
        ?.let { stringResource(R.string.hud_speed_format, it) }
        ?: unavailable

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = dateFormat.format(Date(ride.startedAtMillis)),
            style = MaterialTheme.typography.titleMedium
        )
        if (state.points.size >= 2) {
            RideTrackPreviewMap(
                points = state.points.map { GeoPoint(it.latitude, it.longitude) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    LabeledValue(label = stringResource(R.string.hud_time), value = durationText)
                    LabeledValue(label = stringResource(R.string.hud_distance), value = distanceText)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    LabeledValue(label = stringResource(R.string.hud_avg), value = avgText)
                    LabeledValue(label = stringResource(R.string.hud_max), value = maxText)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    LabeledValue(
                        label = stringResource(R.string.detail_mode),
                        value = stringResource(rideModeLabelRes(ride.mode))
                    )
                    LabeledValue(
                        label = stringResource(R.string.detail_bike),
                        value = state.bike?.model ?: unavailable
                    )
                }
                val bike = state.bike
                if (bike != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        LabeledValue(
                            label = stringResource(R.string.detail_tyres),
                            value = bike.tyres.ifBlank { unavailable }
                        )
                        LabeledValue(
                            label = stringResource(R.string.detail_engine),
                            value = bike.engineCapacityCc
                                ?.let { stringResource(R.string.detail_engine_format, it) }
                                ?: unavailable
                        )
                    }
                }
            }
        }
        if (state.points.size >= 2) {
            val samples: List<RideSample> = remember(ride, state.points) {
                buildRideSamples(ride, state.points)
            }
            RideChartsSection(samples = samples, speedMaxKmh = ride.maxSpeedKmh)
        }
        Button(
            onClick = onExportClick,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) {
            Text(stringResource(R.string.detail_export))
        }
        state.exportResult?.let { result ->
            Text(
                text = stringResource(
                    when (result) {
                        ExportResult.Success -> R.string.detail_export_success
                        ExportResult.Failure -> R.string.detail_export_failure
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = when (result) {
                    ExportResult.Success -> MaterialTheme.colorScheme.primary
                    ExportResult.Failure -> MaterialTheme.colorScheme.error
                }
            )
        }
        Button(
            onClick = { showDeleteDialog = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            )
        ) {
            Text(stringResource(R.string.detail_delete))
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.detail_delete_title)) },
            text = { Text(stringResource(R.string.detail_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteConfirmed()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.bike_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.bike_cancel))
                }
            }
        )
    }
}
