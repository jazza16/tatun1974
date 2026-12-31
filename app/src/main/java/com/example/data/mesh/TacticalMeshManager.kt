package com.example.data.mesh

import android.Manifest
import com.example.util.setMergeWithVersion
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.data.local.TacticalMeshDirection
import com.example.data.local.TacticalMeshPacketEntity
import com.example.data.local.TacticalMeshRelayStatus
import com.example.security.PrdOperationalRole
import com.example.security.UserRole
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class TacticalMeshUiState(
    val isMeshEnabled: Boolean = false,
    val isAdvertising: Boolean = false,
    val isDiscovering: Boolean = false,
    val isOnline: Boolean = false,
    val isRelaying: Boolean = false,
    val detectedNodeCount: Int = 0,
    val connectedNodeCount: Int = 0,
    val discoveredEndpoints: Map<String, String> = emptyMap(),
    val connectedEndpoints: Map<String, String> = emptyMap(),
    val statusMessage: String = "Mesh Darurat TRC siap (Standby)",
    val lastError: String? = null,
    val lastRelayAtMillis: Long? = null
)

object TacticalMeshStatusCode {
    const val KOORDINAT = "KOORDINAT"
    const val BUTUH_EVAKUASI = "BUTUH_EVAKUASI"
    const val JALUR_PUTUS = "JALUR_PUTUS"
    const val AMAN = "AMAN"
    const val PESAN_TAKTIS = "PESAN_TAKTIS"
}

/**
 * Manager komunikasi taktis offline antar-TRC berbasis Google Nearby Connections API
 * (Strategy.P2P_CLUSTER) dengan penyimpanan Store-and-Forward di Room SQLite
 * dan Auto-Relay Gateway otomatis ke Firestore `trc_mesh_messages` saat sinyal internet tersedia.
 */
object TacticalMeshManager {

    private const val TAG = "TacticalMeshManager"
    const val SERVICE_ID = "com.bpbd.mukomuko.sipagar.trc_mesh"
    const val FIRESTORE_COLLECTION = "trc_mesh_messages"
    private const val SESSION_SECRET_SEED = "SIPAGAR_TRC_MESH_V1|BPBD_MUKOMUKO_1706"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val relayMutex = Mutex()

    private val _uiState = MutableStateFlow(TacticalMeshUiState())
    val uiState: StateFlow<TacticalMeshUiState> = _uiState.asStateFlow()

    private val discoveredNodes = ConcurrentHashMap<String, String>()
    private val connectedNodes = ConcurrentHashMap<String, String>()
    private val pendingEndpointNames = ConcurrentHashMap<String, String>()

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var activeTrcId: String = ""

    @Volatile
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    @Volatile
    var onPayloadReceivedListener: ((peerId: String, payloadJson: String) -> Unit)? = null

    fun broadcastRawPayload(payloadJson: String): Boolean {
        val appCtx = appContextRef ?: return false
        val targets = connectedNodes.keys.toList()
        if (targets.isEmpty()) return false
        val payloadBytes = payloadJson.toByteArray(Charsets.UTF_8)
        return runCatching {
            connectionsClient(appCtx).sendPayload(targets, Payload.fromBytes(payloadBytes))
            true
        }.onFailure { err ->
            Log.w(TAG, "Gagal broadcastRawPayload: ${err.message}")
        }.getOrDefault(false)
    }

    fun requiredPermissions(): Array<String> {
        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_WIFI_STATE,
            Manifest.permission.CHANGE_WIFI_STATE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_SCAN)
            perms.add(Manifest.permission.BLUETOOTH_ADVERTISE)
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        return perms.toTypedArray()
    }

    fun hasAllMeshPermissions(context: Context): Boolean {
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * Validasi otoritas RBAC: HANYA petugas dengan role TRC, Operator, atau Manajer (termasuk Kalak/IC)
     * yang diperbolehkan mengaktifkan Tactical Offline Mesh TRC dan melakukan relay ke Firestore.
     */
    fun isAuthorizedRole(role: String?): Boolean {
        val clean = role?.trim().orEmpty()
        if (clean.isBlank()) return false
        val prdRole = PrdOperationalRole.fromRoleString(clean)
        return prdRole == PrdOperationalRole.TRC ||
            prdRole == PrdOperationalRole.OPERATOR_PUSDALOPS ||
            prdRole == PrdOperationalRole.KEPALA_PUSDALOPS ||
            UserRole.isManajer(clean)
    }

    fun validateOfficerMeshAccess(context: Context, roleOverride: String? = null): Boolean {
        val authManager = OfficerAuthManager(context.applicationContext)
        if (!authManager.isOfficerLoggedIn()) return false
        val effectiveRole = roleOverride?.takeIf { it.isNotBlank() } ?: authManager.getOfficerRole()
        return isAuthorizedRole(effectiveRole)
    }

    fun computeTacticalSessionKey(): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(SESSION_SECRET_SEED.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    fun observePackets(context: Context): Flow<List<TacticalMeshPacketEntity>> {
        return AppDatabase.getDatabase(context.applicationContext)
            .tacticalMeshPacketDao()
            .observeAllPackets()
    }

    fun observePendingRelayCount(context: Context): Flow<Int> {
        return AppDatabase.getDatabase(context.applicationContext)
            .tacticalMeshPacketDao()
            .observePendingRelayCount()
    }

    fun isInternetAvailable(context: Context): Boolean {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun enableEmergencyMesh(
        context: Context,
        trcId: String,
        roleOverride: String? = null
    ): Boolean {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        if (!validateOfficerMeshAccess(appCtx, roleOverride)) {
            _uiState.update {
                it.copy(
                    isMeshEnabled = false,
                    lastError = "Akses ditolak: Hanya petugas TRC, Operator, atau Manajer yang berwenang."
                )
            }
            return false
        }
        if (!hasAllMeshPermissions(appCtx)) {
            _uiState.update {
                it.copy(
                    isMeshEnabled = false,
                    lastError = "Izin Bluetooth, Lokasi, atau Wi-Fi Terdekat belum lengkap."
                )
            }
            return false
        }

        val resolvedTrcId = trcId.trim().ifBlank { "TRC-MUKOMUKO" }
        activeTrcId = resolvedTrcId
        _uiState.update {
            it.copy(
                isMeshEnabled = true,
                isOnline = isInternetAvailable(appCtx),
                lastError = null,
                statusMessage = "Mesh Darurat aktif ($resolvedTrcId) • Memindai & menyiarkan node..."
            )
        }

        startMeshAdvertising(appCtx, resolvedTrcId, roleOverride)
        startMeshDiscovery(appCtx, resolvedTrcId, roleOverride)
        startAutoRelayGateway(appCtx)
        return true
    }

    fun disableEmergencyMesh(context: Context) {
        val appCtx = context.applicationContext
        runCatching {
            val client = Nearby.getConnectionsClient(appCtx)
            client.stopAdvertising()
            client.stopDiscovery()
            client.stopAllEndpoints()
        }
        stopAutoRelayGateway(appCtx)
        discoveredNodes.clear()
        connectedNodes.clear()
        pendingEndpointNames.clear()
        _uiState.update {
            it.copy(
                isMeshEnabled = false,
                isAdvertising = false,
                isDiscovering = false,
                detectedNodeCount = 0,
                connectedNodeCount = 0,
                discoveredEndpoints = emptyMap(),
                connectedEndpoints = emptyMap(),
                statusMessage = "Mesh Darurat dinonaktifkan"
            )
        }
    }

    fun startMeshAdvertising(
        context: Context,
        trcId: String,
        roleOverride: String? = null
    ) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        if (!validateOfficerMeshAccess(appCtx, roleOverride)) {
            _uiState.update {
                it.copy(lastError = "Role tidak berwenang memulai advertising mesh TRC.")
            }
            return
        }
        if (!hasAllMeshPermissions(appCtx)) {
            _uiState.update {
                it.copy(lastError = "Izin Nearby/Bluetooth/Lokasi belum diberikan.")
            }
            return
        }

        val cleanTrcId = trcId.trim().ifBlank { "TRC-MUKOMUKO" }
        activeTrcId = cleanTrcId
        val options = AdvertisingOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()

        connectionsClient(appCtx)
            .startAdvertising(cleanTrcId, SERVICE_ID, connectionLifecycleCallback, options)
            .addOnSuccessListener {
                _uiState.update {
                    it.copy(
                        isAdvertising = true,
                        lastError = null,
                        statusMessage = "Advertising aktif sebagai $cleanTrcId (P2P_CLUSTER)"
                    )
                }
            }
            .addOnFailureListener { err ->
                Log.w(TAG, "Gagal startAdvertising: ${err.message}", err)
                _uiState.update {
                    it.copy(
                        isAdvertising = false,
                        lastError = "Advertising gagal: ${err.localizedMessage ?: err.message}"
                    )
                }
            }
    }

    fun startMeshDiscovery(
        context: Context,
        trcId: String,
        roleOverride: String? = null
    ) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        if (!validateOfficerMeshAccess(appCtx, roleOverride)) {
            _uiState.update {
                it.copy(lastError = "Role tidak berwenang memulai discovery mesh TRC.")
            }
            return
        }
        if (!hasAllMeshPermissions(appCtx)) {
            _uiState.update {
                it.copy(lastError = "Izin Nearby/Bluetooth/Lokasi belum diberikan.")
            }
            return
        }

        val cleanTrcId = trcId.trim().ifBlank { "TRC-MUKOMUKO" }
        activeTrcId = cleanTrcId
        val options = DiscoveryOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()

        connectionsClient(appCtx)
            .startDiscovery(SERVICE_ID, endpointDiscoveryCallback, options)
            .addOnSuccessListener {
                _uiState.update {
                    it.copy(
                        isDiscovering = true,
                        lastError = null,
                        statusMessage = "Mencari node TRC sekitar (P2P_CLUSTER)..."
                    )
                }
            }
            .addOnFailureListener { err ->
                Log.w(TAG, "Gagal startDiscovery: ${err.message}", err)
                _uiState.update {
                    it.copy(
                        isDiscovering = false,
                        lastError = "Discovery gagal: ${err.localizedMessage ?: err.message}"
                    )
                }
            }
    }

    /**
     * Mengirim paket taktis JSON ke seluruh node TRC yang terhubung dan menyimpannya ke Room
     * dengan status `PENDING_RELAY` agar otomatis diteruskan ke Firestore saat online.
     */
    suspend fun broadcastTacticalPacket(
        context: Context,
        trcId: String,
        senderName: String,
        senderRole: String,
        lat: Double,
        lon: Double,
        status: String,
        pesan: String
    ): Result<TacticalMeshPacketEntity> {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        if (!validateOfficerMeshAccess(appCtx, senderRole)) {
            return Result.failure(
                SecurityException("Hanya petugas TRC, Operator, atau Manajer yang boleh mengirim paket mesh.")
            )
        }

        val packetId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val sessionKey = computeTacticalSessionKey()
        val cleanTrcId = trcId.trim().ifBlank { "TRC-MUKOMUKO" }

        val packet = TacticalMeshPacketEntity(
            packetId = packetId,
            trcId = cleanTrcId,
            senderName = senderName.trim().ifBlank { "Personil TRC" },
            senderRole = senderRole.trim(),
            lat = lat,
            lon = lon,
            status = status.trim().ifBlank { TacticalMeshStatusCode.KOORDINAT },
            pesan = pesan.trim(),
            timestamp = now,
            sessionKey = sessionKey,
            relayStatus = TacticalMeshRelayStatus.PENDING_RELAY,
            direction = TacticalMeshDirection.OUTGOING
        )

        val dao = AppDatabase.getDatabase(appCtx).tacticalMeshPacketDao()
        dao.insertIgnore(packet)

        val payloadBytes = serializePacketToJson(packet).toByteArray(Charsets.UTF_8)
        val targets = connectedNodes.keys.toList()
        if (targets.isNotEmpty()) {
            runCatching {
                connectionsClient(appCtx).sendPayload(targets, Payload.fromBytes(payloadBytes))
            }.onFailure { err ->
                Log.w(TAG, "Sebagian pengiriman Nearby gagal (tetap disimpan ke antrean Room): ${err.message}")
            }
        }

        if (isInternetAvailable(appCtx)) {
            scope.launch { relayPendingPacketsToFirestore(appCtx, senderRole) }
        }

        return Result.success(packet)
    }

    /**
     * Memantau konektivitas internet menggunakan ConnectivityManager.
     * Saat internet aktif dan pengguna adalah petugas TRC/Operator/Manajer berwenang,
     * otomatis mengunggah seluruh antrean `PENDING_RELAY` ke koleksi Firestore `trc_mesh_messages`.
     */
    fun startAutoRelayGateway(context: Context) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return

        _uiState.update { it.copy(isOnline = isInternetAvailable(appCtx)) }

        if (networkCallback != null) {
            if (isInternetAvailable(appCtx)) {
                scope.launch { relayPendingPacketsToFirestore(appCtx) }
            }
            return
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val online = isInternetAvailable(appCtx)
                _uiState.update { it.copy(isOnline = online) }
                if (online) {
                    scope.launch { relayPendingPacketsToFirestore(appCtx) }
                }
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                val online = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                _uiState.update { it.copy(isOnline = online) }
                if (online) {
                    scope.launch { relayPendingPacketsToFirestore(appCtx) }
                }
            }

            override fun onLost(network: Network) {
                val stillOnline = isInternetAvailable(appCtx)
                _uiState.update { it.copy(isOnline = stillOnline) }
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        runCatching {
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
        }.onFailure { err ->
            Log.w(TAG, "Gagal mendaftarkan ConnectivityManager NetworkCallback: ${err.message}")
        }

        if (isInternetAvailable(appCtx)) {
            scope.launch { relayPendingPacketsToFirestore(appCtx) }
        }
    }

    fun stopAutoRelayGateway(context: Context) {
        val appCtx = context.applicationContext
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val cb = networkCallback ?: return
        runCatching { cm.unregisterNetworkCallback(cb) }
        networkCallback = null
    }

    /**
     * Mengunggah seluruh paket `PENDING_RELAY` dari Room ke Firestore `trc_mesh_messages`,
     * lalu memperbarui statusnya menjadi `SENT`.
     */
    suspend fun relayPendingPacketsToFirestore(
        context: Context,
        roleOverride: String? = null
    ): Int {
        val appCtx = context.applicationContext
        if (!validateOfficerMeshAccess(appCtx, roleOverride)) return 0
        if (!isInternetAvailable(appCtx)) {
            _uiState.update { it.copy(isOnline = false) }
            return 0
        }

        return relayMutex.withLock {
            val dao = AppDatabase.getDatabase(appCtx).tacticalMeshPacketDao()
            val pending = dao.getPendingRelayPackets()
            if (pending.isEmpty()) {
                _uiState.update { it.copy(isOnline = true, isRelaying = false) }
                return@withLock 0
            }

            val firestore = FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull() ?: return@withLock 0
            val authManager = OfficerAuthManager(appCtx)
            val relayerNip = authManager.getSavedNip().ifBlank { authManager.getOfficerBadgeId() }
            val relayerName = authManager.getOfficerName().ifBlank { "Petugas TRC" }
            val relayerRole = roleOverride?.takeIf { it.isNotBlank() }
                ?: authManager.getOfficerRole().ifBlank { "Tim Reaksi Cepat (TRC)" }

            _uiState.update { it.copy(isOnline = true, isRelaying = true) }
            var uploadedCount = 0

            for (packet in pending) {
                try {
                    val now = System.currentTimeMillis()
                    val docData = hashMapOf<String, Any>(
                        "packet_id" to packet.packetId,
                        "trc_id" to packet.trcId,
                        "sender_name" to packet.senderName,
                        "sender_role" to packet.senderRole,
                        "lat" to packet.lat,
                        "lon" to packet.lon,
                        "status" to packet.status,
                        "pesan" to packet.pesan,
                        "timestamp" to packet.timestamp,
                        "session_key" to packet.sessionKey,
                        "direction" to packet.direction,
                        "relayed_by_nip" to relayerNip,
                        "relayed_by_name" to relayerName,
                        "relayed_by_role" to relayerRole,
                        "relayed_at" to now
                    )
                    awaitTask(
                        firestore.collection(FIRESTORE_COLLECTION)
                            .document(packet.packetId)
                            .setMergeWithVersion(docData)
                    )
                    dao.markAsSent(packet.packetId, now)
                    uploadedCount++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Relay paket ${packet.packetId} tertunda: ${e.message}")
                    dao.incrementRelayAttempt(packet.packetId)
                }
            }

            _uiState.update {
                it.copy(
                    isRelaying = false,
                    lastRelayAtMillis = if (uploadedCount > 0) System.currentTimeMillis() else it.lastRelayAtMillis,
                    statusMessage = if (uploadedCount > 0) {
                        "Auto-Relay sukses: $uploadedCount paket terkirim ke Pusdalops"
                    } else {
                        it.statusMessage
                    }
                )
            }
            uploadedCount
        }
    }

    internal fun serializePacketToJson(packet: TacticalMeshPacketEntity): String {
        return JSONObject().apply {
            put("trc_id", packet.trcId)
            put("sender_name", packet.senderName)
            put("sender_role", packet.senderRole)
            put("lat", packet.lat)
            put("lon", packet.lon)
            put("status", packet.status)
            put("pesan", packet.pesan)
            put("timestamp", packet.timestamp)
            put("packet_id", packet.packetId)
            put("session_key", packet.sessionKey)
        }.toString()
    }

    internal fun parseIncomingJson(rawJson: String): TacticalMeshPacketEntity? {
        return try {
            val obj = JSONObject(rawJson)
            val incomingKey = obj.optString("session_key", "")
            if (incomingKey != computeTacticalSessionKey()) {
                Log.w(TAG, "Paket mesh ditolak: session_key tidak valid")
                return null
            }
            val packetId = obj.optString("packet_id", "").trim()
            val trcId = obj.optString("trc_id", "").trim()
            if (packetId.isBlank() || trcId.isBlank()) return null
            TacticalMeshPacketEntity(
                packetId = packetId,
                trcId = trcId,
                senderName = obj.optString("sender_name", trcId),
                senderRole = obj.optString("sender_role", "Tim Reaksi Cepat (TRC)"),
                lat = obj.optDouble("lat", 0.0),
                lon = obj.optDouble("lon", 0.0),
                status = obj.optString("status", TacticalMeshStatusCode.KOORDINAT),
                pesan = obj.optString("pesan", ""),
                timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                sessionKey = incomingKey,
                relayStatus = TacticalMeshRelayStatus.PENDING_RELAY,
                direction = TacticalMeshDirection.INCOMING
            )
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mem-parsing JSON paket mesh: ${e.message}")
            null
        }
    }

    private fun handleIncomingBytes(sourceEndpointId: String, bytes: ByteArray) {
        val appCtx = appContextRef ?: return
        val rawJson = bytes.toString(Charsets.UTF_8)
        val packet = parseIncomingJson(rawJson)
        if (packet != null) {
            scope.launch {
                val dao = AppDatabase.getDatabase(appCtx).tacticalMeshPacketDao()
                val insertedRowId = dao.insertIgnore(packet)
                if (insertedRowId != -1L) {
                    // Multi-hop store-and-forward ke node lain selain pengirim awal
                    val relayPeers = connectedNodes.keys.filter { it != sourceEndpointId }
                    if (relayPeers.isNotEmpty()) {
                        runCatching {
                            connectionsClient(appCtx).sendPayload(relayPeers, Payload.fromBytes(bytes))
                        }
                    }
                    if (isInternetAvailable(appCtx)) {
                        relayPendingPacketsToFirestore(appCtx)
                    }
                }
            }
        }
        onPayloadReceivedListener?.invoke(sourceEndpointId, rawJson)
    }

    private fun syncNodeCounts() {
        val discMap = discoveredNodes.toMap()
        val connMap = connectedNodes.toMap()
        val totalDetected = (discMap.keys + connMap.keys).distinct().size
        _uiState.update {
            it.copy(
                detectedNodeCount = totalDetected,
                connectedNodeCount = connMap.size,
                discoveredEndpoints = discMap,
                connectedEndpoints = connMap
            )
        }
    }

    private fun connectionsClient(context: Context): ConnectionsClient {
        return Nearby.getConnectionsClient(context.applicationContext)
    }

    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            val appCtx = appContextRef ?: return
            discoveredNodes[endpointId] = info.endpointName
            syncNodeCounts()

            val localId = activeTrcId.ifBlank { "TRC-MUKOMUKO" }
            // Deterministic tie-breaker mencegah dual-request tabrakan antar-perangkat
            if (localId <= info.endpointName || !connectedNodes.containsKey(endpointId)) {
                connectionsClient(appCtx)
                    .requestConnection(localId, endpointId, connectionLifecycleCallback)
                    .addOnFailureListener { err ->
                        Log.d(TAG, "Permintaan koneksi ke ${info.endpointName}: ${err.message}")
                    }
            }
        }

        override fun onEndpointLost(endpointId: String) {
            discoveredNodes.remove(endpointId)
            syncNodeCounts()
        }
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            val appCtx = appContextRef ?: return
            pendingEndpointNames[endpointId] = info.endpointName
            discoveredNodes.putIfAbsent(endpointId, info.endpointName)
            syncNodeCounts()
            connectionsClient(appCtx).acceptConnection(endpointId, payloadCallback)
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            val peerName = pendingEndpointNames.remove(endpointId)
                ?: discoveredNodes[endpointId]
                ?: endpointId
            when (result.status.statusCode) {
                ConnectionsStatusCodes.STATUS_OK -> {
                    connectedNodes[endpointId] = peerName
                    _uiState.update {
                        it.copy(statusMessage = "Terhubung ke node TRC: $peerName")
                    }
                    syncNodeCounts()
                }
                ConnectionsStatusCodes.STATUS_CONNECTION_REJECTED,
                ConnectionsStatusCodes.STATUS_ERROR -> {
                    connectedNodes.remove(endpointId)
                    syncNodeCounts()
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            connectedNodes.remove(endpointId)
            syncNodeCounts()
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            if (payload.type == Payload.Type.BYTES) {
                val bytes = payload.asBytes() ?: return
                handleIncomingBytes(endpointId, bytes)
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) = Unit
    }

    private suspend fun <T> awaitTask(task: Task<T>): T = suspendCancellableCoroutine { cont ->
        task.addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }.addOnFailureListener { err ->
            if (cont.isActive) cont.resumeWithException(err)
        }
    }
}
