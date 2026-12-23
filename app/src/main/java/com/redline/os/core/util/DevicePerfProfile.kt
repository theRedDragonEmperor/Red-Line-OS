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
                    mapPulseIntervalMs = 110L,     // ~9 Hz while moving (vs 18 Hz)
                    mapPulseIdleIntervalMs = 220L, // ~4.5 Hz when stopped
                    allowMapComet = false,         // skips 20 Hz GeoJSON polyline rebuilding
                    mapCometIntervalMs = 160L,
                    allowLyricsBlur = false,       // skips expensive multi-row offscreen RenderEffect blurs
                    maxMapTiltDeg = 32.0           // reduces tile overdraw on budget GPUs
                )
            } else {
                DevicePerfProfile(
                    isLowEnd = false,
                    mapPulseIntervalMs = 60L,      // smooth ~16.5 Hz while moving
                    mapPulseIdleIntervalMs = 120L, // saves battery when stopped at lights
                    allowMapComet = true,
                    mapCometIntervalMs = 65L,      // smooth ~15 Hz comet sweep
                    allowLyricsBlur = true,
                    maxMapTiltDeg = 50.0
                )
            }
            cached = profile
            return profile
        }
    }
}
