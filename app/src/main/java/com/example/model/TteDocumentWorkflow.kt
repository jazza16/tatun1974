package com.example.model

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Kategori resmi seluruh dokumen BPBD Kabupaten Mukomuko yang membutuhkan
 * alur persetujuan Tanda Tangan Elektronik (TTE) QR Code oleh ASN/Pejabat berwenang.
 *
 * Panjang kode dijaga <= 32 karakter agar sesuai skema `signature_requests.mail_type`
 * di Firestore Security Rules, dan label <= 60 karakter agar sesuai `digital_signatures.jenis_dokumen`.
 */
object TteDocumentCategory {
    const val OUTGOING_MAIL = "OUTGOING"
    const val SPT_TRC = "SPT_TRC"
    const val SURAT_JALAN_LOGISTIK = "SURAT_JALAN"
    const val SURAT_TUGAS_RELAWAN = "SURAT_TUGAS_RELAWAN"
    const val LAPORAN_HARIAN = "LAPORAN_HARIAN"
    const val REKAP_LAPORAN_BENCANA = "REKAP_LAPORAN"
    const val LAPORAN_DALA = "LAPORAN_DALA"
    const val BERITA_ACARA_OPNAME = "STOCK_OPNAME"
    const val ANALISIS_TREN_BENCANA = "TREN_BENCANA"
    const val DIREKTORI_RELAWAN = "DIREKTORI_RELAWAN"
    const val SOP_OPERASIONAL = "SOP_OPERASIONAL"
    const val BULETIN_CUACA_BMKG = "PRAKIRAAN_BMKG"
    const val PETA_CUACA_15_KECAMATAN = "PETA_CUACA"
    const val DOKUMEN_TEKNIS_LITERASI = "DOK_TEKNIS"
    const val PROPOSAL_KERJASAMA_DEV = "PROPOSAL_KERJASAMA_DEV"
    const val NASKAH_PRESENTASI_DEV = "NASKAH_PRESENTASI_DEV"
    const val FORM_RAPID_TRC = "FORM_RAPID_TRC"

    const val KETUA_TRC_JABATAN_LABEL = "Ketua TRC BPBD Kabupaten Mukomuko"

    const val DEVELOPER_ROLE_TITLE = "ARSITEK SISTEM"
    const val DEVELOPER_PERSONAL_NAME = "HITATUN ARAZAK"
    const val DEVELOPER_HANDLE = "tathoenz_arazak"
    const val DEVELOPER_IDENTITY_SUB = "Pengembang Mandiri • SIPAGAR KITA"
    const val DEVELOPER_JABATAN_LABEL = "ARSITEK SISTEM (Pengembang Mandiri SIPAGAR KITA)"

    private val DEVELOPER_DOC_KEYS = setOf(
        "DOK_TEKNIS_DOK_TEKNIS_ALUR_SIPAGAR",
        "DOK_TEKNIS_KEYNOTE_LAUNCHING_SIPAGAR",
        "DOK_TEKNIS_KEYNOTE_LAUNCHING_SIPAGAR_KITA",
        "SOP_OPERASIONAL_BPBD_MUKOMUKO_V1",
        "DOK_TEKNIS_PROPOSAL_KERJASAMA_MANDIRI_SIPAGAR",
        "PROPOSAL_KERJASAMA_DEV_PROPOSAL_KERJASAMA_MANDIRI_SIPAGAR",
        "DOK_TEKNIS_NASKAH_RINGKAS_PRESENTASI_SIPAGAR",
        "NASKAH_PRESENTASI_DEV_NASKAH_RINGKAS_PRESENTASI_SIPAGAR"
    )

    fun isDeveloperDocumentKey(mailId: String?, category: String? = null): Boolean {
        val cleanKey = mailId?.trim()?.uppercase(Locale.ROOT).orEmpty()
        val cleanCat = category?.trim()?.uppercase(Locale.ROOT).orEmpty()
        return cleanKey in DEVELOPER_DOC_KEYS ||
            cleanCat == PROPOSAL_KERJASAMA_DEV ||
            cleanCat == NASKAH_PRESENTASI_DEV ||
            cleanCat == SOP_OPERASIONAL ||
            (cleanCat == DOKUMEN_TEKNIS_LITERASI &&
                (cleanKey.contains("DOK_TEKNIS_ALUR") || cleanKey.contains("KEYNOTE_LAUNCHING")))
    }

    fun isFormRapidTrc(mailId: String?, category: String? = null): Boolean {
        val cleanKey = mailId?.trim()?.uppercase(Locale.ROOT).orEmpty()
        val cleanCat = category?.trim()?.uppercase(Locale.ROOT).orEmpty()
        return cleanCat == FORM_RAPID_TRC || cleanKey.startsWith("${FORM_RAPID_TRC}_")
    }

    fun toDisplayLabel(code: String?): String = when (code?.trim()?.uppercase(Locale.ROOT)) {
        OUTGOING_MAIL -> "Surat Keluar"
        "INCOMING" -> "Dokumen E-Office"
        SPT_TRC -> "Surat Perintah Tugas (SPT) TRC"
        FORM_RAPID_TRC -> "Laporan Kaji Cepat (Form Rapid TRC)"
        SURAT_JALAN_LOGISTIK -> "Surat Jalan Logistik & Serah Terima"
        SURAT_TUGAS_RELAWAN -> "Surat Tugas Relawan BPBD"
        LAPORAN_HARIAN -> "Laporan Harian Pusdalops-PB"
        REKAP_LAPORAN_BENCANA -> "Rekapitulasi Laporan Bencana"
        LAPORAN_DALA -> "Laporan Pasca Bencana (DaLA)"
        BERITA_ACARA_OPNAME -> "Berita Acara Stock Opname BMN/BMD"
        ANALISIS_TREN_BENCANA -> "Laporan Tren Bencana Bulanan"
        DIREKTORI_RELAWAN -> "Direktori Relawan Kebencanaan"
        SOP_OPERASIONAL -> "Referensi SOP Sistem (Arsitek Sistem)"
        BULETIN_CUACA_BMKG -> "Tabel Prakiraan Cuaca BMKG 15 Kecamatan"
        PETA_CUACA_15_KECAMATAN -> "Buletin Peta Cuaca 15 Kecamatan"
        DOKUMEN_TEKNIS_LITERASI -> "Dokumen Teknis & Alur (Arsitek Sistem)"
        PROPOSAL_KERJASAMA_DEV -> "Proposal Kerja Sama Mandiri (Arsitek Sistem)"
        NASKAH_PRESENTASI_DEV -> "Naskah Presentasi Pimpinan (Arsitek Sistem)"
        else -> "Dokumen Resmi BPBD"
    }

    /**
     * Membentuk `documentKey` yang stabil, unik, dan aman untuk disimpan pada `signature_requests.mail_id`
     * (maks. 128 karakter, alfanumerik/underscore/dash).
     */
    fun buildStableKey(category: String, rawId: String): String {
        val cleanCat = category.trim().uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9_]"), "_").take(24)
        val cleanId = rawId.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "DOC" }.take(92)
        return "${cleanCat}_${cleanId}".take(128)
    }

    fun writeDraftPdfBytesToTempFile(
        context: Context,
        safeFileName: String,
        pdfBytes: ByteArray
    ): File {
        val dir = File(context.cacheDir, "tte_draft_pdfs").apply {
            if (!exists()) mkdirs()
        }
        val cleanName = safeFileName.replace(Regex("[^A-Za-z0-9_.-]"), "_").ifBlank {
            "draft_tte_${System.currentTimeMillis()}.pdf"
        }
        val finalName = if (cleanName.endsWith(".pdf", ignoreCase = true)) cleanName else "$cleanName.pdf"
        val outFile = File(dir, finalName)
        FileOutputStream(outFile).use { fos ->
            fos.write(pdfBytes)
            fos.flush()
        }
        return outFile
    }

    /**
     *Menyelesaikan konfigurasi daftar penandatangan resmi (1, 2, 3, 4 atau lebih penandatangan)
     * untuk sebuah dokumen sehingga pengajuan TTE dapat dikirim sekaligus (auto-request)
     * ke masing-masing akun ASN terkait berdasarkan NIP.
     */
    fun resolveDefaultSignatoryTargets(
        context: Context,
        spec: TteDocumentDraftSpec
    ): List<TteSignatoryTarget> {
        if (spec.signatoryTargets.isNotEmpty()) {
            return spec.signatoryTargets
        }
        val settings = com.example.data.repository.DocumentSettingsRepository.getCachedOrDefaultSettings(context)
        val signatories = com.example.data.repository.DocumentSettingsRepository.resolveSignatories(context, settings)
        val koord = signatories[DocumentSettings.SLOT_KOORD_ADMIN]
        val manajer = signatories[DocumentSettings.SLOT_MANAJER_PUSDALOPS]
        val pengawas = signatories[DocumentSettings.SLOT_PENGAWAS]

        val officerAuth = com.example.data.local.OfficerAuthManager(context)
        val activeRole = officerAuth.getOfficerRole().trim()
        val isActiveNonOperatorTier = com.example.security.UserRole.isManajer(activeRole) ||
            com.example.security.UserRole.isPengawas(activeRole) ||
            com.example.security.UserRole.isKoordAdministrasi(activeRole) ||
            officerAuth.isAdministratorSessionActive()
        val defaultOperatorName = "YUDHA SOFRIANTO, S.A.P."
        val defaultOperatorNip = "199807202025061002"
        val activeName = if (isActiveNonOperatorTier) {
            defaultOperatorName
        } else {
            officerAuth.getOfficerName().ifBlank { defaultOperatorName }
        }
        val resolvedOp = com.example.data.repository.DocumentSettingsRepository.resolveOfficerIdentity(
            context = context,
            rawName = activeName,
            settings = settings
        )
        val rawOpNip = SignatureRequestRecord.normalizeNip(resolvedOp.nipLine)
            .ifBlank {
                if (isActiveNonOperatorTier) defaultOperatorNip
                else SignatureRequestRecord.normalizeNip(officerAuth.getOfficerBadgeId())
            }
        val manajerNip = SignatureRequestRecord.normalizeNip(manajer?.nipLine.orEmpty()).ifBlank { "197401282006041006" }
        val koordNip = SignatureRequestRecord.normalizeNip(koord?.nipLine.orEmpty()).ifBlank { "197903122006041007" }
        val pengawasNip = SignatureRequestRecord.normalizeNip(pengawas?.nipLine.orEmpty()).ifBlank { "197906072006041011" }
        val isOpNipCollidingWithHigherSlot = rawOpNip.isBlank() ||
            rawOpNip.equals(manajerNip, ignoreCase = true) ||
            rawOpNip.equals(koordNip, ignoreCase = true) ||
            rawOpNip.equals(pengawasNip, ignoreCase = true)
        val opNip = if (isOpNipCollidingWithHigherSlot) defaultOperatorNip else rawOpNip
        val opFullName = if (isOpNipCollidingWithHigherSlot) {
            defaultOperatorName
        } else {
            resolvedOp.formattedName.takeIf { it.isNotBlank() && it != "-" } ?: defaultOperatorName
        }

        fun toTarget(
            slotKey: String,
            defaultLabel: String,
            sig: ResolvedSignatory?,
            defaultRole: String,
            fallbackName: String,
            fallbackNip: String
        ): TteSignatoryTarget {
            val cleanNip = SignatureRequestRecord.normalizeNip(sig?.nipLine.orEmpty()).ifBlank { fallbackNip }
            val label = listOfNotNull(
                sig?.roleLine1?.takeIf { it.isNotBlank() },
                sig?.roleLine2?.takeIf { it.isNotBlank() }
            ).joinToString(" ").ifBlank { defaultLabel }
            val candidateName = sig?.formattedName?.trim().orEmpty()
            val finalName = if (candidateName.isBlank() || candidateName == "-") fallbackName else candidateName
            return TteSignatoryTarget(
                slotKey = slotKey,
                roleLabel = label,
                fullName = finalName,
                nip = cleanNip,
                role = defaultRole
            )
        }

        return when (spec.category.trim().uppercase(Locale.ROOT)) {
            LAPORAN_HARIAN -> listOf(
                TteSignatoryTarget(
                    slotKey = DocumentSettings.SLOT_OPERATOR,
                    roleLabel = "Operator Pusdalops-PB",
                    fullName = opFullName,
                    nip = opNip,
                    role = "Operator Pusdalops-PB"
                ),
                toTarget(
                    slotKey = DocumentSettings.SLOT_KOORD_ADMIN,
                    defaultLabel = "Koord. Administrasi Pusdalops-PB",
                    sig = koord,
                    defaultRole = "Koord. Administrasi",
                    fallbackName = "AAN FITRADINATA, SE",
                    fallbackNip = "197903122006041007"
                ),
                toTarget(
                    slotKey = DocumentSettings.SLOT_MANAJER_PUSDALOPS,
                    defaultLabel = "Manajer Pusdalops PB BPBD Mukomuko",
                    sig = manajer,
                    defaultRole = "Manajer Pusdalops-PB",
                    fallbackName = "HITATUN ARAZAK",
                    fallbackNip = "197401282006041006"
                ),
                toTarget(
                    slotKey = DocumentSettings.SLOT_PENGAWAS,
                    defaultLabel = "Pengawas Kepala Pelaksana BPBD Mukomuko",
                    sig = pengawas,
                    defaultRole = "Pengawas",
                    fallbackName = "RURI IRWANDI, ST, MT",
                    fallbackNip = "197906072006041011"
                )
            )

            LAPORAN_DALA,
            REKAP_LAPORAN_BENCANA -> listOf(
                toTarget(
                    slotKey = DocumentSettings.SLOT_KOORD_ADMIN,
                    defaultLabel = "Koord. Administrasi Pusdalops-PB",
                    sig = koord,
                    defaultRole = "Koord. Administrasi",
                    fallbackName = "AAN FITRADINATA, SE",
                    fallbackNip = "197903122006041007"
                ),
                toTarget(
                    slotKey = DocumentSettings.SLOT_MANAJER_PUSDALOPS,
                    defaultLabel = "Manajer Pusdalops PB BPBD Mukomuko",
                    sig = manajer,
                    defaultRole = "Manajer Pusdalops-PB",
                    fallbackName = "HITATUN ARAZAK",
                    fallbackNip = "197401282006041006"
                ),
                toTarget(
                    slotKey = DocumentSettings.SLOT_PENGAWAS,
                    defaultLabel = "Pengawas Kepala Pelaksana BPBD Mukomuko",
                    sig = pengawas,
                    defaultRole = "Pengawas",
                    fallbackName = "RURI IRWANDI, ST, MT",
                    fallbackNip = "197906072006041011"
                )
            )

            BERITA_ACARA_OPNAME -> listOf(
                TteSignatoryTarget(
                    slotKey = "petugas_opname",
                    roleLabel = "Petugas Logistik / Posko Pembuat Berita Acara",
                    fullName = opFullName,
                    nip = opNip,
                    role = "Operator Pusdalops-PB"
                ),
                toTarget(
                    slotKey = DocumentSettings.SLOT_PENGAWAS,
                    defaultLabel = "Kepala Pelaksana BPBD Kabupaten Mukomuko",
                    sig = pengawas,
                    defaultRole = "Pengawas",
                    fallbackName = "RURI IRWANDI, ST, MT",
                    fallbackNip = "197906072006041011"
                )
            )

            else -> emptyList()
        }
    }
}

/**
 * Definisi slot penandatangan dalam satu dokumen (mendukung 1, 2, 3, 4 atau lebih penandatangan).
 * `slotKey` disimpan sebagai tag terstruktur pada `target_signatory_jabatan` agar setiap kolom
 * tanda tangan memiliki permintaan TTE dan QR Code tersendiri.
 */
data class TteSignatoryTarget(
    val slotKey: String,
    val roleLabel: String,
    val fullName: String = "",
    val nip: String = "",
    val role: String = "Pengawas"
)

/**
 * Spesifikasi dokumen draf yang akan diajukan oleh Operator/Petugas ke Pejabat Penandatangan
 * melalui alur persetujuan TTE (Approval Workflow) universal.
 */
data class TteDocumentDraftSpec(
    val documentKey: String,
    val category: String,
    val nomorSurat: String,
    val docTitle: String,
    val perihal: String,
    val pengirimTujuan: String,
    val tanggal: String = EOfficeMailRecord.todayIsoDate(),
    val signatoryTargets: List<TteSignatoryTarget> = emptyList(),
    val isDeveloperPersonalDocument: Boolean = false,
    val generateDraftPdfFile: suspend () -> File
)

