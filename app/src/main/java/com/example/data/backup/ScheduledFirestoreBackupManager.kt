package com.example.data.backup

import android.content.Context
import com.example.util.setWithVersion
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.data.api.FirebaseStoragePhotoUploader
import com.example.data.api.SupabaseClient
import com.example.data.local.AppDatabase
import com.example.data.local.OfficerAuthManager
import com.example.training.SandboxTrainingManager
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPOutputStream

enum class ScheduledBackupFrequency(val labelId: String) {
    WEEKLY("Mingguan (Minggu 02:00 WIB)"),
    MONTHLY("Bulanan (Tgl 1 03:00 WIB)"),
    MANUAL("Manual On-Demand")
}

@Keep
@IgnoreExtraProperties
data class BackupScheduleConfig(
    val weeklyEnabled: Boolean = true,
    val monthlyEnabled: Boolean = true,
    val clientAutoSyncEnabled: Boolean = true,
    val bucketName: String = ScheduledFirestoreBackupManager.DEFAULT_BUCKET_NAME,
    val databaseId: String = "",
    val lastWeeklyBackupAt: Long = 0L,
    val lastMonthlyBackupAt: Long = 0L,
    val lastServerExportAt: Long = 0L,
    val lastBackupStatus: String = "BELUM_PERNAH",
    val lastBackupUri: String = "",
    val lastBackupDetail: String = "",
    val updatedByUid: String = "",
    val updatedByName: String = "",
    val updatedAt: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class ScheduledBackupLogEntry(
    val backupId: String = "",
    val ownerUid: String = "",
    val frequency: String = "MANUAL",
    val mode: String = "CLIENT_MANUAL_STORAGE",
    val status: String = "SUCCESS",
    val databaseId: String = "",
    val bucketName: String = "",
    val storagePath: String = "",
    val downloadUrl: String = "",
    val officerName: String = "",
    val officerNip: String = "",
    val documentCount: Int = 0,
    val sizeBytes: Long = 0L,
    val createdAt: Long = 0L,
    val detail: String = ""
)

/**
 * Manajer Backup Otomatis Terjadwal (Mingguan & Bulanan) Firestore -> Cloud Storage.
 *
 * Mengelola:
 * 1. Sinkronisasi preferensi jadwal (`app_settings/backup_schedule` + SharedPreferences lokal).
 * 2. Ekspor koleksi inti Firestore database bernama (`R.string.firestore_database_id`) + snapshot Room
 *    menjadi bundel terkompresi `.json.gz` dan pengunggahan ke Cloud Storage (`scheduled_backups/...`).
 * 3. Pencatatan log audit aman (`scheduled_backup_logs`) dengan kepemilikan `ownerUid` terautentikasi Google.
 * 4. Pemanggilan fungsi Cloud Function onCall (`triggerScheduledFirestoreBackup`) di `asia-southeast2`.
 */
object ScheduledFirestoreBackupManager {

    private const val TAG = "ScheduledBackupMgr"
    private const val PREFS_NAME = "sipagar_scheduled_backup_prefs"
    private const val KEY_WEEKLY_ENABLED = "weekly_enabled"
    private const val KEY_MONTHLY_ENABLED = "monthly_enabled"
    private const val KEY_CLIENT_AUTO_ENABLED = "client_auto_enabled"
    private const val KEY_LAST_WEEKLY_AT = "last_weekly_at"
    private const val KEY_LAST_MONTHLY_AT = "last_monthly_at"
    private const val KEY_LAST_SERVER_AT = "last_server_at"
    private const val KEY_LAST_STATUS = "last_status"
    private const val KEY_LAST_URI = "last_uri"
    private const val KEY_LAST_DETAIL = "last_detail"

    const val COLLECTION_APP_SETTINGS = "app_settings"
    const val DOC_BACKUP_SCHEDULE = "backup_schedule"
    const val COLLECTION_SCHEDULED_BACKUP_LOGS = "scheduled_backup_logs"
    const val DEFAULT_BUCKET_NAME = "jazzakallah.firebasestorage.app"
    const val CLOUD_FUNCTION_REGION = "asia-southeast2"
    const val CLOUD_FUNCTION_TRIGGER_NAME = "triggerScheduledFirestoreBackup"

    private val BACKUP_COLLECTIONS = listOf(
        "admin_access_audit_logs",
        "app_settings",
        "blocked_citizen_reporters",
        "bpbd_volunteers",
        "citizen_disaster_reports",
        "community_drill_logs",
        "community_reports",
        "dapur_umum_logs",
        "destana_assessments",
        "device_login_activities",
        "device_security_failures",
        "device_security_sessions",
        "dibi_export_audit_logs",
        "digital_signatures",
        "disability_aid_needs",
        "donations",
        "emergency_budget_expenses",
        "emergency_budget_plans",
        "emergency_status_cycle_logs",
        "eoffice_archives",
        "ews_reading_history",
        "ews_sensors",
        "external_bko_logs",
        "external_cluster_accounts",
        "external_cluster_tasks",
        "fcm_audit_logs",
        "fcm_notification_requests",
        "fcm_tokens",
        "field_doc_audit_logs",
        "field_doc_report_links",
        "field_documentations",
        "gbv_protection_reports",
        "huntap_relocation_units",
        "huntara_units",
        "incident_commands",
        "incoming_mails",
        "jitupasna_damage",
        "jitupasna_damage_records",
        "jitupasna_loss",
        "jitupasna_loss_records",
        "ksb_spab_units",
        "livelihood_assets",
        "livestock_feed_distributions",
        "livestock_shelters",
        "mesh_chat_messages",
        "missing_person_rfl_dvi_records",
        "officers",
        "outgoing_mails",
        "patient_referrals",
        "preparedness_education_messages",
        "psychosocial_logs",
        "pusdalops_shifts",
        "r3p_program_items",
        "road_block_reports",
        "sar_search_grids",
        "scheduled_backup_logs",
        "shelter_health_daily",
        "shelter_medicine_stock",
        "shift_audit_logs",
        "shift_checklists",
        "signature_requests",
        "sla_delegation_mandates",
        "sla_delegation_standby",
        "tactical_mesh_relay_packets",
        "trc_asset_logs",
        "trc_assets",
        "trc_mesh_messages",
        "vulnerable_evac_priorities",
        "wash_posko_daily"
    )

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private fun getNamedDatabaseId(context: Context): String {
        return runCatching { context.getString(R.string.firestore_database_id).trim() }
            .getOrDefault("")
            .ifBlank { "ai-studio-android-cuacamuk-a1e6cb6f-11e7-41ba-90f4-82c9adb67961" }
    }

    private fun getNamedFirestore(context: Context): FirebaseFirestore {
        return FirebaseFirestore.getInstance(getNamedDatabaseId(context))
    }

    fun loadLocalConfig(context: Context): BackupScheduleConfig {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val bucket = resolveConfiguredBucket()
        return BackupScheduleConfig(
            weeklyEnabled = prefs.getBoolean(KEY_WEEKLY_ENABLED, true),
            monthlyEnabled = prefs.getBoolean(KEY_MONTHLY_ENABLED, true),
            clientAutoSyncEnabled = prefs.getBoolean(KEY_CLIENT_AUTO_ENABLED, true),
            bucketName = bucket,
            databaseId = getNamedDatabaseId(context),
            lastWeeklyBackupAt = prefs.getLong(KEY_LAST_WEEKLY_AT, 0L),
            lastMonthlyBackupAt = prefs.getLong(KEY_LAST_MONTHLY_AT, 0L),
            lastServerExportAt = prefs.getLong(KEY_LAST_SERVER_AT, 0L),
            lastBackupStatus = prefs.getString(KEY_LAST_STATUS, "TERJADWAL_SIAP") ?: "TERJADWAL_SIAP",
            lastBackupUri = prefs.getString(KEY_LAST_URI, "") ?: "",
            lastBackupDetail = prefs.getString(KEY_LAST_DETAIL, "") ?: ""
        )
    }

    private fun saveLocalConfig(context: Context, config: BackupScheduleConfig) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_WEEKLY_ENABLED, config.weeklyEnabled)
            .putBoolean(KEY_MONTHLY_ENABLED, config.monthlyEnabled)
            .putBoolean(KEY_CLIENT_AUTO_ENABLED, config.clientAutoSyncEnabled)
            .putLong(KEY_LAST_WEEKLY_AT, config.lastWeeklyBackupAt)
            .putLong(KEY_LAST_MONTHLY_AT, config.lastMonthlyBackupAt)
            .putLong(KEY_LAST_SERVER_AT, config.lastServerExportAt)
            .putString(KEY_LAST_STATUS, config.lastBackupStatus)
            .putString(KEY_LAST_URI, config.lastBackupUri)
            .putString(KEY_LAST_DETAIL, config.lastBackupDetail)
            .apply()
    }

    suspend fun syncScheduleConfigFromCloud(context: Context): Result<BackupScheduleConfig> =
        withContext(Dispatchers.IO) {
            val local = loadLocalConfig(context)
            val user = Firebase.auth.currentUser
            if (user == null || SandboxTrainingManager.isSandboxModeActive()) {
                return@withContext Result.success(local)
            }
            return@withContext try {
                val snap = getNamedFirestore(context)
                    .collection(COLLECTION_APP_SETTINGS)
                    .document(DOC_BACKUP_SCHEDULE)
                    .get(Source.DEFAULT)
                    .await()

                if (!snap.exists()) {
                    Result.success(local)
                } else {
                    val data = snap.data.orEmpty()
                    val merged = BackupScheduleConfig(
                        weeklyEnabled = data["weeklyEnabled"] as? Boolean ?: local.weeklyEnabled,
                        monthlyEnabled = data["monthlyEnabled"] as? Boolean ?: local.monthlyEnabled,
                        clientAutoSyncEnabled = data["clientAutoSyncEnabled"] as? Boolean ?: local.clientAutoSyncEnabled,
                        bucketName = (data["bucketName"] as? String)?.takeIf { it.isNotBlank() } ?: local.bucketName,
                        databaseId = (data["databaseId"] as? String)?.takeIf { it.isNotBlank() } ?: local.databaseId,
                        lastWeeklyBackupAt = maxOf(local.lastWeeklyBackupAt, (data["lastWeeklyBackupAt"] as? Number)?.toLong() ?: 0L),
                        lastMonthlyBackupAt = maxOf(local.lastMonthlyBackupAt, (data["lastMonthlyBackupAt"] as? Number)?.toLong() ?: 0L),
                        lastServerExportAt = maxOf(local.lastServerExportAt, (data["lastServerExportAt"] as? Number)?.toLong() ?: 0L),
                        lastBackupStatus = (data["lastBackupStatus"] as? String)?.takeIf { it.isNotBlank() } ?: local.lastBackupStatus,
                        lastBackupUri = (data["lastBackupUri"] as? String)?.takeIf { it.isNotBlank() } ?: local.lastBackupUri,
                        lastBackupDetail = (data["lastBackupDetail"] as? String)?.takeIf { it.isNotBlank() } ?: local.lastBackupDetail,
                        updatedByUid = data["updatedByUid"] as? String ?: "",
                        updatedByName = data["updatedByName"] as? String ?: "",
                        updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0L
                    )
                    saveLocalConfig(context, merged)
                    Result.success(merged)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal memuat konfigurasi jadwal backup cloud: ${e.message}")
                Result.success(local)
            }
        }

    suspend fun updateScheduleSettings(
        context: Context,
        weeklyEnabled: Boolean,
        monthlyEnabled: Boolean,
        clientAutoSyncEnabled: Boolean
    ): Result<BackupScheduleConfig> = withContext(Dispatchers.IO) {
        val current = loadLocalConfig(context)
        val officerAuth = OfficerAuthManager(context)
        val now = System.currentTimeMillis()
        val user = Firebase.auth.currentUser

        val updatedLocal = current.copy(
            weeklyEnabled = weeklyEnabled,
            monthlyEnabled = monthlyEnabled,
            clientAutoSyncEnabled = clientAutoSyncEnabled,
            updatedByUid = user?.uid.orEmpty(),
            updatedByName = officerAuth.getOfficerName().ifBlank { "Admin Pusdalops" },
            updatedAt = now
        )
        saveLocalConfig(context, updatedLocal)

        if (user == null) {
            return@withContext Result.success(updatedLocal)
        }
        if (SandboxTrainingManager.isSandboxModeActive()) {
            return@withContext Result.failure(
                IllegalStateException("Mode Latihan (Sandbox) aktif. Perubahan jadwal cloud diblokir.")
            )
        }

        return@withContext try {
            val payload = buildScheduleFirestoreMap(updatedLocal, user.uid)
            getNamedFirestore(context)
                .collection(COLLECTION_APP_SETTINGS)
                .document(DOC_BACKUP_SCHEDULE)
                .set(payload, SetOptions.merge())
                .await()
            Result.success(updatedLocal)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menyimpan jadwal backup ke Firestore: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Mengekspor seluruh koleksi operasional Firestore bernama & snapshot Room ke berkas `.json.gz`
     * lalu mengunggahnya ke Cloud Storage (`scheduled_backups/<frekuensi>/<YYYY-MM>/...`) dan
     * mencatat log audit ke `scheduled_backup_logs`.
     */
    suspend fun executeClientBackupToCloudStorage(
        context: Context,
        frequency: ScheduledBackupFrequency,
        mode: String = "CLIENT_MANUAL_STORAGE"
    ): Result<ScheduledBackupLogEntry> = withContext(Dispatchers.IO) {
        if (SandboxTrainingManager.isSandboxModeActive()) {
            return@withContext Result.failure(
                IllegalStateException("Mode Latihan (Sandbox) aktif. Backup otomatis tidak dijalankan pada mode latihan.")
            )
        }
        val currentUser = Firebase.auth.currentUser
            ?: return@withContext Result.failure(
                IllegalStateException("Autentikasi Google Sign-In diperlukan untuk mengekspor backup ke Cloud Storage.")
            )
        if (!FirebaseStoragePhotoUploader.isNetworkOnline(context)) {
            return@withContext Result.failure(
                IllegalStateException("Perangkat sedang offline. Backup otomatis akan dicoba ulang saat internet tersambung.")
            )
        }

        val uid = currentUser.uid
        val officerAuth = OfficerAuthManager(context)
        val officerName = officerAuth.getOfficerName().ifBlank { currentUser.displayName ?: "Admin Pusdalops" }
        val officerNip = officerAuth.getOfficerBadgeId().ifBlank { "GOOGLE-ADMIN" }
        val dbId = getNamedDatabaseId(context)
        val bucketName = resolveConfiguredBucket()
        val nowMs = System.currentTimeMillis()
        val (monthFolder, stamp) = formatJakartaStamp(nowMs)
        val freqLower = frequency.name.lowercase(Locale.ROOT)
        val backupId = "bk_${freqLower}_${stamp}_${uid.take(6)}"
        val storagePath = "scheduled_backups/$freqLower/$monthFolder/$backupId.json.gz"

        return@withContext try {
            val db = getNamedFirestore(context)
            val collectionsJson = JSONObject()
            var totalDocCount = 0

            for (colName in BACKUP_COLLECTIONS) {
                try {
                    val snap = db.collection(colName).get(Source.SERVER).await()
                    val arr = JSONArray()
                    for (doc in snap.documents) {
                        val row = JSONObject()
                        row.put("id", doc.id)
                        row.put("data", JSONObject(doc.data.orEmpty()))
                        arr.put(row)
                    }
                    collectionsJson.put(colName, arr)
                    totalDocCount += snap.size()
                } catch (colEx: Exception) {
                    Log.w(TAG, "Koleksi $colName dilewati saat backup klien: ${colEx.message}")
                    collectionsJson.put(colName, JSONArray())
                }
            }

            // Sertakan ringkasan & tabel lokal Room SQLite agar arsip lengkap
            val roomJson = collectRoomSnapshotJson(context)
            val bundleJson = JSONObject().apply {
                put("schema", "SIPAGAR_KITA_SCHEDULED_BACKUP_V1")
                put("backupId", backupId)
                put("databaseId", dbId)
                put("frequency", frequency.name)
                put("mode", mode)
                put("exportedAtMs", nowMs)
                put("exportedByUid", uid)
                put("officerName", officerName)
                put("officerNip", officerNip)
                put("totalFirestoreDocuments", totalDocCount)
                put("firestoreCollections", collectionsJson)
                put("roomLocalSnapshot", roomJson)
            }

            val rawJsonBytes = bundleJson.toString().toByteArray(Charsets.UTF_8)
            val gzipBytes = gzipBytes(rawJsonBytes)

            val uploadOutcome = uploadGzipArchiveToStorage(
                context = context,
                bucketName = bucketName,
                storagePath = storagePath,
                gzipBytes = gzipBytes,
                backupId = backupId,
                frequency = frequency.name,
                dbId = dbId,
                totalDocs = totalDocCount
            )

            val finalUri = uploadOutcome.first
            val finalDownloadUrl = uploadOutcome.second
            val detailMsg = "Arsip $totalDocCount dokumen (${gzipBytes.size / 1024} KB terkompresi) tersimpan di $finalUri."

            val logEntry = ScheduledBackupLogEntry(
                backupId = backupId,
                ownerUid = uid,
                frequency = frequency.name,
                mode = mode,
                status = "SUCCESS",
                databaseId = dbId,
                bucketName = bucketName,
                storagePath = storagePath,
                downloadUrl = finalDownloadUrl,
                officerName = officerName.take(140),
                officerNip = officerNip.take(64),
                documentCount = totalDocCount,
                sizeBytes = gzipBytes.size.toLong(),
                createdAt = nowMs,
                detail = detailMsg.take(950)
            )

            val logMap = buildBackupLogFirestoreMap(logEntry)
            db.collection(COLLECTION_SCHEDULED_BACKUP_LOGS)
                .document(backupId)
                .setWithVersion(logMap)
                .await()

            val currentConfig = loadLocalConfig(context)
            val nextConfig = currentConfig.copy(
                lastWeeklyBackupAt = if (frequency == ScheduledBackupFrequency.WEEKLY) nowMs else currentConfig.lastWeeklyBackupAt,
                lastMonthlyBackupAt = if (frequency == ScheduledBackupFrequency.MONTHLY) nowMs else currentConfig.lastMonthlyBackupAt,
                lastBackupStatus = "SUCCESS",
                lastBackupUri = finalUri,
                lastBackupDetail = detailMsg.take(500),
                updatedByUid = uid,
                updatedByName = officerName.take(140),
                updatedAt = nowMs
            )
            saveLocalConfig(context, nextConfig)

            db.collection(COLLECTION_APP_SETTINGS)
                .document(DOC_BACKUP_SCHEDULE)
                .set(buildScheduleFirestoreMap(nextConfig, uid), SetOptions.merge())
                .await()

            Result.success(logEntry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Backup otomatis gagal: ${e.message}", e)
            val currentConfig = loadLocalConfig(context)
            saveLocalConfig(
                context,
                currentConfig.copy(
                    lastBackupStatus = "FAILED",
                    lastBackupDetail = (e.localizedMessage ?: "Gagal ekspor backup").take(450),
                    updatedAt = nowMs
                )
            )
            Result.failure(e)
        }
    }

    /**
     * Memanggil HTTPS Callable Cloud Function `triggerScheduledFirestoreBackup` di `asia-southeast2`
     * menggunakan token ID Firebase Auth agar Admin dapat memverifikasi ekspor Managed Firestore server-side.
     */
    suspend fun triggerCloudFunctionBackup(
        context: Context,
        frequency: ScheduledBackupFrequency
    ): Result<String> = withContext(Dispatchers.IO) {
        if (SandboxTrainingManager.isSandboxModeActive()) {
            return@withContext Result.failure(
                IllegalStateException("Mode Latihan aktif. Eksekusi Cloud Function produksi diblokir.")
            )
        }
        val user = Firebase.auth.currentUser
            ?: return@withContext Result.failure(
                IllegalStateException("Login Google diperlukan untuk memanggil Cloud Function backup.")
            )
        val projectId = runCatching {
            FirebaseApp.getInstance().options.projectId?.trim().orEmpty()
        }.getOrDefault("").ifBlank { "jazzakallah" }

        return@withContext try {
            val tokenResult = user.getIdToken(false).await()
            val idToken = tokenResult.token
                ?: return@withContext Result.failure(IllegalStateException("Token autentikasi Google kosong."))
            val officerAuth = OfficerAuthManager(context)
            val bodyJson = JSONObject().put(
                "data",
                JSONObject()
                    .put("frequency", frequency.name)
                    .put("officerName", officerAuth.getOfficerName().ifBlank { user.displayName ?: "Admin Pusdalops" })
                    .put("officerNip", officerAuth.getOfficerBadgeId().ifBlank { "ADMIN-APP" })
            )
            val url = "https://$CLOUD_FUNCTION_REGION-$projectId.cloudfunctions.net/$CLOUD_FUNCTION_TRIGGER_NAME"
            val request = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $idToken")
                .addHeader("Content-Type", "application/json; charset=utf-8")
                .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (response.code == 404) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Cloud Function $CLOUD_FUNCTION_TRIGGER_NAME belum di-deploy ke Firebase ($CLOUD_FUNCTION_REGION). " +
                                "Jalankan 'firebase deploy --only functions' (memerlukan paket Blaze)."
                        )
                    )
                }
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Cloud Function merespons HTTP ${response.code}: ${rawBody.take(220)}")
                    )
                }
                val parsed = runCatching { JSONObject(rawBody).optJSONObject("result") }.getOrNull()
                val detail = parsed?.optString("detail").orEmpty().ifBlank {
                    "Ekspor Firestore Managed via Cloud Function berhasil dipicu ($url)."
                }
                val bucketUri = parsed?.optString("bucketUri").orEmpty()
                val current = loadLocalConfig(context)
                val now = System.currentTimeMillis()
                saveLocalConfig(
                    context,
                    current.copy(
                        lastServerExportAt = now,
                        lastBackupStatus = parsed?.optString("status")?.ifBlank { "SUCCESS" } ?: "SUCCESS",
                        lastBackupUri = bucketUri.ifBlank { current.lastBackupUri },
                        lastBackupDetail = detail.take(500),
                        updatedAt = now
                    )
                )
                Result.success(detail)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchRecentBackupLogs(context: Context, limitCount: Int = 10): List<ScheduledBackupLogEntry> =
        withContext(Dispatchers.IO) {
            val uid = Firebase.auth.currentUser?.uid ?: return@withContext emptyList()
            return@withContext try {
                val snap = getNamedFirestore(context)
                    .collection(COLLECTION_SCHEDULED_BACKUP_LOGS)
                    .whereEqualTo("ownerUid", uid)
                    .get(Source.DEFAULT)
                    .await()

                snap.documents.mapNotNull { doc ->
                    val d = doc.data ?: return@mapNotNull null
                    ScheduledBackupLogEntry(
                        backupId = d["backupId"] as? String ?: doc.id,
                        ownerUid = d["ownerUid"] as? String ?: "",
                        frequency = d["frequency"] as? String ?: "MANUAL",
                        mode = d["mode"] as? String ?: "CLIENT_MANUAL_STORAGE",
                        status = d["status"] as? String ?: "SUCCESS",
                        databaseId = d["databaseId"] as? String ?: "",
                        bucketName = d["bucketName"] as? String ?: "",
                        storagePath = d["storagePath"] as? String ?: "",
                        downloadUrl = d["downloadUrl"] as? String ?: "",
                        officerName = d["officerName"] as? String ?: "",
                        officerNip = d["officerNip"] as? String ?: "",
                        documentCount = (d["documentCount"] as? Number)?.toInt() ?: 0,
                        sizeBytes = (d["sizeBytes"] as? Number)?.toLong() ?: 0L,
                        createdAt = (d["createdAt"] as? Number)?.toLong() ?: 0L,
                        detail = d["detail"] as? String ?: ""
                    )
                }.sortedByDescending { it.createdAt }.take(limitCount)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal memuat riwayat scheduled_backup_logs: ${e.message}")
                emptyList()
            }
        }

    private suspend fun collectRoomSnapshotJson(context: Context): JSONObject {
        val roomDb = AppDatabase.getInstance(context)
        val reportsCount = runCatching { roomDb.weatherDao().getAllCitizenDisasterReportsSync().size }.getOrDefault(0)
        val personnelCount = runCatching { roomDb.personnelDao().getAllPersonnelList().size }.getOrDefault(0)
        val laporanHarianCount = runCatching { roomDb.laporanHarianDao().getAllLaporanHarianSync().size }.getOrDefault(0)
        val meshPendingCount = runCatching { roomDb.tacticalMeshPacketDao().getPendingRelayPackets().size }.getOrDefault(0)
        val shelterHealthPendingCount = runCatching { roomDb.poskoHealthDao().getPendingHealthDaily().size }.getOrDefault(0)

        return JSONObject().apply {
            put("citizenDisasterReportsCount", reportsCount)
            put("personnelCount", personnelCount)
            put("laporanHarianCount", laporanHarianCount)
            put("tacticalMeshPendingCount", meshPendingCount)
            put("shelterHealthPendingCount", shelterHealthPendingCount)
        }
    }

    private suspend fun uploadGzipArchiveToStorage(
        context: Context,
        bucketName: String,
        storagePath: String,
        gzipBytes: ByteArray,
        backupId: String,
        frequency: String,
        dbId: String,
        totalDocs: Int
    ): Pair<String, String> {
        val metadata = StorageMetadata.Builder()
            .setContentType("application/gzip")
            .setCustomMetadata("backupId", backupId)
            .setCustomMetadata("frequency", frequency)
            .setCustomMetadata("databaseId", dbId)
            .setCustomMetadata("totalDocuments", totalDocs.toString())
            .build()

        var lastFbErr: Throwable? = null
        for (bucketUrl in buildFirebaseCandidateBuckets()) {
            try {
                val storage = if (bucketUrl.isBlank()) {
                    Firebase.storage
                } else {
                    Firebase.storage(bucketUrl)
                }.apply {
                    maxUploadRetryTimeMillis = 12_000L
                    maxOperationRetryTimeMillis = 12_000L
                }
                val ref = storage.reference.child(storagePath)
                ref.putBytes(gzipBytes, metadata).await()
                val dlUrl = runCatching { ref.downloadUrl.await().toString().trim() }.getOrDefault("")
                val effectiveBucket = storage.reference.bucket.ifBlank { bucketName }
                return Pair("gs://$effectiveBucket/$storagePath", dlUrl)
            } catch (e: Throwable) {
                lastFbErr = e
                Log.w(TAG, "Upload backup Firebase Storage (${bucketUrl.ifBlank { "default" }}) gagal: ${e.message}")
            }
        }

        // Fallback ke Supabase Storage apabila bucket Firebase Storage belum diaktifkan di Console
        val sbReady = SupabaseClient.isConfigured() || SupabaseClient.ensureCloudConfigLoaded(context)
        if (sbReady) {
            val sbResult = SupabaseClient.uploadBinaryDocumentBytes(
                bucket = SupabaseClient.BUCKET_REPORTS,
                filePath = storagePath,
                fileBytes = gzipBytes,
                mimeType = "application/gzip",
                context = context
            )
            val sbUrl = sbResult.getOrNull()?.trim().orEmpty()
            if (sbUrl.startsWith("http")) {
                return Pair("supabase://${SupabaseClient.BUCKET_REPORTS}/$storagePath", sbUrl)
            }
        }

        throw IllegalStateException(
            "Gagal mengunggah arsip ke Cloud Storage ($bucketName): ${lastFbErr?.localizedMessage ?: "Bucket tidak dapat diakses"}",
            lastFbErr
        )
    }

    private fun buildFirebaseCandidateBuckets(): List<String> {
        val candidates = LinkedHashSet<String>()
        candidates.add("")
        val projectId = runCatching { FirebaseApp.getInstance().options.projectId?.trim().orEmpty() }.getOrDefault("")
        val configured = runCatching { FirebaseApp.getInstance().options.storageBucket?.trim().orEmpty() }.getOrDefault("")
        if (projectId.isNotBlank()) {
            val firebasestorage = "$projectId.firebasestorage.app"
            val appspot = "$projectId.appspot.com"
            if (!configured.equals(firebasestorage, ignoreCase = true)) candidates.add("gs://$firebasestorage")
            if (!configured.equals(appspot, ignoreCase = true)) candidates.add("gs://$appspot")
        }
        return candidates.toList()
    }

    private fun resolveConfiguredBucket(): String {
        val raw = runCatching {
            FirebaseApp.getInstance().options.storageBucket?.trim().orEmpty()
        }.getOrDefault("")
        return raw.removePrefix("gs://").substringBefore('/').ifBlank { DEFAULT_BUCKET_NAME }
    }

    private fun gzipBytes(input: ByteArray): ByteArray {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(input) }
        return bos.toByteArray()
    }

    private fun formatJakartaStamp(nowMs: Long): Pair<String, String> {
        val tz = TimeZone.getTimeZone("Asia/Jakarta")
        val monthFmt = SimpleDateFormat("yyyy-MM", Locale.US).apply { timeZone = tz }
        val stampFmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).apply { timeZone = tz }
        val d = Date(nowMs)
        return Pair(monthFmt.format(d), "${stampFmt.format(d)}_WIB")
    }

    internal fun buildScheduleFirestoreMap(config: BackupScheduleConfig, uid: String): Map<String, Any> {
        return mapOf(
            "weeklyEnabled" to config.weeklyEnabled,
            "monthlyEnabled" to config.monthlyEnabled,
            "clientAutoSyncEnabled" to config.clientAutoSyncEnabled,
            "bucketName" to config.bucketName.ifBlank { DEFAULT_BUCKET_NAME }.take(128),
            "databaseId" to config.databaseId.take(128),
            "lastWeeklyBackupAt" to config.lastWeeklyBackupAt,
            "lastMonthlyBackupAt" to config.lastMonthlyBackupAt,
            "lastServerExportAt" to config.lastServerExportAt,
            "lastBackupStatus" to config.lastBackupStatus.ifBlank { "TERJADWAL_SIAP" }.take(32),
            "lastBackupUri" to config.lastBackupUri.take(512),
            "lastBackupDetail" to config.lastBackupDetail.take(500),
            "updatedByUid" to uid.take(128),
            "updatedByName" to config.updatedByName.ifBlank { "Admin Pusdalops" }.take(150),
            "updatedAt" to (if (config.updatedAt > 0L) config.updatedAt else System.currentTimeMillis())
        )
    }

    internal fun buildBackupLogFirestoreMap(entry: ScheduledBackupLogEntry): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "backupId" to entry.backupId,
            "ownerUid" to entry.ownerUid,
            "frequency" to entry.frequency,
            "mode" to entry.mode,
            "status" to entry.status,
            "databaseId" to entry.databaseId,
            "bucketName" to entry.bucketName,
            "storagePath" to entry.storagePath,
            "officerName" to entry.officerName.ifBlank { "Admin Pusdalops" },
            "officerNip" to entry.officerNip,
            "documentCount" to entry.documentCount,
            "sizeBytes" to entry.sizeBytes,
            "createdAt" to entry.createdAt
        )
        if (entry.downloadUrl.isNotBlank()) {
            map["downloadUrl"] = entry.downloadUrl.take(1000)
        }
        if (entry.detail.isNotBlank()) {
            map["detail"] = entry.detail.take(1000)
        }
        return map
    }
}
