package com.example.ui.fielddoc

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.fielddoc.FieldDocManager
import com.example.data.fielddoc.FieldDocumentationEntity
import com.example.data.local.AppDatabase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val AttOrange = Color(0xFFEA580C)
private val AttTeal = Color(0xFF0F766E)
private val AttSlateDark = Color(0xFF0F172A)
private val AttSlateMuted = Color(0xFF64748B)
private val AttBorder = Color(0xFFCBD5E1)
private val AttBgSoft = Color(0xFFF8FAFC)
private val AttDanger = Color(0xFFDC2626)

/**
 * Section additive "LAMPIRAN DOKUMENTASI LAPANGAN" untuk disematkan di dalam
 * Form Laporan Harian Pusdalops tanpa mengubah komponen laporan yang sudah ada.
 */
@Composable
fun FieldDocDailyReportAttachmentSection(
    reportId: String,
    incidentId: String,
    officerNip: String,
    officerName: String,
    officerRole: String,
    modifier: Modifier = Modifier,
    fallbackReportId: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val manager = remember(context) {
        val dao = AppDatabase.getDatabase(context).fieldDocDao()
        FieldDocManager(
            dao = dao,
            firestore = com.example.data.local.SipagarFirestore.get(),
            storage = FirebaseStorage.getInstance(),
            appContext = context.applicationContext ?: context
        )
    }

    val cleanFallbackReportId = fallbackReportId?.trim()?.takeIf { it.isNotEmpty() && it != reportId }

    val primaryAttachedDocs by remember(manager, reportId) {
        manager.getDocsByReportFlow(reportId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val fallbackAttachedDocs by remember(manager, cleanFallbackReportId) {
        if (cleanFallbackReportId != null) manager.getDocsByReportFlow(cleanFallbackReportId)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val attachedDocs = remember(primaryAttachedDocs, fallbackAttachedDocs) {
        val merged = LinkedHashMap<String, FieldDocumentationEntity>()
        (primaryAttachedDocs + fallbackAttachedDocs).forEach { merged.putIfAbsent(it.docId, it) }
        merged.values.sortedByDescending { it.timestamp }
    }

    val allDocs by remember(manager) {
        manager.getAllDocsFlow()
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val attachedIds = remember(attachedDocs) { attachedDocs.map { it.docId }.toSet() }
    val availableUnlinked = remember(allDocs, attachedIds, incidentId) {
        val cleanIncident = incidentId.trim()
        allDocs
            .filter { it.docId !in attachedIds }
            .sortedWith(
                compareBy<FieldDocumentationEntity> { doc ->
                    when {
                        cleanIncident.isNotEmpty() && doc.incidentId.equals(cleanIncident, ignoreCase = true) -> 0
                        doc.incidentId.equals("INCIDENT_AKTIF", ignoreCase = true) -> 1
                        else -> 2
                    }
                }.thenByDescending { it.timestamp }
            )
    }

    var showPickerDialog by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("field_doc_daily_report_section"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, AttOrange.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = AttOrange,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "LAMPIRAN DOKUMENTASI LAPANGAN",
                            color = AttSlateDark,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.4.sp
                        )
                        Text(
                            text = "${attachedDocs.size} foto terlampir • Ikut tercetak sebagai halaman lampiran PDF",
                            color = AttSlateMuted,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            Button(
                onClick = { showPickerDialog = true },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AttOrange,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_tambah_dokumentasi_laporan")
            ) {
                Icon(
                    imageVector = Icons.Default.AddPhotoAlternate,
                    contentDescription = "Tambah Dokumentasi",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Tambah Dokumentasi (${availableUnlinked.size} tersedia)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (attachedDocs.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AttBgSoft,
                    border = BorderStroke(1.dp, AttBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada dokumentasi lapangan yang dilampirkan ke laporan ini.",
                        color = AttSlateMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    attachedDocs.forEach { doc ->
                        AttachedFieldDocRow(
                            doc = doc,
                            onUnlink = {
                                scope.launch {
                                    try {
                                        manager.unlinkFromDailyReport(doc.docId, reportId)
                                        if (cleanFallbackReportId != null) {
                                            manager.unlinkFromDailyReport(doc.docId, cleanFallbackReportId)
                                        }
                                        Toast.makeText(
                                            context,
                                            "Lampiran \"${doc.judul}\" dilepas dari laporan.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        Toast.makeText(
                                            context,
                                            "Gagal melepas lampiran: ${e.message}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showPickerDialog) {
        AlertDialog(
            onDismissRequest = { showPickerDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Pilih Dokumentasi Lapangan",
                    color = AttSlateDark,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                if (availableUnlinked.isEmpty()) {
                    Text(
                        text = "Belum ada dokumentasi lapangan tambahan yang tersedia di perangkat ini. Ambil foto melalui menu Dokumentasi Lapangan terlebih dahulu.",
                        color = AttSlateMuted,
                        fontSize = 12.sp
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items = availableUnlinked, key = { it.docId }) { doc ->
                            PickerFieldDocItem(
                                doc = doc,
                                onSelect = {
                                    showPickerDialog = false
                                    scope.launch {
                                        try {
                                            manager.linkToDailyReport(
                                                docId = doc.docId,
                                                reportId = reportId,
                                                linkedByNip = officerNip
                                            )
                                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                val ok = runCatching {
                                                    val syncMgr = com.example.data.fielddoc.FieldDocSyncManager(
                                                        dao = AppDatabase.getDatabase(context).fieldDocDao(),
                                                        firestore = com.example.data.local.SipagarFirestore.get(),
                                                        storage = FirebaseStorage.getInstance(),
                                                        context = context
                                                    )
                                                    syncMgr.syncLinksToFirestore()
                                                }.getOrDefault(false)
                                                if (!ok) {
                                                    com.example.data.fielddoc.FieldDocSyncWorker.enqueueWhenConnected(context)
                                                }
                                            }
                                            Toast.makeText(
                                                context,
                                                "\"${doc.judul}\" dilampirkan ke Laporan Harian.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            Toast.makeText(
                                                context,
                                                "Gagal melampirkan: ${e.message}",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showPickerDialog = false }) {
                    Text("Tutup", color = AttTeal, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun AttachedFieldDocRow(
    doc: FieldDocumentationEntity,
    onUnlink: () -> Unit
) {
    val imageModel = remember(doc.fotoPath, doc.fotoUri) {
        val f = File(doc.fotoPath)
        if (f.exists()) f else doc.fotoUri
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = AttBgSoft,
        border = BorderStroke(1.dp, AttBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("attached_field_doc_${doc.docId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFE2E8F0))
                    .border(1.dp, AttBorder, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (imageModel != null) {
                    AsyncImage(
                        model = imageModel,
                        contentDescription = "Lampiran ${doc.judul}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = AttSlateMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = AttOrange.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = doc.kegiatan,
                        color = AttOrange,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                Text(
                    text = doc.judul,
                    color = AttSlateDark,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatAttTimeWib(doc.timestamp),
                    color = AttSlateMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onUnlink,
                modifier = Modifier.testTag("unlink_field_doc_${doc.docId}")
            ) {
                Icon(
                    imageVector = Icons.Default.LinkOff,
                    contentDescription = "Lepas lampiran dokumentasi",
                    tint = AttDanger,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun PickerFieldDocItem(
    doc: FieldDocumentationEntity,
    onSelect: () -> Unit
) {
    val imageModel = remember(doc.fotoPath, doc.fotoUri) {
        val f = File(doc.fotoPath)
        if (f.exists()) f else doc.fotoUri
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = AttBgSoft,
        border = BorderStroke(1.dp, AttBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("picker_field_doc_${doc.docId}")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFE2E8F0)),
                    contentAlignment = Alignment.Center
                ) {
                    if (imageModel != null) {
                        AsyncImage(
                            model = imageModel,
                            contentDescription = doc.judul,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = AttSlateMuted)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = doc.kegiatan,
                        color = AttOrange,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = doc.judul,
                        color = AttSlateDark,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatAttTimeWib(doc.timestamp)} • ${doc.petugasName}",
                        color = AttSlateMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            HorizontalDivider(color = AttBorder.copy(alpha = 0.4f))
        }
    }
}

private fun formatAttTimeWib(epochMs: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).apply {
        timeZone = TimeZone.getTimeZone("Asia/Jakarta")
    }
    return sdf.format(Date(epochMs))
}
