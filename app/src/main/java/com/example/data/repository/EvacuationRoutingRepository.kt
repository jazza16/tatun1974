package com.example.data.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EvacuationRouteSegment(
    val routeId: String,
    val routeName: String,
    val startPoint: String,
    val destinationShelter: String,
    val isBlocked: Boolean,
    val obstacleDescription: String,
    val recommendedAlternative: String,
    val travelTimeMinutes: Int
)

class EvacuationRoutingRepository private constructor() {
    private val _routes = MutableStateFlow<List<EvacuationRouteSegment>>(
        listOf(
            EvacuationRouteSegment(
                "RT-01",
                "Jalur Utama Lintas Barat Kota Mukomuko",
                "Pasar Mukomuko",
                "Kantor Bupati Mukomuko (TES Vertikal)",
                true,
                "Jembatan Selagan terendam luapan banjir & longsor tebing.",
                "Alihkan via Jalan Poros Daratan Tinggi Air Manjunto menuju Kompleks Pemkab.",
                25
            ),
            EvacuationRouteSegment(
                "RT-02",
                "Jalur Pesisir Pantai Ipuh — Medan Jaya",
                "Pantai Indah Ipuh",
                "Dataran Tinggi Pulai Payung (>22m)",
                false,
                "Aman dari longsor, lalu lintas padat evakuasi mandiri warga.",
                "Pertahankan rute lurus ke timur melintasi Jalan Negara.",
                15
            ),
            EvacuationRouteSegment(
                "RT-03",
                "Jalur Hulu Sungai Lubuk Pinang",
                "Bendung Manjunto",
                "Perbukitan Perbatasan Sumbar",
                true,
                "Pohon tumbang menutup badan jalan provinsi KM 14.",
                "Tim TRC sedang membersihkan jalur; gunakan jalan lingkar perkebunan sawit.",
                30
            )
        )
    )
    val routes: StateFlow<List<EvacuationRouteSegment>> = _routes.asStateFlow()

    fun toggleRouteObstacle(routeId: String) {
        _routes.value = _routes.value.map { item ->
            if (item.routeId == routeId) item.copy(isBlocked = !item.isBlocked) else item
        }
    }

    companion object {
        @Volatile
        private var instance: EvacuationRoutingRepository? = null
        fun getInstance(): EvacuationRoutingRepository =
            instance ?: synchronized(this) {
                instance ?: EvacuationRoutingRepository().also { instance = it }
            }
    }
}
