package com.redline.os.feature.telemetry

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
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
 * Optimized 50 Hz phone-native IMU engine (Accelerometer + Gyroscope complementary filter):
 * - Crash impact detection (>4.5G) still runs at FULL 50 Hz rate for zero safety compromise.
 * - UI StateFlow emissions are throttled to <=8 Hz (125ms) and delta-gated (>=0.8° lean
 *   or >=0.2G change), cutting idle/riding Compose recompositions by >90% and reducing heat.
 */
@Singleton
class ImuTelemetryEngine @Inject constructor(
    @ApplicationContext context: Context
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private var rawRollDeg = 0f
    private var filteredLeanDeg = 0f
    private var zeroOffsetDeg = 0f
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
        lastGyroTsNs = 0L
        lastEmitMs = 0L
        accel?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        gyro?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() {
        if (!running) return
        running = false
        sensorManager.unregisterListener(this)
    }

    fun calibrateZero() {
        zeroOffsetDeg = rawRollDeg
        filteredLeanDeg = 0f
        lastEmittedLean = 0f
        lastEmitMs = SystemClock.elapsedRealtime()
        _imu.value = _imu.value.copy(leanDeg = 0f, calibrated = true)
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
                rawRollDeg = Math.toDegrees(atan2(ax.toDouble(), ay.toDouble())).toFloat()
                val accelLean = rawRollDeg - zeroOffsetDeg
                filteredLeanDeg = (0.92f * filteredLeanDeg + 0.08f * accelLean).coerceIn(-60f, 60f)

                // Safety-critical >4.5G crash check ALWAYS runs at full 50 Hz (1.5s debounce)
                if (g > 4.5f) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastImpactDispatchMs > 1500L) {
                        lastImpactDispatchMs = now
                        onImpactDetected?.invoke(g)
                    }
                }
                maybeEmitUiSnapshot()
            }
            Sensor.TYPE_GYROSCOPE -> {
                if (lastGyroTsNs != 0L) {
                    val dt = (event.timestamp - lastGyroTsNs) / 1_000_000_000f
                    val gzDegPerSec = Math.toDegrees(event.values[2].toDouble()).toFloat()
                    filteredLeanDeg = (filteredLeanDeg + gzDegPerSec * dt).coerceIn(-60f, 60f)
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
        private const val EMIT_INTERVAL_MS = 125L // <=8 Hz to Compose (down from ~100 Hz)
        private const val LEAN_DELTA_DEG = 0.8f
        private const val G_DELTA = 0.2f
    }
}
