package com.example.ui.meshchat

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.mesh.TacticalMeshManager
import com.example.data.meshchat.MeshChatManager
import com.example.data.meshchat.MeshChatMessageEntity
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val ChatVoid = Color(0xFF070B12)
private val ChatSurface = Color(0xFF0F172A)
private val ChatBorder = Color(0xFF283548)
private val ChatCyan = Color(0xFF22D3EE)
private val ChatGreen = Color(0xFF22C55E)
private val ChatRed = Color(0xFFEF4444)
private val ChatSlate = Color(0xFF94A3B8)
private val BubbleOutgoing = Color(0xFF0C3A45)
private val BubbleOutgoingBorder = Color(0xFF155E75)
private val BubbleIncoming = Color(0xFF1E293B)
private val BubbleIncomingBorder = Color(0xFF334155)
private val ReplyBoxBg = Color(0xFF09111E)

/**
 * Panel UI "Mesh Chat TRC" MVP (1 channel GENERAL, gaya WA, Tactical Dark HUD).
 * Additive & offline-first: membaca aliran pesan dari Room [MeshChatDao]
 * dan mengirim/menerima pesan melalui [MeshChatManager].
 */
@Composable
fun MeshChatPanel(
    officerNip: String,
    officerName: String,
    officerRole: String,
    applySystemInsets: Boolean = false,
    isCompactImeMode: Boolean = false
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val dao = remember(appContext) {
        AppDatabase.getDatabase(appContext).meshChatDao()
    }
    val chatManager = remember(dao, appContext) {
        MeshChatManager(
            dao = dao,
            mesh = TacticalMeshManager,
            firestore = FirestoreHelper.getFirestoreOrThrow(appContext).getOrNull(),
            appContext = appContext
        )
    }

    DisposableEffect(chatManager) {
        chatManager.register()
        onDispose {
            chatManager.unregister()
        }
    }

    val meshState by TacticalMeshManager.uiState.collectAsStateWithLifecycle()
    val messages by remember(dao) {
        dao.getAllFlow()
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val reversedMessages = remember(messages) { messages.asReversed() }

    var inputText by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<MeshChatMessageEntity?>(null) }
    var isSending by remember { mutableStateOf(false) }

    LaunchedEffect(messages.size, isCompactImeMode) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(0)
        }
    }

    fun sendCurrentMessage() {
        val text = inputText.trim()
        if (text.isBlank() || isSending) return
        val currentReply = replyTo
        isSending = true
        scope.launch {
            try {
                chatManager.sendMessage(
                    senderId = officerNip.ifBlank { officerName },
                    senderName = officerName.ifBlank { "Personil TRC" },
                    senderRole = officerRole,
                    content = text,
                    replyToId = currentReply?.messageId,
                    replyToPreview = currentReply?.let {
                        "${it.senderName}: ${it.content.take(80)}"
                    }
                )
                inputText = ""
                replyTo = null
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    "Gagal mengirim pesan: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            } finally {
                isSending = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChatVoid)
            .let { mod -> if (applySystemInsets) mod.imePadding() else mod }
            .testTag("mesh_chat_panel")
    ) {
        // 1. HEADER
        Surface(
            color = ChatSurface,
            border = BorderStroke(1.dp, ChatBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = if (isCompactImeMode) 6.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Forum,
                        contentDescription = "Ikon Mesh Chat",
                        tint = ChatCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "MESH CHAT",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            color = ChatCyan
                        )
                        Text(
                            text = "Channel GENERAL • ${messages.size} pesan",
                            fontSize = 10.sp,
                            color = ChatSlate
                        )
                    }
                }

                if (meshState.isMeshEnabled) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ChatGreen.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, ChatGreen.copy(alpha = 0.7f)),
                        modifier = Modifier.testTag("badge_mesh_chat_offline_ready")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(ChatGreen)
                            )
                            Text(
                                text = "OFFLINE-READY",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                color = ChatGreen
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFF1E293B),
                        border = BorderStroke(1.dp, ChatBorder)
                    ) {
                        Text(
                            text = "STANDBY",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = ChatSlate,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // 2. DAFTAR PESAN (reverseLayout = true agar pesan terbaru di bawah seperti WA)
        if (reversedMessages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Forum,
                        contentDescription = null,
                        tint = ChatSlate.copy(alpha = 0.6f),
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "Belum ada pesan di channel GENERAL",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Tulis pesan untuk berkoordinasi dengan unit TRC sekitar. Saat Mesh aktif, pesan diteruskan offline dan otomatis tersinkron ke cloud saat sinyal tersedia.",
                        fontSize = 11.5.sp,
                        color = ChatSlate,
                        lineHeight = 16.sp
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                reverseLayout = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("mesh_chat_list"),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = reversedMessages,
                    key = { it.messageId }
                ) { msg ->
                    val isOutgoing = msg.direction == MeshChatManager.DIRECTION_OUTGOING
                    MeshChatBubble(
                        message = msg,
                        isOutgoing = isOutgoing,
                        onReply = { replyTo = msg },
                        onCopy = {
                            clipboardManager.setText(AnnotatedString(msg.content))
                            Toast.makeText(context, "Teks disalin", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }

        // 3. REPLY PREVIEW AKTIF
        AnimatedVisibility(visible = replyTo != null) {
            val activeReply = replyTo
            if (activeReply != null) {
                Surface(
                    color = ReplyBoxBg,
                    border = BorderStroke(1.dp, ChatCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mesh_chat_reply_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(32.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(ChatCyan)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Membalas: ${activeReply.content} — ${activeReply.senderName}",
                            fontSize = 11.5.sp,
                            color = Color(0xFFE2E8F0),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { replyTo = null },
                            modifier = Modifier.testTag("btn_mesh_chat_cancel_reply")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Batal membalas",
                                tint = ChatSlate,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4. INPUT BAR BAWAH
        Surface(
            color = ChatSurface,
            border = BorderStroke(1.dp, ChatBorder),
            modifier = Modifier
                .fillMaxWidth()
                .let { mod -> if (applySystemInsets) mod.navigationBarsPadding() else mod }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = "Tulis pesan...",
                            fontSize = 13.sp,
                            color = ChatSlate
                        )
                    },
                    maxLines = if (isCompactImeMode) 3 else 4,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = ChatCyan,
                        unfocusedBorderColor = ChatBorder,
                        focusedContainerColor = ChatVoid,
                        unfocusedContainerColor = ChatVoid,
                        cursorColor = ChatCyan
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_mesh_chat_message")
                )

                val canSend = inputText.isNotBlank() && !isSending
                IconButton(
                    onClick = { sendCurrentMessage() },
                    enabled = canSend,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (canSend) ChatCyan else Color(0xFF1E293B))
                        .testTag("btn_mesh_chat_send")
                ) {
                    if (isSending) {
                        CircularProgressIndicator(
                            color = ChatVoid,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Kirim pesan",
                            tint = if (canSend) ChatVoid else ChatSlate,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MeshChatBubble(
    message: MeshChatMessageEntity,
    isOutgoing: Boolean,
    onReply: () -> Unit,
    onCopy: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val timeLabel = remember(message.timestamp) {
        val fmt = SimpleDateFormat("HH:mm", Locale.forLanguageTag("id-ID"))
        fmt.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        fmt.format(Date(message.timestamp))
    }

    val (statusGlyph, statusColor) = when (message.deliveryStatus) {
        MeshChatManager.STATUS_RELAYED_TO_CLOUD -> "✓✓" to ChatCyan
        MeshChatManager.STATUS_SENT_TO_PEERS -> "✓" to Color(0xFFCBD5E1)
        MeshChatManager.STATUS_FAILED -> "!" to ChatRed
        else -> "🕐" to ChatSlate
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isOutgoing) Alignment.End else Alignment.Start
    ) {
        if (!isOutgoing) {
            Text(
                text = message.senderName.ifBlank { "Personil TRC" },
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = ChatCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 6.dp, bottom = 2.dp)
            )
        }

        Box {
            Surface(
                shape = RoundedCornerShape(
                    topStart = if (isOutgoing) 14.dp else 4.dp,
                    topEnd = if (isOutgoing) 4.dp else 14.dp,
                    bottomStart = 14.dp,
                    bottomEnd = 14.dp
                ),
                color = if (isOutgoing) BubbleOutgoing else BubbleIncoming,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isOutgoing) BubbleOutgoingBorder else BubbleIncomingBorder
                ),
                modifier = Modifier
                    .widthIn(min = 96.dp, max = 290.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = if (isOutgoing) 14.dp else 4.dp,
                            topEnd = if (isOutgoing) 4.dp else 14.dp,
                            bottomStart = 14.dp,
                            bottomEnd = 14.dp
                        )
                    )
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { menuExpanded = true }
                    )
                    .testTag("mesh_chat_bubble_${message.messageId}")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!message.replyToId.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ReplyBoxBg,
                            border = BorderStroke(1.dp, ChatCyan.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(2.5.dp)
                                        .height(20.dp)
                                        .background(ChatCyan)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = message.replyToPreview?.takeIf { it.isNotBlank() }
                                        ?: "Balasan pesan",
                                    fontSize = 11.sp,
                                    color = ChatSlate,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Text(
                        text = message.content,
                        fontSize = 13.5.sp,
                        color = Color.White,
                        lineHeight = 19.sp
                    )

                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = timeLabel,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = ChatSlate
                        )
                        if (isOutgoing) {
                            Text(
                                text = statusGlyph,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                        }
                    }
                }
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier.background(ChatSurface)
            ) {
                DropdownMenuItem(
                    text = { Text("Balas", color = Color.White) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Reply,
                            contentDescription = null,
                            tint = ChatCyan
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onReply()
                    },
                    modifier = Modifier.testTag("menu_mesh_chat_reply")
                )
                DropdownMenuItem(
                    text = { Text("Salin teks", color = Color.White) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = null,
                            tint = ChatSlate
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onCopy()
                    },
                    modifier = Modifier.testTag("menu_mesh_chat_copy")
                )
            }
        }
    }
}
