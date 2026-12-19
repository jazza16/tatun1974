package com.example.model

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class RoadBlockObstacleType(val code: String, val label: String) {
    FLOOD("FLOOD", "Genangan / Banjir Bandang"),
    LANDSLIDE("LANDSLIDE", "Longsor Tebing / Material"),
    FALLEN_TREE("FALLEN_TREE", "Pohon Tumbang"),
    BRIDGE_COLLAPSE("BRIDGE_COLLAPSE", "Jembatan Putus / Rusak"),
    DEBRIS_EARTHQUAKE("DEBRIS_EARTHQUAKE", "Reruntuhan / Retakan Gempa"),
    OTHER("OTHER", "Hambatan Lainnya");

    companion object {
        fun fromCode(code: String?): RoadBlockObstacleType =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: OTHER
    }
}

enum class RoadBlockStatus(val code: String, val label: String) {
    ACTIVE_BLOCKED("ACTIVE_BLOCKED", "Putus / Tertutup Total"),
    PARTIAL_PASSABLE("PARTIAL_PASSABLE", "Buka-Tutup / Terbatas"),
    CLEARED("CLEARED", "Sudah Dibuka / Aman");

    companion object {
        fun fromCode(code: String?): RoadBlockStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: ACTIVE_BLOCKED
    }
}

enum class SarGridStatus(val code: String, val label: String) {
    PLANNED("PLANNED", "Direncanakan"),
    SEARCHING("SEARCHING", "Pencarian Aktif"),
    CLEARED_NEGATIVE("CLEARED_NEGATIVE", "Sapu Bersih (Nihil)"),
    VICTIM_FOUND("VICTIM_FOUND", "Temuan Korban / Evakuasi");

    companion object {
        fun fromCode(code: String?): SarGridStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: PLANNED
    }
}

enum class SarPriorityLevel(val code: String, val label: String) {
    P1_KRITIS("P1_KRITIS", "P1 Kritis"),
    P2_TINGGI("P2_TINGGI", "P2 Tinggi"),
    P3_SEDANG("P3_SEDANG", "P3 Sedang");

    companion object {
        fun fromCode(code: String?): SarPriorityLevel =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: P2_TINGGI
    }
}

data class RoutingLegalBasisEntry(
    val id: String,
    val regulationNumber: String,
    val title: String,
    val keyProvision: String,
    val operationalImpact: String
)

data class TurnByTurnStep(
    val instruction: String,
    val streetName: String,
    val distanceMeters: Double,
    val durationSeconds: Double
)

data class RoadBlockCoordinate(
    val blockId: String,
    val title: String,
    val latitude: Double,
    val longitude: Double,
    val statusCode: String
)

data class ComputedEvacuationRoute(
    val originLabel: String,
    val destinationLabel: String,
    val distanceKm: Double,
    val durationMinutes: Int,
    val sourceTag: String, // "OSRM_LIVE", "OSRM_DETOUR_LIVE", "OFFLINE_ESTIMATE"
    val avoidsRoadBlockCount: Int,
    val polylinePoints: List<GeoPointCoord>,
    val turnByTurnSteps: List<TurnByTurnStep>,
    val warningMessage: String = ""
)

data class RoutingAndSarSummary(
    val totalRoadBlocks: Int,
    val activeBlockedCount: Int,
    val partialPassableCount: Int,
    val clearedBlocksCount: Int,
    val totalSarGrids: Int,
    val activeSearchingGrids: Int,
    val clearedGrids: Int,
    val totalVictimFound: Int,
    val simulatedItemsCount: Int,
    val realFieldItemsCount: Int
)

object RoutingAndSarLegalBasisCatalog {
    val ALL_REGULATIONS: List<RoutingLegalBasisEntry> = listOf(
        RoutingLegalBasisEntry(
            id = "uu_24_2007_evac",
            regulationNumber = "UU No. 24 Tahun 2007 (Ps. 48 & 49)",
            title = "Penyelamatan, Evakuasi & Pemulihan Prasarana Vital",
            keyProvision = "Penanganan darurat meliputi pencarian dan penyelamatan korban, pertolongan darurat, serta pemulihan akses jalur evakuasi prioritas.",
            operationalImpact = "Blokade jalan terverifikasi langsung mengalihkan rute evakuasi menuju TES/TEA terdekat."
        ),
        RoutingLegalBasisEntry(
            id = "uu_29_2014_sar",
            regulationNumber = "UU No. 29 Tahun 2014 (Ps. 29 & 34)",
            title = "Pencarian dan Pertolongan (Operasi SAR Gabungan)",
            keyProvision = "Pembagian sektor/grid pencarian terkoordinasi antara Basarnas, BPBD, TNI, Polri, dan potensi SAR dalam operasi 7 hari.",
            operationalImpact = "Grid SAR memantau status sapu bersih, unit pelaksana, dan jumlah temuan korban secara konsisten."
        ),
        RoutingLegalBasisEntry(
            id = "pp_21_2008_tes",
            regulationNumber = "PP No. 21 Tahun 2008 (Ps. 26 & 31)",
            title = "Penyelenggaraan PB — Jalur & Tempat Evakuasi",
            keyProvision = "Evakuasi korban dan masyarakat diarahkan menuju tempat evakuasi sementara (TES) dan tempat evakuasi akhir (TEA) yang aman.",
            operationalImpact = "Routing dinamis menautkan titik awal warga ke TES/TEA terverifikasi di Kabupaten Mukomuko."
        ),
        RoutingLegalBasisEntry(
            id = "perka_bnpb_3_2016_sar",
            regulationNumber = "Perka BNPB No. 3 Tahun 2016",
            title = "Sistem Komando Penanganan Darurat Bencana",
            keyProvision = "Sektorisasi lapangan wajib terdokumentasi jelas di bawah Pos Komando dan dilaporkan rutin ke Pusdalops-PB.",
            operationalImpact = "Jumlah blokade aktif, grid pencarian, dan temuan korban teragregasi otomatis ke Laporan Harian Pusdalops."
        ),
        RoutingLegalBasisEntry(
            id = "permen_pupr_13_2011",
            regulationNumber = "Permen PUPR No. 13/PRT/M/2011",
            title = "Tata Cara Pemeliharaan & Penanganan Jalan Darurat",
            keyProvision = "Hambatan jalan akibat banjir, longsor, atau jembatan putus dicatat tingkat keparahannya dan rekomendasi jalur alternatifnya.",
            operationalImpact = "Formulir blokade jalan merekam jenis hambatan, koordinat GPS, status buka-tutup, dan jalur pengalihan."
        ),
        RoutingLegalBasisEntry(
            id = "perda_rtrw_12_2025_route",
            regulationNumber = "Perda Kab. Mukomuko No. 12 Tahun 2025",
            title = "RTRW — Koridor Jalur Lintas Barat & Evakuasi",
            keyProvision = "Menetapkan koridor jalan strategis lintas barat, penghubung dataran tinggi, dan titik evakuasi tsunami pesisir.",
            operationalImpact = "Rute dasar dan batas koordinat selaras dengan wilayah daratan & jalan Kabupaten Mukomuko."
        ),
        RoutingLegalBasisEntry(
            id = "permendagri_83_2022_route",
            regulationNumber = "Permendagri No. 83 Tahun 2022",
            title = "Klasifikasi Arsip Kebencanaan Kode 300.2.8",
            keyProvision = "Rekam jejak penutupan jalan dan sektor operasi SAR wajib dipertahankan sebagai arsip kebencanaan tanpa penghapusan.",
            operationalImpact = "Aturan Firestore mengunci operasi delete pada koleksi road_block_reports dan sar_search_grids."
        ),
        RoutingLegalBasisEntry(
            id = "uu_27_2022_route",
            regulationNumber = "UU No. 27 Tahun 2022 (UU PDP)",
            title = "Pelindungan Data Pribadi pada Ringkasan SAR & Rute",
            keyProvision = "Berbagi laporan situasi jalan putus dan grid SAR ke publik/OPD hanya memuat agregat lokasi & jumlah tanpa identitas korban.",
            operationalImpact = "Ekspor laporan cepat jalur & grid SAR dijamin bebas PII dan bebas nominal keuangan BTT/DSP."
        )
    )
}

object DynamicRoutingAndSarEvaluator {

    private const val EARTH_RADIUS_KM = 6371.0

    fun canManageRoadBlocks(role: String?): Boolean {
        val clean = role?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat")) {
            return false
        }
        return listOf(
            "manajer", "pusdalops", "kalak", "kepala pelaksana", "pengawas", "supervisor",
            "kabid", "sekretaris", "koord", "administrasi", "operator", "trc",
            "pupr", "dishub", "polri", "tni", "basarnas", "sar", "posko", "logistik", "relawan"
        ).any { lower.contains(it) }
    }

    fun canManageSarGrid(role: String?): Boolean {
        val clean = role?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat")) {
            return false
        }
        return listOf(
            "manajer", "pusdalops", "kalak", "kepala pelaksana", "pengawas", "supervisor",
            "kabid", "sekretaris", "koord", "operator", "trc", "basarnas", "sar", "tni", "polri", "posko"
        ).any { lower.contains(it) }
    }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_KM * c
    }

    fun validateRoadBlockInput(
        officerRole: String,
        title: String,
        district: String,
        latitude: Double,
        longitude: Double,
        bypassRecommendation: String
    ): Result<Unit> {
        if (!canManageRoadBlocks(officerRole)) {
            return Result.failure(SecurityException("RBAC: Laporan blokade jalan hanya untuk petugas BPBD / PUPR / TRC / TNI / Polri."))
        }
        if (title.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Judul hambatan jalan minimal 4 karakter."))
        }
        if (district.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("Kecamatan lokasi hambatan wajib dipilih."))
        }
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0 || (abs(latitude) < 0.001 && abs(longitude) < 0.001)) {
            return Result.failure(IllegalArgumentException("Koordinat GPS blokade jalan tidak valid."))
        }
        if (bypassRecommendation.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Rekomendasi jalur alternatif minimal 4 karakter."))
        }
        return Result.success(Unit)
    }

    fun validateSarGridInput(
        officerRole: String,
        gridCode: String,
        sectorName: String,
        district: String,
        assignedUnit: String,
        centerLat: Double,
        centerLon: Double,
        victimFoundCount: Int
    ): Result<Unit> {
        if (!canManageSarGrid(officerRole)) {
            return Result.failure(SecurityException("RBAC: Pengelolaan sektor/grid SAR hanya untuk petugas Komando / TRC / Basarnas / TNI / Polri."))
        }
        if (gridCode.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Kode Grid SAR minimal 2 karakter."))
        }
        if (sectorName.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Nama sektor SAR minimal 4 karakter."))
        }
        if (district.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("Kecamatan sektor SAR wajib dipilih."))
        }
        if (assignedUnit.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Unit pelaksana SAR wajib diisi."))
        }
        if (centerLat !in -90.0..90.0 || centerLon !in -180.0..180.0 || (abs(centerLat) < 0.001 && abs(centerLon) < 0.001)) {
            return Result.failure(IllegalArgumentException("Koordinat pusat Grid SAR tidak valid."))
        }
        if (victimFoundCount !in 0..10_000) {
            return Result.failure(IllegalArgumentException("Jumlah temuan korban harus 0–10.000 jiwa."))
        }
        return Result.success(Unit)
    }

    /**
     * Memeriksa blokade aktif mana yang berada dekat garis rute (default radius 600 m).
     */
    fun findConflictingBlocks(
        polyline: List<GeoPointCoord>,
        blocks: List<RoadBlockCoordinate>,
        thresholdKm: Double = 0.6
    ): List<RoadBlockCoordinate> {
        val activeBlocks = blocks.filter {
            RoadBlockStatus.fromCode(it.statusCode) == RoadBlockStatus.ACTIVE_BLOCKED
        }
        if (polyline.isEmpty() || activeBlocks.isEmpty()) return emptyList()
        return activeBlocks.filter { block ->
            polyline.any { pt ->
                haversineKm(pt.latitude, pt.longitude, block.latitude, block.longitude) <= thresholdKm
            }
        }
    }

    /**
     * Membuat titik pengalihan (detour) ke arah timur/pedalaman (menjauhi pesisir Samudra Hindia di barat)
     * agar percobaan routing ulang OSRM dapat melewati jalan alternatif di daratan Mukomuko.
     */
    fun suggestInlandDetourWaypoint(block: RoadBlockCoordinate, offsetDeg: Double = 0.025): GeoPointCoord {
        return GeoPointCoord(
            latitude = block.latitude + 0.008,
            longitude = block.longitude + offsetDeg
        )
    }

    fun parseOsrmRouteJson(
        rawJson: String,
        originLabel: String,
        destinationLabel: String,
        activeBlocks: List<RoadBlockCoordinate>,
        sourceTag: String = "OSRM_LIVE"
    ): ComputedEvacuationRoute? {
        if (rawJson.isBlank()) return null
        return runCatching {
            val root = JSONObject(rawJson)
            if (!root.optString("code").equals("Ok", ignoreCase = true)) return@runCatching null
            val routes = root.optJSONArray("routes") ?: return@runCatching null
            if (routes.length() == 0) return@runCatching null
            val route0 = routes.optJSONObject(0) ?: return@runCatching null

            val distMeters = route0.optDouble("distance", 0.0)
            val durSeconds = route0.optDouble("duration", 0.0)

            val polyPoints = mutableListOf<GeoPointCoord>()
            val geom = route0.optJSONObject("geometry")
            val coords = geom?.optJSONArray("coordinates")
            if (coords != null) {
                for (i in 0 until coords.length()) {
                    val pt = coords.optJSONArray(i) ?: continue
                    if (pt.length() >= 2) {
                        val lon = pt.optDouble(0, Double.NaN)
                        val lat = pt.optDouble(1, Double.NaN)
                        if (!lat.isNaN() && !lon.isNaN()) {
                            polyPoints.add(GeoPointCoord(lat, lon))
                        }
                    }
                }
            }

            val stepsList = mutableListOf<TurnByTurnStep>()
            val legs = route0.optJSONArray("legs")
            if (legs != null) {
                for (l in 0 until legs.length()) {
                    val leg = legs.optJSONObject(l) ?: continue
                    val steps = leg.optJSONArray("steps") ?: continue
                    for (s in 0 until steps.length()) {
                        val st = steps.optJSONObject(s) ?: continue
                        val maneuver = st.optJSONObject("maneuver")
                        val type = maneuver?.optString("type").orEmpty()
                        val mod = maneuver?.optString("modifier").orEmpty()
                        val street = st.optString("name", "").ifBlank { "Jalan Koridor" }
                        val sDist = st.optDouble("distance", 0.0)
                        val sDur = st.optDouble("duration", 0.0)
                        val instruction = buildIndonesianInstruction(type, mod, street)
                        stepsList.add(
                            TurnByTurnStep(
                                instruction = instruction,
                                streetName = street,
                                distanceMeters = sDist,
                                durationSeconds = sDur
                            )
                        )
                    }
                }
            }

            val conflicts = findConflictingBlocks(polyPoints, activeBlocks)
            val warning = if (conflicts.isNotEmpty()) {
                "Peringatan: rute melewati ${conflicts.size} titik blokade aktif (${conflicts.joinToString { it.title }}). Ikuti arahan TRC di lapangan."
            } else {
                ""
            }

            ComputedEvacuationRoute(
                originLabel = originLabel,
                destinationLabel = destinationLabel,
                distanceKm = (distMeters / 1000.0).coerceAtLeast(0.01),
                durationMinutes = (durSeconds / 60.0).toInt().coerceAtLeast(1),
                sourceTag = sourceTag,
                avoidsRoadBlockCount = if (sourceTag == "OSRM_DETOUR_LIVE" && conflicts.isEmpty()) {
                    activeBlocks.count { RoadBlockStatus.fromCode(it.statusCode) == RoadBlockStatus.ACTIVE_BLOCKED }.coerceAtLeast(1)
                } else {
                    0
                },
                polylinePoints = polyPoints,
                turnByTurnSteps = stepsList,
                warningMessage = warning
            )
        }.getOrNull()
    }

    private fun buildIndonesianInstruction(type: String, modifier: String, street: String): String {
        val dir = when (modifier.lowercase(Locale.ROOT)) {
            "left" -> "belok kiri"
            "right" -> "belok kanan"
            "slight left" -> "serong kiri"
            "slight right" -> "serong kanan"
            "sharp left" -> "belok tajam ke kiri"
            "sharp right" -> "belok tajam ke kanan"
            "uturn" -> "putar balik"
            "straight" -> "tetap lurus"
            else -> "lanjutkan"
        }
        return when (type.lowercase(Locale.ROOT)) {
            "depart" -> "Mulai bergerak dari $street"
            "arrive" -> "Tiba di tujuan evakuasi ($street)"
            "roundabout", "rotary" -> "Di bundaran, $dir ke $street"
            "merge" -> "Gabung jalur menuju $street"
            "fork" -> "Di persimpangan, ambil arah $dir ke $street"
            "end of road" -> "Di ujung jalan, $dir ke $street"
            else -> "${dir.replaceFirstChar { it.uppercase(Locale.ROOT) }} menuju $street"
        }
    }

    /**
     * Fallback deterministik saat luring (tanpa internet / OSRM tidak terjangkau).
     */
    fun computeOfflineDetourRoute(
        originLat: Double,
        originLon: Double,
        originLabel: String,
        destLat: Double,
        destLon: Double,
        destLabel: String,
        blocks: List<RoadBlockCoordinate>
    ): ComputedEvacuationRoute {
        val directPts = listOf(
            GeoPointCoord(originLat, originLon),
            GeoPointCoord((originLat + destLat) / 2.0, (originLon + destLon) / 2.0),
            GeoPointCoord(destLat, destLon)
        )
        val conflicts = findConflictingBlocks(directPts, blocks, thresholdKm = 1.2)
        val polyline = if (conflicts.isNotEmpty()) {
            val detour = suggestInlandDetourWaypoint(conflicts.first(), offsetDeg = 0.022)
            listOf(GeoPointCoord(originLat, originLon), detour, GeoPointCoord(destLat, destLon))
        } else {
            listOf(GeoPointCoord(originLat, originLon), GeoPointCoord(destLat, destLon))
        }
        var totalKm = 0.0
        for (i in 0 until polyline.lastIndex) {
            totalKm += haversineKm(
                polyline[i].latitude, polyline[i].longitude,
                polyline[i + 1].latitude, polyline[i + 1].longitude
            )
        }
        val roadFactorKm = (totalKm * 1.28).coerceAtLeast(0.1)
        val estMinutes = ((roadFactorKm / 28.0) * 60.0).toInt().coerceAtLeast(2)

        val steps = buildList {
            add(TurnByTurnStep("Mulai dari $originLabel (Estimasi Luring)", originLabel, 0.0, 0.0))
            if (conflicts.isNotEmpty()) {
                add(
                    TurnByTurnStep(
                        "Alihkan ke jalur daratan timur menghindari ${conflicts.first().title}",
                        "Koridor Alternatif Pedalaman",
                        (roadFactorKm * 500.0),
                        (estMinutes * 30.0)
                    )
                )
            }
            add(
                TurnByTurnStep(
                    "Menuju $destLabel mengikuti rambu evakuasi BPBD",
                    destLabel,
                    roadFactorKm * 1000.0,
                    estMinutes * 60.0
                )
            )
        }
        return ComputedEvacuationRoute(
            originLabel = originLabel,
            destinationLabel = destLabel,
            distanceKm = roadFactorKm,
            durationMinutes = estMinutes,
            sourceTag = "OFFLINE_ESTIMATE",
            avoidsRoadBlockCount = conflicts.size,
            polylinePoints = polyline,
            turnByTurnSteps = steps,
            warningMessage = if (conflicts.isNotEmpty()) {
                "Mode luring: jalur dialihkan estimasi menghindari ${conflicts.size} blokade aktif."
            } else {
                "Mode luring: menggunakan estimasi garis lurus berfaktor jalan (×1,28)."
            }
        )
    }

    fun formatTimestampWib(millis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date(millis))
    }

    fun buildNonPiiShareReport(
        summary: RoutingAndSarSummary,
        activeBlockLabels: List<String>,
        sarGridLabels: List<String>
    ): String = buildString {
        appendLine("LAPORAN JALUR EVAKUASI, BLOKADE & GRID SAR (NON-PII)")
        appendLine("BPBD Kabupaten Mukomuko • Kode Arsip: 300.2.8 • Perka BNPB 3/2016")
        appendLine("Pemutakhiran: ${formatTimestampWib(System.currentTimeMillis())}")
        appendLine("========================================")
        appendLine("• Blokade Jalan Terdata : ${summary.totalRoadBlocks} titik (Putus Total: ${summary.activeBlockedCount}, Buka-Tutup: ${summary.partialPassableCount}, Aman: ${summary.clearedBlocksCount})")
        appendLine("• Sektor / Grid SAR     : ${summary.totalSarGrids} grid (Pencarian Aktif: ${summary.activeSearchingGrids}, Sapu Bersih: ${summary.clearedGrids})")
        appendLine("• Agregat Temuan Korban : ${summary.totalVictimFound} jiwa (Non-PII)")
        appendLine("• Sumber Data           : ${summary.realFieldItemsCount} Data Lapangan • ${summary.simulatedItemsCount} Data Simulasi Awal")
        if (activeBlockLabels.isNotEmpty()) {
            appendLine("----------------------------------------")
            appendLine("BLOKADE JALAN AKTIF:")
            activeBlockLabels.take(8).forEach { appendLine("- $it") }
        }
        if (sarGridLabels.isNotEmpty()) {
            appendLine("----------------------------------------")
            appendLine("RINGKASAN GRID SAR:")
            sarGridLabels.take(8).forEach { appendLine("- $it") }
        }
        appendLine("----------------------------------------")
        appendLine("Dasar Hukum: UU 24/2007 • UU 29/2014 • PP 21/2008 • Perka BNPB 3/2016 • Permen PUPR 13/2011 • RTRW 12/2025 • Permendagri 83/2022 • UU PDP 27/2022.")
    }.trim()
}
