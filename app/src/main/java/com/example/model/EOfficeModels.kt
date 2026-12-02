package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class EOfficeMailType(val collectionName: String, val label: String) {
    INCOMING("incoming_mails", "Surat Masuk"),
    OUTGOING("outgoing_mails", "Surat Keluar")
}

object EOfficeMailStatus {
    const val BARU = "Baru"
    const val DIDISPOSISI = "Didisposisi"
    const val SELESAI = "Selesai"

    val ALL_INCOMING_STATUSES = listOf(BARU, DIDISPOSISI, SELESAI)
    val ALL_OUTGOING_STATUSES = listOf(BARU, SELESAI)

    fun normalize(raw: String?): String {
        return when (raw?.trim()?.lowercase(Locale.ROOT)) {
            "didisposisi", "disposisi" -> DIDISPOSISI
            "selesai", "tuntas", "completed" -> SELESAI
            else -> BARU
        }
    }
}

object TteWorkflowStatus {
    const val NONE = "NONE"
    const val PENDING = "PENDING"
    const val APPROVED = "APPROVED"
    const val REJECTED = "REJECTED"
    const val REVOKED = "REVOKED"

    fun normalize(raw: String?): String {
        return when (raw?.trim()?.uppercase(Locale.ROOT)) {
            PENDING -> PENDING
            APPROVED -> APPROVED
            REJECTED -> REJECTED
            REVOKED, "DIBATALKAN", "DICABUT" -> REVOKED
            else -> NONE
        }
    }
}

@Keep
@IgnoreExtraProperties
data class EOfficeMailRecord(
    val id: String = "",
    val mailType: EOfficeMailType = EOfficeMailType.INCOMING,
    val nomorSurat: String = "",
    val tanggal: String = "",
    val pengirimTujuan: String = "",
    val perihal: String = "",
    val fileUrl: String = "",
    val fileName: String = "",
    val fileMimeType: String = "",
    val status: String = EOfficeMailStatus.BARU,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val createdBy: String = "",
    val createdByNip: String = "",
    val createdByRole: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val updatedByRole: String = "",
    val isAutoNumber: Boolean = false,
    // Disposisi fields (Surat Masuk)
    val disposisiPenerimaNama: String = "",
    val disposisiPenerimaNip: String = "",
    val disposisiPenerimaRole: String = "",
    val disposisiInstruksi: String = "",
    val disposisiBy: String = "",
    val disposisiByNip: String = "",
    val disposisiByRole: String = "",
    val disposisiAtMillis: Long = 0L,
    // Penyelesaian fields
    val selesaiBy: String = "",
    val selesaiByNip: String = "",
    val selesaiByRole: String = "",
    val selesaiCatatan: String = "",
    val selesaiAtMillis: Long = 0L,
    // Tanda Tangan Elektronik (TTE) berbasis QR Code + Alur Persetujuan Pejabat
    val tteDocId: String = "",
    val tteVerifyUrl: String = "",
    val tteStatus: String = TteWorkflowStatus.NONE,
    val tteRequestId: String = "",
    val tteTargetSignatory: String = "",
    val tteTargetSignatoryName: String = "",
    val tteRejectionReason: String = ""
) {
    val isPdfAttachment: Boolean
        get() = fileMimeType.contains("pdf", ignoreCase = true) ||
            fileName.endsWith(".pdf", ignoreCase = true) ||
            fileUrl.contains(".pdf", ignoreCase = true)

    val hasAttachment: Boolean
        get() = fileUrl.isNotBlank()

    val isTteApproved: Boolean
        get() = TteWorkflowStatus.normalize(tteStatus) == TteWorkflowStatus.APPROVED ||
            (tteDocId.isNotBlank() && TteWorkflowStatus.normalize(tteStatus) == TteWorkflowStatus.NONE)

    val isTtePending: Boolean
        get() = TteWorkflowStatus.normalize(tteStatus) == TteWorkflowStatus.PENDING

    val isTteRejected: Boolean
        get() = TteWorkflowStatus.normalize(tteStatus) == TteWorkflowStatus.REJECTED

    val isTteRevoked: Boolean
        get() = TteWorkflowStatus.normalize(tteStatus) == TteWorkflowStatus.REVOKED

    fun toCreateFirestoreMap(): Map<String, Any> {
        val base = linkedMapOf<String, Any>(
            "id" to id,
            "nomor_surat" to nomorSurat.trim().take(120),
            "tanggal" to tanggal.trim().take(40),
            "pengirim_tujuan" to pengirimTujuan.trim().take(200),
            "perihal" to perihal.trim().take(500),
            "file_url" to fileUrl.trim(),
            "file_name" to fileName.trim().take(200),
            "file_mime_type" to fileMimeType.trim().take(100),
            "status" to EOfficeMailStatus.normalize(status),
            "created_at" to FieldValue.serverTimestamp(),
            "created_by" to createdBy.trim().take(150),
            "created_by_nip" to createdByNip.trim().take(64),
            "created_by_role" to createdByRole.trim().ifBlank { "Operator Pusdalops-PB" }.take(80),
            "updated_at" to System.currentTimeMillis(),
            "updated_by_role" to updatedByRole.ifBlank { createdByRole }.trim().take(80)
        )
        if (mailType == EOfficeMailType.OUTGOING) {
            base["is_auto_number"] = isAutoNumber
            if (tteDocId.isNotBlank()) {
                base["tte_doc_id"] = tteDocId.trim().take(128)
            }
            if (tteVerifyUrl.isNotBlank()) {
                base["tte_verify_url"] = tteVerifyUrl.trim().take(300)
            }
            val normalizedTte = TteWorkflowStatus.normalize(tteStatus)
            if (normalizedTte != TteWorkflowStatus.NONE) {
                base["tte_status"] = normalizedTte
            }
            if (tteRequestId.isNotBlank()) {
                base["tte_request_id"] = tteRequestId.trim().take(128)
            }
            if (tteTargetSignatory.isNotBlank()) {
                base["tte_target_signatory"] = tteTargetSignatory.trim().take(64)
            }
            if (tteTargetSignatoryName.isNotBlank()) {
                base["tte_target_signatory_name"] = tteTargetSignatoryName.trim().take(150)
            }
            if (tteRejectionReason.isNotBlank()) {
                base["tte_rejection_reason"] = tteRejectionReason.trim().take(500)
            }
            if (EOfficeMailStatus.normalize(status) == EOfficeMailStatus.SELESAI) {
                base["selesai_by"] = selesaiBy.ifBlank { createdBy }.trim().take(150)
                base["selesai_by_nip"] = selesaiByNip.ifBlank { createdByNip }.trim().take(64)
                base["selesai_by_role"] = selesaiByRole.ifBlank { createdByRole }.trim().take(80)
                base["selesai_catatan"] = selesaiCatatan.trim().take(1000)
                base["selesai_at"] = if (selesaiAtMillis > 0L) selesaiAtMillis else System.currentTimeMillis()
            }
        }
        return base
    }

    fun toLocalSerializationMap(): Map<String, Any> {
        return mapOf(
            "id" to id,
            "mail_type" to mailType.name,
            "nomor_surat" to nomorSurat,
            "tanggal" to tanggal,
            "pengirim_tujuan" to pengirimTujuan,
            "perihal" to perihal,
            "file_url" to fileUrl,
            "file_name" to fileName,
            "file_mime_type" to fileMimeType,
            "status" to status,
            "created_at" to createdAtMillis,
            "created_by" to createdBy,
            "created_by_nip" to createdByNip,
            "created_by_role" to createdByRole,
            "updated_at" to updatedAtMillis,
            "updated_by_role" to updatedByRole,
            "is_auto_number" to isAutoNumber,
            "disposisi_penerima_nama" to disposisiPenerimaNama,
            "disposisi_penerima_nip" to disposisiPenerimaNip,
            "disposisi_penerima_role" to disposisiPenerimaRole,
            "disposisi_instruksi" to disposisiInstruksi,
            "disposisi_by" to disposisiBy,
            "disposisi_by_nip" to disposisiByNip,
            "disposisi_by_role" to disposisiByRole,
            "disposisi_at" to disposisiAtMillis,
            "selesai_by" to selesaiBy,
            "selesai_by_nip" to selesaiByNip,
            "selesai_by_role" to selesaiByRole,
            "selesai_catatan" to selesaiCatatan,
            "selesai_at" to selesaiAtMillis,
            "tte_doc_id" to tteDocId,
            "tte_verify_url" to tteVerifyUrl,
            "tte_status" to tteStatus,
            "tte_request_id" to tteRequestId,
            "tte_target_signatory" to tteTargetSignatory,
            "tte_target_signatory_name" to tteTargetSignatoryName,
            "tte_rejection_reason" to tteRejectionReason
        )
    }

    companion object {
        fun todayIsoDate(nowMillis: Long = System.currentTimeMillis()): String {
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        }

        fun generateAutoOutgoingNumber(existingCount: Int, nowMillis: Long = System.currentTimeMillis()): String {
            val seq = (existingCount + 1).coerceAtLeast(1)
            val seqStr = seq.toString().padStart(3, '0')
            val monthNum = SimpleDateFormat("MM", Locale.US).format(Date(nowMillis)).toIntOrNull() ?: 1
            val year = SimpleDateFormat("yyyy", Locale.US).format(Date(nowMillis))
            val romanMonths = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII")
            val roman = romanMonths.getOrElse(monthNum - 1) { "XII" }
            return "360/$seqStr/BPBD-MMK/$roman/$year"
        }

        private fun parseTimestampMillis(raw: Any?): Long {
            return when (raw) {
                is Timestamp -> raw.toDate().time
                is Number -> raw.toLong()
                is Date -> raw.time
                else -> 0L
            }
        }

        fun fromMap(
            docId: String,
            mailType: EOfficeMailType,
            data: Map<String, Any?>
        ): EOfficeMailRecord {
            val createdAt = parseTimestampMillis(data["created_at"]).let {
                if (it > 0L) it else System.currentTimeMillis()
            }
            val updatedAt = parseTimestampMillis(data["updated_at"]).let {
                if (it > 0L) it else createdAt
            }
            val parsedTteDocId = (data["tte_doc_id"] as? String).orEmpty()
            val rawTteStatus = (data["tte_status"] as? String).orEmpty()
            val resolvedTteStatus = if (rawTteStatus.isNotBlank()) {
                TteWorkflowStatus.normalize(rawTteStatus)
            } else if (parsedTteDocId.isNotBlank()) {
                TteWorkflowStatus.APPROVED
            } else {
                TteWorkflowStatus.NONE
            }
            return EOfficeMailRecord(
                id = (data["id"] as? String)?.ifBlank { docId } ?: docId,
                mailType = mailType,
                nomorSurat = (data["nomor_surat"] as? String).orEmpty(),
                tanggal = (data["tanggal"] as? String).orEmpty(),
                pengirimTujuan = (data["pengirim_tujuan"] as? String).orEmpty(),
                perihal = (data["perihal"] as? String).orEmpty(),
                fileUrl = (data["file_url"] as? String).orEmpty(),
                fileName = (data["file_name"] as? String).orEmpty(),
                fileMimeType = (data["file_mime_type"] as? String).orEmpty(),
                status = EOfficeMailStatus.normalize(data["status"] as? String),
                createdAtMillis = createdAt,
                createdBy = (data["created_by"] as? String).orEmpty(),
                createdByNip = (data["created_by_nip"] as? String).orEmpty(),
                createdByRole = (data["created_by_role"] as? String).orEmpty(),
                updatedAtMillis = updatedAt,
                updatedByRole = (data["updated_by_role"] as? String).orEmpty(),
                isAutoNumber = (data["is_auto_number"] as? Boolean) ?: false,
                disposisiPenerimaNama = (data["disposisi_penerima_nama"] as? String).orEmpty(),
                disposisiPenerimaNip = (data["disposisi_penerima_nip"] as? String).orEmpty(),
                disposisiPenerimaRole = (data["disposisi_penerima_role"] as? String).orEmpty(),
                disposisiInstruksi = (data["disposisi_instruksi"] as? String).orEmpty(),
                disposisiBy = (data["disposisi_by"] as? String).orEmpty(),
                disposisiByNip = (data["disposisi_by_nip"] as? String).orEmpty(),
                disposisiByRole = (data["disposisi_by_role"] as? String).orEmpty(),
                disposisiAtMillis = parseTimestampMillis(data["disposisi_at"]),
                selesaiBy = (data["selesai_by"] as? String).orEmpty(),
                selesaiByNip = (data["selesai_by_nip"] as? String).orEmpty(),
                selesaiByRole = (data["selesai_by_role"] as? String).orEmpty(),
                selesaiCatatan = (data["selesai_catatan"] as? String).orEmpty(),
                selesaiAtMillis = parseTimestampMillis(data["selesai_at"]),
                tteDocId = parsedTteDocId,
                tteVerifyUrl = (data["tte_verify_url"] as? String).orEmpty(),
                tteStatus = resolvedTteStatus,
                tteRequestId = (data["tte_request_id"] as? String).orEmpty(),
                tteTargetSignatory = (data["tte_target_signatory"] as? String).orEmpty(),
                tteTargetSignatoryName = (data["tte_target_signatory_name"] as? String).orEmpty(),
                tteRejectionReason = (data["tte_rejection_reason"] as? String).orEmpty()
            )
        }
    }
}

data class EOfficeOfficerOption(
    val id: String,
    val nip: String,
    val fullName: String,
    val role: String,
    val unit: String
) {
    val displayLabel: String
        get() = if (nip.isNotBlank()) {
            "$fullName ($role • NIP. $nip)"
        } else {
            "$fullName ($role)"
        }
}
