package com.redline.os.feature.telemetry

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class ObdSnapshot(
    val connected: Boolean = false,
    val gear: String = "N",
    val rpm: Int = 0,
    val coolantTempC: Int = 0
)

/**
 * Optional ELM327 / OBD-II BLE telemetry contract (Phase 5).
 * Real handshake: ATZ -> ATE0 -> ATL0 -> ATSP0
 * PIDs: 010C (RPM), 0105 (Coolant °C), 010D (ECU Speed km/h).
 */
@Singleton
class ObdElm327Manager @Inject constructor() {

    private val _state = MutableStateFlow(ObdSnapshot())
    val state: StateFlow<ObdSnapshot> = _state.asStateFlow()

    fun parseRpmResponse(hexA: Int, hexB: Int): Int = ((hexA * 256) + hexB) / 4

    fun parseCoolantCelsius(hexA: Int): Int = hexA - 40

    fun estimateGear(speedKmh: Float, rpm: Int): String {
        if (speedKmh < 3f || rpm < 900) return "N"
        val ratio = speedKmh / (rpm / 1000f)
        return when {
            ratio < 7.5f -> "1"
            ratio < 11.5f -> "2"
            ratio < 15.0f -> "3"
            ratio < 18.5f -> "4"
            ratio < 22.0f -> "5"
            else -> "6"
        }
    }

    fun setSimulated(enabled: Boolean, speedKmh: Float) {
        if (!enabled) {
            _state.value = ObdSnapshot(connected = false)
            return
        }
        val rpm = (1300 + (speedKmh * 58).toInt()).coerceIn(1200, 9800)
        _state.value = ObdSnapshot(
            connected = true,
            gear = estimateGear(speedKmh, rpm),
            rpm = rpm,
            coolantTempC = (82 + (speedKmh * 0.12f).toInt()).coerceIn(78, 102)
        )
    }

    companion object {
        const val SPP_UUID = "00001101-0000-1000-8000-00805F9B34FB"
        val INIT_COMMANDS = listOf("ATZ", "ATE0", "ATL0", "ATSP0")
        const val PID_RPM = "010C"
        const val PID_COOLANT = "0105"
        const val PID_SPEED = "010D"
    }
}
