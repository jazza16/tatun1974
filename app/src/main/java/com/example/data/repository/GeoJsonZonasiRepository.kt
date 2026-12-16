package com.example.data.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class GeoJsonZonePolygon(
    val zoneId: String,
    val zoneName: String,
    val district: String,
    val hazardType: String,
    val riskLevel: String,
    val affectedPop: Int,
    val colorHex: String,
    val description: String
)

class GeoJsonZonasiRepository private constructor() {
    private val _zones = MutableStateFlow<List<GeoJsonZonePolygon>>(
        listOf(
            GeoJsonZonePolygon(
                "KRB-TSU-01",
                "Zona Merah Tsunami Pesisir Kota & Ipuh",
                "Kota Mukomuko",
                "TSUNAMI_HIGH",
                "TINGGI",
                14200,
                "#EF4444",
                "Wilayah sempadan pantai <1 km dari bibir pantai Samudra Hindia. Elevasi <10 meter."
            ),
            GeoJsonZonePolygon(
                "KRB-FLD-02",
                "Zona Banjir DAS Selagan & Manjunto",
                "Lubuk Pinang",
                "FLOOD_DAS",
                "TINGGI",
                8900,
                "#F97316",
                "Bantaran sungai rawai luapan air saat curah hujan harian melampaui 80mm."
            ),
            GeoJsonZonePolygon(
                "KRB-LNS-03",
                "Zona Longsor Perbukitan Malin Deman",
                "Malin Deman",
                "LANDSLIDE_SLOPE",
                "SEDANG",
                3400,
                "#FBBF24",
                "Kawasan lereng curam rawan pergerakan tanah dan tebing runtuh saat gempa."
            ),
            GeoJsonZonePolygon(
                "KRB-SFT-04",
                "Zona Aman Evakuasi Dataran Tinggi Penarik",
                "Penarik",
                "SAFE_HAVEN",
                "AMAN",
                25000,
                "#22C55E",
                "Kawasan daratan tinggi >35m dpl yang direkomendasikan sebagai posko pengungsian utama."
            )
        )
    )
    val zones: StateFlow<List<GeoJsonZonePolygon>> = _zones.asStateFlow()

    companion object {
        @Volatile
        private var instance: GeoJsonZonasiRepository? = null
        fun getInstance(): GeoJsonZonasiRepository =
            instance ?: synchronized(this) {
                instance ?: GeoJsonZonasiRepository().also { instance = it }
            }
    }
}
