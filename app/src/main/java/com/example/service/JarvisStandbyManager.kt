package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.data.api.EkstrakLaporanWaResult
import com.example.data.api.SupabaseAiClient
import com.example.data.api.WaExtractedIncidentReport
import com.example.data.local.AiReportDraftEntity
import com.example.data.local.AppDatabase
import com.example.data.local.LaporanHarianEntity
import com.example.data.local.OfficerAuthManager
import com.example.data.local.SipagarFirestore
import com.example.model.MukomukoDistricts
import com.example.security.AiRedactor
import com.example.training.SandboxTrainingManager
import com.example.util.CleanSlateVersionStamp
import com.example.util.setMergeWithVersion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Payload siap-pakai untuk mengisi Form Laporan Harian Pusdalops (format Perka BNPB)
 * dari satu item draf Jarvis Standby (`ai_report_drafts`).
 */
data class JarvisDailyReportPrefill(
    val draftId: Long,
    val draftTitle: String,
    val jenisBencana: String,
    val tanggalKejadian: String,
    val waktuKejadian: String,
    val selectedKecamatans: List<String>,
    val lokasi: String,
    val cakupanDampak: String,
    val korbanMeninggal: Int,
    val korbanLuka: Int,
    val kerusakan: String,
    val penyebab: String,
    val upayaDilakukan: String,
    val kondisiMutakhir: String,
    val sumberInformasi: String,
    val catatanTindakLanjutTrc: String,
    val warnings: List<String> = emptyList(),
    val uncertainFields: List<String> = emptyList()
)

/**
 * Orkestrator additive untuk Jarvis Standby:
 * 1. Mengelola status izin NotificationListenerService.
 * 2. Menangani ekstraksi Share Intent (`ACTION_SEND text/plain`) & penyimpanan `DRAFT_AI` di Room.
 * 3. Mengirim notifikasi lokal fallback (media-only, pesan terpotong, dan notifikasi draf siap tinjau).
 * 4. Memetakan hasil ekstraksi Perka BNPB ke [JarvisDailyReportPrefill] (opsional koreksi singkatan).
 * 5. Menandai `PENDING_RELAY` saat Simpan dan merelay payload operasional ke Firestore memakai `WithVersion` (`appVersionCode >= 37`).
 */
object JarvisStandbyManager {

    private const val TAG = "JarvisStandby"
    const val CHANNEL_ID = "sipagar_jarvis_wa_draft_channel"
    const val CHANNEL_NAME = "Jarvis Standby (Draf Laporan WA)"
    const val EXTRA_OPEN_JARVIS_PREVIEW = "EXTRA_OPEN_JARVIS_PREVIEW"
    const val EXTRA_OPEN_JARVIS_NLS_SETTINGS = "EXTRA_OPEN_JARVIS_NLS_SETTINGS"

    private const val NOTIF_ID_DRAFT_READY = 89_101
    private const val NOTIF_ID_MEDIA_FALLBACK = 89_102
    private const val NOTIF_ID_TRUNCATED_FALLBACK = 89_103

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context.applicationContext)
        return context.packageName in enabledPackages
    }

    fun isNlsServiceComponentActive(context: Context): Boolean {
        if (!isNotificationListenerEnabled(context)) return false
        val flat = runCatching {
            android.provider.Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            )
        }.getOrNull().orEmpty()
        val cn = ComponentName(context, WhatsappReportNotificationListener::class.java)
        return flat.contains(cn.flattenToString()) || flat.contains(cn.flattenToShortString()) ||
            isNotificationListenerEnabled(context)
    }

    fun isSandboxOrDemoActive(context: Context): Boolean {
        return SandboxTrainingManager.isSandboxModeActive() ||
            OfficerAuthManager.isDemoSessionActive(context.applicationContext)
    }

    fun initNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifikasi lokal untuk draf Laporan Harian hasil tangkapan WA grup resmi serta peringatan pesan media/terpotong."
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun notifyMediaOnlyFallback(context: Context, groupName: String) {
        postLocalNotification(
            context = context,
            notificationId = NOTIF_ID_MEDIA_FALLBACK,
            title = "Pesan Media WA Diabaikan ($groupName)",
            body = "Pesan hanya berisi media (Foto/Video/Stiker/Dokumen). Gunakan Share teks WA atau isi Form Harian manual.",
            openPreview = true
        )
    }

    fun notifyTruncatedFallback(context: Context, groupName: String, fallbackMessage: String) {
        postLocalNotification(
            context = context,
            notificationId = NOTIF_ID_TRUNCATED_FALLBACK,
            title = "Pesan WA Terpotong ($groupName)",
            body = fallbackMessage,
            openPreview = true
        )
    }

    fun notifyDraftsReadyForReview(context: Context, groupName: String, draftTitles: List<String>) {
        val count = draftTitles.size.coerceAtLeast(1)
        val previewNames = draftTitles.joinToString(" & ").take(120)
        postLocalNotification(
            context = context,
            notificationId = NOTIF_ID_DRAFT_READY,
            title = "Jarvis Standby: $count Draf Laporan Siap Ditinjau",
            body = if (previewNames.isNotBlank()) {
                "$groupName -> $previewNames (tersimpan lokal sebagai DRAFT_AI)."
            } else {
                "Draf baru dari $groupName siap ditinjau sebelum disimpan."
            },
            openPreview = true
        )
    }

    private fun postLocalNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        openPreview: Boolean
    ) {
        val appCtx = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appCtx,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        initNotificationChannel(appCtx)

        val intent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("EXTRA_NAVIGATE_TAB", 1)
            putExtra(com.example.util.DisasterTriageNotificationManager.EXTRA_OPEN_RUANG_KERJA, true)
            if (openPreview) {
                putExtra(EXTRA_OPEN_JARVIS_PREVIEW, true)
            }
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(appCtx, notificationId, intent, piFlags)

        val notif = NotificationCompat.Builder(appCtx, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(appCtx).notify(notificationId, notif)
        }.onFailure { err ->
            Log.w(TAG, "Gagal memposting notifikasi lokal Jarvis: ${err.javaClass.simpleName}")
        }
    }

    /**
     * Memproses teks laporan mentah (baik dari Share Intent `ACTION_SEND` maupun NLS):
     * - Menolak bila Mode Demo/Sandbox aktif.
     * - Meredaksi PII via [AiRedactor.redactPii].
     * - Memanggil [SupabaseAiClient.ekstrakLaporanBencanaWa].
     * - Menyimpan setiap elemen `reports[]` sebagai `AiReportDraftEntity` terpisah berstatus `DRAFT_AI` di Room.
     */
    suspend fun processTextToAiDrafts(
        context: Context,
        rawText: String,
        groupName: String,
        source: String
    ): Result<List<AiReportDraftEntity>> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        if (isSandboxOrDemoActive(appCtx)) {
            return@withContext Result.failure(
                IllegalStateException("Jarvis Standby nonaktif saat Mode Demo / Sandbox Latihan.")
            )
        }
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Teks laporan WA kosong."))
        }

        val redactedText = AiRedactor.redactPii(trimmed)
        val rawHash = AiRedactor.sha256Hex(trimmed)

        val aiResult = SupabaseAiClient.ekstrakLaporanBencanaWa(redactedText)
            .getOrElse { err -> return@withContext Result.failure(err) }

        val savedDrafts = saveAiExtractionResultAsDrafts(
            context = appCtx,
            extraction = aiResult,
            rawTextHash = rawHash,
            redactedRawText = redactedText,
            groupName = groupName,
            source = source
        )
        Result.success(savedDrafts)
    }

    suspend fun saveAiExtractionResultAsDrafts(
        context: Context,
        extraction: EkstrakLaporanWaResult,
        rawTextHash: String,
        redactedRawText: String,
        groupName: String,
        source: String
    ): List<AiReportDraftEntity> = withContext(Dispatchers.IO) {
        val dao = AppDatabase.getInstance(context.applicationContext).aiReportDraftDao()
        val now = System.currentTimeMillis()
        val batchId = "JARVIS_${now}_${UUID.randomUUID().toString().take(6)}"

        val entities = extraction.reports.mapIndexed { idx, report ->
            val singleJson = SupabaseAiClient.buildSingleDraftEnvelopeJson(extraction, idx)
            AiReportDraftEntity(
                batchId = batchId,
                draftTitle = report.draftTitle,
                incidentType = report.incidentType,
                groupName = groupName.trim().ifBlank { "WA Grup Resmi" },
                rawTextHash = rawTextHash,
                redactedRawText = redactedRawText,
                parsedJson = singleJson,
                status = AiReportDraftEntity.STATUS_DRAFT_AI,
                source = source,
                linkedLaporanId = null,
                createdAt = now + idx,
                updatedAt = now + idx
            )
        }
        val insertedIds = dao.insertDrafts(entities)
        entities.mapIndexed { i, entity ->
            entity.copy(id = insertedIds.getOrElse(i) { 0L })
        }
    }

    /**
     * Memetakan satu draf hasil ekstraksi AI menjadi [JarvisDailyReportPrefill]
     * untuk diisikan ke `FormLaporanHarianScreen` (format resmi Perka BNPB).
     */
    fun mapDraftToDailyFormPrefill(
        draft: AiReportDraftEntity,
        envelope: EkstrakLaporanWaResult,
        applyCorrections: Boolean
    ): JarvisDailyReportPrefill {
        val item: WaExtractedIncidentReport = envelope.reports.firstOrNull()
            ?: WaExtractedIncidentReport(
                incidentType = draft.incidentType.ifBlank { "Lainnya" },
                draftTitle = draft.draftTitle
            )

        fun maybeCorrect(text: String): String {
            if (!applyCorrections || text.isBlank() || envelope.corrections.isEmpty()) return text
            var updated = text
            envelope.corrections.forEach { corr ->
                if (corr.from.isNotBlank() && corr.to.isNotBlank()) {
                    val regex = Regex("""\b${Regex.escape(corr.from)}\b""", RegexOption.IGNORE_CASE)
                    updated = regex.replace(updated, corr.to)
                }
            }
            return updated
        }

        val mappedType = mapIncidentTypeToFormOption(item.incidentType)
        val (dateLabel, timeLabel) = parseIsoDateTimeToForm(envelope.reportDateTime)

        val rawDistrictHints = buildList {
            addAll(item.districts)
            item.locations.forEach { loc ->
                if (loc.district.isNotBlank()) add(loc.district)
                if (loc.village.isNotBlank()) add(loc.village)
            }
        }.joinToString(", ")

        val matchedKecamatans = MukomukoDistricts.extractMatchingDistricts(rawDistrictHints)
            .map { it.name }
            .distinct()

        val lokasiFormatted = buildString {
            if (item.locations.isNotEmpty()) {
                append(
                    item.locations.joinToString("; ") { loc ->
                        val parts = listOfNotNull(
                            loc.village.takeIf { it.isNotBlank() }?.let { "Desa/Kel. $it" },
                            loc.district.takeIf { it.isNotBlank() }?.let { "Kec. $it" }
                        )
                        parts.joinToString(", ").ifBlank { loc.impact }
                    }
                )
            } else if (item.districts.isNotEmpty()) {
                append("Kec. ${item.districts.joinToString(", ")}, Kab. Mukomuko")
            } else {
                append("Kabupaten Mukomuko")
            }
        }.let(::maybeCorrect)

        val impactDetails = buildString {
            if (item.impactSummary.isNotBlank()) {
                append(item.impactSummary)
            }
            val locImpacts = item.locations.mapNotNull { loc ->
                if (loc.impact.isNotBlank()) {
                    val prefix = listOf(loc.village, loc.district).filter { it.isNotBlank() }.joinToString(", ")
                    if (prefix.isNotBlank()) "• $prefix: ${loc.impact}" else "• ${loc.impact}"
                } else null
            }
            if (locImpacts.isNotEmpty()) {
                if (isNotEmpty()) append("\n")
                append(locImpacts.joinToString("\n"))
            }
            if (item.chronology.isNotBlank()) {
                if (isNotEmpty()) append("\n\nKronologi: ") else append("Kronologi: ")
                append(item.chronology)
            }
        }.ifBlank { draft.redactedRawText.take(400) }.let(::maybeCorrect)

        val upayaText = buildString {
            val allSteps = (item.efforts + item.bpbdActivities).distinct()
            if (allSteps.isNotEmpty()) {
                append(allSteps.joinToString("; "))
            }
            if (item.assignedTeams.isNotEmpty()) {
                if (isNotEmpty()) append("\n")
                append("Tim Ditugaskan: ${item.assignedTeams.joinToString(", ")}")
            }
            if (item.urgentNeeds.isNotBlank()) {
                if (isNotEmpty()) append("\n")
                append("Kebutuhan Mendesak: ${item.urgentNeeds}")
            }
        }.ifBlank {
            "Pusdalops-PB BPBD Kab. Mukomuko menerima dan memverifikasi laporan kejadian dari grup resmi WA."
        }.let(::maybeCorrect)

        val kondisiText = item.currentCondition
            .ifBlank { envelope.normalizedSummary }
            .ifBlank { "Dalam pemantauan dan tindak lanjut Pusdalops-PB BPBD Mukomuko." }
            .let(::maybeCorrect)

        val sourcesText = item.sources
            .joinToString(", ")
            .ifBlank { "Grup WA Resmi (${draft.groupName})" }
            .let(::maybeCorrect)

        val kerusakanText = item.impactSummary.ifBlank { "-" }.let(::maybeCorrect)

        val catatanTrc = buildString {
            append("Draf Jarvis Standby (${draft.source}, Batch ${draft.batchId.take(16)}).")
            if (item.urgentNeeds.isNotBlank()) {
                append(" Kebutuhan mendesak: ${item.urgentNeeds}.")
            }
        }.let(::maybeCorrect)

        return JarvisDailyReportPrefill(
            draftId = draft.id,
            draftTitle = draft.draftTitle.ifBlank { item.draftTitle },
            jenisBencana = mappedType,
            tanggalKejadian = dateLabel,
            waktuKejadian = timeLabel,
            selectedKecamatans = matchedKecamatans,
            lokasi = lokasiFormatted,
            cakupanDampak = impactDetails,
            korbanMeninggal = item.casualties.dead ?: 0,
            korbanLuka = (item.casualties.injured ?: 0) + (item.casualties.missing ?: 0),
            kerusakan = kerusakanText,
            penyebab = item.chronology.take(240).ifBlank { "-" }.let(::maybeCorrect),
            upayaDilakukan = upayaText,
            kondisiMutakhir = kondisiText,
            sumberInformasi = sourcesText,
            catatanTindakLanjutTrc = catatanTrc,
            warnings = envelope.warnings,
            uncertainFields = envelope.uncertainFields
        )
    }

    private fun mapIncidentTypeToFormOption(rawType: String): String {
        val lower = rawType.trim().lowercase(Locale.ROOT)
        return when {
            lower.contains("banjir") -> "Banjir Luapan Sungai"
            lower.contains("gempa") -> "Gempa Bumi Tektonik"
            lower.contains("longsor") -> "Tanah Longsor"
            lower.contains("karhutla") || lower.contains("kebakaran") -> "Kebakaran Hutan & Lahan"
            lower.contains("gelombang") || lower.contains("rob") || lower.contains("perahu") || lower.contains("kapal") ->
                "Gelombang Pasang / Rob"
            lower.contains("angin") || lower.contains("puting") || lower.contains("badai") || lower.contains("cuaca") ->
                "Cuaca Ekstrem / Badai"
            rawType.isNotBlank() -> rawType.trim()
            else -> "Banjir Luapan Sungai"
        }
    }

    private fun parseIsoDateTimeToForm(iso: String?): Pair<String, String> {
        val idLocale = Locale("id", "ID")
        val now = Date()
        val defaultDate = SimpleDateFormat("dd MMMM yyyy", idLocale).format(now)
        val defaultTime = SimpleDateFormat("HH:mm 'WIB'", Locale.getDefault()).format(now)
        if (iso.isNullOrBlank()) return defaultDate to defaultTime

        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mmXXX",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).parse(iso.trim())
            }.getOrNull()
            if (parsed != null) {
                val dateStr = SimpleDateFormat("dd MMMM yyyy", idLocale).format(parsed)
                val timeStr = SimpleDateFormat("HH:mm 'WIB'", Locale.getDefault()).format(parsed)
                return dateStr to timeStr
            }
        }
        return defaultDate to defaultTime
    }

    /**
     * Saat petugas menekan Simpan di Form Laporan Harian setelah menerapkan draf Jarvis:
     * 1. Menandai `ai_report_drafts.status = PENDING_RELAY` dan menautkan `linkedLaporanId`.
     * 2. Membangun payload operasional dengan `CleanSlateVersionStamp` (`appVersionCode >= 37`).
     * 3. Melakukan sinkronisasi ke Firestore melalui jalur normal memakai `setMergeWithVersion`
     *    (melewati sync jika Mode Demo/Sandbox aktif).
     */
    suspend fun markPendingRelayAndSyncWithVersion(
        context: Context,
        database: AppDatabase,
        draftId: Long,
        laporan: LaporanHarianEntity,
        selectedDistrictsSummary: String,
        tteAutoSubmitSucceeded: Boolean
    ): String = withContext(Dispatchers.IO) {
        val dao = database.aiReportDraftDao()
        val now = System.currentTimeMillis()
        dao.updateStatusAndLinkedLaporan(
            id = draftId,
            status = AiReportDraftEntity.STATUS_PENDING_RELAY,
            linkedLaporanId = laporan.id,
            updatedAt = now
        )

        if (isSandboxOrDemoActive(context)) {
            return@withContext AiReportDraftEntity.STATUS_PENDING_RELAY
        }

        val payload = buildOperationalDailyReportFirestorePayload(
            draftId = draftId,
            laporan = laporan,
            selectedDistrictsSummary = selectedDistrictsSummary,
            syncedAtMs = now
        )

        val remoteWriteSucceeded = try {
            val db = SipagarFirestore.get()
            val docId = "LAP_HARIAN_${laporan.id}_${laporan.stationId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")}"
            withTimeoutOrNull(6_000L) {
                db.collection("laporan_harian")
                    .document(docId)
                    .setMergeWithVersion(payload)
                    .await()
                true
            } ?: false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Relay laporan_harian tertunda (${e.javaClass.simpleName}); status tetap PENDING_RELAY.")
            false
        }

        val finalStatus = if (remoteWriteSucceeded || tteAutoSubmitSucceeded) {
            AiReportDraftEntity.STATUS_SYNCED
        } else {
            AiReportDraftEntity.STATUS_PENDING_RELAY
        }
        dao.updateStatusAndLinkedLaporan(
            id = draftId,
            status = finalStatus,
            linkedLaporanId = laporan.id,
            updatedAt = System.currentTimeMillis()
        )
        finalStatus
    }

    fun buildOperationalDailyReportFirestorePayload(
        draftId: Long,
        laporan: LaporanHarianEntity,
        selectedDistrictsSummary: String,
        syncedAtMs: Long = System.currentTimeMillis()
    ): Map<String, Any?> {
        val basePayload = mapOf<String, Any?>(
            "laporanId" to laporan.id,
            "aiDraftId" to draftId,
            "tanggalLaporan" to laporan.tanggalLaporan,
            "jenisBencana" to laporan.jenisBencana,
            "tanggalKejadian" to laporan.tanggalKejadian,
            "waktuKejadian" to laporan.waktuKejadian,
            "lokasi" to laporan.lokasi,
            "kecamatan" to selectedDistrictsSummary,
            "koordinat" to laporan.koordinat,
            "cakupanDampak" to laporan.cakupanDampak,
            "korbanLuka" to laporan.korbanLuka,
            "korbanMeninggal" to laporan.korbanMeninggal,
            "kerusakan" to laporan.kerusakan,
            "upayaDilakukan" to laporan.upayaDilakukan,
            "kondisiMutakhir" to laporan.kondisiMutakhir,
            "sumberInformasi" to laporan.sumberInformasi,
            "operatorName" to laporan.operatorName,
            "stationId" to laporan.stationId,
            "updatedAt" to syncedAtMs
        )
        // Wajib sertakan appVersionCode >= 37 & appVersionName lewat CleanSlateVersionStamp
        return CleanSlateVersionStamp.withVersionMetadata(basePayload).also {
            if ((it[CleanSlateVersionStamp.FIELD_APP_VERSION_CODE] as? Int ?: 0) < CleanSlateVersionStamp.MIN_OPERATIONAL_VERSION_CODE) {
                it[CleanSlateVersionStamp.FIELD_APP_VERSION_CODE] = BuildConfig.VERSION_CODE
            }
        }
    }
}
