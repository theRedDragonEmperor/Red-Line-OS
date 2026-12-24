package com.redline.os.feature.navigation

import android.content.Context
import android.util.Log
import com.redline.os.core.model.MapStyleOption
import com.redline.os.core.util.DevicePerfProfile
import org.maplibre.android.MapLibre
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import kotlin.math.abs

/**
 * Lightweight background route-corridor map tile pre-cacher using MapLibre's built-in
 * OfflineManager. Pre-caches tiles around the active route bounding box (capped at zoom 13.5
 * and 1.8° span) so ghat/highway signal drops still show crisp map roads instead of blanks.
 */
object OfflineRouteTileCache {

    private const val TAG = "RedLineOfflineMap"
    private const val MAX_REGIONS_KEPT = 3

    fun cacheRouteCorridor(
        context: Context,
        coordinates: List<GeoPoint>,
        styleOption: MapStyleOption,
        routeLabel: String,
        onStatus: ((String) -> Unit)? = null
    ) {
        if (coordinates.size < 2) return
        val minLat = coordinates.minOf { it.lat }
        val maxLat = coordinates.maxOf { it.lat }
        val minLng = coordinates.minOf { it.lng }
        val maxLng = coordinates.maxOf { it.lng }
        val latSpan = abs(maxLat - minLat)
        val lngSpan = abs(maxLng - minLng)
        // Skip absurdly large cross-country routes to avoid blowing up tile quotas or disk
        if (latSpan > 1.8 || lngSpan > 1.8) return

        val pad = 0.025 // ~2.5 km corridor buffer around route
        runCatching {
            MapLibre.getInstance(context)
            val perf = DevicePerfProfile.of(context)
            val mgr = OfflineManager.getInstance(context)
            val bounds = LatLngBounds.Builder()
                .include(LatLng((minLat - pad).coerceAtLeast(-85.0), (minLng - pad).coerceAtLeast(-180.0)))
                .include(LatLng((maxLat + pad).coerceAtMost(85.0), (maxLng + pad).coerceAtMost(180.0)))
                .build()

            val styleJson = buildStyleJson(styleOption, highDpi = !perf.isLowEnd)
            val pixelRatio = if (perf.isLowEnd) 1.0f else context.resources.displayMetrics.density.coerceIn(1f, 2f)
            val def = OfflineTilePyramidRegionDefinition(
                styleJson,
                bounds,
                10.0,
                if (perf.isLowEnd) 12.5 else 13.5,
                pixelRatio
            )
            val labelTag = routeLabel.take(40)
            val meta = labelTag.toByteArray(Charsets.UTF_8)

            // Evict oldest cached route corridors if we exceed MAX_REGIONS_KEPT, and skip duplicate labels
            mgr.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
                override fun onList(offlineRegions: Array<OfflineRegion>?) {
                    val regions = offlineRegions.orEmpty()
                    val alreadyCached = regions.any { reg ->
                        String(reg.metadata, Charsets.UTF_8) == labelTag
                    }
                    if (alreadyCached) return
                    if (regions.size >= MAX_REGIONS_KEPT) {
                        regions.take(regions.size - MAX_REGIONS_KEPT + 1).forEach { old ->
                            old.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                                override fun onDelete() = Unit
                                override fun onError(error: String) = Unit
                            })
                        }
                    }
                    mgr.createOfflineRegion(def, meta, object : OfflineManager.CreateOfflineRegionCallback {
                        override fun onCreate(offlineRegion: OfflineRegion) {
                            offlineRegion.setObserver(object : OfflineRegion.OfflineRegionObserver {
                                private var notifiedDone = false
                                override fun onStatusChanged(status: OfflineRegionStatus) {
                                    if (status.isComplete && !notifiedDone) {
                                        notifiedDone = true
                                        onStatus?.invoke("Route tiles cached for offline rides")
                                    }
                                }
                                override fun onError(error: OfflineRegionError) {
                                    Log.w(TAG, "Offline region error: ${error.message}")
                                }
                                override fun mapboxTileCountLimitExceeded(limit: Long) {
                                    Log.w(TAG, "Offline tile limit exceeded: $limit")
                                }
                            })
                            offlineRegion.setDownloadState(OfflineRegion.STATE_ACTIVE)
                        }
                        override fun onError(error: String) {
                            Log.w(TAG, "createOfflineRegion failed: $error")
                        }
                    })
                }
                override fun onError(error: String) {
                    Log.w(TAG, "listOfflineRegions failed: $error")
                }
            })
        }.onFailure {
            Log.w(TAG, "Offline cache skipped: ${it.message}")
        }
    }
}
