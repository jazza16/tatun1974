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
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.training.SandboxTrainingManager
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generator & Pratinjau PDF Dokumen ke-5 (Dokumen Pribadi Developer ditujukan ke Pimpinan):
 * "NASKAH RINGKAS PRESENTASI PIMPINAN — APLIKASI SIPAGAR KITA"
 *
 * Berisi ringkasan eksekutif padat dari Pengembang Mandiri (ARSITEK SISTEM) untuk paparan langsung
 * kepada Pimpinan Daerah / Kepala Pelaksana BPBD. Format polos tanpa kop dinas BPBD.
 */
object ExecutiveSummaryPresentationPdfExporter {

    const val DOCUMENT_TITLE = "NASKAH RINGKAS PRESENTASI PIMPINAN"
    const val DOCUMENT_APP_TITLE = "APLIKASI SIPAGAR KITA"
    const val DOCUMENT_UNIT = "Disusun oleh: ARSITEK SISTEM (Pengembang Mandiri) • Kepada Yth. Pimpinan Daerah & BPBD"
    const val DOCUMENT_NUMBER = "DEV-ARST/PRES-005/SIPAGAR/XII/2026"

    data class ExecutivePoint(
        val label: String,
        val description: String
    )

    data class ExecutiveSection(
        val numberTitle: String,
        val accentHex: Int,
        val leadParagraph: String? = null,
        val points: List<ExecutivePoint> = emptyList(),
        val closingQuote: String? = null
    )

    val focusBannerTitle: String =
        "(Fokus: Kepatuhan Standar Pusdalops Nasional, SKPDB Perka BNPB 3/2016, UU PDP, SPBE/TTE, & IKD)"

    val focusBannerText: String =
        "SIPAGAR KITA v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE} • Room v31) dirancang selaras dengan pedoman Pusdalops-PB & SKPDB (Perka BNPB 3/2016), BMKG InaTEWS/CAP XML, Perbup Mukomuko No. 16/2024, serta UU PDP No. 27/2022. Sistem mengintegrasikan penuh 6 Klaster Komando TRC (Tab 0–22): mulai dari Mesh Offline TRC, Aset/Alat Berat, Kesehatan Posko, Shelter, Klaster OPD, Rehab, Donasi CSR ber-Kwitansi TTE, Portal Non-PII, EWS IoT/GeoJSON & Routing, hingga Dapur Umum & WASH (Tab 16), Cetak Rapid TTE Ketua TRC, Siklus Waktu SK (Room v25), RFL/DVI (Tab 17), BTT & DSP (Tab 18 • dikecualikan dari Laporan Harian), Huntara/GEDSI/GBV (Tab 19), Ternak & Aset (Tab 20), Destana 20 Indikator, KSB & SPAB (Tab 21), serta Prioritas Evakuasi Warga Rentan Pra-Bencana bermasking UU PDP (Tab 22), yang otomatis tersaji di Laporan Harian Pusdalops dan diamankan aturan Cloud Firestore produksi."

    fun buildExecutiveSections(): List<ExecutiveSection> = listOf(
        ExecutiveSection(
            numberTitle = "1. Pembukaan, Urgensi Lapangan & Tujuan Strategis",
            accentHex = 0xFF1D4ED8.toInt(),
            leadParagraph = "SIPAGAR KITA (Sistem Informasi & Komando Terpadu Kebencanaan) adalah platform digital komando dan layanan publik kebencanaan terpadu BPBD Kabupaten Mukomuko yang dirancang sebagai Aplikasi Rujukan utama informasi kebencanaan, edukasi, pelaporan, dan pengendalian krisis bagi masyarakat, petugas, maupun pemangku kebijakan. Sebagai pionir sistem Dual-Entry yang menyatukan layanan warga dan komando operasi dalam satu platform, SIPAGAR KITA hadir melampaui pendekatan aplikasi kebencanaan konvensional yang hanya berfokus pada satu aspek tertentu sekaligus memangkas waktu respons darurat (Golden Time).",
            points = listOf(
                ExecutivePoint(
                    label = "Bentang Wilayah Luas dengan Risiko Multibahaya Tinggi",
                    description = "Berdasarkan Dokumen KRB Kabupaten Mukomuko 2026–2030, Kabupaten Mukomuko memiliki skor Indeks Risiko Bencana Indonesia (IRBI) 164,32 (Kelas Risiko TINGGI) dengan 205.602 jiwa penduduk terpapar di 15 kecamatan (151 desa/kelurahan) dan potensi kerugian multibahaya mencapai Rp 6,74 Triliun."
                ),
                ExecutivePoint(
                    label = "Realitas Keterbatasan Sarana & Prasarana (Sarpras) BPBD Mukomuko",
                    description = "Di tengah ancaman tersebut, Indeks Kapasitas Daerah (IKD) Kabupaten Mukomuko masih berada di angka 0,29 (Kategori RENDAH). BPBD Mukomuko menghadapi keterbatasan nyata dari sisi Sarpras fisik—mulai dari terbatasnya jumlah sensor peringatan dini (Early Warning System / EWS) di lapangan, keterbatasan armada dan alat komunikasi jarak jauh, hingga keterbatasan jangkauan pantau simultan dari pesisir Samudra Hindia sampai perbukitan TNKS."
                ),
                ExecutivePoint(
                    label = "Solusi Inovatif Tanpa Beban Pengadaan Alat Mahal",
                    description = "SIPAGAR KITA menjawab keterbatasan sarpras tersebut dengan mengubah ponsel Android yang sudah ada di genggaman setiap petugas dan warga menjadi jaringan sensor pelaporan bergeotag GPS, penerima alarm peringatan dini 24 jam, dan pusat komando bergerak (mobile command center)."
                )
            )
        ),
        ExecutiveSection(
            numberTitle = "2. Sisi UI/UX, Edukasi & Layanan Publik",
            accentHex = 0xFF0F766E.toInt(),
            points = listOf(
                ExecutivePoint(
                    label = "Gerbang Akses Ganda (Dual-Entry) & Landing Page 3-Zona",
                    description = "Memisahkan secara tegas Mode Warga/Publik (tanpa login, langsung akses cuaca 15 kecamatan, peta evakuasi, dan lapor bencana) dengan Mode Petugas Jaga Pusdalops (Ruang Kerja Komando)."
                ),
                ExecutivePoint(
                    label = "Sistem Notifikasi Triase 4 Warna & Kunci Skala Huruf Standar",
                    description = "Menggunakan kode warna kebencanaan nasional (Hijau, Kuning, Oranye, Merah) serta penguncian proporsi tampilan standar agar tetap rapi dan mudah dibaca di seluruh ponsel maupun tablet."
                ),
                ExecutivePoint(
                    label = "Filter Lokal & Anti-Spam Kondisional 2 Jam (Kuning/Oranye)",
                    description = "Jarak tayang notifikasi Triase Kuning (Waspada) & Oranye (Siaga) dikalibrasi menjadi minimal 2 jam secara kondisional dengan fokus utama pada Nowcasting BMKG (CAP XML) serta Monitor Anomali Cuaca & Hidrometeorologi agar tidak terasa spam, sementara peringatan darurat Triase Merah (Awas) dan gempa lokal Bengkulu tetap dikirim segera tanpa jeda."
                ),
                ExecutivePoint(
                    label = "Aksesibilitas Darurat 1-Sentuhan, Audio Sirine Darurat Autentik & Mode Offline-First",
                    description = "Tombol Panggilan Darurat 117 & 112, Tombol SOS tahan 3 detik, SOP Evakuasi Mandiri (Rumus 20-20-20) lengkap dengan Tes Alarm Sirene bersuara sirine darurat naik-turun (Wail/Yelp + pengumuman suara Bahasa Indonesia offline + getaran), serta Kompas/Peta 11 Shelter tetap berfungsi penuh 100% offline."
                ),
                ExecutivePoint(
                    label = "Notifikasi Edukasi Kesiapsiagaan Acak, Panel Cloud Pusdalops & Simulasi Kuis 15 Kecamatan",
                    description = "Menghadirkan 36 materi edukasi kesiapsiagaan offline-first berprinsip 'Early Warning harus menghasilkan Early Action' dengan rotasi acak anti-pengulangan, jam tenang malam 20.00–08.00 WIB, kendali frekuensi warga (1/2/3 hari), Panel Tambah/Kelola Pesan Edukasi via Cloud Firestore dari Pusdalops-PB, In-App SOP Kontekstual, serta Simulasi & Kuis Kesiapsiagaan Offline untuk Masyarakat Umum, Pelajar/SPAB, dan Perangkat Desa/Destana."
                )
            )
        ),
        ExecutiveSection(
            numberTitle = "3. Sisi Keamanan, Tata Kelola & Akuntabilitas (Zero-Trust, UU PDP & SPBE)",
            accentHex = 0xFF6D28D9.toInt(),
            points = listOf(
                ExecutivePoint(
                    label = "Kontrol Akses Berbasis Peran (8-Role RBAC & 3 Tier Otoritas)",
                    description = "Hak akses terbagi ketat sesuai jabatan—Manajer Pusdalops/Kalaksa (Tier 1), Supervisor/Petugas Jaga/TRC/Logistik (Tier 2), hingga Relawan & Warga (Tier 3)—didukung Google Sign-In Petugas, penguncian RBAC Cloud Firestore atas status darurat & SKPDB, serta Device Binding untuk relawan."
                ),
                ExecutivePoint(
                    label = "Scan Cepat e-KTP / NIK Terkunci Anti-Kecurangan & Kepatuhan UU PDP No. 27/2022",
                    description = "Kolom NIK & Nama penerima bantuan dikunci (non-manual) dan wajib terisi via Scan Cepat e-KTP (ML Kit Play Services OCR ringan / opsi Dari Foto tanpa izin penyimpanan) tanpa pernah menyimpan foto KTP warga, dilengkapi validasi 15 Kecamatan Mukomuko (170601–170615), Pengaman KTP Luar Daerah (UU 24/2007), jalur siap-API PKS Disdukcapil, serta stempel audit 'Terkunci Scan e-KTP' di Log Audit & Stock Opname."
                ),
                ExecutivePoint(
                    label = "Otorisasi Berlapis (Four-Eyes Principle) Sirene Darurat Autentik",
                    description = "Aktivasi sirene peringatan dini publik wajib melalui persetujuan berlapis dua pejabat berwenang agar bebas dari pemicuan tidak sengaja, memutar audio sirine darurat naik-turun (Wail/Yelp) serta pengumuman suara resmi."
                ),
                ExecutivePoint(
                    label = "Isolasi Sesi & Kriptografi PIN Petugas",
                    description = "Verifikasi PIN petugas menggunakan salted cryptographic hash (SHA-256 / PBKDF2) tersinkron Cloud Firestore. Saat beralih ke Mode Warga, seluruh sesi internal petugas diputus otomatis."
                ),
                ExecutivePoint(
                    label = "Validasi Anti-HOAX & Metode Pembuktian Terbalik",
                    description = "Laporan mencurigakan diverifikasi silang (Cross-Check) ke Kades, Lurah, atau Camat tanpa membuka identitas pelapor, dilengkapi alasan wajib, jejak audit NIP, opsi pemblokiran perangkat/nomor berbasis hash SHA-256, dan transparansi status di riwayat warga."
                ),
                ExecutivePoint(
                    label = "TTE Internal BPBD Berjenjang (QR Code), Validasi Keras Proof of Work & Jejak Audit",
                    description = "Seluruh dokumen pengesahan memakai TTE Internal QR Code berjenjang (Slide ON/OFF kolom TTE kiri & verifikasi publik bermasking NIP). Laporan warga tidak dapat ditutup 'Selesai' sebelum Petugas TRC mengunggah Foto Bukti Penanganan ber-watermark GPS permanen, dan setiap aksi kritis tercatat pada Immutable Audit Trail."
                ),
                ExecutivePoint(
                    label = "Portal Transparansi Publik Non-PII, Perlindungan RFL/GBV/Rentan UU PDP, Pemisahan SPJ & Rules Produksi",
                    description = "Menyajikan ringkasan agregat kinerja tanggap darurat, penyaluran logistik, shelter, dan donasi CSR ber-Kwitansi TTE QR Petugas Login tanpa mengekspos data pribadi (UU PDP No. 27/2022). Pencarian keluarga RFL dan daftar prioritas warga rentan BNBA memakai masking bawaan tanpa ekspos PII publik, kanal GBV/TPKS anonim ber-RBAC ketat (UU 12/2022), verifikasi SPJ BTT/DSP menerapkan pemisahan fungsi (Permendagri 77/2020), dan seluruh koleksi operasional telah diamankan aturan keamanan Cloud Firestore produksi yang aktif (termasuk dapur_umum_logs, wash_posko_daily, destana_assessments, ksb_spab_units, community_drill_logs, & vulnerable_evac_priorities)."
                )
            )
        ),
        ExecutiveSection(
            numberTitle = "4. Keunggulan Operasional & Integrasi Data Multi-Sumber",
            accentHex = 0xFFB45309.toInt(),
            points = listOf(
                ExecutivePoint(
                    label = "Integrasi Telemetri Real-Time Multi-Sensor",
                    description = "Menggabungkan BMKG InaTEWS (Gempa & Tsunami WRS) & CAP XML Bengkulu, Tinggi Muka Air (TMA) sungai nyata, Cuaca & Gelombang Maritim Samudra Hindia, Pasang Surut/Rob, Satelit NASA FIRMS (Hotspot Karhutla), serta arsitektur siap-API AI GEOMIMO BRIN."
                ),
                ExecutivePoint(
                    label = "Skema Khusus SKPDB (Perka BNPB No. 3/2016), SK Bupati Garuda Pancasila & Upload SK Setda",
                    description = "Mendukung aktivasi Tanggap Darurat berdasar hasil Kaji Cepat TRC dengan Panel 2B Posko Utama & Staf Komando SKPDB (Wadan, Safety Officer, PIO/Humas, Liaison Officer), pencatatan IC yang penunjukannya mutlak kewenangan Kepala Daerah berdasarkan hasil kaji cepat TRC, melalui Kalaksa BPBD (Bupati, Dandim, Kapolres, atau Kalaksa), penerbitan PDF Keputusan Bupati Aktivasi SKPDB (300.2.6/BUPATI-MMK) ber-Kop Lambang Negara Garuda Pancasila tanpa gelar/NIP Bupati sesuai Perbup Mukomuko No. 16/2024, fitur Upload SK Resmi Setda (PDF/Foto maks. 2 MB) tersinkron Cloud, serta siaran MANDAT IC real-time."
                ),
                ExecutivePoint(
                    label = "Manajemen Posko, Logistik FEFO, Auto-Sinkron ASN/Relawan & Kaji Cepat (DALA)",
                    description = "Memantau stok gudang real-time dengan peringatan stok kritis (<10 unit) & kedaluwarsa (FEFO), penyaluran bantuan terverifikasi Scan Cepat e-KTP/NIK Terkunci, auto-sinkron ASN/Relawan pada SPT & Surat Jalan, serta perhitungan kerusakan/kerugian pascabencana (DALA/Jitupasna)."
                ),
                ExecutivePoint(
                    label = "Pelaporan Resmi 1-Klik, Bagikan WA (JPG) & Arsip Bulanan Siap Audit",
                    description = "Ekspor instan Laporan Harian, Rekap Bencana, DALA, dan SPT ke format PDF resmi maupun Excel/CSV, bagikan ringkasan laporan format gambar JPG resolusi tinggi ke grup WhatsApp, serta pemisahan otomatis Folder Arsip Bulanan lengkap dengan Halaman Sampul (Cover) Audit."
                ),
                ExecutivePoint(
                    label = "Mode Latihan Sandbox & Akun Demo Bersama BPBD (Terisolasi)",
                    description = "Menyediakan Mode Latihan petugas serta Akun Demo Bersama bagi BPBD/pegiat kebencanaan se-Indonesia untuk menjajal alur Lapor–Tanggap dan Ruang Kerja secara aman tanpa menyentuh data operasional produksi Mukomuko."
                ),
                ExecutivePoint(
                    label = "Integrasi Lintas Modul Komando TRC (6 Klaster Induk, Tab 0–22) & Koneksi Otomatis Laporan Harian",
                    description = "Menyatukan Mesh Offline TRC (Nearby Connections + Fix 8032) & Mesh Chat TRC MVP (tab Chat channel GENERAL, multi-hop maks 5 hop, balas/salin, badge unread, audit log, & retensi 30 hari • Room v43), Aset & Alat Berat ber-QR/GPS, Surveilans Kesehatan Posko (WASPADA_KLB & rujukan IGD), Shelter, Klaster OPD, Rehab Rumah, Donasi CSR ber-Kwitansi TTE, Portal Non-PII, EWS IoT, GeoJSON KRB, & Routing Evakuasi Dinamis bersama modul darurat v2.1.1–v2.1.2: Dapur Umum & WASH Sphere (Tab 16 • guard Demo/Sandbox & input porsi cepat), Cetak PDF/TTE QR Form Kaji Cepat Ketua TRC, Siklus Waktu Status SK (Room v25), RFL/PHK & DVI (Tab 17), Realisasi Anggaran BTT & DSP (Tab 18), Huntara & GEDSI/Disabilitas/GBV/CFS (Tab 19), Evakuasi Ternak & Aset (Tab 20), Destana 20 Indikator, KSB & SPAB (Tab 21), serta Daftar Prioritas Evakuasi Warga Rentan Pra-Bencana bermasking UU PDP (Tab 22 • Room v31). Seluruh aktivitas operasional aktif (RFL/GBV/Rentan hanya agregat anonim; BTT & DSP dikecualikan) otomatis dikonsolidasikan oleh CrossModuleOpsAggregator ke Laporan Harian Pusdalops & PDF Pimpinan."
                )
            )
        ),
        ExecutiveSection(
            numberTitle = "5. Urgensi Pengesahan, Pengoperasian & Komitmen Pimpinan (Bupati Mukomuko)",
            accentHex = 0xFF15803D.toInt(),
            leadParagraph = "Pentingnya penetapan pengoperasian dan penggunaan SIPAGAR KITA kepada masyarakat dan petugas oleh Bupati Mukomuko didasarkan pada landasan strategis berikut:",
            points = listOf(
                ExecutivePoint(
                    label = "Digunakan Lintas Pimpinan & ASN BPBD",
                    description = "Aplikasi dioperasikan secara terpadu oleh jajaran pimpinan daerah, Pusdalops-PB, dan seluruh ASN BPBD Kabupaten Mukomuko dalam komando satu pintu."
                ),
                ExecutivePoint(
                    label = "Menyangkut Keselamatan Seluruh Masyarakat",
                    description = "Menghubungkan langsung 205.602 jiwa penduduk di 15 kecamatan Kabupaten Mukomuko ke pusat darurat penyelamatan seketika."
                ),
                ExecutivePoint(
                    label = "Operasional & Penganggaran Maintenance Berkelanjutan",
                    description = "Menjadi bagian integral dari perencanaan operasional kedaruratan dan penganggaran pemeliharaan (maintenance) sistem ke depan."
                ),
                ExecutivePoint(
                    label = "Bahan Edukasi & Informasi Lintas Sektor",
                    description = "Sarana literasi kebencanaan dan informasi resmi bagi masyarakat, pelajar (SPAB), komunitas, dunia usaha, serta pegiat kebencanaan."
                ),
                ExecutivePoint(
                    label = "Penguatan Tata Kelola & Kesiapsiagaan Daerah",
                    description = "Hal lain yang dirasa perlu guna mendukung peningkatan Indeks Kapasitas Daerah (IKD) dan akuntabilitas audit instansi."
                ),
                ExecutivePoint(
                    label = "Sosialisasi kepada Kades, Lurah, Camat, Masyarakat & Perangkat Daerah",
                    description = "Agar SIPAGAR KITA disosialisasikan secara menyeluruh kepada Kepala Desa (Kades), Lurah, Camat, masyarakat luas, dan perangkat daerah lainnya di Kabupaten Mukomuko sebagai sarana resmi penyampaian informasi kebencanaan, edukasi kesiapsiagaan, pelaporan cepat kejadian di lapangan, serta koordinasi tindak lanjut sesuai tugas dan fungsi masing-masing."
                ),
                ExecutivePoint(
                    label = "Pemisahan Peran Dev vs Dinas (ARSITEK SISTEM)",
                    description = "Naskah presentasi ini merupakan inisiatif pribadi Pengembang Mandiri (ARSITEK SISTEM) tanpa membebani APBD dan terpisah tegas dari tata naskah dinas internal BPBD Kabupaten Mukomuko; seluruh kewenangan penetapan regulasi, SK operasional, serta komando ASN tetap berada penuh di tangan Pimpinan Daerah dan BPBD."
                )
            ),
            closingQuote = "\"SIPAGAR KITA v${BuildConfig.VERSION_NAME} diyakini dan dihadirkan sebagai pionir Aplikasi Rujukan resmi kebencanaan Kabupaten Mukomuko bersifat Dual-Entry yang menyatukan informasi kebencanaan, pelaporan masyarakat, operasional petugas, serta kendali pemangku kebijakan dalam satu platform—melampaui capaian aplikasi kebencanaan yang hanya berfokus pada satu aspek penilaian dan capaian tertentu. Melalui naskah paparan ini, kami menyerahkan hasil ikhtiar inovasi teknologi tersebut kepada Pimpinan Pemerintah Daerah dan Kepala Pelaksana BPBD Kabupaten Mukomuko. Keputusan penetapan regulasi, SOP operasional kedinasan, serta pemanfaatan penuhnya sepenuhnya menjadi kewenangan Pimpinan dan Dinas terkait.\""
        )
    )

    fun generateExecutiveSummaryPdfBytes(
        context: Context,
        officerName: String = com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME,
        officerNip: String = "DEV-ARSITEK-SISTEM"
    ): ByteArray {
        val sections = buildExecutiveSections()
        val displayOfficerName = officerName.ifBlank { com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME }
        val displayOfficerNip = officerNip.ifBlank { "DEV-ARSITEK-SISTEM" }
        val timestampStr = SimpleDateFormat("dd MMMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).format(Date())
        val isSandbox = SandboxTrainingManager.isSandboxModeActive()

        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        if (!isRobolectric) {
            val pdfDocument = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val marginH = 42f
            val marginTop = 36f
            val marginBottom = 46f
            val contentWidth = pageWidth - (marginH * 2f)

            val docTitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 13.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            )
            val appSubTitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 11.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            )
            val metaPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 8.6f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
            )
            val metaBoldPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 8.6f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            )
            val focusTitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 8.8f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
                }
            )
            val focusBodyPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 8.7f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
                }
            )
            val sectionHeaderPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 9.4f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            )
            val bodyPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 8.8f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
            )
            val boldPointLabelPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 8.9f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            )
            val quotePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 9.0f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
                }
            )
            val footerPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 7.6f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
            )

            var pageNumber = 1
            var currentPage = pdfDocument.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            )
            var canvas = currentPage.canvas
            if (isSandbox) {
                ReportExporter.drawSandboxTrainingWatermark(canvas, pageWidth, pageHeight, marginH)
            }
            var cursorY = if (isSandbox) 44f else marginTop + 6f

            fun drawPageFooter(pageNo: Int) {
                val bpbdLogo = ReportExporter.getCleanTransparentLogo(context, isMukomukoShield = false)
                val logoW = ReportExporter.drawFooterBpbdLogoOnly(
                    canvas = canvas,
                    pageHeight = pageHeight,
                    margin = marginH,
                    logoBitmap = bpbdLogo
                )
                val textStartX = if (logoW > 0f) marginH + logoW + 8f else marginH
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(203, 213, 225)
                    strokeWidth = 0.5f
                }
                val footerY = pageHeight - 24f
                canvas.drawLine(textStartX, footerY - 10f, pageWidth - marginH, footerY - 10f, linePaint)
                val rightLabel = "Halaman $pageNo"
                val rightPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                    Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }
                )
                val rightWidth = rightPaint.measureText(PdfTextAutoShrinkHelper.normalizePdfWordSpacing(rightLabel))
                val leftMaxW = (pageWidth - marginH - textStartX - rightWidth - 14f).coerceAtLeast(120f)
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = "Naskah Ringkas Presentasi Pimpinan ($DOCUMENT_NUMBER) • Pribadi Developer (${com.example.model.TteDocumentCategory.DEVELOPER_ROLE_TITLE})",
                    x = textStartX,
                    y = footerY,
                    maxWidth = leftMaxW,
                    basePaint = footerPaint,
                    initialFontSize = 7.6f,
                    minFontSize = 5.6f
                )
                PdfTextAutoShrinkHelper.drawPdfText(canvas, rightLabel, pageWidth - marginH, footerY, rightPaint)
            }

            fun ensureSpace(requiredHeight: Float) {
                if (cursorY + requiredHeight > pageHeight - marginBottom) {
                    drawPageFooter(pageNumber)
                    pdfDocument.finishPage(currentPage)
                    pageNumber += 1
                    currentPage = pdfDocument.startPage(
                        PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    )
                    canvas = currentPage.canvas
                    if (isSandbox) {
                        ReportExporter.drawSandboxTrainingWatermark(canvas, pageWidth, pageHeight, marginH)
                    }
                    cursorY = if (isSandbox) 44f else marginTop + 8f
                }
            }

            // HEADER POLOS BERSIH (TANPA KOP SURAT — MENGIKUTI FORMAT NASKAH RINGKAS PIMPINAN)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = DOCUMENT_TITLE,
                x = marginH,
                y = cursorY + 12f,
                maxWidth = contentWidth,
                basePaint = docTitlePaint,
                initialFontSize = 13.5f,
                minFontSize = 9.5f
            )
            cursorY += 17f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = DOCUMENT_APP_TITLE,
                x = marginH,
                y = cursorY + 11f,
                maxWidth = contentWidth,
                basePaint = appSubTitlePaint,
                initialFontSize = 11.5f,
                minFontSize = 8.5f
            )
            cursorY += 18f

            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = DOCUMENT_UNIT,
                x = marginH,
                y = cursorY + 8f,
                maxWidth = contentWidth,
                basePaint = metaBoldPaint,
                initialFontSize = 8.8f,
                minFontSize = 6.6f
            )
            cursorY += 13f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "Versi Rilis: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE} • Android Native • Real-Time Cloud & Offline-Ready)",
                x = marginH,
                y = cursorY + 8f,
                maxWidth = contentWidth,
                basePaint = metaPaint,
                initialFontSize = 8.5f,
                minFontSize = 6.4f
            )
            cursorY += 12f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "Ref. Developer : $DOCUMENT_NUMBER • Pemrakarsa : ${com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME} (${com.example.model.TteDocumentCategory.DEVELOPER_ROLE_TITLE}) • $timestampStr",
                x = marginH,
                y = cursorY + 8f,
                maxWidth = contentWidth,
                basePaint = footerPaint,
                initialFontSize = 7.8f,
                minFontSize = 6.0f
            )
            cursorY += 14f

            canvas.drawLine(
                marginH,
                cursorY,
                pageWidth - marginH,
                cursorY,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(30, 64, 175)
                    strokeWidth = 1.4f
                }
            )
            cursorY += 10f

            // KOTAK FOKUS EKSEKUTIF
            val focusInnerW = (contentWidth - 20f).toInt()
            val focusTitleLayout = buildStaticLayout(focusBannerTitle, focusTitlePaint, focusInnerW)
            val focusBodyLayout = buildStaticLayout(focusBannerText, focusBodyPaint, focusInnerW)
            val focusBoxH = 10f + focusTitleLayout.height + 4f + focusBodyLayout.height + 10f
            val focusRect = RectF(marginH, cursorY, pageWidth - marginH, cursorY + focusBoxH)
            canvas.drawRoundRect(
                focusRect,
                6f,
                6f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(239, 246, 255) }
            )
            canvas.drawRoundRect(
                focusRect,
                6f,
                6f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(147, 197, 253)
                    style = Paint.Style.STROKE
                    strokeWidth = 0.9f
                }
            )
            canvas.save()
            canvas.translate(marginH + 10f, cursorY + 8f)
            focusTitleLayout.draw(canvas)
            canvas.restore()
            canvas.save()
            canvas.translate(marginH + 10f, cursorY + 8f + focusTitleLayout.height + 4f)
            focusBodyLayout.draw(canvas)
            canvas.restore()
            cursorY += focusBoxH + 12f

            // BAGIAN 1 - 5
            sections.forEach { sec ->
                ensureSpace(34f)
                val headerRect = RectF(marginH, cursorY, pageWidth - marginH, cursorY + 21f)
                canvas.drawRoundRect(
                    headerRect,
                    5f,
                    5f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(241, 245, 249) }
                )
                canvas.drawRoundRect(
                    headerRect,
                    5f,
                    5f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(148, 163, 184)
                        style = Paint.Style.STROKE
                        strokeWidth = 0.9f
                    }
                )
                canvas.drawRoundRect(
                    RectF(marginH, cursorY, marginH + 4.5f, cursorY + 21f),
                    3f,
                    3f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = sec.accentHex }
                )
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = sec.numberTitle,
                    x = marginH + 12f,
                    y = cursorY + 14f,
                    maxWidth = contentWidth - 22f,
                    basePaint = sectionHeaderPaint,
                    initialFontSize = 9.4f,
                    minFontSize = 7.0f
                )
                cursorY += 27f

                sec.leadParagraph?.let { lead ->
                    val leadLayout = buildStaticLayout(lead, bodyPaint, contentWidth.toInt())
                    ensureSpace(leadLayout.height + 8f)
                    canvas.save()
                    canvas.translate(marginH, cursorY)
                    leadLayout.draw(canvas)
                    canvas.restore()
                    cursorY += leadLayout.height + 8f
                }

                sec.points.forEach { pt ->
                    val labelLayout = buildStaticLayout("• ${pt.label}:", boldPointLabelPaint, (contentWidth - 8f).toInt())
                    val descLayout = buildStaticLayout(pt.description, bodyPaint, (contentWidth - 16f).toInt())
                    val needed = labelLayout.height + 2f + descLayout.height + 6f
                    ensureSpace(needed)

                    canvas.save()
                    canvas.translate(marginH + 4f, cursorY)
                    labelLayout.draw(canvas)
                    canvas.restore()
                    cursorY += labelLayout.height + 2f

                    canvas.save()
                    canvas.translate(marginH + 14f, cursorY)
                    descLayout.draw(canvas)
                    canvas.restore()
                    cursorY += descLayout.height + 6f
                }

                sec.closingQuote?.let { quote ->
                    val quoteLayout = buildStaticLayout(quote, quotePaint, (contentWidth - 22f).toInt())
                    val quoteBoxH = 12f + quoteLayout.height + 12f
                    ensureSpace(quoteBoxH + 8f)
                    val quoteRect = RectF(marginH, cursorY, pageWidth - marginH, cursorY + quoteBoxH)
                    canvas.drawRoundRect(
                        quoteRect,
                        6f,
                        6f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(240, 253, 244) }
                    )
                    canvas.drawRoundRect(
                        quoteRect,
                        6f,
                        6f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(34, 197, 94)
                            style = Paint.Style.STROKE
                            strokeWidth = 1.0f
                        }
                    )
                    canvas.save()
                    canvas.translate(marginH + 11f, cursorY + 11f)
                    quoteLayout.draw(canvas)
                    canvas.restore()
                    cursorY += quoteBoxH + 8f
                }

                cursorY += 4f
            }

            // Blok TTE Mandiri ARSITEK SISTEM (Non-Dinas)
            val approvedPresTte = try {
                val repo = com.example.data.repository.TteApprovalRepository.getInstance(context)
                val canonicalKey = com.example.model.TteDocumentCategory.buildStableKey(
                    com.example.model.TteDocumentCategory.NASKAH_PRESENTASI_DEV,
                    "NASKAH_PRESENTASI_PIMPINAN_SIPAGAR"
                )
                repo.allRequests.value.firstOrNull { rec ->
                    rec.isApproved &&
                        rec.docId.isNotBlank() &&
                        (rec.mailId.equals(canonicalKey, ignoreCase = true) ||
                            rec.mailType.equals(com.example.model.TteDocumentCategory.NASKAH_PRESENTASI_DEV, ignoreCase = true))
                }
            } catch (_: Exception) {
                null
            }
            val presSigBoxH = 108f
            ensureSpace(presSigBoxH + 18f)
            cursorY += 6f

            val presBoxLeft = RectF(marginH, cursorY, marginH + (contentWidth * 0.48f), cursorY + presSigBoxH)
            val presBoxRight = RectF(marginH + (contentWidth * 0.52f), cursorY, pageWidth - marginH, cursorY + presSigBoxH)
            val presBoxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(148, 163, 184)
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
            }
            canvas.drawRoundRect(presBoxLeft, 4f, 4f, presBoxBorder)
            canvas.drawRoundRect(presBoxRight, 4f, 4f, presBoxBorder)

            val presLeftMaxW = (presBoxLeft.width() - 16f).coerceAtLeast(80f)
            val presRightMaxW = (presBoxRight.width() - 16f).coerceAtLeast(80f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Status & Peruntukan Naskah:", presBoxLeft.left + 8f, presBoxLeft.top + 14f, presLeftMaxW, boldPointLabelPaint, 8.6f, 6.2f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Dokumen Pribadi Developer (Non-Dinas)", presBoxLeft.left + 8f, presBoxLeft.top + 28f, presLeftMaxW, bodyPaint, 8.2f, 6.0f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Ditujukan Kepada: Pimpinan Daerah & BPBD", presBoxLeft.left + 8f, presBoxLeft.top + 41f, presLeftMaxW, bodyPaint, 8.2f, 6.0f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Naskah Dinas & SK resmi memakai TTE BPBD.", presBoxLeft.left + 8f, presBoxLeft.bottom - 10f, presLeftMaxW, bodyPaint, 7.6f, 5.8f)

            val presRightCenterX = presBoxRight.centerX()
            val presCenteredBold = Paint(boldPointLabelPaint).apply { textAlign = Paint.Align.CENTER }
            val presCenteredBody = Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER }
            val presSigState = ReportExporter.resolveDeveloperDocumentSignatureBoxState(
                approvedTte = approvedPresTte
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas,
                presSigState.headerText,
                presRightCenterX,
                presBoxRight.top + 13f,
                presRightMaxW,
                presCenteredBold,
                8.2f,
                6.0f
            )
            val presSlotTop = presBoxRight.top + 18f
            val presSlotBottom = presBoxRight.top + 81f
            val presSignAnchor = TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                slotTag = TteSignaturePlacementStandard.SLOT_RIGHT_PANEL,
                pageIndex = (pageNumber - 1).coerceAtLeast(0),
                centerXPt = presRightCenterX,
                topPt = presSlotTop,
                bottomPt = presSlotBottom,
                maxWidthPt = presRightMaxW,
                preferredQrSizePt = 52f
            )
            presSigState.approvedTte?.let { tte ->
                TteSignaturePlacementStandard.drawQrCenteredInBounds(
                    canvas = canvas,
                    centerXPt = presRightCenterX,
                    topPt = presSlotTop,
                    bottomPt = presSlotBottom,
                    maxWidthPt = presRightMaxW,
                    verifyUrl = tte.effectiveVerifyUrl,
                    preferredQrSizePt = 52f
                )
            }
            val presUnderlineBold = Paint(presCenteredBold).apply { isUnderlineText = presSigState.showOfficerIdentity }
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = presSigState.primaryText,
                x = presRightCenterX,
                y = presBoxRight.top + 92f,
                maxWidth = presRightMaxW,
                basePaint = presUnderlineBold,
                initialFontSize = 8.4f,
                minFontSize = 6.2f
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = presSigState.secondaryText,
                x = presRightCenterX,
                y = presBoxRight.top + 102f,
                maxWidth = presRightMaxW,
                basePaint = presCenteredBody,
                initialFontSize = 7.4f,
                minFontSize = 5.8f
            )

            drawPageFooter(pageNumber)
            pdfDocument.finishPage(currentPage)

            val out = ByteArrayOutputStream()
            pdfDocument.writeTo(out)
            pdfDocument.close()
            return TteSignaturePlacementStandard.appendAnchorsToPdfBytes(out.toByteArray(), listOf(presSignAnchor))
        }

        // Minimal PDF fallback untuk pengujian JVM Robolectric
        val lines = buildString {
            appendLine("BT")
            appendLine("/F1 11 Tf 40 800 Td ($DOCUMENT_TITLE - $DOCUMENT_APP_TITLE v${BuildConfig.VERSION_NAME}) Tj")
            sections.forEach { sec ->
                appendLine("0 -14 Td (${sec.numberTitle}) Tj")
            }
            appendLine("ET")
        }.trimIndent()
        return buildString {
            appendLine("%PDF-1.4")
            appendLine("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj")
            appendLine("2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj")
            appendLine("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R >> endobj")
            appendLine("4 0 obj << /Length ${lines.length} >>")
            appendLine("stream")
            appendLine(lines)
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
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int
    ): StaticLayout {
        val safeWidth = width.coerceAtLeast(120)
        val pdfText = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(text)
        val configuredPaint = PdfTextAutoShrinkHelper.configurePdfPaint(TextPaint(paint), letterSpacingEm = 0.03f)
        return StaticLayout.Builder
            .obtain(pdfText, 0, pdfText.length, configuredPaint, safeWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(1.8f, 1.08f)
            .setIncludePad(false)
            .build()
    }

    fun exportExecutiveSummaryToPdf(
        context: Context,
        officerName: String = com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME,
        officerNip: String = "DEV-ARSITEK-SISTEM",
        preferDirectView: Boolean = true
    ): File? {
        return try {
            val pdfBytes = generateExecutiveSummaryPdfBytes(
                context = context,
                officerName = officerName,
                officerNip = officerNip
            )
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val fileName = "Naskah_Ringkas_Presentasi_Pimpinan_SIPAGAR_KITA_v${BuildConfig.VERSION_NAME}_$stamp.pdf"

            val exportDir = File(context.cacheDir, "exported_reports").apply {
                if (!exists()) mkdirs()
            }
            val cacheFile = File(exportDir, fileName)
            FileOutputStream(cacheFile).use { it.write(pdfBytes) }

            var savedDownloadUri: Uri? = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                        put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SIPAGAR_KITA")
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        resolver.openOutputStream(uri)?.use { out ->
                            out.write(pdfBytes)
                        }
                        savedDownloadUri = uri
                    }
                }
            }

            Toast.makeText(
                context,
                "PDF Naskah Ringkas Presentasi Pimpinan tersimpan di Downloads/SIPAGAR_KITA/$fileName",
                Toast.LENGTH_LONG
            ).show()

            val shareUri = savedDownloadUri ?: runCatching {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    cacheFile
                )
            }.getOrNull()

            if (shareUri != null) {
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(shareUri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    putExtra(Intent.EXTRA_SUBJECT, "$DOCUMENT_TITLE - $DOCUMENT_APP_TITLE v${BuildConfig.VERSION_NAME}")
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "$DOCUMENT_TITLE — $DOCUMENT_APP_TITLE v${BuildConfig.VERSION_NAME} (Disusun oleh ARSITEK SISTEM untuk Pimpinan Daerah / BPBD)"
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching {
                    if (preferDirectView && viewIntent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(viewIntent)
                    } else {
                        val chooser = Intent.createChooser(shareIntent, "Buka / Bagikan PDF Naskah Ringkas Presentasi").apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(chooser)
                    }
                }
            }
            cacheFile
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Gagal membuat PDF Naskah Ringkas: ${e.localizedMessage}",
                Toast.LENGTH_LONG
            ).show()
            null
        }
    }

    @Composable
    fun ExecutiveSummaryPreviewDialog(
        officerName: String,
        officerNip: String,
        onDismiss: () -> Unit
    ) {
        val context = LocalContext.current
        val sections = remember { buildExecutiveSections() }

        com.example.ui.components.BalancedModalDialog(
            onDismissRequest = onDismiss,
            horizontalMargin = 10.dp,
            extraVerticalMargin = 8.dp,
            maxWidth = 640.dp
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("dialog_admin_executive_summary_pdf_preview"),
                shape = RoundedCornerShape(18.dp),
                color = ComposeColor(0xFF0F172A),
                border = BorderStroke(1.5.dp, ComposeColor(0xFFA78BFA))
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header Dialog
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ComposeColor(0xFF1E293B))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ComposeColor(0xFF5B21B6).copy(alpha = 0.28f),
                                border = BorderStroke(1.dp, ComposeColor(0xFFA78BFA)),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        tint = ComposeColor(0xFFC4B5FD),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "NASKAH RINGKAS PRESENTASI PIMPINAN",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ComposeColor.White
                                )
                                Text(
                                    text = "$DOCUMENT_NUMBER • Dokumen Pribadi Developer (ARSITEK SISTEM)",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ComposeColor(0xFFC4B5FD)
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("btn_close_admin_executive_summary_dialog")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup Naskah Ringkas Presentasi Pimpinan",
                                tint = ComposeColor(0xFFCBD5E1)
                            )
                        }
                    }

                    HorizontalDivider(color = ComposeColor(0xFF334155))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ComposeColor(0xFF1E1B4B),
                            border = BorderStroke(1.dp, ComposeColor(0xFF8B5CF6).copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = ComposeColor(0xFFC4B5FD),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = DOCUMENT_UNIT,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ComposeColor(0xFFEDE9FE)
                                    )
                                }
                                Text(
                                    text = focusBannerTitle,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontStyle = FontStyle.Italic,
                                    color = ComposeColor(0xFFC4B5FD)
                                )
                                Text(
                                    text = focusBannerText,
                                    fontSize = 10.2.sp,
                                    lineHeight = 14.8.sp,
                                    color = ComposeColor(0xFFE2E8F0)
                                )
                            }
                        }

                        sections.forEach { sec ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ComposeColor(0xFF1E293B),
                                border = BorderStroke(1.dp, ComposeColor(0xFF334155)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ComposeColor(sec.accentHex),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = sec.numberTitle,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ComposeColor.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                        )
                                    }

                                    sec.leadParagraph?.let { lead ->
                                        Text(
                                            text = lead,
                                            fontSize = 10.5.sp,
                                            lineHeight = 15.2.sp,
                                            color = ComposeColor(0xFFE2E8F0)
                                        )
                                    }

                                    sec.points.forEach { pt ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = ComposeColor(0xFF0F172A),
                                            border = BorderStroke(1.dp, ComposeColor(0xFF334155).copy(alpha = 0.7f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(9.dp),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = "• ${pt.label}",
                                                    fontSize = 10.8.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = ComposeColor(0xFFC4B5FD)
                                                )
                                                Text(
                                                    text = pt.description,
                                                    fontSize = 10.2.sp,
                                                    lineHeight = 14.8.sp,
                                                    color = ComposeColor(0xFFCBD5E1)
                                                )
                                            }
                                        }
                                    }

                                    sec.closingQuote?.let { quote ->
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = ComposeColor(0xFF052E16),
                                            border = BorderStroke(1.dp, ComposeColor(0xFF22C55E)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = quote,
                                                fontSize = 10.5.sp,
                                                fontStyle = FontStyle.Italic,
                                                lineHeight = 15.2.sp,
                                                color = ComposeColor(0xFFDCFCE7),
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = ComposeColor(0xFF334155))

                    val presScope = androidx.compose.runtime.rememberCoroutineScope()
                    val presCanRequestTte = androidx.compose.runtime.remember(context) {
                        val authMgr = com.example.data.local.OfficerAuthManager(context)
                        val rawRole = authMgr.getRawStoredRoleFromPrefs().ifBlank { authMgr.getOfficerRole() }
                        authMgr.isOfficerLoggedIn() &&
                            com.example.security.UserRole.canRequestTteForDocument(
                                role = rawRole,
                                category = com.example.model.TteDocumentCategory.NASKAH_PRESENTASI_DEV,
                                isAdminSessionActive = authMgr.isAdministratorSessionActive(),
                                isMasterAdminLoggedIn = authMgr.isAdminLoggedIn()
                            )
                    }
                    val presDialogTteSpec = com.example.model.TteDocumentDraftSpec(
                        documentKey = com.example.model.TteDocumentCategory.buildStableKey(
                            com.example.model.TteDocumentCategory.NASKAH_PRESENTASI_DEV,
                            "NASKAH_PRESENTASI_PIMPINAN_SIPAGAR"
                        ),
                        category = com.example.model.TteDocumentCategory.NASKAH_PRESENTASI_DEV,
                        nomorSurat = DOCUMENT_NUMBER,
                        docTitle = "Naskah Ringkas Presentasi Pimpinan (Dev)",
                        perihal = "Naskah Paparan Eksekutif Pengembang Mandiri (Arsitek Sistem) kepada Pimpinan Daerah & BPBD",
                        pengirimTujuan = "Dari: ARSITEK SISTEM (Pengembang Mandiri) • Kepada: Pimpinan Daerah & BPBD",
                        isDeveloperPersonalDocument = true,
                        generateDraftPdfFile = {
                            val bytes = generateExecutiveSummaryPdfBytes(
                                context = context,
                                officerName = officerName.ifBlank { com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME },
                                officerNip = officerNip.ifBlank { "DEV-ARSITEK-SISTEM" }
                            )
                            com.example.model.TteDocumentCategory.writeDraftPdfBytesToTempFile(
                                context = context,
                                safeFileName = "Draft_Naskah_Presentasi_Pimpinan_SIPAGAR_KITA.pdf",
                                pdfBytes = bytes
                            )
                        }
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ComposeColor(0xFF1E293B))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        com.example.ui.components.UniversalTteActionBar(
                            spec = presDialogTteSpec,
                            darkSurface = true,
                            compact = true
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ComposeColor(0xFF1E293B))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                exportExecutiveSummaryToPdf(
                                    context = context,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    preferDirectView = true
                                )
                                if (presCanRequestTte) {
                                    presScope.launch {
                                        com.example.ui.components.autoSubmitTteSpecIfNeeded(context, presDialogTteSpec)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ComposeColor(0xFF6D28D9)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("btn_export_download_executive_summary_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "Unduh PDF Naskah Ringkas Presentasi Pimpinan",
                                tint = ComposeColor.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (presCanRequestTte) "Unduh PDF + Ajukan TTE" else "Unduh PDF",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ComposeColor.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                exportExecutiveSummaryToPdf(
                                    context = context,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    preferDirectView = false
                                )
                                if (presCanRequestTte) {
                                    presScope.launch {
                                        com.example.ui.components.autoSubmitTteSpecIfNeeded(context, presDialogTteSpec)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ComposeColor(0xFFA78BFA)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("btn_share_executive_summary_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Bagikan PDF Naskah Ringkas Presentasi Pimpinan",
                                tint = ComposeColor(0xFFC4B5FD),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (presCanRequestTte) "Bagikan + TTE" else "Bagikan PDF",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ComposeColor(0xFFEDE9FE)
                            )
                        }
                    }
                }
            }
        }
    }
}
