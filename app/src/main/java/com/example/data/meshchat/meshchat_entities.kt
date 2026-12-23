package com.example.data.meshchat

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity untuk pesan lokal offline-first "Mesh Chat TRC" (MVP channel GENERAL).
 */
@Entity(tableName = "mesh_chat_messages")
data class MeshChatMessageEntity(
    @PrimaryKey val messageId: String,
    val senderId: String,
    val senderName: String,
    val senderRole: String,
    val messageType: String = "TEXT",
    val content: String,
    val replyToId: String? = null,
    val replyToPreview: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val direction: String = "OUTGOING",          // OUTGOING | INCOMING
    val deliveryStatus: String = "PENDING",      // PENDING | SENT_TO_PEERS | RELAYED_TO_CLOUD | FAILED
    val hopCount: Int = 0,
    val seenBy: String = "",
    val sourceNode: String = "",
    val syncStatus: String = "PENDING_RELAY",
    val createdAt: Long = System.currentTimeMillis()
)
