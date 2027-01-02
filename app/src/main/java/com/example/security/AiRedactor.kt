package com.example.security

import android.content.Context
import java.security.MessageDigest
import java.util.Locale

/**
 * Utilitas redaksi PII lokal dan deduplikasi pesan WhatsApp sebelum dikirim ke `ai-proxy`
 * maupun disimpan sebagai draf lokal (`ai_report_drafts`) sesuai prinsip UU PDP No. 27/2022.
 */
object AiRedactor {

    private const val DEDUP_PREFS_NAME = "sipagar_wa_nls_dedup_prefs"
    private const val KEY_RECENT_HASHES = "recent_hashes_csv"
    private const val DEDUP_WINDOW_MS = 10L * 60_000L // Jendela deduplikasi 10 menit
    private const val MAX_DEDUP_ENTRIES = 120

    // NIP PNS 18 digit (dengan atau tanpa spasi/tanda hubung)
    private val NIP_REGEX = Regex(
        """(?i)(?:\bNIP\.?\s*[:\-]?\s*)?\b\d{8}\s?\d{6}\s?\d\s?\d{3}\b"""
    )

    // Nomor HP / WA Indonesia (+62, 628, 08, atau telepon lokal 07xx)
    private val PHONE_REGEX = Regex(
        """(?<!\d)(?:\+?62|0)[\s.\-]?(?:8\d{1,3}|7\d{2,3})[\s.\-]?\d{3,4}[\s.\-]?\d{3,5}(?!\d)"""
    )

    // Alamat email
    private val EMAIL_REGEX = Regex(
        """\b[a-zA-Z0-9._%+\-]+@[a-zA-Z0-9.\-]+\.[a-zA-Z]{2,}\b"""
    )

    // Pasangan koordinat desimal (contoh: -2.57812, 101.12345)
    private val COORD_PAIR_REGEX = Regex(
        """-?\d{1,2}\.\d{3,}\s*[,;/\s]\s*-?\d{2,3}\.\d{3,}"""
    )

    // Koordinat berlabel Lat/Lon tunggal
    private val LABELED_COORD_REGEX = Regex(
        """(?i)\b(?:lat(?:itude)?|lon(?:gitude)?|lintang|bujur|koordinat)\s*[:=]?\s*-?\d{1,3}\.\d{3,}(?:\s*[,;/]\s*-?\d{1,3}\.\d{3,})?"""
    )

    /**
     * Meredaksi PII (NIP 18 digit, nomor HP/WA, email, dan koordinat GPS) secara lokal
     * sebelum teks meninggalkan perangkat menuju `ai-proxy`.
     */
    fun redactPii(rawText: String): String {
        if (rawText.isBlank()) return ""
        var sanitized = rawText.trim()
        sanitized = EMAIL_REGEX.replace(sanitized, "[EMAIL_TEREDAKSI]")
        sanitized = NIP_REGEX.replace(sanitized, "[NIP_TEREDAKSI]")
        sanitized = LABELED_COORD_REGEX.replace(sanitized, "[KOORDINAT_TEREDAKSI]")
        sanitized = COORD_PAIR_REGEX.replace(sanitized, "[KOORDINAT_TEREDAKSI]")
        sanitized = PHONE_REGEX.replace(sanitized, "[NO_HP_TEREDAKSI]")
        return sanitized
    }

    /**
     * Hash SHA-256 deterministik untuk teks mentah atau kunci deduplikasi.
     */
    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(Locale.US, it) }
    }

    /**
     * Menghitung hash teks + bucket waktu (5 menit) guna deduplikasi notifikasi berulang
     * dari ringkasan grup WhatsApp yang sama.
     */
    fun buildContentTimestampHash(text: String, timestampMs: Long): String {
        val normalized = text.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)
        val bucket = (timestampMs / (5L * 60_000L)).coerceAtLeast(0L)
        return sha256Hex("$normalized|$bucket")
    }

    /**
     * Mengembalikan `true` jika pasangan teks + jendela waktu sudah pernah diproses baru-baru ini;
     * jika belum, menandainya di `SharedPreferences` lokal.
     */
    @Synchronized
    fun isDuplicateAndMark(
        context: Context,
        rawText: String,
        timestampMs: Long = System.currentTimeMillis()
    ): Boolean {
        val contentHash = buildContentTimestampHash(rawText, timestampMs)
        val plainHash = sha256Hex(rawText.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT))
        val now = System.currentTimeMillis()
        val prefs = context.applicationContext.getSharedPreferences(DEDUP_PREFS_NAME, Context.MODE_PRIVATE)
        val existingRaw = prefs.getString(KEY_RECENT_HASHES, "").orEmpty()

        val activeEntries = LinkedHashMap<String, Long>()
        existingRaw.split(';').forEach { token ->
            val parts = token.split(':')
            if (parts.size == 2) {
                val hash = parts[0].trim()
                val ts = parts[1].toLongOrNull() ?: 0L
                if (hash.isNotBlank() && now - ts <= DEDUP_WINDOW_MS) {
                    activeEntries[hash] = ts
                }
            }
        }

        if (activeEntries.containsKey(contentHash) || activeEntries.containsKey(plainHash)) {
            return true
        }

        activeEntries[contentHash] = now
        activeEntries[plainHash] = now

        val trimmedEntries = activeEntries.entries
            .sortedByDescending { it.value }
            .take(MAX_DEDUP_ENTRIES)
            .joinToString(";") { "${it.key}:${it.value}" }

        prefs.edit().putString(KEY_RECENT_HASHES, trimmedEntries).apply()
        return false
    }
}
