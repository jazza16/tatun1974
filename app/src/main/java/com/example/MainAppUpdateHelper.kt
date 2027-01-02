package com.example

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class GitHubReleaseUpdate(
    val tagName: String,
    val latestVersion: String,
    val htmlUrl: String,
    val releaseNotes: String = "",
    val isForceUpdate: Boolean = false
)

private val githubUpdateHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .build()
}

/**
 * Mengambil versi aplikasi yang sedang terinstal menggunakan PackageManager (setara PackageInfo.fromPlatform()).
 */
fun getInstalledAppVersion(context: Context): String {
    return try {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        packageInfo.versionName?.trim()?.removePrefix("v")?.removePrefix("V")
            ?.takeIf { it.isNotBlank() }
            ?: BuildConfig.VERSION_NAME
    } catch (e: Exception) {
        Log.d("GitHubUpdateChecker", "Fallback menggunakan BuildConfig.VERSION_NAME: ${e.message}")
        BuildConfig.VERSION_NAME
    }
}

/**
 * Mem-parsing JSON respons dari https://api.github.com/repos/jazza16/tatun1974/releases/latest
 * untuk mengekstrak `tag_name` (misal: v2.3.0 -> 2.3.0), `html_url`, dan penanda Force Update.
 */
fun parseGitHubLatestReleaseJson(bodyStr: String): GitHubReleaseUpdate? {
    return try {
        if (bodyStr.isBlank()) return null
        val json = JSONObject(bodyStr)
        val rawTag = json.optString("tag_name", "").trim()
        val cleanVersion = rawTag.removePrefix("v").removePrefix("V").trim()
        if (cleanVersion.isBlank()) return null

        val htmlUrl = json.optString(
            "html_url",
            "https://github.com/jazza16/tatun1974/releases/latest"
        ).trim().ifBlank { "https://github.com/jazza16/tatun1974/releases/latest" }
        val notes = json.optString("body", "").trim()
        val hasExplicitForceTag = notes.contains("[FORCE_UPDATE]", ignoreCase = true)
        val isForceUpdate = hasExplicitForceTag ||
            (com.example.data.local.AppUpdatePreferences.FORCE_UPDATE_REQUIRED && (
                com.example.util.AppVersionHelper.isVersionNewer(
                    currentVersion = BuildConfig.VERSION_NAME,
                    targetVersion = com.example.data.local.AppUpdatePreferences.FORCE_UPDATE_MIN_VERSION_NAME
                ) ||
                    BuildConfig.VERSION_CODE < com.example.data.local.AppUpdatePreferences.MIN_SUPPORTED_VERSION_CODE
                ))

        GitHubReleaseUpdate(
            tagName = rawTag,
            latestVersion = cleanVersion,
            htmlUrl = htmlUrl,
            releaseNotes = notes,
            isForceUpdate = isForceUpdate
        )
    } catch (e: Exception) {
        Log.d("GitHubUpdateChecker", "Gagal mem-parsing respons JSON GitHub Releases: ${e.message}")
        null
    }
}

/**
 * Memeriksa apakah perangkat wajib memperbarui ke rilis Clean Slate (v2.3.0 / versionCode 37).
 */
fun isForceUpdateRequiredForInstalledBuild(
    update: GitHubReleaseUpdate? = null,
    currentVersion: String = BuildConfig.VERSION_NAME
): Boolean {
    val belowMinForced = com.example.data.local.AppUpdatePreferences.FORCE_UPDATE_REQUIRED &&
        BuildConfig.VERSION_CODE < com.example.data.local.AppUpdatePreferences.MIN_SUPPORTED_VERSION_CODE
    val isRemoteNewer = update != null && com.example.util.AppVersionHelper.isVersionNewer(
        currentVersion = currentVersion,
        targetVersion = update.latestVersion
    )
    return belowMinForced || (isRemoteNewer && update.isForceUpdate)
}

/**
 * Memeriksa pembaruan aplikasi secara otomatis (auto-check update) melalui GitHub Releases API
 * khusus untuk repositori `jazza16/tatun1974` (`https://api.github.com/repos/jazza16/tatun1974/releases/latest`).
 * Untuk Clean Slate v2.3.0 (versionCode 37), dialog bersifat non-dismissible (Force Update) bagi versi lama.
 */
fun checkForAppUpdates(context: Context) {
    CoroutineScope(Dispatchers.IO).launch {
        try {
            val currentVersion = getInstalledAppVersion(context)
            val request = Request.Builder()
                .url("https://api.github.com/repos/jazza16/tatun1974/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "SIPAGAR-KITA-Android/$currentVersion")
                .get()
                .build()

            val releaseUpdate = githubUpdateHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val bodyStr = response.body?.string().orEmpty()
                parseGitHubLatestReleaseJson(bodyStr)
            }

            val isUpdateAvailable = releaseUpdate != null && com.example.util.AppVersionHelper.isVersionNewer(
                currentVersion = currentVersion,
                targetVersion = releaseUpdate.latestVersion
            )
            val forceRequired = isForceUpdateRequiredForInstalledBuild(releaseUpdate, currentVersion)

            if (isUpdateAvailable || forceRequired) {
                withContext(Dispatchers.Main) {
                    showUpdateDialog(context, releaseUpdate, forceUpdate = forceRequired)
                }
            }
        } catch (t: Throwable) {
            Log.d("GitHubUpdateChecker", "Pemeriksaan pembaruan GitHub dilewati: ${t.message}")
            if (com.example.data.local.AppUpdatePreferences.FORCE_UPDATE_REQUIRED &&
                BuildConfig.VERSION_CODE < com.example.data.local.AppUpdatePreferences.MIN_SUPPORTED_VERSION_CODE
            ) {
                withContext(Dispatchers.Main) {
                    showUpdateDialog(context, null, forceUpdate = true)
                }
            }
        }
    }
}

/**
 * Menampilkan AlertDialog pembaruan aplikasi.
 * Jika [forceUpdate] bernilai true (mis. perangkat v2.2.1 ke bawah), dialog dikunci
 * non-dismissible tanpa tombol "Nanti" agar ASN wajib memasang APK Clean Slate v2.3.0.
 */
fun showUpdateDialog(
    context: Context,
    update: GitHubReleaseUpdate? = null,
    forceUpdate: Boolean = false
) {
    try {
        if (context is android.app.Activity && (context.isFinishing || context.isDestroyed)) return
        val currentVersion = getInstalledAppVersion(context)
        val effectiveForce = forceUpdate || isForceUpdateRequiredForInstalledBuild(update, currentVersion)
        val latestVer = update?.latestVersion?.takeIf { it.isNotBlank() }
            ?: com.example.data.local.AppUpdatePreferences.DEFAULT_LATEST_VERSION
        val htmlUrl = update?.htmlUrl?.takeIf { it.isNotBlank() }
            ?: "https://github.com/jazza16/tatun1974/releases/latest"
        val notes = update?.releaseNotes?.takeIf { it.isNotBlank() }
        val messageText = when {
            effectiveForce && notes != null ->
                "Pembaruan WAJIB diperlukan ke v$latestVer.\n\n$notes"
            effectiveForce ->
                "Pembaruan WAJIB diperlukan ke SIPAGAR KITA v$latestVer (Build ${com.example.data.local.AppUpdatePreferences.MIN_SUPPORTED_VERSION_CODE})."
            notes != null ->
                "Versi baru tersedia (v$latestVer).\n\n$notes"
            else ->
                "Versi baru tersedia (v$latestVer). Silakan unduh pembaruan melalui halaman rilis resmi GitHub."
        }

        val builder = AlertDialog.Builder(context)
            .setTitle(if (effectiveForce) "Pembaruan Wajib (v$latestVer)" else "Versi baru tersedia")
            .setMessage(messageText)
            .setCancelable(!effectiveForce)
            .setPositiveButton("Unduh") { dialog, _ ->
                if (!effectiveForce) dialog.dismiss()
                openGitHubReleaseUrlInBrowser(context, htmlUrl)
            }
        if (!effectiveForce) {
            builder.setNegativeButton("Nanti") { dialog, _ ->
                dialog.dismiss()
            }
        }
        val dialog = builder.show()
        if (effectiveForce) {
            dialog.setCanceledOnTouchOutside(false)
            dialog.setCancelable(false)
        }
    } catch (e: Exception) {
        Log.d("GitHubUpdateChecker", "Gagal menampilkan dialog pembaruan: ${e.message}")
    }
}

fun openGitHubReleaseUrlInBrowser(context: Context, htmlUrl: String) {
    try {
        val safeUrl = htmlUrl.trim().ifBlank { "https://github.com/jazza16/tatun1974/releases/latest" }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        Log.d("GitHubUpdateChecker", "Gagal membuka browser untuk URL rilis ($htmlUrl): ${e.message}")
    }
}
