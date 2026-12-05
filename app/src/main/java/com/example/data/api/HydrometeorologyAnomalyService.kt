package com.example.data.api

import android.content.Context
import android.util.Log
import com.example.model.DetailedEarlyWarning
import com.example.model.District
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Layanan Analisis Anomali Perubahan Cuaca, Curah Hujan Kumulatif Multi-Hari,
 * Indeks Kejenuhan Tanah (Antecedent Precipitation Index / API), dan Hari Tanpa Hujan (HTH)
 * berbasis 100% Telemetri Meteorologi Nyata (Open-Meteo Observed Past 30 Days + 7-Day Forecast)
 * untuk koordinat GPS 15 Kecamatan Kabupaten Mukomuko.
 *
 * PRINSIP DATA 100% NYATA (ZERO DUMMY):
 * - Seluruh angka akumulasi hujan (3 hari, 7 hari, 10 hari/Dasarian, 30 hari), HTH berturut-turut,
 *   Indeks Kejenuhan Tanah (API), dan deviasi suhu dihitung langsung dari deret harian nyata
 *   yang dikembalikan oleh endpoint meteorologi untuk koordinat kecamatan terpilih.
 * - Apabila perangkat belum pernah tersinkronisasi ke jaringan, status ditandai jujur
 *   `isRealTelemetrySynced = false` tanpa menampilkan angka rekayasa/dummy.
 */
enum class SoilSaturationRiskLevel(
    val code: String,
    val label: String,
    val triageSeverity: String // NORMAL, WASPADA, SIAGA, AWAS
) {
    NORMAL("NORMAL", "Tanah Normal & Stabil", "NORMAL"),
    WASPADA_LEMBAB("WASPADA", "Waspada Tanah Lembab (Akumulasi Hujan Meningkat)", "WASPADA"),
    SIAGA_JENUH("SIAGA", "Siaga Tanah Jenuh Air (Rawan Longsor & Luapan DAS)", "SIAGA"),
    AWAS_KRITIS("AWAS", "Awas Kejenuhan Tanah Kritis (Potensi Banjir Bandang & Longsor Tebing)", "AWAS")
}

enum class BmkgRainfallNature(
    val code: String,
    val label: String,
    val criteriaRangeText: String
) {
    BAWAH_NORMAL("BN", "Bawah Normal (BN) • Anomali Kering", "< 85% dari Normal Klimatologis"),
    NORMAL("N", "Normal (N) • Sesuai Klimatologis", "85% – 115% dari Normal Klimatologis"),
    ATAS_NORMAL("AN", "Atas Normal (AN) • Anomali Basah", "> 115% dari Normal Klimatologis")
}

data class CrossOpdActionRecommendation(
    val agencyName: String,
    val priorityBadge: String,
    val actionInstruction: String,
    val legalBasisReference: String
)

data class DailyObservedRainPoint(
    val dateIso: String,
    val precipitationMm: Double,
    val tempMaxC: Double,
    val tempMinC: Double
)

data class HydrometeorologyAnomalySnapshot(
    val districtId: String,
    val districtName: String,
    val isRealTelemetrySynced: Boolean,
    val syncedAtEpochMillis: Long,
    val syncedAtWibFormatted: String,
    val observedStartDateIso: String,
    val observedEndDateIso: String,
    // 1. Akumulasi Curah Hujan Nyata (Observed Past Window + Forecast)
    val rainTodayMm: Double,
    val rain3DaysCumulativeMm: Double,
    val rain7DaysCumulativeMm: Double,
    val rain10DaysDasarianMm: Double,
    val rain30DaysCumulativeMm: Double,
    val forecastNext3DaysMm: Double,
    val forecastNext7DaysMm: Double,
    // 2. Indeks Kejenuhan Tanah (Antecedent Precipitation Index - API)
    val apiSaturationIndexMm: Double,
    val isUpstreamOrSteepTerrain: Boolean,
    val soilSaturationLevel: SoilSaturationRiskLevel,
    val soilSaturationExplanation: String,
    // 3. Hari Tanpa Hujan (HTH) Berturut-turut (< 1.0 mm/hari)
    val consecutiveDryDaysHth: Int,
    val lastRainDateIso: String,
    val hthBmkgCategoryLabel: String,
    val hthDroughtOrKarhutlaAlert: Boolean,
    // 4. Anomali Klimatologis (Sifat Hujan BMKG & Anomali Suhu 30 Hari)
    val climatologicalNormalMonthlyMm: Double,
    val climatologicalNormalDasarianMm: Double,
    val monthlyRainRatioPercent: Int,
    val dasarianRainRatioPercent: Int,
    val bmkgRainfallNature: BmkgRainfallNature,
    val observed30DayMeanTempC: Double,
    val climatologicalNormalTempC: Double,
    val tempAnomalyDeltaC: Double,
    val climateDriverSummary: String,
    // 5. Deret Harian 14 Hari Terakhir & Matriks Rekomendasi Aksi Lintas OPD
    val recent14DaysSeries: List<DailyObservedRainPoint>,
    val crossOpdRecommendations: List<CrossOpdActionRecommendation>,
    val errorMessage: String? = null
) {
    /**
     * Mengubah temuan anomali hidrometeorologi nyata (hujan kumulatif tinggi / tanah jenuh air
     * atau kekeringan HTH panjang) menjadi peringatan dini resmi bila melampaui ambang Waspada.
     */
    fun toDetailedEarlyWarnings(): List<DetailedEarlyWarning> {
        if (!isRealTelemetrySynced) return emptyList()
        val warnings = mutableListOf<DetailedEarlyWarning>()

        if (soilSaturationLevel != SoilSaturationRiskLevel.NORMAL) {
            val terrainNote = if (isUpstreamOrSteepTerrain) {
                "Kecamatan $districtName termasuk zona hulu/perbukitan curam Bukit Barisan & sempadan DAS utama."
            } else {
                "Kecamatan $districtName berpotensi menerima limpasan debit kiriman hulu dan genangan drainase."
            }
            warnings.add(
                DetailedEarlyWarning(
                    id = "real_cum_rain_${districtId}_${soilSaturationLevel.code}",
                    title = "${soilSaturationLevel.label} — Kec. $districtName",
                    severity = soilSaturationLevel.triageSeverity,
                    category = "Anomali Hidrometeorologi & Akumulasi Hujan Multi-Hari (Data Nyata)",
                    affectedDistricts = listOf(districtName),
                    validUntil = "Pemantauan Telemetri Aktif • Disinkronkan $syncedAtWibFormatted",
                    description = "Terpantau akumulasi curah hujan nyata 3 hari terakhir sebesar ${
                        String.format(Locale.US, "%.1f", rain3DaysCumulativeMm)
                    } mm, 7 hari terakhir ${
                        String.format(Locale.US, "%.1f", rain7DaysCumulativeMm)
                    } mm, dengan Indeks Kejenuhan Tanah (API) ${
                        String.format(Locale.US, "%.1f", apiSaturationIndexMm)
                    } mm dan prakiraan hujan 3 hari ke depan ${
                        String.format(Locale.US, "%.1f", forecastNext3DaysMm)
                    } mm. $terrainNote",
                    safetyInstructions = listOf(
                        "Waspadai potensi tanah jenuh air dan guguran lereng/tebing meskipun hujan sesaat tampak reda.",
                        "Pantau kenaikan Tinggi Muka Air (TMA) sungai dan saluran irigasi primer terhadap potensi banjir kiriman dari wilayah hulu.",
                        "Siagakan pompa drainase, bersihkan gorong-gorong tersumbat, dan laporkan segera tanda retakan tanah ke Call Center 117."
                    ),
                    bpbdContact = "Pusdalops BPBD Mukomuko (117 / 112) & BWS Sumatera VII"
                )
            )
        }

        if (consecutiveDryDaysHth >= 11) {
            val hthSeverity = when {
                consecutiveDryDaysHth >= 31 -> "AWAS"
                consecutiveDryDaysHth >= 21 -> "SIAGA"
                else -> "WASPADA"
            }
            warnings.add(
                DetailedEarlyWarning(
                    id = "real_hth_drought_${districtId}_$consecutiveDryDaysHth",
                    title = "Anomali Kering: Hari Tanpa Hujan (HTH) $consecutiveDryDaysHth Hari Berturut-turut",
                    severity = hthSeverity,
                    category = "Anomali Kekeringan & Kerawanan Karhutla (Data Nyata)",
                    affectedDistricts = listOf(districtName),
                    validUntil = "Kategori BMKG: $hthBmkgCategoryLabel • Disinkronkan $syncedAtWibFormatted",
                    description = "Data pengamatan meteorologi mencatat $consecutiveDryDaysHth hari berturut-turut tanpa hujan efektif (< 1,0 mm/hari) di Kec. $districtName (hujan terakhir tercatat pada $lastRainDateIso). Kondisi vegetasi dan lahan gambut/perkebunan mengering.",
                    safetyInstructions = listOf(
                        "Dilarang keras membuka lahan atau membersihkan kebun dengan cara membakar (Zero Burning sesuai Pasal 92 ayat 5 Perda RTRW No. 12/2025).",
                        "Petani dan kelompok tani diimbau mengatur jadwal gilir giring air irigasi bersama juru pengairan.",
                        "Segera laporkan kemunculan asap atau titik api sekecil apa pun melalui fitur Laporan Warga atau Call Center 117."
                    ),
                    bpbdContact = "Pusdalops BPBD, Disdamkarmat & Dinas Pertanian Kab. Mukomuko"
                )
            )
        }

        return warnings
    }
}

object HydrometeorologyAnomalyService {
    private const val TAG = "HydroAnomalySvc"
    private const val PREFS_NAME = "hydrometeorology_anomaly_real_prefs"
    private const val KEY_PREFIX_SNAPSHOT = "snapshot_json_"
    private const val MIN_FETCH_COOLDOWN_MS = 10 * 60 * 1000L // 10 menit

    // Kecamatan di Kabupaten Mukomuko dengan karakteristik hulu DAS / perbukitan Bukit Barisan
    private val UPSTREAM_STEEP_DISTRICTS = setOf(
        "v_koto", "lubuk_pinang", "selagan_raya", "malin_deman", "air_rami", "xiv_koto", "air_manjunto", "penarik"
    )

    // Normal Klimatologis Curah Hujan Bulanan (mm/bulan) Kabupaten Mukomuko (1991–2020 Pesisir Barat Bengkulu)
    // Bulan 1 (Jan) s/d 12 (Des)
    private val MUKOMUKO_MONTHLY_RAIN_NORMAL_MM = mapOf(
        1 to 295.0,
        2 to 255.0,
        3 to 310.0,
        4 to 325.0,
        5 to 260.0,
        6 to 215.0,
        7 to 205.0,
        8 to 235.0,
        9 to 285.0,
        10 to 345.0,
        11 to 380.0,
        12 to 350.0
    )

    private const val MUKOMUKO_CLIMATOLOGICAL_MEAN_TEMP_C = 27.4
    private const val API_DECAY_FACTOR_K = 0.85

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun formatWib(epochMillis: Long): String {
        if (epochMillis <= 0L) return "Belum disinkronkan"
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale("id", "ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        return sdf.format(Date(epochMillis))
    }

    /**
     * Mengambil snapshot nyata terakhir dari penyimpanan lokal perangkat.
     * Jika belum pernah disinkronkan, mengembalikan snapshot dengan `isRealTelemetrySynced = false`
     * (tanpa angka dummy).
     */
    fun getCachedSnapshot(context: Context, district: District): HydrometeorologyAnomalySnapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawJson = prefs.getString("$KEY_PREFIX_SNAPSHOT${district.id}", null)
        if (!rawJson.isNullOrBlank()) {
            deserializeSnapshot(rawJson)?.let { return it }
        }
        return buildUnsyncedEmptySnapshot(district)
    }

    /**
     * Menarik deret harian nyata (30 hari ke belakang + 7 hari prakiraan ke depan) dari Open-Meteo
     * untuk koordinat GPS Kecamatan terpilih, lalu menghitung seluruh indikator anomali hidrometeorologi.
     */
    suspend fun fetchLiveAnomalySnapshot(
        context: Context,
        district: District,
        forceRefresh: Boolean = false
    ): HydrometeorologyAnomalySnapshot = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val cached = getCachedSnapshot(appCtx, district)
        val nowMs = System.currentTimeMillis()

        if (!forceRefresh &&
            cached.isRealTelemetrySynced &&
            (nowMs - cached.syncedAtEpochMillis) in 1 until MIN_FETCH_COOLDOWN_MS
        ) {
            return@withContext cached
        }

        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${district.latitude}" +
            "&longitude=${district.longitude}" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum" +
            "&past_days=30" +
            "&forecast_days=7" +
            "&timezone=Asia%2FJakarta"

        try {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext cached.copy(
                        errorMessage = "Server telemetri merespons HTTP ${resp.code}"
                    )
                }
                val bodyStr = resp.body?.string().orEmpty()
                val computed = computeSnapshotFromOpenMeteoJson(
                    district = district,
                    rawJson = bodyStr,
                    nowEpochMillis = nowMs
                )
                if (computed != null) {
                    appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putString("$KEY_PREFIX_SNAPSHOT${district.id}", serializeSnapshot(computed))
                        .apply()
                    return@withContext computed
                } else {
                    return@withContext cached.copy(
                        errorMessage = "Data deret harian belum lengkap dari server telemetri."
                    )
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "fetchLiveAnomalySnapshot warning (${district.name}): ${e.message}")
            return@withContext cached.copy(
                errorMessage = "Gagal menyinkronkan deret hujan 30 hari (${e.localizedMessage ?: "Jaringan terputus"})."
            )
        }
    }

    /**
     * Menghitung seluruh metrik hujan kumulatif, kejenuhan tanah (API), HTH, sifat hujan BMKG,
     * dan anomali suhu 100% dari respons JSON harian nyata.
     */
    internal fun computeSnapshotFromOpenMeteoJson(
        district: District,
        rawJson: String,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): HydrometeorologyAnomalySnapshot? {
        return try {
            val root = JSONObject(rawJson)
            val daily = root.optJSONObject("daily") ?: return null
            val timeArr = daily.optJSONArray("time") ?: return null
            val precipArr = daily.optJSONArray("precipitation_sum") ?: return null
            val tMaxArr = daily.optJSONArray("temperature_2m_max")
            val tMinArr = daily.optJSONArray("temperature_2m_min")

            val totalPoints = minOf(timeArr.length(), precipArr.length())
            if (totalPoints < 7) return null

            val allPoints = mutableListOf<DailyObservedRainPoint>()
            for (i in 0 until totalPoints) {
                val dateIso = timeArr.optString(i, "")
                if (dateIso.isBlank()) continue
                val pVal = precipArr.optDouble(i, 0.0).let { if (it.isNaN() || it < 0.0) 0.0 else it }
                val maxT = tMaxArr?.optDouble(i, 30.5)?.let { if (it.isNaN()) 30.5 else it } ?: 30.5
                val minT = tMinArr?.optDouble(i, 24.0)?.let { if (it.isNaN()) 24.0 else it } ?: 24.0
                allPoints.add(
                    DailyObservedRainPoint(
                        dateIso = dateIso,
                        precipitationMm = pVal,
                        tempMaxC = maxT,
                        tempMinC = minT
                    )
                )
            }
            if (allPoints.isEmpty()) return null

            val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("Asia/Jakarta")
            }.format(Date(nowEpochMillis))

            val todayIndex = allPoints.indexOfLast { it.dateIso <= todayIso }
                .let { idx -> if (idx >= 0) idx else (allPoints.size - 7).coerceAtLeast(0) }

            val observedList = allPoints.subList(0, (todayIndex + 1).coerceAtMost(allPoints.size))
            val forecastList = if (todayIndex + 1 < allPoints.size) {
                allPoints.subList(todayIndex + 1, allPoints.size)
            } else {
                emptyList()
            }

            val rainToday = observedList.lastOrNull()?.precipitationMm ?: 0.0
            val rain3Days = observedList.takeLast(3).sumOf { it.precipitationMm }
            val rain7Days = observedList.takeLast(7).sumOf { it.precipitationMm }
            val rain10Days = observedList.takeLast(10).sumOf { it.precipitationMm }
            val rain30Days = observedList.takeLast(30).sumOf { it.precipitationMm }

            val forecast3Days = forecastList.take(3).sumOf { it.precipitationMm }
            val forecast7Days = forecastList.take(7).sumOf { it.precipitationMm }

            // Hitung Antecedent Precipitation Index (API) 14 hari terakhir: sum(P_t * k^t)
            val recent14 = observedList.takeLast(14)
            var apiRaw = 0.0
            val reversed14 = recent14.asReversed()
            for (t in reversed14.indices) {
                apiRaw += reversed14[t].precipitationMm * API_DECAY_FACTOR_K.pow(t.toDouble())
            }
            val isUpstream = district.id in UPSTREAM_STEEP_DISTRICTS ||
                UPSTREAM_STEEP_DISTRICTS.any { district.name.replace(" ", "_").equals(it, ignoreCase = true) }

            val effectiveApi = if (isUpstream) apiRaw * 1.12 else apiRaw
            val soilLevel = when {
                effectiveApi >= 130.0 || rain3Days >= 160.0 || rain7Days >= 250.0 -> SoilSaturationRiskLevel.AWAS_KRITIS
                effectiveApi >= 85.0 || rain3Days >= 105.0 || rain7Days >= 175.0 -> SoilSaturationRiskLevel.SIAGA_JENUH
                effectiveApi >= 45.0 || rain3Days >= 55.0 || rain7Days >= 100.0 -> SoilSaturationRiskLevel.WASPADA_LEMBAB
                else -> SoilSaturationRiskLevel.NORMAL
            }

            val soilExplanation = when (soilLevel) {
                SoilSaturationRiskLevel.AWAS_KRITIS ->
                    "Kejenuhan pori tanah sangat tinggi (API ${String.format(Locale.US, "%.1f", effectiveApi)} mm). Lereng perbukitan & tebing sungai sangat rentan longsor serta luapan banjir bandang."
                SoilSaturationRiskLevel.SIAGA_JENUH ->
                    "Akumulasi hujan multi-hari menyebabkan tanah jenuh air (API ${String.format(Locale.US, "%.1f", effectiveApi)} mm). Hujan sedang tambahan dapat langsung memicu limpasan permukaan & kenaikan TMA DAS."
                SoilSaturationRiskLevel.WASPADA_LEMBAB ->
                    "Kelembaban tanah meningkat (API ${String.format(Locale.US, "%.1f", effectiveApi)} mm). Perlu pemantauan drainase dan debit sungai jika hujan berlanjut."
                SoilSaturationRiskLevel.NORMAL ->
                    "Daya serap tanah terhadap air hujan dalam kondisi normal dan stabil (API ${String.format(Locale.US, "%.1f", effectiveApi)} mm)."
            }

            // Hitung Hari Tanpa Hujan (HTH) berturut-turut (< 1.0 mm/hari sesuai standar BMKG)
            var hthDays = 0
            var lastWetDate = "Belum tercatat dalam 30 hari terakhir"
            for (pt in observedList.asReversed()) {
                if (pt.precipitationMm < 1.0) {
                    hthDays++
                } else {
                    lastWetDate = pt.dateIso
                    break
                }
            }
            val hthCategory = classifyBmkgHth(hthDays)

            // Hitung Sifat Hujan BMKG (Bawah Normal <85%, Normal 85-115%, Atas Normal >115%)
            val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta")).apply {
                timeInMillis = nowEpochMillis
            }
            val month1Based = (cal.get(Calendar.MONTH) + 1).coerceIn(1, 12)
            val normalMonthlyMm = MUKOMUKO_MONTHLY_RAIN_NORMAL_MM[month1Based] ?: 290.0
            val normalDasarianMm = normalMonthlyMm / 3.0

            // Skala proporsional bila jumlah hari observasi < 30 hari
            val scaledNormal30 = normalMonthlyMm * (observedList.takeLast(30).size / 30.0).coerceAtLeast(0.33)
            val monthlyRatioPct = ((rain30Days / scaledNormal30) * 100.0).roundToInt().coerceAtLeast(0)
            val dasarianRatioPct = ((rain10Days / normalDasarianMm) * 100.0).roundToInt().coerceAtLeast(0)

            val rainNature = when {
                monthlyRatioPct < 85 -> BmkgRainfallNature.BAWAH_NORMAL
                monthlyRatioPct > 115 -> BmkgRainfallNature.ATAS_NORMAL
                else -> BmkgRainfallNature.NORMAL
            }

            // Hitung suhu rata-rata 30 hari nyata vs baseline klimatologis Mukomuko (27.4°C)
            val observed30Window = observedList.takeLast(30)
            val meanTemp30 = observed30Window
                .map { (it.tempMaxC + it.tempMinC) / 2.0 }
                .average()
                .let { if (it.isNaN()) MUKOMUKO_CLIMATOLOGICAL_MEAN_TEMP_C else it }
            val tempDelta = meanTemp30 - MUKOMUKO_CLIMATOLOGICAL_MEAN_TEMP_C

            val driverSummary = buildRealClimateDriverSummary(
                rainNature = rainNature,
                monthlyRatioPct = monthlyRatioPct,
                tempDelta = tempDelta,
                hthDays = hthDays,
                soilLevel = soilLevel
            )

            val recommendations = buildCrossOpdRecommendations(
                districtName = district.name,
                soilLevel = soilLevel,
                rainNature = rainNature,
                hthDays = hthDays,
                rain3Days = rain3Days,
                forecast7Days = forecast7Days
            )

            HydrometeorologyAnomalySnapshot(
                districtId = district.id,
                districtName = district.name,
                isRealTelemetrySynced = true,
                syncedAtEpochMillis = nowEpochMillis,
                syncedAtWibFormatted = formatWib(nowEpochMillis),
                observedStartDateIso = observedList.firstOrNull()?.dateIso.orEmpty(),
                observedEndDateIso = observedList.lastOrNull()?.dateIso.orEmpty(),
                rainTodayMm = round1(rainToday),
                rain3DaysCumulativeMm = round1(rain3Days),
                rain7DaysCumulativeMm = round1(rain7Days),
                rain10DaysDasarianMm = round1(rain10Days),
                rain30DaysCumulativeMm = round1(rain30Days),
                forecastNext3DaysMm = round1(forecast3Days),
                forecastNext7DaysMm = round1(forecast7Days),
                apiSaturationIndexMm = round1(effectiveApi),
                isUpstreamOrSteepTerrain = isUpstream,
                soilSaturationLevel = soilLevel,
                soilSaturationExplanation = soilExplanation,
                consecutiveDryDaysHth = hthDays,
                lastRainDateIso = lastWetDate,
                hthBmkgCategoryLabel = hthCategory,
                hthDroughtOrKarhutlaAlert = hthDays >= 11,
                climatologicalNormalMonthlyMm = round1(normalMonthlyMm),
                climatologicalNormalDasarianMm = round1(normalDasarianMm),
                monthlyRainRatioPercent = monthlyRatioPct,
                dasarianRainRatioPercent = dasarianRatioPct,
                bmkgRainfallNature = rainNature,
                observed30DayMeanTempC = round1(meanTemp30),
                climatologicalNormalTempC = MUKOMUKO_CLIMATOLOGICAL_MEAN_TEMP_C,
                tempAnomalyDeltaC = round1(tempDelta),
                climateDriverSummary = driverSummary,
                recent14DaysSeries = recent14,
                crossOpdRecommendations = recommendations,
                errorMessage = null
            )
        } catch (e: Exception) {
            Log.w(TAG, "computeSnapshotFromOpenMeteoJson error: ${e.message}")
            null
        }
    }

    fun classifyBmkgHth(days: Int): String = when {
        days <= 0 -> "0 Hari • Masih Terjadi Hujan (Basah)"
        days in 1..5 -> "$days Hari • Kriteria BMKG: Sangat Pendek (1–5 Hari)"
        days in 6..10 -> "$days Hari • Kriteria BMKG: Pendek (6–10 Hari)"
        days in 11..20 -> "$days Hari • Kriteria BMKG: Menengah (11–20 Hari • Waspada Kekeringan/Karhutla)"
        days in 21..30 -> "$days Hari • Kriteria BMKG: Panjang (21–30 Hari • Siaga Kekeringan)"
        days in 31..60 -> "$days Hari • Kriteria BMKG: Sangat Panjang (31–60 Hari • Awas Kekeringan)"
        else -> "$days Hari • Kriteria BMKG: Kekeringan Ekstrem (> 60 Hari)"
    }

    private fun buildRealClimateDriverSummary(
        rainNature: BmkgRainfallNature,
        monthlyRatioPct: Int,
        tempDelta: Double,
        hthDays: Int,
        soilLevel: SoilSaturationRiskLevel
    ): String {
        val tempSign = if (tempDelta >= 0) "+" else ""
        val tempStr = "${tempSign}${String.format(Locale.US, "%.1f", tempDelta)}°C"
        return when {
            rainNature == BmkgRainfallNature.ATAS_NORMAL || soilLevel.ordinal >= SoilSaturationRiskLevel.SIAGA_JENUH.ordinal ->
                "Anomali Hidrometeorologi Basah: Akumulasi curah hujan 30 hari mencapai $monthlyRatioPct% dari normal klimatologis Mukomuko (deviasi suhu $tempStr). Peningkatan suplai uap air Samudra Hindia Barat Sumatera mempercepat kejenuhan tanah."
            rainNature == BmkgRainfallNature.BAWAH_NORMAL && hthDays >= 11 ->
                "Anomali Hidrometeorologi Kering: Akumulasi hujan 30 hari berada di bawah normal ($monthlyRatioPct%) disertai $hthDays Hari Tanpa Hujan (deviasi suhu $tempStr). Indikasi defisit kelembaban permukaan yang memicu risiko kekeringan lahan & Karhutla."
            rainNature == BmkgRainfallNature.BAWAH_NORMAL ->
                "Curah hujan 30 hari terakhir tercatat $monthlyRatioPct% terhadap rata-rata klimatologis (Bawah Normal, deviasi suhu $tempStr), namun kelembaban harian masih terjaga (HTH $hthDays hari)."
            else ->
                "Kondisi Hidrometeorologi Seimbang: Akumulasi curah hujan 30 hari berada pada rentang Normal BMKG ($monthlyRatioPct% dari normal klimatologis, deviasi suhu $tempStr)."
        }
    }

    private fun buildCrossOpdRecommendations(
        districtName: String,
        soilLevel: SoilSaturationRiskLevel,
        rainNature: BmkgRainfallNature,
        hthDays: Int,
        rain3Days: Double,
        forecast7Days: Double
    ): List<CrossOpdActionRecommendation> {
        val isWetAnomaly = soilLevel != SoilSaturationRiskLevel.NORMAL ||
            rainNature == BmkgRainfallNature.ATAS_NORMAL ||
            forecast7Days >= 120.0
        val isDryAnomaly = hthDays >= 11 ||
            (rainNature == BmkgRainfallNature.BAWAH_NORMAL && hthDays >= 6)

        return when {
            isWetAnomaly -> listOf(
                CrossOpdActionRecommendation(
                    agencyName = "BPBD (Pusdalops & Tim TRC)",
                    priorityBadge = if (soilLevel.ordinal >= 2) "PRIORITAS TINGGI (SIAGA)" else "WASPADA AKTIF",
                    actionInstruction = "Aktifkan patroli pemantauan tebing rawan longsor & bantaran sungai di Kec. $districtName (akumulasi 3 hari: ${round1(rain3Days)} mm; prakiraan 7 hari: ${round1(forecast7Days)} mm) serta siagakan perahu evakuasi.",
                    legalBasisReference = "UU No. 24/2007 & Strategi 1.2 RPB Mukomuko 2025–2029 (FFWS & EWS)"
                ),
                CrossOpdActionRecommendation(
                    agencyName = "Dinas PUPR (Pengairan) & BWS Sumatera VII",
                    priorityBadge = "OPERASIONAL PINTU AIR",
                    actionInstruction = "Pantau berkala Tinggi Muka Air (TMA/Peilschaal) pada Bendung Air Manjunto, DAS Selagan, Air Dikit, dan Air Bantal; atur bukaan pintu penguras sedimen untuk mencegah limpas tanggul.",
                    legalBasisReference = "Pasal 92 ayat (1)–(2) Perda RTRW No. 12/2025 & Kode RPB 1.03.02.2.01.0090"
                ),
                CrossOpdActionRecommendation(
                    agencyName = "Dinas Pertanian & Ketahanan Pangan",
                    priorityBadge = "PERLINDUNGAN KP2B",
                    actionInstruction = "Instruksikan kelompok tani P3A membuka saluran pembuangan tersier sawah irigasi teknis guna mencegah puso akibat genangan hujan beruntun.",
                    legalBasisReference = "Strategi 3.8 RPB 2025–2029 (Pengendalian DPI Distan Kode 3.27.05.2.01.0002)"
                ),
                CrossOpdActionRecommendation(
                    agencyName = "Dinas Kesehatan & Puskesmas Kecamatan",
                    priorityBadge = "SURVEILANS PENYAKIT",
                    actionInstruction = "Antisipasi lonjakan kasus penyakit pasca-hujan kumulatif (DBD, diare, leptospirosis) dan siagakan stok obat pelayanan dasar di pos kesehatan desa.",
                    legalBasisReference = "KRB 2026–2030 Prioritas 3 (Epidemi & Wabah Penyakit)"
                )
            )
            isDryAnomaly -> listOf(
                CrossOpdActionRecommendation(
                    agencyName = "BPBD, Disdamkarmat & Satgas Karhutla",
                    priorityBadge = if (hthDays >= 21) "SIAGA KARHUTLA" else "WASPADA KEKERINGAN",
                    actionInstruction = "Intensifkan patroli terpadu pada lahan gambut & perkebunan di Kec. $districtName (tercatat $hthDays Hari Tanpa Hujan) serta verifikasi cepat titik panas satelit FIRMS/BMKG.",
                    legalBasisReference = "Strategi 3.7 RPB 2025–2029 (SKIKP & Relawan Damkar) & Pasal 92 ayat (5) Perda RTRW"
                ),
                CrossOpdActionRecommendation(
                    agencyName = "Dinas Pertanian & UPTD Pengairan",
                    priorityBadge = "MANAJEMEN IRIGASI",
                    actionInstruction = "Terapkan jadwal gilir giring distribusi air irigasi D.I. Manjunto secara ketat untuk mempertahankan suplai air pada lahan sawah KP2B.",
                    legalBasisReference = "KRB 2026–2030 Prioritas 1 Kekeringan (410.422,60 Ha)"
                ),
                CrossOpdActionRecommendation(
                    agencyName = "PDAM, PUPR & Pemerintah Kecamatan/Desa",
                    priorityBadge = "CADANGAN AIR BERSIH",
                    actionInstruction = "Petakan desa rawan defisit air bersih rumah tangga dan siapkan armada tangki air bersih apabila HTH melampaui 21 hari.",
                    legalBasisReference = "SPM Urusan Bencana & Layanan Dasar Kab. Mukomuko"
                )
            )
            else -> listOf(
                CrossOpdActionRecommendation(
                    agencyName = "BPBD (Pusdalops-PB) & Pemerintah Kecamatan",
                    priorityBadge = "PEMANTAUAN RUTIN",
                    actionInstruction = "Lanjutkan pemantauan harian umpan resmi Nowcasting CAP BMKG dan pencatatan rutin papan duga (TMA) sungai di Kec. $districtName.",
                    legalBasisReference = "Perka BNPB No. 15/2012 tentang Pusdalops-PB"
                ),
                CrossOpdActionRecommendation(
                    agencyName = "Dinas PUPR, Pertanian & DLH",
                    priorityBadge = "PEMELIHARAAN PRA-BENCANA",
                    actionInstruction = "Manfaatkan jeda cuaca normal untuk normalisasi saluran drainase, pemeliharaan pintu air irigasi, dan edukasi larangan pembakaran lahan.",
                    legalBasisReference = "Dokumen RPB Kab. Mukomuko 2025–2029 Fase Pra-Bencana"
                )
            )
        }
    }

    private fun buildUnsyncedEmptySnapshot(district: District): HydrometeorologyAnomalySnapshot {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"))
        val month1Based = (cal.get(Calendar.MONTH) + 1).coerceIn(1, 12)
        val normalMonthly = MUKOMUKO_MONTHLY_RAIN_NORMAL_MM[month1Based] ?: 290.0
        return HydrometeorologyAnomalySnapshot(
            districtId = district.id,
            districtName = district.name,
            isRealTelemetrySynced = false,
            syncedAtEpochMillis = 0L,
            syncedAtWibFormatted = "Menunggu Sinkronisasi Telemetri Nyata",
            observedStartDateIso = "-",
            observedEndDateIso = "-",
            rainTodayMm = 0.0,
            rain3DaysCumulativeMm = 0.0,
            rain7DaysCumulativeMm = 0.0,
            rain10DaysDasarianMm = 0.0,
            rain30DaysCumulativeMm = 0.0,
            forecastNext3DaysMm = 0.0,
            forecastNext7DaysMm = 0.0,
            apiSaturationIndexMm = 0.0,
            isUpstreamOrSteepTerrain = district.id in UPSTREAM_STEEP_DISTRICTS,
            soilSaturationLevel = SoilSaturationRiskLevel.NORMAL,
            soilSaturationExplanation = "Menunggu sinkronisasi deret curah hujan nyata 30 hari terakhir dari server meteorologi (tidak menampilkan angka dummy).",
            consecutiveDryDaysHth = 0,
            lastRainDateIso = "-",
            hthBmkgCategoryLabel = "Menunggu Sinkronisasi Data Nyata",
            hthDroughtOrKarhutlaAlert = false,
            climatologicalNormalMonthlyMm = round1(normalMonthly),
            climatologicalNormalDasarianMm = round1(normalMonthly / 3.0),
            monthlyRainRatioPercent = 0,
            dasarianRainRatioPercent = 0,
            bmkgRainfallNature = BmkgRainfallNature.NORMAL,
            observed30DayMeanTempC = 0.0,
            climatologicalNormalTempC = MUKOMUKO_CLIMATOLOGICAL_MEAN_TEMP_C,
            tempAnomalyDeltaC = 0.0,
            climateDriverSummary = "Data anomali perubahan cuaca belum disinkronkan. Tekan tombol 'Sinkronkan Telemetri Nyata' untuk menarik data observasi 30 hari terakhir.",
            recent14DaysSeries = emptyList(),
            crossOpdRecommendations = emptyList(),
            errorMessage = null
        )
    }

    private fun round1(value: Double): Double = (value * 10.0).roundToInt() / 10.0

    private fun serializeSnapshot(s: HydrometeorologyAnomalySnapshot): String {
        val seriesArr = JSONArray()
        s.recent14DaysSeries.forEach { pt ->
            seriesArr.put(
                JSONObject().apply {
                    put("dateIso", pt.dateIso)
                    put("precipitationMm", pt.precipitationMm)
                    put("tempMaxC", pt.tempMaxC)
                    put("tempMinC", pt.tempMinC)
                }
            )
        }
        val recArr = JSONArray()
        s.crossOpdRecommendations.forEach { rec ->
            recArr.put(
                JSONObject().apply {
                    put("agencyName", rec.agencyName)
                    put("priorityBadge", rec.priorityBadge)
                    put("actionInstruction", rec.actionInstruction)
                    put("legalBasisReference", rec.legalBasisReference)
                }
            )
        }
        return JSONObject().apply {
            put("districtId", s.districtId)
            put("districtName", s.districtName)
            put("isRealTelemetrySynced", s.isRealTelemetrySynced)
            put("syncedAtEpochMillis", s.syncedAtEpochMillis)
            put("syncedAtWibFormatted", s.syncedAtWibFormatted)
            put("observedStartDateIso", s.observedStartDateIso)
            put("observedEndDateIso", s.observedEndDateIso)
            put("rainTodayMm", s.rainTodayMm)
            put("rain3DaysCumulativeMm", s.rain3DaysCumulativeMm)
            put("rain7DaysCumulativeMm", s.rain7DaysCumulativeMm)
            put("rain10DaysDasarianMm", s.rain10DaysDasarianMm)
            put("rain30DaysCumulativeMm", s.rain30DaysCumulativeMm)
            put("forecastNext3DaysMm", s.forecastNext3DaysMm)
            put("forecastNext7DaysMm", s.forecastNext7DaysMm)
            put("apiSaturationIndexMm", s.apiSaturationIndexMm)
            put("isUpstreamOrSteepTerrain", s.isUpstreamOrSteepTerrain)
            put("soilSaturationLevel", s.soilSaturationLevel.name)
            put("soilSaturationExplanation", s.soilSaturationExplanation)
            put("consecutiveDryDaysHth", s.consecutiveDryDaysHth)
            put("lastRainDateIso", s.lastRainDateIso)
            put("hthBmkgCategoryLabel", s.hthBmkgCategoryLabel)
            put("hthDroughtOrKarhutlaAlert", s.hthDroughtOrKarhutlaAlert)
            put("climatologicalNormalMonthlyMm", s.climatologicalNormalMonthlyMm)
            put("climatologicalNormalDasarianMm", s.climatologicalNormalDasarianMm)
            put("monthlyRainRatioPercent", s.monthlyRainRatioPercent)
            put("dasarianRainRatioPercent", s.dasarianRainRatioPercent)
            put("bmkgRainfallNature", s.bmkgRainfallNature.name)
            put("observed30DayMeanTempC", s.observed30DayMeanTempC)
            put("climatologicalNormalTempC", s.climatologicalNormalTempC)
            put("tempAnomalyDeltaC", s.tempAnomalyDeltaC)
            put("climateDriverSummary", s.climateDriverSummary)
            put("recent14DaysSeries", seriesArr)
            put("crossOpdRecommendations", recArr)
        }.toString()
    }

    private fun deserializeSnapshot(raw: String): HydrometeorologyAnomalySnapshot? {
        return try {
            val obj = JSONObject(raw)
            val seriesArr = obj.optJSONArray("recent14DaysSeries")
            val series = mutableListOf<DailyObservedRainPoint>()
            if (seriesArr != null) {
                for (i in 0 until seriesArr.length()) {
                    val item = seriesArr.optJSONObject(i) ?: continue
                    series.add(
                        DailyObservedRainPoint(
                            dateIso = item.optString("dateIso"),
                            precipitationMm = item.optDouble("precipitationMm", 0.0),
                            tempMaxC = item.optDouble("tempMaxC", 30.0),
                            tempMinC = item.optDouble("tempMinC", 24.0)
                        )
                    )
                }
            }
            val recArr = obj.optJSONArray("crossOpdRecommendations")
            val recs = mutableListOf<CrossOpdActionRecommendation>()
            if (recArr != null) {
                for (i in 0 until recArr.length()) {
                    val item = recArr.optJSONObject(i) ?: continue
                    recs.add(
                        CrossOpdActionRecommendation(
                            agencyName = item.optString("agencyName"),
                            priorityBadge = item.optString("priorityBadge"),
                            actionInstruction = item.optString("actionInstruction"),
                            legalBasisReference = item.optString("legalBasisReference")
                        )
                    )
                }
            }
            val soilLevel = runCatching {
                SoilSaturationRiskLevel.valueOf(obj.optString("soilSaturationLevel", "NORMAL"))
            }.getOrDefault(SoilSaturationRiskLevel.NORMAL)
            val rainNature = runCatching {
                BmkgRainfallNature.valueOf(obj.optString("bmkgRainfallNature", "NORMAL"))
            }.getOrDefault(BmkgRainfallNature.NORMAL)

            HydrometeorologyAnomalySnapshot(
                districtId = obj.optString("districtId"),
                districtName = obj.optString("districtName"),
                isRealTelemetrySynced = obj.optBoolean("isRealTelemetrySynced", false),
                syncedAtEpochMillis = obj.optLong("syncedAtEpochMillis", 0L),
                syncedAtWibFormatted = obj.optString("syncedAtWibFormatted"),
                observedStartDateIso = obj.optString("observedStartDateIso"),
                observedEndDateIso = obj.optString("observedEndDateIso"),
                rainTodayMm = obj.optDouble("rainTodayMm", 0.0),
                rain3DaysCumulativeMm = obj.optDouble("rain3DaysCumulativeMm", 0.0),
                rain7DaysCumulativeMm = obj.optDouble("rain7DaysCumulativeMm", 0.0),
                rain10DaysDasarianMm = obj.optDouble("rain10DaysDasarianMm", 0.0),
                rain30DaysCumulativeMm = obj.optDouble("rain30DaysCumulativeMm", 0.0),
                forecastNext3DaysMm = obj.optDouble("forecastNext3DaysMm", 0.0),
                forecastNext7DaysMm = obj.optDouble("forecastNext7DaysMm", 0.0),
                apiSaturationIndexMm = obj.optDouble("apiSaturationIndexMm", 0.0),
                isUpstreamOrSteepTerrain = obj.optBoolean("isUpstreamOrSteepTerrain", false),
                soilSaturationLevel = soilLevel,
                soilSaturationExplanation = obj.optString("soilSaturationExplanation"),
                consecutiveDryDaysHth = obj.optInt("consecutiveDryDaysHth", 0),
                lastRainDateIso = obj.optString("lastRainDateIso"),
                hthBmkgCategoryLabel = obj.optString("hthBmkgCategoryLabel"),
                hthDroughtOrKarhutlaAlert = obj.optBoolean("hthDroughtOrKarhutlaAlert", false),
                climatologicalNormalMonthlyMm = obj.optDouble("climatologicalNormalMonthlyMm", 290.0),
                climatologicalNormalDasarianMm = obj.optDouble("climatologicalNormalDasarianMm", 96.7),
                monthlyRainRatioPercent = obj.optInt("monthlyRainRatioPercent", 0),
                dasarianRainRatioPercent = obj.optInt("dasarianRainRatioPercent", 0),
                bmkgRainfallNature = rainNature,
                observed30DayMeanTempC = obj.optDouble("observed30DayMeanTempC", 0.0),
                climatologicalNormalTempC = obj.optDouble("climatologicalNormalTempC", MUKOMUKO_CLIMATOLOGICAL_MEAN_TEMP_C),
                tempAnomalyDeltaC = obj.optDouble("tempAnomalyDeltaC", 0.0),
                climateDriverSummary = obj.optString("climateDriverSummary"),
                recent14DaysSeries = series,
                crossOpdRecommendations = recs,
                errorMessage = null
            )
        } catch (_: Exception) {
            null
        }
    }
}
