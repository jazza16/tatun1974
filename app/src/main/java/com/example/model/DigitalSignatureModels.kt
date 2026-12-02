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
    val createdBy: String = "",
    val createdByRole: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val effectiveVerifyUrl: String
        get() = verifyUrl.ifBlank { QrCodeGenerator.buildVerifyUrl(docId) }

    val isValidStatus: Boolean
        get() = status.equals(DigitalSignatureStatus.VALID, ignoreCase = true)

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
            "created_by" to createdBy,
            "created_by_role" to createdByRole,
            "created_at" to createdAtMillis
        )
    }

    companion object {
        const val COLLECTION_DIGITAL_SIGNATURES = "digital_signatures"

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
                createdBy = (data["created_by"] as? String).orEmpty(),
                createdByRole = (data["created_by_role"] as? String).orEmpty(),
                createdAtMillis = parseMillis(data["created_at"]).let {
                    if (it > 0L) it else System.currentTimeMillis()
                }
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
    data class Revoked(val record: DigitalSignatureRecord) : SignatureVerificationResult()
    data class NotFound(val docId: String) : SignatureVerificationResult()
    data class InvalidFormat(val rawInput: String) : SignatureVerificationResult()
    data class Error(val message: String) : SignatureVerificationResult()
}
