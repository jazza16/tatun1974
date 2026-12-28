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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Public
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generator & Pratinjau PDF Dokumen ke-4 (Dokumen Pribadi Developer / Inisiatif Mandiri):
 * "PROPOSAL PENAWARAN KERJA SAMA MANDIRI & REPLIKASI SISTEM SIPAGAR KITA"
 *
 * Merupakan dokumen penawaran kerja sama independen dari Pengembang Mandiri (ARSITEK SISTEM)
 * kepada Pemerintah Daerah / BPBD tujuan untuk adopsi White-Label & kedaulatan cloud SPBE,
 * terpisah secara tegas dari tata naskah dinas internal BPBD Kabupaten Mukomuko.
 */
object RegionalReplicationNotePdfExporter {

    const val DOCUMENT_TITLE =
        "PROPOSAL PENAWARAN KERJA SAMA MANDIRI & REPLIKASI SISTEM SIPAGAR KITA"
    const val DOCUMENT_SUBTITLE =
        "Penawaran Resmi Pengembang Mandiri (ARSITEK SISTEM) kepada Pemerintah Daerah / BPBD Tujuan"
    const val DOCUMENT_NUMBER = "DEV-ARST/PROP-004/KERJASAMA/XII/2026"

    data class NoteSubSection(
        val code: String,
        val title: String,
        val summary: String,
        val points: List<String>
    )

    data class NoteChapter(
        val chapterNumber: String,
        val chapterTitle: String,
        val shortTabLabel: String,
        val accentHex: Int,
        val sections: List<NoteSubSection>
    )

    fun buildReplicationNoteChapters(): List<NoteChapter> = listOf(
        // =========================================================================================
        // BAB 1: RINGKASAN EKSEKUTIF & KELAYAKAN ARSITEKTUR
        // =========================================================================================
        NoteChapter(
            chapterNumber = "BAB 1",
            chapterTitle = "SURAT PENGANTAR PROPOSAL, TUJUAN KERJA SAMA & KELAYAKAN ADOPSI",
            shortTabLabel = "Bab 1",
            accentHex = 0xFF0F766E.toInt(),
            sections = listOf(
                NoteSubSection(
                    code = "1.1",
                    title = "Maksud Proposal Penawaran Kerja Sama Mandiri",
                    summary = "Kepada Yth. Kepala Daerah & Kepala Pelaksana BPBD Tujuan: Proposal ini merupakan penawaran kerja sama independen dari Pengembang Mandiri (ARSITEK SISTEM) untuk mengadopsi arsitektur SIPAGAR KITA secara sah, berdaulat data, dan siap pakai.",
                    points = listOf(
                        "1. Dokumen ini BUKAN surat dinas instansi tertentu, melainkan Proposal Penawaran Kerja Sama Mandiri dari arsitek/pengembang sistem (HITATUN ARAZAK) guna membantu BPBD Kabupaten/Kota lain membangun pusat komando & peringatan dini digital tanpa harus meriset dari nol.",
                        "2. Alur bisnis hulu-ke-hilir SIPAGAR KITA (Ruang Publik & Peringatan Dini BMKG -> Pelaporan Warga & SOS -> Manajemen Posko & Logistik FEFO -> JITUPASNA/DALA -> Tata Naskah Dinas E-Office & TTE QR -> Repositori Hukum Kebencanaan) merupakan standar operasional universal BPBD sesuai UU No. 24 Tahun 2007 dan Perka BNPB No. 15 Tahun 2012.",
                        "3. Ketertarikan daerah lain membuktikan komposisi modul SIPAGAR KITA tepat sasaran untuk menyatukan layanan keselamatan warga (pra-bencana & darurat) serta tata kelola SPBE instansi dalam satu ekosistem Android Native."
                    )
                ),
                NoteSubSection(
                    code = "1.2",
                    title = "Mengapa Tidak Cukup Sekadar Mengganti Nama & Semboyan",
                    summary = "Pada versi v${BuildConfig.VERSION_NAME}, terdapat lebih dari 170 berkas kode dan sumber daya yang masih terikat langsung pada identitas, koordinat, serta regulasi Kabupaten Mukomuko.",
                    points = listOf(
                        "1. Apabila hanya Nama Aplikasi dan Semboyan yang diubah tanpa mengganti lapisan data di belakangnya, sistem akan menampilkan prakiraan cuaca kecamatan Mukomuko, jarak gempa terhadap Kota Mukomuko, titik shelter Mukomuko, hingga Perda RTRW Mukomuko di daerah pemesan.",
                        "2. Oleh karena itu, prinsip adopsi yang benar dan profesional adalah: REPLIKASI KERANGKA SISTEMNYA, namun MANDIRIKAN DATA WILAYAH, DASAR HUKUM DAERAH, DAN INFRASTRUKTUR CLOUD-NYA."
                    )
                ),
                NoteSubSection(
                    code = "1.3",
                    title = "Latar Empiris Inovasi Mukomuko: Risiko Tinggi (IRBI 164,32), Keterbatasan Sarpras & Solusi Mobile",
                    summary = "Relevansi tinggi bagi banyak BPBD Kabupaten/Kota se-Indonesia yang menghadapi tantangan geografis serta keterbatasan sarpras fisik yang serupa:",
                    points = listOf(
                        "• Bentang Wilayah Luas dengan Risiko Multibahaya Tinggi: Berdasarkan Dokumen KRB Kabupaten Mukomuko 2026–2030, Kabupaten Mukomuko memiliki skor IRBI 164,32 (Kelas Risiko TINGGI) dengan 205.602 jiwa penduduk terpapar di 15 kecamatan (151 desa/kelurahan) dan potensi kerugian multibahaya mencapai Rp 6,74 Triliun.",
                        "• Realitas Keterbatasan Sarana & Prasarana (Sarpras) BPBD Mukomuko: Di tengah ancaman tersebut, Indeks Kapasitas Daerah (IKD) masih berada di angka 0,29 (Kategori RENDAH)—mulai dari terbatasnya sensor peringatan dini (EWS) di lapangan, keterbatasan armada dan alat komunikasi jarak jauh, hingga keterbatasan jangkauan pantau simultan dari pesisir Samudra Hindia sampai perbukitan TNKS.",
                        "• Solusi Inovatif Tanpa Beban Pengadaan Alat Mahal: SIPAGAR KITA menjawab keterbatasan sarpras tersebut dengan mengubah ponsel Android yang sudah ada di genggaman setiap petugas dan warga menjadi jaringan sensor pelaporan bergeotag GPS, penerima alarm peringatan dini 24 jam, dan pusat komando bergerak (mobile command center)."
                    )
                )
            )
        ),

        // =========================================================================================
        // BAB 2: PEMETAAN KOMPONEN UNIVERSAL VS SPESIFIK DAERAH
        // =========================================================================================
        NoteChapter(
            chapterNumber = "BAB 2",
            chapterTitle = "INVENTARISASI KOMPONEN UNIVERSAL VS SPESIFIK DAERAH",
            shortTabLabel = "Bab 2",
            accentHex = 0xFF1D4ED8.toInt(),
            sections = listOf(
                NoteSubSection(
                    code = "2.1",
                    title = "Komponen Universal (Langsung Pakai Tanpa Ubah Alur)",
                    summary = "Sekitar 80–85% logika aplikasi bersifat generik dan berlaku di seluruh Indonesia:",
                    points = listOf(
                        "• Antarmuka Two-Tier (Ruang Publik 3-Zona tanpa login vs Ruang Kerja Petugas berbasis 8 Role RBAC & Google Sign-In) lengkap dengan In-App SOP Kontekstual di setiap layar.",
                        "• Mesin pelaporan warga offline-first (Room SQLite + antrean sinkronisasi otomatis + kamera watermark GPS), tombol SOS tahan 3 detik, Validasi Anti-HOAX Metode Pembuktian Terbalik (Cross-Check Kades/Lurah/Camat + blokir hash SHA-256), serta Validasi Keras Proof of Work TRC.",
                        "• Modul Simulasi & Kuis Kesiapsiagaan Interaktif Masyarakat (100% Offline) untuk 3 jalur peran (Masyarakat Umum, Pelajar/SPAB, Perangkat Desa/Destana), 36 Notifikasi Edukasi Kesiapsiagaan Acak (prinsip 'Early Warning harus menghasilkan Early Action') plus Panel Cloud Pusdalops, pengaturan Anti-Spam Triase Kuning & Oranye (kondisional jeda 2 jam fokus Nowcasting BMKG & Anomali Hidrometeorologi), serta Synthesizer Audio Sirine Darurat Autentik (Wail/Yelp + pengumuman suara Bahasa Indonesia offline).",
                        "• Manajemen Posko & Logistik FEFO ber-Scan Cepat e-KTP/NIK Terkunci Anti-Kecurangan (Wajib Scan — Non-Manual, ML Kit Play Services OCR ringan tanpa menyimpan foto KTP sesuai UU PDP No. 27/2022, jalur siap-API PKS Disdukcapil, Pengaman KTP Luar Daerah UU 24/2007, stempel audit Stock Opname), modul DaLA/JITUPASNA, Relawan Device Binding, serta arsitektur siap-API prediksi AI GEOMIMO BRIN untuk Karhutla.",
                        "• Skema Khusus SKPDB (Perka BNPB No. 3/2016) — Panel 2B Posko Utama & Staf Komando, generator PDF Keputusan Kepala Daerah Aktivasi SKPDB ber-Kop Lambang Negara Garuda Pancasila (Permendagri No. 1/2023) plus Upload SK Resmi Setda tersinkron Cloud, Sirene Peringatan Dini Four-Eyes Principle, E-Office tata naskah dinas, TTE Internal QR (Slide ON/OFF Kolom Kiri & verifikasi publik bermasking NIP), Bagikan WA (JPG Resolusi Tinggi), Rollover Arsip Bulanan + Cover Audit, serta Akun Demo Bersama BPBD (Sandbox Terisolasi).",
                        "• Ekosistem Komando TRC Lengkap (6 Klaster Induk, Tab 0–22+ & Tab 5 Posko • Room v43): Komunikasi Mesh Offline TRC via Google Nearby Connections (Fix Error 8032 & auto-relay Firestore) lengkap dengan Mesh Chat TRC MVP (tab Chat channel GENERAL, multi-hop maks 5 hop, balas/salin, badge unread, audit log & retensi 30 hari), Inventaris Aset TRC ber-QR/GPS, Surveilans Kesehatan & Psikososial Posko (WASPADA_KLB & rujukan IGD), Kapasitas Shelter Real-Time, Koordinasi Klaster OPD RBAC, Rehabilitasi & Stimulan Rumah Pasca-DALA, Manajemen Donasi CSR ber-Kwitansi TTE QR Petugas Login, Portal Transparansi Publik Non-PII (UU PDP), Telemetri EWS IoT, Overlay GeoJSON KRB, Pemeliharaan Alat Berat BPBD, & Routing Evakuasi Dinamis.",
                        "• Modul Operasional Darurat & Ketangguhan (v2.1.1–v2.1.2): Dapur Umum & WASH Posko Standar Sphere/Perka BNPB (Tab 16 • guard Demo/Sandbox & input porsi cepat), Cetak PDF/TTE QR Form Kaji Cepat Ketua TRC, Siklus Waktu Resmi Status Keadaan Darurat (Room v25 di Tab 0 SKPDB), RFL/PHK & Antemortem DVI aman UU PDP (Tab 17), Realisasi Anggaran BTT & DSP dengan pemisahan SPJ (Tab 18 • dikecualikan dari Laporan Harian), Huntara & Perlindungan Rentan GEDSI/Disabilitas/GBV/CFS anonim (Tab 19), Evakuasi Ternak & Aset Mata Pencaharian (Tab 20), Destana 20 Indikator/KSB/SPAB (Tab 21), Daftar Prioritas Evakuasi Warga Rentan Pra-Bencana bermasking UU PDP 27/2022 (Tab 22 • Room v31), Koneksi Otomatis Lintas Modul ke Laporan Harian Pusdalops (CrossModuleOpsAggregator), serta aturan keamanan Firestore produksi yang telah diterapkan (deploy).",
                        "• Literasi regulasi nasional (UU 24/2007, UU PDP No. 27/2022, UU 43/2009 Kearsipan, UU ITE & PP 71/2019, Perpres 95/2018 SPBE, Perka BNPB No. 3/2016 SKPDB, Peraturan ANRI No. 4 & 5/2021, Permendagri No. 1/2023, Permendagri No. 83/2022 & Peraturan BNPB No. 7/2020)."
                    )
                ),
                NoteSubSection(
                    code = "2.2",
                    title = "Komponen Wajib Disesuaikan per Kabupaten/Kota Pemesan",
                    summary = "Seluruh elemen berikut wajib diganti mengikuti kondisi geografis, hukum, dan organisasi daerah masing-masing:",
                    points = listOf(
                        "1. Data Wilayah, BMKG & Kode NIK Kemendagri: Daftar seluruh kecamatan/kelurahan, kode wilayah ADM4 BMKG, kode 6-digit wilayah NIK Kemendagri (provinsi + kab/kota + daftar kecamatan, menggantikan 170601–170615 milik Mukomuko), koordinat lat/lon pusat pemerintahan untuk jarak gempa, serta sakelar fitur pesisir/pasang surut untuk kabupaten daratan.",
                        "2. Titik Evakuasi, Sensor EWS & Peta Bahaya: Daftar resmi TEA/TES/Shelter pengungsian, koordinat posko tetap, simpul rute evakuasi dinamis daerah, titik sensor EWS IoT lokal, serta lapisan peta rawan bencana (GeoJSON/KRB) kabupaten/kota terkait.",
                        "3. Trilogi Kebijakan & Regulasi Lokal: Dokumen KRB daerah, RPB daerah (termasuk kode nomenklatur program daerah), Perda RTRW, serta Perbup/Perwali Tata Naskah Dinas lokal (menggantikan Perbup Mukomuko No. 16 Tahun 2024) dan materi edukasi lokal melalui Panel Cloud Pusdalops.",
                        "4. Identitas Instansi & Birokrasi: Nama aplikasi & semboyan baru, logo Pemda/BPBD, kop surat PDF E-Office, nama Kepala Daerah & Wakil Kepala Daerah, format nomor surat instansi/SKPDB, nomor darurat lokal (selain 112/117), serta daftar awal ASN/pejabat penandatangan TTE."
                    )
                )
            )
        ),

        // =========================================================================================
        // BAB 3: ARSITEKTUR WHITE-LABEL (KONFIGURASI REGIONAL TERPUSAT)
        // =========================================================================================
        NoteChapter(
            chapterNumber = "BAB 3",
            chapterTitle = "CETAK BIRU WHITE-LABEL (KONFIGURASI REGIONAL TERPUSAT)",
            shortTabLabel = "Bab 3",
            accentHex = 0xFF7C3AED.toInt(),
            sections = listOf(
                NoteSubSection(
                    code = "3.1",
                    title = "Ekstraksi Profil Daerah (RegionalConfig)",
                    summary = "Agar tidak perlu membangun ulang aplikasi dari nol setiap ada permintaan daerah lain, kode sumber dirapikan dengan memisahkan konfigurasi dari logika utama:",
                    points = listOf(
                        "1. Satu objek konfigurasi pusat (RegionalConfig) yang memuat: namaPemda, namaBpbd, kodeBpbdSingkat, namaAplikasi, semboyan, centerLatLon, hasCoastalTsunamiRisk, kodeBmkgDefault, nikRegionPrefix (mis. 1706 untuk Mukomuko) & peta kode kecamatan NIK, hotlineDarurat, dan formatKopSurat.",
                        "2. Katalog wilayah dinamis (RegionDistrictCatalog) dan katalog regulasi daerah (RegionalLegalCatalog) dibaca dari berkas JSON/aset terstruktur per daerah, bukan ditulis langsung (hardcoded) di komponen UI."
                    )
                ),
                NoteSubSection(
                    code = "3.2",
                    title = "Penyesuaian Fitur Berbasis Karakteristik Geografis",
                    summary = "Tidak semua kabupaten/kota memiliki ancaman bencana yang identik dengan Kabupaten Mukomuko:",
                    points = listOf(
                        "• Wilayah Pesisir/Kepulauan: Mengaktifkan modul Pasang Surut, Peringatan Tsunami BMKG, dan Panduan Evakuasi 20-20-20.",
                        "• Wilayah Pegunungan/Daratan Non-Pantai: Menonaktifkan panel maritim/pasang surut secara bersih melalui flag konfigurasi agar fokus pada banjir bandang, tanah longsor, cuaca ekstrem, gunung api, atau karhutla.",
                        "• Otomatisasi Identitas Build: Memisahkan applicationId (mis. id.go.<pemda>.bpbd.sipagar) serta paket ikon & tema warna instansi melalui konfigurasi build."
                    )
                ),
                NoteSubSection(
                    code = "3.3",
                    title = "Pemisahan Tegas Kepentingan Developer (Dev) vs Dinas (BPBD)",
                    summary = "Proposal ini membedakan secara jelas batas kewenangan Pengembang Mandiri (Dev) dan Instansi Pemerintah / BPBD:",
                    points = listOf(
                        "• Posisi & Kepentingan Pengembang Mandiri (ARSITEK SISTEM): Bertindak sebagai pemrakarsa teknis independen penyedia cetak biru arsitektur, adaptasi kode White-Label (RegionalConfig), pendampingan instalasi cloud, serta alih pengetahuan—bukan bertindak atas nama tata usaha dinas BPBD Mukomuko (kode referensi DEV-ARST, tanpa NIP ASN dinas).",
                        "• Posisi & Kedaulatan Dinas (Pemerintah Daerah / BPBD Tujuan): Memegang penuh 100% kendali operasional, akun Firebase/Google Cloud, akun Play Console, keystore .jks, otoritas penetapan SK/Perbup/SKPDB, serta pejabat penandatangan TTE naskah dinas resmi instansi."
                    )
                )
            )
        ),

        // =========================================================================================
        // BAB 4: KEDAULATAN DATA, CLOUD TERPISAH & KEAMANAN HUKUM
        // =========================================================================================
        NoteChapter(
            chapterNumber = "BAB 4",
            chapterTitle = "KEDAULATAN DATA, INFRASTRUKTUR CLOUD MANDIRI & TATA KELOLA SPBE",
            shortTabLabel = "Bab 4",
            accentHex = 0xFFB45309.toInt(),
            sections = listOf(
                NoteSubSection(
                    code = "4.1",
                    title = "Rekomendasi Keras: 1 Aplikasi Mandiri per BPBD (Dedicated Cloud)",
                    summary = "Hindari menggabungkan beberapa Pemerintah Daerah ke dalam satu server Firebase/Firestore bersama kecuali ada konsorsium resmi tingkat Provinsi/Nasional:",
                    points = listOf(
                        "1. Kedaulatan & Kepatuhan Hukum: Laporan bencana warga, data NIK pengungsi (DALA), stok gudang logistik, dan dokumen E-Office/TTE adalah arsip negara daerah. Berdasarkan UU PDP No. 27/2022 dan aturan SPBE, setiap Pemda bertanggung jawab atas proyek Firebase & akun Google Cloud miliknya sendiri.",
                        "2. Kemandirian Audit & Pembiayaan: Biaya kuota cloud (Firestore/Storage), pengelolaan Test Users / OAuth Consent Screen Google, serta jejak audit inspektorat tiap daerah berdiri sendiri dan tidak membebani BPBD Kabupaten Mukomuko.",
                        "3. Kepercayaan & Kepemilikan Instansi: Kepala Daerah dan Kepala Pelaksana BPBD pemesan jauh lebih nyaman meresmikan dan mendanai pemeliharaan sistem apabila aplikasi tampil dengan nama, logo, domain privasi (.go.id), dan server resmi instansi mereka sendiri."
                    )
                ),
                NoteSubSection(
                    code = "4.2",
                    title = "Hal Wajib Disiapkan Pemerintah Daerah Pemesan",
                    summary = "Checklist prasyarat non-koding yang harus disediakan oleh tim TI/BPBD daerah pengadopsi:",
                    points = listOf(
                        "• Akun Google/Firebase instansi resmi untuk membuat Project Firebase + google-services.json + Firestore Rules.",
                        "• Keystore penandatangan APK (.jks) yang dikelola mandiri oleh admin TI daerah setempat.",
                        "• Tautan Kebijakan Privasi resmi di domain pemerintah daerah (*.go.id) serta akun Google Play Console pemerintah bila ingin tayang di Play Store."
                    )
                )
            )
        ),

        // =========================================================================================
        // BAB 5: SKEMA PENAWARAN KERJA SAMA MANDIRI & ROADMAP IMPLEMENTASI (6 TAHAP)
        // =========================================================================================
        NoteChapter(
            chapterNumber = "BAB 5",
            chapterTitle = "SKEMA PENAWARAN KERJA SAMA MANDIRI & ROADMAP IMPLEMENTASI (6 TAHAP)",
            shortTabLabel = "Bab 5",
            accentHex = 0xFF15803D.toInt(),
            sections = listOf(
                NoteSubSection(
                    code = "5.1",
                    title = "Bentuk Kerja Sama Mandiri & Tahapan Eksekusi Terstruktur",
                    summary = "Skema kerja sama dirancang fleksibel (Pendampingan Adopsi Teknis, Kustomisasi White-Label Wilayah, & Alih Pengetahuan Admin IT) dengan 6 tahapan terukur tanpa mengganggu sistem acuan:",
                    points = listOf(
                        "Tahap 1 — Penjajakan & Kesepakatan Kerja Sama Mandiri: Penelaahan proposal oleh Pimpinan Daerah/BPBD tujuan dan penandatanganan perjanjian kerja sama mandiri/teknis dengan pengembang (ARSITEK SISTEM) beserta klausul atribusi inovasi.",
                        "Tahap 2 — Pengumpulan Paket Data Daerah: Pengisian lembar isian data oleh BPBD pemesan (daftar kecamatan + kode BMKG, shelter, KRB/RPB/RTRW, logo, daftar ASN awal, nomor darurat).",
                        "Tahap 3 — Refaktorisasi White-Label & Penyesuaian RegionalConfig: Pemisahan variabel daerah acuan ke modul konfigurasi pusat sehingga profil Daerah Tujuan berjalan dengan identitas, koordinat, dan regulasi lokal masing-masing.",
                        "Tahap 4 — Provisioning Cloud Mandiri: Penyiapan project Firebase milik Pemda tujuan, Firestore Security Rules, OAuth Client ID (SHA-1 keystore baru), dan bucket penyimpanan berdaulat penuh.",
                        "Tahap 5 — Uji Coba Lapangan (UAT): Pengujian awal & studi tiru langsung dapat menggunakan Akun Demo Bersama (Mode Sandbox Terisolasi + bypass Geofence lokal untuk uji Lapor–Tanggap), dilanjutkan UAT end-to-end pada cloud mandiri BPBD pemesan memakai Mode Latihan Sandbox sebelum operasional nyata.",
                        "Tahap 6 — Serah Terima, Pelatihan Admin & Pendampingan Rilis: Penyerahan paket konfigurasi daerah, panduan backup database, serta pelatihan operator Pusdalops dan Admin IT daerah tujuan."
                    )
                )
            )
        ),

        // =========================================================================================
        // BAB 6: PENUTUP PROPOSAL, KOMITMEN PENGABDIAN & KONTAK PENGEMBANG MANDIRI
        // =========================================================================================
        NoteChapter(
            chapterNumber = "BAB 6",
            chapterTitle = "PENUTUP PROPOSAL, NILAI TAMBAH & KONTAK PENGEMBANG MANDIRI",
            shortTabLabel = "Bab 6",
            accentHex = 0xFF0F172A.toInt(),
            sections = listOf(
                NoteSubSection(
                    code = "6.1",
                    title = "Undangan Kerja Sama Resmi & Filosofi Kemandirian Teknologi (Zero APBD)",
                    summary = "Melalui proposal mandiri ini, Pengembang membuka pintu kolaborasi profesional bagi Pemerintah Daerah dan BPBD se-Indonesia yang membutuhkan lompatan digitalisasi kebencanaan siap guna:",
                    points = listOf(
                        "1. Kekuatan utama SIPAGAR KITA adalah kesatuan arsitektur hulu-ke-hilir yang patuh terhadap UU Penanggulangan Bencana, kearsipan digital ANRI, UU PDP, serta standar SPBE.",
                        "2. Menjaga Kabupaten Mukomuko sebagai implementasi acuan awal (reference implementation) membuktikan keandalan sistem di wilayah berisiko tinggi (IRBI 164,32), sekaligus menjadi pijakan kolaborasi adopsi yang sah di daerah lain.",
                        "3. Pernyataan Pengembang & Prinsip Etis Pengabdian (Zero APBD): Pengembang menyatakan dan meyakini SIPAGAR KITA sebagai pionir Aplikasi Rujukan informasi kebencanaan, pelaporan, dan komando daerah bersifat Dual-Entry (bagi masyarakat, petugas, dan pemangku kebijakan) yang berani melampaui capaian aplikasi kebencanaan yang hanya berfokus pada satu aspek penilaian dan capaian tertentu. Aplikasi ini lahir dari ketulusan dan kemandirian untuk menjawab keterbatasan sarpras dengan inovasi teknologi—hadir sebagai perisai yang memperkuat pengabdian ASN dan melindungi keselamatan masyarakat.",
                        "4. Kontak Resmi Pemrakarsa / Pengembang Mandiri (ARSITEK SISTEM): HITATUN ARAZAK • Email: jazzakallah@gmail.com • GitHub/IG: @takajuikgue / tathoenz_arazak."
                    )
                )
            )
        )
    )

    fun generateNotePdfBytes(
        context: Context,
        officerName: String = com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME,
        officerNip: String = "DEV-ARSITEK-SISTEM"
    ): ByteArray {
        val chapters = buildReplicationNoteChapters()
        val displayOfficerName = officerName.ifBlank { com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME }
        val displayOfficerNip = officerNip.ifBlank { "DEV-ARSITEK-SISTEM" }
        val timestampStr = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).format(Date())

        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        if (!isRobolectric) {
            val pdfDocument = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val marginH = 38f
        val marginTop = 36f
        val marginBottom = 46f
        val contentWidth = pageWidth - (marginH * 2f)

        val titlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 11.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        val subHeaderPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 10.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        val boldBodyPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 9.0f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        val bodyPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8.9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
        )
        val footerPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 7.6f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
        )

        var pageNumber = 1
        var currentPage = pdfDocument.startPage(
            PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        )
        var canvas = currentPage.canvas
        var cursorY = drawFirstPageHeader(
            canvas = canvas,
            pageWidth = pageWidth,
            marginH = marginH,
            topY = marginTop,
            timestampStr = timestampStr,
            officerName = displayOfficerName,
            officerNip = displayOfficerNip
        )

        fun ensureSpace(requiredHeight: Float) {
            if (cursorY + requiredHeight > pageHeight - marginBottom) {
                drawPageFooter(canvas, pageWidth, pageHeight, marginH, pageNumber, footerPaint)
                pdfDocument.finishPage(currentPage)
                pageNumber++
                currentPage = pdfDocument.startPage(
                    PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                )
                canvas = currentPage.canvas
                cursorY = marginTop + 10f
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
                    textSize = 9.5f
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
                initialFontSize = 9.5f,
                minFontSize = 6.8f
            )
            cursorY += 30f

            for (sec in chapter.sections) {
                val secTitleLayout = buildStaticLayout(
                    text = "${sec.code}  ${sec.title}",
                    paint = subHeaderPaint,
                    width = contentWidth.toInt()
                )
                ensureSpace(secTitleLayout.height + 16f)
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

                for (point in sec.points) {
                    val pointLayout = buildStaticLayout(
                        text = point,
                        paint = bodyPaint,
                        width = (contentWidth - 10f).toInt()
                    )
                    ensureSpace(pointLayout.height + 5f)
                    canvas.save()
                    canvas.translate(marginH + 8f, cursorY)
                    pointLayout.draw(canvas)
                    canvas.restore()
                    cursorY += pointLayout.height + 4f
                }
                cursorY += 6f
            }
            cursorY += 5f
        }

        // Kotak Catatan Penutup Proposal Mandiri & Blok TTE ARSITEK SISTEM
        val closingHeader = "PENUTUP PROPOSAL PENAWARAN KERJA SAMA MANDIRI — SIPAGAR KITA v${BuildConfig.VERSION_NAME}"
        val closingBody = "Dokumen ini disusun secara pribadi dan independen oleh Pengembang Mandiri (ARSITEK SISTEM) sebagai Proposal Penawaran Kerja Sama Mandiri kepada Pemerintah Daerah / BPBD yang berminat melakukan replikasi sistem SIPAGAR KITA secara berdaulat data (bukan naskah dinas BPBD)."
        val closingBodyLayout = buildStaticLayout(
            text = closingBody,
            paint = bodyPaint,
            width = (contentWidth - 16f).toInt()
        )
        val approvedPropTte = try {
            val repo = com.example.data.repository.TteApprovalRepository.getInstance(context)
            val canonicalKey = com.example.model.TteDocumentCategory.buildStableKey(
                com.example.model.TteDocumentCategory.PROPOSAL_KERJASAMA_DEV,
                "PROPOSAL_KERJASAMA_MANDIRI_SIPAGAR"
            )
            repo.allRequests.value.firstOrNull { rec ->
                rec.isApproved &&
                    rec.docId.isNotBlank() &&
                    (rec.mailId.equals(canonicalKey, ignoreCase = true) ||
                        rec.mailType.equals(com.example.model.TteDocumentCategory.PROPOSAL_KERJASAMA_DEV, ignoreCase = true))
            }
        } catch (_: Exception) {
            null
        }
        val sigBoxH = 112f
        val closingBoxH = closingBodyLayout.height + 30f
        ensureSpace(closingBoxH + sigBoxH + 26f)
        cursorY += 6f
        val closingRect = RectF(marginH, cursorY, pageWidth - marginH, cursorY + closingBoxH)
        canvas.drawRoundRect(
            closingRect,
            6f,
            6f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(240, 253, 250) }
        )
        canvas.drawRoundRect(
            closingRect,
            6f,
            6f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(13, 148, 136)
                style = Paint.Style.STROKE
                strokeWidth = 1.0f
            }
        )
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = closingHeader,
            x = marginH + 8f,
            y = cursorY + 14f,
            maxWidth = contentWidth - 16f,
            basePaint = titlePaint,
            initialFontSize = 9.2f,
            minFontSize = 6.8f
        )
        canvas.save()
        canvas.translate(marginH + 8f, cursorY + 20f)
        closingBodyLayout.draw(canvas)
        canvas.restore()
        cursorY += closingBoxH + 12f

        val boxLeft = RectF(marginH, cursorY, marginH + (contentWidth * 0.48f), cursorY + sigBoxH)
        val boxRight = RectF(marginH + (contentWidth * 0.52f), cursorY, pageWidth - marginH, cursorY + sigBoxH)
        val boxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        canvas.drawRoundRect(boxLeft, 4f, 4f, boxBorder)
        canvas.drawRoundRect(boxRight, 4f, 4f, boxBorder)

        val leftInnerMaxW = (boxLeft.width() - 16f).coerceAtLeast(80f)
        val rightInnerMaxW = (boxRight.width() - 16f).coerceAtLeast(80f)
        PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Pemisahan Kepentingan Dev vs Dinas:", boxLeft.left + 8f, boxLeft.top + 14f, leftInnerMaxW, boldBodyPaint, 8.6f, 6.2f)
        PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Status: Proposal Kerja Sama Mandiri (Non-Dinas)", boxLeft.left + 8f, boxLeft.top + 28f, leftInnerMaxW, bodyPaint, 8.2f, 6.0f)
        PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Tujuan: Pemerintah Daerah / BPBD Mitra", boxLeft.left + 8f, boxLeft.top + 41f, leftInnerMaxW, bodyPaint, 8.2f, 6.0f)
        PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Kontak: jazzakallah@gmail.com • @takajuikgue", boxLeft.left + 8f, boxLeft.bottom - 10f, leftInnerMaxW, bodyPaint, 7.8f, 6.0f)

        val rightCenterX = boxRight.centerX()
        val centeredBoldPaint = Paint(boldBodyPaint).apply { textAlign = Paint.Align.CENTER }
        val centeredBodyPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER }
        val propSigState = ReportExporter.resolveDeveloperDocumentSignatureBoxState(
            approvedTte = approvedPropTte
        )
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas,
            propSigState.headerText,
            rightCenterX,
            boxRight.top + 13f,
            rightInnerMaxW,
            centeredBoldPaint,
            8.2f,
            6.0f
        )
        val propSlotTop = boxRight.top + 18f
        val propSlotBottom = boxRight.top + 84f
        val propSignAnchor = TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
            slotTag = TteSignaturePlacementStandard.SLOT_RIGHT_PANEL,
            pageIndex = (pageNumber - 1).coerceAtLeast(0),
            centerXPt = rightCenterX,
            topPt = propSlotTop,
            bottomPt = propSlotBottom,
            maxWidthPt = rightInnerMaxW,
            preferredQrSizePt = 54f
        )
        propSigState.approvedTte?.let { tte ->
            TteSignaturePlacementStandard.drawQrCenteredInBounds(
                canvas = canvas,
                centerXPt = rightCenterX,
                topPt = propSlotTop,
                bottomPt = propSlotBottom,
                maxWidthPt = rightInnerMaxW,
                verifyUrl = tte.effectiveVerifyUrl,
                preferredQrSizePt = 54f
            )
        }
        val underlineBoldPaint = Paint(centeredBoldPaint).apply { isUnderlineText = propSigState.showOfficerIdentity }
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = propSigState.primaryText,
            x = rightCenterX,
            y = boxRight.top + 95f,
            maxWidth = rightInnerMaxW,
            basePaint = underlineBoldPaint,
            initialFontSize = 8.4f,
            minFontSize = 6.2f
        )
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = propSigState.secondaryText,
            x = rightCenterX,
            y = boxRight.top + 105f,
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
        return TteSignaturePlacementStandard.appendAnchorsToPdfBytes(out.toByteArray(), listOf(propSignAnchor))
        }

        // Fallback minimal PDF terstruktur untuk Robolectric JVM
        val lines = buildString {
            appendLine("BT")
            appendLine("/F1 11 Tf 40 800 Td ($DOCUMENT_TITLE) Tj")
            appendLine("0 -14 Td ($DOCUMENT_NUMBER | $displayOfficerName | $displayOfficerNip) Tj")
            chapters.forEach { ch ->
                appendLine("0 -14 Td (${ch.chapterNumber}: ${ch.chapterTitle}) Tj")
                ch.sections.forEach { sec ->
                    appendLine("0 -12 Td (${sec.code} ${sec.title} - ${sec.summary}) Tj")
                }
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

    private fun drawFirstPageHeader(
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
                textSize = 11.0f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
        )
        val docSubtitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8.4f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
        )
        val metaTextPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8.1f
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
            initialFontSize = 11.0f,
            minFontSize = 7.4f
        )
        y += 13f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = DOCUMENT_SUBTITLE,
            x = centerX,
            y = y,
            maxWidth = contentWidth,
            basePaint = docSubtitlePaint,
            initialFontSize = 8.4f,
            minFontSize = 6.2f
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
            text = "Ref. Proposal : $DOCUMENT_NUMBER • Tanggal : $timestampStr",
            x = marginH + 10f,
            y = y + 13.5f,
            maxWidth = metaInnerMaxW,
            basePaint = metaTextPaint,
            initialFontSize = 8.1f,
            minFontSize = 6.0f
        )
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Pemrakarsa : ${com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME} (${com.example.model.TteDocumentCategory.DEVELOPER_ROLE_TITLE}) • Ditujukan Kepada: Pemda / BPBD",
            x = marginH + 10f,
            y = y + 26.5f,
            maxWidth = metaInnerMaxW,
            basePaint = metaTextPaint,
            initialFontSize = 8.1f,
            minFontSize = 6.0f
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
            text = "Proposal Kerja Sama Mandiri SIPAGAR KITA ($DOCUMENT_NUMBER) — Dokumen Pribadi Developer",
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

    fun exportNoteToPdf(
        context: Context,
        officerName: String = com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME,
        officerNip: String = "DEV-ARSITEK-SISTEM",
        preferDirectView: Boolean = true
    ): File? {
        return try {
            val pdfBytes = generateNotePdfBytes(
                context = context,
                officerName = officerName,
                officerNip = officerNip
            )
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val fileName = "Proposal_Kerjasama_Mandiri_SIPAGAR_KITA_$stamp.pdf"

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
                "PDF Proposal Kerja Sama Mandiri tersimpan di Downloads/SIPAGAR_KITA/$fileName",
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
                        "$DOCUMENT_TITLE ($DOCUMENT_NUMBER) - Proposal Penawaran Kerja Sama Mandiri (ARSITEK SISTEM)"
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching {
                    if (preferDirectView && viewIntent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(viewIntent)
                    } else {
                        val chooser = Intent.createChooser(shareIntent, "Buka / Bagikan PDF Proposal Kerja Sama Mandiri").apply {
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
                "Gagal membuat PDF Catatan Replikasi Regional: ${e.localizedMessage}",
                Toast.LENGTH_LONG
            ).show()
            null
        }
    }

    @Composable
    fun RegionalReplicationPreviewDialog(
        officerName: String,
        officerNip: String,
        onDismiss: () -> Unit
    ) {
        val context = LocalContext.current
        val chapters = remember { buildReplicationNoteChapters() }
        var selectedTabIndex by remember { mutableIntStateOf(0) }

        com.example.ui.components.BalancedModalDialog(
            onDismissRequest = onDismiss,
            horizontalMargin = 10.dp,
            extraVerticalMargin = 8.dp,
            maxWidth = 640.dp
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("dialog_admin_regional_replication_pdf_preview"),
                shape = RoundedCornerShape(18.dp),
                color = ComposeColor(0xFF0F172A),
                border = BorderStroke(1.5.dp, ComposeColor(0xFF14B8A6))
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
                                color = ComposeColor(0xFF0F766E).copy(alpha = 0.28f),
                                border = BorderStroke(1.dp, ComposeColor(0xFF2DD4BF)),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Public,
                                        contentDescription = null,
                                        tint = ComposeColor(0xFF5EEAD4),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "PROPOSAL KERJA SAMA MANDIRI • CATATAN REPLIKASI REGIONAL",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ComposeColor.White
                                )
                                Text(
                                    text = "$DOCUMENT_NUMBER • Dokumen Pribadi Developer (ARSITEK SISTEM)",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ComposeColor(0xFF5EEAD4)
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("btn_close_admin_regional_note_dialog")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup Catatan Replikasi Regional",
                                tint = ComposeColor(0xFFCBD5E1)
                            )
                        }
                    }

                    // Tab Filter Bab
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ComposeColor(0xFF0F172A))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val tabs = listOf("Semua") + chapters.map { it.shortTabLabel }
                        tabs.forEachIndexed { idx, label ->
                            val isSelected = selectedTabIndex == idx
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) ComposeColor(0xFF0F766E) else ComposeColor(0xFF1E293B),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) ComposeColor(0xFF2DD4BF) else ComposeColor(0xFF334155)
                                ),
                                onClick = { selectedTabIndex = idx }
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isSelected) ComposeColor.White else ComposeColor(0xFFCBD5E1),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 10.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = ComposeColor(0xFF334155))

                    val displayedChapters = if (selectedTabIndex == 0) {
                        chapters
                    } else {
                        listOfNotNull(chapters.getOrNull(selectedTabIndex - 1))
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ComposeColor(0xFF132A27),
                            border = BorderStroke(1.dp, ComposeColor(0xFF14B8A6).copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = ComposeColor(0xFF5EEAD4),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Proposal Penawaran Kerja Sama Mandiri & Catatan Arsitektur Replikasi oleh Pengembang Mandiri (ARSITEK SISTEM) untuk Pemerintah Daerah / BPBD tujuan — terpisah dari naskah dinas BPBD.",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ComposeColor(0xFFCCFBF1),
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
                                                    color = ComposeColor(0xFF5EEAD4)
                                                )
                                                Text(
                                                    text = sec.summary,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = ComposeColor(0xFFE2E8F0),
                                                    lineHeight = 15.sp
                                                )
                                                sec.points.forEach { line ->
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

                    val propScope = androidx.compose.runtime.rememberCoroutineScope()
                    val propCanRequestTte = androidx.compose.runtime.remember(context) {
                        val authMgr = com.example.data.local.OfficerAuthManager(context)
                        val rawRole = authMgr.getRawStoredRoleFromPrefs().ifBlank { authMgr.getOfficerRole() }
                        authMgr.isOfficerLoggedIn() &&
                            com.example.security.UserRole.canRequestTteForDocument(
                                role = rawRole,
                                category = com.example.model.TteDocumentCategory.PROPOSAL_KERJASAMA_DEV,
                                isAdminSessionActive = authMgr.isAdministratorSessionActive(),
                                isMasterAdminLoggedIn = authMgr.isAdminLoggedIn()
                            )
                    }
                    val propDialogTteSpec = com.example.model.TteDocumentDraftSpec(
                        documentKey = com.example.model.TteDocumentCategory.buildStableKey(
                            com.example.model.TteDocumentCategory.PROPOSAL_KERJASAMA_DEV,
                            "PROPOSAL_KERJASAMA_MANDIRI_SIPAGAR"
                        ),
                        category = com.example.model.TteDocumentCategory.PROPOSAL_KERJASAMA_DEV,
                        nomorSurat = DOCUMENT_NUMBER,
                        docTitle = "Proposal Kerja Sama Mandiri SIPAGAR KITA (Dev)",
                        perihal = "Proposal Penawaran Kerja Sama Mandiri & Replikasi White-Label SIPAGAR KITA kepada Pemerintah Daerah / BPBD",
                        pengirimTujuan = "Dari: ARSITEK SISTEM (Pengembang Mandiri) • Kepada: Pemerintah Daerah / BPBD",
                        isDeveloperPersonalDocument = true,
                        generateDraftPdfFile = {
                            val bytes = generateNotePdfBytes(
                                context = context,
                                officerName = officerName.ifBlank { com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME },
                                officerNip = officerNip.ifBlank { "DEV-ARSITEK-SISTEM" }
                            )
                            com.example.model.TteDocumentCategory.writeDraftPdfBytesToTempFile(
                                context = context,
                                safeFileName = "Draft_Proposal_Kerjasama_Mandiri_SIPAGAR_KITA.pdf",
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
                            spec = propDialogTteSpec,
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
                                exportNoteToPdf(
                                    context = context,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    preferDirectView = true
                                )
                                if (propCanRequestTte) {
                                    propScope.launch {
                                        com.example.ui.components.autoSubmitTteSpecIfNeeded(context, propDialogTteSpec)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ComposeColor(0xFF0F766E)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("btn_export_download_regional_note_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "Unduh PDF Proposal Kerja Sama Mandiri",
                                tint = ComposeColor.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (propCanRequestTte) "Unduh PDF Proposal + TTE" else "Unduh PDF Proposal",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ComposeColor.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                exportNoteToPdf(
                                    context = context,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    preferDirectView = false
                                )
                                if (propCanRequestTte) {
                                    propScope.launch {
                                        com.example.ui.components.autoSubmitTteSpecIfNeeded(context, propDialogTteSpec)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ComposeColor(0xFF2DD4BF)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.height(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Bagikan PDF Proposal Kerja Sama Mandiri",
                                tint = ComposeColor(0xFF5EEAD4),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (propCanRequestTte) "Bagikan + TTE" else "Bagikan PDF",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ComposeColor(0xFFCCFBF1)
                            )
                        }
                    }
                }
            }
        }
    }
}
