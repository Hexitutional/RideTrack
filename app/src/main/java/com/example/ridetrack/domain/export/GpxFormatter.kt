package com.example.ridetrack.domain.export

import com.example.ridetrack.domain.model.RideSummary
import com.example.ridetrack.domain.model.TrackPoint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Renders a ride as GPX 1.1, the interchange format most ride and map tools import.
 *
 * Built by hand rather than with an XML library: the document shape is fixed and small,
 * and this keeps the export pure JVM code that can be unit tested.
 */
object GpxFormatter {

    private const val ISO_8601_UTC = "yyyy-MM-dd'T'HH:mm:ss'Z'"

    fun format(ride: RideSummary, points: List<TrackPoint>): String {
        val isoFormat = SimpleDateFormat(ISO_8601_UTC, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val nameFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val builder = StringBuilder()
        builder.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        builder.append(
            "<gpx version=\"1.1\" creator=\"RideTrack\" " +
                "xmlns=\"http://www.topografix.com/GPX/1/1\">\n"
        )
        builder.append("  <metadata><time>")
            .append(isoFormat.format(Date(ride.startedAtMillis)))
            .append("</time></metadata>\n")
        builder.append("  <trk>\n")
        builder.append("    <name>")
            .append(escape("RideTrack " + nameFormat.format(Date(ride.startedAtMillis))))
            .append("</name>\n")
        builder.append("    <trkseg>\n")
        for (point in points) {
            builder.append("      <trkpt lat=\"")
                .append(formatCoordinate(point.latitude))
                .append("\" lon=\"")
                .append(formatCoordinate(point.longitude))
                .append("\">\n")
            point.altitudeMeters?.let { altitude ->
                builder.append("        <ele>")
                    .append(formatElevation(altitude))
                    .append("</ele>\n")
            }
            builder.append("        <time>")
                .append(isoFormat.format(Date(point.timestampMillis)))
                .append("</time>\n")
            builder.append("      </trkpt>\n")
        }
        builder.append("    </trkseg>\n")
        builder.append("  </trk>\n")
        builder.append("</gpx>\n")
        return builder.toString()
    }

    /** Escapes XML special characters; used for the track name. */
    fun escape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun formatCoordinate(value: Double): String =
        String.format(Locale.US, "%.7f", value)

    private fun formatElevation(value: Double): String =
        String.format(Locale.US, "%.1f", value)
}
