package com.example.ridetrack.ui.components

import androidx.annotation.StringRes
import com.example.ridetrack.R
import com.example.ridetrack.domain.model.RideMode

/** String resource for a ride mode label. */
@StringRes
fun rideModeLabelRes(mode: RideMode): Int = when (mode) {
    RideMode.ROAD -> R.string.ride_mode_road
    RideMode.TRACK -> R.string.ride_mode_track
}
