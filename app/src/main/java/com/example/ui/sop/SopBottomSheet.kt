package com.example.ui.sop

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.glossary.GlossaryEntry
import com.example.data.glossary.GlossaryProvider
import com.example.data.sop.SopAuditLogger
import com.example.data.sop.SopProvider
import com.example.ui.glossary.GlossaryBottomSheet
import com.example.ui.glossary.GlossaryScreen
import kotlinx.coroutines.launch

internal val CentralSopBg = Color(0xFF0F172A)
internal val CentralSopCard = Color(0xFF1E293B)
internal val CentralSopCyan = Color(0xFF38BDF8)
internal val CentralSopPurple = Color(0xFFA855F7)
internal val CentralSopAmber = Color(0xFFF59E0B)
internal val CentralSopRed = Color(0xFFEF4444)
internal val CentralSopRedBg = Color(0xFF3B1219)
internal val CentralSopGreen = Color(0xFF22C55E)
internal val CentralSopGreenBg = Color(0xFF0F291E)

/**
 * BottomSheet SOP in-app reusable untuk seluruh modul SIPAGAR KITA (offline-first, versioned).
 * Otomatis mencatat SOP_OPEN saat dibuka dan SOP_ACK saat tombol persetujuan ditekan.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SopBottomSheet(
    sopId: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    showAck: Boolean = false,
    onAck: (() -> Unit)? = null,
    officerNip: String = "",
    officerName: String = "",
    officerRole: String = "",
    konteks: String = "panel"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val content = remember(sopId) { SopProvider.get(sopId) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showGlossaryScreen by remember { mutableStateOf(false) }
    var activeGlossaryTerm by remember { mutableStateOf<GlossaryEntry?>(null) }

    LaunchedEffect(sopId, content?.versi) {
        if (content != null) {
            SopAuditLogger.logOpen(
                context = context,
                sopId = content.id.ifBlank { sopId },
                versi = content.versi,
                nip = officerNip.ifBlank { null },
                officerName = officerName.ifBlank { null },
                officerRole = officerRole.ifBlank { null },
                konteks = konteks,
                scope = scope
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CentralSopBg,
        contentColor = Color.White,
        modifier = modifier.testTag("sheet_sop_${sopId.lowercase()}")
    ) {
        if (content == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "SOP tidak ditemukan ($sopId)",
                    color = CentralSopAmber,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = "ID SOP belum terdaftar pada SopRegistry lokal.",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp
                )
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Tutup")
                }
            }
            return@ModalBottomSheet
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CentralSopCyan.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, CentralSopCyan.copy(alpha = 0.55f)),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.HealthAndSafety,
                            contentDescription = "Ikon SOP ${content.modul}",
                            tint = CentralSopCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = content.judul,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = content.subtitle,
                        fontSize = 11.sp,
                        color = Color(0xFFCBD5E1),
                        lineHeight = 14.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = CentralSopPurple.copy(alpha = 0.18f),
                        border = BorderStroke(0.8.dp, CentralSopPurple.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "${content.id} • Versi ${content.versi} • Offline",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE9D5FF),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("btn_sop_close_icon_${sopId.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Tutup SOP",
                        tint = Color(0xFF94A3B8)
                    )
                }
            }

            // Acuan Hukum
            if (content.acuan.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CentralSopCard,
                    border = BorderStroke(1.dp, CentralSopAmber.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Gavel,
                                contentDescription = null,
                                tint = CentralSopAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "ACUAN HUKUM & STANDAR",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CentralSopAmber
                            )
                        }
                        content.acuan.forEach { ref ->
                            Text("• $ref", fontSize = 10.8.sp, color = Color(0xFFE2E8F0), lineHeight = 14.sp)
                        }
                    }
                }
            }

            // Stepper Langkah
            Text(
                text = "LANGKAH PENANGANAN (1–${content.langkah.size})",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = CentralSopCyan
            )
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                content.langkah.forEachIndexed { idx, step ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(30.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(26.dp)
                                    .background(CentralSopPurple, CircleShape)
                            ) {
                                Text(
                                    text = "${step.nomor}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                            if (idx < content.langkah.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(44.dp)
                                        .background(CentralSopPurple.copy(alpha = 0.45f))
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CentralSopCard,
                            border = BorderStroke(1.dp, Color(0xFF334155)),
                            modifier = Modifier
                                .weight(1f)
                                .padding(bottom = 8.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = step.judul,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                step.poin.forEach { point ->
                                    SopGlossaryText(
                                        text = "• $point",
                                        fontSize = 10.8.sp,
                                        color = Color(0xFFCBD5E1),
                                        lineHeight = 14.sp,
                                        onTermClick = { activeGlossaryTerm = it }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Larangan (Merah)
            if (content.larangan.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CentralSopRedBg,
                    border = BorderStroke(1.2.dp, CentralSopRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("section_sop_larangan_${sopId.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = "Larangan Keras",
                                tint = CentralSopRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "LARANGAN KERAS",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFCA5A5)
                            )
                        }
                        content.larangan.forEach { rule ->
                            SopGlossaryText(
                                text = "✕ $rule",
                                fontSize = 11.sp,
                                color = Color(0xFFFEE2E2),
                                lineHeight = 15.sp,
                                onTermClick = { activeGlossaryTerm = it }
                            )
                        }
                    }
                }
            }

            // Kewajiban (Hijau)
            if (content.kewajiban.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CentralSopGreenBg,
                    border = BorderStroke(1.2.dp, CentralSopGreen),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("section_sop_kewajiban_${sopId.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = "Kewajiban Petugas",
                                tint = CentralSopGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "KEWAJIBAN PETUGAS",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF86EFAC)
                            )
                        }
                        content.kewajiban.forEach { duty ->
                            SopGlossaryText(
                                text = "✓ $duty",
                                fontSize = 11.sp,
                                color = Color(0xFFDCFCE7),
                                lineHeight = 15.sp,
                                onTermClick = { activeGlossaryTerm = it }
                            )
                        }
                    }
                }
            }

            // Kontak Rujukan (opsional — tidak dirender jika kosong)
            if (content.kontakRujukan.isNotEmpty()) {
                val kontakSnackbarState = remember { SnackbarHostState() }
                KontakRujukanSection(
                    kontak = content.kontakRujukan,
                    sopId = sopId,
                    onCall = { cleanedNumber ->
                        try {
                            val dialIntent = Intent(
                                Intent.ACTION_DIAL,
                                Uri.parse("tel:$cleanedNumber")
                            ).apply {
                                if (context !is Activity) {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            }
                            context.startActivity(dialIntent)
                        } catch (_: Exception) {
                            scope.launch {
                                kontakSnackbarState.showSnackbar("Tidak dapat membuka aplikasi telepon")
                            }
                        }
                    },
                    onCopy = { cleanedNumber ->
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Nomor Rujukan SOP", cleanedNumber))
                        scope.launch {
                            kontakSnackbarState.showSnackbar("Nomor disalin")
                        }
                    }
                )
                SnackbarHost(hostState = kontakSnackbarState)
            }

            HorizontalDivider(color = Color(0xFF334155))

            if (showAck) {
                Button(
                    onClick = {
                        SopAuditLogger.logAck(
                            context = context,
                            sopId = content.id.ifBlank { sopId },
                            versi = content.versi,
                            nip = officerNip.ifBlank { null },
                            officerName = officerName.ifBlank { null },
                            officerRole = officerRole.ifBlank { null },
                            scope = scope
                        )
                        onAck?.invoke()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF15803D),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_sop_ack_${sopId.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Saya Sudah Membaca & Memahami",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            } else {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CentralSopPurple,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_sop_close_${sopId.lowercase()}")
                ) {
                    Text("Tutup SOP", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            TextButton(
                onClick = { showGlossaryScreen = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_sop_open_glossary_${sopId.lowercase()}")
            ) {
                Text(
                    text = "Istilah bingung? Buka Glosarium",
                    color = CentralSopAmber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    activeGlossaryTerm?.let { term ->
        GlossaryBottomSheet(
            entry = term,
            onDismiss = { activeGlossaryTerm = null },
            onSelectRelated = { next -> activeGlossaryTerm = next }
        )
    }

    if (showGlossaryScreen) {
        Dialog(
            onDismissRequest = { showGlossaryScreen = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            GlossaryScreen(
                onBack = { showGlossaryScreen = false }
            )
        }
    }
}

/**
 * Menampilkan teks langkah/aturan SOP dengan tautan interaktif otomatis untuk
 * 5 istilah populer glosarium (ACK, SLA, Delegasi Mandat, Triase 4 Warna, GBV).
 */
@Composable
private fun SopGlossaryText(
    text: String,
    fontSize: TextUnit,
    color: Color,
    lineHeight: TextUnit,
    onTermClick: (GlossaryEntry) -> Unit
) {
    val annotated = remember(text, color) {
        val matches = mutableListOf<Triple<Int, Int, String>>()
        GlossaryProvider.popularInlineTerms.forEach { (keyword, termId) ->
            val regex = Regex("(?i)\\b${Regex.escape(keyword)}\\b")
            regex.findAll(text).forEach { m ->
                val start = m.range.first
                val end = m.range.last + 1
                val overlaps = matches.any { (ms, me, _) -> start < me && end > ms }
                if (!overlaps) {
                    matches.add(Triple(start, end, termId))
                }
            }
        }
        if (matches.isEmpty()) {
            null
        } else {
            matches.sortBy { it.first }
            buildAnnotatedString {
                var cursor = 0
                matches.forEach { (start, end, termId) ->
                    if (cursor < start) {
                        append(text.substring(cursor, start))
                    }
                    val entry = GlossaryProvider.get(termId)
                    val segment = text.substring(start, end)
                    if (entry != null) {
                        pushLink(
                            LinkAnnotation.Clickable(
                                tag = termId,
                                styles = TextLinkStyles(
                                    style = SpanStyle(
                                        color = CentralSopAmber,
                                        fontWeight = FontWeight.Bold,
                                        textDecoration = TextDecoration.Underline
                                    )
                                ),
                                linkInteractionListener = { onTermClick(entry) }
                            )
                        )
                        append(segment)
                        pop()
                    } else {
                        append(segment)
                    }
                    cursor = end
                }
                if (cursor < text.length) {
                    append(text.substring(cursor))
                }
            }
        }
    }

    if (annotated != null) {
        Text(
            text = annotated,
            fontSize = fontSize,
            color = color,
            lineHeight = lineHeight
        )
    } else {
        Text(
            text = text,
            fontSize = fontSize,
            color = color,
            lineHeight = lineHeight
        )
    }
}

private val KontakHudBg = Color(0xFF111C2E)
private val KontakHudOrange = Color(0xFFF97316)

/**
 * Membersihkan nomor telepon agar aman digunakan pada URI `tel:`.
 * Membuang spasi, tanda hubung, dan kurung; hanya menyisakan digit dan tanda '+' di depan.
 * Mengembalikan null bila kosong, "-", atau tidak mengandung format nomor telepon valid.
 */
internal fun sanitizePhoneNumber(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed == "-") return null
    val cleaned = trimmed
        .replace(" ", "")
        .replace("-", "")
        .replace("(", "")
        .replace(")", "")
    val phoneRegex = Regex("^\\+?\\d{3,15}$")
    return if (phoneRegex.matches(cleaned)) cleaned else null
}

/**
 * Section Tactical Dark HUD untuk daftar Kontak Rujukan SOP.
 * Mendukung tap untuk membuka dialer (`ACTION_DIAL`), long-press atau tombol "Salin" ke clipboard.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun KontakRujukanSection(
    kontak: List<Pair<String, String>>,
    onCall: (String) -> Unit,
    modifier: Modifier = Modifier,
    sopId: String = "",
    onCopy: ((String) -> Unit)? = null
) {
    if (kontak.isEmpty()) return

    val tagSuffix = if (sopId.isNotBlank()) "_${sopId.lowercase()}" else ""
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("section_sop_kontak$tagSuffix"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.ContactPhone,
                contentDescription = "Kontak Rujukan",
                tint = KontakHudOrange,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "KONTAK RUJUKAN",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = KontakHudOrange
            )
        }

        kontak.forEachIndexed { index, (namaInstansi, rawNomor) ->
            val cleanedNumber = sanitizePhoneNumber(rawNomor)
            val isCallable = cleanedNumber != null
            val displayNote = rawNomor.trim().takeIf { it.isNotEmpty() && it != "-" && !isCallable }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = KontakHudBg,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isCallable) KontakHudOrange.copy(alpha = 0.4f) else Color(0xFF334155)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (cleanedNumber != null) {
                            Modifier
                                .semantics(mergeDescendants = true) {
                                    contentDescription = "Telepon $namaInstansi di nomor $rawNomor"
                                }
                                .combinedClickable(
                                    onClick = { onCall(cleanedNumber) },
                                    onLongClick = { onCopy?.invoke(cleanedNumber) }
                                )
                        } else {
                            Modifier
                        }
                    )
                    .testTag("card_sop_kontak$tagSuffix" + "_$index")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Phone,
                        contentDescription = if (cleanedNumber != null) "Telepon $namaInstansi" else null,
                        tint = if (cleanedNumber != null) KontakHudOrange else Color(0xFF64748B),
                        modifier = Modifier.size(20.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = namaInstansi,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (cleanedNumber != null) {
                            Text(
                                text = "Ketuk untuk menelepon • Tahan untuk salin",
                                color = Color(0xFF94A3B8),
                                fontSize = 10.sp
                            )
                        } else if (displayNote != null) {
                            Text(
                                text = displayNote,
                                color = Color(0xFF94A3B8),
                                fontSize = 10.5.sp
                            )
                        }
                    }
                    if (cleanedNumber != null) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = rawNomor.trim(),
                                color = KontakHudOrange,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                textAlign = TextAlign.End
                            )
                            if (onCopy != null) {
                                TextButton(
                                    onClick = { onCopy(cleanedNumber) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_salin_kontak$tagSuffix" + "_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Salin nomor $namaInstansi",
                                        tint = CentralSopCyan,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Salin",
                                        color = CentralSopCyan,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Nomor belum tersedia",
                            color = Color(0xFF94A3B8),
                            fontStyle = FontStyle.Italic,
                            fontSize = 11.5.sp,
                            textAlign = TextAlign.End
                        )
                    }
                }
            }

            if (index < kontak.lastIndex) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = Color(0xFF243247)
                )
            }
        }
    }
}

