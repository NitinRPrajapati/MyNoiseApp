package com.ahmedabad.noisemeter.location

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ahmedabad.noisemeter.R
import com.ahmedabad.noisemeter.ui.LevelClass
import com.ahmedabad.noisemeter.ui.formatDb
import com.ahmedabad.noisemeter.ui.theme.appColors
import kotlin.math.cos
import kotlin.math.sin
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.textIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textHaloColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloWidth
import org.maplibre.android.style.layers.PropertyFactory.textRadialOffset
import org.maplibre.android.style.layers.PropertyFactory.textVariableAnchor
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

/** Free OpenStreetMap vector map; needs no account or key. */
private const val STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"

private const val TRACK = "track"
private const val POSITION = "position"
private const val ACCURACY = "accuracy"
private const val MARKERS = "markers"
private const val LEQ = "leq"
private const val LABEL = "label"
private const val STREET_ZOOM = 16.0

/**
 * The closest a map framing several points zooms in. Points a few metres apart (one GPS fix wandering)
 * would otherwise be framed past the zoom the map has detail for, leaving a blank background.
 */
private const val MAX_FRAME_ZOOM = 18.0
private const val METRES_PER_DEGREE = 111_320.0
private val INDIA = CameraPosition.Builder().target(LatLng(22.5, 79.0)).zoom(3.5).build()

/** Shows the phone's position, its GPS accuracy and the measured points, following the phone until the user drags. */
@Composable
fun NoiseMap(location: LocationState, track: List<TrackPoint>, modifier: Modifier = Modifier) {
    if (LocalInspectionMode.current) return MapPlaceholder(modifier, showLegend = track.isNotEmpty())
    val mapView = rememberLifecycleMapView()
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var failed by remember { mutableStateOf(false) }
    var following by remember { mutableStateOf(true) }
    var zoomedIn by remember { mutableStateOf(false) }
    val positionColor = appColors.primary.toArgb()

    LaunchedEffect(mapView) {
        mapView.addOnDidFailLoadingMapListener { failed = true }
        mapView.getMapAsync { ready ->
            ready.cameraPosition = INDIA
            ready.uiSettings.isAttributionEnabled = false // the credits are always visible below
            ready.addOnCameraMoveStartedListener { reason ->
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) following = false
            }
            ready.setStyle(Style.Builder().fromUri(STYLE_URL)) { loaded ->
                loaded.addTrackLayers(positionColor)
                failed = false
                style = loaded
            }
            map = ready
        }
    }

    LaunchedEffect(style, track) {
        style?.getSourceAs<GeoJsonSource>(TRACK)?.setGeoJson(
            FeatureCollection.fromFeatures(
                track.map { point ->
                    Feature.fromGeometry(point.fix.toPoint()).apply { addNumberProperty(LEQ, roundTenth(point.leqDb)) }
                },
            ),
        )
    }

    LaunchedEffect(style, location.fix) {
        val fix = location.fix
        style?.getSourceAs<GeoJsonSource>(POSITION)?.setGeoJson(
            FeatureCollection.fromFeatures(listOfNotNull(fix?.let { Feature.fromGeometry(it.toPoint()) })),
        )
        style?.getSourceAs<GeoJsonSource>(ACCURACY)?.setGeoJson(
            FeatureCollection.fromFeatures(
                listOfNotNull(fix?.accuracyM?.let { Feature.fromGeometry(circle(fix.latitude, fix.longitude, it.toDouble())) }),
            ),
        )
    }

    LaunchedEffect(map, location.fix, location.lastKnown, following) {
        val target = location.fix ?: location.lastKnown.takeIf { !zoomedIn } ?: return@LaunchedEffect
        val currentMap = map ?: return@LaunchedEffect
        if (!following) return@LaunchedEffect
        val centre = LatLng(target.latitude, target.longitude)
        if (zoomedIn) {
            currentMap.animateCamera(CameraUpdateFactory.newLatLng(centre))
        } else {
            currentMap.moveCamera(CameraUpdateFactory.newLatLngZoom(centre, STREET_ZOOM))
            zoomedIn = true
        }
    }

    Box(modifier) {
        AndroidView({ mapView }, Modifier.fillMaxSize())
        if (failed) MapFailed(Modifier.align(Alignment.Center))
        if (!following) {
            FilledTonalButton({ following = true }, Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                Text(stringResource(R.string.map_recentre))
            }
        }
        MapFooter(Modifier.align(Alignment.BottomEnd), showLegend = track.isNotEmpty())
    }
}

/** A point of a finished measurement's walk, coloured by its LAeq. */
data class MapPoint(val latitude: Double, val longitude: Double, val leqDb: Double)

/**
 * A finished measurement: its points coloured by level and framed so that all are in view, without
 * the phone's live position. With [interactive] false the map ignores touch, so that a page holding
 * it still scrolls.
 */
@Composable
fun TrackMap(points: List<MapPoint>, modifier: Modifier = Modifier, interactive: Boolean = true) {
    if (LocalInspectionMode.current) return MapPlaceholder(modifier, showLegend = points.isNotEmpty())
    val framePadding = rememberFramePadding()
    val mapView = rememberLifecycleMapView()
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var failed by remember { mutableStateOf(false) }
    val positionColor = appColors.primary.toArgb()

    LaunchedEffect(mapView) {
        mapView.addOnDidFailLoadingMapListener { failed = true }
        mapView.getMapAsync { ready ->
            ready.cameraPosition = INDIA
            ready.uiSettings.isAttributionEnabled = false
            ready.uiSettings.setAllGesturesEnabled(interactive)
            ready.setStyle(Style.Builder().fromUri(STYLE_URL)) { loaded ->
                loaded.addTrackLayers(positionColor)
                failed = false
                style = loaded
            }
            map = ready
        }
    }

    LaunchedEffect(style, points) {
        style?.getSourceAs<GeoJsonSource>(TRACK)?.setGeoJson(
            FeatureCollection.fromFeatures(
                points.map { point ->
                    Feature.fromGeometry(Point.fromLngLat(point.longitude, point.latitude)).apply {
                        addNumberProperty(LEQ, roundTenth(point.leqDb))
                    }
                },
            ),
        )
        map?.frame(points.map { LatLng(it.latitude, it.longitude) }, framePadding)
    }

    Box(modifier) {
        AndroidView({ mapView }, Modifier.fillMaxSize())
        if (failed) MapFailed(Modifier.align(Alignment.Center))
        if (points.isEmpty()) {
            Text(
                stringResource(R.string.map_no_points),
                Modifier.align(Alignment.Center).overlay().padding(8.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        MapFooter(Modifier.align(Alignment.BottomEnd), showLegend = points.isNotEmpty())
    }
}

/**
 * Margins, in pixels, kept clear around framed points: left, top, right, bottom. The bottom one is
 * larger so that no point hides under the legend and the map credit.
 */
@Composable
private fun rememberFramePadding(): IntArray {
    val density = LocalDensity.current
    return remember(density) {
        with(density) { intArrayOf(32.dp.roundToPx(), 32.dp.roundToPx(), 32.dp.roundToPx(), 96.dp.roundToPx()) }
    }
}

/** Moves the camera so that every point is in view, no closer than [MAX_FRAME_ZOOM]. */
private fun MapLibreMap.frame(points: List<LatLng>, padding: IntArray) {
    val distinct = points.distinct()
    when (distinct.size) {
        0 -> Unit
        1 -> moveCamera(CameraUpdateFactory.newLatLngZoom(distinct[0], STREET_ZOOM))
        else -> {
            val bounds = LatLngBounds.Builder().includes(distinct).build()
            val fitted = getCameraForLatLngBounds(bounds, padding)
            val camera = if (fitted == null) {
                CameraPosition.Builder().target(bounds.center).zoom(STREET_ZOOM).build()
            } else {
                CameraPosition.Builder(fitted).zoom(minOf(fitted.zoom, MAX_FRAME_ZOOM)).build()
            }
            moveCamera(CameraUpdateFactory.newCameraPosition(camera))
        }
    }
}

/** A saved measurement on the map: a coloured point labelled with its LAeq. */
data class MeasurementMarker(val latitude: Double, val longitude: Double, val laeqDb: Double)

/** All saved measurements, framed so that every point is in view. */
@Composable
fun MeasurementsMap(markers: List<MeasurementMarker>, modifier: Modifier = Modifier) {
    if (LocalInspectionMode.current) return MapPlaceholder(modifier, showLegend = markers.isNotEmpty())
    val framePadding = rememberFramePadding()
    val mapView = rememberLifecycleMapView()
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var failed by remember { mutableStateOf(false) }
    val labelColor = appColors.text.toArgb()
    val haloColor = appColors.surface.toArgb()

    LaunchedEffect(mapView) {
        mapView.addOnDidFailLoadingMapListener { failed = true }
        mapView.getMapAsync { ready ->
            ready.cameraPosition = INDIA
            ready.uiSettings.isAttributionEnabled = false
            ready.setStyle(Style.Builder().fromUri(STYLE_URL)) { loaded ->
                loaded.addMarkerLayers(labelColor, haloColor)
                failed = false
                style = loaded
            }
            map = ready
        }
    }

    LaunchedEffect(style, markers) {
        style?.getSourceAs<GeoJsonSource>(MARKERS)?.setGeoJson(
            FeatureCollection.fromFeatures(
                markers.map { marker ->
                    Feature.fromGeometry(Point.fromLngLat(marker.longitude, marker.latitude)).apply {
                        addNumberProperty(LEQ, roundTenth(marker.laeqDb))
                        addStringProperty(LABEL, formatDb(marker.laeqDb))
                    }
                },
            ),
        )
        map?.frame(markers.map { LatLng(it.latitude, it.longitude) }, framePadding)
    }

    Box(modifier) {
        AndroidView({ mapView }, Modifier.fillMaxSize())
        if (failed) MapFailed(Modifier.align(Alignment.Center))
        MapFooter(Modifier.align(Alignment.BottomEnd), showLegend = markers.isNotEmpty())
    }
}

/** A MapView that follows the screen's lifecycle and is destroyed with the composable. */
@Composable
private fun rememberLifecycleMapView(): MapView {
    val context = LocalContext.current
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply { onCreate(null) }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
            mapView.onDestroy()
        }
    }
    return mapView
}

/** Stands in for the map in previews, which cannot show a MapView. */
@Composable
private fun MapPlaceholder(modifier: Modifier, showLegend: Boolean) {
    Box(modifier.background(appColors.primaryTint)) {
        MapFooter(Modifier.align(Alignment.BottomEnd), showLegend)
    }
}

@Composable
private fun MapFailed(modifier: Modifier) {
    Text(stringResource(R.string.map_failed), modifier.overlay(), style = MaterialTheme.typography.bodyMedium)
}

/** Legend and credits. The credit is a licence requirement and must always be visible. */
@Composable
private fun MapFooter(modifier: Modifier, showLegend: Boolean) {
    Column(modifier.padding(4.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (showLegend) LevelLegend()
        Text(stringResource(R.string.map_attribution), Modifier.overlay(), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun LevelLegend() {
    FlowRow(
        Modifier.overlay(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (level in LevelClass.entries) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(Modifier.size(10.dp).background(level.color, CircleShape))
                Text(stringResource(level.range), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun Modifier.overlay() =
    background(appColors.surface.copy(alpha = 0.9f)).padding(horizontal = 6.dp, vertical = 2.dp)

private fun GeoFix.toPoint(): Point = Point.fromLngLat(longitude, latitude)

private fun roundTenth(value: Double) = Math.round(value * 10) / 10.0

/** The level-class colour of the number in [property], which must already be rounded to 0.1 dB. */
private fun levelColor(property: String): Expression {
    val stops = LevelClass.entries.drop(1).map { Expression.stop(it.fromDb, Expression.color(it.color.toArgb())) }
    return Expression.step(Expression.get(property), Expression.color(LevelClass.QUIET.color.toArgb()), *stops.toTypedArray())
}

/** A circle of [radiusM] metres around a point, as a polygon; accurate enough at GPS accuracy scales. */
private fun circle(latitude: Double, longitude: Double, radiusM: Double, steps: Int = 48): Polygon {
    val dLat = radiusM / METRES_PER_DEGREE
    val dLng = radiusM / (METRES_PER_DEGREE * cos(Math.toRadians(latitude)).coerceAtLeast(0.01))
    val ring = (0..steps).map { i ->
        val angle = 2 * Math.PI * i / steps
        Point.fromLngLat(longitude + dLng * cos(angle), latitude + dLat * sin(angle))
    }
    return Polygon.fromLngLats(listOf(ring))
}

private fun Style.addTrackLayers(positionColor: Int) {
    addSource(GeoJsonSource(ACCURACY))
    addSource(GeoJsonSource(TRACK))
    addSource(GeoJsonSource(POSITION))
    addLayer(FillLayer(ACCURACY, ACCURACY).withProperties(fillColor(positionColor), fillOpacity(0.15f)))
    addLayer(LineLayer(ACCURACY + "_edge", ACCURACY).withProperties(lineColor(positionColor), lineWidth(1f)))
    // The white outline is a layer of its own below all the colours. As a stroke on each point it would
    // cover the colour of the point before, because at walking speed points are only about 1 m apart.
    addLayer(
        CircleLayer(TRACK + "_outline", TRACK).withProperties(circleRadius(7f), circleColor(AndroidColor.WHITE)),
    )
    addLayer(CircleLayer(TRACK, TRACK).withProperties(circleRadius(6f), circleColor(levelColor(LEQ))))
    addLayer(
        CircleLayer(POSITION, POSITION).withProperties(
            circleRadius(8f),
            circleColor(positionColor),
            circleStrokeColor(AndroidColor.WHITE),
            circleStrokeWidth(3f),
        ),
    )
}

private fun Style.addMarkerLayers(labelColor: Int, haloColor: Int) {
    addSource(GeoJsonSource(MARKERS))
    addLayer(
        CircleLayer(MARKERS, MARKERS).withProperties(
            circleRadius(9f),
            circleColor(levelColor(LEQ)),
            circleStrokeColor(AndroidColor.WHITE),
            circleStrokeWidth(2f),
        ),
    )
    addLayer(
        SymbolLayer(MARKERS + "_label", MARKERS).withProperties(
            textField(Expression.get(LABEL)),
            textFont(arrayOf("Noto Sans Regular")), // a font the map style provides
            textSize(13f),
            // Each label tries these sides of its point in turn; one that collides with another
            // label everywhere is hidden until the map is zoomed in. The points always show.
            textVariableAnchor(arrayOf("top", "bottom", "left", "right")),
            textRadialOffset(0.9f),
            textColor(labelColor),
            textHaloColor(haloColor),
            textHaloWidth(1.5f),
            textAllowOverlap(false),
            textIgnorePlacement(false),
        ),
    )
}
