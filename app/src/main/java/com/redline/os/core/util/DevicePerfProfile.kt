package com.redline.os.core.util

import android.app.ActivityManager
import android.content.Context

/**
 * Lightweight runtime hardware profiler that tunes animation cadence, GPU RenderEffect blurs,
 * and MapLibre JNI updates automatically for low-end / budget Android devices (<= 4 GB RAM).
 */
data class DevicePerfProfile(
    val isLowEnd: Boolean,
    val mapPulseIntervalMs: Long,
    val mapPulseIdleIntervalMs: Long,
    val allowMapComet: Boolean,
    val mapCometIntervalMs: Long,
    val allowLyricsBlur: Boolean,
    val maxMapTiltDeg: Double
) {
    companion object {
        @Volatile
        private var cached: DevicePerfProfile? = null

        fun of(context: Context): DevicePerfProfile {
            cached?.let { return it }
            val appCtx = context.applicationContext
            val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(memInfo)

            val isLowRamFlag = am?.isLowRamDevice == true
            val lowTotalMem = memInfo.totalMem in 1L..4_600_000_000L // <= ~4.3 GB RAM
            val lowHeapClass = (am?.memoryClass ?: 256) <= 192
            val lowCores = Runtime.getRuntime().availableProcessors() <= 4
            val lowEnd = isLowRamFlag || lowTotalMem || lowHeapClass || lowCores

            val profile = if (lowEnd) {
                DevicePerfProfile(
                    isLowEnd = true,
                    mapPulseIntervalMs = 200L,     // ~5 Hz moving (massive JNI & thermal savings)
                    mapPulseIdleIntervalMs = 550L, // ~1.8 Hz when stopped
                    allowMapComet = false,         // skips GeoJSON polyline rebuilding
                    mapCometIntervalMs = 280L,
                    allowLyricsBlur = false,       // skips expensive offscreen RenderEffect blurs
                    maxMapTiltDeg = 28.0           // reduces tile overdraw on budget GPUs
                )
            } else {
                DevicePerfProfile(
                    isLowEnd = false,
                    mapPulseIntervalMs = 150L,     // smooth ~6.6 Hz while moving (cooler & lag-free)
                    mapPulseIdleIntervalMs = 450L, // calm ~2.2 Hz when stopped at lights
                    allowMapComet = true,
                    mapCometIntervalMs = 220L,     // fluid comet sweep without GPU heat
                    allowLyricsBlur = false,       // keep lyrics silky fast (no RenderEffect stalls)
                    maxMapTiltDeg = 42.0
                )
            }
            cached = profile
            return profile
        }
    }
}
