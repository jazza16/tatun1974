package com.example.data.api

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Log
import com.example.model.EOfficeMailType
import com.google.firebase.Firebase
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

data class EOfficeUploadedFile(
    val downloadUrl: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long
)

/**
 * Mengunggah berkas scan surat (PDF atau Foto) ke Firebase Storage untuk modul Kesekretariatan (E-Office).
 *
 * Perlindungan Kuota Firebase Storage (Arsip Surat):
 * - Foto/scan gambar dikompresi otomatis ke JPEG hemat ruang (target <= 800 KB, maks. 1600px).
 * - File PDF berukuran besar (> 5 MB) dikompresi otomatis melalui render halaman hemat ruang (JPEG ~150 DPI).
 * - Ukuran akhir yang diunggah ke Firebase Storage dibatasi ketat maksimal **5 MB** (`MAX_UPLOAD_BYTES`).
 * - Bekerja dengan Storage Access Framework (`OpenDocument`) & Photo Picker (`PickVisualMedia`)
 *   tanpa izin penyimpanan luas (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_*`).
 */
object FirebaseStorageEOfficeUploader {

    private const val TAG = "EOfficeStorageUploader"
    private const val ROOT_FOLDER = "e_office_mails"

    /** Batas ketat maksimal ukuran file akhir yang diunggah ke Firebase Storage: 5 MB (5_242_880 bytes) */
    const val MAX_UPLOAD_BYTES: Int = 5 * 1024 * 1024

    /** Target ukuran ideal arsip foto terkompresi agar kuota free tier sangat awet: 800 KB */
    const val TARGET_IMAGE_BYTES: Int = 800 * 1024

    /** Ambang batas pemicu kompresi rasterisasi PDF: 5 MB (PDF <= 5 MB disimpan asli agar teks tajam & searchable) */
    const val PDF_COMPRESS_THRESHOLD_BYTES: Int = MAX_UPLOAD_BYTES

    /** Batas baca mentah sementara dari perangkat sebelum dikompresi (mencegah OOM): 15 MB */
    private const val MAX_RAW_READ_BYTES: Int = 15 * 1024 * 1024

    @Volatile
    internal var overrideUploaderForTesting: (suspend (Uri, EOfficeMailType, String) -> Result<EOfficeUploadedFile>)? = null

    @Volatile
    internal var overrideSkpdbUploaderForTesting: (suspend (Uri, String, String) -> Result<EOfficeUploadedFile>)? = null

    fun formatFileSizeLabel(sizeBytes: Long): String {
        val safe = sizeBytes.coerceAtLeast(0L)
        return if (safe >= 1024L * 1024L) {
            String.format(Locale.US, "%.2f MB", safe.toDouble() / (1024.0 * 1024.0))
        } else {
            "${(safe / 1024L).coerceAtLeast(1L)} KB"
        }
    }

    fun validateFinalUploadSize(sizeBytes: Int): Result<Unit> {
        if (sizeBytes <= 0) {
            return Result.failure(IllegalArgumentException("File lampiran kosong (0 byte)."))
        }
        if (sizeBytes > MAX_UPLOAD_BYTES) {
            return Result.failure(
                IllegalArgumentException(
                    "Ukuran file (${formatFileSizeLabel(sizeBytes.toLong())}) masih melebihi batas maksimal arsip 5 MB setelah kompresi otomatis. Gunakan scan/PDF berukuran lebih kecil."
                )
            )
        }
        return Result.success(Unit)
    }

    fun resolveDisplayName(context: Context, uri: Uri): String {
        var resolvedName: String? = null
        try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        resolvedName = cursor.getString(idx)
                    }
                }
            }
        } catch (_: Exception) {
            // Fallback to URI last path segment
        }
        val fallback = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null }
            ?: "lampiran_surat_${System.currentTimeMillis()}"
        return (resolvedName?.trim()?.ifBlank { null } ?: fallback).take(160)
    }

    fun resolveMimeType(context: Context, uri: Uri, fileName: String): String {
        val resolverMime = try {
            context.contentResolver.getType(uri)?.trim()?.lowercase(Locale.ROOT)
        } catch (_: Exception) {
            null
        }
        if (!resolverMime.isNullOrBlank() && resolverMime != "application/octet-stream") {
            return resolverMime
        }
        val lowerName = fileName.lowercase(Locale.ROOT)
        return when {
            lowerName.endsWith(".pdf") -> "application/pdf"
            lowerName.endsWith(".png") -> "image/png"
            lowerName.endsWith(".webp") -> "image/webp"
            else -> "image/jpeg"
        }
    }

    suspend fun uploadMailAttachment(
        context: Context,
        uri: Uri,
        mailType: EOfficeMailType,
        mailId: String
    ): Result<EOfficeUploadedFile> = withContext(Dispatchers.IO) {
        overrideUploaderForTesting?.let { custom ->
            return@withContext custom(uri, mailType, mailId)
        }

        if (!FirebaseStoragePhotoUploader.isNetworkOnline(context)) {
            return@withContext Result.failure(
                IllegalStateException("Perangkat sedang offline. Sambungkan internet untuk mengunggah file ke Firebase Storage.")
            )
        }

        val rawName = resolveDisplayName(context, uri)
        val mimeType = resolveMimeType(context, uri, rawName)
        val isPdf = mimeType == "application/pdf" || rawName.endsWith(".pdf", ignoreCase = true)
        val isImage = mimeType.startsWith("image/")

        if (!isPdf && !isImage) {
            return@withContext Result.failure(
                IllegalArgumentException("Format file tidak didukung ($mimeType). Harap pilih file scan PDF atau Foto surat.")
            )
        }

        try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = stream.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_RAW_READ_BYTES) {
                        throw IllegalArgumentException(
                            "Ukuran file mentah terlalu besar (> 15 MB). Harap pilih file scan/PDF yang lebih ringan (maks. 5 MB)."
                        )
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: return@withContext Result.failure(
                IllegalStateException("Gagal membaca file yang dipilih dari perangkat.")
            )

            if (rawBytes.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("File lampiran kosong (0 byte).")
                )
            }

            // Kompresi otomatis Gambar & PDF (> 5 MB) agar arsip hemat kuota (<= 5 MB)
            val finalBytes: ByteArray
            val finalMimeType: String
            val extension: String
            if (isPdf) {
                val compressedPdf = if (rawBytes.size > PDF_COMPRESS_THRESHOLD_BYTES) {
                    compressPdfForArchive(context, rawBytes)
                } else {
                    null
                }
                finalBytes = if (compressedPdf != null && compressedPdf.size < rawBytes.size) {
                    Log.i(
                        TAG,
                        "Kompresi PDF arsip: ${formatFileSizeLabel(rawBytes.size.toLong())} -> ${formatFileSizeLabel(compressedPdf.size.toLong())}"
                    )
                    compressedPdf
                } else {
                    rawBytes
                }
                finalMimeType = "application/pdf"
                extension = "pdf"
            } else {
                val compressedImg = compressImageForArchive(rawBytes)
                if (compressedImg != null && (compressedImg.size < rawBytes.size || rawBytes.size > MAX_UPLOAD_BYTES)) {
                    Log.i(
                        TAG,
                        "Kompresi Foto arsip: ${formatFileSizeLabel(rawBytes.size.toLong())} -> ${formatFileSizeLabel(compressedImg.size.toLong())}"
                    )
                    finalBytes = compressedImg
                    finalMimeType = "image/jpeg"
                    extension = "jpg"
                } else {
                    finalBytes = rawBytes
                    finalMimeType = mimeType
                    extension = when {
                        mimeType.contains("png") -> "png"
                        mimeType.contains("webp") -> "webp"
                        else -> "jpg"
                    }
                }
            }

            // Validasi batas ketat akhir <= 5 MB sebelum unggah ke Firebase Storage
            val sizeCheck = validateFinalUploadSize(finalBytes.size)
            if (sizeCheck.isFailure) {
                return@withContext Result.failure(sizeCheck.exceptionOrNull()!!)
            }

            val subFolder = if (mailType == EOfficeMailType.INCOMING) "incoming" else "outgoing"
            val safeId = mailId.trim()
                .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .ifBlank { "MAIL_${System.currentTimeMillis()}" }
                .take(64)
            val safeFileBase = rawName
                .substringBeforeLast('.')
                .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .ifBlank { "scan_surat" }
                .take(48)
            val storageFileName = "${safeId}_${safeFileBase}_${UUID.randomUUID().toString().take(6)}.$extension"

            val metadata = com.example.util.CleanSlateVersionStamp.run {
                StorageMetadata.Builder()
                    .setContentType(finalMimeType)
                    .setCustomMetadata("mailId", safeId)
                    .setCustomMetadata("mailType", mailType.name)
                    .setCustomMetadata("originalFileName", rawName.take(120))
                    .setCustomMetadata("archiveQuotaCapped5Mb", "true")
                    .withAppVersionCode()
                    .build()
            }

            Log.i(TAG, "Mengunggah $storageFileName (${finalBytes.size} bytes, $finalMimeType) ke Cloud Storage...")

            var uploadedDownloadUrl: String? = null
            var firebaseFailure: Throwable? = null

            // 1. Coba Firebase Storage (bucket default + fallback bucket legacy appspot.com jika 404)
            val candidateBuckets = buildFirebaseCandidateBuckets()
            for (bucketUrl in candidateBuckets) {
                try {
                    val storageInstance = if (bucketUrl.isBlank()) {
                        Firebase.storage
                    } else {
                        Firebase.storage(bucketUrl)
                    }.apply {
                        maxUploadRetryTimeMillis = 8_000L
                        maxOperationRetryTimeMillis = 8_000L
                    }
                    val storageRef = storageInstance.reference
                        .child(ROOT_FOLDER)
                        .child(subFolder)
                        .child(storageFileName)

                    storageRef.putBytes(finalBytes, metadata).await()
                    val candidateUrl = storageRef.downloadUrl.await().toString().trim()
                    if (candidateUrl.startsWith("https://", ignoreCase = true) ||
                        candidateUrl.startsWith("http://", ignoreCase = true)
                    ) {
                        uploadedDownloadUrl = candidateUrl
                        break
                    }
                } catch (fbErr: Throwable) {
                    firebaseFailure = fbErr
                    Log.w(
                        TAG,
                        "Unggah Firebase Storage (${bucketUrl.ifBlank { "default" }}) gagal: ${fbErr.message}"
                    )
                }
            }

            // 2. Fallback otomatis ke Supabase Storage (bucket `reports`) apabila bucket Firebase Storage
            // belum diaktifkan di Firebase Console (HTTP 404 / Object does not exist at location)
            if (uploadedDownloadUrl.isNullOrBlank()) {
                val sbConfigured = SupabaseClient.isConfigured() || SupabaseClient.ensureCloudConfigLoaded(context)
                if (sbConfigured) {
                    val sbPath = "$ROOT_FOLDER/$subFolder/$storageFileName"
                    val sbRes = SupabaseClient.uploadBinaryDocumentBytes(
                        bucket = SupabaseClient.BUCKET_REPORTS,
                        filePath = sbPath,
                        fileBytes = finalBytes,
                        mimeType = finalMimeType,
                        context = context
                    )
                    val sbUrl = sbRes.getOrNull()?.trim().orEmpty()
                    if (sbUrl.startsWith("https://", ignoreCase = true) ||
                        sbUrl.startsWith("http://", ignoreCase = true)
                    ) {
                        Log.i(TAG, "Fallback unggah E-Office/TTE ke Supabase Storage berhasil -> $sbUrl")
                        uploadedDownloadUrl = sbUrl
                    } else {
                        Log.w(TAG, "Fallback Supabase Storage E-Office/TTE gagal: ${sbRes.exceptionOrNull()?.message}")
                    }
                }
            }

            val finalRawUrl = uploadedDownloadUrl
            if (finalRawUrl.isNullOrBlank()) {
                val fbMsg = firebaseFailure?.localizedMessage ?: firebaseFailure?.javaClass?.simpleName ?: "Unknown error"
                val isBucketMissing = fbMsg.contains("Object does not exist", ignoreCase = true) ||
                    fbMsg.contains("404", ignoreCase = true) ||
                    fbMsg.contains("Not Found", ignoreCase = true)
                val friendlyMsg = if (isBucketMissing) {
                    "Bucket Firebase Storage belum diaktifkan di Firebase Console (Menu Build -> Storage -> Get Started) " +
                        "dan cadangan Supabase Storage belum dikonfigurasi. Aktifkan Firebase Storage beserta Rules " +
                        "(allow read, write: if request.auth != null;) lalu coba kirim TTE kembali."
                } else {
                    "Gagal mengunggah file ke Firebase Storage: $fbMsg"
                }
                return@withContext Result.failure(IllegalStateException(friendlyMsg, firebaseFailure))
            }

            val normalizedUrl = if (finalRawUrl.startsWith("http://", ignoreCase = true)) {
                "https://" + finalRawUrl.substring(7)
            } else {
                finalRawUrl
            }

            Result.success(
                EOfficeUploadedFile(
                    downloadUrl = normalizedUrl,
                    fileName = rawName,
                    mimeType = finalMimeType,
                    sizeBytes = finalBytes.size.toLong()
                )
            )
        } catch (t: IllegalArgumentException) {
            Log.w(TAG, "Validasi ukuran/format lampiran ditolak: ${t.message}")
            Result.failure(t)
        } catch (t: Throwable) {
            Log.e(TAG, "Gagal mengunggah lampiran E-Office: ${t.message}", t)
            Result.failure(
                IllegalStateException(
                    "Gagal mengunggah file ke Firebase Storage: ${t.localizedMessage ?: t.javaClass.simpleName}",
                    t
                )
            )
        }
    }

    /**
     * Mengunggah berkas SK Aktivasi SKPDB resmi yang difasilitasi oleh Sekretariat Daerah (Setda)
     * dalam format PDF atau foto/scan gambar (maks. 5 MB setelah kompresi otomatis).
     *
     * Menggunakan Storage Access Framework (`OpenDocument`) tanpa memerlukan izin penyimpanan luas.
     */
    suspend fun uploadSkpdbOfficialDocument(
        context: Context,
        uri: Uri,
        skNumber: String,
        commandId: String = "ics_active_mukomuko"
    ): Result<EOfficeUploadedFile> = withContext(Dispatchers.IO) {
        overrideSkpdbUploaderForTesting?.let { custom ->
            return@withContext custom(uri, skNumber, commandId)
        }

        if (!FirebaseStoragePhotoUploader.isNetworkOnline(context)) {
            return@withContext Result.failure(
                IllegalStateException("Perangkat sedang offline. Sambungkan internet untuk mengunggah file SK Resmi Setda.")
            )
        }

        val rawName = resolveDisplayName(context, uri)
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .trim()
            .ifBlank { "SK_SKPDB_Setda_${System.currentTimeMillis()}" }
            .take(160)
        val mimeType = resolveMimeType(context, uri, rawName)
        val isPdf = mimeType == "application/pdf" || rawName.endsWith(".pdf", ignoreCase = true)
        val isImage = mimeType.startsWith("image/")

        if (!isPdf && !isImage) {
            return@withContext Result.failure(
                IllegalArgumentException("Format file tidak didukung ($mimeType). Harap pilih file SK dalam format PDF atau Foto/Scan (JPG/PNG/WEBP).")
            )
        }

        try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = stream.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_RAW_READ_BYTES) {
                        throw IllegalArgumentException(
                            "Ukuran file mentah terlalu besar (> 15 MB). Harap pilih file scan/PDF SK yang lebih ringan (maks. 5 MB)."
                        )
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: return@withContext Result.failure(
                IllegalStateException("Gagal membaca file SK yang dipilih dari perangkat.")
            )

            if (rawBytes.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("File SK yang dipilih kosong (0 byte).")
                )
            }

            val finalBytes: ByteArray
            val finalMimeType: String
            val extension: String
            if (isPdf) {
                val compressedPdf = if (rawBytes.size > PDF_COMPRESS_THRESHOLD_BYTES) {
                    compressPdfForArchive(context, rawBytes)
                } else {
                    null
                }
                finalBytes = if (compressedPdf != null && compressedPdf.size < rawBytes.size) {
                    Log.i(
                        TAG,
                        "Kompresi PDF SK Setda: ${formatFileSizeLabel(rawBytes.size.toLong())} -> ${formatFileSizeLabel(compressedPdf.size.toLong())}"
                    )
                    compressedPdf
                } else {
                    rawBytes
                }
                finalMimeType = "application/pdf"
                extension = "pdf"
            } else {
                val compressedImg = compressImageForArchive(rawBytes)
                if (compressedImg != null && (compressedImg.size < rawBytes.size || rawBytes.size > MAX_UPLOAD_BYTES)) {
                    Log.i(
                        TAG,
                        "Kompresi Foto SK Setda: ${formatFileSizeLabel(rawBytes.size.toLong())} -> ${formatFileSizeLabel(compressedImg.size.toLong())}"
                    )
                    finalBytes = compressedImg
                    finalMimeType = "image/jpeg"
                    extension = "jpg"
                } else {
                    finalBytes = rawBytes
                    finalMimeType = mimeType
                    extension = when {
                        mimeType.contains("png") -> "png"
                        mimeType.contains("webp") -> "webp"
                        else -> "jpg"
                    }
                }
            }

            val sizeCheck = validateFinalUploadSize(finalBytes.size)
            if (sizeCheck.isFailure) {
                return@withContext Result.failure(sizeCheck.exceptionOrNull()!!)
            }

            val subFolder = "sk_skpdb_setda"
            val safeCmdId = commandId.trim()
                .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .ifBlank { "ics_active_mukomuko" }
                .take(48)
            val safeSkPart = skNumber.trim()
                .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .ifBlank { "SK_SKPDB" }
                .take(40)
            val storageFileName = "${safeCmdId}_${safeSkPart}_${UUID.randomUUID().toString().take(6)}.$extension"

            val metadata = com.example.util.CleanSlateVersionStamp.run {
                StorageMetadata.Builder()
                    .setContentType(finalMimeType)
                    .setCustomMetadata("commandId", safeCmdId)
                    .setCustomMetadata("skNumber", skNumber.trim().take(120))
                    .setCustomMetadata("documentSource", "SETDA_SK_SKPDB")
                    .setCustomMetadata("originalFileName", rawName.take(120))
                    .setCustomMetadata("archiveQuotaCapped5Mb", "true")
                    .withAppVersionCode()
                    .build()
            }

            Log.i(TAG, "Mengunggah SK Resmi Setda $storageFileName (${finalBytes.size} bytes, $finalMimeType)...")

            var uploadedDownloadUrl: String? = null
            var firebaseFailure: Throwable? = null

            val candidateBuckets = buildFirebaseCandidateBuckets()
            for (bucketUrl in candidateBuckets) {
                try {
                    val storageInstance = if (bucketUrl.isBlank()) {
                        Firebase.storage
                    } else {
                        Firebase.storage(bucketUrl)
                    }.apply {
                        maxUploadRetryTimeMillis = 8_000L
                        maxOperationRetryTimeMillis = 8_000L
                    }
                    val storageRef = storageInstance.reference
                        .child(ROOT_FOLDER)
                        .child(subFolder)
                        .child(storageFileName)

                    storageRef.putBytes(finalBytes, metadata).await()
                    val candidateUrl = storageRef.downloadUrl.await().toString().trim()
                    if (candidateUrl.startsWith("https://", ignoreCase = true) ||
                        candidateUrl.startsWith("http://", ignoreCase = true)
                    ) {
                        uploadedDownloadUrl = candidateUrl
                        break
                    }
                } catch (fbErr: Throwable) {
                    firebaseFailure = fbErr
                    Log.w(
                        TAG,
                        "Unggah SK Setda Firebase Storage (${bucketUrl.ifBlank { "default" }}) gagal: ${fbErr.message}"
                    )
                }
            }

            if (uploadedDownloadUrl.isNullOrBlank()) {
                val sbConfigured = SupabaseClient.isConfigured() || SupabaseClient.ensureCloudConfigLoaded(context)
                if (sbConfigured) {
                    val sbPath = "$ROOT_FOLDER/$subFolder/$storageFileName"
                    val sbRes = SupabaseClient.uploadBinaryDocumentBytes(
                        bucket = SupabaseClient.BUCKET_REPORTS,
                        filePath = sbPath,
                        fileBytes = finalBytes,
                        mimeType = finalMimeType,
                        context = context
                    )
                    val sbUrl = sbRes.getOrNull()?.trim().orEmpty()
                    if (sbUrl.startsWith("https://", ignoreCase = true) ||
                        sbUrl.startsWith("http://", ignoreCase = true)
                    ) {
                        Log.i(TAG, "Fallback unggah SK Setda ke Supabase Storage berhasil -> $sbUrl")
                        uploadedDownloadUrl = sbUrl
                    } else {
                        Log.w(TAG, "Fallback Supabase Storage SK Setda gagal: ${sbRes.exceptionOrNull()?.message}")
                    }
                }
            }

            val finalRawUrl = uploadedDownloadUrl
            if (finalRawUrl.isNullOrBlank()) {
                val fbMsg = firebaseFailure?.localizedMessage ?: firebaseFailure?.javaClass?.simpleName ?: "Unknown error"
                val isBucketMissing = fbMsg.contains("Object does not exist", ignoreCase = true) ||
                    fbMsg.contains("404", ignoreCase = true) ||
                    fbMsg.contains("Not Found", ignoreCase = true)
                val friendlyMsg = if (isBucketMissing) {
                    "Bucket Firebase Storage belum aktif di Firebase Console dan cadangan Supabase Storage belum dikonfigurasi. " +
                        "Aktifkan Firebase Storage lalu coba unggah kembali."
                } else {
                    "Gagal mengunggah file SK Resmi Setda: $fbMsg"
                }
                return@withContext Result.failure(IllegalStateException(friendlyMsg, firebaseFailure))
            }

            val normalizedUrl = if (finalRawUrl.startsWith("http://", ignoreCase = true)) {
                "https://" + finalRawUrl.substring(7)
            } else {
                finalRawUrl
            }

            Result.success(
                EOfficeUploadedFile(
                    downloadUrl = normalizedUrl,
                    fileName = rawName,
                    mimeType = finalMimeType,
                    sizeBytes = finalBytes.size.toLong()
                )
            )
        } catch (t: IllegalArgumentException) {
            Log.w(TAG, "Validasi file SK Setda ditolak: ${t.message}")
            Result.failure(t)
        } catch (t: Throwable) {
            Log.e(TAG, "Gagal mengunggah SK Resmi Setda: ${t.message}", t)
            Result.failure(
                IllegalStateException(
                    "Gagal mengunggah file SK Resmi Setda: ${t.localizedMessage ?: t.javaClass.simpleName}",
                    t
                )
            )
        }
    }

    internal fun buildFirebaseCandidateBuckets(): List<String> {
        val candidates = LinkedHashSet<String>()
        candidates.add("") // Bucket default dari google-services.json
        val projectId = runCatching {
            com.google.firebase.FirebaseApp.getInstance().options.projectId?.trim().orEmpty()
        }.getOrDefault("")
        val configuredBucket = runCatching {
            com.google.firebase.FirebaseApp.getInstance().options.storageBucket?.trim().orEmpty()
        }.getOrDefault("")
        if (projectId.isNotBlank()) {
            val appspotBucket = "$projectId.appspot.com"
            val firebasestorageBucket = "$projectId.firebasestorage.app"
            if (!configuredBucket.equals(appspotBucket, ignoreCase = true)) {
                candidates.add("gs://$appspotBucket")
            }
            if (!configuredBucket.equals(firebasestorageBucket, ignoreCase = true)) {
                candidates.add("gs://$firebasestorageBucket")
            }
        }
        return candidates.toList()
    }

    /**
     * Mengompresi gambar/foto surat secara adaptif untuk arsip:
     * - Menurunkan resolusi maksimal ke 1600px (lalu 1200px jika masih besar).
     * - Menurunkan kualitas JPEG bertahap hingga <= 800 KB (dan selalu <= 5 MB).
     */
    internal fun compressImageForArchive(
        rawBytes: ByteArray,
        targetBytes: Int = TARGET_IMAGE_BYTES,
        hardMaxBytes: Int = MAX_UPLOAD_BYTES
    ): ByteArray? {
        if (rawBytes.isEmpty()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            val maxDim = maxOf(srcW, srcH)
            var sampleSize = 1
            while (maxDim / (sampleSize * 2) >= 1600) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            var bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null

            // Pastikan dimensi terpanjang maksimal 1600px agar teks surat tetap tajam & ukuran kecil
            val longest = maxOf(bmp.width, bmp.height)
            if (longest > 1600) {
                val scale = 1600f / longest.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    bmp,
                    (bmp.width * scale).toInt().coerceAtLeast(1),
                    (bmp.height * scale).toInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== bmp) {
                    bmp.recycle()
                    bmp = scaled
                }
            }

            var bestBytes: ByteArray? = null
            for (quality in intArrayOf(80, 68, 56, 44, 34)) {
                val out = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val candidate = out.toByteArray()
                bestBytes = candidate
                if (candidate.size <= targetBytes) {
                    break
                }
            }

            // Fallback tahap 2 jika gambar beresolusi tinggi masih > hardMaxBytes (5 MB)
            if (bestBytes != null && bestBytes.size > hardMaxBytes) {
                val curLongest = maxOf(bmp.width, bmp.height)
                if (curLongest > 1080) {
                    val scale2 = 1080f / curLongest.toFloat()
                    val smaller = Bitmap.createScaledBitmap(
                        bmp,
                        (bmp.width * scale2).toInt().coerceAtLeast(1),
                        (bmp.height * scale2).toInt().coerceAtLeast(1),
                        true
                    )
                    if (smaller !== bmp) {
                        bmp.recycle()
                        bmp = smaller
                    }
                }
                for (quality in intArrayOf(50, 38, 28)) {
                    val out = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    val candidate = out.toByteArray()
                    bestBytes = candidate
                    if (candidate.size <= hardMaxBytes) break
                }
            }

            bmp.recycle()
            bestBytes
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Mengompresi PDF berukuran besar (> 5 MB) menjadi PDF arsip hemat ruang (<= 5 MB)
     * menggunakan Android native `PdfRenderer` + re-encode halaman JPEG ~150 DPI + `PdfDocument`.
     */
    private fun compressPdfForArchive(context: Context, rawBytes: ByteArray): ByteArray? {
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return null
        val isPdfHeader = rawBytes.size >= 4 &&
            rawBytes[0] == '%'.code.toByte() &&
            rawBytes[1] == 'P'.code.toByte() &&
            rawBytes[2] == 'D'.code.toByte() &&
            rawBytes[3] == 'F'.code.toByte()
        if (!isPdfHeader) return null

        val tempDir = File(context.cacheDir, "eoffice_pdf_compress").apply {
            if (!exists()) mkdirs()
        }
        val tempIn = File(tempDir, "in_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.pdf")
        return try {
            FileOutputStream(tempIn).use { it.write(rawBytes) }

            // Pass 1: Kualitas seimbang ~150 DPI (lebar 1240px untuk A4, JPEG 65) — tajam untuk arsip surat
            val pass1 = renderCompressedPdfFromFile(tempIn, maxRenderWidth = 1240, jpegQuality = 65)
            if (pass1 != null && pass1.size <= MAX_UPLOAD_BYTES) {
                return pass1
            }

            // Pass 2: Kompresi agresif untuk PDF banyak halaman (lebar 860px, JPEG 46)
            val pass2 = renderCompressedPdfFromFile(tempIn, maxRenderWidth = 860, jpegQuality = 46)
            if (pass2 != null && (pass1 == null || pass2.size < pass1.size)) {
                pass2
            } else {
                pass1
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Kompresi PDF otomatis dilewati: ${t.message}")
            null
        } finally {
            runCatching { tempIn.delete() }
        }
    }

    private fun renderCompressedPdfFromFile(
        sourceFile: File,
        maxRenderWidth: Int,
        jpegQuality: Int
    ): ByteArray? {
        val outPdf = PdfDocument()
        return try {
            ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount
                    if (count <= 0) return null
                    // Sesuaikan resolusi untuk dokumen banyak halaman agar tetap <= 5 MB
                    val effectiveWidth = when {
                        count >= 12 -> (maxRenderWidth * 0.65f).toInt().coerceAtLeast(480)
                        count >= 6 -> (maxRenderWidth * 0.80f).toInt().coerceAtLeast(580)
                        else -> maxRenderWidth
                    }
                    val effectiveQuality = if (count >= 8) (jpegQuality - 10).coerceAtLeast(32) else jpegQuality

                    for (i in 0 until count) {
                        renderer.openPage(i).use { srcPage ->
                            val pdfW = 595
                            val ratio = pdfW.toFloat() / srcPage.width.coerceAtLeast(1).toFloat()
                            val pdfH = (srcPage.height * ratio).toInt().coerceIn(420, 1200)

                            val renderW = effectiveWidth.coerceAtLeast(420)
                            val renderH = (srcPage.height * (renderW.toFloat() / srcPage.width.coerceAtLeast(1).toFloat()))
                                .toInt()
                                .coerceIn(320, 1800)

                            val rendered = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                            rendered.eraseColor(Color.WHITE)
                            srcPage.render(rendered, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            // Kompresi bitmap halaman via JPEG agar stream PDF hemat ruang
                            val jpegOut = ByteArrayOutputStream()
                            rendered.compress(Bitmap.CompressFormat.JPEG, effectiveQuality, jpegOut)
                            rendered.recycle()

                            val jpegBytes = jpegOut.toByteArray()
                            val compactBmp = BitmapFactory.decodeByteArray(
                                jpegBytes,
                                0,
                                jpegBytes.size,
                                BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                            ) ?: continue

                            val pageInfo = PdfDocument.PageInfo.Builder(pdfW, pdfH, i + 1).create()
                            val outPage = outPdf.startPage(pageInfo)
                            val canvas: Canvas = outPage.canvas
                            canvas.drawColor(Color.WHITE)
                            canvas.drawBitmap(
                                compactBmp,
                                null,
                                Rect(0, 0, pdfW, pdfH),
                                Paint(Paint.FILTER_BITMAP_FLAG)
                            )
                            compactBmp.recycle()
                            outPdf.finishPage(outPage)
                        }
                    }
                }
            }
            val bos = ByteArrayOutputStream()
            outPdf.writeTo(bos)
            bos.toByteArray().takeIf { it.size > 64 }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { outPdf.close() }
        }
    }
}
