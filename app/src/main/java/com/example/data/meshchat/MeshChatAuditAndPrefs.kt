package com.example.data.meshchat

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.PersonnelAuditLogEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Audit logger ringan untuk modul Mesh Chat TRC.
 * Menulis langsung ke tabel audit lokal yang sudah ada (`personnel_audit_logs` via [AppDatabase.auditLogDao]).
 */
object MeshChatAuditLogger {

    private const val TAG = "MeshChatAuditLogger"
    const val ACTION_SEND = "MESH_CHAT_SEND"
    const val ACTION_OPEN = "MESH_CHAT_OPEN"
    const val ACTION_RECEIVED = "MESH_CHAT_RECEIVED"

    suspend fun logSend(
        context: Context,
        nip: String,
        name: String,
        role: String,
        messageId: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        insertSafe(
            context = context,
            nip = nip.trim().ifBlank { "PETUGAS" },
            name = name.trim().ifBlank { "Personil TRC" },
            role = role.trim().ifBlank { "TRC" },
            action = ACTION_SEND,
            timestamp = timestamp,
            deviceInfo = "messageId=$messageId | ${Build.MODEL ?: "Android"}"
        )
    }

    suspend fun logOpen(
        context: Context,
        nip: String,
        name: String,
        role: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        insertSafe(
            context = context,
            nip = nip.trim().ifBlank { "PETUGAS" },
            name = name.trim().ifBlank { "Personil TRC" },
            role = role.trim().ifBlank { "TRC" },
            action = ACTION_OPEN,
            timestamp = timestamp,
            deviceInfo = Build.MODEL ?: "Android"
        )
    }

    suspend fun logReceived(
        context: Context,
        messageId: String,
        senderId: String,
        senderName: String,
        senderRole: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        insertSafe(
            context = context,
            nip = senderId.trim().ifBlank { "PEER" },
            name = senderName.trim().ifBlank { "Personil TRC" },
            role = senderRole.trim().ifBlank { "TRC" },
            action = ACTION_RECEIVED,
            timestamp = timestamp,
            deviceInfo = "messageId=$messageId | senderId=$senderId"
        )
    }

    private suspend fun insertSafe(
        context: Context,
        nip: String,
        name: String,
        role: String,
        action: String,
        timestamp: Long,
        deviceInfo: String
    ) {
        try {
            AppDatabase.getDatabase(context.applicationContext).auditLogDao().insertAuditLog(
                PersonnelAuditLogEntity(
                    nip = nip.take(64),
                    name = name.take(150),
                    role = role.take(80),
                    shift = "-",
                    action = action,
                    timestamp = timestamp,
                    deviceInfo = deviceInfo.take(200)
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menulis audit log $action: ${e.message}")
        }
    }
}

/**
 * Penyimpanan ringan jumlah pesan INCOMING yang belum dibaca via SharedPreferences (`unread_chat_count`).
 */
object MeshChatUnreadPrefs {

    private const val PREFS_NAME = "sipagar_mesh_chat_prefs"
    const val KEY_UNREAD_COUNT = "unread_chat_count"

    private val _unreadCount = MutableStateFlow(0)
    val unreadCountFlow: StateFlow<Int> = _unreadCount.asStateFlow()

    @Volatile
    private var initialized: Boolean = false

    @Volatile
    var isChatTabOpen: Boolean = false

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context): Int {
        val count = runCatching {
            prefs(context).getInt(KEY_UNREAD_COUNT, 0).coerceAtLeast(0)
        }.getOrDefault(0)
        _unreadCount.value = count
        initialized = true
        return count
    }

    fun getCount(context: Context): Int {
        return if (initialized) _unreadCount.value else load(context)
    }

    fun increment(context: Context) {
        synchronized(this) {
            val next = getCount(context) + 1
            runCatching {
                prefs(context).edit().putInt(KEY_UNREAD_COUNT, next).apply()
            }
            _unreadCount.value = next
        }
    }

    fun reset(context: Context) {
        synchronized(this) {
            runCatching {
                prefs(context).edit().putInt(KEY_UNREAD_COUNT, 0).apply()
            }
            _unreadCount.value = 0
            initialized = true
        }
    }
}
