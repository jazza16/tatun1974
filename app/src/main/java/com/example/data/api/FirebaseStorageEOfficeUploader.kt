package com.example.data.api

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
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
 * Bekerja dengan URI Android Storage Access Framework (`OpenDocument`) dan Photo Picker (`PickVisualMedia`)
 * tanpa memerlukan izin penyimpanan luas (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_*`).
 */
object FirebaseStorageEOfficeUploader {

    private const val TAG = "EOfficeStorageUploader"
    private const val ROOT_FOLDER = "e_office_mails"
    private const val MAX_FILE_BYTES = 10 * 1024 * 1024 // 10 MB

    @Volatile
    internal var overrideUploaderForTesting: (suspend (Uri, EOfficeMailType, String) -> Result<EOfficeUploadedFile>)? = null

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
                    if (total > MAX_FILE_BYTES) {
                        throw IllegalArgumentException("Ukuran file melebihi batas maksimal 10 MB.")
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

            // Compress large images into crisp JPEG for faster upload while preserving PDF raw bytes intact
            val finalBytes: ByteArray
            val finalMimeType: String
            val extension: String
            if (isPdf) {
                finalBytes = rawBytes
                finalMimeType = "application/pdf"
                extension = "pdf"
            } else {
                val compressed = compressImageIfNeeded(rawBytes)
                if (compressed != null) {
                    finalBytes = compressed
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

            val storageInstance = Firebase.storage.apply {
                maxUploadRetryTimeMillis = 12_000L
                maxOperationRetryTimeMillis = 12_000L
            }
            val storageRef = storageInstance.reference
                .child(ROOT_FOLDER)
                .child(subFolder)
                .child(storageFileName)

            val metadata = StorageMetadata.Builder()
                .setContentType(finalMimeType)
                .setCustomMetadata("mailId", safeId)
                .setCustomMetadata("mailType", mailType.name)
                .setCustomMetadata("originalFileName", rawName.take(120))
                .build()

            Log.i(TAG, "Mengunggah $storageFileName (${finalBytes.size} bytes, $finalMimeType) ke Firebase Storage...")
            storageRef.putBytes(finalBytes, metadata).await()
            val downloadUrl = storageRef.downloadUrl.await().toString().trim()

            if (!downloadUrl.startsWith("https://", ignoreCase = true) &&
                !downloadUrl.startsWith("http://", ignoreCase = true)
            ) {
                return@withContext Result.failure(
                    IllegalStateException("Download URL Firebase Storage tidak valid.")
                )
            }

            val normalizedUrl = if (downloadUrl.startsWith("http://", ignoreCase = true)) {
                "https://" + downloadUrl.substring(7)
            } else {
                downloadUrl
            }

            Result.success(
                EOfficeUploadedFile(
                    downloadUrl = normalizedUrl,
                    fileName = rawName,
                    mimeType = finalMimeType,
                    sizeBytes = finalBytes.size.toLong()
                )
            )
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

    private fun compressImageIfNeeded(rawBytes: ByteArray): ByteArray? {
        if (rawBytes.size <= 1_200_000) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > 2048) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
            bmp.recycle()
            out.toByteArray()
        } catch (_: Throwable) {
            null
        }
    }
}
