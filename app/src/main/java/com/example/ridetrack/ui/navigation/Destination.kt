package com.example.ridetrack.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ridetrack.R

/**
 * Top-level destinations reachable from the bottom navigation bar.
 *
 * Declaration order is the tab order, and the first entry is the start destination.
 * Icons come from `material-icons-core` on purpose; pulling in
 * `material-icons-extended` for a handful of glyphs would add megabytes to the APK.
 */
enum class Destination(
    val route: String,
    @get:StringRes val labelRes: Int,
    val icon: ImageVector
) {
    Map(
        route = "map",
        labelRes = R.string.nav_map,
        icon = Icons.Filled.Place
    ),
    History(
        route = "history",
        labelRes = R.string.nav_history,
        icon = Icons.AutoMirrored.Filled.List
    ),
    Settings(
        route = "settings",
        labelRes = R.string.nav_settings,
        icon = Icons.Filled.Settings
    )
}
