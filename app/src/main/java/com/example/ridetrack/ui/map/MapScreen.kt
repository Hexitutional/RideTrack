package com.example.ridetrack.ui.map

import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.ridetrack.R
import com.example.ridetrack.domain.model.AttitudeSample
import com.example.ridetrack.domain.ride.ElapsedTime
import com.example.ridetrack.domain.ride.RideStats
import com.example.ridetrack.domain.ride.averageSpeedKmh
import com.example.ridetrack.service.TrackingState
import com.example.ridetrack.ui.components.AttributionTag
import com.example.ridetrack.ui.components.LabeledValue
import com.example.ridetrack.ui.util.findComponentActivity
import com.example.ridetrack.ui.util.openAppSettings
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Minus glyph for zoom-out. `material-icons-core` has no minus, and pulling in
 * `material-icons-extended` for one glyph would cost megabytes.
 */
private val MinusIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Minus",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = addPathNodes("M5 11h14v2H5z"),
        fill = SolidColor(Color.Black)
    ).build()
}

/**
 * Map destination: live position, speed and map controls.
 *
 * Location updates are collected only while this screen is resumed; leaving it cancels
 * the flow, which unregisters the location listener.
 */
@Composable
fun MapScreen(
    modifier: Modifier = Modifier,
    viewModel: MapViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val trackingState by viewModel.trackingState.collectAsState()
    val trail by viewModel.trail.collectAsState()
    val setupState by viewModel.setupState.collectAsState()
    val bikes by viewModel.bikes.collectAsState()
    val choosing = setupState as? RideSetupState.Choosing
    val countdown = setupState as? RideSetupState.Countdown
    val recordingState = trackingState as? TrackingState.Recording
    val recording = recordingState != null
    // While recording, the service is the single location client; the map shows its fixes
    // from shared state instead of running a second 1 s listener.
    val displayFix = recordingState?.latestFix ?: state.fix
    val context = LocalContext.current
    val activity = context.findComponentActivity()
    val mapHandle = remember { RideTrackMapHandle() }

    LaunchedEffect(activity, viewModel, recording) {
        activity?.lifecycle?.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.onScreenResumed()
            if (!recording) {
                viewModel.locationFixes().collect(viewModel::onFix)
            }
        }
    }

    // Countdown ticks once per second; each state change re-keys this effect.
    LaunchedEffect(setupState) {
        if (countdown != null) {
            delay(1_000L)
            viewModel.tickCountdown()
        }
    }

    // The start countdown doubles as calibration: the sensor runs only while it is up.
    LaunchedEffect(viewModel, countdown != null) {
        if (countdown != null) {
            viewModel.calibrationReadings().collect(viewModel::onCalibrationReading)
        }
    }

    // A mounted phone must not dim and lock while the rider is recording.
    DisposableEffect(activity, recording) {
        val window = activity?.window
        if (recording) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (state.hasLocationPermission) {
            RideTrackMapView(
                fix = displayFix,
                following = state.following,
                headingUp = recording,
                darkMap = recording,
                trail = trail,
                handle = mapHandle,
                onCameraGesture = viewModel::onMapPanned,
                modifier = Modifier.fillMaxSize()
            )
            if (recordingState != null) {
                RecordingHud(
                    startedAtMillis = recordingState.startedAtMillis,
                    stats = recordingState.stats,
                    attitude = recordingState.attitude,
                    speedKmh = displayFix?.speedKmh,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(12.dp)
                )
            } else {
                SpeedChip(
                    speedKmh = displayFix?.speedKmh,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(12.dp)
                )
            }
            MapControls(
                onZoomIn = mapHandle::zoomIn,
                onZoomOut = mapHandle::zoomOut,
                onRecenter = {
                    viewModel.onRecenter()
                    displayFix?.let(mapHandle::animateTo)
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(12.dp)
            )
            AttributionTag(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(12.dp)
            )
            RecordButton(
                recording = recording,
                onClick = viewModel::onRecordClicked,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 40.dp)
            )
        } else {
            LocationOffPrompt(
                onOpenSettings = { context.openAppSettings() },
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            )
        }
        if (countdown != null) {
            CountdownOverlay(
                secondsLeft = countdown.secondsLeft,
                onCancel = viewModel::onSetupCancelled
            )
        }
    }

    if (choosing != null) {
        RideSetupDialog(
            mode = choosing.mode,
            selectedBikeId = choosing.selectedBikeId,
            bikes = bikes,
            onModeSelected = viewModel::onSetupModeSelected,
            onBikeSelected = viewModel::onSetupBikeSelected,
            onConfirm = viewModel::onSetupConfirm,
            onDismiss = viewModel::onSetupCancelled
        )
    }
}

@Composable
private fun CountdownOverlay(
    secondsLeft: Int,
    onCancel: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.ride_countdown_calibrating),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            Text(
                text = secondsLeft.toString(),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 120.sp),
                color = MaterialTheme.colorScheme.primary
            )
            TextButton(
                onClick = onCancel,
                modifier = Modifier.heightIn(min = 56.dp)
            ) {
                Text(
                    text = stringResource(R.string.ride_setup_cancel),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun RecordButton(
    recording: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        colors = if (recording) {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            )
        } else {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) {
        Text(
            text = stringResource(
                if (recording) R.string.record_stop else R.string.record_start
            ),
            style = MaterialTheme.typography.titleMedium
        )
    }
}

/**
 * Recording cockpit: speed plus the ride's running figures. Replaces the plain speed
 * chip while a ride is being recorded.
 */
@Composable
private fun RecordingHud(
    startedAtMillis: Long,
    stats: RideStats,
    attitude: AttitudeSample?,
    speedKmh: Int?,
    modifier: Modifier = Modifier
) {
    val elapsedMillis by produceState(
        initialValue = (System.currentTimeMillis() - startedAtMillis).coerceAtLeast(0L),
        startedAtMillis
    ) {
        while (true) {
            value = (System.currentTimeMillis() - startedAtMillis).coerceAtLeast(0L)
            delay(1_000L)
        }
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = speedKmh?.toString() ?: stringResource(R.string.map_speed_unavailable),
                    style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.map_speed_unit),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                LabeledValue(
                    label = stringResource(R.string.hud_time),
                    value = ElapsedTime.format(elapsedMillis)
                )
                LabeledValue(
                    label = stringResource(R.string.hud_distance),
                    value = stringResource(R.string.hud_distance_format, stats.distanceMeters / 1_000.0)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                LabeledValue(
                    label = stringResource(R.string.hud_avg),
                    value = stats.averageSpeedKmh(elapsedMillis)
                        ?.let { stringResource(R.string.hud_speed_format, it) }
                        ?: stringResource(R.string.map_speed_unavailable)
                )
                LabeledValue(
                    label = stringResource(R.string.hud_max),
                    value = stats.maxSpeedKmh
                        ?.let { stringResource(R.string.hud_speed_format, it) }
                        ?: stringResource(R.string.map_speed_unavailable)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                LabeledValue(
                    label = stringResource(R.string.hud_lean),
                    value = when {
                        attitude == null -> stringResource(R.string.map_speed_unavailable)
                        attitude.leanAngleDegrees >= 0f -> stringResource(
                            R.string.hud_lean_right_format,
                            attitude.leanAngleDegrees.roundToInt()
                        )

                        else -> stringResource(
                            R.string.hud_lean_left_format,
                            (-attitude.leanAngleDegrees).roundToInt()
                        )
                    }
                )
                LabeledValue(
                    label = stringResource(R.string.hud_g),
                    value = attitude
                        ?.let { stringResource(R.string.hud_g_format, it.gForce) }
                        ?: stringResource(R.string.map_speed_unavailable)
                )
            }
        }
    }
}

@Composable
private fun SpeedChip(
    speedKmh: Int?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = speedKmh?.toString() ?: stringResource(R.string.map_speed_unavailable),
                style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.map_speed_unit),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MapControls(
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onRecenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.End
    ) {
        MapButton(
            icon = Icons.Filled.Add,
            contentDescription = stringResource(R.string.map_zoom_in),
            onClick = onZoomIn
        )
        MapButton(
            icon = MinusIcon,
            contentDescription = stringResource(R.string.map_zoom_out),
            onClick = onZoomOut
        )
        MapButton(
            icon = Icons.Filled.LocationOn,
            contentDescription = stringResource(R.string.map_recenter),
            onClick = onRecenter,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    }
}

/** 56dp circular button: the minimum target that is fair to hit with a glove on. */
@Composable
private fun MapButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(56.dp),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = 3.dp
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = contentDescription)
        }
    }
}

@Composable
private fun LocationOffPrompt(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Filled.LocationOn,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.map_location_off_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.map_location_off_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onOpenSettings,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) {
            Text(stringResource(R.string.permissions_open_settings))
        }
    }
}
