package com.example.data.fielddoc

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.provider.Settings
import android.text.TextPaint
import android.text.TextUtils
import android.util.Log
import com.example.data.api.SupabaseClient
import com.example.data.api.SupabaseStorageDiagnostics
import com.example.data.local.OfficerAuthManager
import com.example.training.SandboxTrainingManager
import com.example.util.ReportExporter
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Manajer logika bisnis modul Dokumentasi Lapangan Real-Time (offline-first).
 *
 * Bertanggung jawab atas:
 * - Validasi input dokumentasi lapangan
 * - Pemasangan watermark permanen (logo BPBD, header, GPS, petugas, timestamp WIB)
 * - Kompresi JPEG (85%) ke penyimpanan cache lokal
 * - Perhitungan hash integritas SHA-256 anti-pemalsuan
 * - Operasi relasi tautan ke Laporan Harian Pusdalops serta penghapusan lokal
 */
data class FieldDocDeleteResult(
    val localDeleted: Boolean,
    val cloudDeleted: Boolean,
    val cloudNote: String? = null
)

class FieldDocManager(
    private val dao: FieldDocDao,
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val appContext: Context
) {
    private val safeAppContext: Context = appContext.applicationContext ?: appContext

    /**
     * Membuat entitas dokumentasi lapangan baru secara offline-first:
     * watermark permanen -> simpan JPEG 85% di cache lokal -> hitung SHA-256 -> simpan ke Room
     * dengan status `PENDING_RELAY`.
     */
    suspend fun buatDokumentasi(
        incidentId: String,
        poskoId: String? = null,
        kegiatan: String,
        judul: String,
        deskripsi: String? = null,
        bitmap: Bitmap,
        latitude: Double?,
        longitude: Double?,
        akurasiGps: Float?,
        petugasNip: String,
        petugasName: String,
        petugasRole: String
    ): FieldDocumentationEntity = withContext(Dispatchers.IO) {
        val cleanJudul = judul.trim()
        require(cleanJudul.isNotEmpty()) {
            "Judul dokumentasi lapangan tidak boleh kosong."
        }

        val normalizedKegiatan = kegiatan.trim().uppercase(Locale.ROOT)
        require(normalizedKegiatan in VALID_KEGIATAN) {
            "Kategori kegiatan tidak valid: $kegiatan. Pilihan valid: ${VALID_KEGIATAN.joinToString()}"
        }

        val cleanIncidentId = incidentId.trim()
        require(cleanIncidentId.isNotEmpty()) {
            "ID insiden tidak boleh kosong."
        }

        val docId = UUID.randomUUID().toString()
        val timestamp = System.currentTimeMillis()
        val formattedTime = formatIndonesiaTimestamp(timestamp)
        val gpsLabel = formatGpsText(latitude, longitude, akurasiGps)
        val petugasLabel = "Petugas: ${petugasName.trim()} (${petugasNip.trim()})"
        val watermarkSummary = "$HEADER_TITLE | $gpsLabel | $petugasLabel | $formattedTime"

        val watermarked = applyPermanentWatermark(
            source = bitmap,
            gpsText = gpsLabel,
            petugasText = petugasLabel,
            timestampText = formattedTime
        )

        val docsDir = File(safeAppContext.filesDir, CACHE_SUBDIR).apply {
            if (!exists()) mkdirs()
        }
        val outputFile = File(docsDir, "$docId.jpg")

        try {
            FileOutputStream(outputFile).use { fos ->
                val ok = watermarked.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
                if (!ok) {
                    throw IllegalStateException("Gagal mengompresi foto dokumentasi ke JPEG.")
                }
                fos.flush()
            }
        } catch (e: Exception) {
            runCatching { if (outputFile.exists()) outputFile.delete() }
            throw e
        } finally {
            if (watermarked !== bitmap && !watermarked.isRecycled) {
                watermarked.recycle()
            }
        }

        val fotoHash = computeSha256(outputFile)
        val fotoSize = outputFile.length()

        val entity = FieldDocumentationEntity(
            docId = docId,
            incidentId = cleanIncidentId,
            poskoId = poskoId?.trim()?.takeIf { it.isNotEmpty() },
            kegiatan = normalizedKegiatan,
            judul = cleanJudul,
            deskripsi = deskripsi?.trim()?.takeIf { it.isNotEmpty() },
            fotoPath = outputFile.absolutePath,
            fotoUri = null,
            fotoHash = fotoHash,
            fotoSize = fotoSize,
            latitude = latitude,
            longitude = longitude,
            akurasiGps = akurasiGps,
            watermarkText = watermarkSummary,
            petugasNip = petugasNip.trim(),
            petugasName = petugasName.trim(),
            petugasRole = petugasRole.trim(),
            timestamp = timestamp,
            deviceId = resolveDeviceId(),
            syncStatus = SYNC_PENDING_RELAY,
            attachedToReportId = null
        )

        dao.upsertDoc(entity)
        FieldDocAuditLogger.logCreate(
            context = safeAppContext,
            nip = entity.petugasNip,
            name = entity.petugasName,
            role = entity.petugasRole,
            docId = entity.docId,
            incidentId = entity.incidentId,
            kegiatan = entity.kegiatan,
            timestamp = entity.timestamp
        )
        entity
    }

    /**
     * Menautkan dokumentasi lapangan ke Laporan Harian Pusdalops.
     * Memperbarui `attachedToReportId` pada entitas utama apabila belum terisi.
     */
    suspend fun linkToDailyReport(
        docId: String,
        reportId: String,
        linkedByNip: String
    ) = withContext(Dispatchers.IO) {
        val cleanDocId = docId.trim()
        val cleanReportId = reportId.trim()
        require(cleanDocId.isNotEmpty() && cleanReportId.isNotEmpty()) {
            "docId dan reportId wajib diisi untuk menautkan dokumentasi."
        }

        val link = FieldDocDailyReportLinkEntity(
            linkId = "${cleanDocId}__${cleanReportId}",
            docId = cleanDocId,
            reportId = cleanReportId,
            linkedAt = System.currentTimeMillis(),
            linkedByNip = linkedByNip.trim()
        )
        dao.upsertLink(link)

        val existing = dao.getById(cleanDocId)
        if (existing != null && existing.attachedToReportId.isNullOrBlank()) {
            dao.upsertDoc(existing.copy(attachedToReportId = cleanReportId))
        }
        FieldDocAuditLogger.logLinkReport(
            context = safeAppContext,
            nip = link.linkedByNip,
            name = existing?.petugasName.orEmpty(),
            role = existing?.petugasRole.orEmpty(),
            docId = cleanDocId,
            reportId = cleanReportId,
            timestamp = link.linkedAt
        )
    }

    /**
     * Melepas tautan dokumentasi dari Laporan Harian.
     * Jika tidak ada tautan tersisa, `attachedToReportId` disetel ke `null`.
     */
    suspend fun unlinkFromDailyReport(
        docId: String,
        reportId: String
    ) = withContext(Dispatchers.IO) {
        val cleanDocId = docId.trim()
        val cleanReportId = reportId.trim()
        dao.unlinkDocFromReport(cleanDocId, cleanReportId)

        val remainingLinks = dao.getLinksByDoc(cleanDocId)
        val existing = dao.getById(cleanDocId) ?: return@withContext

        val updatedReportId = if (remainingLinks.isEmpty()) {
            null
        } else if (existing.attachedToReportId == cleanReportId) {
            remainingLinks.firstOrNull()?.reportId
        } else {
            existing.attachedToReportId
        }

        if (updatedReportId != existing.attachedToReportId) {
            dao.upsertDoc(existing.copy(attachedToReportId = updatedReportId))
        }
    }

    fun getDocsByIncidentFlow(incidentId: String): Flow<List<FieldDocumentationEntity>> =
        dao.getByIncidentFlow(incidentId)

    fun getAllDocsFlow(): Flow<List<FieldDocumentationEntity>> =
        dao.getAllDocsFlow()

    fun getDocsByReportFlow(reportId: String): Flow<List<FieldDocumentationEntity>> =
        dao.getDocsByReportFlow(reportId)

    fun getMyDocsFlow(nip: String): Flow<List<FieldDocumentationEntity>> =
        dao.getByPetugasFlow(nip)

    /**
     * Menghapus dokumentasi lapangan dari Room, cache lokal, serta cloud (Firestore & Storage)
     * sesuai kebutuhan privasi UU 27/2022 PDP.
     */
    suspend fun hapusDokumentasi(docId: String) {
        hapusDokumentasiDenganStatus(docId)
    }

    suspend fun hapusDokumentasiDenganStatus(docId: String): FieldDocDeleteResult =
        withContext(Dispatchers.IO) {
            val cleanDocId = docId.trim()
            val existing = dao.getById(cleanDocId)
            val links = dao.getLinksByDoc(cleanDocId)

            var cloudDeleted = false
            var cloudNote: String? = null

            val isDemo = SandboxTrainingManager.isSandboxModeActive() ||
                OfficerAuthManager.isDemoSessionActive(safeAppContext)

            if (!isDemo && existing != null) {
                val authUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
                if (authUser == null) {
                    cloudNote = "Sesi Auth belum aktif; data cloud belum dihapus."
                } else {
                    val errors = mutableListOf<String>()
                    // 1. Hapus relasi tautan laporan di Firestore
                    for (link in links) {
                        try {
                            firestore.collection(FieldDocSyncManager.COL_FIELD_DOC_REPORT_LINKS)
                                .document(link.linkId)
                                .delete()
                                .await()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.w(TAG, "Gagal hapus tautan cloud ${link.linkId}: ${e.message}")
                        }
                    }

                    // 2. Hapus dokumen metadata di Firestore
                    try {
                        firestore.collection(FieldDocSyncManager.COL_FIELD_DOCUMENTATIONS)
                            .document(cleanDocId)
                            .delete()
                            .await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        errors += "Firestore: ${e.message ?: "gagal"}"
                        Log.w(TAG, "Gagal hapus metadata Firestore $cleanDocId: ${e.message}")
                    }

                    // 3. Hapus file foto dari Firebase Storage atau Supabase Storage sesuai URL tersimpan
                    val remoteUrl = existing.fotoUri.orEmpty()
                    val isSupabase = remoteUrl.contains("supabase", ignoreCase = true) ||
                        remoteUrl.contains("/storage/v1/object/", ignoreCase = true)
                    val storagePath = "field_docs/${existing.incidentId}/$cleanDocId.jpg"

                    if (isSupabase) {
                        val extracted = SupabaseStorageDiagnostics.extractObjectPathFromUrlOrPath(
                            remoteUrl,
                            SupabaseClient.BUCKET_REPORTS
                        ).ifBlank { storagePath }
                        val res = SupabaseClient.deleteObjectFromBucket(
                            bucket = SupabaseClient.BUCKET_REPORTS,
                            filePath = extracted
                        )
                        if (res.isFailure) {
                            val msg = res.exceptionOrNull()?.message ?: "gagal"
                            Log.w(TAG, "Gagal hapus foto Supabase $extracted: $msg")
                            errors += "Supabase: $msg"
                        }
                    } else if (existing.syncStatus == FieldDocSyncManager.SYNC_SENT_CLOUD ||
                        remoteUrl.startsWith("https://", ignoreCase = true)
                    ) {
                        try {
                            storage.reference.child(storagePath).delete().await()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // Abaikan 404 (objek memang sudah tidak ada di Storage)
                            val msg = e.message.orEmpty()
                            if (!msg.contains("404") && !msg.contains("does not exist", ignoreCase = true)) {
                                Log.w(TAG, "Gagal hapus foto Firebase Storage $storagePath: $msg")
                                errors += "Storage: ${msg.take(60)}"
                            }
                        }
                    }

                    if (errors.isEmpty()) {
                        cloudDeleted = true
                    } else {
                        cloudNote = errors.joinToString(" | ")
                    }
                }
            }

            // Hapus semua relasi tautan ke laporan harian di Room
            for (link in links) {
                dao.unlinkDocFromReport(cleanDocId, link.reportId)
            }

            // Hapus file foto lokal secara aman
            existing?.fotoPath?.let { path ->
                runCatching {
                    val file = File(path)
                    if (file.exists() && !file.delete()) {
                        Log.w(TAG, "File cache lokal gagal dihapus: $path")
                    }
                }.onFailure { e ->
                    Log.w(TAG, "Error menghapus file dokumentasi lokal: ${e.message}")
                }
            }

            // Hapus record utama dari Room
            dao.deleteDoc(cleanDocId)

            FieldDocAuditLogger.logDelete(
                context = safeAppContext,
                nip = existing?.petugasNip.orEmpty(),
                name = existing?.petugasName.orEmpty(),
                role = existing?.petugasRole.orEmpty(),
                docId = cleanDocId
            )

            FieldDocDeleteResult(
                localDeleted = true,
                cloudDeleted = cloudDeleted,
                cloudNote = cloudNote
            )
        }

    private fun applyPermanentWatermark(
        source: Bitmap,
        gpsText: String,
        petugasText: String,
        timestampText: String
    ): Bitmap {
        val mutable = ensureMutableArgb8888(source)
        val canvas = Canvas(mutable)
        val width = mutable.width.toFloat()
        val height = mutable.height.toFloat()
        val minDim = min(width, height)

        val paddingH = max(12f, width * 0.025f)
        val paddingV = max(8f, height * 0.015f)
        val headerHeight = max(44f, minDim * 0.085f)
        val footerHeight = max(56f, minDim * 0.10f)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(178, 12, 18, 28) // semi-transparan gelap
            style = Paint.Style.FILL
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 249, 115, 22) // aksen oranye BPBD tipis
            style = Paint.Style.FILL
        }
        val barLineHeight = max(2f, minDim * 0.004f)

        // ===== HEADER (Atas): Logo BPBD di kiri + Judul =====
        canvas.drawRect(0f, 0f, width, headerHeight, bgPaint)
        canvas.drawRect(0f, headerHeight - barLineHeight, width, headerHeight, accentPaint)

        var textStartX = paddingH
        val logoBitmap = runCatching {
            ReportExporter.getCleanTransparentLogo(safeAppContext, isMukomukoShield = false)
        }.getOrNull()

        if (logoBitmap != null && !logoBitmap.isRecycled && logoBitmap.width > 0 && logoBitmap.height > 0) {
            val targetLogoH = max(24f, headerHeight - paddingV * 1.4f)
            val aspect = logoBitmap.width.toFloat() / logoBitmap.height.toFloat()
            val targetLogoW = min(targetLogoH * aspect, width * 0.14f)
            val actualLogoH = if (aspect > 0f) targetLogoW / aspect else targetLogoH
            val logoTop = (headerHeight - barLineHeight - actualLogoH) / 2f
            val dst = RectF(paddingH, logoTop, paddingH + targetLogoW, logoTop + actualLogoH)
            val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(logoBitmap, null, dst, logoPaint)
            textStartX = dst.right + paddingH * 0.6f
        }

        val headerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = max(12f, min(headerHeight * 0.42f, width * 0.036f))
            setShadowLayer(2f, 0f, 1f, Color.argb(180, 0, 0, 0))
        }
        val maxHeaderTextW = max(1f, width - textStartX - paddingH)
        val elidedHeader = TextUtils.ellipsize(
            HEADER_TITLE,
            headerTextPaint,
            maxHeaderTextW,
            TextUtils.TruncateAt.END
        ).toString()
        val headerBounds = Rect()
        headerTextPaint.getTextBounds(elidedHeader, 0, elidedHeader.length, headerBounds)
        val headerTextY = (headerHeight - barLineHeight) / 2f - headerBounds.exactCenterY()
        canvas.drawText(elidedHeader, textStartX, headerTextY, headerTextPaint)

        // ===== FOOTER (Bawah): 2 Baris Rapi (Baris 1: GPS kiri + Waktu WIB kanan; Baris 2: Petugas lengkap) =====
        val footerTop = height - footerHeight
        canvas.drawRect(0f, footerTop, width, height, bgPaint)
        canvas.drawRect(0f, footerTop, width, footerTop + barLineHeight, accentPaint)

        val baseFooterTextSize = max(9f, min((footerHeight - barLineHeight) * 0.30f, width * 0.024f))
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textSize = baseFooterTextSize
            setShadowLayer(2f, 0f, 1f, Color.argb(180, 0, 0, 0))
        }
        val footerBoldPaint = TextPaint(footerPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val usableW = max(1f, width - paddingH * 2f)
        val gap = max(12f, paddingH * 0.8f)
        val row1LeftMaxW = usableW * 0.62f - gap / 2f
        val row1RightMaxW = usableW * 0.38f - gap / 2f

        val gpsDrawText = TextUtils.ellipsize(gpsText, footerPaint, max(1f, row1LeftMaxW), TextUtils.TruncateAt.END).toString()
        val timeDrawText = TextUtils.ellipsize(timestampText, footerPaint, max(1f, row1RightMaxW), TextUtils.TruncateAt.END).toString()
        val petugasDrawText = TextUtils.ellipsize(petugasText, footerBoldPaint, usableW, TextUtils.TruncateAt.END).toString()

        val fm = footerPaint.fontMetrics
        val contentTop = footerTop + barLineHeight
        val contentHeight = footerHeight - barLineHeight
        val lineHeight = fm.descent - fm.ascent
        val row1CenterY = contentTop + contentHeight * 0.31f
        val row2CenterY = contentTop + contentHeight * 0.72f
        val row1BaselineY = row1CenterY - (fm.ascent + fm.descent) / 2f
        val row2BaselineY = max(row1BaselineY + lineHeight * 0.92f, row2CenterY - (fm.ascent + fm.descent) / 2f)

        // Baris 1 Kiri: koordinat GPS + akurasi
        footerPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(gpsDrawText, paddingH, row1BaselineY, footerPaint)

        // Baris 1 Kanan: timestamp format Indonesia WIB
        footerPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(timeDrawText, width - paddingH, row1BaselineY, footerPaint)

        // Baris 2 Kiri: Petugas lengkap (Nama & NIP) tanpa bertabrakan
        footerBoldPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(petugasDrawText, paddingH, row2BaselineY, footerBoldPaint)

        return mutable
    }

    private fun ensureMutableArgb8888(source: Bitmap): Bitmap {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                source.config == Bitmap.Config.HARDWARE
            ) {
                source.copy(Bitmap.Config.ARGB_8888, true)
                    ?: throw IllegalStateException("Gagal menyalin bitmap hardware untuk watermark.")
            } else {
                source.copy(Bitmap.Config.ARGB_8888, true)
                    ?: Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888).also {
                        Canvas(it).drawBitmap(source, 0f, 0f, null)
                    }
            }
        } catch (_: OutOfMemoryError) {
            System.gc()
            val scale = min(1f, 1024f / max(source.width, source.height).coerceAtLeast(1))
            val targetW = max(1, (source.width * scale).roundToInt())
            val targetH = max(1, (source.height * scale).roundToInt())
            val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
            val copy = scaled.copy(Bitmap.Config.ARGB_8888, true)
                ?: Bitmap.createBitmap(targetW, targetH, Bitmap.Config.RGB_565).also {
                    Canvas(it).drawBitmap(scaled, 0f, 0f, null)
                }
            if (scaled !== source && scaled !== copy && !scaled.isRecycled) {
                scaled.recycle()
            }
            copy
        }
    }

    private fun formatGpsText(latitude: Double?, longitude: Double?, akurasiGps: Float?): String {
        val localeId = Locale.forLanguageTag("id-ID")
        return if (latitude != null && longitude != null) {
            val latStr = String.format(localeId, "%.5f", latitude)
            val lonStr = String.format(localeId, "%.5f", longitude)
            val accSuffix = akurasiGps?.takeIf { it > 0f }?.let { " (±${it.roundToInt()} m)" } ?: ""
            "GPS: $latStr, $lonStr$accSuffix"
        } else {
            "GPS: Tidak tersedia"
        }
    }

    private fun formatIndonesiaTimestamp(epochMillis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        return sdf.format(Date(epochMillis))
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(HASH_BUFFER_SIZE)
        BufferedInputStream(FileInputStream(file)).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString(separator = "") { b ->
            String.format(Locale.ROOT, "%02x", b)
        }
    }

    @SuppressLint("HardwareIds")
    private fun resolveDeviceId(): String {
        val androidId = runCatching {
            Settings.Secure.getString(safeAppContext.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()
        return androidId?.takeIf { it.isNotBlank() } ?: (Build.MODEL ?: "UNKNOWN_DEVICE")
    }

    companion object {
        private const val TAG = "FieldDocManager"
        private const val CACHE_SUBDIR = "field_docs"
        private const val JPEG_QUALITY = 85
        private const val HASH_BUFFER_SIZE = 8 * 1024
        private const val HEADER_TITLE = "SIPAGAR KITA — DOKUMENTASI LAPANGAN"
        const val SYNC_PENDING_RELAY = "PENDING_RELAY"

        val VALID_KEGIATAN: Set<String> = setOf(
            FieldDocKegiatan.EVAKUASI,
            FieldDocKegiatan.DISTRIBUSI,
            FieldDocKegiatan.POSKO,
            FieldDocKegiatan.RAPAT,
            FieldDocKegiatan.KUNJUNGAN,
            FieldDocKegiatan.PEMBERSIHAN,
            FieldDocKegiatan.LAINNYA
        )
    }
}
