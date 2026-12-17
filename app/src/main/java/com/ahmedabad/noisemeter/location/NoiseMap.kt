package com.ahmedabad.noisemeter.location

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ahmedabad.noisemeter.R
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

/** Free OpenStreetMap vector map; needs no account or key. */
private const val STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"

private const val TRACK = "track"
private const val POSITION = "position"
private const val LEQ = "leq"
private const val STREET_ZOOM = 16.0
private val INDIA = CameraPosition.Builder().target(LatLng(22.5, 79.0)).zoom(3.5).build()

/** Colour steps for measured points. These are general noise ranges, not CPCB limits. */
private enum class LevelColor(val fromDb: Int, val argb: Int, val label: String) {
    LOW(0, 0xFF2E7D32.toInt(), "< 55"),
    MEDIUM(55, 0xFFF9A825.toInt(), "55-65"),
    HIGH(65, 0xFFEF6C00.toInt(), "65-75"),
    VERY_HIGH(75, 0xFFC62828.toInt(), "> 75 dB"),
}

/** Shows the phone's position and the measured points, following the phone until the user drags. */
@Composable
fun NoiseMap(location: LocationState, track: List<TrackPoint>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply { onCreate(null) }
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var failed by remember { mutableStateOf(false) }
    var following by remember { mutableStateOf(true) }
    var zoomedIn by remember { mutableStateOf(false) }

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

    LaunchedEffect(mapView) {
        mapView.addOnDidFailLoadingMapListener { failed = true }
        mapView.getMapAsync { ready ->
            ready.cameraPosition = INDIA
            ready.uiSettings.isAttributionEnabled = false // the credits are always visible below
            ready.addOnCameraMoveStartedListener { reason ->
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) following = false
            }
            ready.setStyle(Style.Builder().fromUri(STYLE_URL)) { loaded ->
                loaded.addNoiseLayers()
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
                    Feature.fromGeometry(point.fix.toPoint()).apply { addNumberProperty(LEQ, point.leqDb) }
                },
            ),
        )
    }

    LaunchedEffect(style, location.fix) {
        val features = listOfNotNull(location.fix?.let { Feature.fromGeometry(it.toPoint()) })
        style?.getSourceAs<GeoJsonSource>(POSITION)?.setGeoJson(FeatureCollection.fromFeatures(features))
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
        if (failed) {
            Text(
                stringResource(R.string.map_failed),
                Modifier.align(Alignment.Center).overlay(),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (!following) {
            FilledTonalButton({ following = true }, Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                Text(stringResource(R.string.map_recentre))
            }
        }
        Column(Modifier.align(Alignment.BottomEnd).padding(4.dp), horizontalAlignment = Alignment.End) {
            if (track.isNotEmpty()) Legend()
            Text(
                stringResource(R.string.map_attribution),
                Modifier.overlay(),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun Legend() {
    Row(
        Modifier.overlay(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (level in LevelColor.entries) {
            Box(Modifier.size(10.dp).background(Color(level.argb), CircleShape))
            Text(level.label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun Modifier.overlay() =
    background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)).padding(horizontal = 6.dp, vertical = 2.dp)

private fun GeoFix.toPoint(): Point = Point.fromLngLat(longitude, latitude)

private fun Style.addNoiseLayers() {
    addSource(GeoJsonSource(TRACK))
    addSource(GeoJsonSource(POSITION))
    val stops = LevelColor.entries.drop(1).map { Expression.stop(it.fromDb, Expression.color(it.argb)) }
    addLayer(
        CircleLayer(TRACK, TRACK).withProperties(
            circleRadius(6f),
            circleColor(
                Expression.step(Expression.get(LEQ), Expression.color(LevelColor.LOW.argb), *stops.toTypedArray()),
            ),
            circleStrokeColor(AndroidColor.WHITE),
            circleStrokeWidth(1f),
        ),
    )
    addLayer(
        CircleLayer(POSITION, POSITION).withProperties(
            circleRadius(8f),
            circleColor(0xFF1565C0.toInt()),
            circleStrokeColor(AndroidColor.WHITE),
            circleStrokeWidth(3f),
        ),
    )
}
