package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.work.WorkManager
import com.example.BuildConfig
import com.example.data.local.AppDatabase
import com.example.security.SecureStorageHelper
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Menangani pembersihan cache otomatis, migrasi database SQLite/Room yang aman,
 * serta sanitasi SharedPreferences & WorkManager saat aplikasi pertama kali dijalankan
 * setelah instalasi pembaruan (update APK).
 *
 * Mencegah Force Close pasca-update tanpa mengharuskan pengguna melakukan
 * "Hapus Cache" dan "Hapus Data" secara manual di pengaturan HP.
 */
object AppUpgradeSanitizer {
    private const val TAG = "AppUpgradeSanitizer"
    private const val PREFS_UPGRADE_GUARD = "sipagar_app_upgrade_guard_prefs"
    private const val KEY_LAST_VERSION_CODE = "last_sanitized_version_code"
    private const val KEY_LAST_VERSION_NAME = "last_sanitized_version_name"
    private const val UPDATE_NOTIFICATION_ID = 2026

    /**
     * Wajib dipanggil paling awal di `MainActivity.onCreate()` sebelum inisialisasi
     * Room Database, WorkManager, Firebase, atau ViewModel.
     */
    fun runOnStartupIfUpdated(context: Context, launchIntent: Intent? = null) {
        val appContext = context.applicationContext
        try {
            val guardPrefs = appContext.getSharedPreferences(PREFS_UPGRADE_GUARD, Context.MODE_PRIVATE)
            val currentVersionCode = BuildConfig.VERSION_CODE
            val currentVersionName = BuildConfig.VERSION_NAME

            val recordedVersionCode = try {
                guardPrefs.getInt(KEY_LAST_VERSION_CODE, -1)
            } catch (_: Exception) {
                -1
            }
            val recordedVersionName = try {
                guardPrefs.getString(KEY_LAST_VERSION_NAME, null)
            } catch (_: Exception) {
                null
            }

            val isUpgradeOrFirstSanitize =
                recordedVersionCode != currentVersionCode || recordedVersionName != currentVersionName

            if (isUpgradeOrFirstSanitize) {
                Log.i(
                    TAG,
                    "Deteksi pembaruan aplikasi ($recordedVersionName [$recordedVersionCode] -> $currentVersionName [$currentVersionCode]). Menjalankan auto-sanitasi..."
                )

                // 1. Hapus extra intent update lama agar tidak memicu loop update sesaat setelah APK baru terbuka
                try {
                    launchIntent?.removeExtra("EXTRA_OPEN_UPDATE_SHEET")
                    launchIntent?.removeExtra("EXTRA_AUTO_START_UPDATE")
                } catch (_: Exception) {
                }

                // 2. Sanitasi ringan mukomuko_update_persistence secara langsung agar AppUpdatePreferences sinkron
                try {
                    val updatePrefs = appContext.getSharedPreferences("mukomuko_update_persistence", Context.MODE_PRIVATE)
                    updatePrefs.edit()
                        .clear()
                        .putString("recorded_build_version", currentVersionName)
                        .putString("installed_version", currentVersionName)
                        .putString("latest_server_version", currentVersionName)
                        .putString("last_checked_version", currentVersionName)
                        .putBoolean("is_permanently_installed", true)
                        .putString("dismissed_dialog_version", currentVersionName)
                        .apply()
                } catch (e: Exception) {
                    Log.w(TAG, "Gagal mereset mukomuko_update_persistence: ${e.message}")
                }

                // 3. Reset database Room SQLite lama hanya jika benar-benar upgrade dari versi < 8
                if (recordedVersionCode in 0..7) {
                    safelyResetLegacyDatabaseFiles(appContext)
                }

                // 4. Simpan penanda bahwa versi ini sudah diproses (non-blocking)
                guardPrefs.edit()
                    .putInt(KEY_LAST_VERSION_CODE, currentVersionCode)
                    .putString(KEY_LAST_VERSION_NAME, currentVersionName)
                    .apply()

                // 5. Offload operasi disk I/O, KeyStore crypto, notifikasi, dan WorkManager ke Dispatchers.IO
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    clearApplicationCaches(appContext)

                    try {
                        NotificationManagerCompat.from(appContext).cancel(UPDATE_NOTIFICATION_ID)
                    } catch (_: Exception) {
                    }

                    sanitizeHeavyPreferencesOnUpgrade(appContext)
                    resetStaleWorkManagerJobs(appContext)

                    Log.i(TAG, "Auto-sanitasi pasca-update ke v$currentVersionName ($currentVersionCode) selesai dengan sukses.")
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Gagal menjalankan AppUpgradeSanitizer: ${t.message}", t)
        }
    }

    private fun clearApplicationCaches(context: Context) {
        try {
            deleteChildrenSafely(context.cacheDir)
        } catch (_: Exception) {
        }
        try {
            deleteChildrenSafely(context.codeCacheDir)
        } catch (_: Exception) {
        }
        try {
            context.externalCacheDir?.let { deleteChildrenSafely(it) }
        } catch (_: Exception) {
        }
    }

    private fun deleteChildrenSafely(dir: File?) {
        if (dir == null || !dir.exists() || !dir.isDirectory) return
        val children = dir.listFiles() ?: return
        for (child in children) {
            try {
                // Jangan hapus cache internal Firestore yang sedang aktif bila ada
                if (child.name.contains("firestore", ignoreCase = true)) continue
                child.deleteRecursively()
            } catch (_: Exception) {
            }
        }
    }

    private fun sanitizeHeavyPreferencesOnUpgrade(context: Context) {
        // B. Hapus file DataStore update lama jika korup atau menyimpan state versi lama yang memicu konflik
        try {
            val dataStoreFile = File(context.filesDir, "datastore/mukomuko_app_update_prefs.preferences_pb")
            if (dataStoreFile.exists()) {
                dataStoreFile.delete()
            }
        } catch (_: Exception) {
        }

        // C. Bersihkan cache sesi Play Integrity lama di bpbd_security_manager_prefs
        try {
            val securityPrefs = context.getSharedPreferences("bpbd_security_manager_prefs", Context.MODE_PRIVATE)
            securityPrefs.edit().clear().apply()
        } catch (_: Exception) {
        }

        // D. Validasi bpbd_officer_auth_prefs tanpa menghapus roster personil, status PIN custom Cloud, atau identitas petugas
        try {
            val authPrefs = context.getSharedPreferences("bpbd_officer_auth_prefs", Context.MODE_PRIVATE)
            val alreadySchema3 = authPrefs.getInt("officer_storage_schema_version", 0) >= 3 &&
                !authPrefs.contains("officer_pin") &&
                !authPrefs.contains("officer_pin_hash") &&
                !authPrefs.contains("officer_pin_salt")
            if (alreadySchema3) {
                return
            }

            val savedNip = try {
                SecureStorageHelper.getDecrypted(authPrefs, "saved_nip")?.trim().orEmpty()
                    .ifBlank { SecureStorageHelper.getDecrypted(authPrefs, "officer_badge_id")?.trim().orEmpty() }
            } catch (_: Exception) {
                ""
            }
            val officerName = try {
                SecureStorageHelper.getDecrypted(authPrefs, "officer_name")?.trim().orEmpty()
            } catch (_: Exception) {
                ""
            }
            val officerRole = try {
                SecureStorageHelper.getDecrypted(authPrefs, "officer_role")?.trim().orEmpty()
            } catch (_: Exception) {
                ""
            }
            val officerShift = try {
                SecureStorageHelper.getDecrypted(authPrefs, "officer_shift")?.trim().orEmpty()
            } catch (_: Exception) {
                ""
            }
            val isLoggedIn = try {
                authPrefs.getBoolean("is_officer_logged_in", false)
            } catch (_: Exception) {
                false
            }
            val hasCloudCustomPin = try {
                authPrefs.getBoolean("has_cloud_custom_pin", false)
            } catch (_: Exception) {
                false
            }

            // Hapus HANYA key PIN lokal usang/plaintext (JANGAN clear() seluruh prefs agar roster & status PIN custom Cloud tetap utuh)
            val editor = authPrefs.edit()
                .remove("officer_pin")
                .remove("officer_pin_hash")
                .remove("officer_pin_salt")
                .remove("hitatun_arazak_normalized_v1_clean")
                .remove("hitatun_arazak_normalized_v1_cloud")
                .putBoolean("is_officer_logged_in", isLoggedIn)
                .putBoolean("has_cloud_custom_pin", hasCloudCustomPin)
                .putInt("officer_storage_schema_version", 3)

            if (savedNip.isNotBlank()) {
                SecureStorageHelper.putEncrypted(editor, "saved_nip", savedNip)
                SecureStorageHelper.putEncrypted(editor, "officer_badge_id", savedNip)
            }
            if (officerName.isNotBlank()) {
                SecureStorageHelper.putEncrypted(editor, "officer_name", officerName)
            }
            if (officerRole.isNotBlank()) {
                SecureStorageHelper.putEncrypted(editor, "officer_role", officerRole)
            }
            if (officerShift.isNotBlank()) {
                SecureStorageHelper.putEncrypted(editor, "officer_shift", officerShift)
            }
            editor.apply()
        } catch (e: Exception) {
            Log.w(TAG, "Sanitasi bpbd_officer_auth_prefs fallback: ${e.message}")
        }
    }

    private fun resetStaleWorkManagerJobs(context: Context) {
        try {
            val wm = WorkManager.getInstance(context)
            // HANYA bersihkan riwayat job selesai/gagal (pruneWork).
            // JANGAN panggil wm.cancelAllWork() secara asinkron karena akan menimbulkan
            // race condition yang ikut membatalkan SipagarBackgroundAlertWorker baru yang
            // dijadwalkan tepat setelah sanitizer selesai (penyebab notifikasi Kuning/Oranye/Merah
            // hanya muncul saat aplikasi dibuka pasca-update APK).
            wm.pruneWork()
            com.example.service.SipagarBackgroundAlertScheduler.scheduleBackgroundMonitoring(
                context = context,
                triggerImmediateCheck = false,
                replaceExisting = true
            )
            com.example.service.KarhutlaSyncScheduler.schedulePeriodicSync(
                context = context,
                replaceExisting = true
            )
        } catch (e: Exception) {
            Log.w(TAG, "WorkManager refresh pasca-update dilewati: ${e.message}")
        }
    }

    private fun safelyResetLegacyDatabaseFiles(context: Context) {
        try {
            AppDatabase.resetAndDeleteDatabase(context)
        } catch (e: Exception) {
            Log.w(TAG, "Reset database legacy dilewati: ${e.message}")
        }
    }
}
