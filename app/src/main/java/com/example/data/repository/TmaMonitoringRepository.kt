package com.example.data.repository

import android.content.Context
import com.example.util.setWithVersion
import android.util.Log
import com.example.model.DetailedEarlyWarning
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Modul Pencatatan Resmi & Arsip Digital Tinggi Muka Air (TMA / Peilschaal / AWLR)
 * Daerah Aliran Sungai (DAS) & Bendung Irigasi Kabupaten Mukomuko.
 *
 * PRINSIP DATA 100% NYATA (ZERO DUMMY PRE-SEED):
 * - TIDAK PERNAH mengisi angka ketinggian air fiktif/dummy saat belum ada pencatatan nyata.
 * - Apabila suatu pos duga air (Bendung Air Manjunto, DAS Air Selagan, AWLR Air Dikit, AWLR Air Bantal)
 *   belum memiliki input pengamatan nyata dari Juru Bendung / Petugas Posko / TRC maupun endpoint
 *   telemetri BWS Sumatera VII, status ditampilkan secara jujur sebagai:
 *   `BELUM_TERCATAT` ("Belum Ada Catatan TMA Terverifikasi").
 * - Begitu petugas atau juru bendung menginput angka papan duga (peilschaal) nyata dari lapangan,
 *   data disimpan sebagai arsip resmi lokal & tersinkronisasi ke Cloud Firestore, serta langsung
 *   menggerakkan evaluasi Peringatan Dini dan Triase 4-Warna (Normal / Waspada / Siaga / Awas).
 */
enum class TmaAlertStatus(
    val code: String,
    val badgeLabel: String,
    val triageSeverity: String // NORMAL, WASPADA, SIAGA, AWAS
) {
    BELUM_TERCATAT("BELUM_TERCATAT", "BELUM ADA CATATAN TMA NYATA", "NORMAL"),
    NORMAL("NORMAL", "TMA NORMAL • AMAN", "NORMAL"),
    WASPADA("WASPADA", "WASPADA • SIAGA III LUAPAN DAS", "WASPADA"),
    SIAGA("SIAGA", "SIAGA • SIAGA II LUAPAN DAS", "SIAGA"),
    AWAS("AWAS", "AWAS • SIAGA I KRITIS LIMPAS TANGGUL", "AWAS")
}

data class HydrologicalStationSpec(
    val stationId: String,
    val stationName: String,
    val riverBasinName: String,
    val managingAgency: String,
    val coveredDistricts: List<String>,
    val waspadaThresholdCm: Double,
    val siagaThresholdCm: Double,
    val awasThresholdCm: Double,
    val referenceNotes: String
) {
    fun evaluateStatus(waterLevelCm: Double?): TmaAlertStatus {
        if (waterLevelCm == null || waterLevelCm.isNaN() || waterLevelCm < 0.0) {
            return TmaAlertStatus.BELUM_TERCATAT
        }
        return when {
            waterLevelCm >= awasThresholdCm -> TmaAlertStatus.AWAS
            waterLevelCm >= siagaThresholdCm -> TmaAlertStatus.SIAGA
            waterLevelCm >= waspadaThresholdCm -> TmaAlertStatus.WASPADA
            else -> TmaAlertStatus.NORMAL
        }
    }
}

data class TmaObservationRecord(
    val id: String,
    val stationId: String,
    val stationName: String,
    val waterLevelCm: Double,
    val status: TmaAlertStatus,
    val gateStatus: String,        // Normal, Buka Sebagian, Buka Penuh, Limpas Spillway
    val waterTrend: String,        // Stabil, Naik Lambat, Naik Cepat, Mulai Surut
    val upstreamWeather: String,   // Cerah/Berawan, Hujan Sedang di Hulu, Hujan Lebat di Hulu
    val observerName: String,
    val observerUnitOrRole: String,
    val notes: String,
    val observedAtMillis: Long,
    val observedAtWibFormatted: String,
    val sourceType: String         // "INPUT_PAPAN_DUGA_LAPANGAN" atau "TELEMETRI_AWLR_BWS"
)

/**
 * Penugasan Resmi Petugas Juru Catat TMA berdasarkan Lokasi Pos Hidrologi / Bendung (`assignedStationId`).
 * Sambil menunggu daftar nama resmi Juru Catat TMA dari dinas terkait (BWS Sumatera VII / Dinas PUPR),
 * daftar ini kosong secara default (0 data dummy) sehingga akses tombol "+Catat" & "Endpoint"
 * dikunci penuh dan hanya dapat dibuka oleh Admin.
 */
data class TmaRecorderAssignment(
    val officerNip: String,
    val officerName: String,
    val agencyUnit: String,
    val assignedStationId: String
)

object TmaMonitoringRepository {
    private const val TAG = "TmaMonitoringRepo"
    private const val PREFS_NAME = "sipagar_real_tma_ledger_prefs"
    private const val KEY_OBSERVATIONS_JSON = "real_tma_observations_json"
    private const val KEY_CUSTOM_BWS_ENDPOINT_URL = "custom_bws_awlr_endpoint_url"
    private const val KEY_AUTHORIZED_TMA_RECORDERS_JSON = "authorized_tma_recorders_by_station_json"
    private const val FIRESTORE_COLLECTION = "tma_river_observations"

    // Jendela keaktifan catatan TMA untuk memicu peringatan dini aktif (24 jam sejak pengamatan nyata)
    const val ACTIVE_OBSERVATION_WINDOW_MS = 24L * 60L * 60_000L

    /**
     * Memeriksa apakah sesi aktif saat ini adalah Administrator resmi aplikasi
     * (Master Admin login atau sesi Petugas Resmi berwenang Admin / SuperAdmin / Manajer Pusdalops-PB).
     */
    fun isAdminAuthorizedForTmaAndEndpoint(context: Context): Boolean {
        val auth = com.example.data.local.OfficerAuthManager(context)
        return auth.isAdministratorSessionActive()
    }

    /**
     * Mengambil daftar Petugas Juru Catat TMA resmi yang telah didaftarkan per lokasi pos (`assignedStationId`).
     * Default: `emptyList()` (kosong sambil menunggu daftar resmi dari dinas terkait, tanpa data dummy).
     */
    fun getAuthorizedTmaRecorders(context: Context): List<TmaRecorderAssignment> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_AUTHORIZED_TMA_RECORDERS_JSON, null)
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<TmaRecorderAssignment>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val nip = obj.optString("officerNip", "").trim()
                val name = obj.optString("officerName", "").trim()
                val unit = obj.optString("agencyUnit", "").trim()
                val stationId = obj.optString("assignedStationId", "").trim()
                if (nip.isNotBlank() && stationId.isNotBlank()) {
                    list.add(
                        TmaRecorderAssignment(
                            officerNip = nip,
                            officerName = name.ifBlank { "Juru Catat TMA" },
                            agencyUnit = unit.ifBlank { "BWS Sumatera VII / Dinas PUPR" },
                            assignedStationId = stationId
                        )
                    )
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Mendaftarkan Petugas Resmi Pencatat TMA untuk lokasi pos tertentu (`assignedStationId`).
     * Hanya dapat dieksekusi oleh Admin.
     */
    fun registerTmaRecorderForStation(
        context: Context,
        officerNip: String,
        officerName: String,
        agencyUnit: String,
        assignedStationId: String
    ): Boolean {
        if (!isAdminAuthorizedForTmaAndEndpoint(context)) return false
        val cleanNip = officerNip.trim().replace(Regex("[\\s\\-]+"), "")
        val cleanStation = assignedStationId.trim()
        if (cleanNip.isBlank() || cleanStation.isBlank()) return false

        val existing = getAuthorizedTmaRecorders(context).filterNot {
            it.officerNip.replace(Regex("[\\s\\-]+"), "").equals(cleanNip, ignoreCase = true) &&
                it.assignedStationId.equals(cleanStation, ignoreCase = true)
        }
        val updated = existing + TmaRecorderAssignment(
            officerNip = cleanNip,
            officerName = officerName.trim().ifBlank { "Petugas Juru Catat TMA" },
            agencyUnit = agencyUnit.trim().ifBlank { "BWS Sumatera VII / Dinas PUPR" },
            assignedStationId = cleanStation
        )
        saveAuthorizedTmaRecorders(context, updated)
        return true
    }

    fun clearAuthorizedTmaRecorders(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_AUTHORIZED_TMA_RECORDERS_JSON)
            .apply()
    }

    private fun saveAuthorizedTmaRecorders(context: Context, list: List<TmaRecorderAssignment>) {
        val arr = JSONArray()
        for (item in list) {
            arr.put(
                JSONObject().apply {
                    put("officerNip", item.officerNip)
                    put("officerName", item.officerName)
                    put("agencyUnit", item.agencyUnit)
                    put("assignedStationId", item.assignedStationId)
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_AUTHORIZED_TMA_RECORDERS_JSON, arr.toString())
            .apply()
    }

    /**
     * Memeriksa apakah sesi aktif berwenang mengakses tombol "+Catat Papan Duga / Input TMA"
     * untuk pos [stationId] (atau minimal satu pos apabila [stationId] == null):
     * 1. Apabila sesi aktif adalah **Admin** (`isAdminAuthorizedForTmaAndEndpoint == true`), akses DIIZINKAN.
     * 2. Apabila sesi aktif adalah **Petugas Resmi yang terdaftar sebagai Juru Catat TMA** pada lokasi
     *    pos [stationId] (`getAuthorizedTmaRecorders`), akses DIIZINKAN khusus untuk lokasi pos tersebut.
     * 3. Selain itu (Mode Warga / Publik maupun Petugas non-Admin yang belum terdaftar sebagai Juru Catat TMA
     *    pos tersebut), akses DIKUNCI (`false`).
     */
    fun isAuthorizedTmaRecorderForStation(
        context: Context,
        stationId: String? = null
    ): Boolean {
        if (isAdminAuthorizedForTmaAndEndpoint(context)) return true
        val auth = com.example.data.local.OfficerAuthManager(context)
        if (!auth.isOfficerLoggedIn()) return false
        val activeNip = auth.getOfficerBadgeId().ifBlank { auth.getSavedNip() }
            .trim()
            .replace(Regex("[\\s\\-]+"), "")
        if (activeNip.isBlank()) return false

        val assignments = getAuthorizedTmaRecorders(context)
        if (assignments.isEmpty()) return false

        return assignments.any { item ->
            val itemNip = item.officerNip.trim().replace(Regex("[\\s\\-]+"), "")
            val nipMatches = itemNip.equals(activeNip, ignoreCase = true)
            val stationMatches = stationId.isNullOrBlank() ||
                item.assignedStationId.equals(stationId, ignoreCase = true) ||
                item.assignedStationId.equals("ALL", ignoreCase = true)
            nipMatches && stationMatches
        }
    }

    /**
     * Daftar 4 Pos Pemantauan Hidrologi & Bendung Utama di Kabupaten Mukomuko.
     */
    val OFFICIAL_STATIONS: List<HydrologicalStationSpec> = listOf(
        HydrologicalStationSpec(
            stationId = "manjunto_weir",
            stationName = "Bendung Air Manjunto (D.I. Manjunto)",
            riverBasinName = "DAS Air Manjunto",
            managingAgency = "BWS Sumatera VII Bengkulu & UPTD Pengairan PUPR",
            coveredDistricts = listOf("Lubuk Pinang", "V Koto", "Air Manjunto", "XIV Koto", "Kota Mukomuko"),
            waspadaThresholdCm = 150.0,
            siagaThresholdCm = 200.0,
            awasThresholdCm = 250.0,
            referenceNotes = "Papan duga (peilschaal) pintu intake Bendung Air Manjunto. Hulu berbatasan dengan Taman Nasional Kerinci Seblat (TNKS)."
        ),
        HydrologicalStationSpec(
            stationId = "selagan_river",
            stationName = "Pos Duga Air DAS Air Selagan",
            riverBasinName = "DAS Air Selagan",
            managingAgency = "BPBD Mukomuko & Dinas PUPR / BWS Sumatera VII",
            coveredDistricts = listOf("Selagan Raya", "Kota Mukomuko", "Teras Terunjam"),
            waspadaThresholdCm = 160.0,
            siagaThresholdCm = 210.0,
            awasThresholdCm = 260.0,
            referenceNotes = "Pemantauan elevasi muka air Sungai Selagan untuk antisipasi luapan dataran rendah Selagan Raya hingga muara."
        ),
        HydrologicalStationSpec(
            stationId = "air_dikit_awlr",
            stationName = "Pos Hidrologi / AWLR Air Dikit",
            riverBasinName = "DAS Air Dikit",
            managingAgency = "Unit Hidrologi BWS Sumatera VII Bengkulu",
            coveredDistricts = listOf("Air Dikit", "Penarik", "XIV Koto"),
            waspadaThresholdCm = 140.0,
            siagaThresholdCm = 190.0,
            awasThresholdCm = 240.0,
            referenceNotes = "Pos duga air koridor tengah lintas barat Air Dikit – Penarik."
        ),
        HydrologicalStationSpec(
            stationId = "air_bantal_awlr",
            stationName = "Pos Hidrologi / AWLR Air Bantal",
            riverBasinName = "DAS Air Bantal (Teramang)",
            managingAgency = "Unit Hidrologi BWS Sumatera VII Bengkulu",
            coveredDistricts = listOf("Teramang Jaya", "Pondok Suguh", "Sungai Rumbai"),
            waspadaThresholdCm = 150.0,
            siagaThresholdCm = 200.0,
            awasThresholdCm = 250.0,
            referenceNotes = "Pos pemantauan debit Sungai Bantal / Teramang pada koridor pesisir tengah-selatan Mukomuko."
        )
    )

    private val _observationsFlow = MutableStateFlow<List<TmaObservationRecord>>(emptyList())
    val observationsFlow: StateFlow<List<TmaObservationRecord>> = _observationsFlow.asStateFlow()

    private var isInitialized = false

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    fun formatWib(epochMillis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale("id", "ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        return sdf.format(Date(epochMillis))
    }

    fun ensureInitialized(context: Context) {
        val appCtx = context.applicationContext
        val loaded = loadObservationsFromPrefs(appCtx)
        _observationsFlow.value = loaded
        isInitialized = true
    }

    fun getObservations(context: Context): List<TmaObservationRecord> {
        if (!isInitialized) {
            ensureInitialized(context)
        }
        return _observationsFlow.value
    }

    /**
     * Mengambil catatan TMA nyata terbaru untuk masing-masing stasiun.
     * Jika belum pernah dicatat, mengembalikan `null` untuk stasiun tersebut (TIDAK ADA DATA DUMMY).
     */
    fun getLatestObservationPerStation(context: Context): Map<String, TmaObservationRecord?> {
        val all = getObservations(context)
        return OFFICIAL_STATIONS.associate { station ->
            val latest = all
                .filter { it.stationId == station.stationId }
                .maxByOrNull { it.observedAtMillis }
            station.stationId to latest
        }
    }

    /**
     * Menyimpan catatan pengamatan TMA nyata dari lapangan (Juru Bendung / Petugas Posko / TRC)
     * ke arsip lokal dan menyinkronkannya ke Cloud Firestore bila tersedia.
     */
    fun recordRealTmaObservation(
        context: Context,
        stationId: String,
        waterLevelCm: Double,
        gateStatus: String,
        waterTrend: String,
        upstreamWeather: String,
        observerName: String,
        observerUnitOrRole: String,
        notes: String,
        observedAtMillis: Long = System.currentTimeMillis(),
        sourceType: String = "INPUT_PAPAN_DUGA_LAPANGAN"
    ): TmaObservationRecord {
        val appCtx = context.applicationContext
        ensureInitialized(appCtx)

        val station = OFFICIAL_STATIONS.firstOrNull { it.stationId == stationId }
            ?: OFFICIAL_STATIONS.first()
        val evaluatedStatus = station.evaluateStatus(waterLevelCm)

        val record = TmaObservationRecord(
            id = "tma_${station.stationId}_${observedAtMillis}_${UUID.randomUUID().toString().take(6)}",
            stationId = station.stationId,
            stationName = station.stationName,
            waterLevelCm = waterLevelCm,
            status = evaluatedStatus,
            gateStatus = gateStatus.ifBlank { "Pintu Air Normal" },
            waterTrend = waterTrend.ifBlank { "Stabil" },
            upstreamWeather = upstreamWeather.ifBlank { "Berawan" },
            observerName = observerName.trim().ifBlank { "Petugas Piket Pusdalops / Juru Bendung" },
            observerUnitOrRole = observerUnitOrRole.trim().ifBlank { "Pusdalops BPBD / BWS Sumatera VII" },
            notes = notes.trim(),
            observedAtMillis = observedAtMillis,
            observedAtWibFormatted = formatWib(observedAtMillis),
            sourceType = sourceType
        )

        val updatedList = (listOf(record) + _observationsFlow.value)
            .distinctBy { it.id }
            .sortedByDescending { it.observedAtMillis }
            .take(120)

        saveObservationsToPrefs(appCtx, updatedList)
        _observationsFlow.value = updatedList

        // Push non-blocking ke Cloud Firestore bila terkonfigurasi
        pushRecordToFirestoreSafely(record)

        return record
    }

    /**
     * Menghapus catatan TMA tertentu (misalnya jika petugas melakukan koreksi salah ketik angka)
     * agar integritas data nyata selalu terjaga.
     */
    fun deleteTmaObservation(context: Context, recordId: String) {
        val appCtx = context.applicationContext
        ensureInitialized(appCtx)
        val filtered = _observationsFlow.value.filterNot { it.id == recordId }
        saveObservationsToPrefs(appCtx, filtered)
        _observationsFlow.value = filtered
        try {
            com.example.data.local.SipagarFirestore.get()
                .collection(FIRESTORE_COLLECTION)
                .document(recordId)
                .delete()
        } catch (_: Throwable) {
        }
    }

    /**
     * Menghapus seluruh riwayat TMA lokal (digunakan pada pengujian atau reset posko).
     */
    fun clearAllLocalTmaObservations(context: Context) {
        val appCtx = context.applicationContext
        saveObservationsToPrefs(appCtx, emptyList())
        _observationsFlow.value = emptyList()
        isInitialized = true
    }

    fun getCustomBwsEndpointUrl(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_BWS_ENDPOINT_URL, "")
            .orEmpty()
    }

    fun saveCustomBwsEndpointUrl(context: Context, endpointUrl: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_BWS_ENDPOINT_URL, endpointUrl.trim())
            .apply()
    }

    /**
     * Menyinkronkan catatan TMA nyata dari Cloud Firestore (`tma_river_observations`)
     * dan/atau endpoint REST JSON telemetri AWLR BWS Sumatera VII jika URL telah dikonfigurasi.
     */
    suspend fun syncRealTmaObservationsOnline(context: Context): Int = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        ensureInitialized(appCtx)
        var importedCount = 0

        // 1. Jika petugas telah mengonfigurasi URL Endpoint JSON AWLR BWS Sumatera VII / SIH3, tarik datanya
        val customUrl = getCustomBwsEndpointUrl(appCtx)
        if (customUrl.startsWith("http://") || customUrl.startsWith("https://")) {
            importedCount += fetchFromCustomBwsJsonEndpoint(appCtx, customUrl)
        }

        // 2. Sinkronisasi antar-perangkat petugas dari Cloud Firestore (jika tersedia)
        try {
            val snap = com.example.data.local.SipagarFirestore.get()
                .collection(FIRESTORE_COLLECTION)
                .orderBy("observedAtMillis", Query.Direction.DESCENDING)
                .limit(40)
                .get()
                .await()
            val remoteRecords = snap.documents.mapNotNull { doc ->
                val stId = doc.getString("stationId") ?: return@mapNotNull null
                val lvlCm = doc.getDouble("waterLevelCm") ?: return@mapNotNull null
                val obsMs = doc.getLong("observedAtMillis") ?: return@mapNotNull null
                val station = OFFICIAL_STATIONS.firstOrNull { it.stationId == stId } ?: return@mapNotNull null
                TmaObservationRecord(
                    id = doc.id,
                    stationId = stId,
                    stationName = doc.getString("stationName") ?: station.stationName,
                    waterLevelCm = lvlCm,
                    status = station.evaluateStatus(lvlCm),
                    gateStatus = doc.getString("gateStatus") ?: "Pintu Air Normal",
                    waterTrend = doc.getString("waterTrend") ?: "Stabil",
                    upstreamWeather = doc.getString("upstreamWeather") ?: "Berawan",
                    observerName = doc.getString("observerName") ?: "Petugas Lapangan",
                    observerUnitOrRole = doc.getString("observerUnitOrRole") ?: "BPBD / BWS Sumatera VII",
                    notes = doc.getString("notes").orEmpty(),
                    observedAtMillis = obsMs,
                    observedAtWibFormatted = formatWib(obsMs),
                    sourceType = doc.getString("sourceType") ?: "INPUT_PAPAN_DUGA_LAPANGAN"
                )
            }
            if (remoteRecords.isNotEmpty()) {
                val merged = (remoteRecords + _observationsFlow.value)
                    .distinctBy { it.id }
                    .sortedByDescending { it.observedAtMillis }
                    .take(120)
                saveObservationsToPrefs(appCtx, merged)
                _observationsFlow.value = merged
                importedCount += remoteRecords.size
            }
        } catch (_: Throwable) {
            // Firestore opsional bila perangkat offline
        }

        importedCount
    }

    private fun fetchFromCustomBwsJsonEndpoint(context: Context, endpointUrl: String): Int {
        return try {
            val req = Request.Builder()
                .url(endpointUrl)
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return 0
                val body = resp.body?.string().orEmpty().trim()
                if (body.isEmpty()) return 0
                val arr = if (body.startsWith("[")) {
                    JSONArray(body)
                } else {
                    val obj = JSONObject(body)
                    obj.optJSONArray("data") ?: obj.optJSONArray("stations") ?: JSONArray()
                }
                var added = 0
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val rawStation = item.optString("station_id", item.optString("pos", ""))
                    val station = OFFICIAL_STATIONS.firstOrNull {
                        it.stationId.equals(rawStation, ignoreCase = true) ||
                            it.stationName.contains(rawStation, ignoreCase = true)
                    } ?: continue
                    val tmaCm = item.optDouble("tma_cm", item.optDouble("water_level_cm", Double.NaN))
                        .takeIf { !it.isNaN() && it >= 0.0 }
                        ?: item.optDouble("tma_m", Double.NaN).takeIf { !it.isNaN() && it >= 0.0 }?.times(100.0)
                        ?: continue
                    recordRealTmaObservation(
                        context = context,
                        stationId = station.stationId,
                        waterLevelCm = tmaCm,
                        gateStatus = item.optString("gate_status", "Telemetri Otomatis AWLR"),
                        waterTrend = item.optString("trend", "Terpantau Sensor"),
                        upstreamWeather = item.optString("weather", "Telemetri AWLR"),
                        observerName = "Sensor Telemetri AWLR",
                        observerUnitOrRole = "BWS Sumatera VII Bengkulu",
                        notes = item.optString("notes", "Sinkronisasi otomatis endpoint telemetri hidrologi"),
                        sourceType = "TELEMETRI_AWLR_BWS"
                    )
                    added++
                }
                added
            }
        } catch (e: Exception) {
            Log.w(TAG, "fetchFromCustomBwsJsonEndpoint warning: ${e.message}")
            0
        }
    }

    /**
     * Menghasilkan daftar `DetailedEarlyWarning` HANYA dari catatan TMA nyata yang masih aktif
     * (dalam 24 jam terakhir) dan melampaui ambang Waspada / Siaga / Awas.
     * Jika belum ada catatan nyata atau semua pos berstatus Normal, mengembalikan `emptyList()`.
     */
    fun getActiveTmaEarlyWarnings(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ): List<DetailedEarlyWarning> {
        val latestMap = getLatestObservationPerStation(context)
        val warnings = mutableListOf<DetailedEarlyWarning>()

        for (station in OFFICIAL_STATIONS) {
            val rec = latestMap[station.stationId] ?: continue
            if ((nowMillis - rec.observedAtMillis) > ACTIVE_OBSERVATION_WINDOW_MS) continue
            if (rec.status == TmaAlertStatus.NORMAL || rec.status == TmaAlertStatus.BELUM_TERCATAT) continue

            val waterMeters = rec.waterLevelCm / 100.0
            warnings.add(
                DetailedEarlyWarning(
                    id = "real_tma_${station.stationId}_${rec.observedAtMillis}",
                    title = "${rec.status.badgeLabel}: ${station.stationName} (${String.format(Locale.US, "%.0f", rec.waterLevelCm)} cm)",
                    severity = rec.status.triageSeverity,
                    category = "Pemantauan Nyata Tinggi Muka Air (TMA / Peilschaal) • ${station.riverBasinName}",
                    affectedDistricts = station.coveredDistricts,
                    validUntil = "Dicatat Nyata: ${rec.observedAtWibFormatted} • Oleh: ${rec.observerName} (${rec.observerUnitOrRole})",
                    description = buildString {
                        append("Hasil pembacaan nyata Tinggi Muka Air (TMA) pada ${station.stationName} tercatat ")
                        append("${String.format(Locale.US, "%.0f", rec.waterLevelCm)} cm (${String.format(Locale.US, "%.2f", waterMeters)} m) ")
                        append("dengan status ${rec.status.badgeLabel} ")
                        append("(Ambang Waspada: ${station.waspadaThresholdCm.toInt()} cm, Siaga: ${station.siagaThresholdCm.toInt()} cm, Awas: ${station.awasThresholdCm.toInt()} cm). ")
                        append("Kondisi Pintu Air: ${rec.gateStatus} • Tren Muka Air: ${rec.waterTrend} • Cuaca Hulu: ${rec.upstreamWeather}.")
                        if (rec.notes.isNotBlank()) {
                            append(" Catatan Lapangan: ${rec.notes}")
                        }
                    },
                    safetyInstructions = listOf(
                        "Warga di bantaran ${station.riverBasinName} (${station.coveredDistricts.joinToString(", ")}) diimbau mengamankan dokumen penting dan memantau kenaikan air.",
                        "Petugas Juru Bendung & UPTD Pengairan berkoordinasi mengatur bukaan pintu penguras sesuai SOP Operasi Bendung.",
                        "Tim Reaksi Cepat (TRC) BPBD Mukomuko bersiaga di titik rawan luapan dan jalur evakuasi desa terdampak."
                    ),
                    bpbdContact = "${station.managingAgency} & Pusdalops BPBD Mukomuko (Call 117 / 112)"
                )
            )
        }
        return warnings
    }

    private fun pushRecordToFirestoreSafely(record: TmaObservationRecord) {
        try {
            val data = mapOf(
                "id" to record.id,
                "stationId" to record.stationId,
                "stationName" to record.stationName,
                "waterLevelCm" to record.waterLevelCm,
                "status" to record.status.code,
                "gateStatus" to record.gateStatus,
                "waterTrend" to record.waterTrend,
                "upstreamWeather" to record.upstreamWeather,
                "observerName" to record.observerName,
                "observerUnitOrRole" to record.observerUnitOrRole,
                "notes" to record.notes,
                "observedAtMillis" to record.observedAtMillis,
                "observedAtWibFormatted" to record.observedAtWibFormatted,
                "sourceType" to record.sourceType
            )
            com.example.data.local.SipagarFirestore.get()
                .collection(FIRESTORE_COLLECTION)
                .document(record.id)
                .setWithVersion(data)
        } catch (_: Throwable) {
        }
    }

    private fun saveObservationsToPrefs(context: Context, list: List<TmaObservationRecord>) {
        val arr = JSONArray()
        for (r in list) {
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("stationId", r.stationId)
                    put("stationName", r.stationName)
                    put("waterLevelCm", r.waterLevelCm)
                    put("status", r.status.name)
                    put("gateStatus", r.gateStatus)
                    put("waterTrend", r.waterTrend)
                    put("upstreamWeather", r.upstreamWeather)
                    put("observerName", r.observerName)
                    put("observerUnitOrRole", r.observerUnitOrRole)
                    put("notes", r.notes)
                    put("observedAtMillis", r.observedAtMillis)
                    put("observedAtWibFormatted", r.observedAtWibFormatted)
                    put("sourceType", r.sourceType)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_OBSERVATIONS_JSON, arr.toString())
            .apply()
    }

    private fun loadObservationsFromPrefs(context: Context): List<TmaObservationRecord> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_OBSERVATIONS_JSON, null)
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<TmaObservationRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val stId = obj.optString("stationId")
                val station = OFFICIAL_STATIONS.firstOrNull { it.stationId == stId }
                val lvlCm = obj.optDouble("waterLevelCm", 0.0)
                val status = station?.evaluateStatus(lvlCm) ?: runCatching {
                    TmaAlertStatus.valueOf(obj.optString("status", "NORMAL"))
                }.getOrDefault(TmaAlertStatus.NORMAL)

                list.add(
                    TmaObservationRecord(
                        id = obj.optString("id"),
                        stationId = stId,
                        stationName = obj.optString("stationName", station?.stationName.orEmpty()),
                        waterLevelCm = lvlCm,
                        status = status,
                        gateStatus = obj.optString("gateStatus", "Pintu Air Normal"),
                        waterTrend = obj.optString("waterTrend", "Stabil"),
                        upstreamWeather = obj.optString("upstreamWeather", "Berawan"),
                        observerName = obj.optString("observerName", "Petugas Lapangan"),
                        observerUnitOrRole = obj.optString("observerUnitOrRole", "BPBD / BWS Sumatera VII"),
                        notes = obj.optString("notes", ""),
                        observedAtMillis = obj.optLong("observedAtMillis", 0L),
                        observedAtWibFormatted = obj.optString("observedAtWibFormatted", ""),
                        sourceType = obj.optString("sourceType", "INPUT_PAPAN_DUGA_LAPANGAN")
                    )
                )
            }
            list.sortedByDescending { it.observedAtMillis }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
