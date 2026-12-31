package com.example.data.api

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.local.AppDatabase
import com.example.data.local.EofficeArchiveCategories
import com.example.data.local.EofficeArchiveEntity
import com.example.data.local.EofficeArchiveStatus
import com.example.data.local.EofficeArchiveSyncStatus
import com.example.model.CitizenDisasterReport
import com.example.model.CitizenReporterTypes
import com.example.util.ArchiveCompressionHelper
import com.google.firebase.Firebase
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale

/**
 * Uploader & sinkronisasi offline-first untuk modul "Arsip Surat Laporan Warga Terkompresi".
 *
 * - Storage path file utama: `arsip_eoffice/{tahun}/{bulan}/{kecamatan}/{reportId}_{namaFile}`
 * - Storage path thumbnail:  `arsip_eoffice/{tahun}/{bulan}/{kecamatan}/thumbnail/{reportId}.jpg`
 * - Firestore collection:    `eoffice_archives` (`SetOptions.merge()`)
 * - Link balik laporan:      `citizen_disaster_reports/{reportId}` (`archiveId`, `archivedAt`)
 * - Offline-first:           simpan file & metadata lokal (`PENDING_RELAY`), lalu relay otomatis saat online.
 */
object ArchiveUploader {

    private const val TAG = "ArchiveUploader"
    private const val STORAGE_ROOT = "arsip_eoffice"
    private const val PERSISTENT_DIR = "pending_archives"
    private const val FIRESTORE_COLLECTION = "eoffice_archives"
    private const val REPORTS_COLLECTION = "citizen_disaster_reports"

    /**
     * RBAC Tulis/Verifikasi Arsip:
     * HANYA Operator, Logistik, Koord. Administrasi, Manajer, dan Kalaksa.
     */
    fun canWriteArchive(role: String?): Boolean {
        val clean = role?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (clean.isBlank()) return false
        if (clean.contains("warga") || clean.contains("tamu") || clean.contains("relawan")) return false
        return clean.contains("operator") ||
            clean.contains("logistik") ||
            clean.contains("koord") ||
            clean.contains("administrasi") ||
            clean.contains("manajer") ||
            clean.contains("kalak") ||
            clean.contains("kepala pelaksana") ||
            clean.contains("pengawas bpbd") ||
            clean.contains("admin")
    }

    /**
     * RBAC Hapus Arsip:
     * HANYA Manajer dan Kalaksa.
     */
    fun canDeleteArchive(role: String?): Boolean {
        val clean = role?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (clean.isBlank()) return false
        return clean.contains("manajer") ||
            clean.contains("kalak") ||
            clean.contains("kepala pelaksana")
    }

    sealed class ArchiveResult {
        data class Success(val entity: EofficeArchiveEntity, val syncedToCloud: Boolean) : ArchiveResult()
        data class Failure(val message: String) : ArchiveResult()
    }

    private fun ensurePersistentDir(context: Context): File {
        return File(context.applicationContext.filesDir, PERSISTENT_DIR).apply { mkdirs() }
    }

    private fun sanitizeSegment(raw: String, fallback: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
            .trim('_')
            .take(64)
        return cleaned.ifBlank { fallback }
    }

    private fun persistLocalCopy(context: Context, sourceFile: File, targetName: String): File {
        val dest = File(ensurePersistentDir(context), targetName)
        if (sourceFile.absolutePath == dest.absolutePath) return dest
        sourceFile.copyTo(dest, overwrite = true)
        return dest
    }

    /**
     * Mengambil file lampiran surat dari [CitizenDisasterReport] (antrean lokal atau unduh URL cloud),
     * melakukan kompresi + thumbnail, lalu menyimpan ke Room & mengunggah ke Storage + Firestore.
     */
    suspend fun archiveFromCitizenReport(
        context: Context,
        report: CitizenDisasterReport,
        officerName: String,
        officerRole: String,
        kategoriArsip: String? = null
    ): ArchiveResult = withContext(Dispatchers.IO) {
        if (!canWriteArchive(officerRole)) {
            return@withContext ArchiveResult.Failure(
                "Akses ditolak: hanya Operator, Logistik, Koord. Administrasi, Manajer, atau Kalaksa yang dapat mengarsipkan."
            )
        }

        val sourceUri = resolveSourceUriForReport(context, report)
            ?: return@withContext ArchiveResult.Failure(
                "Lampiran surat belum tersedia secara lokal maupun cloud untuk laporan ${report.id}."
            )

        val fileName = CitizenSuratStorageHelper.sanitizeFileName(
            report.dokumenSuratNama,
            report.dokumenSuratMime ?: "application/pdf"
        )
        val mime = CitizenSuratStorageHelper.normalizeMimeType(report.dokumenSuratMime, fileName)
            .ifBlank { "application/pdf" }

        val compressed = if (mime == "application/pdf") {
            ArchiveCompressionHelper.compressPdf(context, sourceUri)
        } else {
            ArchiveCompressionHelper.compressImage(context, sourceUri)
        } ?: return@withContext ArchiveResult.Failure("Gagal memproses & mengompresi file lampiran.")

        val thumbnail = ArchiveCompressionHelper.generateThumbnail(
            context = context,
            uri = sourceUri,
            mimeType = compressed.mimeType
        )

        val cal = Calendar.getInstance().apply {
            timeInMillis = report.tanggalSurat ?: report.timestamp
        }
        val tahun = cal.get(Calendar.YEAR)
        val bulan = cal.get(Calendar.MONTH) + 1
        val now = System.currentTimeMillis()
        val archiveId = report.archiveId?.takeIf { it.isNotBlank() }
            ?: "ARS-${tahun}${String.format(Locale.US, "%02d", bulan)}-${sanitizeSegment(report.id, now.toString())}"

        val meta = EofficeArchiveEntity(
            archiveId = archiveId,
            reportId = report.id,
            jenisPelapor = CitizenReporterTypes.normalize(report.jenisPelapor),
            asalInstansi = report.asalInstansi?.trim().orEmpty().ifBlank { report.reporterName },
            kecamatan = report.district.trim().ifBlank { "Mukomuko" },
            nomorSurat = report.nomorSurat?.trim().orEmpty().ifBlank { "NON-SURAT/${report.id.takeLast(6)}" },
            tanggalSurat = report.tanggalSurat ?: report.timestamp,
            perihalSurat = report.perihalSurat?.trim().orEmpty().ifBlank { report.additionalNotes.take(160) },
            kategoriArsip = EofficeArchiveCategories.normalize(
                kategoriArsip ?: ArchiveCompressionHelper.inferKategoriArsip(report.perihalSurat, report.disasterType)
            ),
            fileUrl = compressed.file.absolutePath,
            thumbnailUrl = thumbnail?.absolutePath.orEmpty(),
            fileSize = compressed.compressedSize,
            fileSizeOriginal = maxOf(compressed.originalSize, report.dokumenSuratSize ?: 0L),
            mimeType = compressed.mimeType,
            tahun = tahun,
            bulan = bulan,
            petugasVerifikasi = if (officerRole.isNotBlank()) "${officerName.trim()} (${officerRole.trim()})" else officerName.trim(),
            status = EofficeArchiveStatus.BARU,
            createdAt = now,
            syncStatus = EofficeArchiveSyncStatus.PENDING_RELAY
        )

        uploadArchive(
            context = context,
            reportId = report.id,
            file = compressed.file,
            thumbnail = thumbnail,
            meta = meta,
            fileNameHint = fileName
        )
    }

    /**
     * Mengunggah file arsip terkompresi + thumbnail ke Firebase Storage,
     * menyimpan metadata ke Firestore `eoffice_archives` (`SetOptions.merge()`),
     * dan memperbarui tautan `archiveId`/`archivedAt` pada `citizen_disaster_reports`.
     */
    suspend fun uploadArchive(
        context: Context,
        reportId: String,
        file: File,
        thumbnail: File?,
        meta: EofficeArchiveEntity,
        fileNameHint: String = file.name
    ): ArchiveResult = withContext(Dispatchers.IO) {
        val db = AppDatabase.getDatabase(context)
        val archiveDao = db.eofficeArchiveDao()
        val weatherDao = db.weatherDao()
        val now = System.currentTimeMillis()

        val safeReportId = sanitizeSegment(reportId, "REP_$now")
        val safeFileName = sanitizeSegment(fileNameHint, "arsip_${safeReportId}.pdf")
        val localFile = persistLocalCopy(context, file, "${meta.archiveId}_$safeFileName")
        val localThumb = thumbnail?.takeIf { it.exists() && it.length() > 0L }?.let {
            persistLocalCopy(context, it, "${meta.archiveId}_thumb.jpg")
        }

        // 1. Offline-first: simpan ke Room sebagai PENDING_RELAY terlebih dahulu
        val localEntity = meta.copy(
            fileUrl = localFile.absolutePath,
            thumbnailUrl = localThumb?.absolutePath.orEmpty(),
            fileSize = localFile.length(),
            syncStatus = EofficeArchiveSyncStatus.PENDING_RELAY
        )
        archiveDao.upsert(localEntity)
        weatherDao.updateArchiveLink(
            reportId = reportId,
            archiveId = localEntity.archiveId,
            archivedAt = now,
            now = now,
            isSynced = false
        )

        // 2. Jika offline, hentikan di sini (akan di-relay otomatis oleh WorkManager/ConnectivityManager)
        if (!FirebaseStoragePhotoUploader.isNetworkOnline(context)) {
            return@withContext ArchiveResult.Success(localEntity, syncedToCloud = false)
        }

        return@withContext try {
            val safeKecamatan = sanitizeSegment(localEntity.kecamatan, "Mukomuko")
            val bulanStr = String.format(Locale.US, "%02d", localEntity.bulan)
            val baseStorageFolder = "$STORAGE_ROOT/${localEntity.tahun}/$bulanStr/$safeKecamatan"
            val fileStoragePath = "$baseStorageFolder/${safeReportId}_$safeFileName"
            val thumbStoragePath = "$baseStorageFolder/thumbnail/$safeReportId.jpg"

            val storage = Firebase.storage.reference
            val fileMeta = com.example.util.CleanSlateVersionStamp.run {
                StorageMetadata.Builder()
                    .setContentType(localEntity.mimeType)
                    .setCustomMetadata("archiveId", localEntity.archiveId)
                    .setCustomMetadata("reportId", reportId)
                    .withAppVersionCode()
                    .build()
            }
            val fileRef = storage.child(fileStoragePath)
            fileRef.putFile(Uri.fromFile(localFile), fileMeta).await()
            val remoteFileUrl = fileRef.downloadUrl.await().toString()

            var remoteThumbUrl = ""
            if (localThumb != null && localThumb.exists()) {
                val thumbMeta = com.example.util.CleanSlateVersionStamp.run {
                    StorageMetadata.Builder()
                        .setContentType("image/jpeg")
                        .withAppVersionCode()
                        .build()
                }
                val thumbRef = storage.child(thumbStoragePath)
                thumbRef.putFile(Uri.fromFile(localThumb), thumbMeta).await()
                remoteThumbUrl = thumbRef.downloadUrl.await().toString()
            }

            val syncedEntity = localEntity.copy(
                fileUrl = remoteFileUrl,
                thumbnailUrl = remoteThumbUrl.ifBlank { localEntity.thumbnailUrl },
                syncStatus = EofficeArchiveSyncStatus.SYNCED
            )

            // 3. Simpan metadata ke Firestore eoffice_archives (SetOptions.merge)
            val firestore = com.example.data.local.SipagarFirestore.get()
            firestore.collection(FIRESTORE_COLLECTION)
                .document(syncedEntity.archiveId)
                .set(entityToFirestoreMap(syncedEntity), SetOptions.merge())
                .await()

            // 4. Update CitizenDisasterReport: archiveId, archivedAt
            firestore.collection(REPORTS_COLLECTION)
                .document(reportId)
                .set(
                    mapOf(
                        "archiveId" to syncedEntity.archiveId,
                        "archivedAt" to now,
                        "updatedAt" to now
                    ),
                    SetOptions.merge()
                )
                .await()

            archiveDao.upsert(syncedEntity)
            weatherDao.updateArchiveLink(
                reportId = reportId,
                archiveId = syncedEntity.archiveId,
                archivedAt = now,
                now = now,
                isSynced = true
            )

            ArchiveResult.Success(syncedEntity, syncedToCloud = true)
        } catch (e: Throwable) {
            Log.w(TAG, "Upload arsip ${localEntity.archiveId} tertunda (PENDING_RELAY): ${e.message}")
            ArchiveResult.Success(localEntity, syncedToCloud = false)
        }
    }

    /**
     * Tandai arsip sebagai DIVERIFIKASI (offline-first `PENDING_RELAY` -> Firestore merge).
     */
    suspend fun verifyArchive(
        context: Context,
        archiveId: String,
        officerName: String,
        officerRole: String
    ): ArchiveResult = withContext(Dispatchers.IO) {
        if (!canWriteArchive(officerRole)) {
            return@withContext ArchiveResult.Failure(
                "Akses ditolak: Anda tidak memiliki izin memverifikasi arsip E-Office."
            )
        }
        val dao = AppDatabase.getDatabase(context).eofficeArchiveDao()
        val existing = dao.getById(archiveId)
            ?: return@withContext ArchiveResult.Failure("Data arsip tidak ditemukan.")

        val verifierLabel = if (officerRole.isNotBlank()) "$officerName ($officerRole)" else officerName
        val updatedLocal = existing.copy(
            status = EofficeArchiveStatus.DIVERIFIKASI,
            petugasVerifikasi = verifierLabel,
            syncStatus = EofficeArchiveSyncStatus.PENDING_RELAY
        )
        dao.upsert(updatedLocal)

        if (!FirebaseStoragePhotoUploader.isNetworkOnline(context)) {
            return@withContext ArchiveResult.Success(updatedLocal, syncedToCloud = false)
        }

        return@withContext try {
            val firestore = com.example.data.local.SipagarFirestore.get()
            firestore.collection(FIRESTORE_COLLECTION)
                .document(archiveId)
                .set(
                    mapOf(
                        "status" to EofficeArchiveStatus.DIVERIFIKASI,
                        "petugasVerifikasi" to verifierLabel,
                        "syncStatus" to EofficeArchiveSyncStatus.SYNCED
                    ),
                    SetOptions.merge()
                )
                .await()
            val synced = updatedLocal.copy(syncStatus = EofficeArchiveSyncStatus.SYNCED)
            dao.upsert(synced)
            ArchiveResult.Success(synced, syncedToCloud = true)
        } catch (e: Throwable) {
            Log.w(TAG, "Verifikasi arsip $archiveId tertunda (PENDING_RELAY): ${e.message}")
            ArchiveResult.Success(updatedLocal, syncedToCloud = false)
        }
    }

    /**
     * Relay otomatis semua arsip berstatus `PENDING_RELAY` saat koneksi kembali tersedia.
     */
    suspend fun flushPendingArchives(context: Context): Int = withContext(Dispatchers.IO) {
        if (!FirebaseStoragePhotoUploader.isNetworkOnline(context)) return@withContext 0
        val db = AppDatabase.getDatabase(context)
        val dao = db.eofficeArchiveDao()
        val weatherDao = db.weatherDao()
        val pending = dao.getPendingRelay()
        if (pending.isEmpty()) return@withContext 0

        var syncedCount = 0
        val firestore = com.example.data.local.SipagarFirestore.get()
        val storage = Firebase.storage.reference

        for (item in pending) {
            try {
                var finalFileUrl = item.fileUrl
                var finalThumbUrl = item.thumbnailUrl

                if (finalFileUrl.startsWith("/")) {
                    val localFile = File(finalFileUrl)
                    if (localFile.exists() && localFile.length() > 0L) {
                        val safeKec = sanitizeSegment(item.kecamatan, "Mukomuko")
                        val bulanStr = String.format(Locale.US, "%02d", item.bulan)
                        val safeReport = sanitizeSegment(item.reportId, item.archiveId)
                        val path = "$STORAGE_ROOT/${item.tahun}/$bulanStr/$safeKec/${safeReport}_${sanitizeSegment(localFile.name, "arsip.pdf")}"
                        val ref = storage.child(path)
                        val meta = com.example.util.CleanSlateVersionStamp.run {
                            StorageMetadata.Builder().setContentType(item.mimeType).withAppVersionCode().build()
                        }
                        ref.putFile(Uri.fromFile(localFile), meta).await()
                        finalFileUrl = ref.downloadUrl.await().toString()
                    }
                }

                if (finalThumbUrl.startsWith("/")) {
                    val localThumb = File(finalThumbUrl)
                    if (localThumb.exists() && localThumb.length() > 0L) {
                        val safeKec = sanitizeSegment(item.kecamatan, "Mukomuko")
                        val bulanStr = String.format(Locale.US, "%02d", item.bulan)
                        val safeReport = sanitizeSegment(item.reportId, item.archiveId)
                        val tPath = "$STORAGE_ROOT/${item.tahun}/$bulanStr/$safeKec/thumbnail/$safeReport.jpg"
                        val tRef = storage.child(tPath)
                        val tMeta = com.example.util.CleanSlateVersionStamp.run {
                            StorageMetadata.Builder().setContentType("image/jpeg").withAppVersionCode().build()
                        }
                        tRef.putFile(Uri.fromFile(localThumb), tMeta).await()
                        finalThumbUrl = tRef.downloadUrl.await().toString()
                    }
                }

                val synced = item.copy(
                    fileUrl = finalFileUrl,
                    thumbnailUrl = finalThumbUrl,
                    syncStatus = EofficeArchiveSyncStatus.SYNCED
                )
                firestore.collection(FIRESTORE_COLLECTION)
                    .document(synced.archiveId)
                    .set(entityToFirestoreMap(synced), SetOptions.merge())
                    .await()

                val now = System.currentTimeMillis()
                firestore.collection(REPORTS_COLLECTION)
                    .document(synced.reportId)
                    .set(
                        mapOf(
                            "archiveId" to synced.archiveId,
                            "archivedAt" to synced.createdAt,
                            "updatedAt" to now
                        ),
                        SetOptions.merge()
                    )
                    .await()

                dao.upsert(synced)
                weatherDao.updateArchiveLink(
                    reportId = synced.reportId,
                    archiveId = synced.archiveId,
                    archivedAt = synced.createdAt,
                    now = now,
                    isSynced = true
                )
                syncedCount++
            } catch (e: Throwable) {
                Log.w(TAG, "Relay arsip ${item.archiveId} gagal sementara: ${e.message}")
            }
        }
        syncedCount
    }

    private fun resolveSourceUriForReport(context: Context, report: CitizenDisasterReport): Uri? {
        // 1. Cek antrean lokal surat yang belum terunggah
        val pending = CitizenSuratStorageHelper.getPendingUploadForReport(context, report.id)
        if (pending != null) {
            val f = File(pending.localPath)
            if (f.exists() && f.length() > 0L) return Uri.fromFile(f)
        }
        // 2. Unduh dari dokumenSuratUrl ke file temp lokal jika HTTPS
        val remoteUrl = report.dokumenSuratUrl?.trim().orEmpty()
        if (remoteUrl.startsWith("https://", ignoreCase = true) || remoteUrl.startsWith("http://", ignoreCase = true)) {
            return downloadRemoteToTempUri(context, remoteUrl, report.dokumenSuratNama ?: "surat_${report.id}.pdf")
        }
        // 3. Fallback jika masih berbentuk path lokal
        if (remoteUrl.startsWith("/")) {
            val f = File(remoteUrl)
            if (f.exists() && f.length() > 0L) return Uri.fromFile(f)
        }
        return null
    }

    private fun downloadRemoteToTempUri(context: Context, urlString: String, fileName: String): Uri? {
        return try {
            val tempDir = File(context.applicationContext.cacheDir, "archive_temp").apply { mkdirs() }
            val ext = fileName.substringAfterLast('.', "pdf").take(5)
            val dest = File(tempDir, "dl_${System.currentTimeMillis()}.$ext")
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                requestMethod = "GET"
            }
            conn.inputStream.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                }
            }
            conn.disconnect()
            if (dest.exists() && dest.length() > 0L) Uri.fromFile(dest) else null
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mengunduh lampiran surat untuk diarsipkan: ${e.message}")
            null
        }
    }

    private fun entityToFirestoreMap(entity: EofficeArchiveEntity): Map<String, Any> = mapOf(
        "archiveId" to entity.archiveId,
        "reportId" to entity.reportId,
        "jenisPelapor" to entity.jenisPelapor,
        "asalInstansi" to entity.asalInstansi,
        "kecamatan" to entity.kecamatan,
        "nomorSurat" to entity.nomorSurat,
        "tanggalSurat" to entity.tanggalSurat,
        "perihalSurat" to entity.perihalSurat,
        "kategoriArsip" to entity.kategoriArsip,
        "fileUrl" to entity.fileUrl,
        "thumbnailUrl" to entity.thumbnailUrl,
        "fileSize" to entity.fileSize,
        "fileSizeOriginal" to entity.fileSizeOriginal,
        "mimeType" to entity.mimeType,
        "tahun" to entity.tahun,
        "bulan" to entity.bulan,
        "petugasVerifikasi" to entity.petugasVerifikasi,
        "status" to entity.status,
        "createdAt" to entity.createdAt,
        "syncStatus" to entity.syncStatus
    )

    fun openArchiveFile(context: Context, entity: EofficeArchiveEntity) {
        val target = entity.fileUrl.trim()
        if (target.isBlank()) {
            Toast.makeText(context, "File arsip belum tersedia.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = if (target.startsWith("/")) {
                val file = File(target)
                if (!file.exists()) {
                    Toast.makeText(context, "File arsip lokal tidak ditemukan.", Toast.LENGTH_SHORT).show()
                    return
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, entity.mimeType.ifBlank { "application/pdf" })
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(Uri.parse(target), entity.mimeType.ifBlank { "application/pdf" })
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Tidak ada aplikasi penampil untuk membuka file ini.", Toast.LENGTH_LONG).show()
        }
    }

    fun downloadArchiveFile(context: Context, entity: EofficeArchiveEntity) {
        val target = entity.fileUrl.trim()
        val ext = if (entity.mimeType.contains("pdf", ignoreCase = true)) "pdf" else "jpg"
        val safeName = sanitizeSegment("${entity.archiveId}_${entity.nomorSurat}", "arsip_${entity.archiveId}") + ".$ext"
        if (target.startsWith("https://", ignoreCase = true) || target.startsWith("http://", ignoreCase = true)) {
            runCatching {
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val req = DownloadManager.Request(Uri.parse(target))
                    .setTitle(safeName)
                    .setDescription("Mengunduh arsip surat E-Office BPBD Mukomuko...")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
                    .setMimeType(entity.mimeType)
                dm.enqueue(req)
                Toast.makeText(context, "Mengunduh $safeName ke folder Downloads...", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Gagal memulai unduhan: ${it.message}", Toast.LENGTH_LONG).show()
            }
        } else {
            openArchiveFile(context, entity)
        }
    }
}
