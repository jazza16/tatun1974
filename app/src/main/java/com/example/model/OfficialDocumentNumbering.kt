package com.example.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Standar Nasional Penomoran & Klasifikasi Naskah Dinas Resmi BPBD Kabupaten Mukomuko.
 *
 * Landasan Hukum Resmi:
 * 1. **Permendagri Nomor 1 Tahun 2023** tentang Tata Naskah Dinas di Lingkungan Pemerintah Daerah
 *    (mencabut Permendagri No. 54 Tahun 2009): mengatur format susunan nomor naskah dinas
 *    `<Kode Klasifikasi>/<Nomor Urut[-SubKode]>/<Kode Perangkat Daerah>/<Bulan Romawi>/<Tahun>`,
 *    kertas standar A4 (210 × 297 mm), dan penandatanganan elektronik (TTE).
 * 2. **Permendagri Nomor 83 Tahun 2022** tentang Kode Klasifikasi Arsip di Lingkungan Kemendagri
 *    dan Pemerintah Daerah (menggantikan kode lama `360`, `800`, dan `188.45` pada Permendagri 78/2012):
 *    - `300.2`      : Penanggulangan Bencana, Pencarian, dan Pertolongan (menggantikan `360`)
 *    - `300.2.1`    : Kebijakan, Pedoman & SOP Penanggulangan Bencana
 *    - `300.2.3`    : Pencegahan, Mitigasi, Kesiapsiagaan, Cuaca & Peta Risiko
 *    - `300.2.6`    : Operasi Penanganan Darurat, Pencarian & Pertolongan
 *    - `300.2.9`    : Inventarisasi, Logistik, Peralatan & Stock Opname
 *    - `300.2.10`   : Pengembangan Sistem Informasi & Arsitektur Kebencanaan
 *    - `300.2.11`   : Penyajian & Layanan Informasi (Statistik, Direktori & Publikasi)
 *    - `300.2.12.1` : Laporan Harian & Insidental Pusdalops-PB
 *    - `300.2.12.2` : Laporan Berkala / Bulanan Penanggulangan Bencana
 *    - `300.2.12.4` : Evaluasi & Pengkajian Kebutuhan Pascabencana (DaLA / Jitupasna)
 *    - `800.1.11.1` : Surat Perintah Tugas (SPT) / Surat Tugas Penugasan Personel & Relawan
 *    - `100.3.3`    : Keputusan Kepala Daerah (SK Penunjukan Incident Commander)
 *    - `000.1`      : Ketatausahaan, Naskah Dinas & Kesekretariatan Umum
 * 3. **Peraturan BNPB Nomor 7 Tahun 2020** tentang Tata Naskah Dinas di Lingkungan BNPB
 *    (menggantikan Perka BNPB No. 5 Tahun 2016 & No. 20 Tahun 2010).
 */
enum class ArchiveClassification(
    val code: String,
    val shortLabel: String,
    val description: String
) {
    KEBENCANAAN_UMUM(
        code = "300.2",
        shortLabel = "300.2 • Kebencanaan",
        description = "Korespondensi umum penanggulangan bencana, pencarian & pertolongan"
    ),
    KEBIJAKAN_SOP(
        code = "300.2.1",
        shortLabel = "300.2.1 • Kebijakan/SOP",
        description = "Kebijakan, pedoman, dan Standar Operasional Prosedur (SOP) PB"
    ),
    PENCEGAHAN_KESIAPSIAGAAN(
        code = "300.2.3",
        shortLabel = "300.2.3 • Kesiapsiagaan",
        description = "Pencegahan, kesiapsiagaan, prakiraan cuaca & peta risiko bencana"
    ),
    OPERASI_DARURAT(
        code = "300.2.6",
        shortLabel = "300.2.6 • Operasi Darurat",
        description = "Operasi penanganan darurat, evakuasi, pencarian & pertolongan"
    ),
    LOGISTIK_PERALATAN(
        code = "300.2.9",
        shortLabel = "300.2.9 • Logistik",
        description = "Inventarisasi, distribusi logistik, surat jalan, peralatan & stock opname"
    ),
    SISTEM_INFORMASI(
        code = "300.2.10",
        shortLabel = "300.2.10 • Sistem Info",
        description = "Pengembangan sistem informasi kebencanaan, arsitektur & replikasi"
    ),
    LAYANAN_INFORMASI(
        code = "300.2.11",
        shortLabel = "300.2.11 • Layanan Info",
        description = "Penyajian statistik, direktori relawan & publikasi kebencanaan"
    ),
    LAPORAN_HARIAN(
        code = "300.2.12.1",
        shortLabel = "300.2.12.1 • Lap. Harian",
        description = "Laporan harian & kejadian insidental Pusdalops-PB"
    ),
    LAPORAN_BULANAN(
        code = "300.2.12.2",
        shortLabel = "300.2.12.2 • Lap. Bulanan",
        description = "Laporan berkala, statistik & evaluasi bulanan penanggulangan bencana"
    ),
    EVALUASI_DALA(
        code = "300.2.12.4",
        shortLabel = "300.2.12.4 • DaLA/R3P",
        description = "Pengkajian kebutuhan pascabencana (Jitupasna/DaLA) & R3P"
    ),
    SURAT_PERINTAH_TUGAS(
        code = "800.1.11.1",
        shortLabel = "800.1.11.1 • SPT/Tugas",
        description = "Surat Perintah Tugas (SPT) TRC/DaLA, Logistik & Surat Tugas Relawan"
    ),
    KEPUTUSAN_KEPALA_DAERAH(
        code = "100.3.3",
        shortLabel = "100.3.3 • SK Bupati/IC",
        description = "Keputusan Kepala Daerah / SK Penunjukan Incident Commander (IC)"
    ),
    KESEKRETARIATAN_UMUM(
        code = "000.1",
        shortLabel = "000.1 • Umum/TU",
        description = "Ketatausahaan, undangan rapat, kepegawaian & administrasi umum"
    );

    companion object {
        val OUTGOING_MAIL_OPTIONS: List<ArchiveClassification> = listOf(
            KEBENCANAAN_UMUM,
            OPERASI_DARURAT,
            PENCEGAHAN_KESIAPSIAGAAN,
            LOGISTIK_PERALATAN,
            SURAT_PERINTAH_TUGAS,
            EVALUASI_DALA,
            KEBIJAKAN_SOP,
            KESEKRETARIATAN_UMUM
        )
    }
}

object OfficialDocumentNumbering {

    const val PERMENDAGRI_TATA_NASKAH_DINAS = "Permendagri No. 1 Tahun 2023"
    const val PERMENDAGRI_KLASIFIKASI_ARSIP = "Permendagri No. 83 Tahun 2022"
    const val PERATURAN_BNPB_TATA_NASKAH = "Peraturan BNPB No. 7 Tahun 2020"
    const val LEGAL_BASIS_SHORT =
        "Permendagri No. 1/2023, Permendagri No. 83/2022 & Peraturan BNPB No. 7/2020"

    const val UNIT_CODE_BPBD_MMK = "BPBD-MMK"
    const val UNIT_CODE_BUPATI_MMK = "BUPATI-MMK"
    const val LEGACY_DEFAULT_IC_SK_NUMBER = "188.45/312/KPTS/BUPATI-MMK/2026"
    const val DEFAULT_IC_SK_NUMBER = "100.3.3/312/KPTS/BUPATI-MMK/2026"

    private val ROMAN_MONTHS = listOf(
        "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"
    )

    private val WIB_TIMEZONE: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")

    fun romanMonthAndYear(timestampMs: Long = System.currentTimeMillis()): Pair<String, String> {
        val safeMillis = if (timestampMs > 0L) timestampMs else System.currentTimeMillis()
        val date = Date(safeMillis)
        val monthNum = SimpleDateFormat("MM", Locale.US).apply {
            timeZone = WIB_TIMEZONE
        }.format(date).toIntOrNull() ?: 1
        val year = SimpleDateFormat("yyyy", Locale.US).apply {
            timeZone = WIB_TIMEZONE
        }.format(date)
        val roman = ROMAN_MONTHS.getOrElse((monthNum - 1).coerceIn(0, 11)) { "XII" }
        return roman to year
    }

    fun parseIsoDateOrFallback(dateIso: String, fallbackMillis: Long = System.currentTimeMillis()): Long {
        val cleaned = dateIso.trim()
        if (cleaned.isBlank()) return fallbackMillis
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = WIB_TIMEZONE
                isLenient = false
            }.parse(cleaned)?.time
        }.getOrNull() ?: fallbackMillis
    }

    fun formatOfficialNumber(
        classificationCode: String,
        sequenceOrTag: String,
        unitCode: String = UNIT_CODE_BPBD_MMK,
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        val (roman, year) = romanMonthAndYear(timestampMs)
        val cleanCode = classificationCode.trim().ifBlank { ArchiveClassification.KEBENCANAAN_UMUM.code }
        val cleanTag = sequenceOrTag.trim().ifBlank { "001" }
        val cleanUnit = unitCode.trim().ifBlank { UNIT_CODE_BPBD_MMK }
        return "$cleanCode/$cleanTag/$cleanUnit/$roman/$year"
    }

    /**
     * Menyarankan kode klasifikasi arsip Permendagri No. 83 Tahun 2022 secara otomatis
     * berdasarkan kata kunci pada perihal surat keluar.
     */
    fun suggestClassificationForPerihal(perihal: String): ArchiveClassification {
        val p = perihal.trim().lowercase(Locale.ROOT)
        if (p.isBlank()) return ArchiveClassification.KEBENCANAAN_UMUM
        return when {
            p.contains("spt") || p.contains("surat perintah tugas") ||
                p.contains("surat tugas") || p.contains("penugasan") ->
                ArchiveClassification.SURAT_PERINTAH_TUGAS

            p.contains("logistik") || p.contains("gudang") || p.contains("opname") ||
                p.contains("sembako") || p.contains("bantuan") || p.contains("surat jalan") ||
                p.contains("droping") || p.contains("dropping") ->
                ArchiveClassification.LOGISTIK_PERALATAN

            p.contains("dala") || p.contains("jitupasna") || p.contains("pascabencana") ||
                p.contains("rehabilitasi") || p.contains("rekonstruksi") || p.contains("r3p") ->
                ArchiveClassification.EVALUASI_DALA

            p.contains("laporan harian") || p.contains("lap harian") ->
                ArchiveClassification.LAPORAN_HARIAN

            p.contains("statistik") || p.contains("tren bencana") || p.contains("laporan bulanan") ->
                ArchiveClassification.LAPORAN_BULANAN

            p.contains("sop") || p.contains("pedoman") || p.contains("kebijakan") || p.contains("krb") || p.contains("rpb") ->
                ArchiveClassification.KEBIJAKAN_SOP

            p.contains("cuaca") || p.contains("bmkg") || p.contains("kesiapsiagaan") ||
                p.contains("sosialisasi") || p.contains("edukasi") || p.contains("mitigasi") ||
                p.contains("peta risiko") ->
                ArchiveClassification.PENCEGAHAN_KESIAPSIAGAAN

            p.contains("darurat") || p.contains("evakuasi") || p.contains("sar") ||
                p.contains("banjir") || p.contains("gempa") || p.contains("longsor") ||
                p.contains("karhutla") || p.contains("tanggap") ->
                ArchiveClassification.OPERASI_DARURAT

            p.contains("undangan") || p.contains("rapat") || p.contains("sekretariat") ||
                p.contains("cuti") || p.contains("tata usaha") || p.contains("administrasi") ->
                ArchiveClassification.KESEKRETARIATAN_UMUM

            else -> ArchiveClassification.KEBENCANAAN_UMUM
        }
    }

    /**
     * Menghitung nomor urut berikutnya berdasarkan daftar nomor surat keluar eksisting
     * pada tahun berjalan agar terhindar dari duplikasi meski ada penghapusan surat.
     */
    fun resolveNextOutgoingSequence(
        existingNumbers: List<String>,
        existingCount: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val (_, currentYear) = romanMonthAndYear(nowMillis)
        val parsedMax = existingNumbers.mapNotNull { raw ->
            val trimmed = raw.trim()
            if (!trimmed.endsWith("/$currentYear")) return@mapNotNull null
            val parts = trimmed.split("/")
            if (parts.size < 4) return@mapNotNull null
            parts[1].filter { it.isDigit() }.toIntOrNull()
        }.maxOrNull() ?: 0
        return maxOf(existingCount + 1, parsedMax + 1).coerceAtLeast(1)
    }

    fun buildOutgoingMailNumber(
        existingCount: Int,
        classification: ArchiveClassification = ArchiveClassification.KEBENCANAAN_UMUM,
        nowMillis: Long = System.currentTimeMillis(),
        existingNumbers: List<String> = emptyList()
    ): String {
        val seq = resolveNextOutgoingSequence(existingNumbers, existingCount, nowMillis)
        val seqStr = seq.toString().padStart(3, '0')
        return formatOfficialNumber(
            classificationCode = classification.code,
            sequenceOrTag = seqStr,
            unitCode = UNIT_CODE_BPBD_MMK,
            timestampMs = nowMillis
        )
    }

    /**
     * Menghasilkan nomor naskah dinas resmi terstandarisasi sesuai Permendagri No. 1 Tahun 2023,
     * Permendagri No. 83 Tahun 2022, dan Peraturan BNPB No. 7 Tahun 2020 (seragam dengan Dokumen J1–J4):
     * `<Kode Klasifikasi>/<Nomor Urut 3-Digit>-<SubKode Dokumen>/BPBD-MMK/<Bulan Romawi>/<Tahun>`.
     *
     * Jika `documentKey` sudah memiliki catatan pengajuan TTE/arsip sebelumnya dengan nomor resmi,
     * nomor tersebut dipertahankan agar 100% sinkron antara hasil cetak PDF, arsip E-Office, dan QR TTE.
     */
    fun resolveSequentialOfficialNumber(
        context: android.content.Context?,
        classification: ArchiveClassification,
        subTag: String,
        documentKey: String = "",
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        if (context != null && documentKey.isNotBlank()) {
            val existingTteNumber = runCatching {
                com.example.data.repository.TteApprovalRepository.getInstance(context)
                    .allRequests.value
                    .firstOrNull { rec ->
                        rec.mailId.equals(documentKey, ignoreCase = true) && rec.nomorSurat.isNotBlank()
                    }
                    ?.nomorSurat
                    ?.trim()
                    .orEmpty()
            }.getOrDefault("")
            if (existingTteNumber.isNotBlank()) {
                return existingTteNumber
            }
        }

        val existingOutgoingNumbers = runCatching {
            if (context != null) {
                com.example.data.repository.EOfficeRepository.getInstance(context)
                    .outgoingMails.value
                    .map { it.nomorSurat }
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())

        val existingTteNumbers = runCatching {
            if (context != null) {
                com.example.data.repository.TteApprovalRepository.getInstance(context)
                    .allRequests.value
                    .map { it.nomorSurat }
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())

        val combinedNumbers = (existingOutgoingNumbers + existingTteNumbers)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        val nextSeq = resolveNextOutgoingSequence(
            existingNumbers = combinedNumbers,
            existingCount = existingOutgoingNumbers.size,
            nowMillis = timestampMs
        )
        val seqFormatted = nextSeq.toString().padStart(3, '0')
        val cleanSubTag = subTag.trim()
            .uppercase(Locale.ROOT)
            .replace(Regex("[^0-9A-Z-]"), "-")
            .replace(Regex("-{2,}"), "-")
            .trim('-')
            .ifBlank { "DOK" }

        return formatOfficialNumber(
            classificationCode = classification.code,
            sequenceOrTag = "$seqFormatted-$cleanSubTag",
            unitCode = UNIT_CODE_BPBD_MMK,
            timestampMs = timestampMs
        )
    }

    fun buildSptLetterNumber(
        sptTag: String,
        sequenceTail: String = "",
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        val seq = sequenceTail.filter { it.isDigit() }.takeLast(3).ifBlank {
            (timestampMs % 1000L).toString().padStart(3, '0')
        }
        val cleanSptTag = sptTag.trim().ifBlank { "SPT-TRC" }
        return formatOfficialNumber(
            classificationCode = ArchiveClassification.SURAT_PERINTAH_TUGAS.code,
            sequenceOrTag = "$cleanSptTag-$seq",
            unitCode = UNIT_CODE_BPBD_MMK,
            timestampMs = timestampMs
        )
    }

    fun buildVolunteerAssignmentNumber(
        nikOrSeq: String,
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        val digits = nikOrSeq.trim().filter { it.isDigit() }
        val tail = digits.takeLast(4).ifBlank { "0001" }
        return formatOfficialNumber(
            classificationCode = ArchiveClassification.SURAT_PERINTAH_TUGAS.code,
            sequenceOrTag = "ST-REL-$tail",
            unitCode = UNIT_CODE_BPBD_MMK,
            timestampMs = timestampMs
        )
    }

    fun buildVolunteerDirectoryNumber(timestampMs: Long = System.currentTimeMillis()): String {
        return formatOfficialNumber(
            classificationCode = ArchiveClassification.LAYANAN_INFORMASI.code,
            sequenceOrTag = "DIR-REL",
            unitCode = UNIT_CODE_BPBD_MMK,
            timestampMs = timestampMs
        )
    }

    fun buildDailyReportNumber(
        dateOrCode: String,
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        val cleanCode = dateOrCode.trim().replace(Regex("[^0-9A-Za-z_-]"), "").ifBlank { "001" }
        return formatOfficialNumber(
            classificationCode = ArchiveClassification.LAPORAN_HARIAN.code,
            sequenceOrTag = "LAP-HARIAN-$cleanCode",
            unitCode = UNIT_CODE_BPBD_MMK,
            timestampMs = timestampMs
        )
    }

    fun buildLogisticsDocumentNumber(
        docTag: String,
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        val cleanTag = docTag.trim().ifBlank { "BA-OPNAME" }
        return formatOfficialNumber(
            classificationCode = ArchiveClassification.LOGISTIK_PERALATAN.code,
            sequenceOrTag = cleanTag,
            unitCode = UNIT_CODE_BPBD_MMK,
            timestampMs = timestampMs
        )
    }

    fun buildBulletinOrReportNumber(
        classification: ArchiveClassification,
        docTag: String,
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        return formatOfficialNumber(
            classificationCode = classification.code,
            sequenceOrTag = docTag.trim().ifBlank { "001" },
            unitCode = UNIT_CODE_BPBD_MMK,
            timestampMs = timestampMs
        )
    }

    fun buildIcSkNumber(sequence: String = "312", year: String = "2026"): String {
        val cleanSeq = sequence.trim().ifBlank { "312" }
        val cleanYear = year.trim().ifBlank { "2026" }
        return "${ArchiveClassification.KEPUTUSAN_KEPALA_DAERAH.code}/$cleanSeq/KPTS/$UNIT_CODE_BUPATI_MMK/$cleanYear"
    }

    /**
     * Memigrasikan SK Penunjukan IC default lama (`188.45/...` era Permendagri 78/2012)
     * menjadi kode klasifikasi resmi `100.3.3/...` sesuai Permendagri No. 83 Tahun 2022.
     */
    fun normalizeLegacyIcSkNumber(rawSkNumber: String): String {
        val trimmed = rawSkNumber.trim()
        if (trimmed.isBlank()) return DEFAULT_IC_SK_NUMBER
        if (trimmed.equals(LEGACY_DEFAULT_IC_SK_NUMBER, ignoreCase = true)) {
            return DEFAULT_IC_SK_NUMBER
        }
        if (trimmed.startsWith("188.45/")) {
            return ArchiveClassification.KEPUTUSAN_KEPALA_DAERAH.code + trimmed.removePrefix("188.45")
        }
        return trimmed
    }
}
