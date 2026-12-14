package com.example.ridetrack.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = Amber,
    onPrimary = OnAmber,
    secondary = MutedText,
    onSecondary = DarkBackground,
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = OnAmberContainerDark,
    background = DarkBackground,
    onBackground = LightText,
    surface = DarkSurface,
    onSurface = LightText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = MutedText,
    outline = DarkOutline,
    error = DangerRed,
    onError = DarkBackground
)

private val LightColorScheme = lightColorScheme(
    primary = AmberDark,
    onPrimary = LightSurface,
    secondary = LightOutline,
    onSecondary = DarkText,
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = OnAmberContainerLight,
    background = LightBackground,
    onBackground = DarkText,
    surface = LightSurface,
    onSurface = DarkText,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOutline,
    outline = LightOutline,
    error = DangerRed,
    onError = LightSurface
)

/**
 * Applies the RideTrack colour scheme and typography.
 *
 * The rider is on a moving vehicle, so the app is dark by default and never uses
 * Material You dynamic colour: wallpaper-derived palettes cannot guarantee the
 * contrast this UI depends on. Pass [darkTheme] as `false` to preview the light
 * scheme that a future user setting will expose.
 */
@Composable
fun RideTrackTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
