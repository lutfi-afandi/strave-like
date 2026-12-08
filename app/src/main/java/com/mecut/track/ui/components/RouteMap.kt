package com.mecut.track.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mecut.track.domain.TrackPoint
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.MultiLineString
import org.maplibre.geojson.Point

private const val STYLE_LIGHT = "https://tiles.openfreemap.org/styles/liberty"
private const val STYLE_DARK = "https://tiles.openfreemap.org/styles/dark"
private val DEFAULT_CENTER = LatLng(-6.1754, 106.8272) // Monas, Jakarta

/**
 * Vector map (MapLibre + free OpenFreeMap tiles) that draws the route.
 * [follow] keeps the camera on the latest point; otherwise it fits the whole route.
 */
@Composable
fun RouteMap(
    points: List<TrackPoint>,
    modifier: Modifier = Modifier,
    follow: Boolean = false,
    interactive: Boolean = true,
    /** Space (px) covered by overlays at the bottom, so the route is framed above them. */
    bottomInsetPx: Int = 0,
    topInsetPx: Int = 0,
) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView = remember { MapView(context).apply { onCreate(null) } }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }

    DisposableEffect(lifecycle) {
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
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStart()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onResume()
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onPause(); mapView.onStop(); mapView.onDestroy()
        }
    }

    LaunchedEffect(mapView, dark) {
        mapView.getMapAsync { m ->
            map = m
            m.uiSettings.apply {
                isCompassEnabled = false
                isLogoEnabled = false
                isAttributionEnabled = true
                setAllGesturesEnabled(interactive)
            }
            m.cameraPosition = CameraPosition.Builder().target(DEFAULT_CENTER).zoom(12.0).build()
            m.setStyle(Style.Builder().fromUri(if (dark) STYLE_DARK else STYLE_LIGHT)) { s ->
                s.addSource(GeoJsonSource(ROUTE_SOURCE))
                s.addSource(GeoJsonSource(HEAD_SOURCE))
                s.addLayer(
                    LineLayer("route-casing", ROUTE_SOURCE).withProperties(
                        PropertyFactory.lineColor(AndroidColor.WHITE),
                        PropertyFactory.lineWidth(9f),
                        PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                    )
                )
                s.addLayer(
                    LineLayer("route-line", ROUTE_SOURCE).withProperties(
                        PropertyFactory.lineColor(AndroidColor.parseColor("#059669")),
                        PropertyFactory.lineWidth(5f),
                        PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                    )
                )
                s.addLayer(
                    CircleLayer("route-head", HEAD_SOURCE).withProperties(
                        PropertyFactory.circleRadius(7f),
                        PropertyFactory.circleColor(AndroidColor.parseColor("#0E1A16")),
                        PropertyFactory.circleStrokeColor(AndroidColor.WHITE),
                        PropertyFactory.circleStrokeWidth(3f),
                    )
                )
                style = s
            }
        }
    }

    LaunchedEffect(style, points.size, follow, bottomInsetPx, topInsetPx) {
        val s = style ?: return@LaunchedEffect
        val m = map ?: return@LaunchedEffect
        if (follow) m.setPadding(0, topInsetPx, 0, bottomInsetPx)
        val lines = points.groupBy { it.segment }.values
            .filter { it.size >= 2 }
            .map { seg -> LineString.fromLngLats(seg.map { Point.fromLngLat(it.lon, it.lat) }) }
        (s.getSource(ROUTE_SOURCE) as? GeoJsonSource)
            ?.setGeoJson(Feature.fromGeometry(MultiLineString.fromLineStrings(lines)))
        val last = points.lastOrNull()
        (s.getSource(HEAD_SOURCE) as? GeoJsonSource)?.setGeoJson(
            if (last == null) FeatureCollection.fromFeatures(emptyList())
            else FeatureCollection.fromFeature(Feature.fromGeometry(Point.fromLngLat(last.lon, last.lat)))
        )
        when {
            last == null -> Unit
            follow -> m.easeCamera(CameraUpdateFactory.newLatLngZoom(LatLng(last.lat, last.lon), 16.0), 600)
            points.size >= 2 -> {
                val bounds = LatLngBounds.Builder().includes(points.map { LatLng(it.lat, it.lon) }).build()
                // Explicit per-side padding: map-level padding is not applied to bounds fitting.
                m.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 80, 80 + topInsetPx, 80, 80 + bottomInsetPx))
            }
            else -> m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(last.lat, last.lon), 16.0))
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

private const val ROUTE_SOURCE = "route"
private const val HEAD_SOURCE = "head"
