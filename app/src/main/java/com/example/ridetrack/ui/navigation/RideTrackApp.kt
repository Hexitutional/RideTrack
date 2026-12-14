package com.example.ridetrack.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ridetrack.ui.music.MiniPlayer
import com.example.ridetrack.ui.permissions.PermissionsScreen
import com.example.ridetrack.ui.permissions.PermissionsViewModel

/**
 * Root composable. Shows the permission gate until the rider has been through the
 * permission steps, then the tabbed app.
 *
 * The gate sits in front of navigation on purpose: without location there is nothing to
 * navigate to, and it keeps the tabs free of permission branching.
 *
 * The root [Surface] is what supplies `LocalContentColor`; without it any `Text` that
 * relies on the default colour renders black and disappears in the dark theme.
 */
@Composable
fun RideTrackApp(
    modifier: Modifier = Modifier,
    permissionsViewModel: PermissionsViewModel = hiltViewModel()
) {
    val permissions by permissionsViewModel.uiState.collectAsState()
    val step = permissions.step

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        if (step == null) {
            RideTrackTabs()
        } else {
            PermissionsScreen(
                step = step,
                steps = permissions.steps,
                sdkInt = permissions.sdkInt,
                onCheck = permissionsViewModel::refresh,
                onSkip = { permissionsViewModel.skip(step) }
            )
        }
    }
}

/**
 * Bottom navigation bar plus the destination host.
 *
 * Tab switching uses `saveState`/`restoreState` so a tab keeps its scroll position and
 * state, which matters most for the map.
 */
@Composable
private fun RideTrackTabs(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        modifier = modifier,
        bottomBar = {
            Column {
                // Docked above the tabs rather than floating over the map, so it can
                // never cover the speed or telemetry HUD.
                MiniPlayer()
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    Destination.entries.forEach { destination ->
                        val selected = currentRoute == destination.route ||
                            (destination == Destination.History && currentRoute == RIDE_DETAIL_ROUTE)
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navController.navigateToTab(destination) },
                            icon = { Icon(destination.icon, contentDescription = null) },
                            label = { Text(stringResource(destination.labelRes)) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        RideTrackNavHost(
            navController = navController,
            modifier = Modifier.padding(innerPadding)
        )
    }
}

/**
 * Switches tabs without stacking duplicates: the graph's start destination is popped up
 * to, and the target tab is popped when it is already the current one.
 */
private fun NavHostController.navigateToTab(destination: Destination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
