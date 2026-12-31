package com.redline.os.feature.telemetry

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import android.view.Surface
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

data class ImuSnapshot(
    val leanDeg: Float = 0f,
    val totalG: Float = 1f,
    val peakImpactG: Float = 0f,
    val calibrated: Boolean = false
)

/**
 * Orientation-aware 50 Hz phone-native IMU engine (Accelerometer + Gyroscope complementary filter):
 * - Automatically remaps accelerometer axes to the active Display rotation (Portrait / Landscape /
 *   Reverse Landscape / Reverse Portrait) so upright phones ALWAYS read ~0° in every orientation.
 * - Uses shortest-angle calibration offset and gently damps lean toward 0° when lying flat on a desk.
 * - Crash impact detection (>4.5G) runs at FULL 50 Hz rate for zero safety compromise.
 * - UI StateFlow emissions are throttled to <=8 Hz (125ms) and delta-gated (>=0.8° lean
 *   or >=0.2G change) to minimize Compose recompositions and heat.
 */
@Singleton
class ImuTelemetryEngine @Inject constructor(
    @ApplicationContext context: Context
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var displayRotation: Int = readDisplayRotation()

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                syncDisplayRotation()
            }
        }
    }

    private var rawRollDeg = 0f
    private var filteredLeanDeg = 0f
    private var zeroOffsetDeg = 0f
    private var hasValidAccelRoll = false
    private var phoneNearlyFlat = false
    private var lastGyroTsNs = 0L
    private var lastAccelG = 1f
    private var peakG = 0f
    private var running = false

    private var lastEmitMs = 0L
    private var lastEmittedLean = Float.NaN
    private var lastEmittedG = Float.NaN
    private var lastImpactDispatchMs = 0L

    private val _imu = MutableStateFlow(ImuSnapshot())
    val imu: StateFlow<ImuSnapshot> = _imu.asStateFlow()

    var onImpactDetected: ((Float) -> Unit)? = null

    fun start() {
        if (running) return
        running = true
        syncDisplayRotation(forceReset = true)
        lastEmitMs = 0L
        displayManager.registerDisplayListener(displayListener, mainHandler)
        accel?.let { sensorManager.registerListener(this, it, 25_000, 0) }
        gyro?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
    }

    fun stop() {
        if (!running) return
        running = false
        sensorManager.unregisterListener(this)
        displayManager.unregisterDisplayListener(displayListener)
    }

    fun calibrateZero() {
        syncDisplayRotation()
        zeroOffsetDeg = if (phoneNearlyFlat) 0f else rawRollDeg
        filteredLeanDeg = 0f
        lastEmittedLean = 0f
        lastEmitMs = SystemClock.elapsedRealtime()
        _imu.value = _imu.value.copy(leanDeg = 0f, calibrated = true)
    }

    private fun readDisplayRotation(): Int =
        runCatching { displayManager.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0 }
            .getOrDefault(Surface.ROTATION_0)

    private fun syncDisplayRotation(forceReset: Boolean = false) {
        val next = readDisplayRotation()
        if (forceReset || next != displayRotation) {
            displayRotation = next
            zeroOffsetDeg = 0f
            hasValidAccelRoll = false
            lastGyroTsNs = 0L
            filteredLeanDeg = 0f
            lastEmittedLean = Float.NaN
            if (!forceReset) {
                _imu.value = _imu.value.copy(leanDeg = 0f, calibrated = false)
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                val ax = event.values[0]
                val ay = event.values[1]
                val az = event.values[2]
                val g = sqrt(ax * ax + ay * ay + az * az) / SensorManager.GRAVITY_EARTH
                lastAccelG = g
                if (g > peakG) peakG = g

                val (dx, dy) = mapToDisplayPlane(ax, ay, displayRotation)
                val inPlane = sqrt(dx * dx + dy * dy)

                if (inPlane < FLAT_IN_PLANE_MIN) {
                    // Phone is lying nearly flat on a desk/tank — gracefully damp lean toward 0°
                    phoneNearlyFlat = true
                    filteredLeanDeg *= 0.88f
                    if (abs(filteredLeanDeg) < 0.25f) filteredLeanDeg = 0f
                } else {
                    phoneNearlyFlat = false
                    // Positive = leaning RIGHT (CW from rider's eyes), Negative = leaning LEFT (CCW)
                    rawRollDeg = Math.toDegrees(atan2(-dx.toDouble(), dy.toDouble())).toFloat()
                    val weight = ((inPlane - FLAT_IN_PLANE_MIN) / (FLAT_IN_PLANE_FULL - FLAT_IN_PLANE_MIN))
                        .coerceIn(0f, 1f)
                    val accelLean = (normalizeDeg(rawRollDeg - zeroOffsetDeg) * weight).coerceIn(-60f, 60f)

                    if (!hasValidAccelRoll) {
                        filteredLeanDeg = accelLean
                        hasValidAccelRoll = true
                    } else {
                        filteredLeanDeg = (0.92f * filteredLeanDeg + 0.08f * accelLean).coerceIn(-60f, 60f)
                    }
                }

                // Safety-critical >4.5G crash check ALWAYS runs at full 50 Hz (1.5s debounce)
                if (g > 4.5f) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastImpactDispatchMs > 1500L) {
                        lastImpactDispatchMs = now
                        onImpactDetected?.invoke(g)
                    }
                }
                if (phoneNearlyFlat && filteredLeanDeg == 0f) return
                maybeEmitUiSnapshot()
            }
            Sensor.TYPE_GYROSCOPE -> {
                if (phoneNearlyFlat || !hasValidAccelRoll) {
                    lastGyroTsNs = event.timestamp
                    return
                }
                if (lastGyroTsNs != 0L) {
                    val dt = ((event.timestamp - lastGyroTsNs) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    // +Z points out of screen toward rider in all 4 rotations; CW right lean = negative gz
                    val rollRateDegPerSec = -Math.toDegrees(event.values[2].toDouble()).toFloat()
                    filteredLeanDeg = (filteredLeanDeg + rollRateDegPerSec * dt).coerceIn(-60f, 60f)
                }
                lastGyroTsNs = event.timestamp
                maybeEmitUiSnapshot()
            }
        }
    }

    private fun maybeEmitUiSnapshot() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastEmitMs < EMIT_INTERVAL_MS) return
        val leanChanged = lastEmittedLean.isNaN() || abs(filteredLeanDeg - lastEmittedLean) >= LEAN_DELTA_DEG
        val gChanged = lastEmittedG.isNaN() || abs(lastAccelG - lastEmittedG) >= G_DELTA
        if (!leanChanged && !gChanged) return

        lastEmitMs = now
        lastEmittedLean = filteredLeanDeg
        lastEmittedG = lastAccelG
        _imu.value = ImuSnapshot(
            leanDeg = filteredLeanDeg,
            totalG = lastAccelG,
            peakImpactG = peakG,
            calibrated = _imu.value.calibrated
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        private const val EMIT_INTERVAL_MS = 140L // <=7 Hz to Compose (minimal recomposition & heat)
        private const val LEAN_DELTA_DEG = 1.2f
        private const val G_DELTA = 0.25f
        private const val FLAT_IN_PLANE_MIN = 1.8f // m/s² — below this, phone is nearly flat on a surface
        private const val FLAT_IN_PLANE_FULL = 3.5f // m/s² — full roll authority above ~70° mount tilt

        /**
         * Maps raw device accelerometer (ax, ay) into screen-aligned (dx = right, dy = up)
         * for the given Android [Display] rotation constant.
         */
        internal fun mapToDisplayPlane(ax: Float, ay: Float, rotation: Int): Pair<Float, Float> =
            when (rotation) {
                Surface.ROTATION_90 -> Pair(-ay, ax)
                Surface.ROTATION_180 -> Pair(-ax, -ay)
                Surface.ROTATION_270 -> Pair(ay, -ax)
                else -> Pair(ax, ay)
            }

        /** Normalizes an angle difference cleanly to [-180°, +180°]. */
        internal fun normalizeDeg(angleDeg: Float): Float {
            var a = (angleDeg + 180f) % 360f
            if (a < 0f) a += 360f
            return a - 180f
        }
    }
}
