package com.example.data.repository

import android.content.Context
import com.example.util.setMergeWithVersion
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.EwsReadingHistoryEntity
import com.example.data.local.EwsSensorEntity
import com.example.data.local.EwsTelemetryDao
import com.example.data.local.FirestoreHelper
import com.example.data.local.KrbZoneCacheEntity
import com.example.data.local.OfficerAuthManager
import com.example.model.EwsAlertStatus
import com.example.model.EwsSensorType
import com.example.model.EwsTelemetryEvaluator
import com.example.model.GeoPointCoord
import com.example.model.KrbGeoJsonParser
import com.example.model.KrbPolygonFeature
import com.example.model.KrbRiskLevel
import com.example.training.SandboxTrainingManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pengelola offline-first **Telemetri Sensor EWS Real-Time (AWLR/ARR/Seismic) & Overlay GeoJSON KRB Mukomuko**:
 * - Menyimpan stasiun dan deret waktu riwayat pembacaan ke Room (`ews_sensors`, `ews_reading_history`).
 * - Menarik pengamatan TMA nyata dari `TmaMonitoringRepository` (BWS Sumatera VII / Peilschaal).
 * - Mengambil curah hujan langsung (Open-Meteo Live API) untuk stasiun ARR/AWS.
 * - Membedakan secara jujur antara `DATA SIMULASI` dan `TELEMETRI NYATA` + guard Demo/Sandbox.
 */
class EwsTelemetryManager(
    private val dao: EwsTelemetryDao,
    private val firestoreProvider: () -> FirebaseFirestore? = { null },
    private val httpClient: OkHttpClient = defaultHttpClient
) {
    private val isCallbackRegistered = AtomicBoolean(false)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun observeSensors(): Flow<List<EwsSensorEntity>> = dao.observeSensors()

    fun observeRecentReadings(): Flow<List<EwsReadingHistoryEntity>> = dao.observeRecentReadings()

    suspend fun ensureSeededStations() {
        if (dao.countSensors() > 0) return
        val now = System.currentTimeMillis()
        val presets = buildDefaultMukomukoStations(now)
        dao.insertSensorsIfAbsent(presets)

        val baselineReadings = mutableListOf<EwsReadingHistoryEntity>()
        presets.forEach { st ->
            // Buat 4 titik historis awal agar grafik trend langsung informatif (bertanda SIMULASI)
            val offsetsHours = listOf(18L, 12L, 6L, 0L)
            val multipliers = listOf(0.72, 0.85, 0.94, 1.0)
            offsetsHours.forEachIndexed { idx, hrs ->
                val ts = now - hrs * 3_600_000L
                val v = ((st.currentValue * multipliers[idx]) * 100.0).toInt() / 100.0
                val evalStatus = EwsTelemetryEvaluator.evaluateStatus(
                    value = v,
                    waspadaThreshold = st.waspadaThreshold,
                    siagaThreshold = st.siagaThreshold,
                    awasThreshold = st.awasThreshold
                )
                baselineReadings.add(
                    EwsReadingHistoryEntity(
                        readingId = "EWS-SEED-${st.sensorId}-$idx",
                        sensorId = st.sensorId,
                        sensorName = st.sensorName,
                        district = st.district,
                        sensorTypeCode = st.sensorTypeCode,
                        readingValue = v,
                        unitLabel = st.unitLabel,
                        statusCode = evalStatus.code,
                        isSimulation = true,
                        dataSource = SOURCE_PRESET_SIMULASI,
                        notes = "Baseline awal simulasi stasiun Mukomuko",
                        recordedByName = st.recordedByName,
                        recordedByNip = st.recordedByNip,
                        recordedByRole = st.recordedByRole,
                        recordedAt = ts,
                        syncStatus = STATUS_SENT_CLOUD
                    )
                )
            }
        }
        dao.insertReadingsIfAbsent(baselineReadings)
    }

    suspend fun cacheKrbZonesIfNeeded(context: Context) {
        withContext(Dispatchers.IO) {
            runCatching {
                val polygons = loadMukomukoKrbPolygons(context)
                if (polygons.isEmpty()) return@runCatching
                val now = System.currentTimeMillis()
                val entities = polygons.map { feature ->
                    val coordsArray = JSONArray()
                    feature.polygonPoints.forEach { pt ->
                        coordsArray.put(JSONArray().apply {
                            put(pt.longitude)
                            put(pt.latitude)
                        })
                    }
                    KrbZoneCacheEntity(
                        zoneId = feature.zoneId,
                        zoneName = feature.zoneName,
                        district = feature.district,
                        hazardType = feature.hazardType,
                        riskLevelCode = feature.riskLevel.code,
                        colorRgbHex = feature.colorRgbHex,
                        exposedPopulation = feature.exposedPopulation,
                        geoJsonCoordsJson = coordsArray.toString(),
                        cachedAt = now
                    )
                }
                dao.upsertKrbZones(entities)
            }.onFailure { err ->
                Log.w(TAG, "Gagal cache zona KRB lokal: ${err.message}")
            }
        }
    }

    suspend fun recordReading(
        sensorId: String,
        readingValue: Double,
        isSimulation: Boolean,
        dataSource: String,
        notes: String,
        batteryPct: Int? = null,
        officerName: String,
        officerNip: String,
        officerRole: String,
        context: Context? = null
    ): Result<EwsSensorEntity> {
        EwsTelemetryEvaluator.validateReadingInput(
            officerRole = officerRole,
            sensorId = sensorId,
            readingValue = readingValue
        ).onFailure { return Result.failure(it) }

        val station = dao.getSensorById(sensorId)
            ?: return Result.failure(IllegalArgumentException("Stasiun sensor '$sensorId' tidak ditemukan."))

        val evaluated = EwsTelemetryEvaluator.evaluateStatus(
            value = readingValue,
            waspadaThreshold = station.waspadaThreshold,
            siagaThreshold = station.siagaThreshold,
            awasThreshold = station.awasThreshold
        )
        val now = System.currentTimeMillis()
        val cleanSource = dataSource.trim().ifBlank {
            if (isSimulation) SOURCE_PRESET_SIMULASI else SOURCE_PETUGAS_LAPANGAN
        }
        val cleanActor = officerName.trim().ifBlank { "Petugas EWS" }
        val cleanNip = officerNip.trim().take(40)
        val cleanRole = officerRole.trim().ifBlank { "Operator" }

        val updatedSensor = station.copy(
            currentValue = readingValue,
            statusCode = evaluated.code,
            batteryPct = (batteryPct ?: station.batteryPct).coerceIn(0, 100),
            isSimulation = isSimulation,
            dataSource = cleanSource,
            recordedByName = cleanActor,
            recordedByNip = cleanNip,
            recordedByRole = cleanRole,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        val reading = EwsReadingHistoryEntity(
            readingId = "EWS-RD-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}",
            sensorId = station.sensorId,
            sensorName = station.sensorName,
            district = station.district,
            sensorTypeCode = station.sensorTypeCode,
            readingValue = readingValue,
            unitLabel = station.unitLabel,
            statusCode = evaluated.code,
            isSimulation = isSimulation,
            dataSource = cleanSource,
            notes = notes.trim().take(300).ifBlank {
                if (isSimulation) "Uji eskalasi simulasi (${evaluated.code})" else "Pembacaan telemetri lapangan"
            },
            recordedByName = cleanActor,
            recordedByNip = cleanNip,
            recordedByRole = cleanRole,
            recordedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )

        dao.upsertSensor(updatedSensor)
        dao.insertReading(reading)
        attemptRelay(context)
        return Result.success(updatedSensor)
    }

    suspend fun registerStation(
        sensorName: String,
        district: String,
        riverOrStation: String,
        sensorType: EwsSensorType,
        currentValue: Double,
        waspadaThreshold: Double,
        siagaThreshold: Double,
        awasThreshold: Double,
        batteryPct: Int,
        latitude: Double,
        longitude: Double,
        isSimulation: Boolean,
        officerName: String,
        officerNip: String,
        officerRole: String,
        context: Context? = null
    ): Result<EwsSensorEntity> {
        if (!EwsTelemetryEvaluator.canConfigureStationThresholds(officerRole)) {
            return Result.failure(SecurityException("RBAC: Registrasi stasiun EWS khusus Manajer/Kalaksa/Operator/PUPR/BBWS."))
        }
        EwsTelemetryEvaluator.validateSensorInput(
            officerRole = officerRole,
            sensorName = sensorName,
            district = district,
            waspadaThreshold = waspadaThreshold,
            siagaThreshold = siagaThreshold,
            awasThreshold = awasThreshold,
            currentValue = currentValue,
            batteryPct = batteryPct,
            latitude = latitude,
            longitude = longitude
        ).onFailure { return Result.failure(it) }

        val now = System.currentTimeMillis()
        val id = "EWS-MMK-${now.toString().takeLast(5)}-${UUID.randomUUID().toString().take(3).uppercase()}"
        val evaluated = EwsTelemetryEvaluator.evaluateStatus(
            value = currentValue,
            waspadaThreshold = waspadaThreshold,
            siagaThreshold = siagaThreshold,
            awasThreshold = awasThreshold
        )
        val source = if (isSimulation) SOURCE_PRESET_SIMULASI else SOURCE_PETUGAS_LAPANGAN
        val cleanActor = officerName.trim().ifBlank { "Petugas EWS" }
        val cleanNip = officerNip.trim().take(40)
        val cleanRole = officerRole.trim().ifBlank { "Operator" }

        val entity = EwsSensorEntity(
            sensorId = id,
            sensorName = sensorName.trim().take(120),
            district = district.trim().take(60),
            riverOrStation = riverOrStation.trim().ifBlank { "Pos EWS $district" }.take(120),
            sensorTypeCode = sensorType.code,
            currentValue = currentValue,
            unitLabel = sensorType.defaultUnit,
            waspadaThreshold = waspadaThreshold,
            siagaThreshold = siagaThreshold,
            awasThreshold = awasThreshold,
            statusCode = evaluated.code,
            batteryPct = batteryPct.coerceIn(0, 100),
            latitude = latitude,
            longitude = longitude,
            isSimulation = isSimulation,
            dataSource = source,
            linkedTmaStationId = "",
            recordedByName = cleanActor,
            recordedByNip = cleanNip,
            recordedByRole = cleanRole,
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        val initialReading = EwsReadingHistoryEntity(
            readingId = "EWS-RD-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}",
            sensorId = id,
            sensorName = entity.sensorName,
            district = entity.district,
            sensorTypeCode = entity.sensorTypeCode,
            readingValue = currentValue,
            unitLabel = entity.unitLabel,
            statusCode = evaluated.code,
            isSimulation = isSimulation,
            dataSource = source,
            notes = "Registrasi stasiun EWS baru",
            recordedByName = cleanActor,
            recordedByNip = cleanNip,
            recordedByRole = cleanRole,
            recordedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertSensor(entity)
        dao.insertReading(initialReading)
        attemptRelay(context)
        return Result.success(entity)
    }

    /**
     * Menarik pengamatan TMA nyata (peilschaal / AWLR BWS Sumatera VII) dari `TmaMonitoringRepository`
     * untuk stasiun yang terhubung sehingga pembacaan lapangan langsung memperbarui sensor EWS.
     */
    suspend fun syncFromTmaObservations(
        context: Context,
        officerName: String,
        officerNip: String,
        officerRole: String
    ): Result<Int> {
        if (!EwsTelemetryEvaluator.canManageEws(officerRole)) {
            return Result.failure(SecurityException("RBAC: Tidak memiliki izin sinkronisasi TMA."))
        }
        ensureSeededStations()
        val latestTma = TmaMonitoringRepository.getLatestObservationPerStation(context)
        val sensors = dao.observeSensors().first()
        var syncedCount = 0

        for (sensor in sensors) {
            val linkedId = sensor.linkedTmaStationId
            if (linkedId.isBlank()) continue
            val obs = latestTma[linkedId] ?: continue
            if (obs.observedAtMillis <= sensor.updatedAt && !sensor.isSimulation) continue
            val res = recordReading(
                sensorId = sensor.sensorId,
                readingValue = obs.waterLevelCm,
                isSimulation = false,
                dataSource = SOURCE_TMA_BWS_AWLR,
                notes = "Tarik TMA nyata (${obs.sourceType}): ${obs.waterLevelCm} cm • Tren: ${obs.waterTrend} • Pengamat: ${obs.observerName}",
                officerName = officerName,
                officerNip = officerNip,
                officerRole = officerRole,
                context = context
            )
            if (res.isSuccess) syncedCount++
        }
        return if (syncedCount > 0) {
            Result.success(syncedCount)
        } else {
            Result.failure(
                IllegalArgumentException("Belum ada pengamatan TMA lapangan/BWS baru di TmaMonitoringRepository untuk disinkronkan.")
            )
        }
    }

    /**
     * Mengambil data curah hujan real-time dari API Open-Meteo untuk seluruh stasiun ARR (`RAIN_GAUGE`)
     * di Kabupaten Mukomuko dengan penanda jujur `OPEN_METEO_LIVE` (`isSimulation = false`).
     */
    suspend fun fetchLiveOpenMeteoRainTelemetry(
        officerName: String,
        officerNip: String,
        officerRole: String,
        context: Context? = null
    ): Result<Int> {
        if (!EwsTelemetryEvaluator.canManageEws(officerRole)) {
            return Result.failure(SecurityException("RBAC: Sinkronisasi curah hujan EWS khusus petugas."))
        }
        ensureSeededStations()
        val rainSensors = dao.observeSensors().first().filter {
            EwsSensorType.fromCode(it.sensorTypeCode) == EwsSensorType.RAIN_GAUGE
        }
        if (rainSensors.isEmpty()) {
            return Result.failure(IllegalArgumentException("Tidak ada stasiun curah hujan (ARR) aktif."))
        }

        var updatedCount = 0
        withContext(Dispatchers.IO) {
            for (sensor in rainSensors) {
                try {
                    val url = String.format(
                        Locale.US,
                        "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=precipitation,rain&timezone=Asia%%2FJakarta",
                        sensor.latitude,
                        sensor.longitude
                    )
                    val request = Request.Builder().url(url).get().build()
                    httpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@use
                        val body = response.body?.string().orEmpty()
                        if (body.isBlank()) return@use
                        val json = JSONObject(body)
                        val current = json.optJSONObject("current") ?: return@use
                        val precip = current.optDouble("precipitation", 0.0).coerceAtLeast(0.0)
                        val res = recordReading(
                            sensorId = sensor.sensorId,
                            readingValue = precip,
                            isSimulation = false,
                            dataSource = SOURCE_OPEN_METEO_LIVE,
                            notes = "Pembaruan langsung Open-Meteo API (${sensor.latitude}, ${sensor.longitude}): $precip mm/jam",
                            officerName = officerName,
                            officerNip = officerNip,
                            officerRole = officerRole,
                            context = context
                        )
                        if (res.isSuccess) updatedCount++
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Gagal tarik Open-Meteo ${sensor.sensorId}: ${e.message}")
                }
            }
        }
        return if (updatedCount > 0) {
            Result.success(updatedCount)
        } else {
            Result.failure(IllegalStateException("Gagal terhubung ke Open-Meteo API (jaringan offline atau timeout). Data lokal tetap terjaga."))
        }
    }

    private suspend fun attemptRelay(context: Context?) {
        val isDemo = context != null &&
            (OfficerAuthManager.isDemoSessionActive(context) || SandboxTrainingManager.isSandboxModeActive())
        if (!isDemo) {
            try {
                syncPendingToFirestore()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Relay EWS tertunda: ${e.message}")
            }
        }
    }

    suspend fun syncPendingToFirestore(): Int {
        val db = firestoreProvider() ?: return 0
        var synced = 0
        for (sensor in runCatching { dao.getPendingSensors() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_EWS_SENSORS)
                    .document(sensor.sensorId)
                    .set(buildSensorFirestoreMap(sensor), SetOptions.merge())
                    .await()
                dao.updateSensorSyncStatus(sensor.sensorId, STATUS_SENT_CLOUD)
                synced++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal sinkron sensor ${sensor.sensorId}: ${e.message}")
            }
        }
        for (rd in runCatching { dao.getPendingReadings() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_EWS_READING_HISTORY)
                    .document(rd.readingId)
                    .setMergeWithVersion(buildReadingFirestoreMap(rd))
                    .await()
                dao.updateReadingSyncStatus(rd.readingId, STATUS_SENT_CLOUD)
                synced++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal sinkron riwayat EWS ${rd.readingId}: ${e.message}")
            }
        }
        return synced
    }

    fun observeConnectivityAndSync(context: Context, scope: CoroutineScope) {
        if (OfficerAuthManager.isDemoSessionActive(context) || SandboxTrainingManager.isSandboxModeActive()) return
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val net = cm.activeNetwork
        val caps = net?.let { cm.getNetworkCapabilities(it) }
        if (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        ) {
            scope.launch(Dispatchers.IO) { runCatching { syncPendingToFirestore() } }
        }
        if (!isCallbackRegistered.compareAndSet(false, true)) return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                scope.launch(Dispatchers.IO) { runCatching { syncPendingToFirestore() } }
            }
        }
        networkCallback = cb
        runCatching {
            cm.registerNetworkCallback(
                NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),
                cb
            )
        }.onFailure {
            networkCallback = null
            isCallbackRegistered.set(false)
        }
    }

    fun unregisterConnectivityObserver(context: Context) {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        networkCallback?.let { runCatching { cm.unregisterNetworkCallback(it) } }
        networkCallback = null
        isCallbackRegistered.set(false)
    }

    companion object {
        private const val TAG = "EwsTelemetryManager"
        const val COL_EWS_SENSORS = "ews_sensors"
        const val COL_EWS_READING_HISTORY = "ews_reading_history"
        const val STATUS_PENDING_RELAY = "PENDING_RELAY"
        const val STATUS_SENT_CLOUD = "SENT_CLOUD"

        const val SOURCE_PRESET_SIMULASI = "PRESET_SIMULASI"
        const val SOURCE_PETUGAS_LAPANGAN = "INPUT_PETUGAS_LAPANGAN"
        const val SOURCE_TMA_BWS_AWLR = "TMA_BWS_AWLR"
        const val SOURCE_OPEN_METEO_LIVE = "OPEN_METEO_LIVE"

        private val defaultHttpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()
        }

        fun loadMukomukoKrbPolygons(context: Context): List<KrbPolygonFeature> {
            val rawJson = runCatching {
                context.resources.openRawResource(R.raw.krb_mukomuko).bufferedReader().use { it.readText() }
            }.getOrDefault("")
            val parsedGeoJson = KrbGeoJsonParser.parseFeatureCollection(rawJson)

            // Gabungkan dengan zona master RTRW dari GeoJsonZonasiRepository yang belum memiliki poligon raw
            val masterZones = GeoJsonZonasiRepository.getInstance().zones.value.map { z ->
                val approxCenter = districtDefaultCenter(z.district)
                val delta = 0.012
                KrbPolygonFeature(
                    zoneId = z.zoneId,
                    zoneName = z.zoneName,
                    district = z.district,
                    hazardType = z.hazardType,
                    riskLevel = KrbRiskLevel.fromCode(z.riskLevel),
                    colorRgbHex = z.colorHex,
                    exposedPopulation = z.affectedPop,
                    description = z.description,
                    polygonPoints = listOf(
                        GeoPointCoord(approxCenter.latitude + delta, approxCenter.longitude - delta),
                        GeoPointCoord(approxCenter.latitude + delta, approxCenter.longitude + delta),
                        GeoPointCoord(approxCenter.latitude - delta, approxCenter.longitude + delta),
                        GeoPointCoord(approxCenter.latitude - delta, approxCenter.longitude - delta),
                        GeoPointCoord(approxCenter.latitude + delta, approxCenter.longitude - delta)
                    ),
                    sourceTag = "KRB_RTRW_MASTER"
                )
            }
            return parsedGeoJson + masterZones
        }

        private fun districtDefaultCenter(district: String): GeoPointCoord = when {
            district.contains("Kota", ignoreCase = true) -> GeoPointCoord(-2.5830, 101.1240)
            district.contains("Lubuk Pinang", ignoreCase = true) -> GeoPointCoord(-2.4510, 101.1520)
            district.contains("Malin Deman", ignoreCase = true) -> GeoPointCoord(-2.8200, 101.4700)
            district.contains("Penarik", ignoreCase = true) -> GeoPointCoord(-2.6810, 101.3210)
            district.contains("Ipuh", ignoreCase = true) -> GeoPointCoord(-2.9800, 101.5300)
            else -> GeoPointCoord(-2.6500, 101.2500)
        }

        fun buildDefaultMukomukoStations(now: Long): List<EwsSensorEntity> = listOf(
            EwsSensorEntity(
                sensorId = "EWS-MANJUNTO-01",
                sensorName = "AWLR Bendung Air Manjunto (BWS)",
                district = "Lubuk Pinang",
                riverOrStation = "DAS Air Manjunto",
                sensorTypeCode = EwsSensorType.WATER_LEVEL_AWLR.code,
                currentValue = 125.0,
                unitLabel = "cm",
                waspadaThreshold = 150.0,
                siagaThreshold = 200.0,
                awasThreshold = 250.0,
                statusCode = EwsAlertStatus.NORMAL.code,
                batteryPct = 92,
                latitude = -2.4510,
                longitude = 101.1520,
                isSimulation = true,
                dataSource = SOURCE_PRESET_SIMULASI,
                linkedTmaStationId = "manjunto_weir",
                recordedByName = "Sistem Preset EWS",
                recordedByNip = "",
                recordedByRole = "Operator Pusdalops",
                createdAt = now,
                updatedAt = now,
                syncStatus = STATUS_SENT_CLOUD
            ),
            EwsSensorEntity(
                sensorId = "EWS-SELAGAN-02",
                sensorName = "AWLR Pos Duga Air Selagan",
                district = "Kota Mukomuko",
                riverOrStation = "DAS Air Selagan",
                sensorTypeCode = EwsSensorType.WATER_LEVEL_AWLR.code,
                currentValue = 168.0,
                unitLabel = "cm",
                waspadaThreshold = 160.0,
                siagaThreshold = 210.0,
                awasThreshold = 260.0,
                statusCode = EwsAlertStatus.WASPADA.code,
                batteryPct = 89,
                latitude = -2.5875,
                longitude = 101.1275,
                isSimulation = true,
                dataSource = SOURCE_PRESET_SIMULASI,
                linkedTmaStationId = "selagan_river",
                recordedByName = "Sistem Preset EWS",
                recordedByNip = "",
                recordedByRole = "Operator Pusdalops",
                createdAt = now,
                updatedAt = now,
                syncStatus = STATUS_SENT_CLOUD
            ),
            EwsSensorEntity(
                sensorId = "EWS-DIKIT-03",
                sensorName = "AWLR Pos Hidrologi Air Dikit",
                district = "Air Dikit",
                riverOrStation = "DAS Air Dikit",
                sensorTypeCode = EwsSensorType.WATER_LEVEL_AWLR.code,
                currentValue = 110.0,
                unitLabel = "cm",
                waspadaThreshold = 140.0,
                siagaThreshold = 190.0,
                awasThreshold = 240.0,
                statusCode = EwsAlertStatus.NORMAL.code,
                batteryPct = 94,
                latitude = -2.6320,
                longitude = 101.2150,
                isSimulation = true,
                dataSource = SOURCE_PRESET_SIMULASI,
                linkedTmaStationId = "air_dikit_awlr",
                recordedByName = "Sistem Preset EWS",
                recordedByNip = "",
                recordedByRole = "Operator Pusdalops",
                createdAt = now,
                updatedAt = now,
                syncStatus = STATUS_SENT_CLOUD
            ),
            EwsSensorEntity(
                sensorId = "EWS-TERAMANG-04",
                sensorName = "ARR & AWLR Teramang / Air Bantal",
                district = "Teramang Jaya",
                riverOrStation = "DAS Air Bantal",
                sensorTypeCode = EwsSensorType.RAIN_GAUGE.code,
                currentValue = 18.5,
                unitLabel = "mm/jam",
                waspadaThreshold = 20.0,
                siagaThreshold = 50.0,
                awasThreshold = 100.0,
                statusCode = EwsAlertStatus.NORMAL.code,
                batteryPct = 91,
                latitude = -2.7600,
                longitude = 101.3600,
                isSimulation = true,
                dataSource = SOURCE_PRESET_SIMULASI,
                linkedTmaStationId = "air_bantal_awlr",
                recordedByName = "Sistem Preset EWS",
                recordedByNip = "",
                recordedByRole = "Operator Pusdalops",
                createdAt = now,
                updatedAt = now,
                syncStatus = STATUS_SENT_CLOUD
            ),
            EwsSensorEntity(
                sensorId = "EWS-IPUH-05",
                sensorName = "ARR Tebing & Pesisir Sungai Ipuh",
                district = "Ipuh",
                riverOrStation = "DAS Ipuh / Pesisir Selatan",
                sensorTypeCode = EwsSensorType.RAIN_GAUGE.code,
                currentValue = 24.0,
                unitLabel = "mm/jam",
                waspadaThreshold = 20.0,
                siagaThreshold = 50.0,
                awasThreshold = 100.0,
                statusCode = EwsAlertStatus.WASPADA.code,
                batteryPct = 87,
                latitude = -2.9100,
                longitude = 101.5600,
                isSimulation = true,
                dataSource = SOURCE_PRESET_SIMULASI,
                linkedTmaStationId = "",
                recordedByName = "Sistem Preset EWS",
                recordedByNip = "",
                recordedByRole = "Operator Pusdalops",
                createdAt = now,
                updatedAt = now,
                syncStatus = STATUS_SENT_CLOUD
            )
        )

        fun buildSensorFirestoreMap(entity: EwsSensorEntity): Map<String, Any> = mapOf(
            "sensorId" to entity.sensorId,
            "sensorName" to entity.sensorName,
            "district" to entity.district,
            "riverOrStation" to entity.riverOrStation,
            "sensorTypeCode" to entity.sensorTypeCode,
            "currentValue" to entity.currentValue,
            "unitLabel" to entity.unitLabel,
            "waspadaThreshold" to entity.waspadaThreshold,
            "siagaThreshold" to entity.siagaThreshold,
            "awasThreshold" to entity.awasThreshold,
            "statusCode" to entity.statusCode,
            "batteryPct" to entity.batteryPct,
            "latitude" to entity.latitude,
            "longitude" to entity.longitude,
            "isSimulation" to entity.isSimulation,
            "dataSource" to entity.dataSource,
            "linkedTmaStationId" to entity.linkedTmaStationId,
            "recordedByName" to entity.recordedByName,
            "recordedByNip" to entity.recordedByNip,
            "recordedByRole" to entity.recordedByRole,
            "createdAt" to entity.createdAt,
            "updatedAt" to entity.updatedAt,
            "syncStatus" to STATUS_SENT_CLOUD
        )

        fun buildReadingFirestoreMap(entity: EwsReadingHistoryEntity): Map<String, Any> = mapOf(
            "readingId" to entity.readingId,
            "sensorId" to entity.sensorId,
            "sensorName" to entity.sensorName,
            "district" to entity.district,
            "sensorTypeCode" to entity.sensorTypeCode,
            "readingValue" to entity.readingValue,
            "unitLabel" to entity.unitLabel,
            "statusCode" to entity.statusCode,
            "isSimulation" to entity.isSimulation,
            "dataSource" to entity.dataSource,
            "notes" to entity.notes,
            "recordedByName" to entity.recordedByName,
            "recordedByNip" to entity.recordedByNip,
            "recordedByRole" to entity.recordedByRole,
            "recordedAt" to entity.recordedAt,
            "syncStatus" to STATUS_SENT_CLOUD
        )

        fun createDefault(context: Context): EwsTelemetryManager {
            val appCtx = context.applicationContext ?: context
            val db = AppDatabase.getInstance(appCtx)
            return EwsTelemetryManager(
                dao = db.ewsTelemetryDao(),
                firestoreProvider = { FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull() }
            )
        }
    }
}
