package com.example.model

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

enum class EwsSensorType(
    val code: String,
    val label: String,
    val shortLabel: String,
    val defaultUnit: String
) {
    WATER_LEVEL_AWLR("WATER_LEVEL_AWLR", "Tinggi Muka Air (AWLR/BBWS)", "AWLR TMA", "cm"),
    RAIN_GAUGE("RAIN_GAUGE", "Curah Hujan Otomatis (ARR/AWS)", "ARR Hujan", "mm/jam"),
    ACCELEROMETER("ACCELEROMETER", "Seismograf / Akselerometer", "Seismic", "Gal");

    companion object {
        fun fromCode(code: String?): EwsSensorType = when (code?.trim()?.uppercase(Locale.ROOT)) {
            "WATER_LEVEL_AWLR", "WATER_LEVEL", "AWLR" -> WATER_LEVEL_AWLR
            "RAIN_GAUGE", "ARR", "AWS" -> RAIN_GAUGE
            "ACCELEROMETER", "SEISMIC" -> ACCELEROMETER
            else -> WATER_LEVEL_AWLR
        }
    }
}

enum class EwsAlertStatus(
    val code: String,
    val label: String,
    val severityRank: Int
) {
    NORMAL("NORMAL", "Normal • Aman", 0),
    WASPADA("WASPADA", "Waspada", 1),
    SIAGA("SIAGA", "Siaga", 2),
    AWAS("AWAS", "Awas • Kritis", 3);

    companion object {
        fun fromCode(code: String?): EwsAlertStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: NORMAL
    }
}

enum class KrbRiskLevel(
    val code: String,
    val label: String
) {
    TINGGI("TINGGI", "Tinggi (Merah)"),
    SEDANG("SEDANG", "Sedang (Kuning)"),
    RENDAH("RENDAH", "Rendah (Hijau)"),
    AMAN("AMAN", "Zona Aman Evakuasi");

    companion object {
        fun fromCode(code: String?): KrbRiskLevel =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: SEDANG
    }
}

data class GeoPointCoord(
    val latitude: Double,
    val longitude: Double
)

data class KrbPolygonFeature(
    val zoneId: String,
    val zoneName: String,
    val district: String,
    val hazardType: String,
    val riskLevel: KrbRiskLevel,
    val colorRgbHex: String,
    val exposedPopulation: Int,
    val description: String,
    val polygonPoints: List<GeoPointCoord>,
    val sourceTag: String = "GEOJSON_RES_RAW"
) {
    val centroid: GeoPointCoord
        get() = if (polygonPoints.isEmpty()) {
            GeoPointCoord(-2.5830, 101.1240)
        } else {
            GeoPointCoord(
                latitude = polygonPoints.map { it.latitude }.average(),
                longitude = polygonPoints.map { it.longitude }.average()
            )
        }
}

data class EwsLegalBasisEntry(
    val id: String,
    val regulationNumber: String,
    val title: String,
    val keyProvision: String,
    val operationalImpact: String
)

data class EwsExposedPopulationSummary(
    val totalPolygons: Int,
    val geoJsonPolygonsWithGeometry: Int,
    val totalRiskExposedPopulation: Int,
    val alertedExposedPopulation: Int,
    val activeAlertDistricts: List<String>,
    val totalSensors: Int,
    val activeAlertSensors: Int,
    val awasSensors: Int,
    val simulatedSensorsCount: Int,
    val realTelemetrySensorsCount: Int,
    val crossLinkedVulnerableResidents: Int
)

object EwsLegalBasisCatalog {
    val ALL_REGULATIONS: List<EwsLegalBasisEntry> = listOf(
        EwsLegalBasisEntry(
            id = "uu_24_2007_ews",
            regulationNumber = "UU No. 24 Tahun 2007 (Ps. 44 & 46)",
            title = "Penanggulangan Bencana — Peringatan Dini",
            keyProvision = "Peringatan dini dilakukan secara cepat, tepat, jelas, akurat, dan mudah dipahami masyarakat serta meliputi pengamatan gejala bencana dan analisis hasil pengamatan.",
            operationalImpact = "Telemetri AWLR/ARR menyimpan riwayat waktu nyata dengan ambang Normal/Waspada/Siaga/Awas terstandar."
        ),
        EwsLegalBasisEntry(
            id = "pp_21_2008_ews",
            regulationNumber = "PP No. 21 Tahun 2008 (Ps. 19)",
            title = "Penyelenggaraan Penanggulangan Bencana — Mekanisme EWS",
            keyProvision = "Pengambilan keputusan oleh pejabat berwenang dan penyebarluasan informasi peringatan dini kepada masyarakat terpapar.",
            operationalImpact = "Memisahkan secara tegas antara uji simulasi sensor dan telemetri lapangan nyata agar tidak memicu kepanikan."
        ),
        EwsLegalBasisEntry(
            id = "perka_bnpb_3_2016_ews",
            regulationNumber = "Perka BNPB No. 3 Tahun 2016",
            title = "Sistem Komando & Pusdalops-PB — Pemantauan 24/7",
            keyProvision = "Pusdalops wajib memantau instrumen pemantauan bahaya dan mengagregasi status kerawanan wilayah setiap piket.",
            operationalImpact = "Status sensor EWS dan estimasi jiwa terpapar otomatis teragregasi ke Laporan Harian Pusdalops."
        ),
        EwsLegalBasisEntry(
            id = "perka_bnpb_2_2012_krb",
            regulationNumber = "Perka BNPB No. 2 Tahun 2012",
            title = "Pedoman Umum Pengkajian Risiko Bencana (KRB)",
            keyProvision = "Penghitungan risiko menggabungkan bahaya spasial (poligon KRB) dengan keterpaparan penduduk (jiwa terpapar) dan kerentanan.",
            operationalImpact = "Parser GeoJSON krb_mukomuko.geojson menghitung langsung akumulasi jiwa terpapar dan relasi warga rentan."
        ),
        EwsLegalBasisEntry(
            id = "permen_pupr_28_2015",
            regulationNumber = "Permen PUPR No. 28/PRT/M/2015",
            title = "Penetapan Garis Sempadan Sungai & Pemantauan DAS",
            keyProvision = "Pengukuran tinggi muka air (AWLR/peilschaal) dan curah hujan hulu menjadi dasar siaga luapan DAS Manjunto, Selagan, Air Dikit, dan Air Bantal.",
            operationalImpact = "Terhubung langsung dengan pencatatan pos hidrologi BWS Sumatera VII dan Dinas PUPR Mukomuko."
        ),
        EwsLegalBasisEntry(
            id = "perda_rtrw_12_2025_ews",
            regulationNumber = "Perda Kab. Mukomuko No. 12 Tahun 2025",
            title = "Rencana Tata Ruang Wilayah (KRB Kabupaten)",
            keyProvision = "Poligon Kawasan Rawan Bencana (tsunami pesisir, banjir DAS, longsor) menjadi acuan zonasi evakuasi dan prioritas jemput.",
            operationalImpact = "Menampilkan poligon spasial interaktif pada peta OSM agar petugas melihat jarak sensor terhadap zona merah."
        ),
        EwsLegalBasisEntry(
            id = "permendagri_83_2022_ews",
            regulationNumber = "Permendagri No. 83 Tahun 2022",
            title = "Klasifikasi Arsip Kebencanaan Kode 300.2.8",
            keyProvision = "Catatan riwayat pembacaan sensor, pengubahan ambang, dan log uji eskalasi disimpan secara append-only tanpa penghapusan.",
            operationalImpact = "Tabel riwayat pembacaan EWS dan aturan Firestore mengunci operasi update/delete."
        ),
        EwsLegalBasisEntry(
            id = "uu_27_2022_ews",
            regulationNumber = "UU No. 27 Tahun 2022 (UU PDP)",
            title = "Pelindungan Data Pribadi pada Agregat Keterpaparan",
            keyProvision = "Kalkulasi jiwa terpapar pada overlay KRB hanya menampilkan jumlah agregat wilayah tanpa membuka identitas individu warga.",
            operationalImpact = "Integrasi ke modul Prioritas Evakuasi Warga Rentan tetap dalam bentuk angka agregat non-PII."
        )
    )
}

object KrbGeoJsonParser {

    /**
     * Mem-parsing dokumen GeoJSON `FeatureCollection` (termasuk `res/raw/krb_mukomuko.geojson`)
     * menjadi daftar `KrbPolygonFeature` lengkap dengan koordinat poligon [lat, lon] & populasi terpapar.
     */
    fun parseFeatureCollection(rawJson: String): List<KrbPolygonFeature> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(rawJson)
            if (!root.optString("type").equals("FeatureCollection", ignoreCase = true)) {
                return@runCatching emptyList()
            }
            val features = root.optJSONArray("features") ?: return@runCatching emptyList()
            val result = mutableListOf<KrbPolygonFeature>()
            for (i in 0 until features.length()) {
                val feat = features.optJSONObject(i) ?: continue
                val props = feat.optJSONObject("properties") ?: JSONObject()
                val geom = feat.optJSONObject("geometry") ?: continue
                val geomType = geom.optString("type")
                val coordsArray = geom.optJSONArray("coordinates") ?: continue

                val ringPoints = mutableListOf<GeoPointCoord>()
                if (geomType.equals("Polygon", ignoreCase = true) && coordsArray.length() > 0) {
                    val outerRing = coordsArray.optJSONArray(0)
                    if (outerRing != null) {
                        for (j in 0 until outerRing.length()) {
                            val pt = outerRing.optJSONArray(j) ?: continue
                            if (pt.length() >= 2) {
                                val lon = pt.optDouble(0, Double.NaN)
                                val lat = pt.optDouble(1, Double.NaN)
                                if (!lat.isNaN() && !lon.isNaN() && lat in -90.0..90.0 && lon in -180.0..180.0) {
                                    ringPoints.add(GeoPointCoord(latitude = lat, longitude = lon))
                                }
                            }
                        }
                    }
                } else if (geomType.equals("MultiPolygon", ignoreCase = true) && coordsArray.length() > 0) {
                    val firstPoly = coordsArray.optJSONArray(0)
                    val outerRing = firstPoly?.optJSONArray(0)
                    if (outerRing != null) {
                        for (j in 0 until outerRing.length()) {
                            val pt = outerRing.optJSONArray(j) ?: continue
                            if (pt.length() >= 2) {
                                val lon = pt.optDouble(0, Double.NaN)
                                val lat = pt.optDouble(1, Double.NaN)
                                if (!lat.isNaN() && !lon.isNaN() && lat in -90.0..90.0 && lon in -180.0..180.0) {
                                    ringPoints.add(GeoPointCoord(latitude = lat, longitude = lon))
                                }
                            }
                        }
                    }
                }

                if (ringPoints.size < 3) continue
                val district = props.optString("district", "Kota Mukomuko").ifBlank { "Kota Mukomuko" }
                val hazard = props.optString("hazard", "Zona Rawan Bencana").ifBlank { "Zona Rawan Bencana" }
                val riskLevel = KrbRiskLevel.fromCode(props.optString("riskLevel", "TINGGI"))
                val colorHex = props.optString("colorRgb", if (riskLevel == KrbRiskLevel.TINGGI) "#DC2626" else "#FBBF24")
                val exposed = props.optInt("exposedPopulation", 0).coerceAtLeast(0)
                val desc = props.optString("description", "")

                result.add(
                    KrbPolygonFeature(
                        zoneId = "GEOJSON-KRB-${String.format(Locale.US, "%02d", i + 1)}",
                        zoneName = hazard,
                        district = district,
                        hazardType = hazard,
                        riskLevel = riskLevel,
                        colorRgbHex = colorHex,
                        exposedPopulation = exposed,
                        description = desc,
                        polygonPoints = ringPoints,
                        sourceTag = "GEOJSON_RES_RAW"
                    )
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    /**
     * Memeriksa apakah titik koordinat (sensor EWS) berada di dalam bounding box atau jarak dekat (±5 km) poligon KRB.
     */
    fun isPointNearPolygon(lat: Double, lon: Double, polygon: KrbPolygonFeature, marginDegrees: Double = 0.045): Boolean {
        if (polygon.polygonPoints.isEmpty()) return false
        val minLat = polygon.polygonPoints.minOf { it.latitude } - marginDegrees
        val maxLat = polygon.polygonPoints.maxOf { it.latitude } + marginDegrees
        val minLon = polygon.polygonPoints.minOf { it.longitude } - marginDegrees
        val maxLon = polygon.polygonPoints.maxOf { it.longitude } + marginDegrees
        return lat in minLat..maxLat && lon in minLon..maxLon
    }
}

object EwsTelemetryEvaluator {

    fun canManageEws(role: String?): Boolean {
        val clean = role?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat")) {
            return false
        }
        return listOf(
            "manajer", "pusdalops", "kalak", "kepala pelaksana", "pengawas", "supervisor",
            "kabid", "sekretaris", "koord", "administrasi", "operator", "trc",
            "pupr", "bbws", "logistik", "posko", "relawan"
        ).any { lower.contains(it) }
    }

    fun canConfigureStationThresholds(role: String?): Boolean {
        val clean = role?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat") || lower.contains("relawan")) {
            return false
        }
        return listOf(
            "manajer", "pusdalops", "kalak", "kepala pelaksana", "pengawas",
            "supervisor", "kabid", "sekretaris", "koord. administrasi", "operator", "pupr", "bbws"
        ).any { lower.contains(it) }
    }

    fun evaluateStatus(
        value: Double,
        waspadaThreshold: Double,
        siagaThreshold: Double,
        awasThreshold: Double
    ): EwsAlertStatus {
        if (value.isNaN() || value < 0.0) return EwsAlertStatus.NORMAL
        return when {
            value >= awasThreshold -> EwsAlertStatus.AWAS
            value >= siagaThreshold -> EwsAlertStatus.SIAGA
            value >= waspadaThreshold -> EwsAlertStatus.WASPADA
            else -> EwsAlertStatus.NORMAL
        }
    }

    fun validateSensorInput(
        officerRole: String,
        sensorName: String,
        district: String,
        waspadaThreshold: Double,
        siagaThreshold: Double,
        awasThreshold: Double,
        currentValue: Double,
        batteryPct: Int,
        latitude: Double,
        longitude: Double
    ): Result<Unit> {
        if (!canManageEws(officerRole)) {
            return Result.failure(SecurityException("RBAC: Pengelolaan sensor EWS hanya untuk petugas BPBD / PUPR / TRC."))
        }
        if (sensorName.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Nama stasiun/sensor EWS minimal 4 karakter."))
        }
        if (district.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("Kecamatan lokasi sensor wajib dipilih."))
        }
        if (waspadaThreshold <= 0.0 || siagaThreshold <= waspadaThreshold || awasThreshold <= siagaThreshold) {
            return Result.failure(IllegalArgumentException("Ambang harus berurutan: 0 < Waspada < Siaga < Awas."))
        }
        if (currentValue.isNaN() || currentValue < 0.0 || currentValue > 50_000.0) {
            return Result.failure(IllegalArgumentException("Nilai pembacaan sensor tidak valid (harus 0–50.000)."))
        }
        if (batteryPct !in 0..100) {
            return Result.failure(IllegalArgumentException("Persentase baterai harus 0–100%."))
        }
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0 || (abs(latitude) < 0.001 && abs(longitude) < 0.001)) {
            return Result.failure(IllegalArgumentException("Koordinat GPS stasiun EWS tidak valid."))
        }
        return Result.success(Unit)
    }

    fun validateReadingInput(
        officerRole: String,
        sensorId: String,
        readingValue: Double
    ): Result<Unit> {
        if (!canManageEws(officerRole)) {
            return Result.failure(SecurityException("RBAC: Pencatatan pembacaan telemetri hanya untuk petugas berwenang."))
        }
        if (sensorId.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("ID stasiun EWS tidak boleh kosong."))
        }
        if (readingValue.isNaN() || readingValue < 0.0 || readingValue > 50_000.0) {
            return Result.failure(IllegalArgumentException("Nilai pembacaan tidak valid (harus ≥ 0)."))
        }
        return Result.success(Unit)
    }

    data class SensorSummaryMetric(
        val sensorId: String,
        val district: String,
        val statusCode: String,
        val isSimulation: Boolean,
        val latitude: Double,
        val longitude: Double
    )

    fun computeExposedPopulationSummary(
        polygons: List<KrbPolygonFeature>,
        sensors: List<SensorSummaryMetric>,
        crossLinkedVulnerableResidents: Int = 0
    ): EwsExposedPopulationSummary {
        val riskPolygons = polygons.filter { it.riskLevel != KrbRiskLevel.AMAN }
        val activeAlertSensorsList = sensors.filter {
            val st = EwsAlertStatus.fromCode(it.statusCode)
            st == EwsAlertStatus.WASPADA || st == EwsAlertStatus.SIAGA || st == EwsAlertStatus.AWAS
        }
        val alertedDistricts = activeAlertSensorsList.map { it.district.trim() }.filter { it.isNotBlank() }.distinct()

        val alertedExposedPop = riskPolygons.filter { poly ->
            val districtMatch = alertedDistricts.any { d ->
                poly.district.equals(d, ignoreCase = true) ||
                    poly.zoneName.contains(d, ignoreCase = true)
            }
            val spatialMatch = activeAlertSensorsList.any { s ->
                KrbGeoJsonParser.isPointNearPolygon(s.latitude, s.longitude, poly)
            }
            districtMatch || spatialMatch
        }.sumOf { it.exposedPopulation }

        return EwsExposedPopulationSummary(
            totalPolygons = polygons.size,
            geoJsonPolygonsWithGeometry = polygons.count { it.polygonPoints.size >= 3 },
            totalRiskExposedPopulation = riskPolygons.sumOf { it.exposedPopulation },
            alertedExposedPopulation = alertedExposedPop,
            activeAlertDistricts = alertedDistricts,
            totalSensors = sensors.size,
            activeAlertSensors = activeAlertSensorsList.size,
            awasSensors = sensors.count { EwsAlertStatus.fromCode(it.statusCode) == EwsAlertStatus.AWAS },
            simulatedSensorsCount = sensors.count { it.isSimulation },
            realTelemetrySensorsCount = sensors.count { !it.isSimulation },
            crossLinkedVulnerableResidents = crossLinkedVulnerableResidents.coerceAtLeast(0)
        )
    }

    fun formatTimestampWib(millis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date(millis))
    }

    fun buildEwsNonPiiShareReport(
        summary: EwsExposedPopulationSummary,
        polygons: List<KrbPolygonFeature>,
        sensorLabels: List<String>
    ): String = buildString {
        appendLine("LAPORAN TELEMETRI EWS & OVERLAY KRB GEOJSON (NON-PII)")
        appendLine("BPBD Kabupaten Mukomuko • Kode Arsip: 300.2.8 • Perka BNPB 3/2016")
        appendLine("Pemutakhiran: ${formatTimestampWib(System.currentTimeMillis())}")
        appendLine("========================================")
        appendLine("• Stasiun EWS Aktif       : ${summary.totalSensors} (Waspada/Siaga/Awas: ${summary.activeAlertSensors}, Awas: ${summary.awasSensors})")
        appendLine("• Sumber Data             : ${summary.realTelemetrySensorsCount} Telemetri Nyata/Lapangan • ${summary.simulatedSensorsCount} Mode Simulasi Uji")
        appendLine("• Poligon KRB GeoJSON     : ${summary.totalPolygons} zona (${summary.geoJsonPolygonsWithGeometry} poligon spasial krb_mukomuko.geojson)")
        appendLine("• Total Terpapar Zona KRB : ${summary.totalRiskExposedPopulation} jiwa (Dalam Radius Waspada/Siaga: ${summary.alertedExposedPopulation} jiwa)")
        if (summary.crossLinkedVulnerableResidents > 0) {
            appendLine("• Warga Rentan Terdata    : ${summary.crossLinkedVulnerableResidents} jiwa (Non-PII Tab 22)")
        }
        if (sensorLabels.isNotEmpty()) {
            appendLine("----------------------------------------")
            appendLine("RINGKASAN STASIUN:")
            sensorLabels.take(8).forEach { appendLine("- $it") }
        }
        if (polygons.isNotEmpty()) {
            appendLine("----------------------------------------")
            appendLine("ZONASI KRB MUKOMUKO:")
            polygons.take(6).forEach { p ->
                appendLine("- [${p.riskLevel.code}] ${p.district}: ${p.zoneName} (±${p.exposedPopulation} jiwa)")
            }
        }
        appendLine("----------------------------------------")
        appendLine("Dasar Hukum: UU 24/2007 • PP 21/2008 • Perka BNPB 3/2016 • Perka 2/2012 • Permen PUPR 28/2015 • RTRW 12/2025 • Permendagri 83/2022 • UU PDP 27/2022.")
    }.trim()
}
