package com.example.ridetrack.ui.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.ridetrack.domain.geo.destinationPoint
import com.example.ridetrack.domain.model.GeoPoint
import com.example.ridetrack.domain.model.LocationFix
import com.example.ridetrack.ui.util.findComponentActivity
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** Keyless, OSM-based styles: bright for daylight planning, dark while recording at night. */
internal const val STYLE_URL_LIGHT = "https://tiles.openfreemap.org/styles/liberty"
internal const val STYLE_URL_DARK = "https://tiles.openfreemap.org/styles/dark"
private const val SOURCE_ID = "rider-location"
private const val LAYER_ID = "rider-location-layer"
private const val TRAIL_SOURCE_ID = "ride-trail"
private const val TRAIL_LAYER_ID = "ride-trail-layer"
private const val RIDER_ZOOM = 15.0

/** Zoom while recording: street level, showing mostly the road ahead. */
private const val RIDING_ZOOM = 17.0

/** How far ahead of the rider the camera aims while recording, in metres. */
private const val LOOK_AHEAD_METERS = 70.0

/**
 * Below this speed GPS bearing is too noisy to rotate the map: a stationary rider's
 * compass would spin on every fix.
 */
private const val MIN_HEADING_SPEED_KMH = 5

/**
 * Commands the screen can send to the map without holding SDK types in its state.
 *
 * Every call is a no-op until the map and its style have finished loading.
 */
@Stable
class RideTrackMapHandle {
    internal var map: MapLibreMap? = null

    fun zoomIn() {
        map?.animateCamera(CameraUpdateFactory.zoomIn())
    }

    fun zoomOut() {
        map?.animateCamera(CameraUpdateFactory.zoomOut())
    }

    fun animateTo(fix: LocationFix) {
        map?.animateCamera(CameraUpdateFactory.newLatLng(LatLng(fix.latitude, fix.longitude)))
    }
}

/**
 * The stock OpenFreeMap dark style draws near-black roads (#181818) on a near-black
 * background (rgb(12,12,12)) with dim grey labels, which is unreadable on a bike mount.
 * Lift the road classes and label colours for the riding view while keeping the dark,
 * glare-free palette. Layer ids come from the OpenFreeMap dark style; missing ids are
 * skipped, so a future style change degrades to the stock look instead of crashing.
 */
private val DARK_ROAD_COLORS = mapOf(
    "highway_motorway_inner" to "#B8BEC7",
    "highway_motorway_casing" to "#3F454D",
    "highway_motorway_subtle" to "#70767F",
    "highway_major_inner" to "#9AA1AB",
    "highway_major_casing" to "#3F454D",
    "highway_major_subtle" to "#565C66",
    "highway_minor" to "#676E79",
    "highway_path" to "#4A5058",
    "road_pier" to "#3A3F45"
)

private fun enhanceDarkStyle(style: Style) {
    for ((layerId, color) in DARK_ROAD_COLORS) {
        (style.getLayer(layerId) as? LineLayer)?.withProperties(lineColor(color))
    }
    style.layers.filterIsInstance<SymbolLayer>().forEach { symbol ->
        symbol.withProperties(
            textColor("#E6E8EB"),
            textHaloColor("#000000"),
            textHaloWidth(1.5f)
        )
    }
}

/**
 * Adds the trail and rider layers to a freshly loaded style and returns their sources.
 *
 * Needed separately because `setStyle` discards every source and layer, so the layers must
 * be re-installed on each style change.
 */
internal fun installRideLayers(style: Style): Pair<GeoJsonSource, GeoJsonSource> {
    // Trail first so the rider dot is drawn on top of it.
    val trailSource = GeoJsonSource(TRAIL_SOURCE_ID)
    style.addSource(trailSource)
    style.addLayer(
        LineLayer(TRAIL_LAYER_ID, TRAIL_SOURCE_ID).withProperties(
            lineColor("#FFB300"),
            lineWidth(5f),
            lineCap(Property.LINE_CAP_ROUND),
            lineJoin(Property.LINE_JOIN_ROUND)
        )
    )

    val markerSource = GeoJsonSource(SOURCE_ID)
    style.addSource(markerSource)
    style.addLayer(
        CircleLayer(LAYER_ID, SOURCE_ID).withProperties(
            circleRadius(8f),
            circleColor("#FFB300"),
            circleStrokeWidth(3f),
            circleStrokeColor("#0D0F12")
        )
    )
    return markerSource to trailSource
}

/**
 * Hosts the MapLibre [MapView] inside Compose.
 *
 * Lifecycle forwarding is mandatory for MapLibre: the renderer pauses with the activity
 * and leaks native resources if `onDestroy` is skipped, which is why it is tied to both
 * the lifecycle observer and composition disposal.
 */
@Composable
fun RideTrackMapView(
    fix: LocationFix?,
    following: Boolean,
    headingUp: Boolean,
    darkMap: Boolean,
    trail: List<GeoPoint>,
    handle: RideTrackMapHandle,
    onCameraGesture: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context.findComponentActivity()
    val currentOnCameraGesture by rememberUpdatedState(onCameraGesture)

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
            handle.map = null
            mapView.onDestroy()
        }
    }

    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var markerSource by remember { mutableStateOf<GeoJsonSource?>(null) }
    var trailSource by remember { mutableStateOf<GeoJsonSource?>(null) }
    var appliedStyleUrl by remember { mutableStateOf<String?>(null) }
    var centeredOnce by remember { mutableStateOf(false) }
    var lastHeading by remember { mutableStateOf(0.0) }
    var headingKnown by remember { mutableStateOf(false) }
    var wasHeadingUp by remember { mutableStateOf(false) }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { loadedMap ->
            map = loadedMap
            handle.map = loadedMap
            loadedMap.uiSettings.apply {
                isCompassEnabled = true
                isZoomGesturesEnabled = true
                // Attribution is drawn as an always-visible tag instead.
                isAttributionEnabled = false
            }
            loadedMap.addOnCameraMoveStartedListener { reason ->
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                    currentOnCameraGesture()
                }
            }
        }
    }

    // Dark style while recording (glare-free at night), bright style otherwise. The map's
    // camera position survives setStyle, so the view does not jump.
    LaunchedEffect(map, darkMap) {
        val loadedMap = map ?: return@LaunchedEffect
        val targetStyleUrl = if (darkMap) STYLE_URL_DARK else STYLE_URL_LIGHT
        if (appliedStyleUrl == targetStyleUrl) return@LaunchedEffect
        appliedStyleUrl = targetStyleUrl
        markerSource = null
        trailSource = null
        loadedMap.setStyle(Style.Builder().fromUri(targetStyleUrl)) { style ->
            if (targetStyleUrl == STYLE_URL_DARK) {
                enhanceDarkStyle(style)
            }
            val (marker, trail) = installRideLayers(style)
            markerSource = marker
            trailSource = trail
        }
    }

    LaunchedEffect(fix, markerSource) {
        val source = markerSource ?: return@LaunchedEffect
        val current = fix ?: return@LaunchedEffect
        source.setGeoJson(
            Feature.fromGeometry(Point.fromLngLat(current.longitude, current.latitude))
        )
    }

    LaunchedEffect(trail, trailSource) {
        val source = trailSource ?: return@LaunchedEffect
        val features = if (trail.size >= 2) {
            val points = trail.map { Point.fromLngLat(it.longitude, it.latitude) }
            listOf(Feature.fromGeometry(LineString.fromLngLats(points)))
        } else {
            emptyList()
        }
        source.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    LaunchedEffect(fix, following, headingUp, map) {
        val loadedMap = map ?: return@LaunchedEffect
        val current = fix ?: return@LaunchedEffect

        val speedKmh = current.speedKmh
        val detectedHeading = current.bearingDegrees
            ?.takeIf { speedKmh != null && speedKmh >= MIN_HEADING_SPEED_KMH }
        if (headingUp && detectedHeading != null) {
            lastHeading = detectedHeading.toDouble()
            headingKnown = true
        }

        // While recording the map is a "road ahead" view: zoomed to street level,
        // heading-up, and aimed ahead of the rider so the road in front fills the screen
        // and the rider sits lower down. No turn instructions are involved.
        val bearing = if (headingUp) lastHeading else 0.0
        val riderPoint = LatLng(current.latitude, current.longitude)
        val cameraTarget = if (headingUp && headingKnown) {
            val ahead = destinationPoint(
                latitude = current.latitude,
                longitude = current.longitude,
                bearingDegrees = lastHeading,
                distanceMeters = LOOK_AHEAD_METERS
            )
            LatLng(ahead.latitude, ahead.longitude)
        } else {
            riderPoint
        }

        if (!centeredOnce) {
            // First fix jumps straight to the right view; animating from the world view
            // would fly across the globe.
            loadedMap.moveCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(cameraTarget)
                        .zoom(if (headingUp) RIDING_ZOOM else RIDER_ZOOM)
                        .bearing(bearing)
                        .build()
                )
            )
            centeredOnce = true
            wasHeadingUp = headingUp
            return@LaunchedEffect
        }
        if (!following) return@LaunchedEffect

        val zoom = when {
            headingUp -> RIDING_ZOOM
            wasHeadingUp -> RIDER_ZOOM
            else -> loadedMap.cameraPosition.zoom
        }
        wasHeadingUp = headingUp
        loadedMap.animateCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder()
                    .target(cameraTarget)
                    .zoom(zoom)
                    .bearing(bearing)
                    .build()
            )
        )
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier
    )
}
