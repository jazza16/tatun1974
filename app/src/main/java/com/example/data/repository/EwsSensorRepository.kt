package com.example.data.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class EwsSensorTelemetryPoint(
    val sensorId: String = "EWS-MMK-" + UUID.randomUUID().toString().take(4).uppercase(),
    val sensorName: String,
    val district: String,
    val sensorType: String, // "RAIN_GAUGE" | "WATER_LEVEL" | "ACCELEROMETER"
    val currentValue: Double,
    val unit: String,
    val status: String, // "NORMAL" | "SIAGA" | "AWAS"
    val batteryPct: Int = 94,
    val lastPingIso: String = "Baru saja",
    val latitude: Double,
    val longitude: Double
) {
    fun statusColorHex(): String = when (status) {
        "AWAS" -> "#EF4444"
        "SIAGA" -> "#FBBF24"
        else -> "#22C55E"
    }
}

class EwsSensorRepository private constructor() {
    private val _sensors = MutableStateFlow<List<EwsSensorTelemetryPoint>>(
        listOf(
            EwsSensorTelemetryPoint(
                sensorId = "EWS-IPUH-01",
                sensorName = "AWS Otomatis Pantai Ipuh",
                district = "Ipuh",
                sensorType = "WATER_LEVEL",
                currentValue = 1.85,
                unit = "Meter (Normal <2.5m)",
                status = "NORMAL",
                batteryPct = 92,
                latitude = -3.0012,
                longitude = 101.5123
            ),
            EwsSensorTelemetryPoint(
                sensorId = "EWS-MANJUNTO-02",
                sensorName = "Telemetri Bendung Manjunto",
                district = "Lubuk Pinang",
                sensorType = "WATER_LEVEL",
                currentValue = 3.40,
                unit = "Meter (Siaga >3.2m)",
                status = "SIAGA",
                batteryPct = 88,
                latitude = -2.4510,
                longitude = 101.1520
            ),
            EwsSensorTelemetryPoint(
                sensorId = "EWS-SELAGAN-03",
                sensorName = "AWS Otomatis Hulu Selagan",
                district = "Selagan Raya",
                sensorType = "RAIN_GAUGE",
                currentValue = 88.5,
                unit = "mm/jam (Lebat)",
                status = "SIAGA",
                batteryPct = 95,
                latitude = -2.5920,
                longitude = 101.2850
            ),
            EwsSensorTelemetryPoint(
                sensorId = "EWS-KOTA-04",
                sensorName = "Seismograf & Accelerometer Pusdalops",
                district = "Kota Mukomuko",
                sensorType = "ACCELEROMETER",
                currentValue = 0.02,
                unit = "Gal (Mikro-tremor)",
                status = "NORMAL",
                batteryPct = 99,
                latitude = -2.5830,
                longitude = 101.1240
            ),
            EwsSensorTelemetryPoint(
                sensorId = "EWS-PENARIK-05",
                sensorName = "AWS Curah Hujan Penarik",
                district = "Penarik",
                sensorType = "RAIN_GAUGE",
                currentValue = 15.2,
                unit = "mm/jam (Ringan)",
                status = "NORMAL",
                batteryPct = 90,
                latitude = -2.6810,
                longitude = 101.3210
            )
        )
    )
    val sensors: StateFlow<List<EwsSensorTelemetryPoint>> = _sensors.asStateFlow()

    fun simulateSensorAlert(sensorId: String, newStatus: String, valOverride: Double) {
        _sensors.value = _sensors.value.map { item ->
            if (item.sensorId == sensorId) {
                item.copy(status = newStatus, currentValue = valOverride, lastPingIso = "Simulasi Live")
            } else item
        }
    }

    companion object {
        @Volatile
        private var instance: EwsSensorRepository? = null
        fun getInstance(): EwsSensorRepository =
            instance ?: synchronized(this) {
                instance ?: EwsSensorRepository().also { instance = it }
            }
    }
}
