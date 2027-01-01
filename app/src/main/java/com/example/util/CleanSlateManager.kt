package com.example.util

import android.content.Context
import android.util.Log
import androidx.work.WorkManager
import com.example.BuildConfig
import com.example.data.local.AppDatabase
import com.example.data.local.SipagarFirestore
import com.example.data.local.TrcAssetDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Manajer Clean Slate Pra-Launching 1 Januari 2027 (v2.3.0 / versionCode 37).
 *
 * Prinsip eksekusi:
 * - Idempoten & sekali-jalan berdasarkan [CLEAN_SLATE_EPOCH] pada `sipagar_app_upgrade_guard_prefs`.
 * - Berjalan SINKRON paling awal di `SipagarApplication.onCreate()` (dan guard idempoten di
 *   `MainActivity.onCreate()`) SEBELUM `AppDatabase.getDatabase(...)`, `SipagarFirestore`,
 *   `WorkManager` rescheduler, dan snapshot listener pertama aktif.
 * - LOGOUT PAKSA: menghapus `bpbd_officer_auth_prefs`, `PusdalopsSession`, serta cache/kredensial
 *   pairing QR TTE lokal agar petugas wajib login ulang dan aktivasi/pairing QR TTE ulang.
 * - WHITELIST DIPERTAHANKAN: `sipagar_app_upgrade_guard_prefs`, `mukomuko_update_persistence`,
 *   `bpbd_supabase_config_cache`, serta `bpbd_document_settings_cache` (konfigurasi master
 *   non-rahasia Tata Naskah Dinas / QR TTE).
 * - Tidak mengandung Service Account atau kredensial admin apa pun di dalam APK.
 */
object CleanSlateManager {
    private const val TAG = "CleanSlateManager"

    const val CLEAN_SLATE_EPOCH = 20270101L
    const val CLEAN_SLATE_VERSION_CODE = 37
    private const val LOCAL_CLEAN_SLATE_PATCH_REV = 2

    const val PREFS_GUARD = "sipagar_app_upgrade_guard_prefs"
    private const val KEY_LAST_CLEAN_SLATE_EPOCH = "last_clean_slate_epoch"
    private const val KEY_LAST_CLEAN_SLATE_PATCH_REV = "last_clean_slate_patch_rev"
    private const val KEY_LAST_CLEAN_SLATE_AT_MS = "last_clean_slate_at_ms"
    private const val KEY_LAST_CLEAN_SLATE_VERSION_CODE = "last_clean_slate_version_code"

    /**
     * Daftar SharedPreferences non-operasional / konfigurasi master yang WAJIB dipertahankan.
     * `bpbd_document_settings_cache` menyimpan konfigurasi master Tata Naskah Dinas / QR TTE non-rahasia.
     */
    val WHITELISTED_PREFS: Set<String> = setOf(
        PREFS_GUARD,
        "mukomuko_update_persistence",
        "bpbd_supabase_config_cache",
        "bpbd_document_settings_cache"
    )

    /**
     * Daftar eksplisit SharedPreferences operasional, cache, notifikasi, antrean PENDING_RELAY,
     * sesi login lokal (logout paksa), dan cache QR TTE pribadi/uji yang WAJIB dihapus.
     */
    private val OPERATIONAL_AND_SESSION_PREFS_TO_CLEAR: Set<String> = setOf(
        // Logout paksa & sesi/pairing lokal petugas
        "bpbd_officer_auth_prefs",
        "PusdalopsSession",
        "bpbd_security_manager_prefs",
        "bpbd_integrity_device_binding",
        "sipagar_volunteer_device_binding",
        // Cache QR TTE / tanda tangan uji (master config tetap dipertahankan)
        "bpbd_digital_signatures_cache",
        "bpbd_tte_requests_cache_prefs",
        // Status darurat & command
        "sipagar_emergency_mode_prefs",
        "bpbd_incident_command_ics_v1",
        "sipagar_emergency_popup_ledger_prefs",
        "sipagar_four_eyes_siren_prefs",
        "sipagar_siren_dedup_prefs",
        "sipagar_siren_config_prefs",
        // Laporan, arsip, antrean surat/draft pending
        "sipagar_monthly_daily_archive_prefs",
        "sipagar_pending_surat_queue",
        "bpbd_eoffice_cache_prefs",
        "bpbd_eoffice_notif_prefs",
        "bpbd_dala_autosave_prefs",
        "sipagar_posko_logistics_offline_prefs",
        "sipagar_trc_rapid_assessment_prefs",
        "sipagar_real_tma_ledger_prefs",
        "sipagar_mesh_chat_prefs",
        "sla_delegation_prefs",
        "sla_kalaksa_prefs",
        "sipagar_scheduled_backup_prefs",
        // Cache cuaca / nowcasting / hotspot
        "bmkg_hotspot_sync_prefs",
        "bmkg_nowcasting_cap_real_prefs",
        "hydrometeorology_anomaly_real_prefs",
        "karhutla_hotspot_repo_prefs",
        // Penanda notifikasi & FCM
        "sipagar_ic_primary_notif_prefs",
        "sipagar_disaster_triage_notif_prefs",
        "sipagar_eq_direct_notif_prefs",
        "bpbd_officer_fcm_alerts",
        "sipagar_fcm_prefs",
        // State UI operasional / kamera / lainnya
        "sipagar_citizen_autofill_prefs",
        "sipagar_citizen_camera_state",
        "sipagar_trc_camera_state",
        "sipagar_hoax_block_prefs_v1",
        "sipagar_sop_gbv_prefs",
        "sipagar_sop_prefs",
        "sipagar_admin_prd_checklist",
        "sipagar_preparedness_sim_quiz_v1",
        "bpbd_preparedness_edu_v1",
        "bpbd_public_emergency_contacts_cache",
        "bpbd_disclaimer_consent_prefs",
        "sipagar_usage_guide_cache",
        "osmdroid_sipagar_prefs"
    )

    private val TEMP_FILES_SUBDIRS_TO_CLEAR: Set<String> = setOf(
        "field_docs_temp",
        "field_docs",
        "dokumentasi",
        "surat_laporan",
        "arsip_eoffice",
        "e_office_mails",
        "temp",
        "exports",
        "pdfs",
        "attachments",
        "camera_temp"
    )

    @Volatile
    private var alreadyCheckedInProcess: Boolean = false

    fun getLastAppliedEpoch(context: Context): Long {
        return try {
            context.applicationContext
                .getSharedPreferences(PREFS_GUARD, Context.MODE_PRIVATE)
                .getLong(KEY_LAST_CLEAN_SLATE_EPOCH, 0L)
        } catch (_: Exception) {
            0L
        }
    }

    /**
     * Eksekusi SINKRON Clean Slate satu kali saat APK v2.3.0 (versionCode >= 37) pertama kali dibuka.
     * Wajib dipanggil SEBELUM Room, SipagarFirestore, WorkManager, dan listener aktif.
     */
    @Synchronized
    fun runSynchronousPreLaunchPurgeIfNeeded(context: Context): Boolean {
        if (alreadyCheckedInProcess) return false
        val appContext = context.applicationContext ?: context
        val guardPrefs = appContext.getSharedPreferences(PREFS_GUARD, Context.MODE_PRIVATE)
        val recordedEpoch = try {
            guardPrefs.getLong(KEY_LAST_CLEAN_SLATE_EPOCH, 0L)
        } catch (_: Exception) {
            0L
        }

        val recordedPatchRev = try {
            guardPrefs.getInt(KEY_LAST_CLEAN_SLATE_PATCH_REV, 0)
        } catch (_: Exception) {
            0
        }

        if (recordedEpoch >= CLEAN_SLATE_EPOCH && recordedPatchRev >= LOCAL_CLEAN_SLATE_PATCH_REV) {
            alreadyCheckedInProcess = true
            return false
        }

        Log.i(
            TAG,
            "Clean Slate Pra-Launching dimulai (epoch $recordedEpoch -> $CLEAN_SLATE_EPOCH, patchRev $recordedPatchRev -> $LOCAL_CLEAN_SLATE_PATCH_REV, v${BuildConfig.VERSION_NAME} [${BuildConfig.VERSION_CODE}])..."
        )

        performCoreLocalPurge(
            appContext = appContext,
            targetEpoch = CLEAN_SLATE_EPOCH,
            deleteFirestoreDiskFilesDirectly = true
        )
        alreadyCheckedInProcess = true
        return true
    }

    /**
     * Dipanggil oleh [com.example.data.repository.CleanSlateEpochRepository] ketika server
     * menaikkan `app_settings/clean_slate_epoch.epoch` melebihi epoch lokal untuk reset massal
     * di masa depan tanpa harus merilis APK baru.
     */
    suspend fun executeRemoteEpochPurge(context: Context, remoteEpoch: Long): Boolean =
        withContext(Dispatchers.IO) {
            if (remoteEpoch <= 0L) return@withContext false
            val appContext = context.applicationContext ?: context
            val currentEpoch = getLastAppliedEpoch(appContext)
            if (remoteEpoch <= currentEpoch) return@withContext false

            Log.w(TAG, "Menerima sinyal Clean Slate jarak jauh (epoch $currentEpoch -> $remoteEpoch)...")
            runCatching {
                val db = SipagarFirestore.get()
                db.terminate().await()
                db.clearPersistence().await()
            }.onFailure { err ->
                Log.w(TAG, "clearPersistence() jarak jauh dilewati: ${err.message}")
            }

            performCoreLocalPurge(
                appContext = appContext,
                targetEpoch = remoteEpoch,
                deleteFirestoreDiskFilesDirectly = true
            )
            true
        }

    private fun performCoreLocalPurge(
        appContext: Context,
        targetEpoch: Long,
        deleteFirestoreDiskFilesDirectly: Boolean
    ) {
        // 1. Hentikan pekerjaan WorkManager lama (cegah PENDING_RELAY usang terkirim ulang)
        runCatching {
            val wm = WorkManager.getInstance(appContext)
            val cancelOp = wm.cancelAllWork()
            val pruneOp = wm.pruneWork()
            if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
                cancelOp.result.get(2L, java.util.concurrent.TimeUnit.SECONDS)
                pruneOp.result.get(2L, java.util.concurrent.TimeUnit.SECONDS)
            }
        }.onFailure { err ->
            Log.w(TAG, "Cancel/prune WorkManager lama dilewati: ${err.message}")
        }

        // 2. Tutup & hapus database SQLite/Room lokal secara sinkron
        runCatching {
            AppDatabase.resetAndDeleteDatabase(appContext)
        }.onFailure { err ->
            Log.w(TAG, "Reset AppDatabase dilewati: ${err.message}")
        }
        runCatching {
            TrcAssetDatabase.resetAndDeleteDatabase(appContext)
        }.onFailure { err ->
            Log.w(TAG, "Reset TrcAssetDatabase dilewati: ${err.message}")
        }

        // 3. Hapus persistence disk offline Firestore SEBELUM instance pertama dipakai
        if (deleteFirestoreDiskFilesDirectly) {
            deleteLocalFirestorePersistenceDirs(appContext)
        }

        // 4. Hapus seluruh SharedPreferences operasional, cache, auth (logout paksa), & QR TTE lokal
        clearNonWhitelistedSharedPreferences(appContext)

        // 5. Hapus DataStore update lama jika ada (akan dibuat ulang untuk versi baru)
        runCatching {
            val dsFile = File(appContext.filesDir, "datastore/mukomuko_app_update_prefs.preferences_pb")
            if (dsFile.exists()) dsFile.delete()
        }

        // 6. Hapus cacheDir, codeCacheDir, externalCacheDir, dan folder file sementara operasional
        clearCacheAndTempDirectories(appContext)

        // 7. Sinkronkan mukomuko_update_persistence ke versi rilis baru (whitelist)
        runCatching {
            val versionName = BuildConfig.VERSION_NAME
            appContext.getSharedPreferences("mukomuko_update_persistence", Context.MODE_PRIVATE)
                .edit()
                .clear()
                .putString("recorded_build_version", versionName)
                .putString("installed_version", versionName)
                .putString("latest_server_version", versionName)
                .putString("last_checked_version", versionName)
                .putBoolean("is_permanently_installed", true)
                .putString("dismissed_dialog_version", versionName)
                .commit()
        }

        // 8. Simpan penanda epoch secara sinkron (commit) agar hanya berjalan tepat sekali
        runCatching {
            appContext.getSharedPreferences(PREFS_GUARD, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_CLEAN_SLATE_EPOCH, targetEpoch)
                .putInt(KEY_LAST_CLEAN_SLATE_PATCH_REV, LOCAL_CLEAN_SLATE_PATCH_REV)
                .putLong(KEY_LAST_CLEAN_SLATE_AT_MS, System.currentTimeMillis())
                .putInt(KEY_LAST_CLEAN_SLATE_VERSION_CODE, BuildConfig.VERSION_CODE)
                .commit()
        }

        Log.i(TAG, "Clean Slate lokal selesai (epoch=$targetEpoch). Petugas wajib login ulang & pairing QR TTE ulang.")
    }

    /**
     * Menghapus seluruh berkas persistence lokal Firestore (LevelDB) di `noBackupFilesDir/firestore`
     * dan `filesDir/firestore` secara sinkron sebelum instance Firestore dibuat.
     */
    private fun deleteLocalFirestorePersistenceDirs(context: Context) {
        val candidates = listOfNotNull(
            runCatching { File(context.noBackupFilesDir, "firestore") }.getOrNull(),
            runCatching { File(context.filesDir, "firestore") }.getOrNull(),
            runCatching { File(context.cacheDir, "firestore") }.getOrNull()
        )
        for (dir in candidates) {
            if (dir.exists()) {
                runCatching { dir.deleteRecursively() }
                    .onFailure { Log.w(TAG, "Gagal hapus dir cache Firestore ${dir.name}: ${it.message}") }
            }
        }
    }

    private fun clearNonWhitelistedSharedPreferences(context: Context) {
        // A. Hapus eksplisit seluruh daftar prefs operasional/sesi/cache
        for (prefName in OPERATIONAL_AND_SESSION_PREFS_TO_CLEAR) {
            if (prefName in WHITELISTED_PREFS) continue
            runCatching {
                context.getSharedPreferences(prefName, Context.MODE_PRIVATE)
                    .edit()
                    .clear()
                    .commit()
            }
        }

        // B. Sapu bersih file XML sisa di shared_prefs/ di luar WHITELISTED_PREFS
        runCatching {
            val prefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
            if (prefsDir.exists() && prefsDir.isDirectory) {
                prefsDir.listFiles()?.forEach { file ->
                    if (!file.name.endsWith(".xml")) return@forEach
                    val baseName = file.name.removeSuffix(".xml")
                    if (baseName in WHITELISTED_PREFS) return@forEach
                    // Abaikan file internal Firebase SDK/GMS agar token instalasi tidak korup
                    if (baseName.startsWith("com.google.android.gms.") ||
                        baseName.startsWith("com.google.firebase.")
                    ) {
                        return@forEach
                    }
                    runCatching {
                        context.getSharedPreferences(baseName, Context.MODE_PRIVATE)
                            .edit()
                            .clear()
                            .commit()
                    }
                    runCatching { file.delete() }
                }
            }
        }.onFailure { err ->
            Log.w(TAG, "Sapu bersih shared_prefs dilewati: ${err.message}")
        }
    }

    private fun clearCacheAndTempDirectories(context: Context) {
        runCatching { deleteChildren(context.cacheDir) }
        runCatching { deleteChildren(context.codeCacheDir) }
        runCatching { context.externalCacheDir?.let { deleteChildren(it) } }
        for (subName in TEMP_FILES_SUBDIRS_TO_CLEAR) {
            runCatching {
                val target = File(context.filesDir, subName)
                if (target.exists()) target.deleteRecursively()
            }
        }
    }

    private fun deleteChildren(dir: File?) {
        if (dir == null || !dir.exists() || !dir.isDirectory) return
        dir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
    }
}
