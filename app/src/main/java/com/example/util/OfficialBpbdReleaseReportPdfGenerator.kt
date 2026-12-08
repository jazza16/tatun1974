package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.api.BmkgNowcastingCapSyncResult
import com.example.data.api.HydrometeorologyAnomalySnapshot
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.DocumentSettingsRepository
import com.example.data.repository.EOfficeRepository
import com.example.data.repository.TmaAlertStatus
import com.example.data.repository.TmaMonitoringRepository
import com.example.data.repository.TmaObservationRecord
import com.example.model.ArchiveClassification
import com.example.model.BmkgEarthquake
import com.example.model.District
import com.example.model.OfficialDocumentNumbering
import com.example.security.UserRole
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Mode Naskah Dinas Resmi BPBD Kabupaten Mukomuko:
 * 1. [PEMBERITAHUAN_RILIS_RESMI] : Surat Pemberitahuan / Rilis Resmi Peringatan Dini & Kesiapsiagaan Hidrometeorologi.
 * 2. [LAPORAN_BERJENJANG_PIMPINAN] : Laporan Situasi & Kesiapsiagaan Berjenjang kepada Pimpinan.
 */
enum class OfficialReleaseDocumentMode(
    val id: String,
    val titleLabel: String,
    val documentHeaderTitle: String,
    val defaultClassification: ArchiveClassification,
    val numberSubTag: String
) {
    PEMBERITAHUAN_RILIS_RESMI(
        id = "PEMBERITAHUAN_RILIS",
        titleLabel = "Pemberitahuan / Rilis Resmi BPBD",
        documentHeaderTitle = "SURAT PEMBERITAHUAN & RILIS RESMI KESIAPSIAGAAN BENCANA",
        defaultClassification = ArchiveClassification.PENCEGAHAN_KESIAPSIAGAAN,
        numberSubTag = "RILIS-PB"
    ),
    LAPORAN_BERJENJANG_PIMPINAN(
        id = "LAPORAN_BERJENJANG",
        titleLabel = "Laporan & Saran Tindak Pimpinan",
        documentHeaderTitle = "LAPORAN SITUASI, PERMOHONAN & SARAN TINDAK BERJENJANG",
        defaultClassification = ArchiveClassification.LAPORAN_HARIAN,
        numberSubTag = "LAP"
    );

    fun defaultPreparednessLanguageMode(): PreparednessLanguageMode {
        return when (this) {
            PEMBERITAHUAN_RILIS_RESMI -> PreparednessLanguageMode.RILIS_RESMI
            LAPORAN_BERJENJANG_PIMPINAN -> PreparednessLanguageMode.PERMOHONAN_SARAN_PIMPINAN
        }
    }

    fun section3HeadingTitle(
        languageMode: PreparednessLanguageMode = defaultPreparednessLanguageMode(),
        frameworkOption: PreparednessFrameworkOption = PreparednessFrameworkOption.LOKAL_MUKOMUKO_UTAMA
    ): String {
        return when (frameworkOption) {
            PreparednessFrameworkOption.LOKAL_MUKOMUKO_UTAMA -> when (languageMode) {
                PreparednessLanguageMode.RILIS_RESMI ->
                    "III. 7 LANGKAH PENGUATAN LOKAL KABUPATEN MUKOMUKO (SELARAS PEDOMAN NASIONAL 2026/2027)"
                PreparednessLanguageMode.PERMOHONAN_SARAN_PIMPINAN ->
                    "III. PERMOHONAN ARAHAN & SARAN TINDAK LOKAL MUKOMUKO (7 LANGKAH PRIORITAS DAERAH)"
            }
            PreparednessFrameworkOption.TERPADU_MUKOMUKO_DAN_NASIONAL -> when (languageMode) {
                PreparednessLanguageMode.RILIS_RESMI ->
                    "III. LANGKAH PENGUATAN LOKAL MUKOMUKO & PEDOMAN NASIONAL 8 LANGKAH KESIAPSIAGAAN 2026/2027"
                PreparednessLanguageMode.PERMOHONAN_SARAN_PIMPINAN ->
                    "III. PERMOHONAN ARAHAN & SARAN TINDAK TERPADU (PRIORITAS LOKAL MUKOMUKO & PEDOMAN NASIONAL)"
            }
            PreparednessFrameworkOption.PEDOMAN_NASIONAL_8_LANGKAH -> when (languageMode) {
                PreparednessLanguageMode.RILIS_RESMI ->
                    "III. PEDOMAN NASIONAL: 8 LANGKAH KESIAPSIAGAAN MUSIM HUJAN 2026/2027"
                PreparednessLanguageMode.PERMOHONAN_SARAN_PIMPINAN ->
                    "III. PERMOHONAN ARAHAN & SARAN TINDAK PIMPINAN (PEDOMAN NASIONAL 8 LANGKAH 2026/2027)"
            }
        }
    }
}

/**
 * Opsi Kerangka Langkah Kesiapsiagaan dalam Naskah Dinas Resmi BPBD Kabupaten Mukomuko:
 * 1. [LOKAL_MUKOMUKO_UTAMA] : Opsi Pertama (Utama) — 7 Langkah Penguatan Lokal sesuai karakter geografis & ekonomi Mukomuko.
 * 2. [TERPADU_MUKOMUKO_DAN_NASIONAL] : Opsi Kedua — Prioritas Lokal Mukomuko + Pedoman Nasional 8 Langkah (lengkap).
 * 3. [PEDOMAN_NASIONAL_8_LANGKAH] : Opsi Ketiga — Pedoman Nasional 8 Langkah Kesiapsiagaan Musim Hujan 2026/2027.
 */
enum class PreparednessFrameworkOption(
    val id: String,
    val badgeLabel: String,
    val shortTitle: String,
    val description: String
) {
    LOKAL_MUKOMUKO_UTAMA(
        id = "LOKAL_MUKOMUKO",
        badgeLabel = "Opsi 1 • Utama",
        shortTitle = "Penguatan Lokal Mukomuko (7 Langkah)",
        description = "Prioritas operasional sesuai kondisi Kabupaten Mukomuko (4 DAS, Jalinbar, Pesisir, PKS, KP2B, Anti-Blank Spot & Pengungsian), mengacu pada Pedoman Nasional 8 Langkah."
    ),
    TERPADU_MUKOMUKO_DAN_NASIONAL(
        id = "TERPADU_LOKAL_NASIONAL",
        badgeLabel = "Opsi 2 • Lengkap",
        shortTitle = "Terpadu: Lokal Mukomuko + Pedoman Nasional",
        description = "Memuat 7 Langkah Penguatan Lokal Mukomuko sebagai aksi utama, dilanjutkan 8 Langkah Nasional sebagai pedoman acuan lengkap."
    ),
    PEDOMAN_NASIONAL_8_LANGKAH(
        id = "PEDOMAN_NASIONAL",
        badgeLabel = "Opsi 3 • Pedoman",
        shortTitle = "Pedoman Nasional (8 Langkah 2026/2027)",
        description = "Menggunakan 8 Langkah Kesiapsiagaan Menghadapi Musim Hujan Tahun 2026/2027 sebagai kerangka pedoman nasional."
    )
}

/**
 * Dua mode bahasa resmi untuk integrasi Langkah Kesiapsiagaan Lokal Mukomuko & Pedoman Nasional 2026/2027:
 * 1. [RILIS_RESMI] : Gaya bahasa pemberitahuan, rilis resmi, dan imbauan operasional kepada OPD, Camat & masyarakat.
 * 2. [PERMOHONAN_SARAN_PIMPINAN] : Gaya bahasa permohonan arahan, pertimbangan strategis & saran tindak kepada Pimpinan.
 */
enum class PreparednessLanguageMode(
    val id: String,
    val shortLabel: String,
    val description: String
) {
    RILIS_RESMI(
        id = "RILIS_RESMI",
        shortLabel = "1. Bahasa Rilis Resmi",
        description = "Bahasa pemberitahuan & imbauan operasional bagi OPD, 15 Camat, Desa/Kelurahan & masyarakat"
    ),
    PERMOHONAN_SARAN_PIMPINAN(
        id = "PERMOHONAN_SARAN_PIMPINAN",
        shortLabel = "2. Permohonan & Saran Pimpinan",
        description = "Bahasa telaahan, permohonan arahan & saran tindak berjenjang kepada Pimpinan"
    )
}

/**
 * Definisi terstruktur setiap butir dalam 8 Langkah Kesiapsiagaan Menghadapi Musim Hujan Tahun 2026/2027
 * dalam dua laras bahasa dinas resmi BPBD Kabupaten Mukomuko.
 */
data class EightPreparednessStep(
    val number: Int,
    val shortChipLabel: String,
    val title: String,
    val releaseModeText: (districtName: String) -> String,
    val leadershipAdvisoryText: (districtName: String) -> String
) {
    fun formatForMode(languageMode: PreparednessLanguageMode, districtName: String): String {
        val body = when (languageMode) {
            PreparednessLanguageMode.RILIS_RESMI -> releaseModeText(districtName)
            PreparednessLanguageMode.PERMOHONAN_SARAN_PIMPINAN -> leadershipAdvisoryText(districtName)
        }
        return "$number. $title: $body"
    }
}

/**
 * Hierarki / Jenjang Pelaporan Resmi di Lingkungan BPBD & Pemerintah Kabupaten Mukomuko
 * sesuai Tata Naskah Dinas (Permendagri No. 1 Tahun 2023 & Peraturan BNPB No. 7 Tahun 2020).
 */
enum class HierarchicalReportingTier(
    val levelNumber: Int,
    val shortBadge: String,
    val titleLabel: String,
    val defaultRecipientYth: String,
    val defaultSenderFrom: String,
    val defaultTembusan: String,
    val usesDualHierarchicalSignature: Boolean
) {
    JENJANG_1_OPERATOR_KE_MANAJER(
        levelNumber = 1,
        shortBadge = "Jenjang I • Piket -> Manajer Pusdalops",
        titleLabel = "Jenjang I: Operator Piket / Koord. Admin kepada Manajer Pusdalops-PB",
        defaultRecipientYth = "Manajer Pusdalops-PB BPBD Kabupaten Mukomuko",
        defaultSenderFrom = "Operator Piket & Koordinator Administrasi Pusdalops-PB BPBD Kab. Mukomuko",
        defaultTembusan = "1. Sekretaris BPBD Kabupaten Mukomuko;\n2. Kepala Bidang Pencegahan dan Kesiapsiagaan BPBD Kab. Mukomuko;\n3. Arsip Pusdalops-PB.",
        usesDualHierarchicalSignature = true
    ),
    JENJANG_2_MANAJER_KE_KALAKSA(
        levelNumber = 2,
        shortBadge = "Jenjang II • Manajer -> Kalaksa BPBD",
        titleLabel = "Jenjang II: Manajer Pusdalops-PB kepada Kepala Pelaksana (Kalaksa) BPBD",
        defaultRecipientYth = "Kepala Pelaksana BPBD Kabupaten Mukomuko",
        defaultSenderFrom = "Manajer Pusdalops-PB BPBD Kabupaten Mukomuko",
        defaultTembusan = "1. Sekretaris BPBD Kabupaten Mukomuko;\n2. Kepala Bidang Pencegahan & Kesiapsiagaan BPBD Kab. Mukomuko;\n3. Kepala Bidang Kedaruratan & Logistik BPBD Kab. Mukomuko;\n4. Kepala Bidang Rehabilitasi & Rekonstruksi BPBD Kab. Mukomuko.",
        usesDualHierarchicalSignature = true
    ),
    JENJANG_3_KALAKSA_KE_BUPATI_SEKDA(
        levelNumber = 3,
        shortBadge = "Jenjang III • Kalaksa -> Bupati / Sekda",
        titleLabel = "Jenjang III: Kepala Pelaksana BPBD kepada Bupati Mukomuko (melalui Sekda)",
        defaultRecipientYth = "Bupati Mukomuko\nmelalui Sekretaris Daerah Kabupaten Mukomuko",
        defaultSenderFrom = "Kepala Pelaksana BPBD Kabupaten Mukomuko",
        defaultTembusan = "1. Wakil Bupati Mukomuko;\n2. Ketua DPRD Kabupaten Mukomuko;\n3. Unsur Forkopimda Kabupaten Mukomuko;\n4. Kepala Stasiun Klimatologi / BMKG Provinsi Bengkulu;\n5. Kepala BWS Sumatera VII Bengkulu.",
        usesDualHierarchicalSignature = false
    ),
    JENJANG_4_RILIS_LINTAS_OPD_CAMAT(
        levelNumber = 4,
        shortBadge = "Jenjang IV • Rilis Lintas-OPD & 15 Camat",
        titleLabel = "Jenjang IV: Pemberitahuan / Rilis Resmi Lintas-OPD, 15 Camat & Masyarakat",
        defaultRecipientYth = "1. Kepala Perangkat Daerah (OPD) Teknis Terkait se-Kabupaten Mukomuko;\n2. Camat di 15 Kecamatan se-Kabupaten Mukomuko;\n3. Kepala Desa / Lurah & Masyarakat Wilayah Rawan Bencana.",
        defaultSenderFrom = "Kepala Pelaksana BPBD Kabupaten Mukomuko",
        defaultTembusan = "1. Bupati Mukomuko (sebagai laporan);\n2. Sekretaris Daerah Kabupaten Mukomuko;\n3. Kepala BPBD Provinsi Bengkulu;\n4. Pusdalops BNPB Republik Indonesia.",
        usesDualHierarchicalSignature = false
    )
}

/**
 * Payload terstruktur Naskah Dinas Pemberitahuan/Rilis & Laporan Berjenjang Pimpinan dengan Kop Resmi BPBD.
 */
data class OfficialBpbdReleaseReportPayload(
    val documentMode: OfficialReleaseDocumentMode,
    val hierarchyTier: HierarchicalReportingTier,
    val archiveClassification: ArchiveClassification,
    val nomorSurat: String,
    val sifatSurat: String,
    val lampiranSurat: String,
    val tanggalSuratDisplay: String,
    val tanggalIso: String,
    val tempatSurat: String = "Mukomuko",
    val kepadaYth: String,
    val dariPengirim: String,
    val perihal: String,
    val section1DasarDanRingkasan: String,
    val section2DataFaktualNyata: String,
    val section3ArahanDanTindakLanjut: String,
    val section4Penutup: String,
    val tembusanText: String,
    val pelaporJabatan: String,
    val pelaporNama: String,
    val pelaporNip: String,
    val penandatanganJabatan: String,
    val penandatanganNama: String,
    val penandatanganNip: String,
    val preparednessLanguageMode: PreparednessLanguageMode = documentMode.defaultPreparednessLanguageMode(),
    val preparednessFrameworkOption: PreparednessFrameworkOption = PreparednessFrameworkOption.LOKAL_MUKOMUKO_UTAMA
)

/**
 * Generator & Builder Naskah Dinas Resmi BPBD Kabupaten Mukomuko untuk:
 * - **Pemberitahuan / Rilis Resmi Kesiapsiagaan Hidrometeorologi & Bencana**
 * - **Laporan Situasi & Kesiapsiagaan kepada Pimpinan Secara Berjenjang**
 *
 * Keamanan Akses (RBAC):
 * - Hanya dapat diakses dan dijalankan apabila sesi Petugas Resmi (`OfficerAuthManager.isOfficerLoggedIn()`) aktif.
 * - Menggunakan 100% data nyata (Nowcasting CAP XML BMKG, Telemetri Anomali 30 Hari, Catatan Nyata TMA Bendung/Sungai,
 *   dan Gempa WRS-BMKG) tanpa angka dummy/simulasi.
 */
object OfficialBpbdReleaseReportPdfGenerator {

    private const val A4_WIDTH = ReportExporter.A4_PAGE_WIDTH
    private const val A4_HEIGHT = ReportExporter.A4_PAGE_HEIGHT
    private const val MARGIN = ReportExporter.STANDARD_MARGIN

    /**
     * OPSI PERTAMA (UTAMA): 7 Langkah Penguatan Lokal Khas Kabupaten Mukomuko
     * disesuaikan dengan karakter 4 DAS hulu–hilir, koridor Jalinbar Sumatera, pesisir Samudra Hindia,
     * sebaran PKS/perkebunan, sentra pangan KP2B Agropolitan, wilayah blank spot, serta kesiapan pengungsian 15 Kecamatan.
     */
    val MUKOMUKO_LOCAL_PREPAREDNESS_STEPS: List<EightPreparednessStep> = listOf(
        EightPreparednessStep(
            number = 1,
            shortChipLabel = "1. Hulu–Hilir 4 DAS",
            title = "Protokol Hulu–Hilir & Pra-Buka Pintu Air (4 DAS Utama)",
            releaseModeText = { district ->
                "Masyarakat di sepanjang bantaran DAS Air Manjunto, Air Selagan, Air Dikit, dan Air Bantal (termasuk fokus wilayah Kec. $district) agar mewaspadai banjir kiriman cepat dari wilayah hulu perbukitan/TNKS (Selagan Raya, V Koto, Lubuk Pinang, Malin Deman, Sungai Rumbai); Pusdalops-PB bersama Juru Bendung/AWLR BWS Sumatera VII dan Camat/Kades hilir menerapkan protokol pemberitahuan dini minimal 1–2 jam sebelum kenaikan TMA atau pembukaan pintu air Bendung Manjunto."
            },
            leadershipAdvisoryText = { district ->
                "Disarankan kepada Bapak/Ibu Pimpinan agar menetapkan Protokol Komunikasi Tetap Hulu–Hilir dan Pra-Buka Pintu Air bersama BWS Sumatera VII Bengkulu, Pusdalops-PB BPBD, serta Camat/Kepala Desa wilayah hilir DAS Manjunto, Selagan, Air Dikit, dan Air Bantal (termasuk fokus Kec. $district) agar peringatan kenaikan TMA atau pelepasan debit bendung disampaikan minimal 1–2 jam sebelum puncak aliran mencapai permukiman."
            }
        ),
        EightPreparednessStep(
            number = 2,
            shortChipLabel = "2. Jalinbar & Alat Berat",
            title = "Pengamanan Koridor Jalinbar Sumatera & Pre-Positioning Alat Berat",
            releaseModeText = { _ ->
                "Pengguna jalan di sepanjang Jalan Lintas Barat (Jalinbar) Sumatera dan akses kecamatan pedalaman diimbau mewaspadai titik rawan longsor tebing, gerusan oprit jembatan, genangan badan jalan, dan abrasi pantai; BPBD bersama Dinas PUPR dan BPJN menyiagakan alat berat serta logistik penyangga (buffer stock) secara terbagi di Zona Utara (Lubuk Pinang/Kota Mukomuko) dan Zona Selatan (Teramang Jaya/Ipuh) agar distribusi tidak terputus."
            },
            leadershipAdvisoryText = { _ ->
                "Mohon arahan dan persetujuan Pimpinan untuk mengoordinasikan penempatan awal (pre-positioning) alat berat dan stok logistik penyangga (buffer stock) bersama Dinas PUPR serta BPJN di minimal dua titik strategis — Zona Utara (Lubuk Pinang/Kota Mukomuko) dan Zona Selatan (Teramang Jaya/Ipuh) — guna mengamankan koridor Jalinbar Sumatera dan mencegah keterisolasian kecamatan pedalaman bila terjadi longsor atau gangguan jembatan."
            }
        ),
        EightPreparednessStep(
            number = 3,
            shortChipLabel = "3. Banjir Pesisir/Rob",
            title = "Antisipasi Banjir Kombinasi Pesisir (Compound Flood & Abrasi)",
            releaseModeText = { _ ->
                "Warga pesisir (Kota Mukomuko, Air Dikit, Penarik, Teramang Jaya, Pondok Suguh, Ipuh hingga Air Rami) serta nelayan di Sentra Kelautan & Perikanan Teramang Jaya, Bantal, dan Pasar Sebelah diimbau mewaspadai kombinasi hujan lebat daratan dengan pasang air laut maksimum (rob) dan gelombang tinggi Samudra Hindia yang berpotensi menahan aliran muara sungai (backwater) serta mempercepat abrasi pantai."
            },
            leadershipAdvisoryText = { _ ->
                "Disarankan kepada Pimpinan agar menginstruksikan para Camat pesisir, Dinas Perikanan, dan unsur terkait untuk memadukan pemantauan cuaca darat dengan peringatan dini gelombang tinggi/pasang maksimum Samudra Hindia dari BMKG, sekaligus menerbitkan imbauan keselamatan melaut dan pengamanan permukiman pesisir dari risiko banjir kombinasi (compound flood) serta abrasi."
            }
        ),
        EightPreparednessStep(
            number = 4,
            shortChipLabel = "4. Kemitraan PKS",
            title = "Mobilisasi Kemitraan Perusahaan Perkebunan & PKS (Pentahelix Lokal)",
            releaseModeText = { _ ->
                "Seluruh unsur dunia usaha, khususnya perusahaan perkebunan dan Pabrik Kelapa Sawit (PKS) di Kabupaten Mukomuko, diajak bersinergi aktif dalam jejaring pentahelix penanggulangan bencana melalui kesiapan dukungan alat berat (ekskavator/loader), armada angkut, dan bantuan darurat bagi desa-desa di sekitar wilayah operasional."
            },
            leadershipAdvisoryText = { _ ->
                "Mohon perkenan Bapak/Ibu Pimpinan menerbitkan Surat Edaran atau instruksi koordinasi pra-bencana kepada pimpinan perusahaan perkebunan dan Pabrik Kelapa Sawit (PKS) di Kabupaten Mukomuko guna menyiagakan skema dukungan pinjam-pakai alat berat (ekskavator/loader), truk angkut, dan logistik darurat agar dapat langsung dimobilisasi pada jam-jam pertama kejadian (golden hour)."
            }
        ),
        EightPreparednessStep(
            number = 5,
            shortChipLabel = "5. KP2B & Irigasi",
            title = "Perlindungan Kawasan Pangan (KP2B) & Irigasi Teknis Agropolitan",
            releaseModeText = { _ ->
                "Kelompok tani P3A dan petani di Kawasan Agropolitan Lubuk Pinang–Air Manjunto serta sentra persawahan dan perkebunan rakyat lainnya diimbau segera membersihkan saluran pembuangan tersier, memantau pintu bagi irigasi teknis, serta melaporkan potensi genangan beruntun kepada Dinas Pertanian guna mencegah gagal panen (puso)."
            },
            leadershipAdvisoryText = { _ ->
                "Disarankan kepada Pimpinan agar menugaskan Dinas Pertanian dan Ketahanan Pangan bersama kelompok tani P3A di Kawasan Agropolitan Lubuk Pinang–Air Manjunto serta seluruh sentra KP2B untuk membuka saluran pembuangan tersier, mengawasi pintu bagi irigasi teknis, dan menyiapkan skema pendataan cepat kerugian lahan pertanian (termasuk fasilitasi perlindungan usaha tani)."
            }
        ),
        EightPreparednessStep(
            number = 6,
            shortChipLabel = "6. Anti-Blank Spot",
            title = "Jalur Komunikasi Darurat Cadangan (Anti-Blank Spot)",
            releaseModeText = { _ ->
                "Guna mengantisipasi pemadaman listrik PLN dan gangguan sinyal seluler saat cuaca ekstrem di desa pedalaman, Pusdalops-PB bersama kantor kecamatan dan relawan komunikasi (ORARI/RAPI) menyiagakan perangkat radio komunikasi VHF/HF (HT/Rig), repeater, serta genset cadangan sebagai jalur pelaporan dan peringatan dini alternatif."
            },
            leadershipAdvisoryText = { _ ->
                "Mohon arahan dan dukungan Pimpinan untuk pengecekan kesiapan serta dukungan operasional perangkat komunikasi cadangan (radio komunikasi VHF/HF, repeater, dan genset darurat) di Posko BPBD serta kantor kecamatan rawan blank spot bersama Diskominfo dan relawan ORARI/RAPI sebagai jalur komando cadangan apabila jaringan listrik dan seluler terganggu."
            }
        ),
        EightPreparednessStep(
            number = 7,
            shortChipLabel = "7. Pengungsian & Kes.",
            title = "Verifikasi Pengungsian Layak & Surveilans Kesehatan 15 Kecamatan",
            releaseModeText = { _ ->
                "Pemerintah Kecamatan dan Desa/Kelurahan di 15 Kecamatan agar memastikan titik kumpul serta gedung pengungsian yang bebas banjir, memiliki MCK, air bersih, dan ruang aman kelompok rentan (anak, lansia, ibu hamil, penyandang disabilitas), sementara Puskesmas menyiagakan stok obat dasar dan antisipasi penyakit pasca-genangan (DBD, diare, ISPA, penyakit kulit, leptospirosis)."
            },
            leadershipAdvisoryText = { _ ->
                "Mohon arahan Pimpinan agar memerintahkan 15 Camat dan Kepala Desa/Lurah melakukan verifikasi awal gedung/lokasi pengungsian bebas banjir yang memenuhi standar MCK, air bersih, dan perlindungan kelompok rentan, sekaligus menugaskan Dinas Kesehatan dan seluruh Puskesmas menyiagakan stok obat dasar, kaporit/air bersih darurat, serta tim surveilans penyakit pasca-banjir (DBD, diare, ISPA, leptospirosis)."
            }
        )
    )

    /**
     * PEDOMAN NASIONAL: Katalog resmi 8 Langkah Kesiapsiagaan Menghadapi Musim Hujan Tahun 2026/2027
     * terintegrasi dalam dua laras bahasa dinas (Rilis Resmi & Permohonan/Saran Tindak kepada Pimpinan).
     */
    val EIGHT_PREPAREDNESS_STEPS_2026_2027: List<EightPreparednessStep> = listOf(
        EightPreparednessStep(
            number = 1,
            shortChipLabel = "1. Pemetaan Risiko",
            title = "Pemetaan Risiko",
            releaseModeText = { district ->
                "Seluruh Perangkat Daerah, Camat di 15 Kecamatan, dan Pemerintah Desa/Kelurahan agar memanfaatkan Dokumen KRB Kabupaten Mukomuko 2026–2030, Rencana Kontingensi, InaRISK, serta DIBI guna mengidentifikasi wilayah prioritas dan titik potensi ancaman hidrometeorologi (termasuk fokus wilayah Kec. $district)."
            },
            leadershipAdvisoryText = { district ->
                "Disarankan kepada Bapak/Ibu Pimpinan agar menugaskan pemutakhiran identifikasi wilayah prioritas dan zona potensi ancaman banjir, banjir bandang, serta tanah longsor secara terpadu dengan memanfaatkan Dokumen KRB Kabupaten Mukomuko 2026–2030, Rencana Kontingensi, InaRISK, dan DIBI (khususnya wilayah rawan pada Kec. $district dan DAS utama)."
            }
        ),
        EightPreparednessStep(
            number = 2,
            shortChipLabel = "2. Sumber Daya",
            title = "Kesiapan Sumber Daya",
            releaseModeText = { _ ->
                "Menyiapkan personel TRC-PB dan relawan melalui apel siaga terpadu; memastikan ketersediaan logistik darurat, peralatan evakuasi, dan dukungan operasional lapangan; serta menyiapkan mekanisme optimalisasi Dana Siap Pakai (DSP) apabila diperlukan sesuai ketentuan penetapan status keadaan darurat bencana."
            },
            leadershipAdvisoryText = { _ ->
                "Mohon arahan dan persetujuan Pimpinan untuk penyelenggaraan Apel Siaga Personel Lintas-OPD, pengecekan kesiapan logistik, peralatan, dan dukungan operasional lapangan, serta mohon perkenan persiapan penetapan Status Keadaan Darurat Bencana sesuai ketentuan peraturan perundang-undangan apabila eskalasi meningkat guna optimalisasi Dana Siap Pakai (DSP)."
            }
        ),
        EightPreparednessStep(
            number = 3,
            shortChipLabel = "3. Pantau Cuaca",
            title = "Pemantauan Cuaca",
            releaseModeText = { _ ->
                "Masyarakat dan seluruh pemangku kepentingan diimbau selalu memperhatikan informasi prakiraan cuaca serta peringatan dini resmi BMKG (CAP Nowcasting Bengkulu), sementara Pusdalops-PB melaksanakan analisis risiko berkelanjutan dan menyebarluaskan informasi kewaspadaan secara cepat dan luas."
            },
            leadershipAdvisoryText = { _ ->
                "Pusdalops-PB BPBD secara berkelanjutan memantau informasi serta peringatan dini resmi BMKG (CAP XML Bengkulu) dan menyusun analisis risiko anomali hujan 30 hari; disarankan kepada Pimpinan agar menginstruksikan penyebarluasan informasi peringatan dini secara cepat, serentak, dan luas melalui jejaring Kecamatan, Desa/Kelurahan, serta kanal resmi Pemkab Mukomuko."
            }
        ),
        EightPreparednessStep(
            number = 4,
            shortChipLabel = "4. Lintas Sektor",
            title = "Koordinasi Lintas Sektor",
            releaseModeText = { _ ->
                "Memperkuat koordinasi pentahelix (pemerintah, dunia usaha, akademisi, masyarakat, dan media) serta menyiagakan Posko Siaga Bencana 24 Jam (Call Center 117) di tingkat kabupaten dan kecamatan untuk memastikan respon cepat penanganan kejadian."
            },
            leadershipAdvisoryText = { _ ->
                "Mohon perkenan Pimpinan menerbitkan arahan penguatan koordinasi lintas sektor berbasis pentahelix (unsur pemerintah, dunia usaha, akademisi, masyarakat, dan media) serta aktivasi piket terpadu Posko Siaga Bencana 24 Jam guna menjamin kecepatan komando dan respon cepat di lapangan."
            }
        ),
        EightPreparednessStep(
            number = 5,
            shortChipLabel = "5. Edukasi Warga",
            title = "Edukasi Masyarakat",
            releaseModeText = { _ ->
                "Meningkatkan kesadaran dan kesiapsiagaan masyarakat melalui pelaksanaan simulasi dan latihan evakuasi di wilayah rawan, serta mengedukasi langkah EVAKUASI MANDIRI sejak dini dengan memprioritaskan perlindungan KELOMPOK RENTAN (anak, lansia, penyandang disabilitas, dan kelompok berisiko lainnya)."
            },
            leadershipAdvisoryText = { _ ->
                "Disarankan kepada Pimpinan melalui para Camat, Kepala Desa/Lurah, Dinas Pendidikan, Dinas Sosial, dan Dinas Kesehatan untuk mengintensifkan edukasi kesiapsiagaan, simulasi latihan evakuasi mandiri, serta pendataan dan skema perlindungan prioritas bagi KELOMPOK RENTAN (anak, lansia, penyandang disabilitas, dan lainnya)."
            }
        ),
        EightPreparednessStep(
            number = 6,
            shortChipLabel = "6. Peringatan Dini",
            title = "Peringatan Dini",
            releaseModeText = { _ ->
                "Memeriksa dan memastikan berfungsinya sistem peringatan dini (Early Warning System/EWS) secara optimal serta memperkuat mekanisme penyampaian informasi peringatan dini kepada masyarakat melalui berbagai kanal komunikasi (aplikasi SIPAGAR KITA, pengeras suara desa/rumah ibadah, radio, dan media resmi)."
            },
            leadershipAdvisoryText = { _ ->
                "Mohon arahan dan dukungan Pimpinan untuk pemeriksaan menyeluruh serta pemeliharaan operasional sistem peringatan dini (EWS) di wilayah rawan bencana, sekaligus penguatan mekanisme penyampaian peringatan dini multi-kanal bersama Diskominfo, perangkat kecamatan/desa, dan aplikasi SIPAGAR KITA agar menjangkau warga secara cepat."
            }
        ),
        EightPreparednessStep(
            number = 7,
            shortChipLabel = "7. Risiko Fisik",
            title = "Pengurangan Risiko Fisik",
            releaseModeText = { _ ->
                "Melaksanakan gerakan pembersihan saluran air dan drainase lingkungan, mendukung normalisasi sungai, memeriksa fasilitas pengendali banjir (pintu air, tanggul, dan bendung), serta memastikan kesiapan dan perbaikan infrastruktur di wilayah rawan banjir dan tanah longsor."
            },
            leadershipAdvisoryText = { _ ->
                "Mohon arahan Pimpinan guna menugaskan Dinas PUPR, DLH, para Camat, serta memperkuat koordinasi bersama BWS Sumatera VII untuk percepatan pembersihan saluran air dan drainase, normalisasi sungai rawan luapan (termasuk DAS Manjunto & DAS Selagan), pemeriksaan fasilitas pengendali banjir, dan kesiapan/perbaikan infrastruktur kritis di wilayah rawan."
            }
        ),
        EightPreparednessStep(
            number = 8,
            shortChipLabel = "8. Lapor Berkala",
            title = "Pelaporan Berkala",
            releaseModeText = { _ ->
                "BPBD Kabupaten Mukomuko menyampaikan laporan perkembangan situasi dan kejadian secara berkala kepada BNPB serta melakukan pemutakhiran data secara konsisten melalui sistem pelaporan resmi yang telah ditetapkan."
            },
            leadershipAdvisoryText = { _ ->
                "BPBD Kabupaten Mukomuko melalui Pusdalops-PB akan menyampaikan laporan perkembangan situasi dan kejadian secara berkala dan berjenjang kepada Pimpinan Daerah, BPBD Provinsi Bengkulu, serta BNPB disertai pemutakhiran data melalui sistem yang telah ditetapkan; mohon petunjuk Pimpinan apabila diperlukan penyesuaian frekuensi pelaporan harian/per-shift."
            }
        )
    )

    /**
     * Menyusun naskah Bagian III dengan dukungan 3 opsi kerangka:
     * - Opsi 1 (Utama / Default): 7 Langkah Penguatan Lokal Khas Kabupaten Mukomuko (selaras Pedoman Nasional 8 Langkah).
     * - Opsi 2 (Terpadu): 7 Langkah Penguatan Lokal Mukomuko + 8 Langkah Pedoman Nasional.
     * - Opsi 3 (Pedoman Nasional): 8 Langkah Kesiapsiagaan Musim Hujan Tahun 2026/2027.
     * Seluruh opsi tersedia dalam 2 mode bahasa resmi ([PreparednessLanguageMode.RILIS_RESMI] dan
     * [PreparednessLanguageMode.PERMOHONAN_SARAN_PIMPINAN]).
     */
    fun buildSection3WithPreparednessFramework(
        frameworkOption: PreparednessFrameworkOption = PreparednessFrameworkOption.LOKAL_MUKOMUKO_UTAMA,
        languageMode: PreparednessLanguageMode,
        tier: HierarchicalReportingTier,
        currentDistrictName: String,
        hydroSnapshot: HydrometeorologyAnomalySnapshot?,
        selectedLocalStepNumbers: Set<Int> = (1..7).toSet(),
        selectedNationalStepNumbers: Set<Int> = (1..8).toSet()
    ): String {
        val localSteps = MUKOMUKO_LOCAL_PREPAREDNESS_STEPS
            .filter { it.number in selectedLocalStepNumbers }
            .ifEmpty { MUKOMUKO_LOCAL_PREPAREDNESS_STEPS }
        val nationalSteps = EIGHT_PREPAREDNESS_STEPS_2026_2027
            .filter { it.number in selectedNationalStepNumbers }
            .ifEmpty { EIGHT_PREPAREDNESS_STEPS_2026_2027 }
        val recipientInline = tier.defaultRecipientYth.replace("\n", " ")

        return buildString {
            when (frameworkOption) {
                PreparednessFrameworkOption.LOKAL_MUKOMUKO_UTAMA -> {
                    when (languageMode) {
                        PreparednessLanguageMode.RILIS_RESMI -> {
                            appendLine(
                                "Berdasarkan kondisi geografis, daerah aliran sungai, pesisir, dan karakteristik wilayah Kabupaten Mukomuko — serta selaras dengan Pedoman Nasional 8 Langkah Kesiapsiagaan Menghadapi Musim Hujan Tahun 2026/2027 — disampaikan 7 Langkah Penguatan Lokal Kabupaten Mukomuko sebagai berikut:"
                            )
                        }
                        PreparednessLanguageMode.PERMOHONAN_SARAN_PIMPINAN -> {
                            appendLine(
                                "Berdasarkan data pemantauan nyata serta analisis kerentanan wilayah Kabupaten Mukomuko — dengan tetap mengacu pada Pedoman Nasional 8 Langkah Kesiapsiagaan Menghadapi Musim Hujan Tahun 2026/2027 — bersama ini kami sampaikan Permohonan Arahan dan 7 Saran Tindak Prioritas Lokal Kabupaten Mukomuko kepada Pimpinan ($recipientInline) sebagai berikut:"
                            )
                        }
                    }
                    localSteps.forEach { step ->
                        appendLine(step.formatForMode(languageMode, currentDistrictName))
                    }
                    appendLine()
                    appendLine(
                        "Acuan Pedoman Nasional: Seluruh langkah operasional lokal di atas diselaraskan dengan 8 Langkah Kesiapsiagaan Nasional Musim Hujan 2026/2027 (Pemetaan Risiko, Kesiapan Sumber Daya & DSP, Pemantauan Cuaca BMKG, Koordinasi Pentahelix & Posko 24 Jam, Edukasi Evakuasi Mandiri/Kelompok Rentan, Peringatan Dini EWS, Pengurangan Risiko Fisik, dan Pelaporan Berkala ke BNPB)."
                    )
                }

                PreparednessFrameworkOption.TERPADU_MUKOMUKO_DAN_NASIONAL -> {
                    when (languageMode) {
                        PreparednessLanguageMode.RILIS_RESMI -> {
                            appendLine(
                                "Sebagai tindak lanjut terpadu atas kondisi lokal Kabupaten Mukomuko dan Pedoman Nasional 8 Langkah Kesiapsiagaan Menghadapi Musim Hujan Tahun 2026/2027, disampaikan pemberitahuan dan langkah antisipasi sebagai berikut:"
                            )
                        }
                        PreparednessLanguageMode.PERMOHONAN_SARAN_PIMPINAN -> {
                            appendLine(
                                "Berdasarkan data pemantauan nyata di atas, bersama ini kami sampaikan Permohonan Arahan dan Saran Tindak Terpadu (Prioritas Lokal Mukomuko disertai Pedoman Acuan Nasional 2026/2027) kepada Pimpinan ($recipientInline) sebagai berikut:"
                            )
                        }
                    }
                    appendLine()
                    appendLine("A. PRIORITAS PENGUATAN LOKAL KABUPATEN MUKOMUKO:")
                    localSteps.forEach { step ->
                        appendLine(step.formatForMode(languageMode, currentDistrictName))
                    }
                    appendLine()
                    appendLine("B. PEDOMAN ACUAN NASIONAL (8 LANGKAH KESIAPSIAGAAN MUSIM HUJAN 2026/2027):")
                    nationalSteps.forEach { step ->
                        appendLine(step.formatForMode(languageMode, currentDistrictName))
                    }
                }

                PreparednessFrameworkOption.PEDOMAN_NASIONAL_8_LANGKAH -> {
                    when (languageMode) {
                        PreparednessLanguageMode.RILIS_RESMI -> {
                            appendLine(
                                "Dalam rangka antisipasi potensi bencana hidrometeorologi dan pelaksanaan Pedoman Nasional 8 Langkah Kesiapsiagaan Menghadapi Musim Hujan Tahun 2026/2027, disampaikan pemberitahuan dan langkah antisipasi resmi sebagai berikut:"
                            )
                        }
                        PreparednessLanguageMode.PERMOHONAN_SARAN_PIMPINAN -> {
                            appendLine(
                                "Berdasarkan data pemantauan nyata di atas serta mengacu pada Pedoman Nasional 8 Langkah Kesiapsiagaan Menghadapi Musim Hujan Tahun 2026/2027, bersama ini kami sampaikan Permohonan Arahan dan Saran Tindak kepada Pimpinan ($recipientInline) sebagai berikut:"
                            )
                        }
                    }
                    nationalSteps.forEach { step ->
                        appendLine(step.formatForMode(languageMode, currentDistrictName))
                    }
                }
            }

            if (hydroSnapshot != null && hydroSnapshot.isRealTelemetrySynced && hydroSnapshot.crossOpdRecommendations.isNotEmpty()) {
                appendLine()
                if (languageMode == PreparednessLanguageMode.RILIS_RESMI) {
                    appendLine("Tindak Lanjut Operasional Tambahan Lintas-OPD Berbasis Telemetri Nyata (KRB & RPB):")
                } else {
                    appendLine("Saran Penugasan Teknis Tambahan Lintas-OPD Berbasis Telemetri Nyata (KRB & RPB):")
                }
                hydroSnapshot.crossOpdRecommendations.forEach { rec ->
                    appendLine("• [${rec.priorityBadge}] ${rec.agencyName}: ${rec.actionInstruction} (Acuan: ${rec.legalBasisReference}).")
                }
            }

            if (languageMode == PreparednessLanguageMode.PERMOHONAN_SARAN_PIMPINAN) {
                appendLine()
                append(
                    "Demikian permohonan arahan dan saran tindak ini kami ajukan; mohon petunjuk dan keputusan lebih lanjut dari Bapak/Ibu Pimpinan ($recipientInline) apabila diperlukan peningkatan status kesiapsiagaan operasional maupun penerbitan instruksi komando lapangan."
                )
            }
        }.trim()
    }

    /**
     * Helper kompatibilitas untuk membangun Bagian III khusus Pedoman Nasional 8 Langkah.
     */
    fun buildSection3WithEightPreparednessSteps(
        languageMode: PreparednessLanguageMode,
        tier: HierarchicalReportingTier,
        currentDistrictName: String,
        hydroSnapshot: HydrometeorologyAnomalySnapshot?,
        selectedStepNumbers: Set<Int> = (1..8).toSet()
    ): String {
        return buildSection3WithPreparednessFramework(
            frameworkOption = PreparednessFrameworkOption.PEDOMAN_NASIONAL_8_LANGKAH,
            languageMode = languageMode,
            tier = tier,
            currentDistrictName = currentDistrictName,
            hydroSnapshot = hydroSnapshot,
            selectedNationalStepNumbers = selectedStepNumbers
        )
    }

    /**
     * Memastikan bahwa pemanggil memiliki sesi login Petugas Resmi BPBD yang aktif
     * dengan salah satu dari 5 jabatan berwenang (Manajer, Koord. Administrasi,
     * Supervisor, Kalaksa, atau Operator Pusdalops).
     */
    fun isAuthorizedOfficialOfficer(context: Context): Boolean {
        return runCatching {
            val officerAuth = OfficerAuthManager(context)
            officerAuth.isOfficerLoggedIn() &&
                UserRole.canAccessOfficialReleaseAndLeadershipReport(officerAuth.getRawStoredRoleFromPrefs())
        }.getOrDefault(false)
    }

    fun requireVerifiedOfficerSession(context: Context) {
        if (!isAuthorizedOfficialOfficer(context)) {
            throw SecurityException(
                "Akses Ditolak: Fitur Form Kop Resmi BPBD (Pemberitahuan/Rilis Resmi & Laporan Berjenjang Pimpinan) hanya dapat diakses oleh Tier 1 (Manajer), Tier 2 (Kalaksa/Pengawas, Sekretaris, Kabid, Supervisor, Koord. Administrasi), dan Tier 3 khusus Operator Pusdalops."
            )
        }
    }

    fun buildOfficialNumber(
        context: Context?,
        mode: OfficialReleaseDocumentMode,
        tier: HierarchicalReportingTier,
        classification: ArchiveClassification = mode.defaultClassification,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val existingOutgoing = runCatching {
            if (context != null) {
                EOfficeRepository.getInstance(context).outgoingMails.value
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())

        val nextSeq = OfficialDocumentNumbering.resolveNextOutgoingSequence(
            existingNumbers = existingOutgoing.map { it.nomorSurat },
            existingCount = existingOutgoing.size,
            nowMillis = nowMillis
        )
        val seqFormatted = nextSeq.toString().padStart(3, '0')
        val tierTag = "J${tier.levelNumber}"
        return OfficialDocumentNumbering.formatOfficialNumber(
            classificationCode = classification.code,
            sequenceOrTag = "$seqFormatted-${mode.numberSubTag}-$tierTag",
            unitCode = OfficialDocumentNumbering.UNIT_CODE_BPBD_MMK,
            timestampMs = nowMillis
        )
    }

    /**
     * Menyusun draf naskah dinas 100% berbasis data nyata yang sedang tersinkron di aplikasi
     * (Nowcasting CAP BMKG, Anomali Hidrometeorologi 30 Hari, TMA Nyata 4 Pos Bendung/DAS, & Gempa WRS-BMKG).
     * Tidak pernah menyisipkan angka fiktif/dummy.
     */
    fun buildRealDataDraftPayload(
        context: Context,
        mode: OfficialReleaseDocumentMode,
        tier: HierarchicalReportingTier,
        currentDistrict: District,
        capSyncResult: BmkgNowcastingCapSyncResult?,
        hydroSnapshot: HydrometeorologyAnomalySnapshot?,
        tmaObservations: List<TmaObservationRecord>,
        latestEarthquake: BmkgEarthquake?,
        nowMillis: Long = System.currentTimeMillis(),
        languageMode: PreparednessLanguageMode = mode.defaultPreparednessLanguageMode(),
        frameworkOption: PreparednessFrameworkOption = PreparednessFrameworkOption.LOKAL_MUKOMUKO_UTAMA,
        selectedLocalSteps: Set<Int> = (1..7).toSet(),
        selectedPreparednessSteps: Set<Int> = (1..8).toSet()
    ): OfficialBpbdReleaseReportPayload {
        val wibZone = TimeZone.getTimeZone("Asia/Jakarta")
        val dateDisplay = SimpleDateFormat("dd MMMM yyyy", Locale.forLanguageTag("id-ID")).apply {
            timeZone = wibZone
        }.format(Date(nowMillis))
        val dateIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = wibZone
        }.format(Date(nowMillis))
        val timeWibDisplay = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).apply {
            timeZone = wibZone
        }.format(Date(nowMillis))

        val classification = mode.defaultClassification
        val nomorSurat = buildOfficialNumber(
            context = context,
            mode = mode,
            tier = tier,
            classification = classification,
            nowMillis = nowMillis
        )

        // Resolusi pejabat pelapor & penandatangan sesuai jenjang berjenjang
        val officerAuth = OfficerAuthManager(context)
        val activeOfficer = officerAuth.resolveSyncedOfficer()
        val manajerProfile = officerAuth.resolveLeadershipForSignature(
            roleKeyword = "Manajer",
            fallbackName = "HITATUN ARAZAK",
            fallbackNip = "197401282006041006"
        )
        val (kalaksaName, kalaksaNip) = TrcAssignmentPdfGenerator.resolveKalaksaIdentity(context)

        data class HierarchicalSignatoryResolved(
            val pelaporJabatan: String,
            val pelaporNama: String,
            val pelaporNip: String,
            val penandatanganJabatan: String,
            val penandatanganNama: String,
            val penandatanganNip: String
        )

        val resolvedSignatories = when (tier) {
            HierarchicalReportingTier.JENJANG_1_OPERATOR_KE_MANAJER -> {
                val opName = activeOfficer.fullName.ifBlank { "YUDHA SOFRIANTO, S.A.P." }
                val opNip = activeOfficer.nip.ifBlank { "199807202025061002" }
                val opJabatan = com.example.data.local.OfficialAsnBpbdPersonnel.resolveOfficialNaskahJabatan(
                    rawRole = activeOfficer.role,
                    rawNip = opNip,
                    rawName = opName,
                    uppercase = false
                )
                val manajerJabatan = com.example.data.local.OfficialAsnBpbdPersonnel.resolveOfficialNaskahJabatan(
                    rawRole = manajerProfile.role,
                    rawNip = manajerProfile.nip,
                    rawName = manajerProfile.fullName,
                    uppercase = true
                )
                HierarchicalSignatoryResolved(
                    pelaporJabatan = opJabatan,
                    pelaporNama = opName,
                    pelaporNip = opNip,
                    penandatanganJabatan = manajerJabatan,
                    penandatanganNama = manajerProfile.fullName,
                    penandatanganNip = manajerProfile.nip
                )
            }
            HierarchicalReportingTier.JENJANG_2_MANAJER_KE_KALAKSA,
            HierarchicalReportingTier.JENJANG_3_KALAKSA_KE_BUPATI_SEKDA,
            HierarchicalReportingTier.JENJANG_4_RILIS_LINTAS_OPD_CAMAT -> {
                val manajerJabatan = com.example.data.local.OfficialAsnBpbdPersonnel.resolveOfficialNaskahJabatan(
                    rawRole = manajerProfile.role,
                    rawNip = manajerProfile.nip,
                    rawName = manajerProfile.fullName,
                    uppercase = false
                )
                val kalaksaJabatan = com.example.data.local.OfficialAsnBpbdPersonnel.resolveOfficialNaskahJabatan(
                    rawRole = "Pengawas",
                    rawNip = kalaksaNip,
                    rawName = kalaksaName,
                    uppercase = true
                )
                HierarchicalSignatoryResolved(
                    pelaporJabatan = manajerJabatan,
                    pelaporNama = manajerProfile.fullName,
                    pelaporNip = manajerProfile.nip,
                    penandatanganJabatan = kalaksaJabatan,
                    penandatanganNama = kalaksaName,
                    penandatanganNip = kalaksaNip
                )
            }
        }
        val pelaporJabatan = resolvedSignatories.pelaporJabatan
        val pelaporNama = resolvedSignatories.pelaporNama
        val pelaporNip = resolvedSignatories.pelaporNip
        val penandatanganJabatan = resolvedSignatories.penandatanganJabatan
        val penandatanganNama = resolvedSignatories.penandatanganNama
        val penandatanganNip = resolvedSignatories.penandatanganNip

        // Evaluasi sifat surat secara faktual berdasarkan indikator nyata
        val hasActiveCap = capSyncResult?.hasActiveBengkuluAlert == true
        val hasHighTma = tmaObservations.any {
            it.status == TmaAlertStatus.AWAS || it.status == TmaAlertStatus.SIAGA || it.status == TmaAlertStatus.WASPADA
        }
        val hasHydroAlert = hydroSnapshot?.isRealTelemetrySynced == true && (
            hydroSnapshot.soilSaturationLevel.ordinal >= 1 || hydroSnapshot.hthDroughtOrKarhutlaAlert
            )

        val sifatSurat = when {
            hasActiveCap || tmaObservations.any { it.status == TmaAlertStatus.AWAS } -> "Sangat Segera / Penting"
            hasHighTma || hasHydroAlert -> "Segera / Penting"
            else -> "Penting / Kedinasan"
        }

        val perihal = when (mode) {
            OfficialReleaseDocumentMode.PEMBERITAHUAN_RILIS_RESMI -> {
                "Pemberitahuan, Rilis Resmi & 8 Langkah Kesiapsiagaan Musim Hujan 2026/2027 Berbasis Data Nyata CAP BMKG, Anomali Hidrometeorologi & TMA Sungai (Fokus Kec. ${currentDistrict.name})"
            }
            OfficialReleaseDocumentMode.LAPORAN_BERJENJANG_PIMPINAN -> {
                "Laporan Situasi, Permohonan Arahan & Saran Tindak Berjenjang (${tier.shortBadge}) Terkait 8 Langkah Kesiapsiagaan Musim Hujan 2026/2027, CAP BMKG & TMA DAS Mukomuko"
            }
        }

        // I. Dasar Hukum & Ringkasan Eksekutif
        val section1 = buildString {
            append("Dengan hormat,\n")
            append("Menindaklanjuti mandat Undang-Undang Nomor 24 Tahun 2007 tentang Penanggulangan Bencana, ")
            append("Dokumen Kajian Risiko Bencana (KRB) Kabupaten Mukomuko Tahun 2026–2030, Dokumen Rencana Penanggulangan Bencana (RPB) Tahun 2025–2029, ")
            append("serta Peraturan Daerah Kabupaten Mukomuko Nomor 12 Tahun 2025 tentang RTRW Tahun 2025–2045, ")
            append("bersama ini Pusdalops-PB BPBD Kabupaten Mukomuko menyampaikan ")
            if (mode == OfficialReleaseDocumentMode.PEMBERITAHUAN_RILIS_RESMI) {
                append("Pemberitahuan dan Rilis Resmi Kesiapsiagaan Bencana Hidrometeorologi ")
            } else {
                append("Laporan Situasi dan Kesiapsiagaan Berjenjang kepada Pimpinan ")
            }
            append("berdasarkan data telemetri nyata dan observasi lapangan per $timeWibDisplay (100% Data Nyata, Tanpa Angka Simulasi/Dummy).")
        }

        // II. Rincian Data Faktual Pemantauan Nyata (Zero Dummy)
        val section2 = buildString {
            // 1. Umpan Resmi Nowcasting CAP XML BMKG
            append("1. Umpan Resmi Nowcasting Cuaca Ekstrem BMKG (Common Alerting Protocol / CAP XML Bengkulu):\n")
            if (capSyncResult == null || !capSyncResult.isNetworkSynced) {
                append("   • Status Umpan CAP BMKG: Belum disinkronkan pada sesi ini (Endpoint resmi: https://www.bmkg.go.id/alerts/nowcast/id).\n")
            } else if (capSyncResult.hasActiveBengkuluAlert) {
                append("   • Status Umpan CAP BMKG: AKTIF (${capSyncResult.bengkuluAlerts.size} Rilis Resmi Provinsi Bengkulu, diperiksa pada ${capSyncResult.lastCheckedWibFormatted}).\n")
                capSyncResult.bengkuluAlerts.forEachIndexed { idx, alert ->
                    val kecText = if (alert.affectedMukomukoDistricts.isNotEmpty()) {
                        alert.affectedMukomukoDistricts.joinToString(", ")
                    } else {
                        "Wilayah Provinsi Bengkulu / Pemantauan Kab. Mukomuko"
                    }
                    append("   • Rilis #${idx + 1} [${alert.normalizedBpbdSeverity}]: ${alert.headline}. Kecamatan Terdampak: $kecText. Berlaku: ${alert.effective} s/d ${alert.expires.ifBlank { "-" }}.\n")
                }
            } else {
                append("   • Status Umpan CAP BMKG: NIHIL PERINGATAN DINI CAP AKTIF untuk wilayah Provinsi Bengkulu / Kabupaten Mukomuko (Pemeriksaan server nyata: ${capSyncResult.lastCheckedWibFormatted}; Rilis server: ${capSyncResult.feedLastBuildDate.ifBlank { "Tersinkron" }}).\n")
            }

            append("\n")

            // 2. Telemetri Observasi Anomali Hidrometeorologi 30 Hari Terakhir & Prakiraan 7 Hari
            append("2. Telemetri Nyata Anomali Perubahan Cuaca & Hidrometeorologi 30 Hari (Fokus Kec. ${currentDistrict.name}):\n")
            if (hydroSnapshot == null || !hydroSnapshot.isRealTelemetrySynced) {
                append("   • Status Telemetri 30 Hari: Menunggu sinkronisasi deret observasi meteorologi harian pada koordinat Kecamatan ${currentDistrict.name} (Tanpa angka dummy).\n")
            } else {
                append(
                    String.format(
                        Locale.US,
                        "   • Akumulasi Curah Hujan Observasi Nyata: 3 Hari = %.1f mm | 7 Hari = %.1f mm | 10 Hari (Dasarian) = %.1f mm | 30 Hari = %.1f mm.\n",
                        hydroSnapshot.rain3DaysCumulativeMm,
                        hydroSnapshot.rain7DaysCumulativeMm,
                        hydroSnapshot.rain10DaysDasarianMm,
                        hydroSnapshot.rain30DaysCumulativeMm
                    )
                )
                append(
                    String.format(
                        Locale.US,
                        "   • Prakiraan Akumulasi Hujan Ke Depan: 3 Hari Ke Depan = %.1f mm | 7 Hari Ke Depan = %.1f mm.\n",
                        hydroSnapshot.forecastNext3DaysMm,
                        hydroSnapshot.forecastNext7DaysMm
                    )
                )
                append(
                    String.format(
                        Locale.US,
                        "   • Indeks Kejenuhan Tanah (Antecedent Precipitation Index / API): %.1f mm — Status: %s.\n",
                        hydroSnapshot.apiSaturationIndexMm,
                        hydroSnapshot.soilSaturationLevel.label
                    )
                )
                val tempSign = if (hydroSnapshot.tempAnomalyDeltaC >= 0) "+" else ""
                append(
                    String.format(
                        Locale.US,
                        "   • Sifat Hujan BMKG & Hari Tanpa Hujan (HTH): %s (%d%% terhadap normal dasarian) | HTH: %s (Hujan terakhir: %s) | Anomali Suhu 30 Hari: %s%.1f°C (Rata-rata %.1f°C).\n",
                        hydroSnapshot.bmkgRainfallNature.label,
                        hydroSnapshot.dasarianRainRatioPercent,
                        hydroSnapshot.hthBmkgCategoryLabel,
                        hydroSnapshot.lastRainDateIso,
                        tempSign,
                        hydroSnapshot.tempAnomalyDeltaC,
                        hydroSnapshot.observed30DayMeanTempC
                    )
                )
            }

            append("\n")

            // 3. Pencatatan Nyata Tinggi Muka Air (TMA / Peilschaal / AWLR) 4 Pos Utama Mukomuko
            append("3. Status Nyata Tinggi Muka Air (TMA / Papan Duga Peilschaal / AWLR BWS Sumatera VII):\n")
            val latestPerStation = TmaMonitoringRepository.OFFICIAL_STATIONS.associate { st ->
                st.stationId to tmaObservations
                    .filter { it.stationId == st.stationId }
                    .maxByOrNull { it.observedAtMillis }
            }
            TmaMonitoringRepository.OFFICIAL_STATIONS.forEach { station ->
                val rec = latestPerStation[station.stationId]
                if (rec == null) {
                    append("   • ${station.stationName} (${station.riverBasinName}): BELUM ADA CATATAN TMA NYATA (Ambang Waspada ≥ ${station.waspadaThresholdCm.toInt()} cm, Siaga ≥ ${station.siagaThresholdCm.toInt()} cm, Awas ≥ ${station.awasThresholdCm.toInt()} cm).\n")
                } else {
                    append(
                        String.format(
                            Locale.US,
                            "   • %s (%s): %.0f cm (%.2f m) — Status: %s | Pintu Air: %s | Tren: %s | Waktu: %s | Petugas: %s (%s).\n",
                            station.stationName,
                            station.riverBasinName,
                            rec.waterLevelCm,
                            rec.waterLevelCm / 100.0,
                            rec.status.badgeLabel,
                            rec.gateStatus,
                            rec.waterTrend,
                            rec.observedAtWibFormatted,
                            rec.observerName,
                            rec.observerUnitOrRole
                        )
                    )
                }
            }

            // 4. Parameter Gempa Bumi Terkini WRS-BMKG (bila tersedia)
            if (latestEarthquake != null) {
                append("\n4. Informasi Kegempaan Terkini InaTEWS / WRS-BMKG:\n")
                append("   • Gempa Terakhir Tercatat Server BMKG: M ${latestEarthquake.magnitude} pada ${latestEarthquake.date} pukul ${latestEarthquake.timeWib}, Kedalaman ${latestEarthquake.depth}, Wilayah: ${latestEarthquake.region} (${latestEarthquake.potentialTsunami}).")
            }
        }

        // III. Integrasi Penguatan Lokal Kabupaten Mukomuko (Opsi Utama) & Pedoman Nasional 8 Langkah (2 Mode Bahasa Resmi)
        val section3 = buildSection3WithPreparednessFramework(
            frameworkOption = frameworkOption,
            languageMode = languageMode,
            tier = tier,
            currentDistrictName = currentDistrict.name,
            hydroSnapshot = hydroSnapshot,
            selectedLocalStepNumbers = selectedLocalSteps,
            selectedNationalStepNumbers = selectedPreparednessSteps
        )

        val section4 = when (languageMode) {
            PreparednessLanguageMode.RILIS_RESMI ->
                "Demikian Surat Pemberitahuan, Rilis Resmi, dan Langkah Kesiapsiagaan Menghadapi Musim Hujan Tahun 2026/2027 Kabupaten Mukomuko ini disampaikan untuk menjadi pedoman kewaspadaan dini bersama. Atas perhatian dan sinergi seluruh pihak, diucapkan terima kasih."
            PreparednessLanguageMode.PERMOHONAN_SARAN_PIMPINAN ->
                "Demikian Laporan Situasi, Permohonan Arahan, dan Saran Tindak Berjenjang ini kami sampaikan dengan data sebenarnya sebagai bahan pertimbangan serta pengambilan keputusan Pimpinan. Atas arahan dan petunjuk Bapak/Ibu Pimpinan, kami ucapkan terima kasih."
        }

        return OfficialBpbdReleaseReportPayload(
            documentMode = mode,
            hierarchyTier = tier,
            archiveClassification = classification,
            nomorSurat = nomorSurat,
            sifatSurat = sifatSurat,
            lampiranSurat = "1 (Satu) Berkas Lembar Telemetri & Pemantauan Nyata",
            tanggalSuratDisplay = dateDisplay,
            tanggalIso = dateIso,
            tempatSurat = "Mukomuko",
            kepadaYth = tier.defaultRecipientYth,
            dariPengirim = tier.defaultSenderFrom,
            perihal = perihal,
            section1DasarDanRingkasan = section1,
            section2DataFaktualNyata = section2,
            section3ArahanDanTindakLanjut = section3,
            section4Penutup = section4,
            tembusanText = tier.defaultTembusan,
            pelaporJabatan = pelaporJabatan,
            pelaporNama = pelaporNama,
            pelaporNip = pelaporNip,
            penandatanganJabatan = penandatanganJabatan,
            penandatanganNama = penandatanganNama,
            penandatanganNip = penandatanganNip,
            preparednessLanguageMode = languageMode,
            preparednessFrameworkOption = frameworkOption
        )
    }

    /**
     * Merender teks ringkasan lengkap untuk disimpan sebagai draf Surat Keluar E-Office (`outgoing_mails`).
     */
    fun formatFullBodyForEOffice(payload: OfficialBpbdReleaseReportPayload): String {
        return buildString {
            appendLine("[${payload.documentMode.documentHeaderTitle} — ${payload.hierarchyTier.shortBadge}]")
            appendLine("Kerangka Aksi: ${payload.preparednessFrameworkOption.shortTitle}")
            appendLine("Mode Bahasa: ${payload.preparednessLanguageMode.shortLabel}")
            appendLine("Dari: ${payload.dariPengirim}")
            appendLine("Kepada Yth.: ${payload.kepadaYth.replace("\n", " ")}")
            appendLine()
            appendLine("I. DASAR & RINGKASAN EKSEKUTIF")
            appendLine(payload.section1DasarDanRingkasan.trim())
            appendLine()
            appendLine("II. DATA FAKTUAL PEMANTAUAN NYATA (CAP BMKG, ANOMALI 30 HARI & TMA SUNGAI)")
            appendLine(payload.section2DataFaktualNyata.trim())
            appendLine()
            appendLine(
                payload.documentMode.section3HeadingTitle(
                    languageMode = payload.preparednessLanguageMode,
                    frameworkOption = payload.preparednessFrameworkOption
                )
            )
            appendLine(payload.section3ArahanDanTindakLanjut.trim())
            appendLine()
            appendLine("IV. PENUTUP")
            appendLine(payload.section4Penutup.trim())
            if (payload.tembusanText.isNotBlank()) {
                appendLine()
                appendLine("Tembusan Yth.:")
                appendLine(payload.tembusanText.trim())
            }
        }.trim()
    }

    /**
     * Membangun dokumen PDF A4 resmi dengan Kop Surat Standar Resmi BPBD Kabupaten Mukomuko
     * (`ReportExporter.drawKopSuratResmi`), tata letak surat dinas sesuai Permendagri No. 1 Tahun 2023
     * & Peraturan BNPB No. 7 Tahun 2020, serta blok tanda tangan berjenjang.
     */
    fun buildOfficialPdfBytes(
        context: Context,
        payload: OfficialBpbdReleaseReportPayload
    ): ByteArray {
        requireVerifiedOfficerSession(context)

        val docSettings = DocumentSettingsRepository.getCachedOrDefaultSettings(context).clamped()
        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

        if (!isRobolectric) {
            try {
                val pdfDocument = PdfDocument()
                var pageNumber = 1
                var activePage: PdfDocument.Page? = null

                try {
                    fun startNewPage(pageNum: Int): Pair<PdfDocument.Page, Float> {
                        val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNum).create()
                        val page = pdfDocument.startPage(pageInfo)
                        activePage = page
                        val canvas = page.canvas
                        canvas.drawColor(Color.WHITE)
                        val startY = if (pageNum == 1) {
                            ReportExporter.drawKopSuratResmi(
                                context = context,
                                canvas = canvas,
                                pageWidth = A4_WIDTH,
                                margin = MARGIN,
                                pageNumber = 1,
                                documentSettings = docSettings,
                                spacingAfterLine = 14f
                            )
                        } else {
                            if (com.example.training.SandboxTrainingManager.isSandboxModeActive()) {
                                ReportExporter.drawSandboxTrainingWatermark(canvas, A4_WIDTH, A4_HEIGHT, MARGIN)
                                MARGIN + 18f
                            } else {
                                MARGIN + 6f
                            }
                        }
                        return page to startY
                    }

                    val contentWidth = A4_WIDTH - (MARGIN * 2f)
                    val maxBottomY = A4_HEIGHT - 44f

                    val bodyPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(20, 30, 48)
                            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                            textSize = 9.6f
                        }
                    )
                    val boldPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(15, 23, 42)
                            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                            textSize = 9.8f
                        }
                    )
                    val sectionHeaderPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(15, 23, 42)
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            textSize = 9.4f
                        }
                    )
                    val smallSansPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(71, 85, 105)
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                            textSize = 8.2f
                        }
                    )

                    fun buildLayout(
                        text: String,
                        paint: TextPaint,
                        width: Int,
                        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
                    ): StaticLayout {
                        val normalized = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(text)
                        val configured = PdfTextAutoShrinkHelper.configurePdfPaint(TextPaint(paint), letterSpacingEm = 0.015f)
                        return StaticLayout.Builder
                            .obtain(normalized, 0, normalized.length, configured, width.coerceAtLeast(40))
                            .setAlignment(align)
                            .setLineSpacing(2.2f, 1f)
                            .build()
                    }

                    var (currentPage, y) = startNewPage(pageNumber)
                    var canvas: Canvas = currentPage.canvas

                    fun ensureVerticalSpace(requiredHeight: Float) {
                        if (y + requiredHeight > maxBottomY) {
                            ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)
                            pdfDocument.finishPage(currentPage)
                            activePage = null
                            pageNumber += 1
                            val next = startNewPage(pageNumber)
                            currentPage = next.first
                            canvas = currentPage.canvas
                            y = next.second
                        }
                    }

                    // 1. Pita Judul Dokumen & Jenjang Berjenjang
                    val headerBoxH = 26f
                    val headerRect = RectF(MARGIN, y, A4_WIDTH - MARGIN, y + headerBoxH)
                    val headerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(241, 245, 249)
                        style = Paint.Style.FILL
                    }
                    val headerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(15, 23, 42)
                        style = Paint.Style.STROKE
                        strokeWidth = 0.9f
                    }
                    canvas.drawRoundRect(headerRect, 4f, 4f, headerFill)
                    canvas.drawRoundRect(headerRect, 4f, 4f, headerStroke)

                    val centerTitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(boldPaint).apply {
                            textAlign = Paint.Align.CENTER
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        }
                    )
                    PdfTextAutoShrinkHelper.drawAutoShrinkText(
                        canvas = canvas,
                        text = payload.documentMode.documentHeaderTitle,
                        x = A4_WIDTH / 2f,
                        y = y + 11f,
                        maxWidth = contentWidth - 16f,
                        basePaint = centerTitlePaint,
                        initialFontSize = 9.5f,
                        minFontSize = 7.2f
                    )
                    val subTierPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(smallSansPaint).apply {
                            textAlign = Paint.Align.CENTER
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            color = Color.rgb(3, 105, 161)
                        }
                    )
                    PdfTextAutoShrinkHelper.drawAutoShrinkText(
                        canvas = canvas,
                        text = "${payload.hierarchyTier.titleLabel} • Acuan: ${OfficialDocumentNumbering.LEGAL_BASIS_SHORT}",
                        x = A4_WIDTH / 2f,
                        y = y + 21.5f,
                        maxWidth = contentWidth - 16f,
                        basePaint = subTierPaint,
                        initialFontSize = 7.6f,
                        minFontSize = 5.5f
                    )
                    y += headerBoxH + 10f

                    // 2. Baris Tanggal (Kanan) & Metadata Nomor/Sifat/Lampiran/Hal (Kiri)
                    val dateRightPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
                    )
                    val dateText = "${payload.tempatSurat}, ${payload.tanggalSuratDisplay}"
                    val dateMaxW = contentWidth * 0.38f
                    val resolvedDateSize = PdfTextAutoShrinkHelper.drawAutoShrinkText(
                        canvas = canvas,
                        text = dateText,
                        x = A4_WIDTH - MARGIN,
                        y = y + 9f,
                        maxWidth = dateMaxW,
                        basePaint = dateRightPaint,
                        initialFontSize = 9.4f,
                        minFontSize = 7.5f
                    )
                    val measuredDatePaint = PdfTextAutoShrinkHelper.configurePdfPaint(Paint(dateRightPaint), 0.03f).apply {
                        textSize = resolvedDateSize
                    }
                    val actualDateWidth = measuredDatePaint.measureText(
                        PdfTextAutoShrinkHelper.normalizePdfWordSpacing(dateText)
                    ).coerceAtMost(dateMaxW)

                    val labelW = 68f
                    val colonX = MARGIN + labelW
                    val valueX = colonX + 8f
                    val nomorMaxWidth = (A4_WIDTH - MARGIN - actualDateWidth - 14f - valueX).coerceAtLeast(160f)
                    val fullMetaValueW = (A4_WIDTH - MARGIN - valueX).toInt().coerceAtLeast(180)

                    // Baris 1: Nomor Surat (satu garis sejajar dengan tanggal di kanan, anti-tabrakan)
                    ensureVerticalSpace(16f)
                    PdfTextAutoShrinkHelper.drawPdfText(canvas, "Nomor", MARGIN, y + 9f, boldPaint)
                    PdfTextAutoShrinkHelper.drawPdfText(canvas, ":", colonX, y + 9f, boldPaint)
                    PdfTextAutoShrinkHelper.drawAutoShrinkText(
                        canvas = canvas,
                        text = payload.nomorSurat.ifBlank { "-" },
                        x = valueX,
                        y = y + 9f,
                        maxWidth = nomorMaxWidth,
                        basePaint = boldPaint,
                        initialFontSize = 9.5f,
                        minFontSize = 7.0f
                    )
                    y += 14.5f

                    // Baris Metadata lanjutan di bawah garis tanggal (memanfaatkan lebar penuh kertas A4)
                    val metaRows = listOf(
                        "Klasifikasi" to "${payload.archiveClassification.code} (${payload.archiveClassification.shortLabel})",
                        "Sifat" to payload.sifatSurat,
                        "Lampiran" to payload.lampiranSurat,
                        "Dari" to payload.dariPengirim,
                        "Perihal" to payload.perihal
                    )
                    metaRows.forEach { (lbl, valTxt) ->
                        val lyt = buildLayout(
                            valTxt.ifBlank { "-" },
                            if (lbl == "Perihal") boldPaint else bodyPaint,
                            fullMetaValueW
                        )
                        ensureVerticalSpace(lyt.height + 4f)
                        PdfTextAutoShrinkHelper.drawPdfText(canvas, lbl, MARGIN, y + 9f, boldPaint)
                        PdfTextAutoShrinkHelper.drawPdfText(canvas, ":", colonX, y + 9f, boldPaint)
                        canvas.save()
                        canvas.translate(valueX, y)
                        lyt.draw(canvas)
                        canvas.restore()
                        y += lyt.height + 3f
                    }

                    y += 6f
                    // 3. Blok Tujuan Berjenjang (Kepada Yth.)
                    val destBlock = "Kepada Yth.\n${payload.kepadaYth.trim()}\ndi -\n    Tempat"
                    val destLayout = buildLayout(destBlock, boldPaint, contentWidth.toInt())
                    ensureVerticalSpace(destLayout.height + 10f)
                    canvas.save()
                    canvas.translate(MARGIN, y)
                    destLayout.draw(canvas)
                    canvas.restore()
                    y += destLayout.height + 10f

                    // Helper gambar sub-bagian berparagraf
                    fun drawSection(sectionTitle: String, sectionBody: String) {
                        val cleanBody = sectionBody.trim()
                        if (cleanBody.isBlank()) return
                        val titleLayout = buildLayout(sectionTitle, sectionHeaderPaint, contentWidth.toInt())
                        ensureVerticalSpace(titleLayout.height + 24f)
                        canvas.save()
                        canvas.translate(MARGIN, y)
                        titleLayout.draw(canvas)
                        canvas.restore()
                        y += titleLayout.height + 3f

                        // Pecah per baris agar pindah halaman rapi pada laporan panjang
                        val paragraphs = cleanBody.split("\n")
                        for (para in paragraphs) {
                            val trimmedPara = para.trimEnd()
                            if (trimmedPara.isBlank()) {
                                y += 4f
                                continue
                            }
                            val pLayout = buildLayout(trimmedPara, bodyPaint, contentWidth.toInt())
                            ensureVerticalSpace(pLayout.height + 3f)
                            canvas.save()
                            canvas.translate(MARGIN, y)
                            pLayout.draw(canvas)
                            canvas.restore()
                            y += pLayout.height + 2.5f
                        }
                        y += 6f
                    }

                    drawSection(
                        "I. DASAR HUKUM & RINGKASAN EKSEKUTIF",
                        payload.section1DasarDanRingkasan
                    )
                    drawSection(
                        "II. DATA FAKTUAL PEMANTAUAN NYATA (CAP BMKG, ANOMALI 30 HARI & TMA SUNGAI/BENDUNG)",
                        payload.section2DataFaktualNyata
                    )
                    drawSection(
                        payload.documentMode.section3HeadingTitle(
                            languageMode = payload.preparednessLanguageMode,
                            frameworkOption = payload.preparednessFrameworkOption
                        ),
                        payload.section3ArahanDanTindakLanjut
                    )
                    drawSection(
                        "IV. PENUTUP",
                        payload.section4Penutup
                    )

                    // 5. Blok Tanda Tangan Berjenjang & Kolom TTE (Proporsional mengacu pada Laporan Harian Pusdalops)
                    // Jarak ruang tanda tangan / QR TTE = 85 pt dari baris kedua jabatan ke nama pejabat (sama dengan Laporan Harian Pusdalops)
                    val sigBlockHeight = TteSignaturePlacementStandard.RESERVE_HEIGHT_DUAL_COL
                    ensureVerticalSpace(sigBlockHeight)
                    y += 8f
                    val releaseSigAnchors = mutableListOf<TteSignaturePlacementStandard.StandardSignatureSlotAnchor>()

                    val colThirdW = contentWidth / 3f
                    val sideBoxMaxW = (colThirdW + 24f).coerceIn(180f, 214f)
                    val singleBoxMaxW = 216f.coerceAtMost(contentWidth * 0.58f)
                    val leftColCenterX = MARGIN + (colThirdW * 0.55f)
                    val rightColCenterX = A4_WIDTH - MARGIN - (colThirdW * 0.55f)

                    val roleFontSize = 9.0f
                    val nameFontSize = 9.4f
                    val nipFontSize = 8.8f

                    val sigRoleNormalCentered = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(15, 23, 42)
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                            textSize = roleFontSize
                            textAlign = Paint.Align.CENTER
                        }
                    )
                    val sigRoleBoldCentered = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(15, 23, 42)
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            textSize = roleFontSize
                            textAlign = Paint.Align.CENTER
                        }
                    )
                    val sigNameBoldUnderlined = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(15, 23, 42)
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            textSize = nameFontSize
                            isUnderlineText = true
                            textAlign = Paint.Align.CENTER
                        }
                    )
                    val sigNipCentered = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(30, 41, 59)
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                            textSize = nipFontSize
                            textAlign = Paint.Align.CENTER
                        }
                    )
                    val qrCaptionPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(6, 95, 70)
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            textAlign = Paint.Align.CENTER
                            textSize = 6.8f
                        }
                    )

                    fun splitRoleTwoLines(rawRole: String): Pair<String, String> {
                        val upper = rawRole.trim().uppercase(Locale.getDefault())
                        val bpbdIdx = upper.indexOf("BPBD")
                        return if (bpbdIdx > 0) {
                            val line1 = upper.substring(0, bpbdIdx).trim().ifBlank { upper }
                            val line2 = upper.substring(bpbdIdx).trim().ifBlank { "BPBD KABUPATEN MUKOMUKO" }
                            line1 to line2
                        } else {
                            upper.ifBlank { "PEJABAT BERWENANG" } to "BPBD KABUPATEN MUKOMUKO"
                        }
                    }

                    val approvedTteForDoc = runCatching {
                        if (context != null && payload.nomorSurat.isNotBlank()) {
                            com.example.data.repository.TteApprovalRepository.getInstance(context)
                                .allRequests.value
                                .filter { rec ->
                                    rec.isApproved &&
                                        rec.docId.isNotBlank() &&
                                        rec.nomorSurat.equals(payload.nomorSurat.trim(), ignoreCase = true)
                                }
                        } else {
                            emptyList()
                        }
                    }.getOrDefault(emptyList())

                    fun findApprovedTteForColumn(expectedNip: String, isPrimarySignatory: Boolean): com.example.model.SignatureRequestRecord? {
                        val cleanNip = com.example.model.SignatureRequestRecord.normalizeNip(expectedNip)
                        if (cleanNip.isNotBlank()) {
                            val byNip = approvedTteForDoc.firstOrNull {
                                com.example.model.SignatureRequestRecord.normalizeNip(it.targetSignatory) == cleanNip
                            }
                            if (byNip != null) return byNip
                        }
                        return if (isPrimarySignatory && approvedTteForDoc.size == 1) approvedTteForDoc.first() else null
                    }

                    fun drawQrInSignatureColumn(
                        centerX: Float,
                        roleLine2Y: Float,
                        maxColW: Float,
                        tteRec: com.example.model.SignatureRequestRecord?
                    ) {
                        if (tteRec == null || !tteRec.isApproved || tteRec.docId.isBlank()) return
                        val verifyUrl = QrCodeGenerator.buildVerifyUrl(tteRec.docId)
                        TteSignaturePlacementStandard.drawQrCenteredInBounds(
                            canvas = canvas,
                            centerXPt = centerX,
                            topPt = roleLine2Y + 6f,
                            bottomPt = roleLine2Y + TteSignaturePlacementStandard.STANDARD_MULTI_COL_GAP_PT - 11f,
                            maxWidthPt = maxColW,
                            verifyUrl = verifyUrl,
                            preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_MULTI_COL_PT
                        )
                    }

                    if (payload.hierarchyTier.usesDualHierarchicalSignature) {
                        // Standar Baku Berjenjang J1–J2:
                        // - Kolom KIRI (SLOT_LEFT)  : Pejabat / Petugas Pelapor & Penyusun (Operator pada J1, Manajer pada J2)
                        // - Kolom KANAN (SLOT_RIGHT): Pejabat Mengetahui / Atasan Penerima Laporan (Manajer pada J1, Kepala Pelaksana BPBD pada J2)
                        val leftHeaderCaption = "Yang Melaporkan / Penyusun,"
                        val rightHeaderCaption = "${payload.tempatSurat}, ${payload.tanggalSuratDisplay}"

                        val leftJabatan = payload.pelaporJabatan
                        val leftNama = payload.pelaporNama
                        val leftNip = payload.pelaporNip
                        val leftIsPrimary = false

                        val rightJabatan = payload.penandatanganJabatan
                        val rightNama = payload.penandatanganNama
                        val rightNip = payload.penandatanganNip
                        val rightIsPrimary = true

                        val (leftRole1, leftRole2) = splitRoleTwoLines(leftJabatan)
                        val (rightRole1, rightRole2) = splitRoleTwoLines(rightJabatan)

                        val topSigY = y
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = canvas,
                            text = leftHeaderCaption,
                            x = leftColCenterX,
                            y = topSigY,
                            maxWidth = sideBoxMaxW,
                            basePaint = sigRoleNormalCentered,
                            initialFontSize = 8.6f,
                            minFontSize = 6.8f
                        )
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = canvas,
                            text = rightHeaderCaption,
                            x = rightColCenterX,
                            y = topSigY,
                            maxWidth = sideBoxMaxW,
                            basePaint = sigRoleNormalCentered,
                            initialFontSize = 8.6f,
                            minFontSize = 6.8f
                        )

                        val role1Y = topSigY + 12.5f
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = canvas,
                            text = leftRole1,
                            x = leftColCenterX,
                            y = role1Y,
                            maxWidth = sideBoxMaxW,
                            basePaint = sigRoleBoldCentered,
                            initialFontSize = roleFontSize,
                            minFontSize = 6.8f
                        )
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = canvas,
                            text = rightRole1,
                            x = rightColCenterX,
                            y = role1Y,
                            maxWidth = sideBoxMaxW,
                            basePaint = sigRoleBoldCentered,
                            initialFontSize = roleFontSize,
                            minFontSize = 6.8f
                        )

                        val role2Y = role1Y + 12.5f
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = canvas,
                            text = leftRole2,
                            x = leftColCenterX,
                            y = role2Y,
                            maxWidth = sideBoxMaxW,
                            basePaint = sigRoleNormalCentered,
                            initialFontSize = roleFontSize,
                            minFontSize = 6.8f
                        )
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = canvas,
                            text = rightRole2,
                            x = rightColCenterX,
                            y = role2Y,
                            maxWidth = sideBoxMaxW,
                            basePaint = sigRoleNormalCentered,
                            initialFontSize = roleFontSize,
                            minFontSize = 6.8f
                        )

                        val sigGapPt = TteSignaturePlacementStandard.STANDARD_MULTI_COL_GAP_PT
                        val sigPageIdx = (pageNumber - 1).coerceAtLeast(0)
                        releaseSigAnchors += TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                            slotTag = TteSignaturePlacementStandard.SLOT_LEFT,
                            pageIndex = sigPageIdx,
                            centerXPt = leftColCenterX,
                            topPt = role2Y + 6f,
                            bottomPt = role2Y + sigGapPt - 11f,
                            maxWidthPt = sideBoxMaxW,
                            preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_MULTI_COL_PT
                        )
                        releaseSigAnchors += TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                            slotTag = TteSignaturePlacementStandard.SLOT_RIGHT,
                            pageIndex = sigPageIdx,
                            centerXPt = rightColCenterX,
                            topPt = role2Y + 6f,
                            bottomPt = role2Y + sigGapPt - 11f,
                            maxWidthPt = sideBoxMaxW,
                            preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_MULTI_COL_PT
                        )

                        drawQrInSignatureColumn(
                            centerX = leftColCenterX,
                            roleLine2Y = role2Y,
                            maxColW = sideBoxMaxW,
                            tteRec = findApprovedTteForColumn(leftNip, isPrimarySignatory = leftIsPrimary)
                        )
                        drawQrInSignatureColumn(
                            centerX = rightColCenterX,
                            roleLine2Y = role2Y,
                            maxColW = sideBoxMaxW,
                            tteRec = findApprovedTteForColumn(rightNip, isPrimarySignatory = rightIsPrimary)
                        )

                        // Ruang TTE proporsional 85 pt mengacu Laporan Harian Pusdalops (cukup untuk QR 56 pt + caption verifikasi)
                        val nameY = role2Y + sigGapPt
                        val leftNameUpper = leftNama.uppercase(Locale.getDefault())
                        val rightNameUpper = rightNama.uppercase(Locale.getDefault())

                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = canvas,
                            text = leftNameUpper,
                            x = leftColCenterX,
                            y = nameY,
                            maxWidth = sideBoxMaxW,
                            basePaint = sigNameBoldUnderlined,
                            initialFontSize = nameFontSize,
                            minFontSize = 6.8f
                        )
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = canvas,
                            text = rightNameUpper,
                            x = rightColCenterX,
                            y = nameY,
                            maxWidth = sideBoxMaxW,
                            basePaint = sigNameBoldUnderlined,
                            initialFontSize = nameFontSize,
                            minFontSize = 6.8f
                        )

                        val nipY = nameY + 12.5f
                        if (leftNip.isNotBlank()) {
                            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                                canvas = canvas,
                                text = "NIP. $leftNip",
                                x = leftColCenterX,
                                y = nipY,
                                maxWidth = sideBoxMaxW,
                                basePaint = sigNipCentered,
                                initialFontSize = nipFontSize,
                                minFontSize = 6.5f
                            )
                        }
                        if (rightNip.isNotBlank()) {
                            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                                canvas = canvas,
                                text = "NIP. $rightNip",
                                x = rightColCenterX,
                                y = nipY,
                                maxWidth = sideBoxMaxW,
                                basePaint = sigNipCentered,
                                initialFontSize = nipFontSize,
                                minFontSize = 6.5f
                            )
                        }
                        y = nipY + 14f
                    } else {
                        // Blok Tanda Tangan Pimpinan (Kode J3 & J4 — Kalaksa BPBD) di Kanan Bawah
                        // Mengacu ukuran jarak kolom TTE Laporan Harian Pusdalops (85 pt dari jabatan ke nama pejabat)
                        val (sigRole1, sigRole2) = splitRoleTwoLines(payload.penandatanganJabatan)

                        val topSigY = y
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = canvas,
                            text = "${payload.tempatSurat}, ${payload.tanggalSuratDisplay}",
                            x = rightColCenterX,
                            y = topSigY,
                            maxWidth = singleBoxMaxW,
                            basePaint = sigRoleNormalCentered,
                            initialFontSize = 8.8f,
                            minFontSize = 6.8f
                        )
                        val role1Y = topSigY + 12.5f
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = canvas,
                            text = sigRole1,
                            x = rightColCenterX,
                            y = role1Y,
                            maxWidth = singleBoxMaxW,
                            basePaint = sigRoleBoldCentered,
                            initialFontSize = roleFontSize,
                            minFontSize = 6.8f
                        )
                        val role2Y = role1Y + 12.5f
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = canvas,
                            text = sigRole2,
                            x = rightColCenterX,
                            y = role2Y,
                            maxWidth = singleBoxMaxW,
                            basePaint = sigRoleNormalCentered,
                            initialFontSize = roleFontSize,
                            minFontSize = 6.8f
                        )

                        val sigGapPt = TteSignaturePlacementStandard.STANDARD_MULTI_COL_GAP_PT
                        releaseSigAnchors += TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                            slotTag = TteSignaturePlacementStandard.SLOT_RIGHT,
                            pageIndex = (pageNumber - 1).coerceAtLeast(0),
                            centerXPt = rightColCenterX,
                            topPt = role2Y + 6f,
                            bottomPt = role2Y + sigGapPt - 11f,
                            maxWidthPt = singleBoxMaxW,
                            preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_MULTI_COL_PT
                        )

                        drawQrInSignatureColumn(
                            centerX = rightColCenterX,
                            roleLine2Y = role2Y,
                            maxColW = singleBoxMaxW,
                            tteRec = findApprovedTteForColumn(payload.penandatanganNip, isPrimarySignatory = true)
                        )

                        // Ruang TTE proporsional 85 pt mengacu Laporan Harian Pusdalops
                        val nameY = role2Y + sigGapPt
                        val rightNameUpper = payload.penandatanganNama.uppercase(Locale.getDefault())
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = canvas,
                            text = rightNameUpper,
                            x = rightColCenterX,
                            y = nameY,
                            maxWidth = singleBoxMaxW,
                            basePaint = sigNameBoldUnderlined,
                            initialFontSize = nameFontSize,
                            minFontSize = 6.8f
                        )
                        val nipY = nameY + 12.5f
                        if (payload.penandatanganNip.isNotBlank()) {
                            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                                canvas = canvas,
                                text = "NIP. ${payload.penandatanganNip}",
                                x = rightColCenterX,
                                y = nipY,
                                maxWidth = singleBoxMaxW,
                                basePaint = sigNipCentered,
                                initialFontSize = nipFontSize,
                                minFontSize = 6.5f
                            )
                        }
                        y = nipY + 14f
                    }

                    // 6. Tembusan Berjenjang
                    if (payload.tembusanText.isNotBlank()) {
                        val tembusanBlock = "Tembusan disampaikan kepada Yth.:\n${payload.tembusanText.trim()}"
                        val tembLayout = buildLayout(tembusanBlock, smallSansPaint, contentWidth.toInt())
                        ensureVerticalSpace(tembLayout.height + 8f)
                        canvas.save()
                        canvas.translate(MARGIN, y)
                        tembLayout.draw(canvas)
                        canvas.restore()
                        y += tembLayout.height + 6f
                    }

                    ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)
                    pdfDocument.finishPage(currentPage)
                    activePage = null

                    val bos = ByteArrayOutputStream()
                    pdfDocument.writeTo(bos)
                    val bytes = bos.toByteArray()
                    val hasPdfHeader = bytes.size > 64 &&
                        bytes[0] == '%'.code.toByte() &&
                        bytes[1] == 'P'.code.toByte() &&
                        bytes[2] == 'D'.code.toByte() &&
                        bytes[3] == 'F'.code.toByte()
                    if (hasPdfHeader) {
                        return TteSignaturePlacementStandard.appendAnchorsToPdfBytes(bytes, releaseSigAnchors)
                    }
                } finally {
                    runCatching { activePage?.let { pdfDocument.finishPage(it) } }
                    runCatching { pdfDocument.close() }
                }
            } catch (_: Exception) {
            }
        }

        // Fallback minimal PDF untuk lingkungan JVM / Robolectric Test
        val fallbackStream = buildString {
            appendLine("BT")
            appendLine("/F1 11 Tf 40 800 Td (PEMERINTAH KABUPATEN MUKOMUKO - BPBD) Tj")
            appendLine("0 -15 Td (${payload.documentMode.documentHeaderTitle}) Tj")
            appendLine("0 -14 Td (NOMOR: ${payload.nomorSurat} | JENJANG: ${payload.hierarchyTier.shortBadge}) Tj")
            appendLine("0 -14 Td (KEPADA YTH: ${payload.kepadaYth.replace("\n", " ")}) Tj")
            appendLine("0 -14 Td (PERIHAL: ${payload.perihal.take(90)}) Tj")
            appendLine("0 -14 Td (PENANDATANGAN: ${payload.penandatanganNama} - NIP. ${payload.penandatanganNip}) Tj")
            append("ET")
        }
        val fallbackBytes = buildString {
            appendLine("%PDF-1.4")
            appendLine("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj")
            appendLine("2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj")
            appendLine("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R >> endobj")
            appendLine("4 0 obj << /Length ${fallbackStream.length} >>")
            appendLine("stream")
            appendLine(fallbackStream)
            appendLine("endstream")
            appendLine("endobj")
            appendLine("xref")
            appendLine("0 5")
            appendLine("0000000000 65535 f ")
            appendLine("trailer << /Size 5 /Root 1 0 R >>")
            appendLine("startxref")
            appendLine("0")
            append("%%EOF")
        }.toByteArray(Charsets.UTF_8)
        val contentW = A4_WIDTH - (MARGIN * 2f)
        val colThirdW = contentW / 3f
        val leftCx = MARGIN + (colThirdW * 0.55f)
        val rightCx = A4_WIDTH - MARGIN - (colThirdW * 0.55f)
        val fallbackAnchors = if (payload.hierarchyTier.usesDualHierarchicalSignature) {
            listOf(
                TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                    slotTag = TteSignaturePlacementStandard.SLOT_LEFT,
                    pageIndex = 0,
                    centerXPt = leftCx,
                    topPt = 610f,
                    bottomPt = 678f,
                    maxWidthPt = 190f,
                    preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_MULTI_COL_PT
                ),
                TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                    slotTag = TteSignaturePlacementStandard.SLOT_RIGHT,
                    pageIndex = 0,
                    centerXPt = rightCx,
                    topPt = 610f,
                    bottomPt = 678f,
                    maxWidthPt = 190f,
                    preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_MULTI_COL_PT
                )
            )
        } else {
            listOf(
                TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                    slotTag = TteSignaturePlacementStandard.SLOT_RIGHT,
                    pageIndex = 0,
                    centerXPt = rightCx,
                    topPt = 610f,
                    bottomPt = 678f,
                    maxWidthPt = 216f,
                    preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_MULTI_COL_PT
                )
            )
        }
        return TteSignaturePlacementStandard.appendAnchorsToPdfBytes(
            pdfBytes = fallbackBytes,
            anchors = fallbackAnchors
        )
    }

    /**
     * Membuat file PDF draf di cache untuk diunggah/disinkronkan ke E-Office Surat Keluar (`outgoing_mails`).
     */
    fun generateDraftPdfFile(
        context: Context,
        payload: OfficialBpbdReleaseReportPayload
    ): File {
        requireVerifiedOfficerSession(context)
        val dir = File(context.cacheDir, "bpbd_release_hierarchical_pdf").apply {
            if (!exists()) mkdirs()
        }
        val safeNomor = payload.nomorSurat.replace(Regex("[^0-9A-Za-z_-]"), "_").ifBlank { "Rilis_BPBD" }.take(45)
        val outFile = File(dir, "Naskah_BPBD_${safeNomor}_${System.currentTimeMillis() % 100000}.pdf")
        val pdfBytes = buildOfficialPdfBytes(context, payload)
        FileOutputStream(outFile).use { fos ->
            fos.write(pdfBytes)
            fos.flush()
        }
        return outFile
    }

    /**
     * Menyimpan file PDF Resmi ke folder `Downloads/SIPAGAR_KITA` dan membuka dialog bagikan Android.
     */
    fun generateAndShareOfficialPdf(
        context: Context,
        payload: OfficialBpbdReleaseReportPayload,
        launchShareIntent: Boolean = true
    ): File {
        requireVerifiedOfficerSession(context)
        val outFile = generateDraftPdfFile(context, payload)
        val safeNomor = payload.nomorSurat.replace(Regex("[^0-9A-Za-z_-]"), "_").ifBlank { "Rilis_BPBD" }.take(45)
        val downloadName = "BPBD_Mukomuko_${payload.documentMode.id}_${safeNomor}.pdf"

        var savedToDownloads = false
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, downloadName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SIPAGAR_KITA")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        outFile.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    savedToDownloads = true
                }
            }
        } catch (_: Exception) {
        }

        if (launchShareIntent) {
            runCatching {
                Toast.makeText(
                    context,
                    if (savedToDownloads) {
                        "PDF Resmi Kop BPBD tersimpan di Downloads/SIPAGAR_KITA/$downloadName"
                    } else {
                        "PDF Resmi Kop BPBD siap: ${outFile.name}"
                    },
                    Toast.LENGTH_LONG
                ).show()
            }
            runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "${payload.documentMode.titleLabel} — ${payload.nomorSurat}")
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Terlampir ${payload.documentMode.titleLabel} (${payload.hierarchyTier.shortBadge}) BPBD Kabupaten Mukomuko Nomor: ${payload.nomorSurat} perihal \"${payload.perihal}\"."
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(shareIntent, "Bagikan / Buka PDF Resmi BPBD").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        }
        return outFile
    }

    /**
     * Mencetak Naskah Dinas Resmi BPBD (ISO A4) melalui layanan cetak Android (`PrintManager`).
     */
    fun printOfficialPdf(
        context: Context,
        payload: OfficialBpbdReleaseReportPayload
    ) {
        requireVerifiedOfficerSession(context)
        val activity = DisplayScaleLockHelper.findActivity(context)
        if (activity == null) {
            Toast.makeText(context, "Konteks Activity tidak ditemukan untuk membuka dialog cetak.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val pdfBytes = buildOfficialPdfBytes(activity, payload)
            val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            if (printManager == null) {
                Toast.makeText(activity, "Layanan cetak Android tidak tersedia.", Toast.LENGTH_SHORT).show()
                return
            }
            val safeJob = payload.nomorSurat.replace(Regex("[^0-9A-Za-z_-]"), "_").ifBlank { "Naskah_BPBD" }
            val jobName = "BPBD_${payload.documentMode.id}_$safeJob"
            printManager.print(
                jobName,
                object : PrintDocumentAdapter() {
                    override fun onLayout(
                        oldAttributes: PrintAttributes?,
                        newAttributes: PrintAttributes,
                        cancellationSignal: CancellationSignal?,
                        callback: LayoutResultCallback,
                        extras: Bundle?
                    ) {
                        if (cancellationSignal?.isCanceled == true) {
                            callback.onLayoutCancelled()
                            return
                        }
                        val info = PrintDocumentInfo.Builder("$jobName.pdf")
                            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                            .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                            .build()
                        callback.onLayoutFinished(info, true)
                    }

                    override fun onWrite(
                        pages: Array<out PageRange>?,
                        destination: ParcelFileDescriptor,
                        cancellationSignal: CancellationSignal?,
                        callback: WriteResultCallback
                    ) {
                        if (cancellationSignal?.isCanceled == true) {
                            callback.onWriteCancelled()
                            return
                        }
                        try {
                            FileOutputStream(destination.fileDescriptor).use { out ->
                                out.write(pdfBytes)
                                out.flush()
                            }
                            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                        } catch (e: Exception) {
                            callback.onWriteFailed(e.localizedMessage ?: "Gagal mencetak dokumen resmi BPBD")
                        }
                    }
                },
                PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
            )
        } catch (t: Throwable) {
            Toast.makeText(
                activity,
                "Gagal mencetak dokumen: ${t.localizedMessage ?: "Kesalahan sistem cetak"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
