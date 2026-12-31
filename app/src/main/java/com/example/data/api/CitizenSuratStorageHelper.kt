package com.example.data.api

import android.app.DownloadManager
import com.example.util.setMergeWithVersion
import android.content.ClipData
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.google.firebase.Firebase
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Helper upload, validasi, antrean offline (PENDING_RELAY), serta unduh/buka/bagikan
 * untuk fitur "Lampiran Surat / Proposal" pada Form Laporan Warga.
 *
 * Path Firebase Storage: `surat_laporan/{reportId}/{timestamp}_{fileName}`
 * Validasi: ukuran maks 5 MB (5 * 1024 * 1024 byte), MIME di [image/jpeg, image/png, application/pdf].
 */
object CitizenSuratStorageHelper {

    private const val TAG = "CitizenSuratStorage"
    const val MAX_FILE_SIZE_BYTES: Long = 5L * 1024L * 1024L
    const val VALIDATION_ERROR_MESSAGE = "Ukuran maks 5 MB atau format tidak didukung"
    private const val STORAGE_FOLDER = "surat_laporan"
    private const val LOCAL_QUEUE_DIR = "pending_surat"
    private const val PREFS_NAME = "sipagar_pending_surat_queue"
    private const val KEY_QUEUE_JSON = "pending_uploads_json"

    val ALLOWED_MIME_TYPES: Set<String> = setOf(
        "image/jpeg",
        "image/png",
        "application/pdf"
    )

    val PICKER_MIME_ARRAY: Array<String> = arrayOf(
        "application/pdf",
        "image/jpeg",
        "image/png"
    )

    data class LocalSuratAttachment(
        val uriString: String,
        val fileName: String,
        val sizeBytes: Long,
        val mimeType: String
    )

    data class UploadedSuratResult(
        val url: String,
        val nama: String,
        val size: Long,
        val mime: String
    )

    data class PendingSuratUpload(
        val reportId: String,
        val localPath: String,
        val fileName: String,
        val sizeBytes: Long,
        val mimeType: String,
        val queuedAt: Long
    )

    sealed class UploadOutcome {
        data class Success(val uploaded: UploadedSuratResult) : UploadOutcome()
        data class DeferredOffline(
            val localPath: String,
            val fileName: String,
            val sizeBytes: Long,
            val mimeType: String,
            val reason: String
        ) : UploadOutcome()
        data class ValidationFailed(val message: String) : UploadOutcome()
    }

    /**
     * Normalisasi MIME type (termasuk mapping `image/jpg` -> `image/jpeg`).
     */
    fun normalizeMimeType(rawMime: String?, fileName: String? = null): String {
        val cleaned = rawMime?.trim()?.lowercase(Locale.US).orEmpty()
        if (cleaned == "image/jpg") return "image/jpeg"
        if (cleaned in ALLOWED_MIME_TYPES) return cleaned

        val ext = fileName?.substringAfterLast('.', "")?.lowercase(Locale.US).orEmpty()
        return when (ext) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            else -> cleaned
        }
    }

    /**
     * Format ukuran file untuk label UI (B / KB / MB).
     */
    fun formatFileSize(bytes: Long?): String {
        val safe = (bytes ?: 0L).coerceAtLeast(0L)
        return when {
            safe >= 1024L * 1024L -> String.format(Locale.US, "%.2f MB", safe.toDouble() / (1024.0 * 1024.0))
            safe >= 1024L -> String.format(Locale.US, "%.1f KB", safe.toDouble() / 1024.0)
            else -> "$safe B"
        }
    }

    /**
     * Sanitasi nama file agar aman di Firebase Storage path maupun filesystem lokal.
     */
    fun sanitizeFileName(rawName: String?, mimeType: String): String {
        val fallbackExt = when (normalizeMimeType(mimeType)) {
            "application/pdf" -> "pdf"
            "image/png" -> "png"
            else -> "jpg"
        }
        val base = rawName?.trim().orEmpty()
            .replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
            .trim('_')
            .take(80)
        if (base.isBlank()) return "surat_lampiran.$fallbackExt"
        return if (base.contains('.')) base else "$base.$fallbackExt"
    }

    /**
     * Membaca metadata & memvalidasi ukuran (<= 5 MB) serta MIME (PDF/JPG/PNG) dari sebuah [Uri].
     */
    fun inspectAndValidateUri(
        context: Context,
        uri: Uri,
        overrideMime: String? = null,
        overrideName: String? = null
    ): Result<LocalSuratAttachment> {
        return try {
            val resolver = context.contentResolver
            var queriedName: String? = overrideName
            var queriedSize: Long = -1L

            if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
                resolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx) && queriedName.isNullOrBlank()) {
                            queriedName = cursor.getString(nameIdx)
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            queriedSize = cursor.getLong(sizeIdx)
                        }
                    }
                }
            } else if (uri.scheme == ContentResolver.SCHEME_FILE) {
                val f = uri.path?.let { File(it) }
                if (f != null && f.exists()) {
                    if (queriedName.isNullOrBlank()) queriedName = f.name
                    queriedSize = f.length()
                }
            }

            val rawMime = overrideMime
                ?: resolver.getType(uri)
                ?: queriedName?.substringAfterLast('.', "")?.lowercase(Locale.US)?.let { ext ->
                    MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                }
            val normalizedMime = normalizeMimeType(rawMime, queriedName)
            if (normalizedMime !in ALLOWED_MIME_TYPES) {
                return Result.failure(IllegalArgumentException(VALIDATION_ERROR_MESSAGE))
            }

            val safeName = sanitizeFileName(queriedName, normalizedMime)
            if (queriedSize <= 0L) {
                // Hitung ukuran nyata bila content provider tidak melaporkan SIZE
                var total = 0L
                resolver.openInputStream(uri)?.use { input ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_FILE_SIZE_BYTES) {
                            return Result.failure(IllegalArgumentException(VALIDATION_ERROR_MESSAGE))
                        }
                    }
                } ?: return Result.failure(IllegalArgumentException(VALIDATION_ERROR_MESSAGE))
                queriedSize = total
            }

            if (queriedSize <= 0L || queriedSize > MAX_FILE_SIZE_BYTES) {
                return Result.failure(IllegalArgumentException(VALIDATION_ERROR_MESSAGE))
            }

            Result.success(
                LocalSuratAttachment(
                    uriString = uri.toString(),
                    fileName = safeName,
                    sizeBytes = queriedSize,
                    mimeType = normalizedMime
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "Validasi lampiran surat gagal: ${e.message}")
            Result.failure(IllegalArgumentException(VALIDATION_ERROR_MESSAGE))
        }
    }

    /**
     * Menyalin file sumber ke direktori persisten `filesDir/pending_surat/` agar aman untuk
     * antrean upload offline (PENDING_RELAY) meski URI sementara sudah kedaluwarsa.
     */
    fun copyAttachmentToPersistentLocal(
        context: Context,
        reportId: String,
        attachment: LocalSuratAttachment
    ): File? {
        return try {
            val dir = File(context.applicationContext.filesDir, LOCAL_QUEUE_DIR).apply { mkdirs() }
            val safeId = reportId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64)
            val safeName = sanitizeFileName(attachment.fileName, attachment.mimeType)
            val destFile = File(dir, "${safeId}_$safeName")
            val sourceUri = Uri.parse(attachment.uriString)
            if (sourceUri.scheme == ContentResolver.SCHEME_FILE && sourceUri.path == destFile.absolutePath) {
                return destFile
            }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_FILE_SIZE_BYTES) {
                            destFile.delete()
                            return null
                        }
                        output.write(buf, 0, read)
                    }
                }
            } ?: return null
            if (destFile.exists() && destFile.length() in 1L..MAX_FILE_SIZE_BYTES) destFile else null
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menyalin lampiran surat lokal untuk $reportId: ${e.message}")
            null
        }
    }

    /**
     * Upload dokumen surat ke Firebase Storage path `surat_laporan/{reportId}/{timestamp}_{fileName}`.
     * Jika offline atau gagal karena jaringan/storage, otomatis menyimpan salinan lokal + mendaftarkan
     * ke antrean offline [PendingSuratUpload] untuk relay berikutnya.
     */
    suspend fun uploadDokumenSurat(
        context: Context,
        reportId: String,
        uri: Uri,
        overrideMime: String? = null,
        overrideName: String? = null
    ): UploadOutcome = withContext(Dispatchers.IO) {
        val validated = inspectAndValidateUri(context, uri, overrideMime, overrideName)
            .getOrElse { err ->
                return@withContext UploadOutcome.ValidationFailed(
                    err.message ?: VALIDATION_ERROR_MESSAGE
                )
            }

        val localCopy = copyAttachmentToPersistentLocal(context, reportId, validated)
            ?: return@withContext UploadOutcome.ValidationFailed(VALIDATION_ERROR_MESSAGE)

        val actualSize = localCopy.length()
        if (actualSize <= 0L || actualSize > MAX_FILE_SIZE_BYTES) {
            localCopy.delete()
            return@withContext UploadOutcome.ValidationFailed(VALIDATION_ERROR_MESSAGE)
        }

        if (!FirebaseStoragePhotoUploader.isNetworkOnline(context)) {
            enqueuePendingUpload(
                context = context,
                item = PendingSuratUpload(
                    reportId = reportId,
                    localPath = localCopy.absolutePath,
                    fileName = validated.fileName,
                    sizeBytes = actualSize,
                    mimeType = validated.mimeType,
                    queuedAt = System.currentTimeMillis()
                )
            )
            return@withContext UploadOutcome.DeferredOffline(
                localPath = localCopy.absolutePath,
                fileName = validated.fileName,
                sizeBytes = actualSize,
                mimeType = validated.mimeType,
                reason = "Perangkat sedang offline — lampiran surat diantrekan untuk diunggah saat online."
            )
        }

        return@withContext try {
            val timestamp = System.currentTimeMillis()
            val storagePath = "$STORAGE_FOLDER/$reportId/${timestamp}_${validated.fileName}"
            val storageRef = Firebase.storage.reference.child(storagePath)
            val metadata = com.example.util.CleanSlateVersionStamp.run {
                StorageMetadata.Builder()
                    .setContentType(validated.mimeType)
                    .setCustomMetadata("reportId", reportId)
                    .setCustomMetadata("originalFileName", validated.fileName)
                    .withAppVersionCode()
                    .build()
            }

            storageRef.putFile(Uri.fromFile(localCopy), metadata).await()
            val downloadUrl = storageRef.downloadUrl.await().toString()
            removePendingUpload(context, reportId)
            runCatching { localCopy.delete() }

            UploadOutcome.Success(
                UploadedSuratResult(
                    url = downloadUrl,
                    nama = validated.fileName,
                    size = actualSize,
                    mime = validated.mimeType
                )
            )
        } catch (e: Throwable) {
            Log.w(TAG, "Upload surat laporan $reportId gagal, masuk antrean PENDING_RELAY: ${e.message}")
            enqueuePendingUpload(
                context = context,
                item = PendingSuratUpload(
                    reportId = reportId,
                    localPath = localCopy.absolutePath,
                    fileName = validated.fileName,
                    sizeBytes = actualSize,
                    mimeType = validated.mimeType,
                    queuedAt = System.currentTimeMillis()
                )
            )
            UploadOutcome.DeferredOffline(
                localPath = localCopy.absolutePath,
                fileName = validated.fileName,
                sizeBytes = actualSize,
                mimeType = validated.mimeType,
                reason = e.localizedMessage ?: "Upload surat tertunda"
            )
        }
    }

    /**
     * Memproses antrean upload surat yang tertunda (`PENDING_RELAY`) saat perangkat kembali online.
     * Memperbarui Room dan Cloud Firestore (`SetOptions.merge()`).
     */
    suspend fun flushPendingSuratUploads(context: Context): Int = withContext(Dispatchers.IO) {
        if (!FirebaseStoragePhotoUploader.isNetworkOnline(context)) return@withContext 0
        val pendingList = getPendingUploads(context)
        if (pendingList.isEmpty()) return@withContext 0

        var uploadedCount = 0
        val dao = AppDatabase.getDatabase(context).weatherDao()
        for (item in pendingList) {
            val file = File(item.localPath)
            if (!file.exists() || file.length() <= 0L) {
                removePendingUpload(context, item.reportId)
                continue
            }
            try {
                val timestamp = System.currentTimeMillis()
                val storagePath = "$STORAGE_FOLDER/${item.reportId}/${timestamp}_${item.fileName}"
                val storageRef = Firebase.storage.reference.child(storagePath)
                val metadata = com.example.util.CleanSlateVersionStamp.run {
                    StorageMetadata.Builder()
                        .setContentType(item.mimeType)
                        .setCustomMetadata("reportId", item.reportId)
                        .setCustomMetadata("originalFileName", item.fileName)
                        .withAppVersionCode()
                        .build()
                }
                storageRef.putFile(Uri.fromFile(file), metadata).await()
                val downloadUrl = storageRef.downloadUrl.await().toString()
                val now = System.currentTimeMillis()

                dao.updateDokumenSuratCloud(
                    reportId = item.reportId,
                    url = downloadUrl,
                    nama = item.fileName,
                    size = item.sizeBytes,
                    mime = item.mimeType,
                    now = now,
                    isSynced = false
                )

                val fsRes = FirestoreHelper.getFirestoreOrThrow(context).getOrNull()
                if (fsRes != null) {
                    val patch = mapOf(
                        "dokumenSuratUrl" to downloadUrl,
                        "dokumenSuratNama" to item.fileName,
                        "dokumenSuratSize" to item.sizeBytes,
                        "dokumenSuratMime" to item.mimeType,
                        "updatedAt" to now
                    )
                    fsRes.collection("citizen_disaster_reports")
                        .document(item.reportId)
                        .setMergeWithVersion(patch)
                        .await()
                    dao.updateCitizenReportSyncState(item.reportId, true)
                }

                removePendingUpload(context, item.reportId)
                runCatching { file.delete() }
                uploadedCount++
            } catch (e: Throwable) {
                Log.w(TAG, "Relay upload surat ${item.reportId} belum berhasil: ${e.message}")
            }
        }
        uploadedCount
    }

    fun getPendingUploads(context: Context): List<PendingSuratUpload> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_QUEUE_JSON, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val reportId = obj.optString("reportId").trim()
                    val localPath = obj.optString("localPath").trim()
                    if (reportId.isNotBlank() && localPath.isNotBlank()) {
                        add(
                            PendingSuratUpload(
                                reportId = reportId,
                                localPath = localPath,
                                fileName = obj.optString("fileName", "surat_lampiran.pdf"),
                                sizeBytes = obj.optLong("sizeBytes", 0L),
                                mimeType = obj.optString("mimeType", "application/pdf"),
                                queuedAt = obj.optLong("queuedAt", 0L)
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getPendingUploadForReport(context: Context, reportId: String): PendingSuratUpload? {
        return getPendingUploads(context).firstOrNull { it.reportId == reportId }
    }

    private fun enqueuePendingUpload(context: Context, item: PendingSuratUpload) {
        val current = getPendingUploads(context).filterNot { it.reportId == item.reportId }.toMutableList()
        current.add(item)
        saveQueue(context, current)
    }

    private fun removePendingUpload(context: Context, reportId: String) {
        val filtered = getPendingUploads(context).filterNot { it.reportId == reportId }
        saveQueue(context, filtered)
    }

    private fun saveQueue(context: Context, items: List<PendingSuratUpload>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("reportId", item.reportId)
                    put("localPath", item.localPath)
                    put("fileName", item.fileName)
                    put("sizeBytes", item.sizeBytes)
                    put("mimeType", item.mimeType)
                    put("queuedAt", item.queuedAt)
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_QUEUE_JSON, arr.toString())
            .apply()
    }

    /**
     * Membuka lampiran surat (PDF / JPG / PNG) menggunakan URL cloud atau file lokal antrean offline.
     */
    fun openAttachment(
        context: Context,
        reportId: String,
        url: String?,
        fileName: String?,
        mimeType: String?
    ) {
        val safeMime = normalizeMimeType(mimeType, fileName).ifBlank { "application/octet-stream" }
        val localPending = getPendingUploadForReport(context, reportId)
            ?.localPath?.let { File(it) }?.takeIf { it.exists() }

        val targetUri: Uri? = when {
            !url.isNullOrBlank() && (url.startsWith("https://", true) || url.startsWith("http://", true)) -> {
                Uri.parse(url)
            }
            localPending != null -> {
                runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", localPending)
                }.getOrNull()
            }
            else -> null
        }

        if (targetUri == null) {
            Toast.makeText(
                context,
                "Lampiran surat masih menunggu unggahan saat koneksi online.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(targetUri, safeMime)
            if (targetUri.scheme == ContentResolver.SCHEME_CONTENT) {
                clipData = ClipData.newRawUri(fileName ?: "Lampiran Surat", targetUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(viewIntent)
        }.onFailure {
            Toast.makeText(
                context,
                "Tidak ada aplikasi pembuka untuk format ini.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    /**
     * Mengunduh lampiran surat ke folder Downloads (melalui DownloadManager untuk URL HTTPS).
     */
    fun downloadAttachment(
        context: Context,
        reportId: String,
        url: String?,
        fileName: String?,
        mimeType: String?
    ) {
        val safeName = sanitizeFileName(fileName, normalizeMimeType(mimeType, fileName))
        if (!url.isNullOrBlank() && (url.startsWith("https://", true) || url.startsWith("http://", true))) {
            runCatching {
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val request = DownloadManager.Request(Uri.parse(url)).apply {
                    setTitle(safeName)
                    setDescription("Lampiran Surat / Proposal SIPAGAR KITA (#${reportId.takeLast(7)})")
                    setMimeType(normalizeMimeType(mimeType, safeName))
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
                }
                dm.enqueue(request)
                Toast.makeText(context, "Mengunduh $safeName ke folder Downloads...", Toast.LENGTH_LONG).show()
            }.onFailure {
                openAttachment(context, reportId, url, safeName, mimeType)
            }
        } else {
            openAttachment(context, reportId, null, safeName, mimeType)
        }
    }

    /**
     * Membagikan tautan atau file lokal lampiran surat (khusus petugas di Detail Petugas).
     */
    fun shareAttachment(
        context: Context,
        reportId: String,
        url: String?,
        fileName: String?,
        mimeType: String?
    ) {
        val safeMime = normalizeMimeType(mimeType, fileName).ifBlank { "application/pdf" }
        val localPending = getPendingUploadForReport(context, reportId)
            ?.localPath?.let { File(it) }?.takeIf { it.exists() }

        val shareIntent = when {
            localPending != null && url.isNullOrBlank() -> {
                val uri = runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", localPending)
                }.getOrNull() ?: return
                Intent(Intent.ACTION_SEND).apply {
                    type = safeMime
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Lampiran Surat Laporan #$reportId")
                    clipData = ClipData.newRawUri(fileName ?: "Lampiran Surat", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            !url.isNullOrBlank() -> {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Lampiran Surat Laporan #$reportId")
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Lampiran Surat / Proposal (${fileName ?: "Dokumen"}) untuk Laporan #${reportId.takeLast(7)}:\n$url"
                    )
                }
            }
            else -> {
                Toast.makeText(context, "File lampiran belum tersedia untuk dibagikan.", Toast.LENGTH_SHORT).show()
                return
            }
        }

        runCatching {
            context.startActivity(
                Intent.createChooser(shareIntent, "Bagikan Lampiran Surat").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.onFailure {
            Toast.makeText(context, "Tidak dapat membuka menu berbagi.", Toast.LENGTH_SHORT).show()
        }
    }
}
