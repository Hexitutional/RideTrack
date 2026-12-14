package com.example.ridetrack

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ridetrack.ui.navigation.RideTrackApp
import com.example.ridetrack.ui.theme.RideTrackTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Single-activity host. All UI lives in Compose; [RideTrackApp] owns navigation.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RideTrackTheme {
                RideTrackApp()
            }
        }
    }
}
