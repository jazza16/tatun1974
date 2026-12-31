package com.example.data.meshchat

import android.content.Context
import com.example.util.setMergeWithVersion
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.mesh.TacticalMeshManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.util.UUID

/**
 * Manager MVP "Mesh Chat TRC" (1 channel GENERAL, tanpa priority).
 * Terhubung secara additive ke [TacticalMeshManager] untuk broadcast & multi-hop offline,
 * serta menyinkronkan antrean `PENDING_RELAY` ke Firestore saat koneksi internet kembali tersedia.
 */
class MeshChatManager(
    private val dao: MeshChatDao,
    private val mesh: TacticalMeshManager = TacticalMeshManager,
    private val firestore: FirebaseFirestore? = null,
    private val appContext: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val payloadHandler: (String, String) -> Unit = ::onPayloadReceived

    @Volatile
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun register() {
        mesh.onPayloadReceivedListener = payloadHandler
        startConnectivityObserver()
    }

    fun unregister() {
        if (mesh.onPayloadReceivedListener === payloadHandler) {
            mesh.onPayloadReceivedListener = null
        }
        stopConnectivityObserver()
    }

    suspend fun sendMessage(
        senderId: String,
        senderName: String,
        senderRole: String,
        content: String,
        replyToId: String? = null,
        replyToPreview: String? = null
    ): MeshChatMessageEntity {
        val now = System.currentTimeMillis()
        val messageId = UUID.randomUUID().toString()
        val cleanReplyToId = replyToId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanReplyToPreview = replyToPreview?.trim()?.takeIf { it.isNotEmpty() }

        val entity = MeshChatMessageEntity(
            messageId = messageId,
            senderId = senderId.trim(),
            senderName = senderName.trim().ifBlank { senderId.trim().ifBlank { "Personil TRC" } },
            senderRole = senderRole.trim(),
            messageType = TYPE_TEXT,
            content = content,
            replyToId = cleanReplyToId,
            replyToPreview = cleanReplyToPreview,
            timestamp = now,
            direction = DIRECTION_OUTGOING,
            deliveryStatus = STATUS_PENDING,
            hopCount = 0,
            seenBy = "",
            sourceNode = "",
            syncStatus = SYNC_PENDING_RELAY,
            createdAt = now
        )

        dao.upsertMessage(entity)
        MeshChatAuditLogger.logSend(
            context = appContext,
            nip = entity.senderId,
            name = entity.senderName,
            role = entity.senderRole,
            messageId = entity.messageId,
            timestamp = entity.timestamp
        )

        val payloadJson = buildPayloadJson(
            messageId = entity.messageId,
            senderId = entity.senderId,
            senderName = entity.senderName,
            senderRole = entity.senderRole,
            content = entity.content,
            replyToId = entity.replyToId,
            replyToPreview = entity.replyToPreview,
            timestamp = entity.timestamp,
            hopCount = 0,
            seenBy = ""
        )

        val sentToPeers = mesh.broadcastRawPayload(payloadJson)
        val finalEntity = if (sentToPeers) {
            dao.updateDeliveryStatus(messageId, STATUS_SENT_TO_PEERS)
            entity.copy(deliveryStatus = STATUS_SENT_TO_PEERS)
        } else {
            entity
        }

        if (isInternetAvailable()) {
            scope.launch { syncPendingToFirestore() }
        }

        return finalEntity
    }

    private fun onPayloadReceived(peerId: String, payloadJson: String) {
        val parsed = parseMeshChatPayload(payloadJson) ?: return
        val cleanPeerId = peerId.trim()

        scope.launch {
            try {
                val existing = dao.getById(parsed.messageId)
                if (existing != null) {
                    val seenSet = parseSeenBy(existing.seenBy)
                    if (cleanPeerId.isNotEmpty() && seenSet.add(cleanPeerId)) {
                        dao.upsertMessage(existing.copy(seenBy = seenSet.joinToString(",")))
                    }
                    return@launch
                }

                val seenSet = parseSeenBy(parsed.seenBy)
                val shouldForward = parsed.hopCount < MAX_HOP_COUNT &&
                    (cleanPeerId.isEmpty() || !seenSet.contains(cleanPeerId))
                if (cleanPeerId.isNotEmpty()) {
                    seenSet.add(cleanPeerId)
                }
                val updatedSeenBy = seenSet.joinToString(",")
                val now = System.currentTimeMillis()

                val incomingEntity = MeshChatMessageEntity(
                    messageId = parsed.messageId,
                    senderId = parsed.senderId,
                    senderName = parsed.senderName,
                    senderRole = parsed.senderRole,
                    messageType = TYPE_TEXT,
                    content = parsed.content,
                    replyToId = parsed.replyToId,
                    replyToPreview = parsed.replyToPreview,
                    timestamp = parsed.timestamp,
                    direction = DIRECTION_INCOMING,
                    deliveryStatus = STATUS_SENT_TO_PEERS,
                    hopCount = parsed.hopCount,
                    seenBy = updatedSeenBy,
                    sourceNode = cleanPeerId,
                    syncStatus = SYNC_PENDING_RELAY,
                    createdAt = now
                )

                dao.upsertMessage(incomingEntity)
                if (!MeshChatUnreadPrefs.isChatTabOpen) {
                    MeshChatUnreadPrefs.increment(appContext)
                }
                MeshChatAuditLogger.logReceived(
                    context = appContext,
                    messageId = incomingEntity.messageId,
                    senderId = incomingEntity.senderId,
                    senderName = incomingEntity.senderName,
                    senderRole = incomingEntity.senderRole,
                    timestamp = incomingEntity.timestamp
                )

                if (shouldForward) {
                    val forwardJson = buildPayloadJson(
                        messageId = parsed.messageId,
                        senderId = parsed.senderId,
                        senderName = parsed.senderName,
                        senderRole = parsed.senderRole,
                        content = parsed.content,
                        replyToId = parsed.replyToId,
                        replyToPreview = parsed.replyToPreview,
                        timestamp = parsed.timestamp,
                        hopCount = parsed.hopCount + 1,
                        seenBy = updatedSeenBy
                    )
                    mesh.broadcastRawPayload(forwardJson)
                }

                if (isInternetAvailable()) {
                    syncPendingToFirestore()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal memproses payload MESH_CHAT ${parsed.messageId}: ${e.message}")
            }
        }
    }

    suspend fun syncPendingToFirestore(): Int {
        if (!isInternetAvailable()) return 0
        return syncMutex.withLock {
            val db = firestore ?: FirestoreHelper.getFirestoreOrThrow(appContext).getOrNull()
                ?: return@withLock 0
            val pending = dao.getPendingRelay()
            if (pending.isEmpty()) return@withLock 0

            var syncedCount = 0
            for (entity in pending) {
                try {
                    val payload = mapOf<String, Any?>(
                        "messageId" to entity.messageId,
                        "senderId" to entity.senderId,
                        "senderName" to entity.senderName,
                        "senderRole" to entity.senderRole,
                        "messageType" to entity.messageType,
                        "content" to entity.content,
                        "replyToId" to entity.replyToId,
                        "replyToPreview" to entity.replyToPreview,
                        "timestamp" to entity.timestamp,
                        "direction" to entity.direction,
                        "deliveryStatus" to entity.deliveryStatus,
                        "hopCount" to entity.hopCount,
                        "seenBy" to entity.seenBy,
                        "sourceNode" to entity.sourceNode,
                        "syncStatus" to entity.syncStatus,
                        "createdAt" to entity.createdAt
                    )
                    db.collection(FIRESTORE_COLLECTION)
                        .document(entity.messageId)
                        .setMergeWithVersion(payload)
                        .await()
                    dao.updateSyncStatus(entity.messageId, SYNC_SENT_CLOUD)
                    dao.updateDeliveryStatus(entity.messageId, STATUS_RELAYED_TO_CLOUD)
                    syncedCount++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Sync Firestore tertunda untuk ${entity.messageId}: ${e.message}")
                }
            }
            syncedCount
        }
    }

    suspend fun cleanupOldMessages(days: Int = DEFAULT_RETENTION_DAYS) {
        val cutoff = System.currentTimeMillis() - (days.coerceAtLeast(1) * 86_400_000L)
        runCatching { dao.deleteOlderThan(cutoff) }
            .onFailure { Log.w(TAG, "Gagal cleanup pesan lama MeshChat: ${it.message}") }
    }

    fun startConnectivityObserver() {
        val cm = appContext.applicationContext
            .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        if (networkCallback != null) {
            if (isInternetAvailable()) {
                scope.launch { syncPendingToFirestore() }
            }
            return
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (isInternetAvailable()) {
                    scope.launch { syncPendingToFirestore() }
                }
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                val online = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                if (online) {
                    scope.launch { syncPendingToFirestore() }
                }
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        runCatching {
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
        }.onFailure { err ->
            Log.w(TAG, "Gagal mendaftarkan NetworkCallback MeshChat: ${err.message}")
        }

        if (isInternetAvailable()) {
            scope.launch { syncPendingToFirestore() }
        }
    }

    fun stopConnectivityObserver() {
        val cm = appContext.applicationContext
            .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val cb = networkCallback ?: return
        runCatching { cm.unregisterNetworkCallback(cb) }
        networkCallback = null
    }

    private fun isInternetAvailable(): Boolean {
        val cm = appContext.applicationContext
            .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun buildPayloadJson(
        messageId: String,
        senderId: String,
        senderName: String,
        senderRole: String,
        content: String,
        replyToId: String?,
        replyToPreview: String?,
        timestamp: Long,
        hopCount: Int,
        seenBy: String
    ): String {
        return JSONObject().apply {
            put("type", PAYLOAD_TYPE_MESH_CHAT)
            put("messageId", messageId)
            put("senderId", senderId)
            put("senderName", senderName)
            put("senderRole", senderRole)
            put("content", content)
            put("replyToId", replyToId ?: JSONObject.NULL)
            put("replyToPreview", replyToPreview ?: JSONObject.NULL)
            put("timestamp", timestamp)
            put("hopCount", hopCount)
            put("seenBy", seenBy)
        }.toString()
    }

    private fun parseMeshChatPayload(rawJson: String): ParsedPayload? {
        return try {
            val obj = JSONObject(rawJson)
            if (obj.optString("type") != PAYLOAD_TYPE_MESH_CHAT) return null
            val messageId = obj.optString("messageId", "").trim()
            if (messageId.isBlank()) return null

            val replyToId = if (obj.isNull("replyToId")) {
                null
            } else {
                obj.optString("replyToId", "").trim().takeIf { it.isNotEmpty() }
            }
            val replyToPreview = if (obj.isNull("replyToPreview")) {
                null
            } else {
                obj.optString("replyToPreview", "").trim().takeIf { it.isNotEmpty() }
            }

            ParsedPayload(
                messageId = messageId,
                senderId = obj.optString("senderId", "").trim(),
                senderName = obj.optString("senderName", "Personil TRC").trim().ifBlank { "Personil TRC" },
                senderRole = obj.optString("senderRole", "").trim(),
                content = obj.optString("content", ""),
                replyToId = replyToId,
                replyToPreview = replyToPreview,
                timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                hopCount = obj.optInt("hopCount", 0).coerceAtLeast(0),
                seenBy = obj.optString("seenBy", "")
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun parseSeenBy(csv: String): LinkedHashSet<String> {
        val result = LinkedHashSet<String>()
        if (csv.isBlank()) return result
        csv.split(',').forEach { raw ->
            val token = raw.trim()
            if (token.isNotEmpty()) result.add(token)
        }
        return result
    }

    private data class ParsedPayload(
        val messageId: String,
        val senderId: String,
        val senderName: String,
        val senderRole: String,
        val content: String,
        val replyToId: String?,
        val replyToPreview: String?,
        val timestamp: Long,
        val hopCount: Int,
        val seenBy: String
    )

    companion object {
        private const val TAG = "MeshChatManager"
        const val PAYLOAD_TYPE_MESH_CHAT = "MESH_CHAT"
        const val FIRESTORE_COLLECTION = "mesh_chat_messages"
        const val TYPE_TEXT = "TEXT"
        const val DIRECTION_OUTGOING = "OUTGOING"
        const val DIRECTION_INCOMING = "INCOMING"
        const val STATUS_PENDING = "PENDING"
        const val STATUS_SENT_TO_PEERS = "SENT_TO_PEERS"
        const val STATUS_RELAYED_TO_CLOUD = "RELAYED_TO_CLOUD"
        const val STATUS_FAILED = "FAILED"
        const val SYNC_PENDING_RELAY = "PENDING_RELAY"
        const val SYNC_SENT_CLOUD = "SENT_CLOUD"
        const val MAX_HOP_COUNT = 5
        const val DEFAULT_RETENTION_DAYS = 30

        suspend fun cleanupOldMessages(context: Context, days: Int = DEFAULT_RETENTION_DAYS) {
            val cutoff = System.currentTimeMillis() - (days.coerceAtLeast(1) * 86_400_000L)
            runCatching {
                AppDatabase.getDatabase(context.applicationContext)
                    .meshChatDao()
                    .deleteOlderThan(cutoff)
            }.onFailure {
                Log.w(TAG, "Gagal cleanup pesan lama MeshChat: ${it.message}")
            }
        }
    }
}
