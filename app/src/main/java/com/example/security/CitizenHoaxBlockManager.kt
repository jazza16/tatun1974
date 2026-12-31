package com.example.security

import android.annotation.SuppressLint
import com.example.util.setWithVersion
import android.content.Context
import android.provider.Settings
import android.util.Log
import com.example.data.local.FirestoreHelper
import com.example.model.CitizenDisasterReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Manajer Anti-HOAX, Jejak Audit NIP Petugas, dan Pemblokiran Perangkat / Pelapor
 * untuk Modul Validasi Laporan Warga Pusdalops BPBD Kabupaten Mukomuko.
 *
 * - Identitas perangkat dan nomor telepon disimpan dalam bentuk hash SHA-256 (privasi terjaga).
 * - Tersinkronisasi ke Cloud Firestore (`blocked_citizen_reporters`) dan cache lokal perangkat.
 * - Setiap penandaan HOAX otomatis tercatat di jejak audit NIP (`admin_access_audit_logs` + Room).
 */
object CitizenHoaxBlockManager {

    private const val TAG = "CitizenHoaxBlockMgr"
    private const val COLLECTION_BLOCKED_REPORTERS = "blocked_citizen_reporters"
    private const val COLLECTION_CITIZEN_REPORTS = "citizen_disaster_reports"
    private const val PREFS_NAME = "sipagar_hoax_block_prefs_v1"
    private const val KEY_FALLBACK_DEVICE_UUID = "fallback_citizen_device_uuid"
    private const val KEY_BLOCKED_HASHES = "blocked_target_hashes_set"
    private const val KEY_BLOCKED_REASON_PREFIX = "blocked_reason_"
    private const val REMOTE_CHECK_TIMEOUT_MS = 3000L

    data class ReverseVerificationProof(
        val authorityType: String,
        val authorityName: String = "",
        val channel: String,
        val confirmedNoIncident: Boolean = true
    ) {
        fun toCompactLabel(village: String, district: String): String {
            val cleanAuth = authorityType.trim().ifBlank { "Perangkat Wilayah" }
            val cleanName = authorityName.trim()
            val cleanChannel = channel.trim().ifBlank { "Komunikasi Resmi" }
            val region = listOf(village.trim(), district.trim().takeIf { it.isNotBlank() }?.let { "Kec. $it" })
                .filterNotNull()
                .filter { it.isNotBlank() }
                .joinToString(", ")
            val namePart = if (cleanName.isNotBlank()) " ($cleanName)" else ""
            val regionPart = if (region.isNotBlank()) " [$region]" else ""
            return "$cleanAuth$namePart via $cleanChannel$regionPart"
        }
    }

    data class ParsedHoaxAudit(
        val rawLine: String,
        val crossCheckSummary: String?,
        val reasonSummary: String?,
        val followUpSummary: String?
    )

    data class SubmissionBlockCheckResult(
        val isBlocked: Boolean,
        val reason: String = "",
        val userMessage: String = ""
    )

    data class HoaxMarkingOutcome(
        val formattedAuditNote: String,
        val auditRecorded: Boolean,
        val reporterBlocked: Boolean,
        val blockedTargetCount: Int,
        val syncedBlockToCloud: Boolean
    )

    /**
     * Menyusun teks resmi Cross-Check (Pembuktian Terbalik) untuk dikirim ke Kades, Lurah, atau Camat
     * melalui Telepon/WhatsApp/Share tanpa menyertakan nama maupun nomor HP pelapor (privasi terjaga).
     */
    fun buildPrivacySafeCrossCheckMessage(report: CitizenDisasterReport): String {
        val locationLine = listOf(
            report.incidentLocation.trim().takeIf { it.isNotBlank() },
            report.village.trim().takeIf { it.isNotBlank() }?.let { "Desa/Kel. $it" },
            report.district.trim().takeIf { it.isNotBlank() }?.let { "Kec. $it" }
        ).filterNotNull().joinToString(", ").ifBlank { "Kab. Mukomuko" }

        val hasCoords = report.latitude != 0.0 && report.longitude != 0.0
        val coordLine = if (hasCoords) {
            val latStr = String.format(Locale.US, "%.6f", report.latitude)
            val lonStr = String.format(Locale.US, "%.6f", report.longitude)
            "Koordinat GPS: $latStr, $lonStr\nPeta Lokasi: https://maps.google.com/?q=$latStr,$lonStr"
        } else {
            "Koordinat GPS: Tidak tersedia"
        }

        return buildString {
            appendLine("Yth. Bapak/Ibu Camat / Lurah / Kepala Desa setempat,")
            appendLine()
            appendLine("Izin melakukan *Pembuktian Terbalik (Cross-Check)* laporan warga yang masuk ke Pusdalops-PB BPBD Kab. Mukomuko melalui aplikasi SIPAGAR KITA:")
            appendLine()
            appendLine("• ID Laporan: #${report.id.takeLast(8)}")
            appendLine("• Jenis Kejadian: ${report.disasterType}")
            appendLine("• Waktu Dilaporkan: ${report.incidentTime.ifBlank { "-" }}")
            appendLine("• Lokasi: $locationLine")
            appendLine("• $coordLine")
            appendLine()
            appendLine("Mohon konfirmasi apakah benar terjadi kejadian tersebut di wilayah Bapak/Ibu agar Pusdalops dapat segera menindaklanjuti atau memvalidasi status laporan.")
            appendLine("(Identitas pelapor dirahasiakan sesuai kebijakan privasi SIPAGAR KITA).")
            append("Terima kasih — Pusdalops-PB BPBD Kabupaten Mukomuko (Call Center 117)")
        }
    }

    /**
     * Menghasilkan hash SHA-256 stabil perangkat warga (tanpa menyimpan PII mentah).
     */
    @SuppressLint("HardwareIds")
    fun resolveDeviceBindingHash(context: Context): String {
        val appCtx = context.applicationContext
        val androidId = runCatching {
            Settings.Secure.getString(appCtx.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()?.trim().orEmpty()

        val rawSeed = if (androidId.length >= 6 && !androidId.equals("9774d56d682e549c", ignoreCase = true)) {
            "SIPAGAR_DEV_$androidId"
        } else {
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existing = prefs.getString(KEY_FALLBACK_DEVICE_UUID, null)?.trim().orEmpty()
            val uuid = if (existing.isNotBlank()) {
                existing
            } else {
                UUID.randomUUID().toString().also { generated ->
                    prefs.edit().putString(KEY_FALLBACK_DEVICE_UUID, generated).apply()
                }
            }
            "SIPAGAR_FALLBACK_$uuid"
        }
        return sha256Hex(rawSeed).take(40)
    }

    /**
     * Menormalisasi nomor telepon pelapor (08... / +628... -> 628...) dan mengembalikan hash SHA-256.
     */
    fun hashNormalizedPhone(rawPhone: String?): String? {
        val digits = rawPhone.orEmpty().filter { it.isDigit() }
        if (digits.length < 8) return null
        val normalized = when {
            digits.startsWith("0") -> "62${digits.drop(1)}"
            digits.startsWith("62") -> digits
            else -> digits
        }
        return sha256Hex("SIPAGAR_PHONE_$normalized").take(40)
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Menyusun catatan jejak audit terstruktur yang menempel pada laporan warga berstatus HOAX,
     * termasuk bukti pemeriksaan silang (Pembuktian Terbalik) dengan Kades/Lurah/Camat.
     */
    fun buildHoaxAuditNote(
        existingNotes: String,
        hoaxReason: String,
        officerName: String,
        officerNip: String,
        officerRole: String,
        blockReporter: Boolean,
        reverseVerification: ReverseVerificationProof? = null,
        village: String = "",
        district: String = "",
        timestampMillis: Long = System.currentTimeMillis()
    ): String {
        val timeFormatted = runCatching {
            SimpleDateFormat("dd/MM/yyyy HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
                .format(Date(timestampMillis))
        }.getOrElse { "-" }
        val safeOfficer = officerName.trim().ifBlank { "Petugas Pusdalops" }
        val safeNip = officerNip.trim().ifBlank { "-" }
        val safeRole = officerRole.trim().ifBlank { "Operator Pusdalops" }
        val blockLabel = if (blockReporter) "Perangkat/Pelapor DIBLOKIR" else "Tanpa Pemblokiran"
        val crossCheckSegment = reverseVerification?.let {
            "Pembuktian Terbalik: ${it.toCompactLabel(village, district)} | "
        }.orEmpty()
        val hoaxLine = "[HOAX • $timeFormatted] ${crossCheckSegment}Alasan: ${hoaxReason.trim()} | " +
            "Verifikator: $safeOfficer ($safeRole, NIP $safeNip) | Tindak Lanjut: $blockLabel"

        val base = existingNotes.trim()
        return if (base.isBlank()) {
            hoaxLine.take(2000)
        } else {
            "$base\n$hoaxLine".take(2000)
        }
    }

    /**
     * Mengekstrak ringkasan alasan HOAX dari `additionalNotes` untuk ditampilkan pada status pelacakan.
     */
    fun extractHoaxSummary(additionalNotes: String): String? {
        val lines = additionalNotes.lines().map { it.trim() }.filter { it.isNotBlank() }
        return lines.lastOrNull { it.startsWith("[HOAX", ignoreCase = true) }
    }

    /**
     * Mengurai baris catatan `[HOAX ...]` menjadi komponen terstruktur (Pembuktian Terbalik, Alasan, Tindak Lanjut)
     * agar tampilan pelacakan warga lebih jelas dan objektif.
     */
    fun parseHoaxAuditSummary(additionalNotes: String): ParsedHoaxAudit? {
        val line = extractHoaxSummary(additionalNotes) ?: return null
        val afterBracket = line.substringAfter("]", line).trim()
        val segments = afterBracket.split("|").map { it.trim() }
        val crossCheck = segments.firstOrNull {
            it.startsWith("Pembuktian Terbalik:", ignoreCase = true)
        }?.substringAfter(":")?.trim()?.takeIf { it.isNotBlank() }
        val reason = segments.firstOrNull {
            it.startsWith("Alasan:", ignoreCase = true)
        }?.substringAfter(":")?.trim()?.takeIf { it.isNotBlank() }
        val followUp = segments.firstOrNull {
            it.startsWith("Tindak Lanjut:", ignoreCase = true)
        }?.substringAfter(":")?.trim()?.takeIf { it.isNotBlank() }
        return ParsedHoaxAudit(
            rawLine = line,
            crossCheckSummary = crossCheck,
            reasonSummary = reason,
            followUpSummary = followUp
        )
    }

    /**
     * Memproses penandaan laporan sebagai HOAX:
     * 1. Mencatat jejak audit permanen NIP petugas & bukti Pembuktian Terbalik via [AdminAccessSecurityManager.recordAuditLog].
     * 2. Bila [blockReporter] aktif, memblokir hash perangkat & nomor pelapor ke Firestore + cache lokal.
     */
    suspend fun recordHoaxAuditAndOptionalBlock(
        context: Context,
        report: CitizenDisasterReport,
        hoaxReason: String,
        officerName: String,
        officerNip: String,
        officerRole: String,
        blockReporter: Boolean,
        reverseVerification: ReverseVerificationProof? = null
    ): HoaxMarkingOutcome = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val crossCheckCompact = reverseVerification?.toCompactLabel(report.village, report.district).orEmpty()
        val safeReason = if (crossCheckCompact.isNotBlank()) {
            "Cross-Check ($crossCheckCompact): ${hoaxReason.trim()}".take(480)
        } else {
            hoaxReason.trim().take(480)
        }
        val safeOfficerName = officerName.trim().ifBlank { "Petugas Pusdalops" }
        val safeOfficerNip = officerNip.trim().ifBlank { "UNKNOWN_NIP" }
        val safeOfficerRole = officerRole.trim().ifBlank { "Operator Pusdalops" }

        val formattedNote = buildHoaxAuditNote(
            existingNotes = report.additionalNotes,
            hoaxReason = hoaxReason.trim().take(480),
            officerName = safeOfficerName,
            officerNip = safeOfficerNip,
            officerRole = safeOfficerRole,
            blockReporter = blockReporter,
            reverseVerification = reverseVerification,
            village = report.village,
            district = report.district,
            timestampMillis = now
        )

        // Isolasi total Mode Demo / Sandbox Latihan: jangan pernah menulis audit/pemblokiran ke Firestore produksi atau memblokir perangkat nyata
        if (com.example.data.local.OfficerAuthManager.isDemoSessionActive(context) ||
            com.example.training.SandboxTrainingManager.isSandboxModeActive() ||
            com.example.training.SandboxTrainingManager.isSandboxReportId(report.id)
        ) {
            return@withContext HoaxMarkingOutcome(
                formattedAuditNote = formattedNote,
                auditRecorded = true,
                reporterBlocked = blockReporter,
                blockedTargetCount = if (blockReporter) 1 else 0,
                syncedBlockToCloud = false
            )
        }

        // 1. Catat jejak audit NIP petugas & Pembuktian Terbalik ke Room + Cloud Firestore (`admin_access_audit_logs`)
        val crossCheckAuditPart = if (crossCheckCompact.isNotBlank()) {
            " | Pembuktian Terbalik: $crossCheckCompact"
        } else {
            ""
        }
        val auditDetail = "Laporan #${report.id.takeLast(8)} (${report.disasterType}, ${report.village}/${report.district}) " +
            "ditandai HOAX$crossCheckAuditPart | Alasan: ${hoaxReason.trim()} | Blokir Pelapor: ${if (blockReporter) "YA" else "TIDAK"}"
        val auditRecorded = runCatching {
            AdminAccessSecurityManager.recordAuditLog(
                context = context,
                officerNip = safeOfficerNip,
                officerName = safeOfficerName,
                officerRole = safeOfficerRole,
                actionCode = "MARK_REPORT_HOAX",
                actionTitle = "Penandaan Laporan HOAX (Pembuktian Terbalik)",
                success = true,
                detail = auditDetail.take(490)
            )
            true
        }.getOrDefault(false)

        if (!blockReporter) {
            return@withContext HoaxMarkingOutcome(
                formattedAuditNote = formattedNote,
                auditRecorded = auditRecorded,
                reporterBlocked = false,
                blockedTargetCount = 0,
                syncedBlockToCloud = false
            )
        }

        // 2. Kumpulkan target pemblokiran (Device ID Hash & Phone Hash) secara aman
        val db = FirestoreHelper.getFirestoreOrThrow(context).getOrNull()
        var resolvedDeviceHash = report.reporterDeviceId.trim()
        if (resolvedDeviceHash.isBlank() && db != null) {
            resolvedDeviceHash = withTimeoutOrNull(REMOTE_CHECK_TIMEOUT_MS) {
                runCatching {
                    val snap = db.collection(COLLECTION_CITIZEN_REPORTS)
                        .document(report.id)
                        .get()
                        .await()
                    snap.getString("reporterDeviceId")?.trim().orEmpty()
                }.getOrDefault("")
            }.orEmpty()
        }

        val targets = mutableListOf<Pair<String, String>>() // Pair(targetType, targetHash)
        if (resolvedDeviceHash.isNotBlank()) {
            targets += "DEVICE" to resolvedDeviceHash
        }
        hashNormalizedPhone(report.reporterPhone)?.let { phoneHash ->
            targets += "PHONE" to phoneHash
        }
        // Fallback: bila laporan lama tidak memiliki deviceId & nomor HP, simpan referensi reportId untuk audit
        if (targets.isEmpty()) {
            val fallbackHash = sha256Hex("SIPAGAR_REP_${report.id}_${report.reporterName.trim().lowercase(Locale.ROOT)}").take(40)
            targets += "REPORT_REF" to fallbackHash
        }

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedHashes = prefs.getStringSet(KEY_BLOCKED_HASHES, emptySet()).orEmpty().toMutableSet()
        val editor = prefs.edit()
        var syncedAnyToCloud = false

        for ((targetType, targetHash) in targets) {
            val blockDocId = "${targetType.lowercase(Locale.ROOT)}_${targetHash}".take(120)
            cachedHashes.add(blockDocId)
            editor.putString("$KEY_BLOCKED_REASON_PREFIX$blockDocId", safeReason)

            if (db != null) {
                val payload = hashMapOf<String, Any>(
                    "blockId" to blockDocId,
                    "targetHash" to targetHash,
                    "targetType" to targetType,
                    "reportId" to report.id.take(128),
                    "reason" to safeReason,
                    "blockedByOfficerName" to safeOfficerName.take(150),
                    "blockedByOfficerNip" to safeOfficerNip.take(64),
                    "blockedByOfficerRole" to safeOfficerRole.take(80),
                    "isActive" to true,
                    "blockedAt" to now
                )
                val cloudOk = withTimeoutOrNull(REMOTE_CHECK_TIMEOUT_MS) {
                    runCatching {
                        db.collection(COLLECTION_BLOCKED_REPORTERS)
                            .document(blockDocId)
                            .setWithVersion(payload)
                            .await()
                        true
                    }.onFailure { e ->
                        Log.w(TAG, "Gagal menyinkronkan blokir $blockDocId ke Firestore: ${e.message}")
                    }.getOrDefault(false)
                } == true
                if (cloudOk) syncedAnyToCloud = true
            }
        }
        editor.putStringSet(KEY_BLOCKED_HASHES, cachedHashes).apply()

        HoaxMarkingOutcome(
            formattedAuditNote = formattedNote,
            auditRecorded = auditRecorded,
            reporterBlocked = true,
            blockedTargetCount = targets.size,
            syncedBlockToCloud = syncedAnyToCloud
        )
    }

    /**
     * Memeriksa apakah perangkat atau nomor telepon pelapor saat ini sedang diblokir
     * akibat laporan palsu (HOAX) sebelum mengizinkan pengiriman laporan warga baru.
     */
    suspend fun checkSubmissionBlocked(
        context: Context,
        reporterPhone: String?
    ): SubmissionBlockCheckResult = withContext(Dispatchers.IO) {
        val deviceHash = resolveDeviceBindingHash(context)
        val deviceBlockId = "device_$deviceHash".take(120)
        val phoneBlockId = hashNormalizedPhone(reporterPhone)?.let { "phone_$it".take(120) }
        val candidateIds = listOfNotNull(deviceBlockId, phoneBlockId)

        // 1. Cek cepat cache lokal perangkat terlebih dahulu
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedHashes = prefs.getStringSet(KEY_BLOCKED_HASHES, emptySet()).orEmpty()
        for (docId in candidateIds) {
            if (docId in cachedHashes) {
                val cachedReason = prefs.getString("$KEY_BLOCKED_REASON_PREFIX$docId", "").orEmpty()
                return@withContext buildBlockedResult(cachedReason)
            }
        }

        // 2. Cek ke Cloud Firestore (`blocked_citizen_reporters`) dengan timeout aman 3 detik
        val db = FirestoreHelper.getFirestoreOrThrow(context).getOrNull()
        if (db != null) {
            for (docId in candidateIds) {
                val remoteHit = withTimeoutOrNull(REMOTE_CHECK_TIMEOUT_MS) {
                    runCatching {
                        val snap = db.collection(COLLECTION_BLOCKED_REPORTERS)
                            .document(docId)
                            .get()
                            .await()
                        if (snap.exists() && snap.getBoolean("isActive") == true) {
                            snap.getString("reason").orEmpty()
                        } else {
                            null
                        }
                    }.getOrNull()
                }
                if (remoteHit != null) {
                    // Simpan ke cache lokal agar tetap terblokir walau offline
                    val updatedSet = cachedHashes.toMutableSet().apply { add(docId) }
                    prefs.edit()
                        .putStringSet(KEY_BLOCKED_HASHES, updatedSet)
                        .putString("$KEY_BLOCKED_REASON_PREFIX$docId", remoteHit)
                        .apply()
                    return@withContext buildBlockedResult(remoteHit)
                }
            }
        }

        SubmissionBlockCheckResult(isBlocked = false)
    }

    private fun buildBlockedResult(reason: String): SubmissionBlockCheckResult {
        val reasonClause = if (reason.isNotBlank()) " Alasan: ${reason.trim()}." else ""
        return SubmissionBlockCheckResult(
            isBlocked = true,
            reason = reason.trim(),
            userMessage = "Pengiriman laporan ditolak: Perangkat atau nomor pelapor ini sedang diblokir oleh Pusdalops BPBD karena riwayat laporan palsu (HOAX).$reasonClause Hubungi Call Center 117 jika terjadi kekeliruan."
        )
    }
}
