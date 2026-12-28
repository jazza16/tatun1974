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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.data.repository.DocumentSettingsRepository
import com.example.training.SandboxTrainingManager
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generator & Pratinjau PDF Dokumen Standar Operasional Prosedur (SOP) Lengkap (Bab 1 - Bab 5)
 * berformat polos tanpa kop resmi:
 * "DOKUMEN STANDAR OPERASIONAL PROSEDUR (SOP) APLIKASI SIPAGAR KITA"
 * Pusdalops-PB BPBD Kabupaten Mukomuko.
 *
 * Hanya ditampilkan dan dapat diakses di dalam Sesi Login Administrator.
 */
object SopOperasionalSipagarPdfExporter {

    const val DOCUMENT_TITLE =
        "DOKUMEN STANDAR OPERASIONAL PROSEDUR (SOP) APLIKASI SIPAGAR KITA"
    const val DOCUMENT_SUBTITLE =
        "Dokumen Referensi Teknis Pribadi Developer (ARSITEK SISTEM) — Ditujukan kepada Pemerintah / BPBD"
    const val DOCUMENT_NUMBER = "DEV-ARST/SOP-003/SIPAGAR/XII/2026"

    data class SopSubSection(
        val code: String,
        val title: String,
        val summary: String,
        val details: List<String>
    )

    data class SopChapter(
        val chapterNumber: String,
        val chapterTitle: String,
        val accentHex: Int,
        val sections: List<SopSubSection>
    )

    fun buildOfficialSopChapters(): List<SopChapter> = listOf(
        // =========================================================================================
        // BAB 1: PENDAHULUAN
        // =========================================================================================
        SopChapter(
            chapterNumber = "BAB 1",
            chapterTitle = "PENDAHULUAN, DASAR HUKUM & ARSITEKTUR SISTEM",
            accentHex = 0xFF0D47A1.toInt(),
            sections = listOf(
                SopSubSection(
                    code = "1.1",
                    title = "Latar Belakang, Urgensi Lapangan & Filosofi Pengelolaan",
                    summary = "Bentang Wilayah Luas dengan Risiko Multibahaya Tinggi: Berdasarkan Dokumen KRB Kabupaten Mukomuko 2026–2030, Kabupaten Mukomuko memiliki skor Indeks Risiko Bencana Indonesia (IRBI) 164,32 (Kelas Risiko TINGGI) dengan 205.602 jiwa penduduk terpapar di 15 kecamatan (151 desa/kelurahan) dan potensi kerugian multibahaya mencapai Rp 6,74 Triliun.",
                    details = listOf(
                        "• Realitas Keterbatasan Sarana & Prasarana (Sarpras) BPBD Mukomuko: Di tengah ancaman tersebut, Indeks Kapasitas Daerah (IKD) Kabupaten Mukomuko masih berada di angka 0,29 (Kategori RENDAH). BPBD Mukomuko menghadapi keterbatasan nyata dari sisi Sarpras fisik—mulai dari terbatasnya jumlah sensor peringatan dini (Early Warning System / EWS) di lapangan, keterbatasan armada dan alat komunikasi jarak jauh, hingga keterbatasan jangkauan pantau simultan dari pesisir Samudra Hindia sampai perbukitan TNKS.",
                        "• Solusi Inovatif Tanpa Beban Pengadaan Alat Mahal: SIPAGAR KITA menjawab keterbatasan sarpras tersebut dengan mengubah ponsel Android yang sudah ada di genggaman setiap petugas dan warga menjadi jaringan sensor pelaporan bergeotag GPS, penerima alarm peringatan dini 24 jam, dan pusat komando bergerak (mobile command center).",
                        "• Prinsip Operasional: Mengedepankan prinsip 'Satu Data, Satu Langkah, Siaga Mukomuko', memastikan setiap laporan warga ditindaklanjuti dengan cepat, akurat, dan dapat dipertanggungjawabkan secara hukum maupun administratif.",
                        "• Filosofi Kemandirian (Zero APBD) & Penguatan Peran ASN: SIPAGAR KITA lahir dari ketulusan dan kemandirian (Zero APBD) untuk menjawab keterbatasan sarpras dengan inovasi teknologi. Ketika hak pengelolaannya diserahkan kepada Pusdalops-PB BPBD Kabupaten Mukomuko, aplikasi ini bukan untuk mengambil alih peran ASN, melainkan menjadi perisai (Pagar) yang memperkuat pengabdian ASN dan melindungi keselamatan seluruh masyarakat Kabupaten Mukomuko.",
                        "• Pernyataan Pengembang — Aplikasi Rujukan Kebencanaan Dual-Entry: Pengembang menyatakan dan meyakini SIPAGAR KITA sebagai pionir Aplikasi Rujukan resmi info kebencanaan, pelaporan, dan komando daerah bagi masyarakat, petugas, dan pemangku kebijakan di Kabupaten Mukomuko yang bersifat Dual-Entry—sistem yang berani melampaui capaian aplikasi kebencanaan konvensional yang hanya berfokus pada satu aspek penilaian dan capaian tertentu.",
                        "• Pemisahan Kepentingan Developer (Dev) vs Dinas (BPBD): Dokumen panduan SOP sistem ini merupakan naskah referensi teknis pribadi Developer (ARSITEK SISTEM) yang ditujukan kepada Pemerintah Daerah / BPBD. Penetapan tata naskah dinas, SK operasional, dan komando ASN internal tetap menjadi kewenangan penuh Pejabat BPBD / Kepala Daerah sesuai regulasi yang berlaku."
                    )
                ),
                SopSubSection(
                    code = "1.2",
                    title = "Dasar Hukum & Regulasi Daerah (Trilogi Kebijakan Kebencanaan)",
                    summary = "Landasan hukum operasional penerapan aplikasi SIPAGAR KITA di lingkungan Pemerintah Kabupaten Mukomuko:",
                    details = listOf(
                        "1. Undang-Undang Nomor 24 Tahun 2007 tentang Penanggulangan Bencana dan Undang-Undang Nomor 27 Tahun 2022 tentang Pelindungan Data Pribadi (UU PDP).",
                        "2. Peraturan Kepala BNPB Nomor 15 Tahun 2012 (Pusdalops-PB), Perka BNPB Nomor 3 Tahun 2016 tentang Sistem Komando Penanganan Darurat Bencana (SKPDB), serta Perka BNPB No. 1/2025 & No. 3/2026.",
                        "3. Permendagri Nomor 1 Tahun 2023, Permendagri Nomor 83 Tahun 2022, dan Peraturan Bupati Mukomuko Nomor 16 Tahun 2024 tentang Tata Naskah Dinas di Lingkungan Pemerintah Daerah.",
                        "4. Dokumen Kajian Risiko Bencana (KRB) Kabupaten Mukomuko Tahun 2026–2030 (12 Matriks Bahaya Daerah).",
                        "5. Dokumen Rencana Penanggulangan Bencana (RPB) Kabupaten Mukomuko Tahun 2025–2029 (Nomenklatur Sistem Informasi Kebencanaan Kode 1.05.03.2.04.0004, 31 Strategi & 11 Shelter Pengungsi Resmi) serta Perda Kab. Mukomuko Nomor 12 Tahun 2025 tentang RTRW Tahun 2025–2045."
                    )
                ),
                SopSubSection(
                    code = "1.3",
                    title = "Arsitektur Sistem (Gambaran Umum Teknis)",
                    summary = "SIPAGAR KITA dibangun di atas 4 fondasi teknologi utama yang saling terhubung secara aman:",
                    details = listOf(
                        "1. Aplikasi Mobile Native Android (Kotlin 2.0 & Jetpack Compose): Antarmuka Warga dan Petugas BPBD yang ringan (termasuk optimasi APK melalui ML Kit Play Services OCR untuk Scan Cepat e-KTP/NIK), responsif di HP maupun Tablet, dilengkapi database lokal Room SQLite v31 untuk mode Offline-First, Google Nearby Connections untuk Mesh Offline TRC (Tab 5 Komando TRC) & 6 Klaster Induk Komando TRC terintegrasi (Tab 0–22), Synthesizer PCM Audio Sirine Darurat + TTS Bahasa Indonesia Offline, FileProvider ClipData aman Android 10–16, hardening R8/ProGuard, serta Pengunci Skala Huruf & Tampilan Standar (Display & Font Scale Lock 1.0x).",
                        "2. Database Awan (Cloud Firebase — Firestore, Storage & Auth): Jantung penyimpanan data real-time dan terenkripsi dengan aturan keamanan produksi firestore.rules yang telah diterapkan (deploy) untuk laporan warga (citizen_disaster_reports), data korban (DALA), posko, logistik FEFO, dokumen SK Resmi Setda (skpdb_setda_documents), pesan edukasi kesiapsiagaan cloud (preparedness_education_messages), dapur_umum_logs, wash_posko_daily, rfl/DVI, BTT/DSP, Huntara/GEDSI/GBV, ternak/aset, Destana/KSB/SPAB (destana_assessments, ksb_spab_units, community_drill_logs), Prioritas Evakuasi Warga Rentan (vulnerable_evac_priorities), serta kredensial petugas (officers & officer_credentials).",
                        "3. Integrasi Multi-Sensor Resmi, Agregator Lintas Modul & Kesiapan AI: Terhubung otomatis dengan sensor gempa/tsunami BMKG InaTEWS (WRS-NTWC), Nowcasting CAP XML BMKG Bengkulu, Monitor Anomali Cuaca & Hidrometeorologi, Tinggi Muka Air (TMA) Sungai nyata, titik panas (hotspot) satelit NASA FIRMS, arsitektur siap-API AI GEOMIMO BRIN pada Monitoring Karhutla, serta CrossModuleOpsAggregator yang otomatis menyatukan seluruh modul operasional (kecuali BTT & DSP) ke Laporan Harian Pusdalops, dilengkapi In-App SOP Kontekstual di setiap layar utama.",
                        "4. Distribusi Mandiri (OTA GitHub Releases): Sistem pembaruan aplikasi (Over-The-Air Update melalui repositori jazza16/tatun1974) yang memungkinkan petugas mengunduh APK versi terbaru secara langsung (in-place update) dengan verifikasi tanda tangan digital resmi BPBD."
                    )
                ),
                SopSubSection(
                    code = "1.4",
                    title = "Prasyarat Perangkat (Spesifikasi Minimum)",
                    summary = "Agar aplikasi berjalan optimal, perangkat pengguna (Warga maupun Petugas) wajib memenuhi spesifikasi berikut:",
                    details = listOf(
                        "A. Perangkat Keras (Hardware): Sistem Operasi Android 8.0 (Oreo / API 26) ke atas; fitur Lokasi/GPS aktif; Kamera minimal 5MP (untuk pelaporan warga dan foto bukti penanganan Proof of Work TRC); RAM minimal 2GB (disarankan 3GB ke atas).",
                        "B. Perangkat Lunak & Izin (Permissions): Wajib mengizinkan akses Lokasi Presisi (ACCESS_FINE_LOCATION) untuk koordinat laporan/SOS, Kamera & Media untuk foto bukti ber-watermark GPS, Notifikasi (POST_NOTIFICATIONS) untuk alarm darurat Pusdalops, serta Sensor Biometrik/Sidik Jari untuk autentikasi cepat petugas.",
                        "C. Jaringan Internet & Mode Offline-First: Diperlukan koneksi internet (Data Seluler/Wi-Fi) untuk sinkronisasi Cloud. Namun fitur pelaporan warga, SOP Evakuasi 20-20-20, Kompas Shelter, dan Tombol SOS tetap berfungsi tanpa internet (data diantrekan di Room SQLite lokal dan terkirim otomatis saat sinyal kembali)."
                    )
                )
            )
        ),

        // =========================================================================================
        // BAB 2: STANDAR OPERASIONAL PROSEDUR (SOP) PENGGUNAAN
        // =========================================================================================
        SopChapter(
            chapterNumber = "BAB 2",
            chapterTitle = "STANDAR OPERASIONAL PROSEDUR (SOP) PENGGUNAAN BERDASARKAN PERAN (RBAC)",
            accentHex = 0xFF15803D.toInt(),
            sections = listOf(
                SopSubSection(
                    code = "2.1",
                    title = "SOP Penggunaan untuk Warga / Masyarakat",
                    summary = "Tujuan: Memastikan warga dapat melaporkan kejadian, meminta pertolongan darurat, dan melakukan evakuasi mandiri secara cepat dan akurat tanpa perlu login.",
                    details = listOf(
                        "A. Prosedur Pelaporan Kejadian Biasa (Non-Darurat): (1) Buka SIPAGAR KITA -> pilih 'Masuk Sebagai Tamu / Warga'. (2) Pilih tab 'Laporan Warga' / tombol 'Lapor Bencana Cepat'. (3) Pilih Jenis Bencana, lampirkan Foto Kejadian (kamera langsung ber-watermark GPS), dan isi deskripsi singkat. (4) Pastikan GPS HP menyala agar titik koordinat terkunci otomatis. (5) Tekan 'Kirim Laporan' dan pantau progres 4 tahap (Pending -> Diproses -> Divalidasi -> Selesai) menggunakan ID Laporan.",
                        "B. Prosedur Penggunaan Tombol SOS (Darurat Nyawa): HANYA untuk kondisi mengancam nyawa (terjebak banjir, tertimbun, butuh evakuasi medis darurat). (1) Temukan Tombol Merah SOS di halaman utama. (2) Tekan dan Tahan selama 3 detik. (3) Aplikasi otomatis mengirim Titik Koordinat GPS, Sisa Baterai HP, dan Waktu Kejadian ke Pusdalops BPBD (jika tanpa sinyal, laporan diantrekan otomatis).",
                        "C. Prosedur Kompas Evakuasi, Panduan Mandiri 20-20-20 & Tes Alarm Sirene Darurat: Buka tombol 'SOP Evakuasi' di bagian atas layar untuk membaca panduan evakuasi tsunami 20-20-20, menggunakan Kompas Geodesik (100% offline) menuju 11 Shelter Resmi RPB terdekat, serta menekan tombol 'Tes Alarm Sirene' untuk menguji kesiapan speaker ponsel (memutar audio sirine darurat naik-turun pola Wail/Yelp + pengumuman suara Bahasa Indonesia offline + getaran; tekan 'Hentikan Tes Sirene' untuk berhenti seketika).",
                        "D. Prosedur Panggilan Darurat 1-Sentuhan: Gunakan panel Call Center Darurat untuk menghubungi 117 (BNPB / BPBD), 112 Nomor Tetap / Tunggal Panggilan Darurat (NTPD - Diskominfo Kab. Mukomuko), Posko Pusdalops BPBD Mukomuko, atau IGD RSUD Mukomuko secara instan.",
                        "E. Edukasi Kesiapsiagaan Acak, Kenyamanan Anti-Spam & Simulasi Kuis (100% Offline): Warga menerima Notifikasi Edukasi Kesiapsiagaan Acak non-pengulangan (36 materi offline-first + kiriman Cloud Pusdalops, frekuensi dapat diatur 1/2/3 hari, jam tenang malam 20.00–08.00 WIB, otomatis tertunda saat Tanggap Darurat), serta terlindungi dari spam melalui jeda kondisional 2 jam pada notifikasi Kuning/Oranye (fokus Nowcasting BMKG & Anomali Hidrometeorologi; sedangkan Merah & Gempa Bengkulu tetap segera). Warga, Pelajar/SPAB, dan Perangkat Desa/Destana juga dapat menjalankan Modul Simulasi & Kuis Kesiapsiagaan Interaktif (100% offline)."
                    )
                ),
                SopSubSection(
                    code = "2.2",
                    title = "SOP Penggunaan untuk Petugas TRC (Tim Reaksi Cepat)",
                    summary = "Tujuan: Memastikan petugas lapangan menindaklanjuti laporan dengan bukti pertanggungjawaban yang sah (Proof of Work).",
                    details = listOf(
                        "A. Prosedur Penerimaan Tugas & SPT Respon Cepat: (1) Login menggunakan NIP/Reg TRC dan PIN Pribadi (atau Biometrik). (2) Masuk ke Ruang Kerja / daftar Laporan Warga yang berstatus Diproses/Divalidasi. (3) Periksa detail laporan (Lokasi, Foto Warga, Deskripsi) lalu tekan 'Rute Google Maps' untuk navigasi, serta cetak 'SPT Tindak Lanjut Warga' langsung dari kartu laporan (otomatis mensinkronkan Nama & NIP ASN beserta Relawan ber-ID Relawan sesuai keahlian/lokasi Posko bila ditunjuk oleh Pejabat Tier 1/2).",
                        "B. Prosedur Pengambilan Bukti Penanganan (Proof of Work) & Catatan Lapangan: (1) Sesampainya di lokasi kejadian, buka kartu laporan terkait di Ruang Kerja. (2) Tekan tombol 'Ambil Foto Bukti Penanganan' dan isi Catatan Tindak Lanjut Petugas di lapangan. (3) Sistem otomatis membubuhkan Watermark permanen berisi Koordinat GPS, Waktu Penanganan, dan Nama/NIP Petugas TRC. (4) Tekan 'Upload' hingga muncul konfirmasi 'Berhasil'. (5) Bukti Foto Proof of Work dan Catatan Petugas otomatis terekam ke Form Laporan Harian Pusdalops Halaman 2 (Bagian V) tanpa menekan/memperkecil foto GPS pelapor. (6) VALIDASI KERAS: Tombol 'Selesai' TIDAK AKAN AKTIF sebelum foto bukti penanganan terunggah."
                    )
                ),
                SopSubSection(
                    code = "2.3",
                    title = "SOP Penggunaan untuk Operator Pusdalops-PB (Perka BNPB No. 15/2012)",
                    summary = "Tujuan: Memastikan 4 Operator per regu (1 Radio, 1 TI/TIK, 2 Database & Pelaporan) bekerja 24/7 (3 shift normal 08-16/16-24/24-08 WIB; atau 2 shift darurat 08-20/20-08 WIB) menjalankan 7 tugas pokok Bab II.C.4, validasi Anti-HOAX, 4 bentuk laporan baku, serta pengajuan QR TTE.",
                    details = listOf(
                        "A. 7 Tugas Pokok Operator (Bab II.C.4), Validasi Laporan & 4 Bentuk Laporan Baku: (1) Login dengan akun Operator Pusdalops (PIN/Biometrik/Google Sign-In) saat serah terima piket yang dikoordinir Supervisor. (2) Pantau sumber resmi (BMKG, PVMBG, InaTEWS, LAPAN, TMA, media cetak/elektronik) dan catat seluruh kejadian ke Log Book Bencana (Lampiran I), lalu lakukan komunikasi verifikasi & cross-check ke Pusdalops/BPBD/Kades/Lurah/Camat. (3) Teruskan informasi & peringatan dini terverifikasi melalui SMS Berita (Lampiran II) kepada pimpinan berwenang, produksi peta tematik & database kebencanaan, serta siapkan Laporan Harian (Lampiran III: Blok Operator Hal. 1 oleh Operator -> Blok Supervisor Hal. 2 oleh Supervisor) dan Laporan Khusus (Lampiran IV). (4) Khusus pengajuan QR TTE Laporan Harian Pusdalops diajukan oleh Operator Pusdalops (dan dibuka bagi Sesi Admin untuk Audit), sedangkan dokumen resmi lainnya mengikuti akses akun Petugas Resmi BPBD; manfaatkan opsi Slide ON/OFF Kolom TTE Kiri, ekspor PDF/Bagikan WA (JPG), dan pastikan Rollover Arsip Bulanan tersimpan tertib.",
                        "B. Prosedur Validasi Anti-HOAX & Gangguan Komunikasi (Bab V.C): (1) Jika laporan warga terindikasi palsu, tekan 'HOAX', lakukan cross-check kepada Kades/Lurah/Camat (identitas pelapor tetap dirahasiakan), isi alasan wajib penolakan, dan aktifkan pemblokiran hash SHA-256 bila berulang. (2) Apabila terjadi gangguan komunikasi teknis perangkat/jaringan, Operator TI/TIK menangani langsung dengan cadangan Radio VHF/SSB/Telepon Satelit/Mesh Offline; bila gangguan non-teknis/wilayah terisolasi, Operator melapor kepada Supervisor -> Manajer untuk penelusuran via Koramil/Polsek/Camat/Kades.",
                        "C. Prosedur Pengisian Data DALA / JITUPASNA (Pasca-Bencana): (1) Buka menu 'Pasca Bencana / DALA'. (2) Pada tab 'Korban & Pengungsi', input jumlah korban (Meninggal, Luka, Hilang) dan pengungsi (tersinkronisasi otomatis dengan Posko). (3) Pada tab 'Kerusakan & Kerugian', input kerusakan rumah (RB/RS/RR) dan fasilitas umum. (4) Pada tab 'Kebutuhan Mendesak', input logistik darurat. (5) Tekan 'Simpan Draft' atau 'Ekspor PDF' (lengkap dengan Kop Resmi 2 Logo Pemkab & BPBD Mukomuko serta TTE QR Code berjenjang).",
                        "D. Perawatan Harian Sarana Kerja & Pengelolaan Edukasi Cloud: (1) Jalankan perbaikan gangguan minor TIK dan perawatan harian peralatan kerja Pusdalops-PB (Bab II.C.4 huruf e–f) saat pergantian regu. (2) Buka 'Kelola Pesan Edukasi Cloud' pada Ruang Kerja untuk menambah/mengelola pesan kesiapsiagaan di Cloud Firestore (preparedness_education_messages) agar masuk ke rotasi acak warga."
                    )
                ),
                SopSubSection(
                    code = "2.4",
                    title = "SOP Penggunaan untuk Manajer, Koord. Administrasi, Supervisor & Pengawas (Perka 15/2012 & 3/2016)",
                    summary = "Tujuan: Menjamin kesinambungan peran Pengawas (Kalaksa), Manajer Pusdalops-PB, Koordinator Administrasi (jadwal piket 24/7), dan Supervisor (pemeriksa & penandatangan Laporan Harian) beserta aktivasi Posko Tanggap Darurat (SKPDB Perka BNPB No. 3/2016).",
                    details = listOf(
                        "A. Peran Struktural Pusdalops-PB (Perka 15/2012 Bab II.C) & Aktivasi SKPDB (Perka 3/2016): (1) Koord. Administrasi mengelola SDM dan jadwal 4 regu (3 shift normal / 2 shift tanggap darurat); Supervisor memimpin regu 4 Operator, mengevaluasi kerja, serta memeriksa & menandatangani Laporan Harian Blok Supervisor (Hal. 2) dan Laporan Khusus; Manajer memonev operasional, memeriksa laporan ke Kalaksa, serta menetapkan peningkatan Pusdalops-PB menjadi Posko TD (Bab II.C.2 & V.D). (2) Pada Ruang Perang, buka Banner Insiden Komando -> 'Kelola Insiden' -> Panel 2B. Penetapan status bencana (Siaga / Tanggap Darurat) didasarkan pada hasil Kaji Cepat TRC; sedangkan penunjukan Incident Commander (IC) mutlak merupakan kewenangan Kepala Daerah berdasarkan hasil kaji cepat TRC, melalui Kalaksa BPBD (Bupati, Dandim, Kapolres, atau Kalaksa BPBD) — catat nama IC sesuai SK Kepala Daerah, Nomor & Tanggal SK, serta lengkapi struktur Posko Utama, Poslap, Wadan, Safety Officer, PIO/Humas, Liaison Officer, dan 4 Seksi. (3) Cetak PDF Keputusan Bupati Aktivasi SKPDB (300.2.6/BUPATI-MMK) ber-Kop Lambang Negara Garuda Pancasila (tanpa logo Daerah & BPBD, tinta nomor hitam, blok tanda tangan Bupati lega tanpa gelar/NIP sesuai Perbup No. 16/2024 Pasal 22–44 & Permendagri No. 1/2023). (4) Apabila SK resmi difasilitasi Sekretariat Daerah, gunakan fitur 'Upload SK Resmi Setda' (PDF/Foto Scan maks. 5 MB) agar terarsip & tersinkron Cloud.",
                        "B. Prosedur Aktivasi Sirene Peringatan Dini (Prinsip Four-Eyes / 4-Mata): Operator tidak dapat membunyikan sirene secara sepihak. (1) Operator mengajukan draf peringatan dini. (2) Manajer/Supervisor (dengan NIP berbeda dari pembuat draf) membuka modul 'Persetujuan Sirene', memeriksa draf, lalu menekan 'Setujui & Bunyikan Sirene' yang memutar audio sirine darurat autentik (Wail/Yelp + pengumuman suara Bahasa Indonesia + getaran). (Pengecualian: Untuk sinyal otomatis gempa/tsunami BMKG lokal Bengkulu, alarm peringatan darurat tetap segera berbunyi tanpa jeda)."
                    )
                ),
                SopSubSection(
                    code = "2.5",
                    title = "SOP Penggunaan untuk Petugas Logistik & Gudang (FEFO & Scan Cepat e-KTP Terkunci)",
                    summary = "Tujuan: Menjamin akuntabilitas stok bantuan darurat BPBD, mencegah input fiktif/pembagian ganda, dan menjaga kepatuhan UU PDP No. 27/2022.",
                    details = listOf(
                        "1. Kelola barang masuk dan keluar pada Modul Logistik dengan prinsip FEFO (First-Expired First-Out), di mana sistem otomatis memprioritaskan barang yang masa kedaluwarsanya paling dekat serta memberi Alarm Stok Kritis (< 10 unit).",
                        "2. Penyaluran Bantuan Wajib Scan Cepat e-KTP (Terkunci Anti-Kecurangan — Non-Manual): Kolom NIK 16 Digit & Nama Kepala Keluarga dikunci read-only dan WAJIB diisi melalui tombol 'Scan Cepat e-KTP' (CameraX + ML Kit Play Services OCR ringan dengan bingkai e-KTP, senter/flash, ketuk-fokus, konsensus 3 frame identik, maupun opsi 'Dari Foto' tanpa izin penyimpanan). Sistem otomatis mendeteksi 15 Kecamatan resmi Mukomuko (170601–170615), perkiraan Lansia, peringatan Anti-Data Ganda, serta Pengaman KTP Luar Daerah (UU 24/2007) tanpa pernah menyimpan foto KTP warga (UU PDP No. 27/2022), dan menyematkan stempel audit 'Terkunci Scan e-KTP' pada Log Audit & Berita Acara Stock Opname (CSV/PDF).",
                        "3. Untuk dropping bantuan ke Posko berdasarkan rekomendasi TRC, cetak PDF SPT Petugas & Surat Jalan Distribusi Logistik dengan auto-sinkron Nama & NIP Otoritas Gudang, Pengantar TRC, Koordinator Posko penerima (pemisahan tugas tanpa label generik), serta Relawan pendamping ber-ID Relawan sesuai keahlian barang (dapat disesuaikan via tombol 'Sesuaikan' sebelum cetak)."
                    )
                ),
                SopSubSection(
                    code = "2.6",
                    title = "SOP Mode Latihan (Sandbox Simulasi) & Akun Demo Bersama BPBD",
                    summary = "Tujuan: Mencegah data latihan petugas maupun uji coba/studi tiru BPBD luar daerah mencemari database laporan bencana nyata maupun memicu kepanikan publik.",
                    details = listOf(
                        "1. Mode Latihan Petugas Internal: Sebelum melaksanakan pelatihan petugas, gladi posko, atau demonstrasi pimpinan, buka menu titik tiga di pojok kanan atas Ruang Kerja lalu aktifkan 'Mode Latihan (Sandbox)'.",
                        "2. Seluruh laporan simulasi dan cetakan PDF selama Mode Latihan otomatis diberi penanda/watermark '[SIMULASI LATIHAN]' dan terisolasi sepenuhnya dari database produksi.",
                        "3. Akun Demo Bersama BPBD (Sandbox Terisolasi): Untuk studi tiru oleh pegiat kebencanaan & BPBD se-Indonesia, gunakan tombol 'Masuk Akun Demo BPBD (Sandbox)' (NIP: DEMO-BPBD-2026). Sesi Demo terkunci penuh di Mode Sandbox, memblokir seluruh tulis/baca data rahasia Cloud Firestore produksi, menyajikan data contoh E-Office/TTE, dan membuka izin uji lokal Geofence agar alur Lapor–Tanggap dapat dicoba dari luar wilayah Mukomuko dengan aman.",
                        "4. Setelah sesi latihan internal selesai, matikan kembali 'Mode Latihan' agar aplikasi kembali ke mode pemantauan operasional nyata."
                    )
                ),
                SopSubSection(
                    code = "2.7",
                    title = "SOP Penggunaan Modul Lintas Sektor & Komando TRC (Tab 5–15)",
                    summary = "Tujuan: Memastikan petugas TRC, Posko, dan Pusdalops mengoperasikan integrasi lintas modul pada 6 Klaster Komando TRC (Tab 5 sampai Tab 15 serta Tab 5 Manajemen Posko) secara tertib dan patuh RBAC.",
                    details = listOf(
                        "1. Tab 5 (Mesh Offline TRC & Mesh Chat TRC): Aktifkan Bluetooth, Wi-Fi, dan Lokasi saat berada di area blank spot seluler. Gunakan tab 'Mesh HUD' untuk aksi cepat taktis ('Broadcast Koordinat', 'Butuh Evakuasi', 'Jalur Putus', 'Aman') atau tab 'Chat' (Mesh Chat TRC • Room v43) untuk obrolan teks channel GENERAL bergaya WA (multi-hop maks 5 hop, balas/salin via tekan lama, badge unread, audit log otomatis, dan pembersihan pesan >30 hari). Seluruh antrean PENDING_RELAY otomatis disinkronkan ke Firestore saat sinyal kembali.",
                        "2. Tab 6 (Aset & Alat TRC) & Tab 14 (Alat Berat & Rute): Pindai QR Label aset (SIPAGAR-ASSET:<id>) saat serah terima/checkout dengan penguncian koordinat GPS otomatis, perbarui status kesiapan alat berat (Siaga/Operasi/Servis), serta aktifkan tanda jalan terhalang/longsor untuk menghitung Routing Jalur Evakuasi Dinamis.",
                        "3. Tab 7 (Kesehatan Posko — juga tersedia di Tab 5 Posko): Catat surveilans harian pengungsi dan pantau indikator WASPADA_KLB otomatis, cek peringatan stok obat P3K <= 7 hari/kritis, ajukan rujukan IGD instan via WhatsApp/Telepon beserta titik GPS posko, serta catat layanan psikososial.",
                        "4. Tab 8–12 & 15 (Operasional Posko, Donasi TTE & Pemulihan): Pantau okupansi Kapasitas Shelter Real-Time (Tab 8), distribusikan tugas lintas Klaster OPD sesuai RBAC (Tab 9), tindak lanjuti Rehabilitasi & Stimulan Rumah RB/RS/RR pasca-DALA (Tab 10), catat donasi CSR beserta Kwitansi Tanda Terima Digital Ber-TTE QR Petugas Sesi Login (Tab 11), kelola distribusi (Tab 15), dan verifikasi pratinjau Portal Transparansi Publik Non-PII bebas data pribadi UU PDP (Tab 12).",
                        "5. Tab 13 (Sensor EWS IoT & Zonasi GeoJSON KRB): Pantau telemetri sensor EWS lapangan (Rain Gauge, Water Level, Accelerometer), lakukan simulasi uji eskalasi peringatan dini bila diperlukan latihan, dan verifikasi overlay zona rawan bencana KRB berbasis GeoJSON per desa."
                    )
                ),
                SopSubSection(
                    code = "2.8",
                    title = "SOP Modul Operasional Darurat & Ketangguhan v2.1.1–v2.1.2 (Tab 16–22, Rapid TTE & Siklus SK)",
                    summary = "Tujuan: Menstandarkan pengoperasian modul darurat lanjutan berbasis Room SQLite v31, aturan Firestore produksi, serta keterpaduan otomatis ke Laporan Harian Pusdalops.",
                    details = listOf(
                        "1. Dapur Umum & WASH Posko (Tab 16 • Room v24): Gunakan tombol cepat porsi makan (-10 / input angka / +10), pastikan total pengungsi WASH terisi adaptif & jumlah jamban berfungsi tidak melebihi total jamban, pantau rasio air/jamban Sphere, badge PERLU_BILIK_AMAN, & peringatan MPASI/busui/lansia; sinkronisasi mengarah ke database bernama resmi (FirestoreHelper) dan otomatis diblokir saat mode Demo/Sandbox aktif.",
                        "2. Cetak PDF & TTE QR Form Kaji Cepat (Rapid) TRC & Siklus Waktu Status SK (Room v25 di Tab 0 ICS): Cetak PDF A4 pendukung rekomendasi status darurat bertanda tangan TTE QR 'Ketua TRC BPBD Kabupaten Mukomuko', lalu pantau hitung mundur H-3/H-1/kedaluwarsa SK, evaluasi SAR 7 hari (PP 21/2008), perpanjangan ke-N, fase Transisi Darurat ke Pemulihan, serta log audit append-only yang terintegrasi ke PDF SK Bupati.",
                        "3. RFL/PHK & Antemortem DVI (Tab 17 • Room v26): Catat laporan orang hilang/anak terpisah dengan batas SAR 7 hari (UU 29/2014 Ps. 34) & Form AM Merah/Pink (Perkap 12/2011). Pencarian publik keluarga wajib memakai tampilan masking aman UU PDP tanpa nomor HP/data medis.",
                        "4. Realisasi Anggaran BTT & DSP (Tab 18 • Room v27): Kelola RKB & Pagu BTT/DSP/Refocusing DPA (PP 12/2019), checklist 7 syarat DSP (Perban 4/2020), serapan Swakelola/Penunjukan Langsung (PerLKPP 6/2024), serta verifikasi SPJ dengan pemisahan fungsi (Permendagri 77/2020). Penggunaan BTT & DSP DIKECUALIKAN secara tegas dari Laporan Harian Pusdalops sebagai tanggung jawab keuangan spesifik.",
                        "5. Huntara & Perlindungan Rentan GEDSI/GBV/CFS (Tab 19 • Room v28): Verifikasi ruang Huntara >=3,5 m²/jiwa (Perka BNPB 3/2023), akses ramp & CFS, alat bantu ULD-PB terpilah, serta kanal aman GBV/TPKS anonim bebas PII dengan akses RBAC ketat (UU 12/2022 Ps. 68 & UU PDP 27/2022).",
                        "6. Evakuasi Ternak & Aset Mata Pencaharian (Tab 20 • Room v29) serta Destana/KSB/SPAB (Tab 21 • Room v30): Catat kandang ternak (segregasi sehat/sakit, sanitasi bangkai Permentan 14/2024), aset perahu/sawah/alsintan & asuransi AUTP/AUTS/Nelayan, serta lakukan penilaian 20 indikator Destana (Pratama/Madya/Utama Perka 1/2012), KSB/Lumbung Sosial (Permensos 128/2011), 3 Pilar SPAB (Permendikbud 33/2019), dan berita acara gladi.",
                        "7. Daftar Prioritas Evakuasi Warga Rentan Pra-Bencana By-Name By-Address (Tab 22 • Room v31): Data warga rentan pra-bencana lintas Desa/Puskesmas/ULD-PB/TRC dengan persetujuan wajib UU PDP 27/2022, tampilan masking bawaan, skoring otomatis P1/P2/P3 (Merah/Oranye/Kuning), pembaruan status jemput TRC, & bagikan ringkasan non-PII.",
                        "8. Koneksi Otomatis Lintas Modul ke Laporan Harian Pusdalops: Seluruh modul operasional aktif (Tab 16, 17 agregat anonim, 19 agregat anonim, 20, 21, & 22 agregat non-PII) otomatis dikumpulkan oleh CrossModuleOpsAggregator untuk disajikan kepada Pimpinan di Form & PDF Laporan Harian Pusdalops (Tab 18 BTT/DSP dikecualikan), lengkap dengan Bilah Koordinasi HUD di Komando TRC."
                    )
                )
            )
        ),

        // =========================================================================================
        // BAB 3: PROSEDUR PENANGANAN GAGAL OPERASI (TROUBLESHOOTING)
        // =========================================================================================
        SopChapter(
            chapterNumber = "BAB 3",
            chapterTitle = "PROSEDUR PENANGANAN GAGAL OPERASI (TROUBLESHOOTING)",
            accentHex = 0xFFB45309.toInt(),
            sections = listOf(
                SopSubSection(
                    code = "3.1",
                    title = "Aplikasi Tiba-tiba Tertutup Sendiri (Force Close / FC)",
                    summary = "Gejala: Aplikasi tertutup otomatis (crash) sesaat setelah dibuka atau setelah melakukan update APK.",
                    details = listOf(
                        "• Kemungkinan Penyebab: Sisa cache skema database lokal (Room SQLite) dari versi lama, atau ketidaksesuaian tanda tangan APK (Keystore) saat instalasi.",
                        "• Langkah Penanganan Pengguna (Awam): (1) Buka Pengaturan HP -> Aplikasi -> SIPAGAR KITA -> Penyimpanan. (2) Pilih 'Hapus Cache' (Jangan pilih Hapus Data terlebih dahulu agar sesi login tidak terputus). (3) Buka kembali aplikasi; jika masih FC, lakukan Uninstall lalu Install ulang file APK rilis terbaru dari GitHub Releases resmi BPBD.",
                        "• Langkah Penanganan Admin IT: (1) Pastikan tidak ada pemblokiran Play Integrity keras pada perangkat sideload (gunakan manajemen sesi Firestore officer_sessions). (2) Pastikan versionCode dan versionName di app/build.gradle.kts telah dinaikkan dan APK di-build menggunakan file Keystore (.jks) resmi yang sama."
                    )
                ),
                SopSubSection(
                    code = "3.2",
                    title = "Laporan Warga Tidak Masuk ke HP Petugas (Error UNAVAILABLE)",
                    summary = "Gejala: Warga sudah menekan 'Kirim', namun di perangkat Pusdalops laporan belum tampil atau muncul pesan UNAVAILABLE: client is offline.",
                    details = listOf(
                        "• Kemungkinan Penyebab: Koneksi internet terputus di salah satu perangkat, laporan warga masih berada di antrean offline lokal, atau SDK membaca cache lama.",
                        "• Langkah Penanganan Pengguna (Awam): (1) Pastikan HP terhubung ke internet aktif. (2) Lakukan Pull-to-Refresh (tarik layar ke bawah) atau tekan tombol 'Segarkan Data Server' di Ruang Kerja. (3) Tutup aplikasi dari Recent Apps lalu buka kembali.",
                        "• Langkah Penanganan Admin IT: (1) Pastikan fungsi pengambilan data di FirestoreHelper menggunakan Source.SERVER (fetchCitizenReportsFromServerSuspend) saat sinkronisasi aktif agar memaksa pembacaan langsung dari server. (2) Periksa Firestore Security Rules (firestore.rules) pada koleksi citizen_disaster_reports dan pastikan allow read aktif."
                    )
                ),
                SopSubSection(
                    code = "3.3",
                    title = "Foto Bukti Penanganan (TRC) Gagal Ter-upload / Kosong",
                    summary = "Gejala: Petugas TRC sudah memotret bukti penanganan lapangan, tetapi di Pusdalops fotonya tidak muncul (blank), ikon gambar rusak, atau tombol 'Selesai' masih terkunci.",
                    details = listOf(
                        "• Kemungkinan Penyebab: Koneksi terputus sebelum proses unggah 100% selesai, petugas menutup dialog sebelum menekan tombol 'Upload', atau Firebase Storage Rules memblokir akses baca.",
                        "• Langkah Penanganan Pengguna (Awam / Petugas TRC): (1) Pada dialog Bukti Penanganan TRC, setelah menekan 'Ambil Foto Bukti' (pastikan pratinjau foto ber-Watermark GPS, Waktu & Nama Petugas muncul), WAJIB menekan tombol 'Upload'. (2) Jangan menutup aplikasi saat indikator loading 'Sedang mengunggah ke Cloud Storage...' masih berjalan; tunggu hingga muncul pesan hijau 'Berhasil'. (3) Jika sinyal lemah, berpindahlah ke area terbuka lalu tekan 'Upload' kembali.",
                        "• Langkah Penanganan Admin IT: (1) Buka Firebase Console -> Storage -> folder citizen_reports/ dan pastikan file JPEG bukti penanganan benar-benar terunggah. (2) Periksa Storage Rules: pastikan allow read, write diizinkan bagi sesi terautentikasi (allow read: if request.auth != null;). (3) Pastikan URL foto (String) pada field photoUri, fotoUrl, dan fotoLampiran beserta penanda [BUKTI FOTO TRC TERVERIFIKASI] tersimpan dengan benar di koleksi citizen_disaster_reports."
                    )
                ),
                SopSubSection(
                    code = "3.4",
                    title = "Titik Koordinat GPS Meleset Jauh atau Bernilai 0,0",
                    summary = "Gejala: Titik lokasi di peta tidak sesuai dengan lokasi kejadian sebenarnya atau koordinat tercatat 0.0, 0.0.",
                    details = listOf(
                        "• Kemungkinan Penyebab: Sensor GPS HP belum mengunci sinyal satelit (Cold Start), izin lokasi presisi belum diberikan, atau pengguna berada di dalam ruangan beratap beton tebal.",
                        "• Langkah Penanganan Pengguna (Awam): (1) Keluar ke area terbuka dengan pandangan langsung ke langit. (2) Matikan lalu nyalakan kembali fitur Lokasi (GPS) di panel cepat HP. (3) Buka Google Maps selama 10–15 detik untuk memancing penguncian satelit GPS, lalu kembali ke aplikasi SIPAGAR KITA.",
                        "• Langkah Penanganan Admin IT: (1) Pastikan izin ACCESS_FINE_LOCATION terdaftar di AndroidManifest.xml dan diberikan oleh pengguna. (2) Pastikan konfigurasi FusedLocationProviderClient menggunakan Priority.PRIORITY_HIGH_ACCURACY dan memvalidasi batas koordinat wilayah Kabupaten Mukomuko."
                    )
                ),
                SopSubSection(
                    code = "3.5",
                    title = "Notifikasi Update GitHub Tidak Muncul / Gagal Update OTA",
                    summary = "Gejala: Petugas tidak menerima pop-up pembaruan meskipun APK versi baru telah diunggah ke GitHub Releases.",
                    details = listOf(
                        "• Kemungkinan Penyebab: Format tag rilis di GitHub tidak sesuai, repositori berubah menjadi Private, atau angka versi di kode belum dinaikkan.",
                        "• Langkah Penanganan Admin IT: (1) Pastikan rilis di GitHub (jazza16/tatun1974) menggunakan tag versi standar tanpa spasi (contoh: v${com.example.BuildConfig.VERSION_NAME}). (2) Pastikan repositori GitHub berstatus Public agar endpoint API Releases dapat diakses oleh aplikasi tanpa token rahasia. (3) Pastikan versionCode dan versionName di file app/build.gradle.kts telah dinaikkan sebelum mem-build APK rilis."
                    )
                ),
                SopSubSection(
                    code = "3.6",
                    title = "Petugas Lupa PIN, Terkunci 30 Detik (Anti-Brute Force), atau Akun Terkunci",
                    summary = "Gejala: Petugas tidak dapat masuk ke Ruang Kerja karena lupa PIN atau tombol login terkunci hitung mundur 30 detik.",
                    details = listOf(
                        "• Kemungkinan Penyebab: Petugas lupa PIN kustom pribadinya, atau salah memasukkan PIN sebanyak 5 kali berturut-turut sehingga sistem keamanan Anti-Brute Force mengunci akses selama 30 detik.",
                        "• Langkah Penanganan Pengguna (Awam): (1) Jika terkunci 30 detik, tunggu hingga hitung mundur selesai. (2) Jika lupa PIN, segera hubungi Manajer Pusdalops atau Admin IT.",
                        "• Langkah Penanganan Admin IT / Manajer: (1) Login sebagai Administrator / Manajer, buka menu 'Kelola Personil' menggunakan Master PIN. (2) Pilih nama petugas terkait lalu tekan 'Reset PIN' atau perbarui kredensial petugas agar tersinkronisasi kembali ke koleksi Firestore officer_credentials dalam format hash Salted SHA-256 / PBKDF2."
                    )
                ),
                SopSubSection(
                    code = "3.7",
                    title = "Peringatan 'Google Play Protect / Aplikasi Tidak Dikenal' Saat Install APK",
                    summary = "Gejala: Muncul pop-up peringatan Play Protect saat menginstal atau memperbarui APK yang diunduh dari GitHub Releases.",
                    details = listOf(
                        "• Kemungkinan Penyebab: Distribusi aplikasi dilakukan secara mandiri (OTA GitHub Releases resmi BPBD) di luar Google Play Store.",
                        "• Langkah Penanganan Pengguna & Admin IT: (1) Pada dialog Google Play Protect, ketuk tulisan 'Detail selengkapnya' (More details). (2) Pilih 'Tetap instal' (Install anyway). (3) Pastikan sumber unduhan APK hanya berasal dari tautan GitHub Releases resmi Pusdalops-PB BPBD Kabupaten Mukomuko."
                    )
                ),
                SopSubSection(
                    code = "3.8",
                    title = "Scan Cepat e-KTP Sulit Terbaca atau Audio Tes Alarm Sirene Tidak Terdengar",
                    summary = "Gejala: Kamera OCR Scan Cepat e-KTP gagal mengunci 16 digit NIK/Nama pada kondisi gelap/silau, atau suara Tes Alarm Sirene terdengar lirih/senyap.",
                    details = listOf(
                        "• Penanganan Scan Cepat e-KTP: (1) Posisikan e-KTP tepat di dalam bingkai pemindai, nyalakan tombol Senter/Flash bila pencahayaan redup, lalu ketuk layar (Tap-to-Focus) pada baris NIK/Nama agar konsensus 3 frame segera terkunci. (2) Jika fisik e-KTP buram/tergores, gunakan opsi 'Dari Foto' (Android Photo Picker tanpa izin penyimpanan) untuk membaca foto e-KTP yang lebih tajam; sistem tetap tidak menyimpan foto KTP warga. (3) Pastikan Google Play Services aktif agar modul ML Kit OCR Play Services terunduh otomatis pada pemakaian pertama.",
                        "• Penanganan Audio Sirine Darurat: (1) Naikkan volume Media perangkat saat menekan 'Tes Alarm Sirene' pada layar SOP Evakuasi Mandiri (audio sirine Wail/Yelp dan pengumuman suara Bahasa Indonesia berjalan melalui saluran Media agar selalu terdengar lantang). (2) Apabila suara pengumuman Bahasa Indonesia belum terdengar, pastikan paket suara Indonesian (id-ID) aktif di pengaturan Text-to-Speech Android; bunyi sirine PCM Wail/Yelp tetap berbunyi penuh 100% offline."
                    )
                ),
                SopSubSection(
                    code = "3.9",
                    title = "Koneksi Mesh Offline TRC (Nearby Connections) Gagal Terhubung / Error 8032",
                    summary = "Gejala: Pemindaian atau siaran peer-to-peer pada Tab 6 Komando TRC gagal dimulai atau memunculkan kode Status Error 8032.",
                    details = listOf(
                        "• Kemungkinan Penyebab: Bluetooth/Wi-Fi atau Lokasi perangkat belum diaktifkan, izin perangkat sekitar Android 12+ (BLUETOOTH_SCAN/CONNECT, NEARBY_WIFI_DEVICES) ditolak, atau manifest kekurangan ACCESS_WIFI_STATE/CHANGE_WIFI_STATE.",
                        "• Langkah Penanganan Petugas: (1) Nyalakan Bluetooth, Wi-Fi, dan GPS sebelum menekan tombol mulai Mesh Offline. (2) Pesan taktis maupun obrolan Mesh Chat TRC (tab Chat) tetap aman tersimpan di antrean lokal Room (PENDING_RELAY) dan otomatis tersinkron ke server (trc_mesh_messages / mesh_chat_messages) saat internet pulih.",
                        "• Catatan Teknis v2.1.0–v2.1.2: Izin ACCESS_WIFI_STATE dan CHANGE_WIFI_STATE telah ditambahkan untuk Nearby Connections; pada v2.1.2 modul Dapur Umum & WASH (Tab 16) telah diperkuat memakai database bernama resmi (FirestoreHelper), guard otomatis Demo/Sandbox agar data latihan tidak terunggah ke produksi, serta fungsi scroll penuh pada Tab 17 (RFL/DVI) dan Tab 18 (BTT/DSP) telah diperbaiki."
                    )
                )
            )
        ),

        // =========================================================================================
        // BAB 4: SOP BACKUP & PEMULIHAN BENCANA (DATA SECURITY & DRP)
        // =========================================================================================
        SopChapter(
            chapterNumber = "BAB 4",
            chapterTitle = "SOP BACKUP & PEMULIHAN BENCANA (DATA SECURITY & DISASTER RECOVERY)",
            accentHex = 0xFFB91C1C.toInt(),
            sections = listOf(
                SopSubSection(
                    code = "4.1",
                    title = "Prosedur Backup Database Otomatis Terjadwal (Cloud Firestore -> Cloud Storage)",
                    summary = "Database Firebase menyimpan seluruh data krusial: Laporan Warga, Bukti Foto TRC, Data Korban (DALA), Relawan, E-Office/TTE, Posko, dan Kredensial Petugas.",
                    details = listOf(
                        "• Otomatisasi Terjadwal (Cloud Functions asia-southeast2): Sistem telah dilengkapi Cloud Function terjadwal mingguan ('scheduledWeeklyFirestoreBackup', setiap Minggu pukul 02.00 WIB) dan bulanan ('scheduledMonthlyFirestoreBackup', setiap Tanggal 1 pukul 03.00 WIB) yang mengekspor database Firestore bernama ke Cloud Storage bucket (gs://jazzakallah.firebasestorage.app/scheduled_firestore_backups/) beserta audit log di koleksi scheduled_backup_logs.",
                        "• Cadangan Periodik Aplikasi (WorkManager) & Panel Admin Tier 1: Pada menu Pengaturan Sistem (Diagnostik Sinkronisasi), Manajer Tier 1 dapat mengaktifkan/menjeda jadwal mingguan & bulanan (app_settings/backup_schedule), menjalankan 'Backup Sekarang' (.json.gz terkompresi) atau 'Uji Cloud Function', serta memantau status arsip terbaru secara langsung.",
                        "• Prosedur Tambahan Pascabencana Besar: Segera setelah status Tanggap Darurat berakhir, Admin IT wajib memicu backup manual on-demand dan menyimpan salinan arsip di penyimpanan cadangan internal Pusdalops-PB BPBD Kabupaten Mukomuko."
                    )
                ),
                SopSubSection(
                    code = "4.2",
                    title = "Prosedur Backup Kode Sumber (GitHub Repository)",
                    summary = "Seluruh kode sumber Android Native (Kotlin & Jetpack Compose) dan konfigurasi Gradle harus tersimpan aman dan terversi.",
                    details = listOf(
                        "1. Setiap selesai melakukan perubahan kode yang terverifikasi sukses di-build (Build Success), lakukan git commit dan git push ke repositori GitHub resmi (jazza16/tatun1974).",
                        "2. Wajib memelihara dua branch (cabang) utama: branch 'main' (khusus kode stabil siap rilis produksi) dan branch 'dev' (untuk pengembangan/pengujian fitur baru).",
                        "3. Lakukan git clone / pull repositori ke laptop cadangan (backup lokal offline) minimal setiap 3 bulan sekali."
                    )
                ),
                SopSubSection(
                    code = "4.3",
                    title = "PROSEDUR BACKUP FILE KEYSTORE (.JKS) — SANGAT KRUSIAL",
                    summary = "File Keystore (.jks / signing key) adalah 'KTP Digital' aplikasi SIPAGAR KITA yang digunakan untuk menandatangani setiap rilis APK.",
                    details = listOf(
                        "• PERINGATAN KERAS: Jika file Keystore (.jks) ini hilang, aplikasi SIPAGAR KITA yang sudah terpasang di HP warga dan petugas TIDAK AKAN PERNAH BISA DI-UPDATE secara otomatis lagi.",
                        "• Aturan Penyimpanan 3-2-1: File .jks beserta alias dan password-nya DILARANG disimpan hanya di satu laptop atau diunggah ke repositori GitHub publik. Wajib disimpan di minimal 3 lokasi terpisah: (1) Cloud Storage / Google Drive resmi BPBD dalam arsip ZIP terenkripsi password, (2) Flashdisk fisik di dalam brankas kantor Pusdalops-PB BPBD, dan (3) Arsip surel resmi Kepala Pelaksana (Kalaksa) BPBD.",
                        "• Pencatatan Password: Password Keystore wajib dipegang oleh minimal 2 pejabat berwenang (Manajer Pusdalops dan Admin IT)."
                    )
                ),
                SopSubSection(
                    code = "4.4",
                    title = "Prosedur Pemulihan Insiden (Disaster Recovery Plan) & Arsip Bukti Hukum",
                    summary = "Langkah pemulihan cepat apabila terjadi kerusakan perangkat Admin IT atau penghapusan data tidak sengaja:",
                    details = listOf(
                        "• Jika Laptop Admin IT Rusak/Hilang: (1) Siapkan perangkat kerja baru dan instal Android Studio. (2) Lakukan git clone dari repositori GitHub. (3) Ambil file Keystore (.jks) dan google-services.json dari brankas/cloud resmi BPBD, lalu jalankan build seperti biasa.",
                        "• Jika Data Firestore Terhapus Tidak Sengaja: Buka Google Cloud Storage tempat backup terakhir disimpan, lalu jalankan fitur Import Data pada Cloud Firestore untuk memulihkan koleksi.",
                        "• Pengarsipan Bukti Hukum (Audit Trail): Sebelum melakukan pembersihan data tahunan, Admin IT wajib mengekspor Laporan PDF Resmi (Kop 2 Logo Pemkab & BPBD) serta CSV sebagai arsip dokumen negara yang sah."
                    )
                )
            )
        ),

        // =========================================================================================
        // BAB 5: SOP PEMELIHARAAN (MAINTENANCE) & RILIS VERSI BARU
        // =========================================================================================
        SopChapter(
            chapterNumber = "BAB 5",
            chapterTitle = "SOP PEMELIHARAAN (MAINTENANCE), KEAMANAN & RILIS VERSI BARU",
            accentHex = 0xFF4338CA.toInt(),
            sections = listOf(
                SopSubSection(
                    code = "5.1",
                    title = "Prosedur Rilis Versi Baru (Update OTA via GitHub Releases)",
                    summary = "Setiap kali ada perbaikan bug atau penambahan fitur baru, Admin IT wajib mengikuti urutan rilis resmi berikut:",
                    details = listOf(
                        "1. Naikkan Versi di Kode: Buka file app/build.gradle.kts di Android Studio. Naikkan angka versionCode (wajib bertambah setiap rilis, saat ini Build ${com.example.BuildConfig.VERSION_CODE}) dan versionName (saat ini v${com.example.BuildConfig.VERSION_NAME}).",
                        "2. Build Signed APK: Lakukan build APK rilis menggunakan file Keystore (.jks) resmi BPBD agar pembaruan berlangsung langsung (in-place update) tanpa menghapus arsip lokal.",
                        "3. Publikasi di GitHub Releases: Buka repositori GitHub -> menu Releases -> Draft a new release -> buat Tag versi baru (contoh: v${com.example.BuildConfig.VERSION_NAME}) -> unggah file APK -> klik Publish Release.",
                        "4. Sosialisasi Pembaruan: Aplikasi di HP petugas akan mendeteksi rilis terbaru secara otomatis melalui OTA API dan menampilkan dialog pembaruan."
                    )
                ),
                SopSubSection(
                    code = "5.2",
                    title = "Prosedur Manajemen Personil, Google Sign-In & Hak Akses (8-Role RBAC)",
                    summary = "Penambahan, penghapusan, atau rotasi jabatan petugas dilakukan secara terpusat melalui panel Kelola Personil (Sesi Admin) atau Firebase Console:",
                    details = listOf(
                        "1. Tambah Petugas Baru: Buka menu 'Kelola Personil' di aplikasi (menggunakan Master PIN Admin) atau koleksi Firestore 'officers' & 'officer_credentials'. Masukkan Nama Lengkap, NIP/Reg TRC, Jabatan (Manajer/Supervisor/Operator/TRC/Logistik), Unit, dan PIN Awal (mendukung Google Sign-In Petugas & Device Binding bagi Relawan).",
                        "2. Rotasi Jabatan / Ubah Hak Akses: Ubah field 'role' petugas terkait. Hak akses RBAC akan otomatis diperbarui secara real-time di perangkat petugas.",
                        "3. Hapus Personil (Mutasi / Pensiun): Gunakan fitur Hapus Personil Permanen dengan memilih alasan resmi (Mutasi/Pensiun/Koreksi) agar tercatat di Audit Log."
                    )
                ),
                SopSubSection(
                    code = "5.3",
                    title = "Prosedur Rotasi Master Password (Kelola Personil)",
                    summary = "Demi keamanan Zero-Trust, Master PIN/Password untuk membuka menu administrasi wajib diganti secara berkala minimal 3 bulan sekali:",
                    details = listOf(
                        "1. Buka Firebase Console -> Firestore Database -> Koleksi app_settings -> Dokumen admin_config.",
                        "2. Perbarui kredensial master dan pastikan seluruh PIN petugas di koleksi officer_credentials tersimpan dalam bentuk Hash Kriptografi (Salted SHA-256 / PBKDF2), bukan teks biasa.",
                        "3. Informasikan kredensial master baru hanya kepada Admin IT dan Manajer Pusdalops secara lisan atau saluran terenkripsi (dilarang dikirim di grup WhatsApp umum)."
                    )
                ),
                SopSubSection(
                    code = "5.4",
                    title = "Pemantauan Kuota Firebase (Cost Control) & Pemeliharaan Rutin",
                    summary = "Jadwal pemeliharaan berkala untuk menjaga keandalan sistem komando 24 jam:",
                    details = listOf(
                        "• Pemantauan Kuota (Cost Control): Buka Firebase Console -> Usage and Billing secara berkala untuk memantau metrik Firestore Reads/Writes dan Storage. Jika terjadi lonjakan tidak wajar di luar masa bencana, periksa log sinkronisasi dan bersihkan arsip laporan selesai yang berusia > 1 tahun (setelah diekspor ke PDF/CSV).",
                        "• Pemeliharaan Mingguan: Periksa kesehatan koneksi feed sensor gempa BMKG InaTEWS, titik panas NASA FIRMS, serta log error perangkat petugas.",
                        "• Pemeliharaan Bulanan: Lakukan Backup Database Cloud Firestore dan evaluasi pembaruan pustaka keamanan Android Jetpack / Firebase BOM.",
                        "• Pemeliharaan Tahunan: Audit menyeluruh daftar personil aktif Pusdalops & TRC, sertifikat keamanan, serta uji simulasi Disaster Recovery Plan (DRP)."
                    )
                )
            )
        )
    )

    /**
     * Menghasilkan byte array PDF (multi-halaman A4) dengan header dokumen polos (tanpa Kop 2 Logo)
     * untuk Dokumen SOP Lengkap (Bab 1 - Bab 5).
     */
    fun generateSopPdfBytes(
        context: Context,
        officerName: String,
        officerNip: String
    ): ByteArray {
        val pdfDocument = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val marginH = 38f
        val marginTop = 34f
        val marginBottom = 46f
        val contentWidth = pageWidth - (marginH * 2f)

        val settings = DocumentSettingsRepository.getCachedOrDefaultSettings(context).clamped()
        val resolvedOfficer = DocumentSettingsRepository.resolveOfficerIdentity(
            context = context,
            rawName = officerName,
            rawNip = officerNip,
            settings = settings
        )
        val isOfficialSession = DocumentSettingsRepository.isOfficialOfficerSessionActive(context)
        val displayOfficerName = if (isOfficialSession) {
            resolvedOfficer.formattedName.ifBlank { officerName }.ifBlank { "-" }
        } else {
            "Mode Warga (Publik)"
        }
        val displayOfficerNip = if (isOfficialSession) {
            resolvedOfficer.nip.ifBlank { officerNip }.ifBlank { "-" }
        } else {
            "-"
        }
        val isSandbox = SandboxTrainingManager.isSandboxModeActive()

        val chapters = buildOfficialSopChapters()
        val timestampStr = SimpleDateFormat("dd MMMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).format(Date())

        val titlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        val subHeaderPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        val bodyPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8.8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
        )
        val boldBodyPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 9.0f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        val footerPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 7.8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            }
        )

        var pageNumber = 1
        var currentPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = currentPage.canvas
        if (isSandbox) {
            ReportExporter.drawSandboxTrainingWatermark(canvas, pageWidth, pageHeight, marginH)
        }
        var cursorY = drawPlainFirstPageHeader(
            canvas = canvas,
            pageWidth = pageWidth,
            marginH = marginH,
            topY = if (isSandbox) 44f else marginTop,
            timestampStr = timestampStr,
            officerName = displayOfficerName,
            officerNip = displayOfficerNip
        )

        fun ensureSpace(requiredHeight: Float) {
            if (cursorY + requiredHeight > pageHeight - marginBottom) {
                drawPageFooter(canvas, pageWidth, pageHeight, marginH, pageNumber, footerPaint)
                pdfDocument.finishPage(currentPage)
                pageNumber++
                currentPage = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = currentPage.canvas
                if (isSandbox) {
                    ReportExporter.drawSandboxTrainingWatermark(canvas, pageWidth, pageHeight, marginH)
                }
                cursorY = if (isSandbox) 44f else marginTop + 10f
            }
        }

        for (chapter in chapters) {
            ensureSpace(44f)
            val bannerRect = RectF(marginH, cursorY, pageWidth - marginH, cursorY + 24f)
            val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(241, 245, 249)
                style = Paint.Style.FILL
            }
            val bannerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(148, 163, 184)
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
            }
            val bannerAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = chapter.accentHex
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(bannerRect, 5f, 5f, bannerPaint)
            canvas.drawRoundRect(bannerRect, 5f, 5f, bannerBorderPaint)
            canvas.drawRoundRect(
                RectF(marginH, cursorY, marginH + 4.5f, cursorY + 24f),
                3f,
                3f,
                bannerAccentPaint
            )

            val chapterBannerTextPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 9.8f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "${chapter.chapterNumber}: ${chapter.chapterTitle}",
                x = marginH + 12f,
                y = cursorY + 15.5f,
                maxWidth = contentWidth - 22f,
                basePaint = chapterBannerTextPaint,
                initialFontSize = 9.8f,
                minFontSize = 7.0f
            )
            cursorY += 30f

            for (sec in chapter.sections) {
                ensureSpace(36f)
                val secTitleLayout = buildStaticLayout(
                    text = "${sec.code}  ${sec.title}",
                    paint = subHeaderPaint,
                    width = contentWidth.toInt()
                )
                canvas.save()
                canvas.translate(marginH, cursorY)
                secTitleLayout.draw(canvas)
                canvas.restore()
                cursorY += secTitleLayout.height + 3f

                val summaryLayout = buildStaticLayout(
                    text = sec.summary,
                    paint = boldBodyPaint,
                    width = contentWidth.toInt()
                )
                ensureSpace(summaryLayout.height + 6f)
                canvas.save()
                canvas.translate(marginH, cursorY)
                summaryLayout.draw(canvas)
                canvas.restore()
                cursorY += summaryLayout.height + 4f

                for (detail in sec.details) {
                    val detailLayout = buildStaticLayout(
                        text = detail,
                        paint = bodyPaint,
                        width = (contentWidth - 10f).toInt()
                    )
                    ensureSpace(detailLayout.height + 5f)
                    canvas.save()
                    canvas.translate(marginH + 8f, cursorY)
                    detailLayout.draw(canvas)
                    canvas.restore()
                    cursorY += detailLayout.height + 4f
                }
                cursorY += 6f
            }
            cursorY += 6f
        }

        // Lembar Pengesahan Pribadi Developer (ARSITEK SISTEM) di akhir dokumen
        val signHeader = "PENGESAHAN DOKUMEN REFERENSI SOP SISTEM (PRIBADI DEVELOPER)"
        val signSub = "Disusun di: Kota Mukomuko • Tanggal Cetak: $timestampStr • Ditujukan Kepada: Pemerintah Daerah / BPBD sebagai Referensi Teknis"
        val signSubLayout = buildStaticLayout(
            text = signSub,
            paint = bodyPaint,
            width = contentWidth.toInt()
        )
        val approvedSopTte = try {
            val repo = com.example.data.repository.TteApprovalRepository.getInstance(context)
            val canonicalKey = com.example.model.TteDocumentCategory.buildStableKey(
                com.example.model.TteDocumentCategory.SOP_OPERASIONAL,
                "BPBD_MUKOMUKO_V1"
            )
            repo.allRequests.value.firstOrNull { rec ->
                rec.isApproved &&
                    rec.docId.isNotBlank() &&
                    (rec.mailId.equals(canonicalKey, ignoreCase = true) ||
                        rec.mailType.equals(com.example.model.TteDocumentCategory.SOP_OPERASIONAL, ignoreCase = true))
            }
        } catch (_: Exception) {
            null
        }

        val boxHeight = 114f
        val signBlockTotalHeight = 8f + 14f + 14f + signSubLayout.height + 10f + boxHeight + 4f
        ensureSpace(signBlockTotalHeight)

        cursorY += 8f
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }
        canvas.drawLine(marginH, cursorY, pageWidth - marginH, cursorY, dividerPaint)
        cursorY += 14f

        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = signHeader,
            x = marginH,
            y = cursorY,
            maxWidth = contentWidth,
            basePaint = titlePaint,
            initialFontSize = 11.0f,
            minFontSize = 7.4f
        )
        cursorY += 6f

        canvas.save()
        canvas.translate(marginH, cursorY)
        signSubLayout.draw(canvas)
        canvas.restore()
        cursorY += signSubLayout.height + 10f

        val boxLeft = RectF(marginH, cursorY, marginH + (contentWidth * 0.48f), cursorY + boxHeight)
        val boxRight = RectF(marginH + (contentWidth * 0.52f), cursorY, pageWidth - marginH, cursorY + boxHeight)
        val boxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        canvas.drawRoundRect(boxLeft, 4f, 4f, boxBorder)
        canvas.drawRoundRect(boxRight, 4f, 4f, boxBorder)

        val leftInnerMaxW = (boxLeft.width() - 16f).coerceAtLeast(80f)
        val rightInnerMaxW = (boxRight.width() - 16f).coerceAtLeast(80f)
        PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Pemisahan Kepentingan Dev vs Dinas:", boxLeft.left + 8f, boxLeft.top + 14f, leftInnerMaxW, boldBodyPaint, 8.8f, 6.4f)
        PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Dokumen Pribadi Developer (Non-Dinas)", boxLeft.left + 8f, boxLeft.top + 28f, leftInnerMaxW, bodyPaint, 8.4f, 6.2f)
        PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Ditujukan Kepada: Pemerintah / BPBD", boxLeft.left + 8f, boxLeft.top + 41f, leftInnerMaxW, bodyPaint, 8.4f, 6.2f)
        PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "SK & Komando Dinas tetap memakai TTE BPBD.", boxLeft.left + 8f, boxLeft.bottom - 10f, leftInnerMaxW, bodyPaint, 7.8f, 6.0f)

        val rightCenterX = boxRight.centerX()
        val centeredBoldPaint = Paint(boldBodyPaint).apply { textAlign = Paint.Align.CENTER }
        val centeredBodyPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER }

        val sopSigState = ReportExporter.resolveDeveloperDocumentSignatureBoxState(
            approvedTte = approvedSopTte
        )

        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas,
            sopSigState.headerText,
            rightCenterX,
            boxRight.top + 13f,
            rightInnerMaxW,
            centeredBoldPaint,
            8.2f,
            6.0f
        )

        val sopSlotTop = boxRight.top + 18f
        val sopSlotBottom = boxRight.top + 85f
        val sopSignAnchor = TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
            slotTag = TteSignaturePlacementStandard.SLOT_RIGHT_PANEL,
            pageIndex = (pageNumber - 1).coerceAtLeast(0),
            centerXPt = rightCenterX,
            topPt = sopSlotTop,
            bottomPt = sopSlotBottom,
            maxWidthPt = rightInnerMaxW,
            preferredQrSizePt = 56f
        )
        sopSigState.approvedTte?.let { tte ->
            TteSignaturePlacementStandard.drawQrCenteredInBounds(
                canvas = canvas,
                centerXPt = rightCenterX,
                topPt = sopSlotTop,
                bottomPt = sopSlotBottom,
                maxWidthPt = rightInnerMaxW,
                verifyUrl = tte.effectiveVerifyUrl,
                preferredQrSizePt = 56f
            )
        }

        val underlineBoldPaint = Paint(centeredBoldPaint).apply { isUnderlineText = sopSigState.showOfficerIdentity }
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = sopSigState.primaryText,
            x = rightCenterX,
            y = boxRight.top + 96f,
            maxWidth = rightInnerMaxW,
            basePaint = underlineBoldPaint,
            initialFontSize = 8.4f,
            minFontSize = 6.2f
        )
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = sopSigState.secondaryText,
            x = rightCenterX,
            y = boxRight.top + 106f,
            maxWidth = rightInnerMaxW,
            basePaint = centeredBodyPaint,
            initialFontSize = 7.4f,
            minFontSize = 5.8f
        )

        drawPageFooter(canvas, pageWidth, pageHeight, marginH, pageNumber, footerPaint)
        pdfDocument.finishPage(currentPage)

        val out = ByteArrayOutputStream()
        pdfDocument.writeTo(out)
        pdfDocument.close()
        return TteSignaturePlacementStandard.appendAnchorsToPdfBytes(out.toByteArray(), listOf(sopSignAnchor))
    }

    private fun drawPlainFirstPageHeader(
        canvas: Canvas,
        pageWidth: Int,
        marginH: Float,
        topY: Float,
        timestampStr: String,
        officerName: String,
        officerNip: String
    ): Float {
        var y = topY + 6f
        val centerX = pageWidth / 2f
        val contentWidth = pageWidth - (marginH * 2f)

        val docTitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
        )
        val docSubtitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8.6f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
        )
        val metaTextPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
        )

        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = DOCUMENT_TITLE,
            x = centerX,
            y = y,
            maxWidth = contentWidth,
            basePaint = docTitlePaint,
            initialFontSize = 11.5f,
            minFontSize = 7.8f
        )
        y += 13f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = DOCUMENT_SUBTITLE,
            x = centerX,
            y = y,
            maxWidth = contentWidth,
            basePaint = docSubtitlePaint,
            initialFontSize = 8.6f,
            minFontSize = 6.5f
        )
        y += 12f

        val metaRect = RectF(marginH, y, pageWidth - marginH, y + 34f)
        canvas.drawRoundRect(
            metaRect,
            5f,
            5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(241, 245, 249) }
        )
        canvas.drawRoundRect(
            metaRect,
            5f,
            5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(148, 163, 184)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
        )
        val metaInnerMaxW = (contentWidth - 20f).coerceAtLeast(160f)
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Ref. Dev : $DOCUMENT_NUMBER • Versi : v${com.example.BuildConfig.VERSION_NAME} • $timestampStr",
            x = marginH + 10f,
            y = y + 13.5f,
            maxWidth = metaInnerMaxW,
            basePaint = metaTextPaint,
            initialFontSize = 8.0f,
            minFontSize = 5.8f
        )
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Penyusun : ${com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME} (${com.example.model.TteDocumentCategory.DEVELOPER_ROLE_TITLE}) • Peruntukan: Referensi Pemerintah/BPBD",
            x = marginH + 10f,
            y = y + 26.5f,
            maxWidth = metaInnerMaxW,
            basePaint = metaTextPaint,
            initialFontSize = 8.0f,
            minFontSize = 5.8f
        )
        y += 44f
        return y
    }

    private fun drawPageFooter(
        canvas: Canvas,
        pageWidth: Int,
        pageHeight: Int,
        marginH: Float,
        pageNumber: Int,
        footerPaint: Paint
    ) {
        val logoW = ReportExporter.drawFooterBpbdLogoOnly(
            canvas = canvas,
            pageHeight = pageHeight,
            margin = marginH
        )
        val textStartX = if (logoW > 0f) marginH + logoW + 8f else marginH
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.5f
        }
        val footerY = pageHeight - 24f
        canvas.drawLine(textStartX, footerY - 10f, pageWidth - marginH, footerY - 10f, linePaint)
        val rightLabel = "Halaman $pageNumber"
        val rightPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(footerPaint).apply {
                textAlign = Paint.Align.RIGHT
            }
        )
        val rightWidth = rightPaint.measureText(PdfTextAutoShrinkHelper.normalizePdfWordSpacing(rightLabel))
        val leftMaxW = (pageWidth - marginH - textStartX - rightWidth - 14f).coerceAtLeast(120f)
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Referensi SOP SIPAGAR KITA ($DOCUMENT_NUMBER) — Dokumen Pribadi Developer (ARSITEK SISTEM)",
            x = textStartX,
            y = footerY,
            maxWidth = leftMaxW,
            basePaint = footerPaint,
            initialFontSize = 7.6f,
            minFontSize = 5.6f
        )
        PdfTextAutoShrinkHelper.drawPdfText(canvas, rightLabel, pageWidth - marginH, footerY, rightPaint)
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
            .setLineSpacing(1.5f, 1.0f)
            .setIncludePad(false)
            .build()
    }

    /**
     * Mengekspor dan menyimpan file PDF SOP SIPAGAR KITA ke folder Downloads perangkat
     * serta membuka pratinjau / dialog bagikan PDF.
     */
    fun exportSopToPdf(
        context: Context,
        officerName: String = "Administrator Pusdalops-PB",
        officerNip: String = "ADMIN-TI-BPBD",
        preferDirectView: Boolean = true
    ): File? {
        return try {
            val pdfBytes = generateSopPdfBytes(
                context = context,
                officerName = officerName,
                officerNip = officerNip
            )
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val fileName = "SOP_SIPAGAR_KITA_BPBD_Mukomuko_$stamp.pdf"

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
                "PDF SOP SIPAGAR KITA berhasil disimpan di Downloads/SIPAGAR_KITA/$fileName",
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
                    putExtra(Intent.EXTRA_SUBJECT, DOCUMENT_TITLE)
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "$DOCUMENT_TITLE ($DOCUMENT_NUMBER) - Pusdalops-PB BPBD Kabupaten Mukomuko"
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching {
                    if (preferDirectView && viewIntent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(viewIntent)
                    } else {
                        val chooser = Intent.createChooser(shareIntent, "Buka / Bagikan PDF SOP SIPAGAR KITA").apply {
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
                "Gagal membuat PDF SOP: ${e.localizedMessage}",
                Toast.LENGTH_LONG
            ).show()
            null
        }
    }

    /**
     * Dialog Pratinjau Interaktif & Unduh PDF Dokumen SOP Lengkap (Bab 1 - Bab 5)
     * — HANYA dapat dibuka pada Sesi Login Administrator.
     */
    @Composable
    fun SopOperasionalPreviewDialog(
        officerName: String,
        officerNip: String,
        onDismiss: () -> Unit
    ) {
        val context = LocalContext.current
        val chapters = remember { buildOfficialSopChapters() }
        var selectedChapterIndex by remember { mutableStateOf(0) }

        com.example.ui.components.BalancedModalDialog(
            onDismissRequest = onDismiss,
            horizontalMargin = 10.dp,
            extraVerticalMargin = 8.dp,
            maxWidth = 640.dp
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("dialog_admin_sop_operasional_pdf_preview"),
                shape = RoundedCornerShape(18.dp),
                color = ComposeColor(0xFF0F172A),
                border = BorderStroke(1.5.dp, ComposeColor(0xFFF59E0B))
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
                                color = ComposeColor(0xFFD97706).copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, ComposeColor(0xFFFBBF24)),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = null,
                                        tint = ComposeColor(0xFFFBBF24),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "DOKUMEN SOP SIPAGAR KITA (BAB 1–5)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ComposeColor.White
                                )
                                Text(
                                    text = "$DOCUMENT_NUMBER • Dokumen Pribadi Developer (ARSITEK SISTEM)",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ComposeColor(0xFFFBBF24)
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("btn_close_admin_sop_dialog")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup Pratinjau SOP",
                                tint = ComposeColor(0xFFCBD5E1)
                            )
                        }
                    }

                    // Tab Filter Bab (Semua Bab / Bab 1..5)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ComposeColor(0xFF0F172A))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val tabLabels = listOf("Semua", "Bab 1", "Bab 2", "Bab 3", "Bab 4", "Bab 5")
                        tabLabels.forEachIndexed { idx, label ->
                            val isSelected = selectedChapterIndex == idx
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) ComposeColor(0xFFD97706) else ComposeColor(0xFF1E293B),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) ComposeColor(0xFFFBBF24) else ComposeColor(0xFF334155)
                                ),
                                onClick = { selectedChapterIndex = idx },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isSelected) ComposeColor.White else ComposeColor(0xFFCBD5E1),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = ComposeColor(0xFF334155))

                    // Isi Dokumen SOP
                    val displayedChapters = if (selectedChapterIndex == 0) {
                        chapters
                    } else {
                        listOfNotNull(chapters.getOrNull(selectedChapterIndex - 1))
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Banner Verifikasi Sesi Admin
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ComposeColor(0xFF14241B),
                            border = BorderStroke(1.dp, ComposeColor(0xFF22C55E).copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = ComposeColor(0xFF4ADE80),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Dokumen Referensi SOP Sistem oleh Developer (ARSITEK SISTEM) untuk Pemerintah Daerah / BPBD — terpisah dari SK/Tata Naskah Dinas internal BPBD.",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ComposeColor(0xFFBBF7D0),
                                    lineHeight = 14.sp
                                )
                            }
                        }

                        displayedChapters.forEach { chapter ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ComposeColor(0xFF1E293B),
                                border = BorderStroke(1.dp, ComposeColor(0xFF334155)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ComposeColor(chapter.accentHex),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "${chapter.chapterNumber}: ${chapter.chapterTitle}",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ComposeColor.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                        )
                                    }

                                    chapter.sections.forEach { sec ->
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = ComposeColor(0xFF0F172A),
                                            border = BorderStroke(1.dp, ComposeColor(0xFF334155).copy(alpha = 0.8f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = "${sec.code}  ${sec.title}",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = ComposeColor(0xFFFBBF24)
                                                )
                                                Text(
                                                    text = sec.summary,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = ComposeColor(0xFFE2E8F0),
                                                    lineHeight = 15.sp
                                                )
                                                sec.details.forEach { line ->
                                                    Text(
                                                        text = line,
                                                        fontSize = 10.2.sp,
                                                        color = ComposeColor(0xFFCBD5E1),
                                                        lineHeight = 14.8.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = ComposeColor(0xFF334155))

                    val sopScope = androidx.compose.runtime.rememberCoroutineScope()
                    val sopCanRequestTte = androidx.compose.runtime.remember(context) {
                        val authMgr = com.example.data.local.OfficerAuthManager(context)
                        val rawRole = authMgr.getRawStoredRoleFromPrefs().ifBlank { authMgr.getOfficerRole() }
                        authMgr.isOfficerLoggedIn() &&
                            com.example.security.UserRole.canRequestTteForDocument(
                                role = rawRole,
                                category = com.example.model.TteDocumentCategory.SOP_OPERASIONAL,
                                isAdminSessionActive = authMgr.isAdministratorSessionActive(),
                                isMasterAdminLoggedIn = authMgr.isAdminLoggedIn()
                            )
                    }
                    val sopDialogTteSpec = com.example.model.TteDocumentDraftSpec(
                        documentKey = com.example.model.TteDocumentCategory.buildStableKey(
                            com.example.model.TteDocumentCategory.SOP_OPERASIONAL,
                            "BPBD_MUKOMUKO_V1"
                        ),
                        category = com.example.model.TteDocumentCategory.SOP_OPERASIONAL,
                        nomorSurat = DOCUMENT_NUMBER,
                        docTitle = "Referensi SOP Sistem SIPAGAR KITA (Dev)",
                        perihal = "Dokumen Referensi Teknis SOP Penggunaan & Pemeliharaan Sistem dari Arsitek Sistem untuk Pemerintah/BPBD",
                        pengirimTujuan = "Dari: ARSITEK SISTEM (Pengembang Mandiri) • Kepada: Pemerintah Daerah / BPBD",
                        isDeveloperPersonalDocument = true,
                        generateDraftPdfFile = {
                            val bytes = generateSopPdfBytes(
                                context = context,
                                officerName = officerName.ifBlank { com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME },
                                officerNip = officerNip.ifBlank { "DEV-ARSITEK-SISTEM" }
                            )
                            com.example.model.TteDocumentCategory.writeDraftPdfBytesToTempFile(
                                context = context,
                                safeFileName = "Draft_SOP_Operasional_SIPAGAR_KITA.pdf",
                                pdfBytes = bytes
                            )
                        }
                    )

                    // Bar Pengajuan TTE QR Pejabat untuk Dokumen SOP Operasional
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ComposeColor(0xFF1E293B))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        com.example.ui.components.UniversalTteActionBar(
                            spec = sopDialogTteSpec,
                            darkSurface = true,
                            compact = true
                        )
                    }

                    // Tombol Aksi Unduh & Bagikan PDF Resmi (+ Auto-Ajukan TTE 1-Klik)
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
                                exportSopToPdf(
                                    context = context,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    preferDirectView = true
                                )
                                if (sopCanRequestTte) {
                                    sopScope.launch {
                                        com.example.ui.components.autoSubmitTteSpecIfNeeded(context, sopDialogTteSpec)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ComposeColor(0xFFD97706)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("btn_export_download_sop_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "Unduh PDF SOP",
                                tint = ComposeColor.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (sopCanRequestTte) "Unduh PDF SOP + Ajukan TTE" else "Unduh PDF SOP",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ComposeColor.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                exportSopToPdf(
                                    context = context,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    preferDirectView = false
                                )
                                if (sopCanRequestTte) {
                                    sopScope.launch {
                                        com.example.ui.components.autoSubmitTteSpecIfNeeded(context, sopDialogTteSpec)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ComposeColor(0xFFFBBF24)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.height(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Bagikan PDF SOP",
                                tint = ComposeColor(0xFFFBBF24),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (sopCanRequestTte) "Bagikan + TTE" else "Bagikan PDF",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ComposeColor(0xFFFDE68A)
                            )
                        }
                    }
                }
            }
        }
    }
}
