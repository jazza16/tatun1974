package com.example.model

import androidx.annotation.Keep
import com.example.util.QrCodeGenerator
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import java.util.Date
import java.util.Locale

object SignatureRequestStatus {
    const val PENDING = "PENDING"
    const val APPROVED = "APPROVED"
    const val REJECTED = "REJECTED"
    const val REVOKED = "REVOKED"

    fun normalize(raw: String?): String {
        return when (raw?.trim()?.uppercase(Locale.ROOT)) {
            APPROVED, "DISETUJUI", "SIGNED" -> APPROVED
            REJECTED, "DITOLAK" -> REJECTED
            REVOKED, "DIBATALKAN", "DICABUT" -> REVOKED
            else -> PENDING
        }
    }

    fun toOperatorDisplayLabel(raw: String?): String {
        return when (normalize(raw)) {
            APPROVED -> "Disetujui & TTE Sah"
            REJECTED -> "DITOLAK Pejabat"
            REVOKED -> "DOKUMEN DIBATALKAN (REVOKED)"
            else -> "Menunggu Persetujuan"
        }
    }
}

/**
 * Permintaan persetujuan Tanda Tangan Elektronik (TTE) berbasis QR Code
 * pada koleksi Firestore `signature_requests`.
 *
 * Field wajib sesuai spesifikasi:
 * `doc_id`, `doc_title`, `pdf_url`, `requested_by`, `target_signatory`, `status`, `timestamp`.
 */
@Keep
@IgnoreExtraProperties
data class SignatureRequestRecord(
    val id: String = "",
    val docId: String = "",
    val docTitle: String = "",
    val pdfUrl: String = "",
    val requestedBy: String = "",
    val targetSignatory: String = "",
    val status: String = SignatureRequestStatus.PENDING,
    val timestampMillis: Long = System.currentTimeMillis(),
    // Metadata pendukung E-Office & audit persetujuan
    val mailId: String = "",
    val mailType: String = EOfficeMailType.OUTGOING.name,
    val nomorSurat: String = "",
    val perihal: String = "",
    val pengirimTujuan: String = "",
    val tanggal: String = "",
    val requestedByName: String = "",
    val requestedByRole: String = "",
    val targetSignatoryName: String = "",
    val targetSignatoryJabatan: String = "",
    val targetSignatoryRole: String = "",
    val signedPdfUrl: String = "",
    val verifyUrl: String = "",
    val rejectionReason: String = "",
    val authFactor: String = "",
    val approvedAtMillis: Long = 0L,
    val rejectedAtMillis: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    // Audit pembatalan dokumen (Revoke oleh Manajer / Pimpinan)
    val revokedBy: String = "",
    val revokedByRole: String = "",
    val revokedReason: String = "",
    val revokedAtMillis: Long = 0L
) {
    val isPending: Boolean
        get() = SignatureRequestStatus.normalize(status) == SignatureRequestStatus.PENDING

    val isApproved: Boolean
        get() = SignatureRequestStatus.normalize(status) == SignatureRequestStatus.APPROVED

    val isRejected: Boolean
        get() = SignatureRequestStatus.normalize(status) == SignatureRequestStatus.REJECTED

    val isRevoked: Boolean
        get() = SignatureRequestStatus.normalize(status) == SignatureRequestStatus.REVOKED

    val effectivePreviewPdfUrl: String
        get() = if ((isApproved || isRevoked) && signedPdfUrl.isNotBlank()) signedPdfUrl else pdfUrl

    val effectiveVerifyUrl: String
        get() = verifyUrl.ifBlank { QrCodeGenerator.buildVerifyUrl(docId) }

    val submittedAtMillis: Long
        get() = createdAtMillis.takeIf { it > 0L } ?: timestampMillis

    fun elapsedPendingMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val base = submittedAtMillis
        if (base <= 0L) return 0L
        return (nowMillis - base).coerceAtLeast(0L)
    }

    fun isSlaOverdue(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return isPending && elapsedPendingMillis(nowMillis) >= SLA_OVERDUE_THRESHOLD_MS
    }

    /**
     * Memvalidasi apakah permohonan ajuan TTE ini benar-benar diperuntukkan (`peruntukan tujuan pengajuan`)
     * bagi sesi pejabat/personel yang sedang login berdasarkan kecocokan NIP (`targetSignatory`)
     * SEKALIGUS kesesuaian jabatan/slot tujuan pengajuan (`targetSignatoryJabatan` & `targetSignatoryRole`).
     *
     * Aturan:
     * - Sesi akun Admin sistem murni (`isPureSystemAdminSession == true`, mis. `Administrator` / `SuperAdmin`
     *   tanpa jabatan penandatangan fungsional) dikecualikan dari notifikasi ajuan TTE.
     * - Pada sesi `Manajer Pusdalops-PB` (Admin yang juga memiliki tugas penandatanganan dokumen terkait),
     *   permohonan TTE HANYA cocok apabila `targetSignatory` adalah NIP Manajer DAN peruntukan slot/jabatannya
     *   memang untuk `Manajer Pusdalops-PB` (atau `Otoritas Gudang` / dokumen tunggal yang ditujukan ke Manajer),
     *   serta menolak permohonan yang peruntukan slot/jabatannya milik peran lain (`[SLOT:OPERATOR]`,
     *   `[SLOT:KOORD_ADMIN]`, `[SLOT:PENGAWAS]`, `[SLOT:PETUGAS_OPNAME]`, `[SLOT:KURIR_TRC]`, `[SLOT:KOORDINATOR_POSKO]`,
     *   atau role non-Manajer).
     */
    fun isIntendedForSignatorySession(
        activeNip: String,
        activeRole: String,
        isPureSystemAdminSession: Boolean = false
    ): Boolean {
        if (isPureSystemAdminSession) return false
        val normalizedTarget = normalizeNip(targetSignatory)
        val normalizedActive = normalizeNip(activeNip)
        if (normalizedTarget.isBlank() || normalizedActive.isBlank()) return false
        if (!normalizedTarget.equals(normalizedActive, ignoreCase = true)) return false

        val cleanActiveRole = activeRole.trim()
        val jabatanUpper = targetSignatoryJabatan.trim().uppercase(Locale.ROOT)
        val targetRoleClean = targetSignatoryRole.trim()
        val slotTag = Regex("\\[SLOT:([A-Z0-9_]+)]").find(jabatanUpper)?.groupValues?.getOrNull(1).orEmpty()

        val isActiveManajer = com.example.security.UserRole.isManajer(cleanActiveRole)
        val isActiveSupervisor = com.example.security.UserRole.isSupervisor(cleanActiveRole)
        val isActivePengawas = com.example.security.UserRole.isPengawas(cleanActiveRole)
        val isActiveKoordAdmin = com.example.security.UserRole.isKoordAdministrasi(cleanActiveRole)

        if (slotTag.isNotBlank()) {
            return when (slotTag) {
                "MANAJER_PUSDALOPS" -> isActiveManajer
                "SUPERVISOR_PUSDALOPS", "SUPERVISOR" -> isActiveSupervisor
                "OTORITAS_GUDANG" -> isActiveManajer || isActivePengawas
                "PENGAWAS" -> isActivePengawas && !isActiveSupervisor
                "KOORD_ADMIN" -> isActiveKoordAdmin
                "OPERATOR", "OPERATOR_PUSDALOPS" -> !isActiveManajer && !isActivePengawas && !isActiveKoordAdmin
                "PETUGAS_OPNAME" -> !isActiveManajer && !isActivePengawas
                "KURIR_TRC", "KOORDINATOR_POSKO" -> !isActiveManajer && !isActivePengawas && !isActiveKoordAdmin
                else -> true
            }
        }

        if (isActiveManajer) {
            val combinedPurpose = "$targetRoleClean $targetSignatoryJabatan".lowercase(Locale.ROOT)
            val mentionsManajer = combinedPurpose.contains("manajer") || combinedPurpose.contains("otoritas gudang")
            val mentionsNonManajerRole = combinedPurpose.contains("operator") ||
                combinedPurpose.contains("koord. administrasi") ||
                combinedPurpose.contains("koordinator administrasi") ||
                combinedPurpose.contains("pengawas") ||
                combinedPurpose.contains("kepala pelaksana") ||
                combinedPurpose.contains("kalak") ||
                combinedPurpose.contains("sekretaris") ||
                combinedPurpose.contains("tim reaksi cepat") ||
                combinedPurpose.contains("petugas logistik") ||
                combinedPurpose.contains("petugas posko") ||
                combinedPurpose.contains("kurir") ||
                combinedPurpose.contains("koordinator posko")
            if (mentionsNonManajerRole && !mentionsManajer) {
                return false
            }
        }

        return true
    }

    fun formatRelativeSubmittedTime(nowMillis: Long = System.currentTimeMillis()): String {
        val elapsedMs = elapsedPendingMillis(nowMillis)
        val totalMinutes = elapsedMs / 60_000L
        val totalHours = totalMinutes / 60L
        val days = totalHours / 24L
        val remHours = totalHours % 24L
        return when {
            totalMinutes < 1L -> "Baru saja diajukan"
            totalMinutes < 60L -> "Diajukan $totalMinutes menit yang lalu"
            totalHours < 24L -> "Diajukan $totalHours jam yang lalu"
            remHours == 0L -> "Diajukan $days hari yang lalu"
            else -> "Diajukan $days hari $remHours jam yang lalu"
        }
    }

    fun formatSlaStatusLabel(nowMillis: Long = System.currentTimeMillis()): String {
        if (!isPending) return ""
        val elapsedMs = elapsedPendingMillis(nowMillis)
        return if (elapsedMs >= SLA_OVERDUE_THRESHOLD_MS) {
            val overdueHours = ((elapsedMs - SLA_OVERDUE_THRESHOLD_MS) / 3_600_000L).coerceAtLeast(1L)
            "Lewat SLA 24 jam (+$overdueHours jam)"
        } else {
            val remainingMs = (SLA_OVERDUE_THRESHOLD_MS - elapsedMs).coerceAtLeast(0L)
            val remainingHours = remainingMs / 3_600_000L
            if (remainingHours >= 1L) "Batas SLA: $remainingHours jam tersisa" else "Batas SLA: < 1 jam tersisa"
        }
    }

    fun toCreateFirestoreMap(): Map<String, Any> {
        val cleanDocId = docId.trim().take(128)
        return linkedMapOf<String, Any>(
            "id" to id.trim().take(128),
            "doc_id" to cleanDocId,
            "doc_title" to docTitle.trim().take(240),
            "pdf_url" to pdfUrl.trim(),
            "requested_by" to requestedBy.trim().take(64),
            "target_signatory" to targetSignatory.trim().take(64),
            "status" to SignatureRequestStatus.PENDING,
            "timestamp" to timestampMillis,
            "mail_id" to mailId.trim().take(128),
            "mail_type" to mailType.trim().ifBlank { EOfficeMailType.OUTGOING.name }.take(32),
            "nomor_surat" to nomorSurat.trim().take(120),
            "perihal" to perihal.trim().take(500),
            "pengirim_tujuan" to pengirimTujuan.trim().take(200),
            "tanggal" to tanggal.trim().take(40),
            "requested_by_name" to requestedByName.trim().take(150),
            "requested_by_role" to requestedByRole.trim().ifBlank { "Operator Pusdalops-PB" }.take(80),
            "target_signatory_name" to targetSignatoryName.trim().take(150),
            "target_signatory_jabatan" to targetSignatoryJabatan.trim().take(150),
            "target_signatory_role" to targetSignatoryRole.trim().take(80),
            "signed_pdf_url" to "",
            "verify_url" to effectiveVerifyUrl.take(300),
            "rejection_reason" to "",
            "auth_factor" to "",
            "approved_at" to 0L,
            "rejected_at" to 0L,
            "created_at" to FieldValue.serverTimestamp()
        )
    }

    fun toLocalCacheMap(): Map<String, Any> {
        return mapOf(
            "id" to id,
            "doc_id" to docId,
            "doc_title" to docTitle,
            "pdf_url" to pdfUrl,
            "requested_by" to requestedBy,
            "target_signatory" to targetSignatory,
            "status" to status,
            "timestamp" to timestampMillis,
            "mail_id" to mailId,
            "mail_type" to mailType,
            "nomor_surat" to nomorSurat,
            "perihal" to perihal,
            "pengirim_tujuan" to pengirimTujuan,
            "tanggal" to tanggal,
            "requested_by_name" to requestedByName,
            "requested_by_role" to requestedByRole,
            "target_signatory_name" to targetSignatoryName,
            "target_signatory_jabatan" to targetSignatoryJabatan,
            "target_signatory_role" to targetSignatoryRole,
            "signed_pdf_url" to signedPdfUrl,
            "verify_url" to effectiveVerifyUrl,
            "rejection_reason" to rejectionReason,
            "auth_factor" to authFactor,
            "approved_at" to approvedAtMillis,
            "rejected_at" to rejectedAtMillis,
            "created_at" to createdAtMillis,
            "revoked_by" to revokedBy,
            "revoked_by_role" to revokedByRole,
            "revoked_reason" to revokedReason,
            "revoked_at" to revokedAtMillis
        )
    }

    companion object {
        const val COLLECTION_SIGNATURE_REQUESTS = "signature_requests"
        const val SLA_OVERDUE_THRESHOLD_MS: Long = 24L * 60L * 60L * 1000L

        private fun parseMillis(raw: Any?): Long {
            return when (raw) {
                is Timestamp -> raw.toDate().time
                is Number -> raw.toLong()
                is Date -> raw.time
                else -> 0L
            }
        }

        fun normalizeNip(raw: String?): String {
            val cleaned = raw.orEmpty()
                .trim()
                .replace(Regex("^(?i)nip[.:\\s]*"), "")
                .replace(Regex("[\\s\\-]+"), "")
            return if (cleaned == "." || cleaned == "-") "" else cleaned
        }

        fun fromMap(documentId: String, data: Map<String, Any?>): SignatureRequestRecord {
            val resolvedId = (data["id"] as? String)?.ifBlank { documentId } ?: documentId
            val resolvedDocId = (data["doc_id"] as? String)?.ifBlank { resolvedId } ?: resolvedId
            val createdAt = parseMillis(data["created_at"]).let { if (it > 0L) it else System.currentTimeMillis() }
            val ts = parseMillis(data["timestamp"]).let { if (it > 0L) it else createdAt }
            return SignatureRequestRecord(
                id = resolvedId,
                docId = resolvedDocId,
                docTitle = (data["doc_title"] as? String).orEmpty(),
                pdfUrl = (data["pdf_url"] as? String).orEmpty(),
                requestedBy = (data["requested_by"] as? String).orEmpty(),
                targetSignatory = (data["target_signatory"] as? String).orEmpty(),
                status = SignatureRequestStatus.normalize(data["status"] as? String),
                timestampMillis = ts,
                mailId = (data["mail_id"] as? String).orEmpty(),
                mailType = (data["mail_type"] as? String)?.ifBlank { EOfficeMailType.OUTGOING.name }
                    ?: EOfficeMailType.OUTGOING.name,
                nomorSurat = (data["nomor_surat"] as? String).orEmpty(),
                perihal = (data["perihal"] as? String).orEmpty(),
                pengirimTujuan = (data["pengirim_tujuan"] as? String).orEmpty(),
                tanggal = (data["tanggal"] as? String).orEmpty(),
                requestedByName = (data["requested_by_name"] as? String).orEmpty(),
                requestedByRole = (data["requested_by_role"] as? String).orEmpty(),
                targetSignatoryName = (data["target_signatory_name"] as? String).orEmpty(),
                targetSignatoryJabatan = (data["target_signatory_jabatan"] as? String).orEmpty(),
                targetSignatoryRole = (data["target_signatory_role"] as? String).orEmpty(),
                signedPdfUrl = (data["signed_pdf_url"] as? String).orEmpty(),
                verifyUrl = (data["verify_url"] as? String)?.ifBlank { QrCodeGenerator.buildVerifyUrl(resolvedDocId) }
                    ?: QrCodeGenerator.buildVerifyUrl(resolvedDocId),
                rejectionReason = (data["rejection_reason"] as? String).orEmpty(),
                authFactor = (data["auth_factor"] as? String).orEmpty(),
                approvedAtMillis = parseMillis(data["approved_at"]),
                rejectedAtMillis = parseMillis(data["rejected_at"]),
                createdAtMillis = createdAt,
                revokedBy = (data["revoked_by"] as? String).orEmpty(),
                revokedByRole = (data["revoked_by_role"] as? String).orEmpty(),
                revokedReason = (data["revoked_reason"] as? String).orEmpty(),
                revokedAtMillis = parseMillis(data["revoked_at"])
            )
        }
    }
}
