package com.redline.os.feature.navigation

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import android.view.animation.DecelerateInterpolator
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import java.util.Calendar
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
import com.redline.os.core.util.DevicePerfProfile
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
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
import org.maplibre.geojson.Polygon
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * Smooth hardware-accelerated MapLibre Native Compose wrapper:
 * - Auto-recenters smoothly to real current GPS location by default on startup / first fix.
 * - 60fps interpolated rider marker (position + shortest-arc bearing) with cached Bitmap & pulse halo.
 * - Continuous easeCamera follow with gesture yielding (manual pan pauses auto-follow until Recenter).
 * - In-place GeoJSON updates for split route (zero flicker while riding).
 * - Optional TomTom Live Traffic Flow raster layer & Room-persisted Hazard/Parking pins.
 */
/** Fractional insets defining the visible open map pane so the rider marker centers cleanly. */
data class MapContentPadding(
    val leftFrac: Float = 0f,
    val topFrac: Float = 0f,
    val rightFrac: Float = 0f,
    val bottomFrac: Float = 0f,
)

@Composable
fun MapLibreMapView(
    modifier: Modifier = Modifier,
    styleOption: MapStyleOption,
    brandAccent: BrandAccent,
    orientationMode: MapOrientationMode,
    riderMarkerStyle: RiderMarkerStyle = RiderMarkerStyle.DELTA,
    trafficOverlayEnabled: Boolean = false,
    headingConeEnabled: Boolean = true,
    rangeRingsEnabled: Boolean = true,
    contentPadding: MapContentPadding = MapContentPadding(),
    isActive: Boolean = true,
    riderLocation: GeoPoint,
    gpsLocked: Boolean = false,
    riderBearingDeg: Float = 0f,
    riderSpeedKmh: Float = 0f,
    speedLimitKmh: Int = 80,
    activeRoute: RouteResult?,
    routeProgressIndex: Int = 0,
    nextTurnDistMeters: Int? = null,
    nextTurnPoint: GeoPoint? = null,
    hazardPins: List<HazardPinEntity> = emptyList(),
    parkingPin: ParkingPinEntity? = null,
    roadAlertNodes: List<RoadAlertNode> = emptyList(),
    fuelStops: List<FuelStop> = emptyList(),
    recenterNonce: Int
) {
    val context = LocalContext.current
    val perf = remember(context) { DevicePerfProfile.of(context) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestSpeedKmh by rememberUpdatedState(riderSpeedKmh)
    val latestSpeedLimitKmh by rememberUpdatedState(speedLimitKmh)
    val latestBrandAccent by rememberUpdatedState(brandAccent)
    val latestTurnDistMeters by rememberUpdatedState(nextTurnDistMeters)
    val latestHasAlerts by rememberUpdatedState(hazardPins.isNotEmpty() || roadAlertNodes.isNotEmpty())
    val latestHasTurnPoint by rememberUpdatedState(nextTurnPoint != null)
    val latestContentPadding by rememberUpdatedState(contentPadding)
    val destDistMeters = remember(activeRoute, riderLocation) {
        val end = activeRoute?.coordinates?.lastOrNull() ?: return@remember Double.MAX_VALUE
        val dLat = (end.lat - riderLocation.lat) * 111_320.0
        val dLng = (end.lng - riderLocation.lng) * 111_320.0 * cos(Math.toRadians(riderLocation.lat))
        kotlin.math.sqrt(dLat * dLat + dLng * dLng)
    }
    val latestDestNear by rememberUpdatedState(destDistMeters <= 500.0)
    val latestHasDest by rememberUpdatedState(activeRoute != null && activeRoute.coordinates.size >= 2)

    remember(context) {
        MapLibre.getInstance(context)
        true
    }

    // Use TextureView backing so Compose alpha, scale, clipping, and Horizon↔Glass transitions
    // composite cleanly in the same hardware layer without SurfaceView punch-through flicker.
    val mapView = remember {
        val options = MapLibreMapOptions.createFromAttributes(context).textureMode(true)
        MapView(context, options)
    }
    var mapInstance by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }
    var loadedStyleOption by remember { mutableStateOf<MapStyleOption?>(null) }

    // Camera follow state: starts ON so the map tracks live location by default
    var followUser by remember { mutableStateOf(true) }
    var panTimeoutNonce by remember { mutableIntStateOf(0) }
    var hasInitialGpsCenter by remember { mutableStateOf(false) }
    var lastFittedRouteKey by remember { mutableStateOf<String?>(null) }
    var stableBearing by remember { mutableFloatStateOf(riderBearingDeg) }
    var lastAppliedBearing by remember { mutableFloatStateOf(Float.NaN) }
    // Automatically re-lock onto the rider 6s after manual pan/zoom gesture
    LaunchedEffect(panTimeoutNonce) {
        if (panTimeoutNonce == 0) return@LaunchedEffect
        delay(6_000L)
        followUser = true
    }

    // Apply fractional content padding ONLY when pixel dimensions or fractions actually change
    var lastAppliedPadKey by remember { mutableStateOf("") }
    LaunchedEffect(mapInstance, contentPadding, mapView.width, mapView.height) {
        val map = mapInstance ?: return@LaunchedEffect
        if (mapView.width > 0 && mapView.height > 0) {
            val l = (mapView.width * contentPadding.leftFrac.coerceIn(0f, 0.45f)).toInt()
            val t = (mapView.height * contentPadding.topFrac.coerceIn(0f, 0.45f)).toInt()
            val r = (mapView.width * contentPadding.rightFrac.coerceIn(0f, 0.45f)).toInt()
            val b = (mapView.height * contentPadding.bottomFrac.coerceIn(0f, 0.45f)).toInt()
            val key = "$l,$t,$r,$b"
            if (key != lastAppliedPadKey) {
                lastAppliedPadKey = key
                @Suppress("DEPRECATION")
                map.setPadding(l, t, r, b)
            }
        }
    }

    // Smooth bearing deadband to eliminate compass/GPS jitter when stationary or creeping
    LaunchedEffect(riderBearingDeg, riderSpeedKmh) {
        if (riderSpeedKmh >= 4f && abs(shortestAngleDelta(stableBearing, riderBearingDeg)) >= 2.5f) {
            stableBearing = riderBearingDeg
        } else if (!hasInitialGpsCenter) {
            stableBearing = riderBearingDeg
        }
    }

    // Interpolated marker state (synced to camera easing for rock-steady center tracking)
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
        loadedStyle = null
        map.setStyle(Style.Builder().fromJson(buildStyleJson(styleOption, highDpi = !perf.isLowEnd))) { style ->
            loadedStyle = style
            loadedStyleOption = styleOption
            lastMarkerStyle = null
            applyTrafficLayer(style, trafficOverlayEnabled)
            applyRouteOverlay(map, style, activeRoute, routeProgressIndex, brandAccent, fitCamera = false)
            applyPinsOverlay(style, hazardPins, parkingPin, roadAlertNodes, fuelStops)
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

    // Update active route overlay + fit bounds ONLY once per newly loaded destination route
    LaunchedEffect(mapInstance, loadedStyle, activeRoute, brandAccent) {
        val map = mapInstance ?: return@LaunchedEffect
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        val routeKey = activeRoute?.let { "${it.destinationLabel}|${it.coordinates.size}|${it.coordinates.lastOrNull()}" }
        val isNewRoute = routeKey != null && routeKey != lastFittedRouteKey
        val shouldFit = isNewRoute && riderSpeedKmh < 8f
        if (routeKey == null) lastFittedRouteKey = null else if (isNewRoute) lastFittedRouteKey = routeKey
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

    // Update offline Hazard, Parking, Speed Camera / Toll & Fuel Pump pins
    LaunchedEffect(loadedStyle, hazardPins, parkingPin, roadAlertNodes, fuelStops) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        applyPinsOverlay(style, hazardPins, parkingPin, roadAlertNodes, fuelStops)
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
        if (!hasInitialGpsCenter || distSq > 0.000004) {
            // Instant snap on first GPS lock or >220m relocation so marker never glides from a stale spot
            renderedLat = targetLat
            renderedLng = targetLng
            renderedBearing = riderBearingDeg
            updateRiderMarkerPosition(style, targetLat, targetLng, riderBearingDeg)
            return@LaunchedEffect
        }

        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 420L
            interpolator = DecelerateInterpolator(1.2f)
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

    // SINGLE unified MapLibre pulse scheduler (pauses completely when hidden to kill heat & GPU churn!)
    LaunchedEffect(loadedStyle, gpsLocked, isActive) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (!isActive) return@LaunchedEffect
        var haloPhase = 0f
        var radarPhase = 0.5f
        var alertPhase = 0f
        var turnPhase = 0f
        var destPhase = 0f
        var tick = 0
        val colorRed = 0xFFEF4444.toInt()
        val colorAmber = 0xFFF59E0B.toInt()
        val colorEmerald = 0xFF10B981.toInt()
        while (isActive) {
            val spd = latestSpeedKmh
            val lim = latestSpeedLimitKmh
            val accentInt = (0xFF000000L or (0xFFFFFFL and latestBrandAccent.hex)).toInt()
            if (style.isFullyLoaded) {
                // 1. Primary Rider Halo (always on when style loaded)
                val haloLayer = style.getLayer(RIDER_HALO_LAYER)
                if (haloLayer != null) {
                    val isOver = lim > 0 && spd > lim
                    val step = when {
                        spd >= 90f || isOver -> 0.14f
                        spd >= 50f -> 0.10f
                        spd >= 10f -> 0.075f
                        else -> 0.055f
                    }
                    haloPhase = (haloPhase + step) % 1f
                    val pulseColor = when {
                        spd >= 90f || isOver -> colorRed
                        spd >= 50f -> colorAmber
                        else -> accentInt
                    }
                    val maxExpand = 24f + (spd.coerceIn(0f, 120f) / 120f) * 24f
                    haloLayer.setProperties(
                        PropertyFactory.circleRadius(16f + haloPhase * maxExpand),
                        PropertyFactory.circleColor(pulseColor),
                        PropertyFactory.circleOpacity(((1f - haloPhase) * 0.22f).coerceIn(0f, 0.22f)),
                        PropertyFactory.circleStrokeColor(pulseColor),
                        PropertyFactory.circleStrokeOpacity(((1f - haloPhase) * 0.72f).coerceIn(0f, 0.72f)),
                    )
                }

                // 2. Secondary outer radar ring (skipped on low-end devices & while stopped to save GPU)
                if (!perf.isLowEnd && gpsLocked && spd >= 3f && tick % 2 == 0) {
                    val radarLayer = style.getLayer(RADAR_PULSE_LAYER)
                    if (radarLayer != null) {
                        radarPhase = (radarPhase + 0.09f) % 1f
                        val isOver = lim > 0 && spd > lim
                        val rCol = when {
                            isOver -> colorRed
                            spd >= 75f -> colorAmber
                            else -> accentInt
                        }
                        radarLayer.setProperties(
                            PropertyFactory.circleRadius(18f + radarPhase * 34f),
                            PropertyFactory.circleOpacity(((1f - radarPhase) * 0.12f).coerceIn(0f, 0.12f)),
                            PropertyFactory.circleStrokeOpacity(((1f - radarPhase) * 0.56f).coerceIn(0f, 0.56f)),
                            PropertyFactory.circleColor(rCol),
                            PropertyFactory.circleStrokeColor(rCol),
                        )
                    }
                }

                // 3. Hazard / Speed Camera / Toll sonar rings (skipped when no alerts on map)
                if (latestHasAlerts && tick % 2 == 1) {
                    val alertLayer = style.getLayer(ALERT_SONAR_LAYER)
                    if (alertLayer != null) {
                        alertPhase = (alertPhase + 0.14f) % 1f
                        alertLayer.setProperties(
                            PropertyFactory.circleRadius(9f + alertPhase * 22f),
                            PropertyFactory.circleOpacity(((1f - alertPhase) * 0.14f).coerceIn(0f, 0.14f)),
                            PropertyFactory.circleStrokeOpacity(((1f - alertPhase) * 0.60f).coerceIn(0f, 0.60f)),
                        )
                    }
                }

                // 4. Turn Target Beacon pulse (skipped when no turn point active)
                if (latestHasTurnPoint) {
                    val turnLayer = style.getLayer(TURN_RIPPLE_LAYER)
                    if (turnLayer != null) {
                        val dist = latestTurnDistMeters
                        val near = dist != null && dist in 0..300
                        val urgency = if (dist != null && dist in 0..300) (1f - (dist / 300f)).coerceIn(0f, 1f) else 0.15f
                        turnPhase = (turnPhase + 0.09f + urgency * 0.06f) % 1f
                        val beaconCol = if (dist != null && dist in 0..100) colorAmber else accentInt
                        turnLayer.setProperties(
                            PropertyFactory.circleRadius(10f + turnPhase * (22f + urgency * 24f)),
                            PropertyFactory.circleOpacity(((1f - turnPhase) * (0.16f + urgency * 0.12f)).coerceIn(0f, 0.28f)),
                            PropertyFactory.circleStrokeOpacity(((1f - turnPhase) * 0.88f).coerceIn(0f, 0.88f)),
                            PropertyFactory.circleColor(beaconCol),
                        )
                        style.getLayer(TURN_BEACON_CORE_LAYER)?.setProperties(
                            PropertyFactory.circleStrokeColor(beaconCol),
                            PropertyFactory.circleRadius(5f + (if (near) 1.5f * sin(turnPhase * 3.14159f) else 0f)),
                        )
                    }
                }

                // 5. Destination Arrival Beacon pulse (pulses boldly within 500m of finish!)
                if (latestHasDest && (latestDestNear || tick % 2 == 0)) {
                    val destPulseLayer = style.getLayer(DEST_PULSE_LAYER)
                    if (destPulseLayer != null) {
                        val isNearFinish = latestDestNear
                        destPhase = (destPhase + (if (isNearFinish) 0.14f else 0.06f)) % 1f
                        val maxR = if (isNearFinish) 34f else 18f
                        destPulseLayer.setProperties(
                            PropertyFactory.circleRadius(8f + destPhase * maxR),
                            PropertyFactory.circleColor(colorEmerald),
                            PropertyFactory.circleOpacity(((1f - destPhase) * (if (isNearFinish) 0.28f else 0.14f)).coerceIn(0f, 0.28f)),
                            PropertyFactory.circleStrokeColor(AndroidColor.WHITE),
                            PropertyFactory.circleStrokeOpacity(((1f - destPhase) * (if (isNearFinish) 0.90f else 0.45f)).coerceIn(0f, 0.90f)),
                        )
                    }
                }
            }
            tick++
            delay(if (spd < 3f) perf.mapPulseIdleIntervalMs else perf.mapPulseIntervalMs)
        }
    }

    // Animated glowing comet pulse + directional chevrons along route ahead (paused when hidden or stopped)
    LaunchedEffect(loadedStyle, activeRoute, routeProgressIndex, brandAccent, perf.allowMapComet, isActive) {
        val style = loadedStyle ?: return@LaunchedEffect
        val route = activeRoute
        if (!perf.allowMapComet || route == null || route.coordinates.size < 2) {
            if (style.isFullyLoaded) {
                style.removeLayer(ROUTE_COMET_LAYER)
                style.removeSource(ROUTE_COMET_SRC)
                style.removeLayer(ROUTE_CHEVRON_LAYER)
                style.removeSource(ROUTE_CHEVRON_SRC)
            }
            return@LaunchedEffect
        }
        if (!isActive) return@LaunchedEffect
        val accentInt = (0xFF000000L or (0xFFFFFFL and brandAccent.hex)).toInt()
        if (style.isFullyLoaded && style.getImage(ROUTE_CHEVRON_ICON_ID) == null) {
            style.addImage(ROUTE_CHEVRON_ICON_ID, createRouteChevronBitmap())
        }
        val coords = route.coordinates
        val splitIdx = routeProgressIndex.coerceIn(0, coords.lastIndex)
        val ahead = if (splitIdx < coords.lastIndex) coords.subList(splitIdx, coords.size) else emptyList()
        if (ahead.size < 2) return@LaunchedEffect
        var progress = 0f
        while (isActive) {
            if (latestSpeedKmh < 3f) {
                delay(500L)
                continue
            }
            if (style.isFullyLoaded) {
                run {
                    val segCount = ahead.size - 1
                    val windowSpan = (segCount * 0.20f).coerceIn(1.2f, 14f)
                    val head = progress * (segCount + windowSpan)
                    val tail = head - windowSpan
                    val pts = mutableListOf<Point>()
                    val startIdx = tail.toInt().coerceIn(0, ahead.lastIndex)
                    val endIdx = head.toInt().coerceIn(0, ahead.lastIndex)
                    if (tail >= 0f && startIdx < ahead.lastIndex) {
                        val t = (tail - startIdx).coerceIn(0f, 1f)
                        val p0 = ahead[startIdx]
                        val p1 = ahead[startIdx + 1]
                        pts.add(Point.fromLngLat(p0.lng + (p1.lng - p0.lng) * t, p0.lat + (p1.lat - p0.lat) * t))
                    }
                    for (i in (startIdx + 1).coerceAtMost(ahead.lastIndex)..endIdx) {
                        pts.add(Point.fromLngLat(ahead[i].lng, ahead[i].lat))
                    }
                    if (head <= segCount.toFloat() && endIdx < ahead.lastIndex) {
                        val t = (head - endIdx).coerceIn(0f, 1f)
                        val p0 = ahead[endIdx]
                        val p1 = ahead[endIdx + 1]
                        pts.add(Point.fromLngLat(p0.lng + (p1.lng - p0.lng) * t, p0.lat + (p1.lat - p0.lat) * t))
                    }
                    if (pts.size >= 2) {
                        val feat = Feature.fromGeometry(LineString.fromLngLats(pts))
                        val src = style.getSourceAs<GeoJsonSource>(ROUTE_COMET_SRC)
                        if (src != null) {
                            src.setGeoJson(feat)
                        } else {
                            style.addSource(GeoJsonSource(ROUTE_COMET_SRC, feat))
                            val cometLayer = LineLayer(ROUTE_COMET_LAYER, ROUTE_COMET_SRC).withProperties(
                                PropertyFactory.lineColor(AndroidColor.WHITE),
                                PropertyFactory.lineOpacity(0.85f),
                                PropertyFactory.lineWidth(4.2f),
                                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
                            )
                            if (style.getLayer(RIDER_HALO_LAYER) != null) {
                                style.addLayerBelow(cometLayer, RIDER_HALO_LAYER)
                            } else {
                                style.addLayer(cometLayer)
                            }
                        }
                        val fade = (1f - abs(progress - 0.5f) * 1.2f).coerceIn(0.42f, 0.96f)
                        style.getLayer(ROUTE_COMET_LAYER)?.setProperties(
                            PropertyFactory.lineOpacity(fade),
                            PropertyFactory.lineColor(if (progress < 0.80f) AndroidColor.WHITE else accentInt)
                        )
                    }

                    // Flowing directional chevrons (4 evenly spaced arrows marching toward destination)
                    val chevronFeatures = buildList {
                        val chevronCount = if (segCount >= 8) 4 else if (segCount >= 3) 3 else 2
                        for (k in 0 until chevronCount) {
                            val frac = (progress + (k.toFloat() / chevronCount)) % 1f
                            val pos = frac * segCount
                            val idx = pos.toInt().coerceIn(0, segCount - 1)
                            val t = (pos - idx).coerceIn(0f, 1f)
                            val p0 = ahead[idx]
                            val p1 = ahead[idx + 1]
                            val lat = p0.lat + (p1.lat - p0.lat) * t
                            val lng = p0.lng + (p1.lng - p0.lng) * t
                            val brg = segmentBearingDeg(p0.lat, p0.lng, p1.lat, p1.lng)
                            val cf = Feature.fromGeometry(Point.fromLngLat(lng, lat))
                            cf.addNumberProperty("bearing", brg)
                            add(cf)
                        }
                    }
                    val chevronFc = FeatureCollection.fromFeatures(chevronFeatures)
                    val chevSrc = style.getSourceAs<GeoJsonSource>(ROUTE_CHEVRON_SRC)
                    if (chevSrc != null) {
                        chevSrc.setGeoJson(chevronFc)
                    } else {
                        style.addSource(GeoJsonSource(ROUTE_CHEVRON_SRC, chevronFc))
                        val chevLayer = SymbolLayer(ROUTE_CHEVRON_LAYER, ROUTE_CHEVRON_SRC).withProperties(
                            PropertyFactory.iconImage(ROUTE_CHEVRON_ICON_ID),
                            PropertyFactory.iconSize(0.72f),
                            PropertyFactory.iconRotate(org.maplibre.android.style.expressions.Expression.get("bearing")),
                            PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                            PropertyFactory.iconAllowOverlap(true),
                            PropertyFactory.iconIgnorePlacement(true),
                            PropertyFactory.iconOpacity(0.92f)
                        )
                        if (style.getLayer(RIDER_HALO_LAYER) != null) {
                            style.addLayerBelow(chevLayer, RIDER_HALO_LAYER)
                        } else {
                            style.addLayer(chevLayer)
                        }
                    }
                }
            }
            progress = (progress + 0.022f) % 1f
            delay(perf.mapCometIntervalMs)
        }
    }

    // Dynamic Speed-Based Route Color Gradient (green slow -> amber cruise -> red fast)
    // Deduplicated to avoid redundant native JNI setProperties() calls on tiny speed jitter
    var lastAppliedRouteColor by remember(loadedStyle, activeRoute) { mutableIntStateOf(0) }
    LaunchedEffect(loadedStyle, activeRoute, riderSpeedKmh, speedLimitKmh) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (activeRoute == null || !style.isFullyLoaded) {
            lastAppliedRouteColor = 0
            return@LaunchedEffect
        }
        val speedColor = computeSpeedRouteColor(riderSpeedKmh, speedLimitKmh)
        if (speedColor != lastAppliedRouteColor) {
            lastAppliedRouteColor = speedColor
            style.getLayer(ROUTE_GLOW_LAYER)?.setProperties(PropertyFactory.lineColor(speedColor))
            style.getLayer(ROUTE_CORE_LAYER)?.setProperties(PropertyFactory.lineColor(speedColor))
        }
    }

    // Dynamic Speed-Trail Comet ring buffer (fading motion ribbon behind rider marker)
    val trailPoints = remember { ArrayDeque<GeoPoint>(18) }
    LaunchedEffect(loadedStyle, gpsLocked, riderLocation, riderSpeedKmh, speedLimitKmh, brandAccent) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (!gpsLocked || !style.isFullyLoaded) return@LaunchedEffect
        val last = trailPoints.lastOrNull()
        val movedM = if (last != null) {
            val dLat = (riderLocation.lat - last.lat) * 111_320.0
            val dLng = (riderLocation.lng - last.lng) * 111_320.0 * cos(Math.toRadians(riderLocation.lat))
            kotlin.math.sqrt(dLat * dLat + dLng * dLng)
        } else Double.MAX_VALUE
        if (movedM >= 3.5) {
            if (movedM > 400.0) trailPoints.clear()
            trailPoints.addLast(riderLocation)
            while (trailPoints.size > 16) trailPoints.removeFirst()
        }
        if (trailPoints.size < 2 || riderSpeedKmh < 4f) {
            style.removeLayer(SPEED_TRAIL_CORE_LAYER)
            style.removeLayer(SPEED_TRAIL_GLOW_LAYER)
            style.removeSource(SPEED_TRAIL_SRC)
            return@LaunchedEffect
        }
        val accentInt = AndroidColor.parseColor(String.format("#%06X", (0xFFFFFF and brandAccent.hex.toInt())))
        val trailColor = computeSpeedRouteColor(riderSpeedKmh, speedLimitKmh).let { if (riderSpeedKmh >= 10f) it else accentInt }
        val line = LineString.fromLngLats(trailPoints.map { Point.fromLngLat(it.lng, it.lat) })
        val feat = Feature.fromGeometry(line)
        val src = style.getSourceAs<GeoJsonSource>(SPEED_TRAIL_SRC)
        if (src != null) {
            src.setGeoJson(feat)
        } else {
            style.addSource(GeoJsonSource(SPEED_TRAIL_SRC, feat))
            val glow = LineLayer(SPEED_TRAIL_GLOW_LAYER, SPEED_TRAIL_SRC).withProperties(
                PropertyFactory.lineColor(trailColor),
                PropertyFactory.lineWidth(11f),
                PropertyFactory.lineOpacity(0.24f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            )
            val core = LineLayer(SPEED_TRAIL_CORE_LAYER, SPEED_TRAIL_SRC).withProperties(
                PropertyFactory.lineColor(AndroidColor.WHITE),
                PropertyFactory.lineWidth(2.6f),
                PropertyFactory.lineOpacity(0.62f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            )
            if (style.getLayer(RIDER_HALO_LAYER) != null) {
                style.addLayerBelow(glow, RIDER_HALO_LAYER)
                style.addLayerBelow(core, RIDER_HALO_LAYER)
            } else {
                style.addLayer(glow)
                style.addLayer(core)
            }
        }
        val speedFactor = (riderSpeedKmh / 100f).coerceIn(0.2f, 1f)
        style.getLayer(SPEED_TRAIL_GLOW_LAYER)?.setProperties(
            PropertyFactory.lineColor(trailColor),
            PropertyFactory.lineWidth(7f + speedFactor * 8f),
            PropertyFactory.lineOpacity(0.18f + speedFactor * 0.20f),
        )
    }

    // Secondary Radar Pulse Layer setup (animated by unified pulse loop above — skipped on low-end)
    LaunchedEffect(loadedStyle, gpsLocked, perf.isLowEnd) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        if (!gpsLocked || perf.isLowEnd) {
            style.removeLayer(RADAR_PULSE_LAYER)
            return@LaunchedEffect
        }
        if (style.getSourceAs<GeoJsonSource>(RIDER_SRC) != null && style.getLayer(RADAR_PULSE_LAYER) == null) {
            val accentInt = (0xFF000000L or (0xFFFFFFL and latestBrandAccent.hex)).toInt()
            val radar = CircleLayer(RADAR_PULSE_LAYER, RIDER_SRC).withProperties(
                PropertyFactory.circleRadius(18f),
                PropertyFactory.circleColor(accentInt),
                PropertyFactory.circleOpacity(0.10f),
                PropertyFactory.circleStrokeWidth(1.8f),
                PropertyFactory.circleStrokeColor(accentInt),
                PropertyFactory.circleStrokeOpacity(0.50f),
            )
            if (style.getLayer(RIDER_HALO_LAYER) != null) {
                style.addLayerBelow(radar, RIDER_HALO_LAYER)
            } else {
                style.addLayer(radar)
            }
        }
    }

    // Hazard / Speed Camera / Toll Sonar GeoJSON setup (data-only; animated by unified pulse loop)
    LaunchedEffect(loadedStyle, hazardPins, roadAlertNodes) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        val pts = buildList<Point> {
            hazardPins.take(10).forEach { add(Point.fromLngLat(it.lng, it.lat)) }
            roadAlertNodes.take(14).forEach { add(Point.fromLngLat(it.lng, it.lat)) }
        }
        if (pts.isEmpty()) {
            style.removeLayer(ALERT_SONAR_LAYER)
            style.removeSource(ALERT_SONAR_SRC)
            return@LaunchedEffect
        }
        val fc = FeatureCollection.fromFeatures(pts.map { Feature.fromGeometry(it) })
        val src = style.getSourceAs<GeoJsonSource>(ALERT_SONAR_SRC)
        if (src != null) src.setGeoJson(fc) else style.addSource(GeoJsonSource(ALERT_SONAR_SRC, fc))
        if (style.getLayer(ALERT_SONAR_LAYER) == null) {
            val layer = CircleLayer(ALERT_SONAR_LAYER, ALERT_SONAR_SRC).withProperties(
                PropertyFactory.circleRadius(12f),
                PropertyFactory.circleColor(0xFFEF4444.toInt()),
                PropertyFactory.circleOpacity(0.10f),
                PropertyFactory.circleStrokeWidth(1.6f),
                PropertyFactory.circleStrokeColor(0xFFF59E0B.toInt()),
                PropertyFactory.circleStrokeOpacity(0.55f),
            )
            if (style.getLayer(HAZARD_LAYER) != null) {
                style.addLayerBelow(layer, HAZARD_LAYER)
            } else {
                style.addLayer(layer)
            }
        }
    }

    // 3D Heading Compass Cone (deduplicated: rebuilds only on >=3° bearing, >=4 km/h speed or >=5m shift)
    var lastConeKey by remember { mutableStateOf("") }
    LaunchedEffect(loadedStyle, riderLocation, riderBearingDeg, riderSpeedKmh, brandAccent, gpsLocked, headingConeEnabled) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        if (!gpsLocked || !headingConeEnabled) {
            style.removeLayer(HEADING_CONE_EDGE_LAYER)
            style.removeLayer(HEADING_CONE_FILL_LAYER)
            style.removeSource(HEADING_CONE_SRC)
            lastConeKey = ""
            return@LaunchedEffect
        }
        val bucketKey = "${(riderLocation.lat * 20_000).toInt()}_${(riderLocation.lng * 20_000).toInt()}_${(riderBearingDeg / 3f).toInt()}_${(riderSpeedKmh / 4f).toInt()}_${brandAccent.name}"
        if (bucketKey == lastConeKey && style.getLayer(HEADING_CONE_FILL_LAYER) != null) return@LaunchedEffect
        lastConeKey = bucketKey
        val reachM = 110.0 + (riderSpeedKmh.coerceIn(0f, 120f) / 120.0) * 210.0
        val halfFovDeg = 26.0
        val ringPts = buildList {
            add(Point.fromLngLat(riderLocation.lng, riderLocation.lat))
            val steps = 8
            for (s in 0..steps) {
                val brg = riderBearingDeg - halfFovDeg + (halfFovDeg * 2.0 * s / steps)
                val edge = projectAhead(riderLocation.lat, riderLocation.lng, brg.toFloat(), reachM)
                add(Point.fromLngLat(edge.lng, edge.lat))
            }
            add(Point.fromLngLat(riderLocation.lng, riderLocation.lat))
        }
        val coneFeat = Feature.fromGeometry(Polygon.fromLngLats(listOf(ringPts)))
        val coneSrc = style.getSourceAs<GeoJsonSource>(HEADING_CONE_SRC)
        if (coneSrc != null) {
            coneSrc.setGeoJson(coneFeat)
        } else {
            style.addSource(GeoJsonSource(HEADING_CONE_SRC, coneFeat))
        }
        val accentInt = (0xFF000000L or (0xFFFFFFL and brandAccent.hex)).toInt()
        if (style.getLayer(HEADING_CONE_FILL_LAYER) == null) {
            val fill = FillLayer(HEADING_CONE_FILL_LAYER, HEADING_CONE_SRC).withProperties(
                PropertyFactory.fillColor(accentInt),
                PropertyFactory.fillOpacity(0.14f),
            )
            val edge = LineLayer(HEADING_CONE_EDGE_LAYER, HEADING_CONE_SRC).withProperties(
                PropertyFactory.lineColor(accentInt),
                PropertyFactory.lineWidth(1.2f),
                PropertyFactory.lineOpacity(0.38f),
            )
            if (style.getLayer(RIDER_HALO_LAYER) != null) {
                style.addLayerBelow(fill, RIDER_HALO_LAYER)
                style.addLayerBelow(edge, RIDER_HALO_LAYER)
            } else {
                style.addLayer(fill)
                style.addLayer(edge)
            }
        } else {
            style.getLayer(HEADING_CONE_FILL_LAYER)?.setProperties(PropertyFactory.fillColor(accentInt))
            style.getLayer(HEADING_CONE_EDGE_LAYER)?.setProperties(PropertyFactory.lineColor(accentInt))
        }
    }

    // Concentric Tactical Distance Range Rings (500m / 1km / 2km) re-projected only on >=45m movement
    var lastRingsAnchor by remember { mutableStateOf<GeoPoint?>(null) }
    LaunchedEffect(loadedStyle, riderLocation, gpsLocked, styleOption, rangeRingsEnabled) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        if (!gpsLocked || !rangeRingsEnabled) {
            style.removeLayer(RANGE_RINGS_LAYER)
            style.removeSource(RANGE_RINGS_SRC)
            lastRingsAnchor = null
            return@LaunchedEffect
        }
        val prev = lastRingsAnchor
        val movedM = if (prev != null) {
            val dLat = (riderLocation.lat - prev.lat) * 111_320.0
            val dLng = (riderLocation.lng - prev.lng) * 111_320.0 * cos(Math.toRadians(riderLocation.lat))
            kotlin.math.sqrt(dLat * dLat + dLng * dLng)
        } else Double.MAX_VALUE
        if (movedM < 45.0 && style.getLayer(RANGE_RINGS_LAYER) != null) {
            return@LaunchedEffect
        }
        lastRingsAnchor = riderLocation
        val radii = listOf(500.0, 1000.0, 2000.0)
        val ringFeatures = radii.map { rad ->
            val pts = buildList {
                val segs = 28
                for (i in 0..segs) {
                    val p = projectAhead(riderLocation.lat, riderLocation.lng, ((360.0 * i) / segs).toFloat(), rad)
                    add(Point.fromLngLat(p.lng, p.lat))
                }
            }
            Feature.fromGeometry(LineString.fromLngLats(pts))
        }
        val fc = FeatureCollection.fromFeatures(ringFeatures)
        val src = style.getSourceAs<GeoJsonSource>(RANGE_RINGS_SRC)
        if (src != null) {
            src.setGeoJson(fc)
        } else {
            style.addSource(GeoJsonSource(RANGE_RINGS_SRC, fc))
        }
        val ringColor = if (styleOption == MapStyleOption.DAYLIGHT) {
            AndroidColor.parseColor("#334155")
        } else {
            AndroidColor.parseColor("#E2E8F0")
        }
        if (style.getLayer(RANGE_RINGS_LAYER) == null) {
            val layer = LineLayer(RANGE_RINGS_LAYER, RANGE_RINGS_SRC).withProperties(
                PropertyFactory.lineColor(ringColor),
                PropertyFactory.lineWidth(1.0f),
                PropertyFactory.lineOpacity(0.24f),
                PropertyFactory.lineDasharray(arrayOf(3f, 3f)),
            )
            if (style.getLayer(RIDER_HALO_LAYER) != null) {
                style.addLayerBelow(layer, RIDER_HALO_LAYER)
            } else {
                style.addLayer(layer)
            }
        } else {
            style.getLayer(RANGE_RINGS_LAYER)?.setProperties(PropertyFactory.lineColor(ringColor))
        }
    }

    // Turn Target Beacon GeoJSON setup (data-only: uploads strictly when turn coordinate changes!)
    LaunchedEffect(loadedStyle, nextTurnPoint) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        val pt = nextTurnPoint
        if (pt == null) {
            style.removeLayer(TURN_BEACON_CORE_LAYER)
            style.removeLayer(TURN_RIPPLE_LAYER)
            style.removeSource(TURN_RIPPLE_SRC)
            return@LaunchedEffect
        }
        val accentInt = (0xFF000000L or (0xFFFFFFL and latestBrandAccent.hex)).toInt()
        val feat = Feature.fromGeometry(Point.fromLngLat(pt.lng, pt.lat))
        val src = style.getSourceAs<GeoJsonSource>(TURN_RIPPLE_SRC)
        if (src != null) {
            src.setGeoJson(feat)
        } else {
            style.addSource(GeoJsonSource(TURN_RIPPLE_SRC, feat))
            val layer = CircleLayer(TURN_RIPPLE_LAYER, TURN_RIPPLE_SRC).withProperties(
                PropertyFactory.circleRadius(12f),
                PropertyFactory.circleColor(accentInt),
                PropertyFactory.circleOpacity(0.18f),
                PropertyFactory.circleStrokeWidth(2.5f),
                PropertyFactory.circleStrokeColor(AndroidColor.WHITE),
                PropertyFactory.circleStrokeOpacity(0.75f),
            )
            val core = CircleLayer(TURN_BEACON_CORE_LAYER, TURN_RIPPLE_SRC).withProperties(
                PropertyFactory.circleRadius(5.5f),
                PropertyFactory.circleColor(AndroidColor.WHITE),
                PropertyFactory.circleStrokeWidth(2f),
                PropertyFactory.circleStrokeColor(accentInt),
            )
            if (style.getLayer(RIDER_HALO_LAYER) != null) {
                style.addLayerBelow(layer, RIDER_HALO_LAYER)
                style.addLayerBelow(core, RIDER_HALO_LAYER)
            } else {
                style.addLayer(layer)
                style.addLayer(core)
            }
        }
    }

    // Destination Arrival Beacon & Route Curve / Hairpin Marker Dots (uploaded strictly once per route!)
    LaunchedEffect(loadedStyle, activeRoute) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect
        val route = activeRoute
        if (route == null || route.coordinates.size < 2) {
            style.removeLayer(DEST_CORE_LAYER)
            style.removeLayer(DEST_PULSE_LAYER)
            style.removeSource(DEST_BEACON_SRC)
            style.removeLayer(CURVE_MARKER_LAYER)
            style.removeSource(CURVE_MARKER_SRC)
            return@LaunchedEffect
        }
        val destPt = route.coordinates.last()
        val destFeat = Feature.fromGeometry(Point.fromLngLat(destPt.lng, destPt.lat))
        val dSrc = style.getSourceAs<GeoJsonSource>(DEST_BEACON_SRC)
        if (dSrc != null) {
            dSrc.setGeoJson(destFeat)
        } else {
            style.addSource(GeoJsonSource(DEST_BEACON_SRC, destFeat))
            val dPulse = CircleLayer(DEST_PULSE_LAYER, DEST_BEACON_SRC).withProperties(
                PropertyFactory.circleRadius(14f),
                PropertyFactory.circleColor(AndroidColor.parseColor("#10B981")),
                PropertyFactory.circleOpacity(0.18f),
                PropertyFactory.circleStrokeWidth(2.4f),
                PropertyFactory.circleStrokeColor(AndroidColor.WHITE),
                PropertyFactory.circleStrokeOpacity(0.75f),
            )
            val dCore = CircleLayer(DEST_CORE_LAYER, DEST_BEACON_SRC).withProperties(
                PropertyFactory.circleRadius(6.5f),
                PropertyFactory.circleColor(AndroidColor.parseColor("#10B981")),
                PropertyFactory.circleStrokeWidth(2.5f),
                PropertyFactory.circleStrokeColor(AndroidColor.WHITE),
            )
            if (style.getLayer(RIDER_HALO_LAYER) != null) {
                style.addLayerBelow(dPulse, RIDER_HALO_LAYER)
                style.addLayerBelow(dCore, RIDER_HALO_LAYER)
            } else {
                style.addLayer(dPulse)
                style.addLayer(dCore)
            }
        }

        // Precompute hairpin & sharp-curve warning markers strictly once per route
        val curveMarkers = CurveWarningHelper.detectAllMarkers(route.coordinates)
        if (curveMarkers.isNotEmpty()) {
            val curveFc = FeatureCollection.fromFeatures(
                curveMarkers.map { m ->
                    Feature.fromGeometry(Point.fromLngLat(m.point.lng, m.point.lat)).apply {
                        val isHairpin = m.severity == CurveSeverity.HAIRPIN
                        addStringProperty("color", if (isHairpin) "#EF4444" else "#F59E0B")
                        addNumberProperty("radius", if (isHairpin) 6.5 else 5.0)
                    }
                },
            )
            val cSrc = style.getSourceAs<GeoJsonSource>(CURVE_MARKER_SRC)
            if (cSrc != null) {
                cSrc.setGeoJson(curveFc)
            } else {
                style.addSource(GeoJsonSource(CURVE_MARKER_SRC, curveFc))
                val cLayer = CircleLayer(CURVE_MARKER_LAYER, CURVE_MARKER_SRC).withProperties(
                    PropertyFactory.circleRadius(org.maplibre.android.style.expressions.Expression.get("radius")),
                    PropertyFactory.circleColor(org.maplibre.android.style.expressions.Expression.toColor(org.maplibre.android.style.expressions.Expression.get("color"))),
                    PropertyFactory.circleStrokeWidth(1.6f),
                    PropertyFactory.circleStrokeColor(AndroidColor.WHITE),
                    PropertyFactory.circleOpacity(0.95f),
                )
                if (style.getLayer(RIDER_HALO_LAYER) != null) {
                    style.addLayerBelow(cLayer, RIDER_HALO_LAYER)
                } else {
                    style.addLayer(cLayer)
                }
            }
        } else {
            style.removeLayer(CURVE_MARKER_LAYER)
            style.removeSource(CURVE_MARKER_SRC)
        }
    }

    // AUTO-RECENTER by default on first real GPS fix (even while stationary!)
    LaunchedEffect(mapInstance, gpsLocked, riderLocation) {
        val map = mapInstance ?: return@LaunchedEffect
        if (!gpsLocked || hasInitialGpsCenter) return@LaunchedEffect
        hasInitialGpsCenter = true
        followUser = true
        val cam = CameraPosition.Builder()
            .target(LatLng(riderLocation.lat, riderLocation.lng))
            .zoom(computeSpeedZoom(riderSpeedKmh, nextTurnDistMeters))
            .bearing(if (orientationMode == MapOrientationMode.NORTH) 0.0 else riderBearingDeg.toDouble())
            .tilt(if (orientationMode == MapOrientationMode.AUTO) computeSpeedTilt(riderSpeedKmh, nextTurnDistMeters, perf.maxMapTiltDeg) else 0.0)
            .build()
        map.animateCamera(CameraUpdateFactory.newCameraPosition(cam), 780)
    }

    // Explicit Recenter button press or Compass orientation toggle
    LaunchedEffect(mapInstance, recenterNonce, orientationMode) {
        val map = mapInstance ?: return@LaunchedEffect
        if (recenterNonce == 0 && !hasInitialGpsCenter) return@LaunchedEffect
        followUser = true
        val targetZoom = computeSpeedZoom(riderSpeedKmh, nextTurnDistMeters)
        val targetTilt = if (orientationMode == MapOrientationMode.AUTO && riderSpeedKmh > 5f) {
            computeSpeedTilt(riderSpeedKmh, nextTurnDistMeters, perf.maxMapTiltDeg)
        } else 0.0
        val lookAheadM = if (orientationMode == MapOrientationMode.AUTO && riderSpeedKmh > 5f) {
            computeLookAheadMeters(riderSpeedKmh, activeRoute != null)
        } else 0.0
        val targetPt = if (lookAheadM > 0.0) projectAhead(riderLocation.lat, riderLocation.lng, riderBearingDeg, lookAheadM) else riderLocation
        val cam = CameraPosition.Builder()
            .target(LatLng(targetPt.lat, targetPt.lng))
            .zoom(targetZoom)
            .bearing(if (orientationMode == MapOrientationMode.NORTH) 0.0 else riderBearingDeg.toDouble())
            .tilt(targetTilt)
            .build()
        map.animateCamera(CameraUpdateFactory.newCameraPosition(cam), 520)
    }

    // Dynamic speed-dependent camera follow synchronized with marker animation for rock-solid center pin
    LaunchedEffect(mapInstance, riderLocation, stableBearing, orientationMode, riderSpeedKmh, activeRoute, nextTurnDistMeters, followUser) {
        val map = mapInstance ?: return@LaunchedEffect
        if (!followUser || !gpsLocked || !hasInitialGpsCenter) return@LaunchedEffect
        val curTarget = map.cameraPosition.target
        val driftM = if (curTarget != null) {
            val dLat = (riderLocation.lat - curTarget.latitude) * 111_320.0
            val dLng = (riderLocation.lng - curTarget.longitude) * 111_320.0 * cos(Math.toRadians(riderLocation.lat))
            kotlin.math.sqrt(dLat * dLat + dLng * dLng)
        } else Double.MAX_VALUE
        val isAuto = orientationMode == MapOrientationMode.AUTO
        val targetBearing = if (isAuto) stableBearing.toDouble() else 0.0
        val brgChanged = lastAppliedBearing.isNaN() || abs(shortestAngleDelta(lastAppliedBearing, targetBearing.toFloat())) >= 2.5f
        val driftThreshold = if (riderSpeedKmh > 3f) 3.0 else 6.0
        if (driftM < driftThreshold && !brgChanged && nextTurnDistMeters == null) return@LaunchedEffect
        lastAppliedBearing = targetBearing.toFloat()

        val targetZoom = computeSpeedZoom(riderSpeedKmh, nextTurnDistMeters)
        val targetTilt = if (isAuto && riderSpeedKmh > 6f) computeSpeedTilt(riderSpeedKmh, nextTurnDistMeters, perf.maxMapTiltDeg) else 0.0
        val lookAheadM = if (isAuto && riderSpeedKmh > 8f) computeLookAheadMeters(riderSpeedKmh, activeRoute != null) else 0.0
        val targetPt = if (lookAheadM > 0.0) projectAhead(riderLocation.lat, riderLocation.lng, stableBearing, lookAheadM) else riderLocation

        val cam = CameraPosition.Builder()
            .target(LatLng(targetPt.lat, targetPt.lng))
            .zoom(targetZoom)
            .bearing(targetBearing)
            .tilt(targetTilt)
            .build()
        map.easeCamera(CameraUpdateFactory.newCameraPosition(cam), if (driftM > 120.0) 320 else 420)
    }

    AndroidView(
        modifier = modifier,
        factory = {
            mapView.apply {
                addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                    val map = mapInstance ?: return@addOnLayoutChangeListener
                    if (width > 0 && height > 0) {
                        val p = latestContentPadding
                        val l = (width * p.leftFrac.coerceIn(0f, 0.45f)).toInt()
                        val t = (height * p.topFrac.coerceIn(0f, 0.45f)).toInt()
                        val r = (width * p.rightFrac.coerceIn(0f, 0.45f)).toInt()
                        val b = (height * p.bottomFrac.coerceIn(0f, 0.45f)).toInt()
                        val key = "$l,$t,$r,$b"
                        if (key != lastAppliedPadKey) {
                            lastAppliedPadKey = key
                            @Suppress("DEPRECATION")
                            map.setPadding(l, t, r, b)
                        }
                    }
                }
                getMapAsync { map ->
                    map.uiSettings.isAttributionEnabled = false
                    map.uiSettings.isLogoEnabled = false
                    map.uiSettings.isCompassEnabled = false
                    if (width > 0 && height > 0) {
                        val p = latestContentPadding
                        val l = (width * p.leftFrac.coerceIn(0f, 0.45f)).toInt()
                        val t = (height * p.topFrac.coerceIn(0f, 0.45f)).toInt()
                        val r = (width * p.rightFrac.coerceIn(0f, 0.45f)).toInt()
                        val b = (height * p.bottomFrac.coerceIn(0f, 0.45f)).toInt()
                        lastAppliedPadKey = "$l,$t,$r,$b"
                        @Suppress("DEPRECATION")
                        map.setPadding(l, t, r, b)
                    }
                    map.addOnCameraMoveStartedListener { reason ->
                        if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                            followUser = false
                            panTimeoutNonce += 1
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

/**
 * Smooth speed-dependent Auto-Zoom with sharp turn/junction focus:
 * - Wide highway preview at high speed (z=13.0)
 * - Tight city cruising (z=16.2)
 * - Progressive +1.9 zoom boost approaching turns (<350m), capped at z=17.8 for crystal-clear exits
 */
private fun computeSpeedZoom(speedKmh: Float, nextTurnDistMeters: Int?): Double {
    val s = speedKmh.coerceIn(0f, 140f)
    val baseZoom = when {
        s <= 10f -> 16.6
        s <= 40f -> 16.6 - ((s - 10f) / 30f) * 1.1
        s <= 80f -> 15.5 - ((s - 40f) / 40f) * 1.2
        else -> 14.3 - ((s - 80f) / 60f) * 1.1
    }
    val turnBoost = when {
        nextTurnDistMeters == null || nextTurnDistMeters <= 0 -> 0.0
        nextTurnDistMeters <= 90 -> 1.9
        nextTurnDistMeters <= 350 -> ((350 - nextTurnDistMeters) / 260.0) * 1.9
        else -> 0.0
    }
    return (baseZoom + turnBoost).coerceIn(13.2, 18.0)
}

/**
 * Dynamic 3D chase-cam pitch: flat stopped -> up to 52° perspective lookahead on highways (capped by perf tier).
 * Smoothly flattens toward top-down approaching junctions (<250m) so cross-streets read clearly.
 */
private fun computeSpeedTilt(speedKmh: Float, nextTurnDistMeters: Int?, maxTiltDeg: Double): Double {
    val s = speedKmh.coerceIn(0f, 130f)
    val baseTilt = when {
        s <= 5f -> 0.0
        s <= 30f -> ((s - 5f) / 25f) * 26.0
        s <= 70f -> 26.0 + ((s - 30f) / 40f) * 16.0
        else -> 42.0 + ((s - 70f) / 60f) * 10.0
    }.coerceAtMost(maxTiltDeg)
    return if (nextTurnDistMeters != null && nextTurnDistMeters in 1..250) {
        val flattenFrac = (1.0 - nextTurnDistMeters / 250.0).coerceIn(0.0, 1.0)
        (baseTilt - (flattenFrac * 20.0)).coerceAtLeast(12.0)
    } else baseTilt
}

/** Forward look-ahead distance in meters so ~72% of viewport shows road ahead. */
private fun computeLookAheadMeters(speedKmh: Float, hasActiveRoute: Boolean): Double {
    if (speedKmh <= 6f) return 0.0
    val frac = ((speedKmh - 6f) / 110f).coerceIn(0f, 1f)
    val maxDist = if (hasActiveRoute) 310.0 else 230.0
    return frac * maxDist
}

/** Projects a lat/lng point forward along bearingDeg by distanceMeters on Earth sphere. */
private fun projectAhead(lat: Double, lng: Double, bearingDeg: Float, distanceMeters: Double): GeoPoint {
    val earthRadiusM = 6371000.0
    val angDist = distanceMeters / earthRadiusM
    val brgRad = Math.toRadians(bearingDeg.toDouble())
    val lat1 = Math.toRadians(lat)
    val lng1 = Math.toRadians(lng)

    val lat2 = asin(sin(lat1) * cos(angDist) + cos(lat1) * sin(angDist) * cos(brgRad))
    val lng2 = lng1 + atan2(
        sin(brgRad) * sin(angDist) * cos(lat1),
        cos(angDist) - sin(lat1) * sin(lat2)
    )
    return GeoPoint(Math.toDegrees(lat2), Math.toDegrees(lng2))
}

private const val ROUTE_AHEAD_SRC = "redline-route-ahead-src"
private const val ROUTE_GLOW_LAYER = "redline-route-glow"
private const val ROUTE_CORE_LAYER = "redline-route-core"
private const val ROUTE_COMET_SRC = "redline-route-comet-src"
private const val ROUTE_COMET_LAYER = "redline-route-comet"
private const val ROUTE_CHEVRON_SRC = "redline-route-chevron-src"
private const val ROUTE_CHEVRON_LAYER = "redline-route-chevron"
private const val ROUTE_CHEVRON_ICON_ID = "redline-route-chevron-icon"
private const val TURN_RIPPLE_SRC = "redline-turn-ripple-src"
private const val TURN_RIPPLE_LAYER = "redline-turn-ripple"
private const val TURN_BEACON_CORE_LAYER = "redline-turn-beacon-core"
private const val SPEED_TRAIL_SRC = "redline-speed-trail-src"
private const val SPEED_TRAIL_GLOW_LAYER = "redline-speed-trail-glow"
private const val SPEED_TRAIL_CORE_LAYER = "redline-speed-trail-core"
private const val RADAR_PULSE_LAYER = "redline-radar-pulse"
private const val ALERT_SONAR_SRC = "redline-alert-sonar-src"
private const val ALERT_SONAR_LAYER = "redline-alert-sonar"
private const val HEADING_CONE_SRC = "redline-heading-cone-src"
private const val HEADING_CONE_FILL_LAYER = "redline-heading-cone-fill"
private const val HEADING_CONE_EDGE_LAYER = "redline-heading-cone-edge"
private const val RANGE_RINGS_SRC = "redline-range-rings-src"
private const val RANGE_RINGS_LAYER = "redline-range-rings"
private const val ROUTE_DONE_SRC = "redline-route-done-src"
private const val ROUTE_DONE_LAYER = "redline-route-done"
private const val TRAFFIC_SRC = "redline-traffic-src"
private const val TRAFFIC_LAYER = "redline-traffic-layer"
private const val HAZARD_SRC = "redline-hazard-src"
private const val HAZARD_LAYER = "redline-hazard-layer"
private const val PARKING_SRC = "redline-parking-src"
private const val PARKING_LAYER = "redline-parking-layer"
private const val CAM_SRC = "redline-cam-src"
private const val CAM_LAYER = "redline-cam-layer"
private const val TOLL_SRC = "redline-toll-src"
private const val TOLL_LAYER = "redline-toll-layer"
private const val FUEL_SRC = "redline-fuel-src"
private const val FUEL_LAYER = "redline-fuel-layer"
private const val BREAKER_SRC = "redline-breaker-src"
private const val BREAKER_LAYER = "redline-breaker-layer"
private const val CURVE_MARKER_SRC = "redline-curve-marker-src"
private const val CURVE_MARKER_LAYER = "redline-curve-marker-layer"
private const val DEST_BEACON_SRC = "redline-dest-beacon-src"
private const val DEST_PULSE_LAYER = "redline-dest-pulse-layer"
private const val DEST_CORE_LAYER = "redline-dest-core-layer"
private const val RIDER_SRC = "redline-rider-src"
private const val RIDER_HALO_LAYER = "redline-rider-halo"
private const val RIDER_LAYER = "redline-rider-layer"
private const val RIDER_ICON_ID = "redline-rider-icon"

/**
 * Lightweight zero-allocation atmospheric edge tint reacting to real local time of day:
 * - Sunrise / Sunset golden hour: gentle warm amber horizon glow
 * - Evening / Night: subtle deep indigo atmospheric vignette
 * - Midday: completely transparent (zero pixel cost)
 */
@Composable
internal fun MapTimeOfDayAtmosphereOverlay(modifier: Modifier = Modifier) {
    val hourMin = remember {
        val cal = Calendar.getInstance()
        cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }
    val edgeColor = remember(hourMin) {
        when {
            hourMin in 345..450 || hourMin in 1035..1140 -> Color(0xFFF59E0B).copy(alpha = 0.14f) // Dawn / Golden dusk
            hourMin in 1141..1439 || hourMin in 0..344 -> Color(0xFF1E1B4B).copy(alpha = 0.18f) // Twilight / Night
            else -> Color.Transparent
        }
    }
    if (edgeColor == Color.Transparent) return
    ComposeCanvas(modifier = modifier) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(edgeColor, Color.Transparent, Color.Transparent, edgeColor.copy(alpha = edgeColor.alpha * 0.55f)),
            ),
        )
    }
}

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
        style.removeLayer(ROUTE_COMET_LAYER)
        style.removeSource(ROUTE_COMET_SRC)
        style.removeLayer(TURN_RIPPLE_LAYER)
        style.removeSource(TURN_RIPPLE_SRC)
        style.removeLayer(ROUTE_CORE_LAYER)
        style.removeLayer(ROUTE_GLOW_LAYER)
        style.removeLayer(ROUTE_DONE_LAYER)
        style.removeLayer(ROUTE_CHEVRON_LAYER)
        style.removeSource(ROUTE_AHEAD_SRC)
        style.removeSource(ROUTE_DONE_SRC)
        style.removeSource(ROUTE_CHEVRON_SRC)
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

/** Smooth green (slow) -> amber (cruise) -> red (fast) gradient color for the active route line. */
private fun computeSpeedRouteColor(speedKmh: Float, limitKmh: Int): Int {
    val safeLimit = limitKmh.coerceAtLeast(40).toFloat()
    val ratio = (speedKmh / safeLimit).coerceIn(0f, 1.15f)
    val green = AndroidColor.rgb(34, 197, 94)
    val amber = AndroidColor.rgb(245, 158, 11)
    val red = AndroidColor.rgb(239, 68, 68)
    return if (ratio <= 0.65f) {
        blendColors(green, amber, ratio / 0.65f)
    } else {
        blendColors(amber, red, ((ratio - 0.65f) / 0.40f).coerceIn(0f, 1f))
    }
}

private fun blendColors(from: Int, to: Int, fraction: Float): Int {
    val f = fraction.coerceIn(0f, 1f)
    val r = (AndroidColor.red(from) + (AndroidColor.red(to) - AndroidColor.red(from)) * f).toInt()
    val g = (AndroidColor.green(from) + (AndroidColor.green(to) - AndroidColor.green(from)) * f).toInt()
    val b = (AndroidColor.blue(from) + (AndroidColor.blue(to) - AndroidColor.blue(from)) * f).toInt()
    return AndroidColor.rgb(r, g, b)
}

private fun segmentBearingDeg(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
    val dLng = Math.toRadians(lng2 - lng1)
    val rLat1 = Math.toRadians(lat1)
    val rLat2 = Math.toRadians(lat2)
    val y = sin(dLng) * cos(rLat2)
    val x = cos(rLat1) * sin(rLat2) - sin(rLat1) * cos(rLat2) * cos(dLng)
    return ((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0).toFloat()
}

/** Draws a crisp upward-pointing white chevron with subtle dark halo for route flow indication. */
private fun createRouteChevronBitmap(): Bitmap {
    val size = 48
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val path = android.graphics.Path().apply {
        moveTo(size * 0.22f, size * 0.66f)
        lineTo(size * 0.50f, size * 0.28f)
        lineTo(size * 0.78f, size * 0.66f)
    }
    val shadow = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 9f
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
        color = AndroidColor.argb(145, 0, 0, 0)
    }
    val stroke = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 5f
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
        color = AndroidColor.WHITE
    }
    canvas.drawPath(path, shadow)
    canvas.drawPath(path, stroke)
    return bmp
}

private fun applyPinsOverlay(
    style: Style,
    hazardPins: List<HazardPinEntity>,
    parkingPin: ParkingPinEntity?,
    roadAlertNodes: List<RoadAlertNode>,
    fuelStops: List<FuelStop>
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

    val cameras = roadAlertNodes.filter { it.kind == RoadAlertKind.SPEED_CAMERA }
    if (cameras.isNotEmpty()) {
        val feats = FeatureCollection.fromFeatures(
            cameras.map { Feature.fromGeometry(Point.fromLngLat(it.lng, it.lat)) }
        )
        val existing = style.getSourceAs<GeoJsonSource>(CAM_SRC)
        if (existing != null) {
            existing.setGeoJson(feats)
        } else {
            style.addSource(GeoJsonSource(CAM_SRC, feats))
            style.addLayer(
                CircleLayer(CAM_LAYER, CAM_SRC).withProperties(
                    PropertyFactory.circleRadius(7f),
                    PropertyFactory.circleColor(AndroidColor.parseColor("#EF4444")),
                    PropertyFactory.circleStrokeWidth(2f),
                    PropertyFactory.circleStrokeColor(AndroidColor.WHITE)
                )
            )
        }
    } else {
        style.removeLayer(CAM_LAYER)
        style.removeSource(CAM_SRC)
    }

    val tolls = roadAlertNodes.filter { it.kind == RoadAlertKind.TOLL_PLAZA }
    if (tolls.isNotEmpty()) {
        val feats = FeatureCollection.fromFeatures(
            tolls.map { Feature.fromGeometry(Point.fromLngLat(it.lng, it.lat)) }
        )
        val existing = style.getSourceAs<GeoJsonSource>(TOLL_SRC)
        if (existing != null) {
            existing.setGeoJson(feats)
        } else {
            style.addSource(GeoJsonSource(TOLL_SRC, feats))
            style.addLayer(
                CircleLayer(TOLL_LAYER, TOLL_SRC).withProperties(
                    PropertyFactory.circleRadius(7f),
                    PropertyFactory.circleColor(AndroidColor.parseColor("#A855F7")),
                    PropertyFactory.circleStrokeWidth(2f),
                    PropertyFactory.circleStrokeColor(AndroidColor.WHITE)
                )
            )
        }
    } else {
        style.removeLayer(TOLL_LAYER)
        style.removeSource(TOLL_SRC)
    }

    if (fuelStops.isNotEmpty()) {
        val feats = FeatureCollection.fromFeatures(
            fuelStops.map { Feature.fromGeometry(Point.fromLngLat(it.point.lng, it.point.lat)) }
        )
        val existing = style.getSourceAs<GeoJsonSource>(FUEL_SRC)
        if (existing != null) {
            existing.setGeoJson(feats)
        } else {
            style.addSource(GeoJsonSource(FUEL_SRC, feats))
            style.addLayer(
                CircleLayer(FUEL_LAYER, FUEL_SRC).withProperties(
                    PropertyFactory.circleRadius(8.5f),
                    PropertyFactory.circleColor(AndroidColor.parseColor("#10B981")),
                    PropertyFactory.circleStrokeWidth(2.2f),
                    PropertyFactory.circleStrokeColor(AndroidColor.WHITE)
                )
            )
        }
    } else {
        style.removeLayer(FUEL_LAYER)
        style.removeSource(FUEL_SRC)
    }

    val breakers = roadAlertNodes.filter { it.kind == RoadAlertKind.SPEED_BREAKER }
    if (breakers.isNotEmpty()) {
        val feats = FeatureCollection.fromFeatures(
            breakers.map { Feature.fromGeometry(Point.fromLngLat(it.lng, it.lat)) }
        )
        val existing = style.getSourceAs<GeoJsonSource>(BREAKER_SRC)
        if (existing != null) {
            existing.setGeoJson(feats)
        } else {
            style.addSource(GeoJsonSource(BREAKER_SRC, feats))
            style.addLayer(
                CircleLayer(BREAKER_LAYER, BREAKER_SRC).withProperties(
                    PropertyFactory.circleRadius(5.5f),
                    PropertyFactory.circleColor(AndroidColor.parseColor("#38BDF8")),
                    PropertyFactory.circleStrokeWidth(1.6f),
                    PropertyFactory.circleStrokeColor(AndroidColor.WHITE)
                )
            )
        }
    } else {
        style.removeLayer(BREAKER_LAYER)
        style.removeSource(BREAKER_SRC)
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
                PropertyFactory.iconSize(0.68f),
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

internal fun createRiderMarkerBitmap(style: RiderMarkerStyle, accentColor: Int): Bitmap {
    val size = 128
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = size / 2f
    val cy = size / 2f

    val r = AndroidColor.red(accentColor)
    val g = AndroidColor.green(accentColor)
    val b = AndroidColor.blue(accentColor)
    val darker = AndroidColor.rgb((r * 0.58f).toInt(), (g * 0.58f).toInt(), (b * 0.58f).toInt())
    val brighter = AndroidColor.rgb(
        (r + (255 - r) * 0.36f).toInt().coerceAtMost(255),
        (g + (255 - g) * 0.36f).toInt().coerceAtMost(255),
        (b + (255 - b) * 0.36f).toInt().coerceAtMost(255),
    )

    // Soft outer glow halo + subtle grounded drop shadow for crisp Daylight & Satellite contrast
    val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(68, r, g, b)
    }
    canvas.drawCircle(cx, cy + 2f, 47f, halo)
    val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(120, 6, 10, 18)
    }
    canvas.drawCircle(cx, cy + 4f, 36f, shadow)

    val bodyShader = android.graphics.LinearGradient(
        cx, 16f, cx, size - 16f,
        intArrayOf(brighter, accentColor, darker),
        floatArrayOf(0f, 0.55f, 1f),
        android.graphics.Shader.TileMode.CLAMP,
    )
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = bodyShader
        this.style = Paint.Style.FILL
    }
    val outerRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#0B0F17")
        this.style = Paint.Style.STROKE
        strokeWidth = 7f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    val whiteStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        this.style = Paint.Style.STROKE
        strokeWidth = 3.4f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    val tire = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#111318") }
    val darkTrim = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#1E293B") }
    val headlampGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.argb(130, 255, 250, 220) }
    val headlamp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
    val tailGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#FF3B30") }
    val glass = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.argb(185, 186, 230, 253) }

    when (style) {
        RiderMarkerStyle.DELTA -> {
            val path = Path().apply {
                moveTo(cx, 16f)
                lineTo(cx + 35f, size - 24f)
                lineTo(cx, size - 44f)
                lineTo(cx - 35f, size - 24f)
                close()
            }
            canvas.drawPath(path, outerRim)
            canvas.drawPath(path, fill)
            canvas.drawPath(path, whiteStroke)
            val spine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.argb(165, 255, 255, 255)
                strokeWidth = 2.8f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(cx, 22f, cx, size - 47f, spine)
            canvas.drawCircle(cx, size - 40f, 3.8f, tailGlow)
        }
        RiderMarkerStyle.SPORTBIKE -> {
            canvas.drawCircle(cx, 22f, 11f, headlampGlow)
            canvas.drawRoundRect(cx - 9f, 16f, cx + 9f, 40f, 6f, 6f, tire)
            canvas.drawRoundRect(cx - 11f, 82f, cx + 11f, 110f, 6f, 6f, tire)
            // Twin rear exhaust tips
            canvas.drawRoundRect(cx - 15f, 84f, cx - 10f, 102f, 3f, 3f, darkTrim)
            canvas.drawRoundRect(cx + 10f, 84f, cx + 15f, 102f, 3f, 3f, darkTrim)
            val fairing = Path().apply {
                moveTo(cx, 22f)
                lineTo(cx + 24f, 46f)
                lineTo(cx + 18f, 84f)
                lineTo(cx, 100f)
                lineTo(cx - 18f, 84f)
                lineTo(cx - 24f, 46f)
                close()
            }
            canvas.drawPath(fairing, outerRim)
            canvas.drawPath(fairing, fill)
            canvas.drawPath(fairing, whiteStroke)
            // Aero windscreen & clip-on bars
            val screen = Path().apply {
                moveTo(cx, 28f)
                quadTo(cx + 11f, 38f, cx + 9f, 46f)
                quadTo(cx, 42f, cx - 9f, 46f)
                quadTo(cx - 11f, 38f, cx, 28f)
                close()
            }
            canvas.drawPath(screen, glass)
            canvas.drawLine(cx - 28f, 46f, cx + 28f, 46f, outerRim)
            canvas.drawLine(cx - 28f, 46f, cx + 28f, 46f, whiteStroke)
            canvas.drawRoundRect(cx - 8f, 64f, cx + 8f, 86f, 5f, 5f, darkTrim) // seat
            canvas.drawCircle(cx, 23f, 3.6f, headlamp)
            canvas.drawRect(cx - 6f, 97f, cx + 6f, 101f, tailGlow)
        }
        RiderMarkerStyle.NAKED -> {
            canvas.drawCircle(cx, 26f, 11f, headlampGlow)
            canvas.drawRoundRect(cx - 9f, 20f, cx + 9f, 44f, 6f, 6f, tire)
            canvas.drawRoundRect(cx - 11f, 82f, cx + 11f, 108f, 6f, 6f, tire)
            // Wide streetfighter handlebars & bar-end mirrors
            canvas.drawLine(cx - 38f, 42f, cx + 38f, 42f, outerRim)
            canvas.drawLine(cx - 38f, 42f, cx + 38f, 42f, whiteStroke)
            canvas.drawCircle(cx - 39f, 42f, 3.5f, darkTrim)
            canvas.drawCircle(cx + 39f, 42f, 3.5f, darkTrim)
            val tank = Path().apply {
                moveTo(cx, 38f)
                lineTo(cx + 21f, 54f)
                lineTo(cx + 12f, 84f)
                lineTo(cx, 96f)
                lineTo(cx - 12f, 84f)
                lineTo(cx - 21f, 54f)
                close()
            }
            canvas.drawPath(tank, outerRim)
            canvas.drawPath(tank, fill)
            canvas.drawPath(tank, whiteStroke)
            canvas.drawRoundRect(cx - 7f, 66f, cx + 7f, 84f, 4f, 4f, darkTrim)
            canvas.drawCircle(cx, 33f, 4.5f, headlamp)
            canvas.drawRect(cx - 5f, 94f, cx + 5f, 98f, tailGlow)
        }
        RiderMarkerStyle.HELMET -> {
            val shell = Path().apply {
                moveTo(cx, 18f)
                quadTo(cx + 35f, 28f, cx + 32f, 66f)
                quadTo(cx + 28f, 102f, cx, 110f)
                quadTo(cx - 28f, 102f, cx - 32f, 66f)
                quadTo(cx - 35f, 28f, cx, 18f)
                close()
            }
            canvas.drawPath(shell, outerRim)
            canvas.drawPath(shell, fill)
            canvas.drawPath(shell, whiteStroke)
            // Dark curved racing visor + specular reflection glint
            val visor = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#0B0F17") }
            val visorPath = Path().apply {
                moveTo(cx - 24f, 40f)
                quadTo(cx, 25f, cx + 24f, 40f)
                quadTo(cx + 18f, 54f, cx, 49f)
                quadTo(cx - 18f, 54f, cx - 24f, 40f)
                close()
            }
            canvas.drawPath(visorPath, visor)
            val glint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.argb(135, 255, 255, 255)
                this.style = Paint.Style.STROKE
                strokeWidth = 3f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(cx - 16f, 38f, cx - 4f, 33f, glint)
            // Aero center spine & rear spoiler
            canvas.drawLine(cx, 58f, cx, 100f, whiteStroke)
            canvas.drawRoundRect(cx - 14f, 94f, cx + 14f, 102f, 4f, 4f, darkTrim)
        }
        RiderMarkerStyle.ADV -> {
            // Adventure Tourer with wide aluminum side panniers, tall rally screen, beak & aux fog lamps
            canvas.drawCircle(cx, 22f, 11f, headlampGlow)
            canvas.drawCircle(cx - 18f, 38f, 6f, headlampGlow)
            canvas.drawCircle(cx + 18f, 38f, 6f, headlampGlow)
            canvas.drawRoundRect(cx - 9f, 14f, cx + 9f, 40f, 6f, 6f, tire)
            canvas.drawRoundRect(cx - 11f, 84f, cx + 11f, 112f, 6f, 6f, tire)
            // Wide aluminum panniers (left & right boxes)
            val pannierPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#CBD5E1") }
            canvas.drawRoundRect(cx - 33f, 68f, cx - 15f, 102f, 4f, 4f, outerRim)
            canvas.drawRoundRect(cx - 33f, 68f, cx - 15f, 102f, 4f, 4f, pannierPaint)
            canvas.drawRoundRect(cx + 15f, 68f, cx + 33f, 102f, 4f, 4f, outerRim)
            canvas.drawRoundRect(cx + 15f, 68f, cx + 33f, 102f, 4f, 4f, pannierPaint)
            // Wide upright ADV handlebars & handguards
            canvas.drawLine(cx - 36f, 40f, cx + 36f, 40f, outerRim)
            canvas.drawLine(cx - 36f, 40f, cx + 36f, 40f, whiteStroke)
            val body = Path().apply {
                moveTo(cx, 18f)
                lineTo(cx + 18f, 42f)
                lineTo(cx + 15f, 88f)
                lineTo(cx, 98f)
                lineTo(cx - 15f, 88f)
                lineTo(cx - 18f, 42f)
                close()
            }
            canvas.drawPath(body, outerRim)
            canvas.drawPath(body, fill)
            canvas.drawPath(body, whiteStroke)
            // Tall rally windscreen
            canvas.drawRoundRect(cx - 10f, 28f, cx + 10f, 45f, 6f, 6f, glass)
            canvas.drawRoundRect(cx - 8f, 60f, cx + 8f, 88f, 4f, 4f, darkTrim)
            // Aux fog lamps + main headlight + tail
            canvas.drawCircle(cx - 18f, 38f, 3f, headlamp)
            canvas.drawCircle(cx + 18f, 38f, 3f, headlamp)
            canvas.drawCircle(cx, 22f, 3.6f, headlamp)
            canvas.drawRect(cx - 6f, 95f, cx + 6f, 99f, tailGlow)
        }
        RiderMarkerStyle.CAFE_RACER -> {
            // Classic Cafe Racer: round glowing headlamp, swept clip-ons, knee-indent tank, hump tail cowl
            val warmGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.argb(140, 251, 191, 36) }
            canvas.drawCircle(cx, 24f, 13f, warmGlow)
            canvas.drawRoundRect(cx - 8f, 18f, cx + 8f, 42f, 6f, 6f, tire)
            canvas.drawRoundRect(cx - 10f, 82f, cx + 10f, 110f, 6f, 6f, tire)
            // Twin swept stubby exhaust pipes
            canvas.drawRoundRect(cx - 16f, 70f, cx - 11f, 98f, 3f, 3f, darkTrim)
            canvas.drawRoundRect(cx + 11f, 70f, cx + 16f, 98f, 3f, 3f, darkTrim)
            // Swept-back clip-ons
            canvas.drawLine(cx - 26f, 46f, cx - 8f, 36f, outerRim)
            canvas.drawLine(cx + 26f, 46f, cx + 8f, 36f, outerRim)
            canvas.drawLine(cx - 26f, 46f, cx - 8f, 36f, whiteStroke)
            canvas.drawLine(cx + 26f, 46f, cx + 8f, 36f, whiteStroke)
            // Classic sculpted tank + rounded hump tail cowl
            val tankAndCowl = Path().apply {
                moveTo(cx, 32f)
                quadTo(cx + 20f, 40f, cx + 14f, 62f)
                quadTo(cx + 12f, 76f, cx + 11f, 88f)
                quadTo(cx, 100f, cx - 11f, 88f)
                quadTo(cx - 12f, 76f, cx - 14f, 62f)
                quadTo(cx - 20f, 40f, cx, 32f)
                close()
            }
            canvas.drawPath(tankAndCowl, outerRim)
            canvas.drawPath(tankAndCowl, fill)
            canvas.drawPath(tankAndCowl, whiteStroke)
            // Vintage leather seat pad + white racing stripe
            canvas.drawRoundRect(cx - 8f, 64f, cx + 8f, 80f, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#78350F") })
            canvas.drawLine(cx, 36f, cx, 60f, whiteStroke)
            // Classic round headlamp
            canvas.drawCircle(cx, 25f, 6.5f, outerRim)
            canvas.drawCircle(cx, 25f, 6f, headlamp)
            canvas.drawCircle(cx, 96f, 3f, tailGlow)
        }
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

internal fun buildStyleJson(option: MapStyleOption, highDpi: Boolean = true): String {
    val mtKey = BuildConfig.MAPTILER_API_KEY
    val bgColor = when (option) {
        MapStyleOption.STEALTH -> "#090B10"
        MapStyleOption.TERRAIN -> "#0C1C14"
        MapStyleOption.SATELLITE -> "#12231B"
        MapStyleOption.DAYLIGHT -> "#EEF1F5"
    }
    // Use 4x sharper MapTiler @2x HiDPI retina tiles on mid/high-end devices; 1x on low-RAM phones
    val dpiSuffix = if (highDpi) "@2x" else ""
    val (tileUrls, maxZoom) = if (mtKey.isNotBlank()) {
        when (option) {
            MapStyleOption.STEALTH -> listOf("https://api.maptiler.com/maps/streets-v2-dark/256/{z}/{x}/{y}$dpiSuffix.png?key=$mtKey") to 18
            MapStyleOption.TERRAIN -> listOf("https://api.maptiler.com/maps/topo-v2/256/{z}/{x}/{y}$dpiSuffix.png?key=$mtKey") to 18
            MapStyleOption.SATELLITE -> listOf("https://api.maptiler.com/maps/hybrid/256/{z}/{x}/{y}$dpiSuffix.jpg?key=$mtKey") to 18
            MapStyleOption.DAYLIGHT -> listOf("https://api.maptiler.com/maps/streets-v2/256/{z}/{x}/{y}$dpiSuffix.png?key=$mtKey") to 18
        }
    } else {
        when (option) {
            // Esri Dark Gray Base stops at z=16 (z=17 returns blank "Map data not yet available" tiles)
            MapStyleOption.STEALTH -> listOf(
                "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/{z}/{y}/{x}"
            ) to 16
            // Multi-subdomain OpenTopoMap avoids single-host throttling; caps cleanly at z=17
            MapStyleOption.TERRAIN -> listOf(
                "https://a.tile.opentopomap.org/{z}/{x}/{y}.png",
                "https://b.tile.opentopomap.org/{z}/{x}/{y}.png",
                "https://c.tile.opentopomap.org/{z}/{x}/{y}.png"
            ) to 17
            MapStyleOption.SATELLITE -> listOf(
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"
            ) to 17
            MapStyleOption.DAYLIGHT -> listOf(
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/{z}/{y}/{x}"
            ) to 18
        }
    }
    val tilesJson = tileUrls.joinToString(",") { "\"$it\"" }
    return """
        {
          "version": 8,
          "sources": {
            "base": {
              "type": "raster",
              "tiles": [$tilesJson],
              "tileSize": 256,
              "minzoom": 0,
              "maxzoom": $maxZoom
            }
          },
          "layers": [
            { "id": "bg", "type": "background", "paint": { "background-color": "$bgColor" } },
            { "id": "base-layer", "type": "raster", "source": "base", "paint": { "raster-fade-duration": 180 } }
          ]
        }
    """.trimIndent()
}
