package com.redline.os.feature.navigation

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import android.view.animation.DecelerateInterpolator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.redline.os.BuildConfig
import com.redline.os.core.database.HazardPinEntity
import com.redline.os.core.database.ParkingPinEntity
import com.redline.os.core.model.BrandAccent
import com.redline.os.core.model.MapOrientationMode
import com.redline.os.core.model.MapStyleOption
import com.redline.os.core.model.RiderMarkerStyle
import org.maplibre.android.MapLibre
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
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileSet
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow

/**
 * Smooth hardware-accelerated MapLibre Native Compose wrapper:
 * - Auto-recenters smoothly to real current GPS location by default on startup / first fix.
 * - 60fps interpolated rider marker (position + shortest-arc bearing) with cached Bitmap & pulse halo.
 * - Continuous easeCamera follow with gesture yielding (manual pan pauses auto-follow until Recenter).
 * - In-place GeoJSON updates for split route (zero flicker while riding).
 * - Optional TomTom Live Traffic Flow raster layer & Room-persisted Hazard/Parking pins.
 */
@Composable
fun MapLibreMapView(
    modifier: Modifier = Modifier,
    styleOption: MapStyleOption,
    brandAccent: BrandAccent,
    orientationMode: MapOrientationMode,
    riderMarkerStyle: RiderMarkerStyle = RiderMarkerStyle.DELTA,
    trafficOverlayEnabled: Boolean = false,
    riderLocation: GeoPoint,
    gpsLocked: Boolean = false,
    riderBearingDeg: Float = 0f,
    riderSpeedKmh: Float = 0f,
    activeRoute: RouteResult?,
    routeProgressIndex: Int = 0,
    hazardPins: List<HazardPinEntity> = emptyList(),
    parkingPin: ParkingPinEntity? = null,
    recenterNonce: Int
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    remember(context) {
        MapLibre.getInstance(context)
        true
    }

    val mapView = remember { MapView(context) }
    var mapInstance by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }
    var loadedStyleOption by remember { mutableStateOf<MapStyleOption?>(null) }

    // Camera follow state: starts ON so the map tracks live location by default
    var followUser by remember { mutableStateOf(true) }
    var hasInitialGpsCenter by remember { mutableStateOf(false) }

    // Interpolated marker state (prevents snapping jumps every 1s GPS tick)
    var renderedLat by remember { mutableDoubleStateOf(riderLocation.lat) }
    var renderedLng by remember { mutableDoubleStateOf(riderLocation.lng) }
    var renderedBearing by remember { mutableFloatStateOf(riderBearingDeg) }
    var markerAnimator by remember { mutableStateOf<ValueAnimator?>(null) }
    var lastMarkerStyle by remember { mutableStateOf<Pair<RiderMarkerStyle, BrandAccent>?>(null) }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            markerAnimator?.cancel()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Load base map style only when map becomes ready or style option changes
    LaunchedEffect(mapInstance, styleOption) {
        val map = mapInstance ?: return@LaunchedEffect
        if (loadedStyleOption == styleOption && loadedStyle != null) return@LaunchedEffect
        map.setStyle(Style.Builder().fromJson(buildStyleJson(styleOption))) { style ->
            loadedStyle = style
            loadedStyleOption = styleOption
            lastMarkerStyle = null
            applyTrafficLayer(style, trafficOverlayEnabled)
            applyRouteOverlay(map, style, activeRoute, routeProgressIndex, brandAccent, fitCamera = false)
            applyPinsOverlay(style, hazardPins, parkingPin)
            ensureRiderMarkerLayers(style, renderedLat, renderedLng, renderedBearing, riderMarkerStyle, brandAccent)
            lastMarkerStyle = riderMarkerStyle to brandAccent
        }
    }

    // Update TomTom Live Traffic overlay
    LaunchedEffect(loadedStyle, trafficOverlayEnabled) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        applyTrafficLayer(style, trafficOverlayEnabled)
    }

    // Update active route overlay + fit bounds when a new route is loaded or accent changes
    LaunchedEffect(mapInstance, loadedStyle, activeRoute, brandAccent) {
        val map = mapInstance ?: return@LaunchedEffect
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        val shouldFit = activeRoute != null
        if (shouldFit) followUser = false
        applyRouteOverlay(map, style, activeRoute, routeProgressIndex, brandAccent, fitCamera = shouldFit)
    }

    // Update split route index in-place silently (zero flicker while riding)
    LaunchedEffect(loadedStyle, routeProgressIndex) {
        val map = mapInstance ?: return@LaunchedEffect
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded || activeRoute == null) return@LaunchedEffect
        applyRouteOverlay(map, style, activeRoute, routeProgressIndex, brandAccent, fitCamera = false)
    }

    // Update offline Hazard & Parking pins
    LaunchedEffect(loadedStyle, hazardPins, parkingPin) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        applyPinsOverlay(style, hazardPins, parkingPin)
    }

    // Rebuild rider marker bitmap ONLY when style or brand accent changes
    LaunchedEffect(loadedStyle, riderMarkerStyle, brandAccent) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        val key = riderMarkerStyle to brandAccent
        if (lastMarkerStyle != key) {
            ensureRiderMarkerLayers(style, renderedLat, renderedLng, renderedBearing, riderMarkerStyle, brandAccent)
            lastMarkerStyle = key
        }
    }

    // Smoothly interpolate rider marker position + shortest-arc bearing (zero teleporting)
    LaunchedEffect(loadedStyle, riderLocation, riderBearingDeg) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        val startLat = renderedLat
        val startLng = renderedLng
        val startBrg = renderedBearing
        val targetLat = riderLocation.lat
        val targetLng = riderLocation.lng
        val brgDelta = shortestAngleDelta(startBrg, riderBearingDeg)

        val distSq = (targetLat - startLat).pow(2) + (targetLng - startLng).pow(2)
        if (distSq < 1e-12 && abs(brgDelta) < 0.2f) return@LaunchedEffect

        markerAnimator?.cancel()
        if (!hasInitialGpsCenter || distSq > 0.01) {
            // Instant snap on very first GPS lock / huge jump so marker doesn't fly across countries
            renderedLat = targetLat
            renderedLng = targetLng
            renderedBearing = riderBearingDeg
            updateRiderMarkerPosition(style, targetLat, targetLng, riderBearingDeg)
            return@LaunchedEffect
        }

        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 680L
            interpolator = DecelerateInterpolator(1.35f)
            addUpdateListener { va ->
                val f = va.animatedValue as Float
                val curLat = startLat + (targetLat - startLat) * f
                val curLng = startLng + (targetLng - startLng) * f
                val curBrg = (startBrg + brgDelta * f + 360f) % 360f
                renderedLat = curLat
                renderedLng = curLng
                renderedBearing = curBrg
                if (style.isFullyLoaded) {
                    updateRiderMarkerPosition(style, curLat, curLng, curBrg)
                }
            }
            start()
        }
        markerAnimator = animator
    }

    // AUTO-RECENTER by default on first real GPS fix (even while stationary!)
    LaunchedEffect(mapInstance, gpsLocked, riderLocation) {
        val map = mapInstance ?: return@LaunchedEffect
        if (!gpsLocked || hasInitialGpsCenter) return@LaunchedEffect
        hasInitialGpsCenter = true
        followUser = true
        val cam = CameraPosition.Builder()
            .target(LatLng(riderLocation.lat, riderLocation.lng))
            .zoom(15.0)
            .bearing(if (orientationMode == MapOrientationMode.NORTH) 0.0 else riderBearingDeg.toDouble())
            .tilt(0.0)
            .build()
        map.animateCamera(CameraUpdateFactory.newCameraPosition(cam), 780)
    }

    // Explicit Recenter button press or Compass orientation toggle
    LaunchedEffect(mapInstance, recenterNonce, orientationMode) {
        val map = mapInstance ?: return@LaunchedEffect
        if (recenterNonce == 0 && !hasInitialGpsCenter) return@LaunchedEffect
        followUser = true
        val targetZoom = if (recenterNonce > 0) 15.0 else max(map.cameraPosition.zoom, 14.5)
        val cam = CameraPosition.Builder()
            .target(LatLng(riderLocation.lat, riderLocation.lng))
            .zoom(targetZoom)
            .bearing(if (orientationMode == MapOrientationMode.NORTH) 0.0 else riderBearingDeg.toDouble())
            .tilt(if (orientationMode == MapOrientationMode.AUTO && activeRoute != null && riderSpeedKmh > 5f) 28.0 else 0.0)
            .build()
        map.animateCamera(CameraUpdateFactory.newCameraPosition(cam), 600)
    }

    // Smooth continuous camera follow while moving (yields gracefully when user pans)
    LaunchedEffect(mapInstance, riderLocation, riderBearingDeg, orientationMode, riderSpeedKmh, activeRoute) {
        val map = mapInstance ?: return@LaunchedEffect
        if (!followUser || !gpsLocked || !hasInitialGpsCenter) return@LaunchedEffect
        if (riderSpeedKmh <= 3f) return@LaunchedEffect

        val targetBearing = if (orientationMode == MapOrientationMode.AUTO) riderBearingDeg.toDouble() else 0.0
        val targetTilt = if (orientationMode == MapOrientationMode.AUTO && activeRoute != null) 28.0 else 0.0
        val cam = CameraPosition.Builder()
            .target(LatLng(riderLocation.lat, riderLocation.lng))
            .bearing(targetBearing)
            .tilt(targetTilt)
            .build()
        map.easeCamera(CameraUpdateFactory.newCameraPosition(cam), 850)
    }

    AndroidView(
        modifier = modifier,
        factory = {
            mapView.apply {
                getMapAsync { map ->
                    map.uiSettings.isAttributionEnabled = false
                    map.uiSettings.isLogoEnabled = false
                    map.addOnCameraMoveStartedListener { reason ->
                        if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                            followUser = false
                        }
                    }
                    map.cameraPosition = CameraPosition.Builder()
                        .target(LatLng(riderLocation.lat, riderLocation.lng))
                        .zoom(if (gpsLocked) 15.0 else 13.5)
                        .build()
                    mapInstance = map
                }
            }
        }
    )
}

private fun shortestAngleDelta(fromDeg: Float, toDeg: Float): Float {
    var diff = (toDeg - fromDeg) % 360f
    if (diff > 180f) diff -= 360f
    if (diff < -180f) diff += 360f
    return diff
}

private const val ROUTE_AHEAD_SRC = "redline-route-ahead-src"
private const val ROUTE_GLOW_LAYER = "redline-route-glow"
private const val ROUTE_CORE_LAYER = "redline-route-core"
private const val ROUTE_DONE_SRC = "redline-route-done-src"
private const val ROUTE_DONE_LAYER = "redline-route-done"
private const val TRAFFIC_SRC = "redline-traffic-src"
private const val TRAFFIC_LAYER = "redline-traffic-layer"
private const val HAZARD_SRC = "redline-hazard-src"
private const val HAZARD_LAYER = "redline-hazard-layer"
private const val PARKING_SRC = "redline-parking-src"
private const val PARKING_LAYER = "redline-parking-layer"
private const val RIDER_SRC = "redline-rider-src"
private const val RIDER_HALO_LAYER = "redline-rider-halo"
private const val RIDER_LAYER = "redline-rider-layer"
private const val RIDER_ICON_ID = "redline-rider-icon"

private fun applyTrafficLayer(style: Style, enabled: Boolean) {
    style.removeLayer(TRAFFIC_LAYER)
    style.removeSource(TRAFFIC_SRC)
    val ttKey = BuildConfig.TOMTOM_API_KEY
    if (!enabled || ttKey.isBlank()) return

    val tileUrl = "https://api.tomtom.com/traffic/map/4/tile/flow/relative0/{z}/{x}/{y}.png?key=$ttKey"
    val tileSet = TileSet("tileset", tileUrl).apply {
        minZoom = 6f
        maxZoom = 18f
    }
    style.addSource(RasterSource(TRAFFIC_SRC, tileSet, 256))
    val layer = RasterLayer(TRAFFIC_LAYER, TRAFFIC_SRC).withProperties(PropertyFactory.rasterOpacity(0.75f))
    if (style.getLayer("base-layer") != null) {
        style.addLayerAbove(layer, "base-layer")
    } else {
        style.addLayer(layer)
    }
}

private fun applyRouteOverlay(
    map: MapLibreMap,
    style: Style,
    activeRoute: RouteResult?,
    progressIndex: Int,
    brandAccent: BrandAccent,
    fitCamera: Boolean
) {
    if (activeRoute == null || activeRoute.coordinates.size < 2) {
        style.removeLayer(ROUTE_CORE_LAYER)
        style.removeLayer(ROUTE_GLOW_LAYER)
        style.removeLayer(ROUTE_DONE_LAYER)
        style.removeSource(ROUTE_AHEAD_SRC)
        style.removeSource(ROUTE_DONE_SRC)
        return
    }

    val coords = activeRoute.coordinates
    val splitIdx = progressIndex.coerceIn(0, coords.lastIndex)
    val accentHex = String.format("#%06X", (0xFFFFFF and brandAccent.hex.toInt()))
    val colorInt = AndroidColor.parseColor(accentHex)

    // In-place GeoJSON update for traveled path (zero flicker while riding)
    if (splitIdx >= 1) {
        val donePts = coords.subList(0, splitIdx + 1).map { Point.fromLngLat(it.lng, it.lat) }
        val doneFeature = Feature.fromGeometry(LineString.fromLngLats(donePts))
        val existingDone = style.getSourceAs<GeoJsonSource>(ROUTE_DONE_SRC)
        if (existingDone != null) {
            existingDone.setGeoJson(doneFeature)
        } else {
            style.addSource(GeoJsonSource(ROUTE_DONE_SRC, doneFeature))
            val doneLayer = LineLayer(ROUTE_DONE_LAYER, ROUTE_DONE_SRC).withProperties(
                PropertyFactory.lineColor(AndroidColor.parseColor("#6B7280")),
                PropertyFactory.lineOpacity(0.7f),
                PropertyFactory.lineWidth(5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
            if (style.getLayer(RIDER_HALO_LAYER) != null) {
                style.addLayerBelow(doneLayer, RIDER_HALO_LAYER)
            } else {
                style.addLayer(doneLayer)
            }
        }
    } else {
        style.removeLayer(ROUTE_DONE_LAYER)
        style.removeSource(ROUTE_DONE_SRC)
    }

    // In-place GeoJSON update for glowing accent route ahead
    val aheadList = if (splitIdx < coords.lastIndex) coords.subList(splitIdx, coords.size) else coords.takeLast(2)
    if (aheadList.size >= 2) {
        val aheadPts = aheadList.map { Point.fromLngLat(it.lng, it.lat) }
        val aheadFeature = Feature.fromGeometry(LineString.fromLngLats(aheadPts))
        val existingAhead = style.getSourceAs<GeoJsonSource>(ROUTE_AHEAD_SRC)
        if (existingAhead != null) {
            existingAhead.setGeoJson(aheadFeature)
            style.getLayer(ROUTE_GLOW_LAYER)?.setProperties(PropertyFactory.lineColor(colorInt))
            style.getLayer(ROUTE_CORE_LAYER)?.setProperties(PropertyFactory.lineColor(colorInt))
        } else {
            style.addSource(GeoJsonSource(ROUTE_AHEAD_SRC, aheadFeature))
            val glowLayer = LineLayer(ROUTE_GLOW_LAYER, ROUTE_AHEAD_SRC).withProperties(
                PropertyFactory.lineColor(colorInt),
                PropertyFactory.lineOpacity(0.38f),
                PropertyFactory.lineWidth(12f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
            val coreLayer = LineLayer(ROUTE_CORE_LAYER, ROUTE_AHEAD_SRC).withProperties(
                PropertyFactory.lineColor(colorInt),
                PropertyFactory.lineWidth(5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
            if (style.getLayer(RIDER_HALO_LAYER) != null) {
                style.addLayerBelow(glowLayer, RIDER_HALO_LAYER)
                style.addLayerBelow(coreLayer, RIDER_HALO_LAYER)
            } else {
                style.addLayer(glowLayer)
                style.addLayer(coreLayer)
            }
        }
    }

    if (fitCamera) {
        val boundsBuilder = LatLngBounds.Builder()
        coords.forEach { boundsBuilder.include(LatLng(it.lat, it.lng)) }
        val bounds = runCatching { boundsBuilder.build() }.getOrNull() ?: return
        val span = max(
            abs(bounds.latitudeNorth - bounds.latitudeSouth),
            abs(bounds.longitudeEast - bounds.longitudeWest)
        )
        if (span < 0.0005) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(bounds.center, 15.0), 650)
        } else {
            runCatching {
                map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 96), 720)
            }
        }
    }
}

private fun applyPinsOverlay(
    style: Style,
    hazardPins: List<HazardPinEntity>,
    parkingPin: ParkingPinEntity?
) {
    if (hazardPins.isNotEmpty()) {
        val features = FeatureCollection.fromFeatures(
            hazardPins.map { Feature.fromGeometry(Point.fromLngLat(it.lng, it.lat)) }
        )
        val existing = style.getSourceAs<GeoJsonSource>(HAZARD_SRC)
        if (existing != null) {
            existing.setGeoJson(features)
        } else {
            style.addSource(GeoJsonSource(HAZARD_SRC, features))
            style.addLayer(
                CircleLayer(HAZARD_LAYER, HAZARD_SRC).withProperties(
                    PropertyFactory.circleRadius(8f),
                    PropertyFactory.circleColor(AndroidColor.parseColor("#F59E0B")),
                    PropertyFactory.circleStrokeWidth(2f),
                    PropertyFactory.circleStrokeColor(AndroidColor.WHITE)
                )
            )
        }
    } else {
        style.removeLayer(HAZARD_LAYER)
        style.removeSource(HAZARD_SRC)
    }

    if (parkingPin != null) {
        val feat = Feature.fromGeometry(Point.fromLngLat(parkingPin.lng, parkingPin.lat))
        val existing = style.getSourceAs<GeoJsonSource>(PARKING_SRC)
        if (existing != null) {
            existing.setGeoJson(feat)
        } else {
            style.addSource(GeoJsonSource(PARKING_SRC, feat))
            style.addLayer(
                CircleLayer(PARKING_LAYER, PARKING_SRC).withProperties(
                    PropertyFactory.circleRadius(8f),
                    PropertyFactory.circleColor(AndroidColor.parseColor("#38BDF8")),
                    PropertyFactory.circleStrokeWidth(2f),
                    PropertyFactory.circleStrokeColor(AndroidColor.WHITE)
                )
            )
        }
    } else {
        style.removeLayer(PARKING_LAYER)
        style.removeSource(PARKING_SRC)
    }
}

private fun ensureRiderMarkerLayers(
    style: Style,
    lat: Double,
    lng: Double,
    bearingDeg: Float,
    markerStyle: RiderMarkerStyle,
    brandAccent: BrandAccent
) {
    val accentColor = AndroidColor.parseColor(String.format("#%06X", (0xFFFFFF and brandAccent.hex.toInt())))
    val bmp = createRiderMarkerBitmap(markerStyle, accentColor)
    style.removeImage(RIDER_ICON_ID)
    style.addImage(RIDER_ICON_ID, bmp)

    val feature = Feature.fromGeometry(Point.fromLngLat(lng, lat))
    val existingSrc = style.getSourceAs<GeoJsonSource>(RIDER_SRC)
    if (existingSrc == null) {
        style.addSource(GeoJsonSource(RIDER_SRC, feature))
    } else {
        existingSrc.setGeoJson(feature)
    }

    if (style.getLayer(RIDER_HALO_LAYER) == null) {
        style.addLayer(
            CircleLayer(RIDER_HALO_LAYER, RIDER_SRC).withProperties(
                PropertyFactory.circleRadius(20f),
                PropertyFactory.circleColor(accentColor),
                PropertyFactory.circleOpacity(0.18f),
                PropertyFactory.circleStrokeWidth(1.5f),
                PropertyFactory.circleStrokeColor(accentColor),
                PropertyFactory.circleStrokeOpacity(0.42f)
            )
        )
    } else {
        style.getLayer(RIDER_HALO_LAYER)?.setProperties(
            PropertyFactory.circleColor(accentColor),
            PropertyFactory.circleStrokeColor(accentColor)
        )
    }

    if (style.getLayer(RIDER_LAYER) == null) {
        style.addLayer(
            SymbolLayer(RIDER_LAYER, RIDER_SRC).withProperties(
                PropertyFactory.iconImage(RIDER_ICON_ID),
                PropertyFactory.iconRotate(bearingDeg),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)
            )
        )
    } else {
        style.getLayer(RIDER_LAYER)?.setProperties(
            PropertyFactory.iconImage(RIDER_ICON_ID),
            PropertyFactory.iconRotate(bearingDeg)
        )
    }
}

private fun updateRiderMarkerPosition(
    style: Style,
    lat: Double,
    lng: Double,
    bearingDeg: Float
) {
    style.getSourceAs<GeoJsonSource>(RIDER_SRC)
        ?.setGeoJson(Feature.fromGeometry(Point.fromLngLat(lng, lat)))
    style.getLayer(RIDER_LAYER)?.setProperties(PropertyFactory.iconRotate(bearingDeg))
}

private fun createRiderMarkerBitmap(style: RiderMarkerStyle, accentColor: Int): Bitmap {
    val size = 84
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = size / 2f
    val cy = size / 2f

    // Crisp outer halo ring
    val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(65, AndroidColor.red(accentColor), AndroidColor.green(accentColor), AndroidColor.blue(accentColor))
    }
    canvas.drawCircle(cx, cy, 30f, halo)

    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        this.style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        this.style = Paint.Style.FILL
    }

    if (style == RiderMarkerStyle.DELTA) {
        val path = Path().apply {
            moveTo(cx, 12f)
            lineTo(cx + 22f, size - 18f)
            lineTo(cx, size - 30f)
            lineTo(cx - 22f, size - 18f)
            close()
        }
        canvas.drawPath(path, fill)
        canvas.drawPath(path, stroke)
    } else {
        // Top-down Sportbike silhouette
        val tire = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#18181B") }
        canvas.drawRoundRect(cx - 6f, 12f, cx + 6f, 28f, 4f, 4f, tire)
        canvas.drawRoundRect(cx - 7f, 54f, cx + 7f, 72f, 4f, 4f, tire)
        val fairing = Path().apply {
            moveTo(cx, 16f)
            lineTo(cx + 15f, 34f)
            lineTo(cx + 11f, 58f)
            lineTo(cx, 66f)
            lineTo(cx - 11f, 58f)
            lineTo(cx - 15f, 34f)
            close()
        }
        canvas.drawPath(fairing, fill)
        canvas.drawPath(fairing, stroke)
        canvas.drawLine(cx - 19f, 32f, cx + 19f, 32f, stroke)
    }
    return bmp
}

internal fun findNearestRouteIndex(coords: List<GeoPoint>, loc: GeoPoint): Int {
    if (coords.isEmpty()) return 0
    var bestIdx = 0
    var bestDistSq = Double.MAX_VALUE
    for (i in coords.indices) {
        val dx = coords[i].lat - loc.lat
        val dy = coords[i].lng - loc.lng
        val dSq = dx.pow(2) + dy.pow(2)
        if (dSq < bestDistSq) {
            bestDistSq = dSq
            bestIdx = i
        }
    }
    return bestIdx
}

private fun buildStyleJson(option: MapStyleOption): String {
    val mtKey = BuildConfig.MAPTILER_API_KEY
    val bgColor = when (option) {
        MapStyleOption.STEALTH -> "#090B10"
        MapStyleOption.TERRAIN -> "#0C1C14"
        MapStyleOption.SATELLITE -> "#12231B"
        MapStyleOption.DAYLIGHT -> "#EEF1F5"
    }
    val tileUrl = if (mtKey.isNotBlank()) {
        when (option) {
            MapStyleOption.STEALTH -> "https://api.maptiler.com/maps/streets-v2-dark/256/{z}/{x}/{y}.png?key=$mtKey"
            MapStyleOption.TERRAIN -> "https://api.maptiler.com/maps/topo-v2/256/{z}/{x}/{y}.png?key=$mtKey"
            MapStyleOption.SATELLITE -> "https://api.maptiler.com/maps/hybrid/256/{z}/{x}/{y}.jpg?key=$mtKey"
            MapStyleOption.DAYLIGHT -> "https://api.maptiler.com/maps/streets-v2/256/{z}/{x}/{y}.png?key=$mtKey"
        }
    } else {
        when (option) {
            MapStyleOption.STEALTH -> "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/{z}/{y}/{x}"
            MapStyleOption.TERRAIN -> "https://a.tile.opentopomap.org/{z}/{x}/{y}.png"
            MapStyleOption.SATELLITE -> "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"
            MapStyleOption.DAYLIGHT -> "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/{z}/{y}/{x}"
        }
    }
    return """
        {
          "version": 8,
          "sources": {
            "base": {
              "type": "raster",
              "tiles": ["$tileUrl"],
              "tileSize": 256
            }
          },
          "layers": [
            { "id": "bg", "type": "background", "paint": { "background-color": "$bgColor" } },
            { "id": "base-layer", "type": "raster", "source": "base" }
          ]
        }
    """.trimIndent()
}
