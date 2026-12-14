package com.example.ridetrack.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.ridetrack.ui.history.HistoryScreen
import com.example.ridetrack.ui.history.RideDetailScreen
import com.example.ridetrack.ui.map.MapScreen
import com.example.ridetrack.ui.settings.SettingsScreen

/** Navigation argument and route for the ride detail screen. */
const val RIDE_DETAIL_ARG = "rideId"
const val RIDE_DETAIL_ROUTE = "ride/{$RIDE_DETAIL_ARG}"

fun rideDetailRoute(rideId: Long): String = "ride/$rideId"

/**
 * Hosts the top-level destinations plus the ride detail screen nested under History.
 * Screens stay stateless here; each gets its own ViewModel.
 */
@Composable
fun RideTrackNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    startDestination: String = Destination.Map.route
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable(Destination.Map.route) { MapScreen() }
        composable(Destination.History.route) {
            HistoryScreen(onRideClick = { rideId -> navController.navigate(rideDetailRoute(rideId)) })
        }
        composable(Destination.Settings.route) { SettingsScreen() }
        composable(
            route = RIDE_DETAIL_ROUTE,
            arguments = listOf(navArgument(RIDE_DETAIL_ARG) { type = NavType.LongType })
        ) {
            RideDetailScreen(onBack = { navController.popBackStack() })
        }
    }
}
