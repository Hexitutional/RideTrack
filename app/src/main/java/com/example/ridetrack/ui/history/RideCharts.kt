package com.example.ridetrack.ui.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.ridetrack.R
import com.example.ridetrack.domain.history.RideSample
import com.example.ridetrack.domain.history.leanExtremes
import kotlin.math.max
import kotlin.math.roundToInt

/** Distinct colour for left-leaning segments; right lean uses the app's amber accent. */
private val LeftLeanColor = Color(0xFF64B5F6)

/**
 * Ride-wide charts for the detail screen: speed, lean angle, G-force and altitude, all
 * on a time axis spanning the entire ride. Metrics with too few samples are omitted;
 * older rides without attitude data get a short note instead of empty graphs.
 */
@Composable
fun RideChartsSection(
    samples: List<RideSample>,
    speedMaxKmh: Int? = null,
    modifier: Modifier = Modifier
) {
    if (samples.isEmpty()) return

    val speedPoints = remember(samples) {
        samples.mapNotNull { s -> s.speedKmh?.let { s.timeFraction to it } }
    }
    val leanPoints = remember(samples) {
        samples.mapNotNull { s -> s.leanAngleDegrees?.let { s.timeFraction to it } }
    }
    val gPoints = remember(samples) {
        samples.mapNotNull { s -> s.gForce?.let { s.timeFraction to it } }
    }
    val altitudePoints = remember(samples) {
        samples.mapNotNull { s -> s.altitudeMeters?.let { s.timeFraction to it.toFloat() } }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (speedPoints.size >= 2) {
            val maxSpeed = speedPoints.maxOf { it.second }
            // The plotted trace is downsampled, so use the ride-wide max for the summary
            // to keep it identical to the detail screen's "Max" figure.
            val summaryKmh = speedMaxKmh ?: maxSpeed.roundToInt()
            ChartCard(
                title = stringResource(R.string.chart_speed),
                summary = stringResource(R.string.chart_speed_summary, summaryKmh)
            ) {
                LineChart(
                    points = speedPoints,
                    yMin = 0f,
                    yMax = max(10f, maxOf(maxSpeed, summaryKmh.toFloat()) * 1.1f),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (leanPoints.size >= 2) {
            val extremes = remember(samples) { leanExtremes(samples) }
            ChartCard(
                title = stringResource(R.string.chart_lean),
                summary = stringResource(
                    R.string.chart_lean_summary,
                    extremes.maxLeftDegrees.roundToInt(),
                    extremes.maxRightDegrees.roundToInt()
                )
            ) {
                LeanChart(points = leanPoints)
            }
        }
        if (gPoints.size >= 2) {
            val maxG = gPoints.maxOf { it.second }
            ChartCard(
                title = stringResource(R.string.chart_g),
                summary = stringResource(R.string.chart_g_summary, maxG)
            ) {
                LineChart(
                    points = gPoints,
                    yMin = 0f,
                    yMax = max(2f, maxG * 1.1f),
                    color = MaterialTheme.colorScheme.primary,
                    referenceLine = 1f
                )
            }
        }
        if (altitudePoints.size >= 2) {
            val minAltitude = altitudePoints.minOf { it.second }
            val maxAltitude = altitudePoints.maxOf { it.second }
            val padding = max(1f, (maxAltitude - minAltitude) * 0.1f)
            ChartCard(
                title = stringResource(R.string.chart_altitude),
                summary = stringResource(R.string.chart_altitude_summary, maxAltitude.roundToInt())
            ) {
                LineChart(
                    points = altitudePoints,
                    yMin = minAltitude - padding,
                    yMax = maxAltitude + padding,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
        if (leanPoints.size < 2 && gPoints.size < 2) {
            Text(
                text = stringResource(R.string.chart_no_attitude_data),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ChartCard(
    title: String,
    summary: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun LineChart(
    points: List<Pair<Float, Float>>,
    yMin: Float,
    yMax: Float,
    color: Color,
    modifier: Modifier = Modifier,
    referenceLine: Float? = null
) {
    val guideColor = MaterialTheme.colorScheme.outline
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(96.dp)
    ) {
        if (referenceLine != null) {
            val y = valueToY(referenceLine, yMin, yMax)
            drawLine(guideColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }
        for (index in 1 until points.size) {
            val (fraction0, value0) = points[index - 1]
            val (fraction1, value1) = points[index]
            drawLine(
                color = color,
                start = Offset(fractionToX(fraction0), valueToY(value0, yMin, yMax)),
                end = Offset(fractionToX(fraction1), valueToY(value1, yMin, yMax)),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Lean angle over the ride: straight ahead is the centre line (0°), right lean draws
 * upward in amber up to 90°, left lean draws downward in blue down to 90°.
 */
@Composable
private fun LeanChart(
    points: List<Pair<Float, Float>>,
    modifier: Modifier = Modifier
) {
    val rightColor = MaterialTheme.colorScheme.primary
    val guideColor = MaterialTheme.colorScheme.outline
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(128.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val zeroY = valueToY(0f, -90f, 90f)
            drawLine(
                color = guideColor,
                start = Offset(0f, zeroY),
                end = Offset(size.width, zeroY),
                strokeWidth = 1.5.dp.toPx()
            )
            for (index in 1 until points.size) {
                val (fraction0, value0) = points[index - 1]
                val (fraction1, value1) = points[index]
                val color = if (value0 + value1 >= 0f) rightColor else LeftLeanColor
                drawLine(
                    color = color,
                    start = Offset(fractionToX(fraction0), valueToY(value0, -90f, 90f)),
                    end = Offset(fractionToX(fraction1), valueToY(value1, -90f, 90f)),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Text(
            text = stringResource(R.string.chart_lean_right_limit),
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            modifier = Modifier.align(Alignment.TopStart)
        )
        Text(
            text = stringResource(R.string.chart_lean_zero),
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            modifier = Modifier.align(Alignment.CenterStart)
        )
        Text(
            text = stringResource(R.string.chart_lean_left_limit),
            style = MaterialTheme.typography.labelSmall,
            color = LeftLeanColor,
            modifier = Modifier.align(Alignment.BottomStart)
        )
    }
}

private fun DrawScope.fractionToX(fraction: Float): Float =
    fraction.coerceIn(0f, 1f) * size.width

private fun DrawScope.valueToY(value: Float, yMin: Float, yMax: Float): Float {
    val range = (yMax - yMin).takeIf { it > 0f } ?: 1f
    val clamped = ((value - yMin) / range).coerceIn(0f, 1f)
    return size.height * (1f - clamped)
}
