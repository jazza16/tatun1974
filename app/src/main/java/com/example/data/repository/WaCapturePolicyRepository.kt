package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.local.SipagarFirestore
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class WaCapturePolicy(
    val enabled: Boolean = false,
    val allowedPackages: List<String> = DEFAULT_ALLOWED_PACKAGES,
    val allowedGroups: List<String> = DEFAULT_ALLOWED_GROUPS,
    val requiredKeywords: List<String> = DEFAULT_REQUIRED_KEYWORDS,
    val requireClosingMarker: String = "",
    val allowedSenders: List<String> = emptyList(),
    val ignoreMediaOnly: Boolean = true,
    val fallbackTruncatedMessage: String = DEFAULT_TRUNCATED_MESSAGE,
    val fallbackToShareIntent: Boolean = true,
    val policySource: String = SOURCE_DEFAULT_SAFE,
    val syncedAtMillis: Long = 0L
) {
    companion object {
        const val SOURCE_DEFAULT_SAFE = "DEFAULT_AMAN"
        const val SOURCE_CLOUD_CACHE = "CACHE_CLOUD"
        const val SOURCE_CLOUD_LIVE = "FIRESTORE_LIVE"

        val DEFAULT_ALLOWED_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")
        val DEFAULT_ALLOWED_GROUPS = listOf("SIPAGAR-LAPORAN-BENCANA")
        val DEFAULT_REQUIRED_KEYWORDS = listOf(
            "kejadian", "bencana", "banjir", "longsor", "gempa", "angin",
            "karhutla", "perahu", "evakuasi", "dampak", "korban", "laporan", "trc", "bpbd"
        )
        const val DEFAULT_TRUNCATED_MESSAGE =
            "Pesan WA tampak terpotong atau berupa ringkasan. Gunakan Share dari WhatsApp ke SIPAGAR KITA agar seluruh isi terkirim utuh."

        val SAFE_DEFAULT = WaCapturePolicy(enabled = false)
    }
}

/**
 * Repositori konfigurasi dinamis `app_settings/wa_capture_policy` dari [SipagarFirestore]
 * dengan cache lokal [SharedPreferences].
 *
 * Prinsip keamanan & PDP:
 * - Default aman: `enabled = false` bila dokumen `app_settings/wa_capture_policy` belum tersedia.
 * - Opt-in eksplisit per perangkat tetap disimpan terpisah (`localPdpOptInEnabled`, default `false`)
 *   sehingga penangkapan notifikasi hanya berjalan jika kebijakan aktif DAN petugas menyetujui opt-in.
 */
class WaCapturePolicyRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getCachedPolicy(): WaCapturePolicy {
        val rawJson = prefs.getString(KEY_POLICY_JSON, null) ?: return WaCapturePolicy.SAFE_DEFAULT
        return runCatching { fromJson(JSONObject(rawJson)) }
            .getOrDefault(WaCapturePolicy.SAFE_DEFAULT)
    }

    fun isLocalPdpOptInEnabled(): Boolean = prefs.getBoolean(KEY_LOCAL_PDP_OPT_IN, false)

    fun setLocalPdpOptInEnabled(optIn: Boolean) {
        prefs.edit().putBoolean(KEY_LOCAL_PDP_OPT_IN, optIn).apply()
    }

    fun isCaptureAuthorizedOnDevice(): Boolean {
        val policy = getCachedPolicy()
        return policy.enabled && isLocalPdpOptInEnabled()
    }

    fun shouldBackgroundRefresh(): Boolean {
        val lastFetch = prefs.getLong(KEY_LAST_FETCH_AT, 0L)
        return System.currentTimeMillis() - lastFetch > REFRESH_INTERVAL_MS
    }

    suspend fun refreshPolicyFromFirestore(): Result<WaCapturePolicy> = withContext(Dispatchers.IO) {
        val fetched = withTimeoutOrNull(6_000L) {
            runCatching {
                val doc = SipagarFirestore.get()
                    .collection(COLLECTION_APP_SETTINGS)
                    .document(DOC_WA_CAPTURE_POLICY)
                    .get()
                    .await()
                parseDocument(doc)
            }
        }
        val result = fetched ?: Result.failure(IllegalStateException("Timeout membaca wa_capture_policy"))
        result.onSuccess { policy ->
            prefs.edit()
                .putString(KEY_POLICY_JSON, toJson(policy).toString())
                .putLong(KEY_LAST_FETCH_AT, System.currentTimeMillis())
                .apply()
        }.onFailure { err ->
            Log.w(TAG, "Gagal sinkron wa_capture_policy (${err.javaClass.simpleName}); pakai cache/default aman.")
            prefs.edit().putLong(KEY_LAST_FETCH_AT, System.currentTimeMillis()).apply()
        }
        result
    }

    private fun parseDocument(doc: DocumentSnapshot): WaCapturePolicy {
        if (!doc.exists()) {
            return WaCapturePolicy.SAFE_DEFAULT
        }
        val enabled = doc.getBoolean("enabled") ?: false
        val allowedPackages = readStringList(doc, "allowedPackages", WaCapturePolicy.DEFAULT_ALLOWED_PACKAGES)
        val allowedGroups = readStringList(doc, "allowedGroups", WaCapturePolicy.DEFAULT_ALLOWED_GROUPS)
        val requiredKeywords = readStringList(doc, "requiredKeywords", WaCapturePolicy.DEFAULT_REQUIRED_KEYWORDS)
        val requireClosingMarker = doc.getString("requireClosingMarker")?.trim().orEmpty()
        val allowedSenders = readStringList(doc, "allowedSenders", emptyList())
        val ignoreMediaOnly = doc.getBoolean("ignoreMediaOnly") ?: true
        val fallbackTruncatedMessage = doc.getString("fallbackTruncatedMessage")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: WaCapturePolicy.DEFAULT_TRUNCATED_MESSAGE
        val fallbackToShareIntent = doc.getBoolean("fallbackToShareIntent") ?: true

        return WaCapturePolicy(
            enabled = enabled,
            allowedPackages = allowedPackages,
            allowedGroups = allowedGroups,
            requiredKeywords = requiredKeywords,
            requireClosingMarker = requireClosingMarker,
            allowedSenders = allowedSenders,
            ignoreMediaOnly = ignoreMediaOnly,
            fallbackTruncatedMessage = fallbackTruncatedMessage,
            fallbackToShareIntent = fallbackToShareIntent,
            policySource = WaCapturePolicy.SOURCE_CLOUD_LIVE,
            syncedAtMillis = System.currentTimeMillis()
        )
    }

    private fun readStringList(
        doc: DocumentSnapshot,
        field: String,
        fallback: List<String>
    ): List<String> {
        val raw = doc.get(field) as? List<*> ?: return fallback
        return raw.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotBlank() } }
    }

    private fun toJson(policy: WaCapturePolicy): JSONObject = JSONObject().apply {
        put("enabled", policy.enabled)
        put("allowedPackages", JSONArray(policy.allowedPackages))
        put("allowedGroups", JSONArray(policy.allowedGroups))
        put("requiredKeywords", JSONArray(policy.requiredKeywords))
        put("requireClosingMarker", policy.requireClosingMarker)
        put("allowedSenders", JSONArray(policy.allowedSenders))
        put("ignoreMediaOnly", policy.ignoreMediaOnly)
        put("fallbackTruncatedMessage", policy.fallbackTruncatedMessage)
        put("fallbackToShareIntent", policy.fallbackToShareIntent)
        put("policySource", WaCapturePolicy.SOURCE_CLOUD_CACHE)
        put("syncedAtMillis", policy.syncedAtMillis)
    }

    private fun fromJson(obj: JSONObject): WaCapturePolicy {
        fun jsonStrList(key: String, fallback: List<String>): List<String> {
            val arr = obj.optJSONArray(key) ?: return fallback
            val out = ArrayList<String>(arr.length())
            for (i in 0 until arr.length()) {
                arr.optString(i).trim().takeIf { it.isNotBlank() }?.let { out.add(it) }
            }
            return out
        }
        return WaCapturePolicy(
            enabled = obj.optBoolean("enabled", false),
            allowedPackages = jsonStrList("allowedPackages", WaCapturePolicy.DEFAULT_ALLOWED_PACKAGES),
            allowedGroups = jsonStrList("allowedGroups", WaCapturePolicy.DEFAULT_ALLOWED_GROUPS),
            requiredKeywords = jsonStrList("requiredKeywords", WaCapturePolicy.DEFAULT_REQUIRED_KEYWORDS),
            requireClosingMarker = obj.optString("requireClosingMarker", "").trim(),
            allowedSenders = jsonStrList("allowedSenders", emptyList()),
            ignoreMediaOnly = obj.optBoolean("ignoreMediaOnly", true),
            fallbackTruncatedMessage = obj.optString("fallbackTruncatedMessage")
                .trim()
                .ifBlank { WaCapturePolicy.DEFAULT_TRUNCATED_MESSAGE },
            fallbackToShareIntent = obj.optBoolean("fallbackToShareIntent", true),
            policySource = obj.optString("policySource", WaCapturePolicy.SOURCE_CLOUD_CACHE),
            syncedAtMillis = obj.optLong("syncedAtMillis", 0L)
        )
    }

    companion object {
        private const val TAG = "WaCapturePolicyRepo"
        private const val PREFS_NAME = "sipagar_wa_capture_policy_cache"
        private const val KEY_POLICY_JSON = "wa_capture_policy_json"
        private const val KEY_LAST_FETCH_AT = "wa_capture_policy_last_fetch"
        private const val KEY_LOCAL_PDP_OPT_IN = "wa_capture_local_pdp_opt_in"
        private const val COLLECTION_APP_SETTINGS = "app_settings"
        private const val DOC_WA_CAPTURE_POLICY = "wa_capture_policy"
        private const val REFRESH_INTERVAL_MS = 5L * 60_000L

        private val TRAILING_COUNT_REGEX = Regex("""\s*\(\d+\s+(?:pesan|messages?)\)\s*$""", RegexOption.IGNORE_CASE)
        private val SEPARATOR_REGEX = Regex("""[\s\-_•·]+""")

        /**
         * Menormalisasi nama grup WA (menghapus akhiran jumlah pesan, tanda baca pemisah,
         * serta menyeragamkan huruf kecil dan spasi).
         */
        fun normalizeGroupName(raw: String): String {
            var cleaned = raw.trim()
            cleaned = TRAILING_COUNT_REGEX.replace(cleaned, "")
            cleaned = SEPARATOR_REGEX.replace(cleaned, " ")
            return cleaned.trim().lowercase(Locale.ROOT)
        }

        fun matchesAllowedGroup(candidateTitle: String?, allowedGroups: List<String>): Boolean {
            if (candidateTitle.isNullOrBlank() || allowedGroups.isEmpty()) return false
            val normalizedCandidate = normalizeGroupName(candidateTitle)
            if (normalizedCandidate.isBlank()) return false
            return allowedGroups.any { allowed ->
                val normAllowed = normalizeGroupName(allowed)
                normAllowed.isNotBlank() &&
                    (normalizedCandidate == normAllowed || normalizedCandidate.contains(normAllowed))
            }
        }
    }
}
