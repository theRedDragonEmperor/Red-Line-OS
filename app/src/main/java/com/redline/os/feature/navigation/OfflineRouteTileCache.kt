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
import java.util.Locale
import kotlin.math.abs

data class CachedMapRegion(
    val id: Long,
    val label: String,
    val sizeBytes: Long,
    val tileCount: Long,
    val isComplete: Boolean,
)

data class OfflineCacheSummary(
    val regions: List<CachedMapRegion> = emptyList(),
    val totalSizeBytes: Long = 0L,
    val totalTiles: Long = 0L,
)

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

    /** Queries all stored MapLibre offline route corridors with live disk size & tile counts. */
    fun listCachedRegions(context: Context, onResult: (OfflineCacheSummary) -> Unit) {
        runCatching {
            MapLibre.getInstance(context)
            val mgr = OfflineManager.getInstance(context)
            mgr.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
                override fun onList(offlineRegions: Array<OfflineRegion>?) {
                    val regions = offlineRegions.orEmpty()
                    if (regions.isEmpty()) {
                        onResult(OfflineCacheSummary())
                        return
                    }
                    val collected = mutableListOf<CachedMapRegion>()
                    var remaining = regions.size
                    regions.forEach { reg ->
                        val label = runCatching { String(reg.metadata, Charsets.UTF_8) }
                            .getOrDefault("Route").ifBlank { "Route" }
                        reg.getStatus(object : OfflineRegion.OfflineRegionStatusCallback {
                            override fun onStatus(status: OfflineRegionStatus?) {
                                synchronized(collected) {
                                    collected.add(
                                        CachedMapRegion(
                                            id = reg.id,
                                            label = label,
                                            sizeBytes = status?.completedResourceSize ?: 0L,
                                            tileCount = status?.completedResourceCount ?: 0L,
                                            isComplete = status?.isComplete ?: false,
                                        )
                                    )
                                    remaining--
                                    if (remaining == 0) {
                                        onResult(
                                            OfflineCacheSummary(
                                                regions = collected.sortedBy { it.label },
                                                totalSizeBytes = collected.sumOf { it.sizeBytes },
                                                totalTiles = collected.sumOf { it.tileCount },
                                            )
                                        )
                                    }
                                }
                            }
                            override fun onError(error: String?) {
                                synchronized(collected) {
                                    remaining--
                                    if (remaining == 0) {
                                        onResult(
                                            OfflineCacheSummary(
                                                regions = collected.sortedBy { it.label },
                                                totalSizeBytes = collected.sumOf { it.sizeBytes },
                                                totalTiles = collected.sumOf { it.tileCount },
                                            )
                                        )
                                    }
                                }
                            }
                        })
                    }
                }
                override fun onError(error: String) {
                    Log.w(TAG, "listCachedRegions failed: $error")
                    onResult(OfflineCacheSummary())
                }
            })
        }.onFailure {
            Log.w(TAG, "listCachedRegions unavailable: ${it.message}")
            onResult(OfflineCacheSummary())
        }
    }

    /** Deletes a single cached offline route corridor by its MapLibre region ID. */
    fun deleteRegion(context: Context, regionId: Long, onDone: (Boolean) -> Unit) {
        runCatching {
            MapLibre.getInstance(context)
            val mgr = OfflineManager.getInstance(context)
            mgr.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
                override fun onList(offlineRegions: Array<OfflineRegion>?) {
                    val target = offlineRegions.orEmpty().firstOrNull { it.id == regionId }
                    if (target == null) {
                        onDone(false)
                        return
                    }
                    target.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                        override fun onDelete() = onDone(true)
                        override fun onError(error: String) {
                            Log.w(TAG, "deleteRegion failed: $error")
                            onDone(false)
                        }
                    })
                }
                override fun onError(error: String) = onDone(false)
            })
        }.onFailure { onDone(false) }
    }

    /** Deletes all stored offline route corridors and clears MapLibre's ambient tile cache. */
    fun clearAllRegions(context: Context, onDone: (Int) -> Unit) {
        runCatching {
            MapLibre.getInstance(context)
            val mgr = OfflineManager.getInstance(context)
            mgr.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
                override fun onList(offlineRegions: Array<OfflineRegion>?) {
                    val regions = offlineRegions.orEmpty()
                    val count = regions.size
                    fun clearAmbient() {
                        mgr.clearAmbientCache(object : OfflineManager.FileSourceCallback {
                            override fun onSuccess() = onDone(count)
                            override fun onError(message: String) = onDone(count)
                        })
                    }
                    if (count == 0) {
                        clearAmbient()
                        return
                    }
                    var remaining = count
                    regions.forEach { reg ->
                        reg.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                            override fun onDelete() {
                                if (--remaining == 0) clearAmbient()
                            }
                            override fun onError(error: String) {
                                if (--remaining == 0) clearAmbient()
                            }
                        })
                    }
                }
                override fun onError(error: String) = onDone(0)
            })
        }.onFailure { onDone(0) }
    }

    /** Human-readable storage size formatter (pure Kotlin, JVM-testable). */
    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            safe < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
        }
    }
}
