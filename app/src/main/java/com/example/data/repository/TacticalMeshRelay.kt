package com.example.data.repository

import android.content.Context
import com.example.util.setMergeWithVersion
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.data.local.TacticalMeshRelayDao
import com.example.data.local.TacticalMeshRelayPacketEntity
import com.example.model.MeshNodeType
import com.example.model.MeshPacketPriority
import com.example.model.MeshRelayEnvelope
import com.example.model.TacticalMeshRelayEngine
import com.example.training.SandboxTrainingManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Wrapper additive Multi-Hop Mesh & Soket Drone Relay (Modul #15).
 * Menjaga penuh Frozen Core `tactical_mesh_packets` & `TacticalMeshManager` tanpa modifikasi.
 */
class TacticalMeshRelay(
    private val dao: TacticalMeshRelayDao,
    private val firestoreProvider: () -> FirebaseFirestore? = { null }
) {
    fun observePackets(): Flow<List<TacticalMeshRelayPacketEntity>> = dao.observePackets()

    suspend fun ensureSeededDefaults() {
        if (dao.countPackets() > 0) return
        val now = System.currentTimeMillis()
        dao.insertPacketsIfAbsent(
            listOf(
                TacticalMeshRelayPacketEntity(
                    packetId = "MESH-SOS-SIM-01",
                    originNodeId = "TRC-01",
                    originNodeType = MeshNodeType.TRC_HP.code,
                    viaNodeId = "DRONE-RELAY-01 (DRONE_RELAY)",
                    hopCount = 2,
                    ttl = TacticalMeshRelayEngine.DEFAULT_TTL,
                    seenByCsv = "TRC-01,TRC-02,DRONE-RELAY-01",
                    priorityCode = MeshPacketPriority.SOS_CRITICAL.code,
                    payloadType = "SOS_BEACON",
                    summaryText = "SIMULASI: Permintaan evakuasi perahu karet di titik kumpul terisolasi banjir.",
                    lat = -2.5833,
                    lon = 101.1167,
                    batteryPct = 78,
                    rssiDbm = -68,
                    isDroneBridgeReady = true,
                    isSimulation = true,
                    recordedByName = "Seed Simulasi",
                    recordedByNip = "",
                    recordedByRole = "TRC",
                    createdAt = now - 60_000L,
                    updatedAt = now - 60_000L,
                    syncStatus = STATUS_SENT_CLOUD
                ),
                TacticalMeshRelayPacketEntity(
                    packetId = "MESH-NORM-SIM-02",
                    originNodeId = "TRC-03",
                    originNodeType = MeshNodeType.TRC_HP.code,
                    viaNodeId = "TRC-03",
                    hopCount = 0,
                    ttl = TacticalMeshRelayEngine.DEFAULT_TTL,
                    seenByCsv = "TRC-03",
                    priorityCode = MeshPacketPriority.URGENT.code,
                    payloadType = "LOG_STATUS",
                    summaryText = "SIMULASI: Jalur lintas Air Manjunto tergenang 40 cm, perlu pengalihan rute.",
                    lat = -2.4510,
                    lon = 101.1520,
                    batteryPct = 86,
                    rssiDbm = -74,
                    isDroneBridgeReady = false,
                    isSimulation = true,
                    recordedByName = "Seed Simulasi",
                    recordedByNip = "",
                    recordedByRole = "TRC",
                    createdAt = now - 30_000L,
                    updatedAt = now - 30_000L,
                    syncStatus = STATUS_SENT_CLOUD
                )
            )
        )
    }

    suspend fun enqueuePacket(
        originNodeId: String,
        originNodeType: MeshNodeType,
        priority: MeshPacketPriority,
        payloadType: String,
        summaryText: String,
        ttl: Int,
        lat: Double,
        lon: Double,
        batteryPct: Int,
        rssiDbm: Int,
        isSimulation: Boolean,
        officerName: String,
        officerNip: String,
        officerRole: String,
        context: Context? = null
    ): Result<TacticalMeshRelayPacketEntity> {
        TacticalMeshRelayEngine.validatePacketInput(originNodeId, summaryText, ttl, officerRole)
            .onFailure { return Result.failure(it) }
        val now = System.currentTimeMillis()
        val cleanOrigin = originNodeId.trim().uppercase()
        val entity = TacticalMeshRelayPacketEntity(
            packetId = "MESH-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}",
            originNodeId = cleanOrigin,
            originNodeType = originNodeType.code,
            viaNodeId = cleanOrigin,
            hopCount = 0,
            ttl = ttl.coerceIn(1, TacticalMeshRelayEngine.MAX_TTL),
            seenByCsv = cleanOrigin,
            priorityCode = priority.code,
            payloadType = payloadType.trim().ifBlank { "TELEMETRY" }.take(40),
            summaryText = summaryText.trim().take(280),
            lat = lat,
            lon = lon,
            batteryPct = batteryPct.coerceIn(0, 100),
            rssiDbm = rssiDbm.coerceIn(-120, 0),
            isDroneBridgeReady = originNodeType == MeshNodeType.DRONE_RELAY,
            isSimulation = isSimulation,
            recordedByName = officerName.ifBlank { "Petugas TRC" },
            recordedByNip = officerNip.take(40),
            recordedByRole = officerRole,
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertPacket(entity)
        attemptRelay(context)
        return Result.success(entity)
    }

    suspend fun forwardPacketHop(
        packetId: String,
        relayNodeId: String,
        relayNodeType: MeshNodeType,
        rssiDbm: Int = -65,
        batteryPct: Int = 82,
        officerRole: String,
        context: Context? = null
    ): Result<TacticalMeshRelayPacketEntity> {
        if (!TacticalMeshRelayEngine.canOperateMeshRelay(officerRole)) {
            return Result.failure(SecurityException("RBAC: Forwarding relay khusus petugas TRC/BPBD."))
        }
        val current = dao.getPacketById(packetId)
            ?: return Result.failure(IllegalArgumentException("Paket relay tidak ditemukan."))
        val env = toEnvelope(current)
        val forwarded = TacticalMeshRelayEngine.forwardEnvelope(
            envelope = env,
            currentNodeId = relayNodeId,
            currentNodeType = relayNodeType,
            rssiDbm = rssiDbm,
            batteryPct = batteryPct
        ) ?: return Result.failure(
            IllegalStateException("Paket tidak dapat diteruskan (TTL habis atau node sudah ada di seenBy).")
        )
        val updated = current.copy(
            viaNodeId = forwarded.viaNodeId,
            hopCount = forwarded.hopCount,
            seenByCsv = TacticalMeshRelayEngine.joinSeenBy(forwarded.seenBy),
            rssiDbm = forwarded.rssiDbm,
            batteryPct = forwarded.batteryPct,
            isDroneBridgeReady = current.isDroneBridgeReady || relayNodeType == MeshNodeType.DRONE_RELAY,
            updatedAt = forwarded.timestamp,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertPacket(updated)
        attemptRelay(context)
        return Result.success(updated)
    }

    suspend fun ingestDroneSocketJson(
        rawJson: String,
        officerName: String,
        officerNip: String,
        officerRole: String,
        context: Context? = null
    ): Result<TacticalMeshRelayPacketEntity> {
        if (!TacticalMeshRelayEngine.canOperateMeshRelay(officerRole)) {
            return Result.failure(SecurityException("RBAC: Ingest soket drone khusus petugas TRC/BPBD."))
        }
        val env = TacticalMeshRelayEngine.parseDroneSocketPayloadJson(rawJson)
            .getOrElse { return Result.failure(it) }
        val existing = dao.getPacketById(env.packetId)
        if (existing != null && existing.hopCount <= env.hopCount) {
            return Result.failure(IllegalStateException("Dedupe: paket ${env.packetId} sudah tersimpan dengan hop lebih pendek."))
        }
        val now = System.currentTimeMillis()
        val entity = TacticalMeshRelayPacketEntity(
            packetId = env.packetId,
            originNodeId = env.originNodeId,
            originNodeType = env.originNodeType.code,
            viaNodeId = env.viaNodeId,
            hopCount = env.hopCount,
            ttl = env.ttl,
            seenByCsv = TacticalMeshRelayEngine.joinSeenBy(env.seenBy),
            priorityCode = env.priority.code,
            payloadType = env.payloadType,
            summaryText = env.summaryText,
            lat = env.lat,
            lon = env.lon,
            batteryPct = env.batteryPct,
            rssiDbm = env.rssiDbm,
            isDroneBridgeReady = true,
            isSimulation = true,
            recordedByName = officerName.ifBlank { "Drone Socket Bridge" },
            recordedByNip = officerNip.take(40),
            recordedByRole = officerRole,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsertPacket(entity)
        attemptRelay(context)
        return Result.success(entity)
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
                Log.w(TAG, "Relay multi-hop Firestore tertunda: ${e.message}")
            }
        }
    }

    suspend fun syncPendingToFirestore(): Int {
        val db = firestoreProvider() ?: return 0
        var synced = 0
        for (pkt in runCatching { dao.getPendingPackets() }.getOrDefault(emptyList())) {
            try {
                db.collection(COL_RELAY_PACKETS).document(pkt.packetId)
                    .setMergeWithVersion(buildFirestoreMap(pkt)).await()
                dao.updateSyncStatus(pkt.packetId, STATUS_SENT_CLOUD)
                synced++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal sync paket relay ${pkt.packetId}: ${e.message}")
            }
        }
        return synced
    }

    companion object {
        private const val TAG = "TacticalMeshRelay"
        const val COL_RELAY_PACKETS = "tactical_mesh_relay_packets"
        const val STATUS_PENDING_RELAY = "PENDING_RELAY"
        const val STATUS_SENT_CLOUD = "SENT_CLOUD"

        fun toEnvelope(e: TacticalMeshRelayPacketEntity): MeshRelayEnvelope = MeshRelayEnvelope(
            packetId = e.packetId,
            originNodeId = e.originNodeId,
            originNodeType = MeshNodeType.fromCode(e.originNodeType),
            viaNodeId = e.viaNodeId,
            hopCount = e.hopCount,
            ttl = e.ttl,
            seenBy = TacticalMeshRelayEngine.parseSeenBy(e.seenByCsv),
            priority = MeshPacketPriority.fromCode(e.priorityCode),
            payloadType = e.payloadType,
            summaryText = e.summaryText,
            lat = e.lat,
            lon = e.lon,
            batteryPct = e.batteryPct,
            rssiDbm = e.rssiDbm,
            timestamp = e.updatedAt
        )

        fun buildFirestoreMap(e: TacticalMeshRelayPacketEntity): Map<String, Any> = mapOf(
            "packetId" to e.packetId,
            "originNodeId" to e.originNodeId,
            "originNodeType" to e.originNodeType,
            "viaNodeId" to e.viaNodeId,
            "hopCount" to e.hopCount,
            "ttl" to e.ttl,
            "seenByCsv" to e.seenByCsv,
            "priorityCode" to e.priorityCode,
            "payloadType" to e.payloadType,
            "summaryText" to e.summaryText,
            "lat" to e.lat,
            "lon" to e.lon,
            "batteryPct" to e.batteryPct,
            "rssiDbm" to e.rssiDbm,
            "isDroneBridgeReady" to e.isDroneBridgeReady,
            "isSimulation" to e.isSimulation,
            "recordedByName" to e.recordedByName,
            "recordedByNip" to e.recordedByNip,
            "recordedByRole" to e.recordedByRole,
            "createdAt" to e.createdAt,
            "updatedAt" to e.updatedAt,
            "syncStatus" to STATUS_SENT_CLOUD
        )

        fun createDefault(context: Context): TacticalMeshRelay {
            val appCtx = context.applicationContext ?: context
            val db = AppDatabase.getInstance(appCtx)
            return TacticalMeshRelay(
                dao = db.tacticalMeshRelayDao(),
                firestoreProvider = { FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull() }
            )
        }
    }
}
