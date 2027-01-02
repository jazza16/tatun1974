package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.api.EkstrakLaporanWaResult
import com.example.data.api.SupabaseAiClient
import com.example.data.local.AiReportDraftEntity
import com.example.data.local.AppDatabase
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.WaCapturePolicyRepository
import com.example.service.JarvisDailyReportPrefill
import com.example.service.JarvisStandbyManager
import com.example.training.SandboxTrainingManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Layar Preview Jarvis Standby:
 * - Menampilkan daftar draf terpisah (mis. "Laporan Banjir (Agregat)" dan "Laporan Perahu Karam").
 * - Kiri (atau atas pada layar sempit): teks mentah WA yang sudah teredaksi PII.
 * - Kanan (atau bawah pada layar sempit): field hasil ekstraksi Perka BNPB + daftar koreksi (toggle)
 *   + warnings + uncertainFields yang disorot.
 * - Tombol aksi: [Terapkan ke Laporan Harian] [Edit] [Batal].
 * - Mendukung Share Intent fallback (`ACTION_SEND text/plain`) maupun tempel teks WA manual.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun JarvisDraftPreviewScreen(
    database: AppDatabase,
    pendingSharedText: String? = null,
    onSharedTextConsumed: () -> Unit = {},
    onOpenNlsPermissionScreen: () -> Unit,
    onApplyDraftToDailyForm: (JarvisDailyReportPrefill) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val adaptiveInsets = rememberAdaptiveSystemBarInsets()
    val dao = remember(database) { database.aiReportDraftDao() }
    val policyRepo = remember(context) { WaCapturePolicyRepository(context) }
    val policy = remember(context) { policyRepo.getCachedPolicy() }

    val isSandboxOrDemo = remember(context) {
        SandboxTrainingManager.isSandboxModeActive() || OfficerAuthManager.isDemoSessionActive(context)
    }

    val drafts by dao.observeAllActiveDrafts().collectAsStateWithLifecycle(initialValue = emptyList())
    var selectedDraftIndex by remember { mutableIntStateOf(0) }
    var applyCorrections by remember { mutableStateOf(true) }
    var isExtractingSharedText by remember { mutableStateOf(false) }
    var extractionError by remember { mutableStateOf<String?>(null) }

    var showManualSharePasteDialog by remember { mutableStateOf(false) }
    var manualPasteInput by remember { mutableStateOf("") }
    var editingDraftPair by remember { mutableStateOf<Pair<AiReportDraftEntity, EkstrakLaporanWaResult>?>(null) }

    BackHandler(onBack = onClose)

    // Proses otomatis teks Share Intent (ACTION_SEND text/plain) ke DRAFT_AI Room
    LaunchedEffect(pendingSharedText) {
        val raw = pendingSharedText?.trim().orEmpty()
        if (raw.isBlank()) return@LaunchedEffect
        if (isSandboxOrDemo) {
            Toast.makeText(
                context,
                "Mode Demo/Sandbox aktif: ekstraksi Share WA ke Jarvis dinonaktifkan.",
                Toast.LENGTH_SHORT
            ).show()
            onSharedTextConsumed()
            return@LaunchedEffect
        }
        isExtractingSharedText = true
        extractionError = null
        val res = JarvisStandbyManager.processTextToAiDrafts(
            context = context,
            rawText = raw,
            groupName = "Share WA -> SIPAGAR KITA",
            source = AiReportDraftEntity.SOURCE_WA_SHARE
        )
        isExtractingSharedText = false
        onSharedTextConsumed()
        res.onSuccess { created ->
            selectedDraftIndex = 0
            Toast.makeText(
                context,
                "${created.size} draf laporan WA berhasil diekstrak (${created.joinToString(", ") { it.draftTitle }}).",
                Toast.LENGTH_LONG
            ).show()
        }.onFailure { err ->
            extractionError = err.message ?: "Gagal mengekstrak teks WA via ai-proxy."
        }
    }

    LaunchedEffect(drafts.size) {
        if (selectedDraftIndex >= drafts.size && drafts.isNotEmpty()) {
            selectedDraftIndex = 0
        }
    }

    val currentDraft = drafts.getOrNull(selectedDraftIndex)
    val currentParsed = remember(currentDraft?.id, currentDraft?.parsedJson) {
        currentDraft?.let { SupabaseAiClient.parseStoredDraftEnvelope(it.parsedJson) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = modifier
            .fillMaxSize()
            .testTag("jarvis_draft_preview_screen"),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(top = adaptiveInsets.topBarInset),
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.jarvis_preview_screen_title),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val draftAiCount = drafts.count { it.status == AiReportDraftEntity.STATUS_DRAFT_AI }
                        Text(
                            text = "$draftAiCount draf menunggu tinjauan • Total ${drafts.size} rekaman",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("btn_close_jarvis_preview")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Tutup Preview Jarvis"
                        )
                    }
                },
                actions = {
                    if (policy.fallbackToShareIntent && !isSandboxOrDemo) {
                        IconButton(
                            onClick = { showManualSharePasteDialog = true },
                            modifier = Modifier.testTag("btn_jarvis_paste_wa_text")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentPaste,
                                contentDescription = "Tempel Teks Laporan WA (Fallback)"
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenNlsPermissionScreen,
                        modifier = Modifier.testTag("btn_jarvis_open_nls_settings")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Buka Layar Izin NLS & Kebijakan"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    titleContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        },
        bottomBar = {
            if (currentDraft != null && currentParsed != null && !isSandboxOrDemo) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = adaptiveInsets.effectiveBottomInset)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    dao.discardDraft(currentDraft.id)
                                }
                                Toast.makeText(
                                    context,
                                    "Draf '${currentDraft.draftTitle}' dibatalkan.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_jarvis_cancel_draft")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Batal", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { editingDraftPair = currentDraft to currentParsed },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_jarvis_edit_draft")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                val prefill = JarvisStandbyManager.mapDraftToDailyFormPrefill(
                                    draft = currentDraft,
                                    envelope = currentParsed,
                                    applyCorrections = applyCorrections
                                )
                                onApplyDraftToDailyForm(prefill)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF15803D),
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_jarvis_apply_draft")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Terapkan ke Laporan Harian",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (isSandboxOrDemo) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Mode Demo Sandbox",
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = "Mode Demo/Sandbox aktif: Jarvis Standby & pemrosesan WA dinonaktifkan agar data simulasi tidak bercampur dengan operasional.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (isExtractingSharedText) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Meredaksi PII lokal dan mengekstrak laporan WA via ai-proxy...",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (extractionError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = extractionError.orEmpty(),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (drafts.isEmpty() && !isExtractingSharedText) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Belum ada draf Jarvis",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Belum Ada Draf Laporan WA",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Saat notifikasi dari grup WhatsApp resmi BPBD masuk (atau pesan WA dibagikan via Share -> SIPAGAR KITA), AI akan memisahkan tiap jenis kejadian menjadi Draf Laporan Harian untuk ditinjau di sini.",
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onOpenNlsPermissionScreen,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Atur Izin NLS", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            if (policy.fallbackToShareIntent && !isSandboxOrDemo) {
                                Button(
                                    onClick = { showManualSharePasteDialog = true },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Tempel Teks WA", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else if (currentDraft != null && currentParsed != null) {
                // Pemilih Draf Terpisah (mis. Laporan Banjir (Agregat) | Laporan Perahu Karam)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        drafts.forEachIndexed { idx, draft ->
                            val selected = idx == selectedDraftIndex
                            FilterChip(
                                selected = selected,
                                onClick = { selectedDraftIndex = idx },
                                label = {
                                    Text(
                                        text = "${draft.draftTitle.ifBlank { draft.incidentType }} • ${draft.status}",
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("chip_jarvis_draft_$idx")
                            )
                        }
                    }
                }

                HorizontalDivider()

                // Tampilan Belah Kiri (Teks Mentah Teredaksi) | Kanan (Field Ekstraksi + Koreksi + Warnings + UncertainFields)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                ) {
                    val isWidePane = maxWidth >= 680.dp
                    if (isWidePane) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(0.9f)
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                RedactedRawMessagePane(draft = currentDraft)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1.1f)
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                ExtractedFieldsPane(
                                    draft = currentDraft,
                                    parsed = currentParsed,
                                    applyCorrections = applyCorrections,
                                    onToggleCorrections = { applyCorrections = it }
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RedactedRawMessagePane(draft = currentDraft)
                            ExtractedFieldsPane(
                                draft = currentDraft,
                                parsed = currentParsed,
                                applyCorrections = applyCorrections,
                                onToggleCorrections = { applyCorrections = it }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showManualSharePasteDialog) {
        AlertDialog(
            onDismissRequest = { showManualSharePasteDialog = false },
            title = { Text("Ekstrak Teks WA (Fallback Share)", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Tempel salinan pesan lengkap dari grup WhatsApp resmi BPBD. PII (NIP, HP, email, koordinat) akan langsung diredaksi di perangkat sebelum dikirim ke ai-proxy.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = manualPasteInput,
                        onValueChange = { manualPasteInput = it },
                        label = { Text("Teks Pesan WhatsApp") },
                        minLines = 5,
                        maxLines = 9,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_jarvis_manual_wa_text")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val txt = manualPasteInput.trim()
                        if (txt.isBlank()) {
                            Toast.makeText(context, "Tempel teks laporan WA terlebih dahulu.", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        showManualSharePasteDialog = false
                        scope.launch {
                            isExtractingSharedText = true
                            extractionError = null
                            val res = JarvisStandbyManager.processTextToAiDrafts(
                                context = context,
                                rawText = txt,
                                groupName = "Impor Manual WA",
                                source = AiReportDraftEntity.SOURCE_WA_SHARE
                            )
                            isExtractingSharedText = false
                            res.onSuccess { created ->
                                manualPasteInput = ""
                                selectedDraftIndex = 0
                                Toast.makeText(
                                    context,
                                    "${created.size} draf disimpan sebagai DRAFT_AI.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }.onFailure { err ->
                                extractionError = err.message ?: "Ekstraksi gagal."
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Ekstrak ke Draf AI")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showManualSharePasteDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Batal")
                }
            }
        )
    }

    editingDraftPair?.let { (draftToEdit, parsedToEdit) ->
        JarvisDraftQuickEditDialog(
            draft = draftToEdit,
            parsed = parsedToEdit,
            onDismiss = { editingDraftPair = null },
            onSaveEdited = { newTitle, newType, newChronology, newImpact, newDead, newInjured, newMissing, newCondition ->
                scope.launch(Dispatchers.IO) {
                    val obj = runCatching { JSONObject(draftToEdit.parsedJson) }.getOrElse { JSONObject() }
                    val repObj = obj.optJSONObject("report") ?: JSONObject()
                    repObj.put("draftTitle", newTitle)
                    repObj.put("incidentType", newType)
                    repObj.put("chronology", newChronology)
                    repObj.put("impactSummary", newImpact)
                    repObj.put("currentCondition", newCondition)
                    repObj.put("casualties", JSONObject().apply {
                        put("dead", newDead ?: JSONObject.NULL)
                        put("injured", newInjured ?: JSONObject.NULL)
                        put("missing", newMissing ?: JSONObject.NULL)
                    })
                    obj.put("draftTitle", newTitle)
                    obj.put("report", repObj)
                    dao.updateParsedJson(
                        id = draftToEdit.id,
                        draftTitle = newTitle,
                        parsedJson = obj.toString(),
                        updatedAt = System.currentTimeMillis()
                    )
                    withContext(Dispatchers.Main) {
                        editingDraftPair = null
                        Toast.makeText(context, "Draf lokal diperbarui.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
}

@Composable
private fun RedactedRawMessagePane(draft: AiReportDraftEntity) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pane_jarvis_redacted_raw")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "TEKS MENTAH WA (TEREDAKSI PII)",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Sumber: ${draft.source} • Grup: ${draft.groupName} • Status: ${draft.status}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = draft.redactedRawText.ifBlank { "(Teks kosong)" },
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExtractedFieldsPane(
    draft: AiReportDraftEntity,
    parsed: EkstrakLaporanWaResult,
    applyCorrections: Boolean,
    onToggleCorrections: (Boolean) -> Unit
) {
    val item = parsed.reports.firstOrNull()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pane_jarvis_extracted_fields"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Sorotan Warnings & UncertainFields
        if (parsed.warnings.isNotEmpty() || parsed.uncertainFields.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFFFF7ED)
                ),
                border = BorderStroke(1.5.dp, Color(0xFFF97316)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_jarvis_warnings_uncertain")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Peringatan Verifikasi Petugas",
                            tint = Color(0xFFEA580C),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "PERINGATAN & FIELD PERLU VERIFIKASI",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF9A3412)
                        )
                    }
                    parsed.warnings.forEach { warn ->
                        Text(
                            text = "• $warn",
                            fontSize = 12.sp,
                            color = Color(0xFF7C2D12),
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (parsed.uncertainFields.isNotEmpty()) {
                        Text(
                            text = "Field ambigu / belum pasti:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB91C1C)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            parsed.uncertainFields.forEach { field ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFFEE2E2),
                                    border = BorderStroke(1.dp, Color(0xFFDC2626))
                                ) {
                                    Text(
                                        text = field,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF991B1B),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Toggle Daftar Koreksi Singkatan / Typo
        if (parsed.corrections.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Koreksi Typo & Singkatan (${parsed.corrections.size})",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (applyCorrections) "Diterapkan saat mengisi Form Harian" else "Nonaktif (pakai teks apa adanya)",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = applyCorrections,
                            onCheckedChange = onToggleCorrections,
                            modifier = Modifier.testTag("switch_jarvis_toggle_corrections")
                        )
                    }
                    if (applyCorrections) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            parsed.corrections.forEach { corr ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = "${corr.from} → ${corr.to}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Field Hasil Ekstraksi Perka BNPB
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "HASIL EKSTRAKSI PERKA BNPB",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (item != null) {
                    ExtractedFieldRow("Judul Draf", draft.draftTitle.ifBlank { item.draftTitle })
                    ExtractedFieldRow("Jenis Kejadian", item.incidentType)
                    ExtractedFieldRow("Waktu Laporan", parsed.reportDateTime ?: "(Tidak disebut -> pakai waktu simpan)")
                    ExtractedFieldRow("Kecamatan", item.districts.joinToString(", ").ifBlank { "-" })
                    if (item.locations.isNotEmpty()) {
                        ExtractedFieldRow(
                            "Lokasi & Dampak",
                            item.locations.joinToString("\n") { loc ->
                                "• Desa ${loc.village.ifBlank { "-" }}, Kec. ${loc.district.ifBlank { "-" }}: ${loc.impact}"
                            }
                        )
                    }
                    ExtractedFieldRow(
                        "Korban (MD/Luka/Hilang)",
                        "Meninggal: ${item.casualties.dead?.toString() ?: "null"} | " +
                            "Luka: ${item.casualties.injured?.toString() ?: "null"} | " +
                            "Hilang: ${item.casualties.missing?.toString() ?: "null"}"
                    )
                    ExtractedFieldRow("Ringkasan Dampak", item.impactSummary.ifBlank { "-" })
                    ExtractedFieldRow("Kronologi", item.chronology.ifBlank { "-" })
                    ExtractedFieldRow("Kebutuhan Mendesak", item.urgentNeeds.ifBlank { "-" })
                    ExtractedFieldRow("Upaya Penanganan", item.efforts.joinToString("; ").ifBlank { "-" })
                    ExtractedFieldRow("Aktivitas BPBD", item.bpbdActivities.joinToString("; ").ifBlank { "-" })
                    ExtractedFieldRow("Tim Ditugaskan", item.assignedTeams.joinToString(", ").ifBlank { "-" })
                    ExtractedFieldRow("Kondisi Mutakhir", item.currentCondition.ifBlank { "-" })
                    ExtractedFieldRow("Sumber Informasi", item.sources.joinToString(", ").ifBlank { "-" })
                }
            }
        }
    }
}

@Composable
private fun ExtractedFieldRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    }
}

@Composable
private fun JarvisDraftQuickEditDialog(
    draft: AiReportDraftEntity,
    parsed: EkstrakLaporanWaResult,
    onDismiss: () -> Unit,
    onSaveEdited: (
        title: String,
        incidentType: String,
        chronology: String,
        impactSummary: String,
        dead: Int?,
        injured: Int?,
        missing: Int?,
        currentCondition: String
    ) -> Unit
) {
    val item = parsed.reports.firstOrNull()
    var title by remember { mutableStateOf(draft.draftTitle.ifBlank { item?.draftTitle.orEmpty() }) }
    var incidentType by remember { mutableStateOf(item?.incidentType.orEmpty()) }
    var chronology by remember { mutableStateOf(item?.chronology.orEmpty()) }
    var impact by remember { mutableStateOf(item?.impactSummary.orEmpty()) }
    var condition by remember { mutableStateOf(item?.currentCondition.orEmpty()) }
    var deadText by remember { mutableStateOf(item?.casualties?.dead?.toString().orEmpty()) }
    var injuredText by remember { mutableStateOf(item?.casualties?.injured?.toString().orEmpty()) }
    var missingText by remember { mutableStateOf(item?.casualties?.missing?.toString().orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Draf Sebelum Diterapkan", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Draf") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = incidentType,
                    onValueChange = { incidentType = it },
                    label = { Text("Jenis Kejadian") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = deadText,
                        onValueChange = { deadText = it.filter(Char::isDigit) },
                        label = { Text("MD") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = injuredText,
                        onValueChange = { injuredText = it.filter(Char::isDigit) },
                        label = { Text("Luka") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = missingText,
                        onValueChange = { missingText = it.filter(Char::isDigit) },
                        label = { Text("Hilang") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = impact,
                    onValueChange = { impact = it },
                    label = { Text("Ringkasan Dampak") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = chronology,
                    onValueChange = { chronology = it },
                    label = { Text("Kronologi") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = condition,
                    onValueChange = { condition = it },
                    label = { Text("Kondisi Mutakhir") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveEdited(
                        title.trim().ifBlank { draft.draftTitle },
                        incidentType.trim().ifBlank { "Kejadian Bencana" },
                        chronology.trim(),
                        impact.trim(),
                        deadText.toIntOrNull(),
                        injuredText.toIntOrNull(),
                        missingText.toIntOrNull(),
                        condition.trim()
                    )
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Simpan Draf")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}
