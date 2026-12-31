package com.example.data.repository

import android.content.Context
import com.example.util.setMergeWithVersion
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.EvacuationRouteCacheEntity
import com.example.data.local.OfficerAuthManager
import com.example.data.local.RoadBlockReportEntity
import com.example.data.local.SarSearchGridEntity
import com.example.model.ComputedEvacuationRoute
import com.example.model.DynamicRoutingAndSarEvaluator
import com.example.model.GeoPointCoord
import com.example.model.RoadBlockCoordinate
import com.example.model.RoadBlockObstacleType
import com.example.model.RoadBlockStatus
import com.example.model.SarGridStatus
import com.example.model.SarPriorityLevel
import com.example.model.TurnByTurnStep
import com.example.training.SandboxTrainingManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

class DynamicRoutingAndSarManager(private val context: Context) {

    private val appCtx = context.applicationContext ?: context
    private val dao = AppDatabase.getInstance(appCtx).dynamicRoutingAndSarDao()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun observeRoadBlocks(): Flow<List<RoadBlockReportEntity>> = dao.observeRoadBlocks()
    fun observeSarGrids(): Flow<List<SarSearchGridEntity>> = dao.observeSarGrids()

    suspend fun ensureBaselineSeeded() = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (dao.countRoadBlocks() == 0) {
            val seedBlocks = listOf(
                RoadBlockReportEntity(
                    blockId = "BLK-SELAGAN-01",
                    routeRefId = "RT-01",
                    title = "Genangan Jembatan Selagan Kota Mukomuko",
                    district = "Kota Mukomuko",
                    obstacleTypeCode = RoadBlockObstacleType.FLOOD.code,
                    statusCode = RoadBlockStatus.ACTIVE_BLOCKED.code,
                    latitude = -2.5765,
                    longitude = 101.1190,
                    severityNote = "[SIMULASI] Luapan banjir merendam oprit jembatan, kendaraan roda 4 dialihkan.",
                    bypassRecommendation = "Alihkan via Jalan Poros Daratan Tinggi Air Manjunto menuju Kompleks Pemkab.",
                    photoUri = "",
                    isSimulation = true,
                    reportedByName = "Sistem Baseline Simulasi",
                    reportedByNip = "",
                    reportedByRole = "Operator Pusdalops",
                    createdAt = now - 3_600_000L,
                    updatedAt = now - 1_800_000L,
                    syncStatus = STATUS_LOCAL_SEED
                ),
                RoadBlockReportEntity(
                    blockId = "BLK-MANJUNTO-02",
                    routeRefId = "RT-03",
                    title = "Pohon Tumbang KM 14 Hulu Lubuk Pinang",
                    district = "Lubuk Pinang",
                    obstacleTypeCode = RoadBlockObstacleType.FALLEN_TREE.code,
                    statusCode = RoadBlockStatus.PARTIAL_PASSABLE.code,
                    latitude = -2.4875,
                    longitude = 101.1320,
                    severityNote = "[SIMULASI] Pembersihan dahan menggunakan chainsaw oleh Tim TRC.",
                    bypassRecommendation = "Gunakan jalan lingkar perkebunan sawit dengan kewaspadaan tinggi.",
                    photoUri = "",
                    isSimulation = true,
                    reportedByName = "Sistem Baseline Simulasi",
                    reportedByNip = "",
                    reportedByRole = "Koord. TRC",
                    createdAt = now - 7_200_000L,
                    updatedAt = now - 2_400_000L,
                    syncStatus = STATUS_LOCAL_SEED
                ),
                RoadBlockReportEntity(
                    blockId = "BLK-IPUH-03",
                    routeRefId = "RT-02",
                    title = "Pemeriksaan Jalur Pesisir Ipuh — Medan Jaya",
                    district = "Ipuh",
                    obstacleTypeCode = RoadBlockObstacleType.OTHER.code,
                    statusCode = RoadBlockStatus.CLEARED.code,
                    latitude = -3.0010,
                    longitude = 101.5060,
                    severityNote = "[SIMULASI] Lalu lintas padat evakuasi mandiri namun badan jalan aman.",
                    bypassRecommendation = "Pertahankan laju teratur menuju TES Dataran Tinggi Medan Jaya.",
                    photoUri = "",
                    isSimulation = true,
                    reportedByName = "Sistem Baseline Simulasi",
                    reportedByNip = "",
                    reportedByRole = "Operator Pusdalops",
                    createdAt = now - 10_800_000L,
                    updatedAt = now - 3_600_000L,
                    syncStatus = STATUS_LOCAL_SEED
                )
            )
            dao.upsertRoadBlocks(seedBlocks)
        }

        if (dao.countSarGrids() == 0) {
            val seedGrids = listOf(
                SarSearchGridEntity(
                    gridId = "SAR-A1-MMK",
                    gridCode = "A-1",
                    incidentId = "OPS-BASELINE",
                    sectorName = "Sektor Pesisir Pantai Indah & Muara Selagan",
                    district = "Kota Mukomuko",
                    priorityCode = SarPriorityLevel.P1_KRITIS.code,
                    statusCode = SarGridStatus.SEARCHING.code,
                    assignedUnit = "Basarnas + TRC BPBD Regu 1",
                    centerLat = -2.5750,
                    centerLon = 101.1140,
                    halfSpanLatDeg = 0.014,
                    halfSpanLonDeg = 0.016,
                    victimFoundCount = 0,
                    notes = "[SIMULASI] Penyisiran perahu karet & pengamatan visual garis pantai.",
                    isSimulation = true,
                    recordedByName = "Sistem Baseline Simulasi",
                    recordedByNip = "",
                    recordedByRole = "Koord. TRC",
                    createdAt = now - 5_400_000L,
                    updatedAt = now - 1_200_000L,
                    syncStatus = STATUS_LOCAL_SEED
                ),
                SarSearchGridEntity(
                    gridId = "SAR-B1-MJT",
                    gridCode = "B-1",
                    incidentId = "OPS-BASELINE",
                    sectorName = "Sektor Bantaran Sungai Manjunto Hilir",
                    district = "Air Manjunto",
                    priorityCode = SarPriorityLevel.P2_TINGGI.code,
                    statusCode = SarGridStatus.PLANNED.code,
                    assignedUnit = "TNI Kodim 0428/MM + Relawan",
                    centerLat = -2.5230,
                    centerLon = 101.1580,
                    halfSpanLatDeg = 0.015,
                    halfSpanLonDeg = 0.018,
                    victimFoundCount = 0,
                    notes = "[SIMULASI] Menunggu penurunan debit AWLR Bendung Manjunto.",
                    isSimulation = true,
                    recordedByName = "Sistem Baseline Simulasi",
                    recordedByNip = "",
                    recordedByRole = "Operator Pusdalops",
                    createdAt = now - 4_800_000L,
                    updatedAt = now - 2_000_000L,
                    syncStatus = STATUS_LOCAL_SEED
                ),
                SarSearchGridEntity(
                    gridId = "SAR-C1-IPH",
                    gridCode = "C-1",
                    incidentId = "OPS-BASELINE",
                    sectorName = "Sektor Pesisir Muara Sebakul & Pasar Ipuh",
                    district = "Ipuh",
                    priorityCode = SarPriorityLevel.P2_TINGGI.code,
                    statusCode = SarGridStatus.CLEARED_NEGATIVE.code,
                    assignedUnit = "Polres Mukomuko + PMI",
                    centerLat = -3.0033,
                    centerLon = 101.5030,
                    halfSpanLatDeg = 0.014,
                    halfSpanLonDeg = 0.016,
                    victimFoundCount = 0,
                    notes = "[SIMULASI] Penyisiran tahap 1 selesai nihil korban tertinggal.",
                    isSimulation = true,
                    recordedByName = "Sistem Baseline Simulasi",
                    recordedByNip = "",
                    recordedByRole = "Koord. TRC",
                    createdAt = now - 9_000_000L,
                    updatedAt = now - 3_000_000L,
                    syncStatus = STATUS_LOCAL_SEED
                )
            )
            dao.upsertSarGrids(seedGrids)
        }
    }

    suspend fun reportRoadBlock(
        routeRefId: String,
        title: String,
        district: String,
        obstacleType: RoadBlockObstacleType,
        status: RoadBlockStatus,
        latitude: Double,
        longitude: Double,
        severityNote: String,
        bypassRecommendation: String,
        isSimulation: Boolean,
        officerName: String,
        officerNip: String,
        officerRole: String
    ): Result<RoadBlockReportEntity> = withContext(Dispatchers.IO) {
        DynamicRoutingAndSarEvaluator.validateRoadBlockInput(
            officerRole = officerRole,
            title = title,
            district = district,
            latitude = latitude,
            longitude = longitude,
            bypassRecommendation = bypassRecommendation
        ).onFailure { return@withContext Result.failure(it) }

        val now = System.currentTimeMillis()
        val id = "BLK-${UUID.randomUUID().toString().take(8).uppercase(Locale.ROOT)}"
        val entity = RoadBlockReportEntity(
            blockId = id,
            routeRefId = routeRefId.ifBlank { "KORIDOR" },
            title = title.trim(),
            district = district.trim(),
            obstacleTypeCode = obstacleType.code,
            statusCode = status.code,
            latitude = latitude,
            longitude = longitude,
            severityNote = severityNote.trim(),
            bypassRecommendation = bypassRecommendation.trim(),
            photoUri = "",
            isSimulation = isSimulation,
            reportedByName = officerName.ifBlank { "Petugas BPBD" },
            reportedByNip = officerNip.trim(),
            reportedByRole = officerRole.trim(),
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertRoadBlock(entity)
        syncToCloudIfAllowed()
        Result.success(entity)
    }

    suspend fun updateRoadBlockStatus(
        block: RoadBlockReportEntity,
        nextStatus: RoadBlockStatus,
        note: String,
        officerRole: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!DynamicRoutingAndSarEvaluator.canManageRoadBlocks(officerRole)) {
            return@withContext Result.failure(SecurityException("RBAC: Pembaruan status blokade hanya untuk petugas berwenang."))
        }
        val now = System.currentTimeMillis()
        dao.updateRoadBlockStatus(
            blockId = block.blockId,
            statusCode = nextStatus.code,
            note = note.ifBlank { block.severityNote },
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        // Sinkron balik ke repositori rute in-memory jika terkait RT-01/02/03
        if (block.routeRefId.startsWith("RT-")) {
            val evacRepo = EvacuationRoutingRepository.getInstance()
            val cur = evacRepo.routes.value.firstOrNull { it.routeId == block.routeRefId }
            val shouldBlock = nextStatus == RoadBlockStatus.ACTIVE_BLOCKED
            if (cur != null && cur.isBlocked != shouldBlock) {
                evacRepo.toggleRouteObstacle(block.routeRefId)
            }
        }
        syncToCloudIfAllowed()
        Result.success(Unit)
    }

    suspend fun upsertSarGrid(
        existingId: String?,
        gridCode: String,
        incidentId: String,
        sectorName: String,
        district: String,
        priority: SarPriorityLevel,
        status: SarGridStatus,
        assignedUnit: String,
        centerLat: Double,
        centerLon: Double,
        victimFoundCount: Int,
        notes: String,
        isSimulation: Boolean,
        officerName: String,
        officerNip: String,
        officerRole: String
    ): Result<SarSearchGridEntity> = withContext(Dispatchers.IO) {
        DynamicRoutingAndSarEvaluator.validateSarGridInput(
            officerRole = officerRole,
            gridCode = gridCode,
            sectorName = sectorName,
            district = district,
            assignedUnit = assignedUnit,
            centerLat = centerLat,
            centerLon = centerLon,
            victimFoundCount = victimFoundCount
        ).onFailure { return@withContext Result.failure(it) }

        val now = System.currentTimeMillis()
        val id = existingId?.takeIf { it.isNotBlank() }
            ?: "SAR-${UUID.randomUUID().toString().take(8).uppercase(Locale.ROOT)}"
        val entity = SarSearchGridEntity(
            gridId = id,
            gridCode = gridCode.trim().uppercase(Locale.ROOT),
            incidentId = incidentId.ifBlank { "OPS-AKTIF" },
            sectorName = sectorName.trim(),
            district = district.trim(),
            priorityCode = priority.code,
            statusCode = status.code,
            assignedUnit = assignedUnit.trim(),
            centerLat = centerLat,
            centerLon = centerLon,
            halfSpanLatDeg = 0.015,
            halfSpanLonDeg = 0.017,
            victimFoundCount = victimFoundCount,
            notes = notes.trim(),
            isSimulation = isSimulation,
            recordedByName = officerName.ifBlank { "Petugas SAR" },
            recordedByNip = officerNip.trim(),
            recordedByRole = officerRole.trim(),
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertSarGrid(entity)
        syncToCloudIfAllowed()
        Result.success(entity)
    }

    suspend fun advanceSarGridStatus(
        grid: SarSearchGridEntity,
        nextStatus: SarGridStatus,
        victimFoundCount: Int,
        notes: String,
        officerRole: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!DynamicRoutingAndSarEvaluator.canManageSarGrid(officerRole)) {
            return@withContext Result.failure(SecurityException("RBAC: Perubahan status Grid SAR hanya untuk petugas berwenang."))
        }
        val now = System.currentTimeMillis()
        dao.updateSarGridStatus(
            gridId = grid.gridId,
            statusCode = nextStatus.code,
            victimFoundCount = victimFoundCount.coerceIn(0, 10_000),
            notes = notes.ifBlank { grid.notes },
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        syncToCloudIfAllowed()
        Result.success(Unit)
    }

    /**
     * Menghitung rute evakuasi turn-by-turn menggunakan OSRM publik (HTTPS).
     * Bila rute langsung bersinggungan dengan titik blokade jalan aktif, secara otomatis mencoba
     * 1 waypoint pengalihan di sisi daratan timur Mukomuko. Bila luring/gagal, jatuh aman ke estimasi offline.
     */
    suspend fun calculateEvacuationRoute(
        originLat: Double,
        originLon: Double,
        originLabel: String,
        destLat: Double,
        destLon: Double,
        destLabel: String,
        roadBlocks: List<RoadBlockReportEntity>
    ): ComputedEvacuationRoute = withContext(Dispatchers.IO) {
        val blockCoords = roadBlocks.map {
            RoadBlockCoordinate(
                blockId = it.blockId,
                title = it.title,
                latitude = it.latitude,
                longitude = it.longitude,
                statusCode = it.statusCode
            )
        }

        val directCoords = String.format(Locale.US, "%.6f,%.6f;%.6f,%.6f", originLon, originLat, destLon, destLat)
        val directJson = fetchOsrmJson(directCoords)
        val directRoute = directJson?.let {
            DynamicRoutingAndSarEvaluator.parseOsrmRouteJson(
                rawJson = it,
                originLabel = originLabel,
                destinationLabel = destLabel,
                activeBlocks = blockCoords,
                sourceTag = "OSRM_LIVE"
            )
        }

        val cacheKey = String.format(Locale.US, "%.4f,%.4f_%.4f,%.4f", originLat, originLon, destLat, destLon)

        if (directRoute != null) {
            val conflicts = DynamicRoutingAndSarEvaluator.findConflictingBlocks(directRoute.polylinePoints, blockCoords)
            val chosen = if (conflicts.isEmpty()) {
                directRoute
            } else {
                val detourWp = DynamicRoutingAndSarEvaluator.suggestInlandDetourWaypoint(conflicts.first())
                val detourCoords = String.format(
                    Locale.US,
                    "%.6f,%.6f;%.6f,%.6f;%.6f,%.6f",
                    originLon, originLat,
                    detourWp.longitude, detourWp.latitude,
                    destLon, destLat
                )
                val detourJson = fetchOsrmJson(detourCoords)
                val detourRoute = detourJson?.let {
                    DynamicRoutingAndSarEvaluator.parseOsrmRouteJson(
                        rawJson = it,
                        originLabel = originLabel,
                        destinationLabel = destLabel,
                        activeBlocks = blockCoords,
                        sourceTag = "OSRM_DETOUR_LIVE"
                    )
                }
                detourRoute ?: directRoute
            }
            saveRouteCacheSafe(cacheKey, chosen)
            return@withContext chosen
        }

        loadRouteCacheSafe(cacheKey)?.let { cached ->
            return@withContext cached
        }

        DynamicRoutingAndSarEvaluator.computeOfflineDetourRoute(
            originLat = originLat,
            originLon = originLon,
            originLabel = originLabel,
            destLat = destLat,
            destLon = destLon,
            destLabel = destLabel,
            blocks = blockCoords
        )
    }

    private suspend fun saveRouteCacheSafe(cacheKey: String, route: ComputedEvacuationRoute) {
        runCatching {
            val polyCsv = route.polylinePoints.joinToString(";") {
                String.format(Locale.US, "%.6f,%.6f", it.latitude, it.longitude)
            }
            val stepsStr = route.turnByTurnSteps.take(25).joinToString("||") {
                "${it.instruction}::${it.streetName}::${it.distanceMeters.toInt()}::${it.durationSeconds.toInt()}"
            }
            dao.upsertRouteCache(
                EvacuationRouteCacheEntity(
                    cacheKey = cacheKey,
                    originLabel = route.originLabel,
                    destinationLabel = route.destinationLabel,
                    distanceKm = route.distanceKm,
                    durationMinutes = route.durationMinutes,
                    sourceTag = route.sourceTag,
                    polylineCsv = polyCsv,
                    stepsJoined = stepsStr,
                    avoidsRoadBlockCount = route.avoidsRoadBlockCount,
                    cachedAt = System.currentTimeMillis()
                )
            )
        }
    }

    private suspend fun loadRouteCacheSafe(cacheKey: String): ComputedEvacuationRoute? {
        return runCatching {
            val cached = dao.getRouteCache(cacheKey) ?: return@runCatching null
            val pts = cached.polylineCsv.split(";").mapNotNull { pair ->
                val parts = pair.split(",")
                if (parts.size == 2) {
                    val lat = parts[0].toDoubleOrNull()
                    val lon = parts[1].toDoubleOrNull()
                    if (lat != null && lon != null) GeoPointCoord(lat, lon) else null
                } else null
            }
            if (pts.size < 2) return@runCatching null
            val steps = cached.stepsJoined.split("||").mapNotNull { token ->
                val p = token.split("::")
                if (p.size >= 4) {
                    TurnByTurnStep(
                        instruction = p[0],
                        streetName = p[1],
                        distanceMeters = p[2].toDoubleOrNull() ?: 0.0,
                        durationSeconds = p[3].toDoubleOrNull() ?: 0.0
                    )
                } else null
            }
            ComputedEvacuationRoute(
                originLabel = cached.originLabel,
                destinationLabel = cached.destinationLabel,
                distanceKm = cached.distanceKm,
                durationMinutes = cached.durationMinutes,
                sourceTag = "OFFLINE_CACHE",
                avoidsRoadBlockCount = cached.avoidsRoadBlockCount,
                polylinePoints = pts,
                turnByTurnSteps = steps,
                warningMessage = "Menampilkan rute tersimpan offline (${DynamicRoutingAndSarEvaluator.formatTimestampWib(cached.cachedAt)})."
            )
        }.getOrNull()
    }

    private fun fetchOsrmJson(coordsSegment: String): String? {
        val url = "https://router.project-osrm.org/route/v1/driving/$coordsSegment?overview=full&geometries=geojson&steps=true"
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "SIPAGAR-KITA-BPBD-Mukomuko/2.1")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            }
        }.getOrNull()
    }

    suspend fun syncToCloudIfAllowed(): Int = withContext(Dispatchers.IO) {
        if (OfficerAuthManager.isDemoSessionActive(appCtx) || SandboxTrainingManager.isSandboxModeActive()) {
            return@withContext 0
        }
        var synced = 0
        val db = runCatching { com.example.data.local.SipagarFirestore.get() }.getOrNull() ?: return@withContext 0

        for (block in runCatching { dao.getPendingRoadBlocks() }.getOrDefault(emptyList())) {
            val ok = runCatching {
                db.collection(COL_ROAD_BLOCKS)
                    .document(block.blockId)
                    .setMergeWithVersion(buildRoadBlockFirestoreMap(block))
                    .await()
            }.onFailure { Log.w(TAG, "Gagal relay blokade ${block.blockId}: ${it.message}") }.isSuccess
            if (ok) {
                dao.updateRoadBlockSync(block.blockId, STATUS_SENT_CLOUD)
                synced++
            }
        }

        for (grid in runCatching { dao.getPendingSarGrids() }.getOrDefault(emptyList())) {
            val ok = runCatching {
                db.collection(COL_SAR_GRIDS)
                    .document(grid.gridId)
                    .setMergeWithVersion(buildSarGridFirestoreMap(grid))
                    .await()
            }.onFailure { Log.w(TAG, "Gagal relay grid SAR ${grid.gridId}: ${it.message}") }.isSuccess
            if (ok) {
                dao.updateSarGridSync(grid.gridId, STATUS_SENT_CLOUD)
                synced++
            }
        }
        synced
    }

    companion object {
        private const val TAG = "DynamicRoutingSarMgr"
        const val COL_ROAD_BLOCKS = "road_block_reports"
        const val COL_SAR_GRIDS = "sar_search_grids"
        const val STATUS_LOCAL_SEED = "LOCAL_SEED"
        const val STATUS_PENDING_RELAY = "PENDING_RELAY"
        const val STATUS_SENT_CLOUD = "SENT_CLOUD"

        fun buildRoadBlockFirestoreMap(entity: RoadBlockReportEntity): Map<String, Any> = mapOf(
            "blockId" to entity.blockId,
            "routeRefId" to entity.routeRefId,
            "title" to entity.title,
            "district" to entity.district,
            "obstacleTypeCode" to entity.obstacleTypeCode,
            "statusCode" to entity.statusCode,
            "latitude" to entity.latitude,
            "longitude" to entity.longitude,
            "severityNote" to entity.severityNote,
            "bypassRecommendation" to entity.bypassRecommendation,
            "isSimulation" to entity.isSimulation,
            "reportedByName" to entity.reportedByName,
            "reportedByNip" to entity.reportedByNip,
            "reportedByRole" to entity.reportedByRole,
            "createdAt" to entity.createdAt,
            "updatedAt" to entity.updatedAt,
            "syncStatus" to STATUS_SENT_CLOUD
        )

        fun buildSarGridFirestoreMap(entity: SarSearchGridEntity): Map<String, Any> = mapOf(
            "gridId" to entity.gridId,
            "gridCode" to entity.gridCode,
            "incidentId" to entity.incidentId,
            "sectorName" to entity.sectorName,
            "district" to entity.district,
            "priorityCode" to entity.priorityCode,
            "statusCode" to entity.statusCode,
            "assignedUnit" to entity.assignedUnit,
            "centerLat" to entity.centerLat,
            "centerLon" to entity.centerLon,
            "halfSpanLatDeg" to entity.halfSpanLatDeg,
            "halfSpanLonDeg" to entity.halfSpanLonDeg,
            "victimFoundCount" to entity.victimFoundCount,
            "notes" to entity.notes,
            "isSimulation" to entity.isSimulation,
            "recordedByName" to entity.recordedByName,
            "recordedByNip" to entity.recordedByNip,
            "recordedByRole" to entity.recordedByRole,
            "createdAt" to entity.createdAt,
            "updatedAt" to entity.updatedAt,
            "syncStatus" to STATUS_SENT_CLOUD
        )
    }
}
