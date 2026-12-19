package com.redline.os.feature.telemetry

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2
import kotlin.math.sqrt

data class ImuSnapshot(
    val leanDeg: Float = 0f,
    val totalG: Float = 1f,
    val peakImpactG: Float = 0f,
    val calibrated: Boolean = false
)

/**
 * 100% phone-native 50 Hz IMU engine (Accelerometer + Gyroscope complementary filter).
 * Computes lean angle (with 1-tap 0° handlebar calibration) and >4.5G crash impact spike detection.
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
    private var peakG = 0f
    private var running = false

    private val _imu = MutableStateFlow(ImuSnapshot())
    val imu: StateFlow<ImuSnapshot> = _imu.asStateFlow()

    var onImpactDetected: ((Float) -> Unit)? = null

    fun start() {
        if (running) return
        running = true
        lastGyroTsNs = 0L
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
        _imu.value = _imu.value.copy(leanDeg = 0f, calibrated = true)
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                val ax = event.values[0]
                val ay = event.values[1]
                val az = event.values[2]
                val g = sqrt(ax * ax + ay * ay + az * az) / SensorManager.GRAVITY_EARTH
                if (g > peakG) peakG = g
                rawRollDeg = Math.toDegrees(atan2(ax.toDouble(), ay.toDouble())).toFloat()
                val accelLean = rawRollDeg - zeroOffsetDeg
                filteredLeanDeg = (0.92f * filteredLeanDeg + 0.08f * accelLean).coerceIn(-60f, 60f)
                _imu.value = _imu.value.copy(leanDeg = filteredLeanDeg, totalG = g, peakImpactG = peakG)
                if (g > 4.5f) {
                    onImpactDetected?.invoke(g)
                }
            }
            Sensor.TYPE_GYROSCOPE -> {
                if (lastGyroTsNs != 0L) {
                    val dt = (event.timestamp - lastGyroTsNs) / 1_000_000_000f
                    val gzDegPerSec = Math.toDegrees(event.values[2].toDouble()).toFloat()
                    filteredLeanDeg = (filteredLeanDeg + gzDegPerSec * dt).coerceIn(-60f, 60f)
                    _imu.value = _imu.value.copy(leanDeg = filteredLeanDeg)
                }
                lastGyroTsNs = event.timestamp
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
