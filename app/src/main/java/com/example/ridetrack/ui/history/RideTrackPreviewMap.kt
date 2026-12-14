package com.example.ridetrack.ui.history

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.ridetrack.domain.model.GeoPoint
import com.example.ridetrack.ui.components.AttributionTag
import com.example.ridetrack.ui.map.STYLE_URL_LIGHT
import com.example.ridetrack.ui.map.installRideLayers
import com.example.ridetrack.ui.util.findComponentActivity
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.geojson.Feature
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** Roughly 200 m; anything smaller is treated as a stationary ride for zooming. */
private const val MIN_BOUNDS_SPAN_DEGREES = 0.002
private const val STATIONARY_PREVIEW_ZOOM = 17.0

/**
 * Non-interactive-looking (still pannable) map preview of a recorded ride: amber track
 * line, marker on the last point, camera fitted to the whole route. Reuses the live
 * map's style and layer setup; no location listeners are registered.
 */
@Composable
fun RideTrackPreviewMap(
    points: List<GeoPoint>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context.findComponentActivity()
    val mapView = remember {
        MapView(context).apply { onCreate(null) }
    }

    DisposableEffect(activity, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose {
            activity?.lifecycle?.removeObserver(observer)
            mapView.onDestroy()
        }
    }

    var map by remember { mutableStateOf<MapLibreMap?>(null) }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { loadedMap ->
            map = loadedMap
            loadedMap.uiSettings.apply {
                isCompassEnabled = false
                isAttributionEnabled = false
                isZoomGesturesEnabled = true
            }
        }
    }

    LaunchedEffect(map, points) {
        val loadedMap = map ?: return@LaunchedEffect
        if (points.isEmpty()) return@LaunchedEffect
        loadedMap.setStyle(Style.Builder().fromUri(STYLE_URL_LIGHT)) { style ->
            val (markerSource, trailSource) = installRideLayers(style)
            if (points.size >= 2) {
                trailSource.setGeoJson(
                    Feature.fromGeometry(
                        LineString.fromLngLats(
                            points.map { Point.fromLngLat(it.longitude, it.latitude) }
                        )
                    )
                )
            }
            val last = points.last()
            markerSource.setGeoJson(
                Feature.fromGeometry(Point.fromLngLat(last.longitude, last.latitude))
            )
            if (points.size >= 2) {
                val boundsBuilder = LatLngBounds.Builder()
                points.forEach { boundsBuilder.include(LatLng(it.latitude, it.longitude)) }
                val bounds = boundsBuilder.build()
                val latSpan = bounds.latitudeNorth - bounds.latitudeSouth
                val lngSpan = bounds.longitudeEast - bounds.longitudeWest
                if (latSpan > MIN_BOUNDS_SPAN_DEGREES || lngSpan > MIN_BOUNDS_SPAN_DEGREES) {
                    loadedMap.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 64))
                } else {
                    // A near-stationary ride fits into a few metres; fitting bounds alone
                    // zooms so far that no tiles render. Show street level instead.
                    loadedMap.moveCamera(
                        CameraUpdateFactory.newLatLngZoom(
                            LatLng(last.latitude, last.longitude),
                            STATIONARY_PREVIEW_ZOOM
                        )
                    )
                }
            } else {
                loadedMap.moveCamera(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(last.latitude, last.longitude),
                        STATIONARY_PREVIEW_ZOOM
                    )
                )
            }
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.matchParentSize()
        )
        AttributionTag(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
        )
    }
}
