package com.example.model

import androidx.annotation.Keep
import com.example.util.QrCodeGenerator
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DigitalSignatureStatus {
    const val VALID = "VALID"
    const val REVOKED = "REVOKED"
}

object TteLegalClassification {
    const val INTERNAL_BPBD_LABEL = "TTE Internal BPBD Kabupaten Mukomuko"
    const val INTERNAL_BPBD_BADGE = "TTE INTERNAL BPBD MUKOMUKO"
    const val INTERNAL_BPBD_SCOPE =
        "TTE Internal BPBD — Sah untuk verifikasi keaslian internal & koordinasi lintas instansi di wilayah Kabupaten Mukomuko."
    const val BSRE_DISTINCTION_NOTE =
        "Catatan Hukum: QR Code ini adalah TTE Internal BPBD (bukan TTE Tersertifikasi BSrE). Untuk dokumen yang membutuhkan kekuatan hukum mutlak di pengadilan atau tingkat nasional, diperlukan TTE Tersertifikasi BSrE (Badan Siber dan Sandi Negara)."
}

@Keep
@IgnoreExtraProperties
data class DigitalSignatureRecord(
    val docId: String = "",
    val namaPejabat: String = "",
    val jabatan: String = "",
    val tanggalTtd: String = "",
    val status: String = DigitalSignatureStatus.VALID,
    val nipPejabat: String = "",
    val nomorSurat: String = "",
    val jenisDokumen: String = "",
    val perihal: String = "",
    val mailId: String = "",
    val verifyUrl: String = "",
    val tteLevel: String = TteLegalClassification.INTERNAL_BPBD_LABEL,
    val createdBy: String = "",
    val createdByRole: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    // Audit pembatalan dokumen (Revoke oleh Manajer / Pimpinan)
    val revokedBy: String = "",
    val revokedByNip: String = "",
    val revokedByRole: String = "",
    val revokedReason: String = "",
    val revokedAtMillis: Long = 0L
) {
    val effectiveVerifyUrl: String
        get() = verifyUrl.ifBlank { QrCodeGenerator.buildVerifyUrl(docId) }

    val effectiveTteLevel: String
        get() = tteLevel.ifBlank { TteLegalClassification.INTERNAL_BPBD_LABEL }

    val isValidStatus: Boolean
        get() = status.equals(DigitalSignatureStatus.VALID, ignoreCase = true)

    val isRevokedStatus: Boolean
        get() = status.equals(DigitalSignatureStatus.REVOKED, ignoreCase = true)

    fun toCreateFirestoreMap(): Map<String, Any> {
        return mapOf(
            "doc_id" to docId.trim().take(128),
            "nama_pejabat" to namaPejabat.trim().take(150),
            "jabatan" to jabatan.trim().take(150),
            "tanggal_ttd" to tanggalTtd.trim().take(64),
            "status" to if (status.equals(DigitalSignatureStatus.REVOKED, ignoreCase = true)) {
                DigitalSignatureStatus.REVOKED
            } else {
                DigitalSignatureStatus.VALID
            },
            "nip_pejabat" to nipPejabat.trim().take(64),
            "nomor_surat" to nomorSurat.trim().take(120),
            "jenis_dokumen" to jenisDokumen.trim().take(60),
            "perihal" to perihal.trim().take(500),
            "mail_id" to mailId.trim().take(128),
            "verify_url" to effectiveVerifyUrl.take(300),
            "tte_level" to effectiveTteLevel.take(120),
            "created_by" to createdBy.trim().take(150),
            "created_by_role" to createdByRole.trim().ifBlank { "Operator Pusdalops-PB" }.take(80),
            "created_at" to FieldValue.serverTimestamp()
        )
    }

    fun toLocalCacheMap(): Map<String, Any> {
        return mapOf(
            "doc_id" to docId,
            "nama_pejabat" to namaPejabat,
            "jabatan" to jabatan,
            "tanggal_ttd" to tanggalTtd,
            "status" to status,
            "nip_pejabat" to nipPejabat,
            "nomor_surat" to nomorSurat,
            "jenis_dokumen" to jenisDokumen,
            "perihal" to perihal,
            "mail_id" to mailId,
            "verify_url" to effectiveVerifyUrl,
            "tte_level" to effectiveTteLevel,
            "created_by" to createdBy,
            "created_by_role" to createdByRole,
            "created_at" to createdAtMillis,
            "revoked_by" to revokedBy,
            "revoked_by_nip" to revokedByNip,
            "revoked_by_role" to revokedByRole,
            "revoked_reason" to revokedReason,
            "revoked_at" to revokedAtMillis
        )
    }

    companion object {
        const val COLLECTION_DIGITAL_SIGNATURES = "digital_signatures"

        /**
         * Memasking 8 digit terakhir NIP ASN untuk perlindungan data pribadi di Ruang Publik.
         * Contoh: "197401282006041006" -> "1974012820********"
         */
        fun maskPublicNipLast8(rawNip: String): String {
            val cleaned = rawNip
                .trim()
                .replace(Regex("^NIP\\.?\\s*", RegexOption.IGNORE_CASE), "")
                .replace(Regex("[\\s\\-]+"), "")
            if (cleaned.isBlank() || cleaned == "-") return "-"
            return when {
                cleaned.length > 8 -> cleaned.dropLast(8) + "********"
                cleaned.length > 4 -> cleaned.take(2) + "*".repeat(cleaned.length - 2)
                else -> "********"
            }
        }

        /**
         * Memasking NIP ASN 12-18 digit yang mungkin tertanam pada teks bebas (mis. field revokedBy).
         */
        fun maskEmbeddedNipsLast8(rawText: String): String {
            if (rawText.isBlank()) return rawText
            val nipRegex = Regex("\\b\\d{12,18}\\b")
            return nipRegex.replace(rawText) { match ->
                maskPublicNipLast8(match.value)
            }
        }

        fun formatSignatureDateWib(nowMillis: Long = System.currentTimeMillis()): String {
            return try {
                SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Jakarta")
                }.format(Date(nowMillis))
            } catch (_: Exception) {
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(nowMillis))
            }
        }

        private fun parseMillis(raw: Any?): Long {
            return when (raw) {
                is Timestamp -> raw.toDate().time
                is Number -> raw.toLong()
                is Date -> raw.time
                else -> 0L
            }
        }

        fun fromMap(docId: String, data: Map<String, Any?>): DigitalSignatureRecord {
            val resolvedDocId = (data["doc_id"] as? String)?.ifBlank { docId } ?: docId
            return DigitalSignatureRecord(
                docId = resolvedDocId,
                namaPejabat = (data["nama_pejabat"] as? String).orEmpty(),
                jabatan = (data["jabatan"] as? String).orEmpty(),
                tanggalTtd = (data["tanggal_ttd"] as? String).orEmpty(),
                status = (data["status"] as? String)?.ifBlank { DigitalSignatureStatus.VALID }
                    ?: DigitalSignatureStatus.VALID,
                nipPejabat = (data["nip_pejabat"] as? String).orEmpty(),
                nomorSurat = (data["nomor_surat"] as? String).orEmpty(),
                jenisDokumen = (data["jenis_dokumen"] as? String).orEmpty(),
                perihal = (data["perihal"] as? String).orEmpty(),
                mailId = (data["mail_id"] as? String).orEmpty(),
                verifyUrl = (data["verify_url"] as? String)?.ifBlank { QrCodeGenerator.buildVerifyUrl(resolvedDocId) }
                    ?: QrCodeGenerator.buildVerifyUrl(resolvedDocId),
                tteLevel = (data["tte_level"] as? String)?.ifBlank { TteLegalClassification.INTERNAL_BPBD_LABEL }
                    ?: TteLegalClassification.INTERNAL_BPBD_LABEL,
                createdBy = (data["created_by"] as? String).orEmpty(),
                createdByRole = (data["created_by_role"] as? String).orEmpty(),
                createdAtMillis = parseMillis(data["created_at"]).let {
                    if (it > 0L) it else System.currentTimeMillis()
                },
                revokedBy = (data["revoked_by"] as? String).orEmpty(),
                revokedByNip = (data["revoked_by_nip"] as? String).orEmpty(),
                revokedByRole = (data["revoked_by_role"] as? String).orEmpty(),
                revokedReason = (data["revoked_reason"] as? String).orEmpty(),
                revokedAtMillis = parseMillis(data["revoked_at"])
            )
        }
    }
}

sealed class SignatureVerificationResult {
    data class Valid(
        val record: DigitalSignatureRecord,
        val verifiedByFirebaseServer: Boolean = true,
        val verifiedAtWib: String = DigitalSignatureRecord.formatSignatureDateWib(),
        val firestoreProjectId: String = "jazzakallah"
    ) : SignatureVerificationResult()

    data class Revoked(
        val record: DigitalSignatureRecord,
        val verifiedByFirebaseServer: Boolean = true,
        val verifiedAtWib: String = DigitalSignatureRecord.formatSignatureDateWib(),
        val firestoreProjectId: String = "jazzakallah"
    ) : SignatureVerificationResult()

    data class NotFound(val docId: String) : SignatureVerificationResult()
    data class InvalidFormat(val rawInput: String) : SignatureVerificationResult()
    data class Error(val message: String) : SignatureVerificationResult()
}
