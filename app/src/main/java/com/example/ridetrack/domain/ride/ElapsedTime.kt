package com.example.ridetrack.domain.ride

import java.util.Locale
import kotlin.math.max

/** Formats a ride's elapsed time as `m:ss`, switching to `h:mm:ss` from one hour up. */
object ElapsedTime {

    fun format(elapsedMillis: Long): String {
        val totalSeconds = max(elapsedMillis, 0L) / 1_000L
        val hours = totalSeconds / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
        }
    }
}
