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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.data.repository.DocumentSettingsRepository
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generator PDF & Viewer Dokumen Teknis Resmi SIPAGAR KITA:
 * 1. Alur Teknis Pelaporan Warga Hingga Diterima & Ditindaklanjuti Petugas Pusdalops-PB (End-to-End Pipeline).
 * 2. Penjelasan Lengkap Seluruh Fitur Baru di Ruang Kerja / Ruang Perang (Tactical Command Center).
 */
object TechnicalArchitecturePdfExporter {

    const val DEV_TECH_DOCUMENT_NUMBER = "DEV-ARST/TEK-001/SIPAGAR/XII/2026"
    const val DEV_KEYNOTE_DOCUMENT_NUMBER = "DEV-ARST/KEY-002/SIPAGAR/XII/2026"

    data class DocSectionItem(
        val badgeCode: String,
        val title: String,
        val body: String,
        val accentRgb: Int
    )

    val pipelineItems: List<DocSectionItem> = listOf(
        DocSectionItem(
            badgeCode = "KONTEKS",
            title = "Rasional Strategis KRB 2026–2030, Keterbatasan Sarpras & Solusi Mobile Command Center (Zero APBD)",
            body = "Bentang Wilayah Luas dengan Risiko Multibahaya Tinggi: Berdasarkan Dokumen KRB Kabupaten Mukomuko 2026–2030, Kabupaten Mukomuko memiliki skor Indeks Risiko Bencana Indonesia (IRBI) 164,32 (Kelas Risiko TINGGI) dengan 205.602 jiwa penduduk terpapar di 15 kecamatan (151 desa/kelurahan) dan potensi kerugian multibahaya mencapai Rp 6,74 Triliun. Realitas Keterbatasan Sarana & Prasarana (Sarpras) BPBD Mukomuko: Di tengah ancaman tersebut, Indeks Kapasitas Daerah (IKD) Kabupaten Mukomuko masih berada di angka 0,29 (Kategori RENDAH), disertai keterbatasan nyata Sarpras fisik—mulai dari terbatasnya jumlah sensor peringatan dini (Early Warning System / EWS) di lapangan, armada dan alat komunikasi jarak jauh, hingga jangkauan pantau simultan dari pesisir Samudra Hindia sampai perbukitan TNKS. Solusi Inovatif Tanpa Beban Pengadaan Alat Mahal: SIPAGAR KITA menjawab keterbatasan sarpras tersebut dengan mengubah ponsel Android yang sudah ada di genggaman setiap petugas dan warga menjadi jaringan sensor pelaporan bergeotag GPS, penerima alarm peringatan dini 24 jam, dan pusat komando bergerak (mobile command center).",
            accentRgb = Color.rgb(30, 64, 175)
        ),
        DocSectionItem(
            badgeCode = "TAHAP 1",
            title = "Input Laporan Warga, Akuisisi GPS Presisi & Geofence Anti-Spam Kab. Mukomuko",
            body = "Warga mengisi Formulir Laporan Bencana (jenis bencana, kecamatan, desa/kelurahan, patokan lokasi, jumlah korban meninggal/luka/hilang, serta foto bukti kamera/galeri). Sistem mengakuisisi titik koordinat GPS (Latitude, Longitude, dan akurasi meter) lalu menjalankan Geofence Anti-Spam untuk memverifikasi bahwa posisi perangkat maupun lokasi kejadian berada di dalam cakupan 15 Kecamatan administratif Kabupaten Mukomuko. Laporan dari luar wilayah otomatis ditolak pada Mode Publik/Warga guna menjaga kemurnian data Pusdalops (khusus Akun Demo Bersama BPBD Sandbox, Geofence diberi izin uji lokal agar BPBD/pegiat luar daerah dapat menguji alur Lapor–Tanggap secara terisolasi tanpa menyentuh server produksi).",
            accentRgb = Color.rgb(22, 163, 74)
        ),
        DocSectionItem(
            badgeCode = "TAHAP 2",
            title = "Penyimpanan Offline-First (Room SQLite) & Sinkronisasi Real-Time Cloud Firestore",
            body = "Setelah lolos validasi Geofence, foto bukti dikompresi secara efisien dan data laporan disimpan seketika ke database lokal Room SQLite (tabel citizen_disaster_reports) dengan status awal 'Diproses'. Arsitektur Offline-First menjamin laporan warga tidak hilang meskipun sinyal seluler di lokasi bencana sedang lemah. Secara paralel, sistem mengunggah foto ke Firebase Storage / Cloud Data URI dan menyinkronkan dokumen laporan ke koleksi Cloud Firestore 'citizen_disaster_reports' dengan penanda status sinkronisasi ('Synced' / 'Menunggu Sync').",
            accentRgb = Color.rgb(2, 132, 199)
        ),
        DocSectionItem(
            badgeCode = "TAHAP 3",
            title = "Deteksi Real-Time (RealtimeNewReportDetector), Alarm Merah & Notifikasi 24 Jam",
            body = "Perangkat petugas Pusdalops memantau perubahan koleksi Cloud Firestore secara real-time (Snapshot Listener) serta melalui pekerja latar belakang 24 jam tanpa harus membuka aplikasi. Saat laporan baru masuk, sistem memicu: (1) Banner Peringatan Merah ('LAPORAN WARGA BARU! Segera Cek!') di puncak Ruang Kerja, (2) Dering Alarm/Sirene Pusdalops untuk menarik perhatian petugas piket, dan (3) Notifikasi sistem Android terpisah antara porsi informasi publik warga dan porsi taktis petugas.",
            accentRgb = Color.rgb(220, 38, 38)
        ),
        DocSectionItem(
            badgeCode = "TAHAP 4",
            title = "Triase, Auto-Pin Mini-Map, Cross-Check Anti-HOAX (Pembuktian Terbalik) & Validasi RBAC",
            body = "Laporan baru otomatis menambah angka pada kotak Metrik Triage 'Diproses' (Neon Red). Petugas Piket menekan 'Tinjau Peta' untuk memfokuskan titik GPS pada Auto-Pin Mini-Map ber-radar atau membuka rute Google Maps. Sesuai SOP Metode Pembuktian Terbalik (Cross-Check), petugas mengonfirmasi kebenaran laporan kepada Kades, Lurah, atau Camat setempat tanpa membuka identitas pelapor. Jika terbukti palsu, petugas menandai 'HOAX' disertai unsur/saluran konfirmasi, alasan wajib, jejak audit NIP, serta opsi pemblokiran hash SHA-256 perangkat/nomor pelapor (status HOAX/Ditolak beserta dasar pembuktiannya tampil transparan di riwayat warga). Jika sah, pejabat berwenang (Tier 1/Tier 2) menekan 'Validasi Laporan' sehingga status berubah menjadi 'Divalidasi' (Neon Amber — TRC Meluncur).",
            accentRgb = Color.rgb(217, 119, 6)
        ),
        DocSectionItem(
            badgeCode = "TAHAP 5",
            title = "SPT Respon Cepat, Penugasan TRC/DALA, Bukti Lapangan (Proof of Work) & Validasi Keras 'Selesai'",
            body = "Laporan berstatus 'Diproses'/'Divalidasi' dapat langsung dicetakkan 'SPT Tindak Lanjut Laporan Warga' untuk Seksi Operasi (TRC) guna Kaji Cepat dan penanganan darurat. Setibanya di lokasi dan setelah penanganan dilakukan, Petugas TRC wajib mengambil 'Foto Bukti Penanganan' ber-watermark GPS permanen serta mengisi Catatan Tindak Lanjut Petugas, lalu menekan 'Upload' hingga konfirmasi 'Berhasil'. Foto Proof of Work dan Catatan Petugas otomatis terekam ke Form & PDF Laporan Harian Pusdalops Halaman 2 (Bagian V) pada kolom terpisah tanpa mengecilkan foto pelapor. Sistem menerapkan Validasi Keras: tombol status 'Selesai' (Neon Green) terkunci hingga Foto Bukti Penanganan TRC terunggah.",
            accentRgb = Color.rgb(5, 150, 105)
        )
    )

    val warRoomFeatures: List<DocSectionItem> = listOf(
        DocSectionItem(
            badgeCode = "FITUR 1",
            title = "Tactical / Military Command Center HUD & Bingkai Gradasi Gemini Spin",
            body = "Halaman Ruang Kerja dirombak menggunakan konsep 'Ruang Perang' (Military Command Center HUD) berlatar gelap taktis (#0B0E14 & #12161D) yang bebas silau saat pemantauan malam hari, dipertegas dengan bingkai tepi gradasi Gemini Spin (2.dp) seperti kartu Hero Weather. Urutan hierarki informasi disusun ketat dari atas ke bawah: (1) Info Petugas Jaga & Tier RBAC, (2) Banner Insiden Komando (ICS), (3) Metrik Triage Monospace Neon, (4) Grid 2x2 Tombol Aksi Operasional Outlined, (5) Bar Logistik Kritis & Sirene, serta (6) Kontrol Administratif di bagian bawah.",
            accentRgb = Color.rgb(124, 58, 237)
        ),
        DocSectionItem(
            badgeCode = "FITUR 2",
            title = "Modul Insiden Komando (ICS), Skema Khusus SKPDB (Perka BNPB 3/2016) & Upload SK Resmi Setda",
            body = "Banner besar tepat di bawah nama Petugas Jaga menampilkan 'Status: Kondusif' (Hijau) saat aman, atau 'TANGGAP DARURAT: [Nama Bencana] - IC: [Nama Incident Commander]' (Merah) saat bencana aktif. Penetapan status bencana didasarkan pada hasil Kaji Cepat TRC, dan mendukung Skema Khusus SKPDB sesuai Perka BNPB No. 3 Tahun 2016: penugasan khusus IC & SKPDB di Direktori Personil, Panel 2B. Posko Utama & Staf Komando SKPDB (Posko Utama, Poslap, Wadan, Safety Officer, PIO/Humas, Liaison Officer) dengan prioritas urutan personil IC/SKPDB teratas, pencatatan IC yang penunjukannya merupakan kewenangan mutlak Kepala Daerah berdasarkan hasil kaji cepat TRC, melalui Kalaksa BPBD (Bupati, Dandim, Kapolres, atau Kalaksa BPBD), serta siaran MANDAT IC di koleksi Firestore 'incident_commands'. Dilengkapi penerbitan & cetak PDF Keputusan Bupati Aktivasi SKPDB (300.2.6/BUPATI-MMK) ber-Kop Lambang Negara Garuda Pancasila (tanpa logo Daerah & BPBD), nomor surat tinta hitam, blok tanda tangan Bupati lega tanpa gelar/NIP (CHOIRUL HUDA) sesuai Perbup Mukomuko No. 16 Tahun 2024 Pasal 22–44 & Permendagri No. 1/2023, fitur Upload SK Resmi Setda (PDF/Foto Scan maks. 5 MB) tersinkron Cloud sebagai antisipasi fasilitasi SK oleh Sekretariat Daerah, serta penegakan Aturan Mutlak & penguncian RBAC Firestore.",
            accentRgb = Color.rgb(220, 38, 38)
        ),
        DocSectionItem(
            badgeCode = "FITUR 3",
            title = "Kotak Metrik Triage Monospace Neon (#1E1E1E)",
            body = "Kotak ringkasan laporan warga (Diproses, Divalidasi, Selesai) tepat di bawah Banner ICS menggunakan latar gelap #1E1E1E dengan garis tepi tipis dan angka bergaya digital komputer (FontFamily.Monospace) berwarna menyala: Neon Red (#FF5252) untuk 'Diproses / Butuh Validasi', Neon Amber (#FFC107) untuk 'Divalidasi / TRC Meluncur', dan Neon Green (#00E676) untuk 'Selesai / Tuntas / Arsip'.",
            accentRgb = Color.rgb(245, 158, 11)
        ),
        DocSectionItem(
            badgeCode = "FITUR 4",
            title = "Grup Aksi Operasional Grid 2x2 Bergaya Tactical OutlinedButton",
            body = "Empat modul operasional utama disusun dalam Grid 2x2 bergaya OutlinedButton taktis (latar gelap #181C20, garis tepi hijau militer tipis, teks & ikon kontras tinggi): (1) 'Pasca Bencana / DALA' untuk perhitungan kerusakan & kerugian terverifikasi pascabencana, (2) 'Form Harian' untuk pencatatan & cetak PDF laporan harian Pusdalops (lengkap dengan Bagian V Foto Proof of Work & Catatan TRC di Halaman 2), (3) 'Koordinasi Relawan' untuk penugasan relawan & peta posko, serta (4) 'Unduh Data Relawan' untuk ekspor arsip personil relawan.",
            accentRgb = Color.rgb(16, 185, 129)
        ),
        DocSectionItem(
            badgeCode = "FITUR 5",
            title = "Pedoman Resmi BNPB (TRC vs DALA), Auto-Sinkron Tim ASN/Relawan & Generator SPT Terpadu (Tier 1 & 2)",
            body = "Menyediakan matriks pemahaman detail sesuai pedoman BNPB mengenai perbedaan Kaji Cepat TRC (1x24 jam tanggap darurat, penyelamatan nyawa, data estimasi dinamis) dan Kaji Mendalam DaLA/Jitupasna (transisi pemulihan, valuasi ekonomi by name by address, data terverifikasi lintas OPD). Fungsi Generate & Cetak PDF Surat Perintah Tugas (SPT) dikunci khusus untuk pejabat Tier 1 & Tier 2 dengan pilihan 'SPT Kaji Cepat (TRC)', 'SPT Pelaksanaan DALA (Jitupasna)', 'SPT Gabungan', maupun 'SPT Tindak Lanjut Laporan Warga'. Penyusunan tim otomatis mensinkronkan Nama & NIP ASN resmi serta menunjuk Relawan ber-ID Relawan berdasarkan kecocokan keahlian, kedekatan wilayah/Posko, dan kesiapan (mengecualikan relawan non-aktif, pending, atau berstatus butuh bantuan), dengan opsi penyesuaian manual sebelum cetak.",
            accentRgb = Color.rgb(2, 132, 199)
        ),
        DocSectionItem(
            badgeCode = "FITUR 6",
            title = "Bar Logistik Kritis, Scan Cepat e-KTP/NIK Terkunci Anti-Kecurangan (170601–170615) & Auto-Sinkron Surat Jalan",
            body = "Tombol 'Manajemen Posko & Logistik' ditampilkan satu baris penuh (full-width) dan otomatis berubah merah menyala saat 'Stok Kritis (<10)'. Penyaluran bantuan menerapkan Scan Cepat e-KTP / NIK Terkunci Anti-Kecurangan (Wajib Scan — Non-Manual): kolom NIK & Nama Kepala Keluarga dikunci read-only dan wajib terisi dari CameraX + ML Kit Play Services OCR ringan (bingkai e-KTP, senter/flash, ketuk-fokus, konsensus 3 frame identik, pembacaan Nama sejajar label Nama, maupun opsi Dari Foto tanpa izin penyimpanan) tanpa pernah menyimpan foto KTP warga (UU PDP No. 27/2022). Dilengkapi validasi kode wilayah 15 Kecamatan Mukomuko (170601–170615), perkiraan Lansia, peringatan Anti-Data Ganda, jalur siap-API PKS Disdukcapil, Pengaman KTP Luar Daerah (UU 24/2007), stempel audit 'Terkunci Scan e-KTP' di Log Audit & Stock Opname (CSV/PDF), pemisahan kewenangan (Segregation of Duties), serta auto-sinkron Nama + NIP ASN & Relawan ber-ID Relawan pada SPT & Surat Jalan.",
            accentRgb = Color.rgb(234, 88, 12)
        ),
        DocSectionItem(
            badgeCode = "FITUR 7",
            title = "Sirene Darurat Autentik (Four-Eyes & Tes SOP) serta 5 Dokumen Pribadi Developer di Sesi Login",
            body = "Tombol 'Sirene Peringatan Dini' dilindungi dialog konfirmasi (AlertDialog) dan otorisasi berlapis Four-Eyes untuk mencegah aktivasi tidak sengaja. Baik aktivasi Sirene Four-Eyes maupun tombol 'Tes Alarm Sirene' pada SOP Evakuasi Mandiri kini menggunakan synthesizer PCM sirine darurat kebencanaan autentik (pola Civil Defense Wail naik-turun 420–1.280 Hz & Emergency Yelp cepat 580–1.420 Hz berharmonik horn penuh + getaran darurat ritmis) dipadukan dengan pengumuman Audio Warning Suara Bahasa Indonesia (TTS Offline) melalui saluran media yang selalu terdengar jelas dan berhenti seketika. Seluruh 5 dokumen Developer (Arsitek Sistem) yang ditujukan kepada pihak Pemerintah/BPBD ('1. Dokumen Teknis & Alur (PDF)', '2. Keynote Launching & Keunggulan (PDF)', '3. Referensi SOP SIPAGAR KITA (Bab 1–5 PDF)', '4. Proposal Kerja Sama Mandiri & Replikasi (PDF)', dan '5. Naskah Ringkas Presentasi Pimpinan (PDF)') terintegrasi rapi dan terpisah jelas dari tata naskah dinas resmi BPBD.",
            accentRgb = Color.rgb(185, 28, 28)
        ),
        DocSectionItem(
            badgeCode = "FITUR 8",
            title = "Bukti Penanganan Lapangan TRC (Proof of Work), Catatan Lapangan & Integrasi Laporan Harian",
            body = "Sesuai SOP Bab 2.2.B & Bab 3.3, setiap tindak lanjut laporan oleh TRC dilengkapi modul kamera 'Bukti Penanganan Lapangan (Proof of Work)' serta Catatan Tindak Lanjut Petugas di lapangan. Foto yang diambil otomatis disematkan watermark permanen berisi header 'BPBD MUKOMUKO • BUKTI PENANGANAN TRC', titik koordinat GPS, stempel waktu WIB, dan nama/NIP petugas, serta otomatis masuk ke Bagian V Halaman 2 Form & PDF Laporan Harian Pusdalops tanpa mengganggu tata letak Foto Satelit & Foto GPS Pelapor. Tombol status 'Selesai' dikunci dengan Validasi Keras hingga foto bukti terunggah.",
            accentRgb = Color.rgb(5, 150, 105)
        ),
        DocSectionItem(
            badgeCode = "FITUR 9",
            title = "Standarisasi UI/UX Multi-Perangkat (Kunci Skala Huruf Standar & Adaptif Tablet) & SOP 5 Bab",
            body = "Identitas halaman utama menegaskan sub-judul resmi 'Sistem Informasi & Komando Terpadu Kebencanaan' di bawah PUSDALOPS-PB BPBD KABUPATEN MUKOMUKO. Aplikasi mengunci skala huruf dan kerapatan layar pada ukuran Standar (fontScale = 1.0f) di seluruh aktivitas agar kartu informasi tidak membesar atau berantakan pada perangkat bersetelan huruf Large, serta menerapkan tata letak adaptif layar lebar (Tablet) pada Tab 0 tanpa ruang kosong menggantung. Dilengkapi pula dengan Dokumen SOP 5 Bab (${SopOperasionalSipagarPdfExporter.DOCUMENT_NUMBER}) untuk operasional, troubleshooting (Force Close, Error UNAVAILABLE, Foto TRC Gagal Upload, GPS 0.0, Scan e-KTP/Audio Sirine), backup Firestore/GitHub/Keystore .jks, dan manajemen rilis.",
            accentRgb = Color.rgb(217, 119, 6)
        ),
        DocSectionItem(
            badgeCode = "FITUR 10",
            title = "TTE Internal BPBD Berjenjang + Slide Kolom TTE Kiri, Bagikan WA (JPG) & Rollover Arsip Bulanan",
            body = "Seluruh 14 kategori dokumen pengesahan BPBD menerapkan TTE Internal BPBD QR Code berjenjang dengan opsi Slide ON/OFF Kolom TTE Sebelah Kiri pada Rilis & Laporan Berjenjang (sinkron di form, pratinjau, cetak PDF, dan E-Office), serta verifikasi QR terbuka untuk publik. Dilengkapi pembaruan Landing Page 3-Zona ramah pengguna, Google Sign-In Petugas, fitur Bagikan Laporan Cepat format gambar JPG resolusi tinggi ke WhatsApp, serta Rollover Arsip Bulanan Otomatis lengkap dengan Halaman Sampul (Cover) Rekapitulasi Bulanan siap audit.",
            accentRgb = Color.rgb(30, 64, 175)
        ),
        DocSectionItem(
            badgeCode = "FITUR 11",
            title = "In-App SOP Kontekstual, Validasi Anti-HOAX (Pembuktian Terbalik) & Simulasi Kuis Offline 15 Kecamatan",
            body = "Menghadirkan tombol In-App SOP & Panduan Kontekstual di setiap layar utama, mekanisme penandaan laporan HOAX berbasis Metode Pembuktian Terbalik (Cross-Check ke Kades/Lurah/Camat tanpa membuka identitas pelapor, alasan wajib, audit NIP, dan sakelar pemblokiran hash SHA-256), serta Modul Simulasi & Kuis Kesiapsiagaan Interaktif Masyarakat (100% Offline) mencakup skenario darurat lokal (Gempa & Tsunami 20-20-20, Banjir DAS Manjunto/Selagan/Air Dikit, Peringatan Tertulis & Posko Destana, Karhutla Lahan Gambut) untuk 3 jalur peran: Masyarakat Umum, Pelajar/SPAB, dan Perangkat Desa/Destana.",
            accentRgb = Color.rgb(15, 118, 110)
        ),
        DocSectionItem(
            badgeCode = "FITUR 12",
            title = "Akun Demo Bersama BPBD (Sandbox Terisolasi), Kesiapan AI GEOMIMO BRIN & Relawan Device Binding",
            body = "Menyediakan Akun Demo Bersama BPBD (NIP: DEMO-BPBD-2026) ber-mode Sandbox Terisolasi 100% agar BPBD & pegiat kebencanaan se-Indonesia dapat menjajal Ruang Kerja Komando, simulasi Lapor–Tanggap (dengan bypass Geofence lokal khusus sesi Demo), serta data contoh E-Office/TTE tanpa menyentuh database maupun dokumen produksi BPBD Kab. Mukomuko. Di sisi teknis lanjutan, arsitektur Repository/ViewModel telah siap-API untuk integrasi prediksi AI GEOMIMO BRIN di Monitoring Karhutla (toggle nonaktif bawaan), SPT pribadi relawan berbasis Device Binding, serta optimasi APK ringan menggunakan ML Kit Play Services OCR.",
            accentRgb = Color.rgb(109, 40, 217)
        ),
        DocSectionItem(
            badgeCode = "FITUR 13",
            title = "Notifikasi Edukasi Kesiapsiagaan Acak, Panel Cloud Pusdalops & Anti-Spam Triase Kuning/Oranye (Kondisional 2 Jam)",
            body = "Menghadirkan 36 materi edukasi kesiapsiagaan kebencanaan 100% offline-first (diawali prinsip 'Early Warning harus menghasilkan Early Action') dengan rotasi acak anti-pengulangan, jam tenang malam 20.00–08.00 WIB, penundaan otomatis saat Tanggap Darurat aktif, kendali frekuensi warga (1/2/3 hari), serta Panel Tambah/Kelola Pesan Edukasi via Cloud Firestore (preparedness_education_messages) langsung dari Ruang Kerja Pusdalops-PB. Demi kenyamanan warga & petugas tanpa kesan spam, intensitas notifikasi Triase Kuning (Waspada) & Oranye (Siaga) kini dikalibrasi menjadi jeda minimal 2 jam secara kondisional dengan fokus utama pada Nowcasting BMKG (CAP XML) serta Monitor Anomali Cuaca & Hidrometeorologi (sementara peringatan darurat Triase Merah & Gempa Bengkulu tetap dikirim segera tanpa jeda).",
            accentRgb = Color.rgb(2, 132, 199)
        ),
        DocSectionItem(
            badgeCode = "FITUR 14",
            title = "Mesh Offline TRC (Fix 8032) & Mesh Chat TRC, Inventaris Aset QR/GPS & Surveilans Kesehatan Posko (Tab 5–7 & Tab 5 Posko)",
            body = "Mengintegrasikan tiga modul ketahanan lapangan berbasis Room SQLite + sinkronisasi Firestore: (1) Tab 5 Mesh Offline TRC berbasis Google Nearby Connections (Strategy.P2P_CLUSTER) lengkap dengan izin ACCESS_WIFI_STATE/CHANGE_WIFI_STATE (Fix Error 8032), antrean lokal PENDING_RELAY, auto-relay ke trc_mesh_messages, serta tab tambahan Mesh Chat TRC MVP (Room v43 • mesh_chat_messages) untuk obrolan teks channel GENERAL bergaya Tactical Dark HUD dengan multi-hop maks 5 hop, dedupe seenBy, balas/salin teks, badge unread, audit log (MESH_CHAT_SEND/OPEN/RECEIVED), dan cleanup otomatis 30 hari; (2) Tab 6 Aset & Alat TRC untuk checkout/checkin QR Label (SIPAGAR-ASSET:<id>), koordinat GPS otomatis, serta pengingat servis berkala; dan (3) Tab 7 Kesehatan Posko (juga terpasang di Tab 5 Posko) dengan deteksi dini WASPADA_KLB (>=3 kasus/24 jam atau >5% pengungsi), kontrol stok obat FEFO <=7 hari, rujukan IGD WhatsApp/Telepon, serta log psikososial.",
            accentRgb = Color.rgb(16, 185, 129)
        ),
        DocSectionItem(
            badgeCode = "FITUR 15",
            title = "Pemasangan Lintas Klaster Komando TRC (Tab 8–15: Shelter, OPD, Rehab, Donasi TTE, Portal, EWS & Routing)",
            body = "Menyatukan modul lintas sektor ke dalam 6 Klaster Induk Komando TRC (Dark HUD, RBAC petugas, & target sentuh minimal 48dp): Tab 8 Kapasitas Shelter Real-Time (bar okupansi & alokasi pengungsi), Tab 9 Koordinasi Klaster OPD RBAC (BPBD, Dinkes, Dinsos, PUPR, TNI/Polri), Tab 10 Rehabilitasi & Stimulan Rumah Pasca-DALA (RB/RS/RR), Tab 11 Manajemen Donasi CSR & Kwitansi Tanda Terima Digital Ber-TTE QR Petugas Sesi Login (kop hitam-putih ramah cetak), Tab 12 Portal Transparansi Publik Non-PII (rekap agregat aman UU PDP No. 27/2022), Tab 13 Telemetri Sensor EWS IoT & Overlay Zonasi GeoJSON KRB per desa, Tab 14 Pemeliharaan Alat Berat BPBD & Routing Jalur Evakuasi Dinamis, serta Tab 15 Distribusi.",
            accentRgb = Color.rgb(37, 99, 235)
        ),
        DocSectionItem(
            badgeCode = "FITUR 16",
            title = "Modul Operasional Darurat v2.1.1–v2.1.2: Dapur/WASH, Rapid TTE, Siklus SK, RFL/DVI & BTT/DSP (Tab 16–18)",
            body = "Menambahkan rangkaian modul darurat inti berbasis Room SQLite v31 dengan aturan keamanan Firestore produksi yang telah diterapkan (deploy): (1) Dapur Umum & WASH Posko Standar Sphere / Perka BNPB (Tab 16 • Room v24) lengkap dengan penguatan v2.1.2 (koneksi database bernama resmi FirestoreHelper, guard Demo/Sandbox, kontrol cepat porsi -10/input/+10, jumlah pengungsi adaptif & validasi jamban berfungsi, perluasan RBAC petugas, dan skema aturan dapur_umum_logs/wash_posko_daily); (2) Cetak PDF A4 & TTE QR Form Kaji Cepat (Rapid) TRC bertanda tangan Ketua TRC BPBD Kabupaten Mukomuko; (3) Siklus Waktu Resmi Status Keadaan Darurat (Room v25 di Tab 0 ICS): countdown H-3/H-1/kedaluwarsa SK, evaluasi SAR 7 hari (PP 21/2008), perpanjangan ke-N, fase Transisi Darurat ke Pemulihan, 8 regulasi riil, audit log append-only, & pengayaan PDF SK Bupati; (4) Pelacakan Korban Hilang, Reuni Keluarga (RFL/PHK) & Antemortem DVI (Tab 17 • Room v26) sesuai UU 29/2014, UU 1/2018, Perkap 12/2011 & masking UU PDP; serta (5) Operasional Realisasi Anggaran BTT & DSP (Tab 18 • Room v27) sesuai PP 12/2019, Perban 4/2020 (7 syarat DSP), PerLKPP 6/2024 & verifikasi SPJ Permendagri 77/2020 — dikecualikan secara tegas dari Laporan Harian Pusdalops.",
            accentRgb = Color.rgb(234, 88, 12)
        ),
        DocSectionItem(
            badgeCode = "FITUR 17",
            title = "Huntara/GEDSI, Ternak, Destana/KSB/SPAB & Prioritas Evakuasi Rentan (Tab 19–22) + Koneksi Laporan Harian",
            body = "Melengkapi ekosistem Komando TRC hingga Tab 0–22 (6 Klaster Induk • Room v31): (1) Manajemen Huntara & Perlindungan Rentan GEDSI/Disabilitas/GBV/CFS (Tab 19 • Room v28): standar ruang >=3,5 m²/jiwa (Perka BNPB 3/2023), ramp/CFS (PP 42/2020 & PP 78/2021), alat bantu ULD-PB terpilah (Perka 14/2014 & Perban 9/2023), serta kanal aman GBV/TPKS anonim bebas PII ber-RBAC ketat (UU 12/2022 Ps. 68 & UU PDP 27/2022); (2) Penanganan Aset Mata Pencaharian, Perahu Kerja & Evakuasi Ternak (Tab 20 • Room v29): segregasi ternak sehat/sakit, sanitasi bangkai (Permentan 14/2024, PP 95/2012), asuransi AUTP/AUTS/Nelayan, & log pakan/veteriner lintas Dinas; (3) Manajemen Operasional Destana (20 Indikator Perka BNPB 1/2012 & SNI 8357:2017), KSB & Lumbung Sosial (Permensos 128/2011), serta 3 Pilar SPAB (Permendikbud 33/2019) lengkap jadwal & BA gladi (Tab 21 • Room v30); (4) Daftar Prioritas Evakuasi Warga Rentan Pra-Bencana By-Name By-Address (Tab 22 • Room v31): skoring P1/P2/P3, persetujuan & masking bawaan UU PDP No. 27/2022, 8 dasar hukum, & aturan Firestore vulnerable_evac_priorities; serta (5) CrossModuleOpsAggregator & Bilah Koordinasi HUD yang otomatis menyatukan seluruh modul aktif (RFL/GBV/Rentan hanya angka agregat anonim, BTT & DSP dikecualikan) ke Laporan Harian Pusdalops & PDF Pimpinan, disertai perbaikan scroll penuh Tab 17–18, FileProvider ClipData Android 10–16, dan hardening R8/ProGuard.",
            accentRgb = Color.rgb(15, 118, 110)
        ),
        DocSectionItem(
            badgeCode = "MANDAT",
            title = "Pernyataan Pengembang, Filosofi Kemandirian (Zero APBD) & Aplikasi Rujukan Dual-Entry",
            body = "SIPAGAR KITA lahir dari ketulusan dan kemandirian (Zero APBD) untuk menjawab keterbatasan sarpras dengan inovasi teknologi. Pengembang menyatakan dan meyakini SIPAGAR KITA sebagai pionir Aplikasi Rujukan resmi informasi kebencanaan, pelaporan, dan komando daerah di Kabupaten Mukomuko yang bersifat Dual-Entry—menyatukan masyarakat, petugas, dan pemangku kebijakan dalam satu ekosistem yang berani melampaui capaian aplikasi kebencanaan konvensional yang hanya berfokus pada satu aspek penilaian dan capaian tertentu. Ketika hak pengelolaannya diserahkan kepada Pusdalops-PB BPBD Kabupaten Mukomuko, aplikasi ini bukan untuk mengambil alih peran ASN, melainkan menjadi perisai (Pagar) yang memperkuat pengabdian ASN dan melindungi keselamatan seluruh masyarakat Kabupaten Mukomuko.",
            accentRgb = Color.rgb(15, 118, 110)
        )
    )

    fun exportTechnicalGuideToPdf(
        context: Context,
        officerName: String = com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME,
        officerNip: String = "DEV-ARSITEK-SISTEM",
        preferDirectView: Boolean = true,
        shareAfterExport: Boolean = true
    ): File? {
        val pdfDoc = PdfDocument()
        try {
            val pageWidth = ReportExporter.A4_PAGE_WIDTH
            val pageHeight = ReportExporter.A4_PAGE_HEIGHT
            val margin = ReportExporter.STANDARD_MARGIN
            val contentWidth = pageWidth - (margin * 2f)
            val centerX = pageWidth / 2f
            val maxBottomY = pageHeight - 58f

            val settings = DocumentSettingsRepository.getCachedOrDefaultSettings(context).clamped()
            val resolvedOfficer = DocumentSettingsRepository.resolveOfficerIdentity(
                context = context,
                rawName = officerName,
                rawNip = officerNip,
                settings = settings
            )

            val sdf = SimpleDateFormat("dd MMMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
            val printDate = sdf.format(Date())

            val isSandbox = com.example.training.SandboxTrainingManager.isSandboxModeActive()
            var currentPageNumber = 1
            var currentPage = pdfDoc.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNumber).create()
            )
            var canvas: Canvas = currentPage.canvas
            if (isSandbox) {
                ReportExporter.drawSandboxTrainingWatermark(canvas, pageWidth, pageHeight, margin)
            }
            var y = if (isSandbox) 44f else margin + 12f

            val docTitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 11.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
            )
            val docSubPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 8.8f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
            )
            val metaTextPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 8.0f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
            )
            val techFooterPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 7.6f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                }
            )
            val sectionHeaderPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 9.2f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            )
            val itemTitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 8.8f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            )
            val itemBodyPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 8.0f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
            )

            fun drawPlainTechFooter(pageNo: Int) {
                canvas.drawLine(
                    margin,
                    pageHeight - 36f,
                    pageWidth - margin,
                    pageHeight - 36f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(226, 232, 240)
                        strokeWidth = 0.8f
                    }
                )
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = "Dokumen Teknis & Alur SIPAGAR KITA ($DEV_TECH_DOCUMENT_NUMBER) • Pribadi Developer (ARSITEK SISTEM) -> Pemerintah/BPBD • Hal. $pageNo",
                    x = centerX,
                    y = pageHeight - 23f,
                    maxWidth = contentWidth,
                    basePaint = techFooterPaint,
                    initialFontSize = 7.4f,
                    minFontSize = 5.6f
                )
            }

            fun startNewPageIfNeeded(requiredHeight: Float) {
                if (y + requiredHeight > maxBottomY) {
                    drawPlainTechFooter(currentPageNumber)
                    pdfDoc.finishPage(currentPage)
                    currentPageNumber += 1
                    currentPage = pdfDoc.startPage(
                        PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNumber).create()
                    )
                    canvas = currentPage.canvas
                    if (isSandbox) {
                        ReportExporter.drawSandboxTrainingWatermark(canvas, pageWidth, pageHeight, margin)
                    }
                    y = if (isSandbox) 44f else margin + 10f
                }
            }

            fun drawSectionBanner(title: String, bgColor: Int) {
                startNewPageIfNeeded(30f)
                val rect = RectF(margin, y, pageWidth - margin, y + 22f)
                canvas.drawRoundRect(rect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(241, 245, 249) })
                canvas.drawRoundRect(rect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(148, 163, 184)
                    style = Paint.Style.STROKE
                    strokeWidth = 0.9f
                })
                canvas.drawRoundRect(
                    RectF(margin, y, margin + 4.5f, y + 22f),
                    3f,
                    3f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
                )
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = title,
                    x = margin + 12f,
                    y = y + 14.5f,
                    maxWidth = contentWidth - 22f,
                    basePaint = sectionHeaderPaint,
                    initialFontSize = 9.0f,
                    minFontSize = 7.2f
                )
                y += 28f
            }

            fun buildStaticLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
                val pdfText = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(text)
                val configuredPaint = PdfTextAutoShrinkHelper.configurePdfPaint(TextPaint(paint), letterSpacingEm = 0.03f)
                return StaticLayout.Builder.obtain(pdfText, 0, pdfText.length, configuredPaint, width.coerceAtLeast(100))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2.0f, 1.15f)
                    .setIncludePad(false)
                    .build()
            }

            fun drawDocItemCard(item: DocSectionItem) {
                val innerWidth = (contentWidth - 24f).toInt()
                val titleText = "[${item.badgeCode}] ${item.title}"
                val titleLayout = buildStaticLayout(titleText, itemTitlePaint, innerWidth)
                val bodyLayout = buildStaticLayout(item.body, itemBodyPaint, innerWidth)
                val cardHeight = 10f + titleLayout.height + 5f + bodyLayout.height + 10f

                startNewPageIfNeeded(cardHeight + 8f)

                val cardRect = RectF(margin, y, pageWidth - margin, y + cardHeight)
                canvas.drawRoundRect(
                    cardRect,
                    6f,
                    6f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) }
                )
                canvas.drawRoundRect(
                    cardRect,
                    6f,
                    6f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(203, 213, 225)
                        style = Paint.Style.STROKE
                        strokeWidth = 0.9f
                    }
                )
                val accentRect = RectF(margin, y, margin + 4.5f, y + cardHeight)
                canvas.drawRoundRect(
                    accentRect,
                    3f,
                    3f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = item.accentRgb }
                )

                canvas.save()
                canvas.translate(margin + 12f, y + 8f)
                titleLayout.draw(canvas)
                canvas.restore()

                canvas.save()
                canvas.translate(margin + 12f, y + 8f + titleLayout.height + 4f)
                bodyLayout.draw(canvas)
                canvas.restore()

                y += cardHeight + 7f
            }

            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "DOKUMEN SPESIFIKASI TEKNIS & PEDOMAN OPERASIONAL RUANG KERJA",
                x = centerX,
                y = y,
                maxWidth = contentWidth,
                basePaint = docTitlePaint,
                initialFontSize = 11.5f,
                minFontSize = 8.5f
            )
            y += 13f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "SIPAGAR KITA v${com.example.BuildConfig.VERSION_NAME} (BUILD ${com.example.BuildConfig.VERSION_CODE}) • DOKUMEN PRIBADI DEVELOPER (ARSITEK SISTEM) — DITUJUKAN KEPADA PEMERINTAH / BPBD",
                x = centerX,
                y = y,
                maxWidth = contentWidth,
                basePaint = docSubPaint,
                initialFontSize = 8.2f,
                minFontSize = 6.2f
            )
            y += 14f

            val metaRect = RectF(margin, y, pageWidth - margin, y + 34f)
            canvas.drawRoundRect(metaRect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(241, 245, 249) })
            canvas.drawRoundRect(metaRect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(148, 163, 184)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            })
            val techDocKey = com.example.model.TteDocumentCategory.buildStableKey(
                com.example.model.TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI,
                "DOK_TEKNIS_ALUR_SIPAGAR"
            )
            val techMetaMaxW = (contentWidth - 20f).coerceAtLeast(160f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "Ref. Developer : $DEV_TECH_DOCUMENT_NUMBER • Waktu Cetak : $printDate",
                x = margin + 10f,
                y = y + 13f,
                maxWidth = techMetaMaxW,
                basePaint = metaTextPaint,
                initialFontSize = 8.0f,
                minFontSize = 5.8f
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "Penyusun : ${com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME} (${com.example.model.TteDocumentCategory.DEVELOPER_ROLE_TITLE}) • Peruntukan: Referensi Pemerintah/BPBD (Non-Dinas)",
                x = margin + 10f,
                y = y + 26f,
                maxWidth = techMetaMaxW,
                basePaint = metaTextPaint,
                initialFontSize = 8.0f,
                minFontSize = 5.8f
            )
            y += 42f

            drawSectionBanner(
                title = "BAGIAN I — ALUR TEKNIS PELAPORAN WARGA HINGGA DITERIMA PETUGAS PUSDALOPS-PB",
                bgColor = Color.rgb(15, 23, 42)
            )
            pipelineItems.forEach { drawDocItemCard(it) }

            y += 4f
            drawSectionBanner(
                title = "BAGIAN II — FITUR RUANG KERJA / RUANG PERANG (TACTICAL COMMAND CENTER v${com.example.BuildConfig.VERSION_NAME})",
                bgColor = Color.rgb(21, 128, 61)
            )
            warRoomFeatures.forEach { drawDocItemCard(it) }

            y += 4f
            drawSectionBanner(
                title = "BAGIAN III — DASAR HUKUM UU NO. 24/2007 & PERKA BNPB ATAS TAB & FITUR APLIKASI",
                bgColor = Color.rgb(30, 64, 175)
            )
            com.example.model.DisasterRegulationCatalog.featureLegalMappings.forEach { mapping ->
                drawDocItemCard(
                    DocSectionItem(
                        badgeCode = mapping.code,
                        title = "${mapping.featureName} — ${mapping.uu24Articles}",
                        body = "Fungsi: ${mapping.functionSummary}\nRegulasi BNPB: ${mapping.perkaBnpbRefs}\nLiterasi PB: ${mapping.literacyNote}",
                        accentRgb = Color.rgb(30, 64, 175)
                    )
                )
            }

            // Blok Pengesahan Pejabat / Administrator (beserta QR Code TTE di tengah apabila disetujui)
            val approvedTechTte = try {
                val repo = com.example.data.repository.TteApprovalRepository.getInstance(context)
                val canonicalKey = com.example.model.TteDocumentCategory.buildStableKey(
                    com.example.model.TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI,
                    "DOK_TEKNIS_ALUR_SIPAGAR"
                )
                repo.allRequests.value.firstOrNull { rec ->
                    rec.isApproved &&
                        rec.docId.isNotBlank() &&
                        (rec.mailId.equals(canonicalKey, ignoreCase = true) ||
                            rec.mailType.equals(com.example.model.TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI, ignoreCase = true))
                }
            } catch (_: Exception) {
                null
            }

            val sigBoxH = 106f
            startNewPageIfNeeded(sigBoxH + 16f)
            y += 6f
            val rightSigW = contentWidth * 0.44f
            val sigBox = RectF(pageWidth - margin - rightSigW, y, pageWidth - margin, y + sigBoxH)
            canvas.drawRoundRect(sigBox, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) })
            canvas.drawRoundRect(sigBox, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            })
            val sigCenterX = sigBox.centerX()
            val sigInnerMaxW = (rightSigW - 12f).coerceAtLeast(80f)
            val techSigState = ReportExporter.resolveDeveloperDocumentSignatureBoxState(
                approvedTte = approvedTechTte
            )
            val sigBoldCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 7.2f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val sigSubCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 6.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }

            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = techSigState.headerText,
                x = sigCenterX,
                y = sigBox.top + 11.5f,
                maxWidth = sigInnerMaxW,
                basePaint = sigBoldCenter,
                initialFontSize = 7.0f,
                minFontSize = 5.4f
            )
            val techSlotTop = sigBox.top + 16f
            val techSlotBottom = sigBox.bottom - 23f
            val techSignAnchor = TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                slotTag = TteSignaturePlacementStandard.SLOT_RIGHT_PANEL,
                pageIndex = (currentPageNumber - 1).coerceAtLeast(0),
                centerXPt = sigCenterX,
                topPt = techSlotTop,
                bottomPt = techSlotBottom,
                maxWidthPt = sigInnerMaxW,
                preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
            )
            techSigState.approvedTte?.let { tte ->
                TteSignaturePlacementStandard.drawQrCenteredInBounds(
                    canvas = canvas,
                    centerXPt = sigCenterX,
                    topPt = techSlotTop,
                    bottomPt = techSlotBottom,
                    maxWidthPt = sigInnerMaxW,
                    verifyUrl = tte.effectiveVerifyUrl,
                    preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
                )
            }
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = techSigState.primaryText,
                x = sigCenterX,
                y = sigBox.bottom - 14.5f,
                maxWidth = sigInnerMaxW,
                basePaint = Paint(sigBoldCenter).apply { isUnderlineText = techSigState.showOfficerIdentity },
                initialFontSize = 7.2f,
                minFontSize = 5.5f
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = techSigState.secondaryText,
                x = sigCenterX,
                y = sigBox.bottom - 5.5f,
                maxWidth = sigInnerMaxW,
                basePaint = sigSubCenter,
                initialFontSize = 6.5f,
                minFontSize = 5.0f
            )

            drawPlainTechFooter(currentPageNumber)
            pdfDoc.finishPage(currentPage)

            val fileName = "Dokumen_Teknis_Alur_Pelaporan_dan_Ruang_Kerja_SIPAGAR_KITA.pdf"
            val exportDir = File(context.cacheDir, "exported_reports").apply {
                if (!exists()) mkdirs()
            }
            val pdfFile = File(exportDir, fileName)
            FileOutputStream(pdfFile).use { out ->
                pdfDoc.writeTo(out)
            }
            TteSignaturePlacementStandard.appendAnchorsToPdfFile(pdfFile, listOf(techSignAnchor))

            if (!shareAfterExport) {
                return pdfFile
            }

            savePdfToPublicDownloads(context, pdfFile, fileName)

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
            if (preferDirectView) {
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    context.startActivity(viewIntent)
                    Toast.makeText(
                        context,
                        "Berhasil! PDF disimpan di folder Downloads/$fileName & dibuka.",
                        Toast.LENGTH_LONG
                    ).show()
                    return pdfFile
                } catch (_: Exception) {
                    // Fallback ke Share Chooser jika tidak ada aplikasi pembaca PDF default
                }
            }

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "Dokumen Teknis Alur Pelaporan Warga & Fitur Ruang Kerja SIPAGAR KITA"
                )
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Terlampir dokumen PDF penjelasan teknis alur pelaporan warga hingga diterima petugas Pusdalops-PB serta panduan fitur baru Ruang Kerja / Ruang Perang SIPAGAR KITA."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(shareIntent, "Buka / Bagikan PDF Dokumen Teknis").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Toast.makeText(
                context,
                "PDF Dokumen Teknis berhasil disimpan di folder Downloads/$fileName!",
                Toast.LENGTH_LONG
            ).show()
            return pdfFile
        } catch (e: Exception) {
            if (shareAfterExport) {
                Toast.makeText(
                    context,
                    "Gagal membuat PDF Dokumen Teknis: ${e.localizedMessage}",
                    Toast.LENGTH_LONG
                ).show()
            }
            return null
        } finally {
            try {
                pdfDoc.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun savePdfToPublicDownloads(context: Context, sourceFile: File, fileName: String) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (itemUri != null) {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        sourceFile.inputStream().use { input ->
                            input.copyTo(out)
                        }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                }
            }
        } catch (_: Exception) {
        }
    }

    @Composable
    fun TechnicalArchitecturePreviewDialog(
        officerName: String,
        officerNip: String,
        onDismiss: () -> Unit
    ) {
        val context = androidx.compose.ui.platform.LocalContext.current
        com.example.ui.components.BalancedModalDialog(
            onDismissRequest = onDismiss,
            horizontalMargin = 10.dp,
            extraVerticalMargin = 8.dp,
            maxWidth = 640.dp
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = androidx.compose.ui.graphics.Color(0xFF0F141A),
                border = BorderStroke(1.5.dp, androidx.compose.ui.graphics.Color(0xFF4ADE80)),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header Dialog
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(androidx.compose.ui.graphics.Color(0xFF14181F))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DOKUMEN TEKNIS & ALUR RUANG KERJA",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = androidx.compose.ui.graphics.Color(0xFF4ADE80)
                            )
                            Text(
                                text = "Dokumen Pribadi Developer (ARSITEK SISTEM) • Ditujukan ke Pemerintah/BPBD",
                                fontSize = 10.5.sp,
                                color = androidx.compose.ui.graphics.Color(0xFF94A3B8)
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup",
                                tint = androidx.compose.ui.graphics.Color.White
                            )
                        }
                    }

                    HorizontalDivider(color = androidx.compose.ui.graphics.Color(0xFF2D3748))

                    val techScope = androidx.compose.runtime.rememberCoroutineScope()
                    val techCanRequestTte = androidx.compose.runtime.remember(context) {
                        val authMgr = com.example.data.local.OfficerAuthManager(context)
                        val rawRole = authMgr.getRawStoredRoleFromPrefs().ifBlank { authMgr.getOfficerRole() }
                        authMgr.isOfficerLoggedIn() &&
                            com.example.security.UserRole.canRequestTteForDocument(
                                role = rawRole,
                                category = com.example.model.TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI,
                                isAdminSessionActive = authMgr.isAdministratorSessionActive(),
                                isMasterAdminLoggedIn = authMgr.isAdminLoggedIn()
                            )
                    }
                    val techDocKey = com.example.model.TteDocumentCategory.buildStableKey(
                        com.example.model.TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI,
                        "DOK_TEKNIS_ALUR_SIPAGAR"
                    )
                    val techTteSpec = com.example.model.TteDocumentDraftSpec(
                        documentKey = techDocKey,
                        category = com.example.model.TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI,
                        nomorSurat = DEV_TECH_DOCUMENT_NUMBER,
                        docTitle = "Dokumen Teknis & Alur SIPAGAR KITA (Dev)",
                        perihal = "Spesifikasi Teknis Alur Pelaporan & Arsitektur Sistem dari Pengembang Mandiri (Arsitek Sistem) untuk Pemerintah/BPBD",
                        pengirimTujuan = "Dari: ARSITEK SISTEM (Pengembang Mandiri) • Kepada: Pemerintah Daerah / BPBD",
                        isDeveloperPersonalDocument = true,
                        generateDraftPdfFile = {
                            exportTechnicalGuideToPdf(
                                context = context,
                                officerName = officerName,
                                officerNip = officerNip,
                                preferDirectView = false,
                                shareAfterExport = false
                            ) ?: File(context.cacheDir, "Draft_Dokumen_Teknis_SIPAGAR_KITA.pdf")
                        }
                    )

                    // Action Bar Cetak / Unduh & Bagikan PDF (+ Auto-Ajukan TTE 1-Klik)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(androidx.compose.ui.graphics.Color(0xFF181C24))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                exportTechnicalGuideToPdf(
                                    context = context,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    preferDirectView = true
                                )
                                if (techCanRequestTte) {
                                    techScope.launch {
                                        com.example.ui.components.autoSubmitTteSpecIfNeeded(context, techTteSpec)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = androidx.compose.ui.graphics.Color(0xFF16A34A)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "Unduh & Buka PDF",
                                tint = androidx.compose.ui.graphics.Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (techCanRequestTte) "Simpan PDF + TTE" else "Simpan PDF",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = androidx.compose.ui.graphics.Color.White
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                exportTechnicalGuideToPdf(
                                    context = context,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    preferDirectView = false
                                )
                                if (techCanRequestTte) {
                                    techScope.launch {
                                        com.example.ui.components.autoSubmitTteSpecIfNeeded(context, techTteSpec)
                                    }
                                }
                            },
                            border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFF4ADE80)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Bagikan PDF",
                                tint = androidx.compose.ui.graphics.Color(0xFF4ADE80),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (techCanRequestTte) "Bagikan PDF + TTE" else "Bagikan PDF",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = androidx.compose.ui.graphics.Color(0xFFE2E8F0)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(androidx.compose.ui.graphics.Color(0xFF181C24))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        com.example.ui.components.UniversalTteActionBar(
                            spec = techTteSpec,
                            darkSurface = true,
                            compact = true
                        )
                    }

                    HorizontalDivider(color = androidx.compose.ui.graphics.Color(0xFF2D3748))

                    // Isi Dokumen Lengkap di Layar
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = androidx.compose.ui.graphics.Color(0xFF14241B),
                                border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFF22C55E)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "BAGIAN I — ALUR TEKNIS PELAPORAN WARGA HINGGA DITERIMA PETUGAS PUSDALOPS-PB",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = androidx.compose.ui.graphics.Color(0xFF86EFAC),
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        items(pipelineItems) { item ->
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = androidx.compose.ui.graphics.Color(0xFF181C24)
                                ),
                                border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFF2D3748)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = androidx.compose.ui.graphics.Color(0xFF1E1E1E),
                                            border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFF4ADE80))
                                        ) {
                                            Text(
                                                text = item.badgeCode,
                                                fontSize = 9.5.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = androidx.compose.ui.graphics.Color(0xFF4ADE80),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = item.title,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = androidx.compose.ui.graphics.Color(0xFFF8FAFC)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = item.body,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp,
                                        color = androidx.compose.ui.graphics.Color(0xFFCBD5E1)
                                    )
                                }
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = androidx.compose.ui.graphics.Color(0xFF14241B),
                                border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFF22C55E)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "BAGIAN II — FITUR BARU RUANG KERJA / RUANG PERANG (TACTICAL COMMAND CENTER)",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = androidx.compose.ui.graphics.Color(0xFF86EFAC),
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        items(warRoomFeatures) { item ->
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = androidx.compose.ui.graphics.Color(0xFF181C24)
                                ),
                                border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFF2D3748)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = androidx.compose.ui.graphics.Color(0xFF1E1E1E),
                                            border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFFFFC107))
                                        ) {
                                            Text(
                                                text = item.badgeCode,
                                                fontSize = 9.5.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = androidx.compose.ui.graphics.Color(0xFFFFC107),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = item.title,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = androidx.compose.ui.graphics.Color(0xFFF8FAFC)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = item.body,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp,
                                        color = androidx.compose.ui.graphics.Color(0xFFCBD5E1)
                                    )
                                }
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = androidx.compose.ui.graphics.Color(0xFF172554),
                                border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFF60A5FA)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "BAGIAN III — LANDASAN HUKUM (UU NO. 24 TAHUN 2007 & PERKA BNPB)",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = androidx.compose.ui.graphics.Color(0xFF93C5FD),
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        items(com.example.model.DisasterRegulationCatalog.featureLegalMappings) { mapping ->
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = androidx.compose.ui.graphics.Color(0xFF181C24)
                                ),
                                border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFF2D3748)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = androidx.compose.ui.graphics.Color(0xFF1E1E1E),
                                            border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFF60A5FA))
                                        ) {
                                            Text(
                                                text = mapping.code,
                                                fontSize = 9.5.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = androidx.compose.ui.graphics.Color(0xFF60A5FA),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = mapping.featureName,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = androidx.compose.ui.graphics.Color(0xFFF8FAFC)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Dasar Hukum: ${mapping.uu24Articles} • ${mapping.perkaBnpbRefs}\nFungsi: ${mapping.functionSummary}",
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp,
                                        color = androidx.compose.ui.graphics.Color(0xFFCBD5E1)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Ekspor PDF Resmi: Perbendaharaan Aturan & Dasar Hukum Penanggulangan Bencana
     * (UU No. 24 Tahun 2007, PP No. 21 Tahun 2008 & Peraturan Kepala BNPB)
     * terkait Penerapan Tab, Halaman Fitur, dan Fungsi Aplikasi SIPAGAR KITA.
     */
    fun exportLegalLiteracyToPdf(
        context: Context,
        officerName: String = "Pusdalops-PB BPBD Kab. Mukomuko",
        officerNip: String = "-",
        preferDirectView: Boolean = true
    ) {
        val pdfDoc = PdfDocument()
        try {
            val pageWidth = ReportExporter.A4_PAGE_WIDTH
            val pageHeight = ReportExporter.A4_PAGE_HEIGHT
            val margin = ReportExporter.STANDARD_MARGIN
            val contentWidth = pageWidth - (margin * 2f)
            val centerX = pageWidth / 2f
            val maxBottomY = pageHeight - 58f

            val settings = DocumentSettingsRepository.getCachedOrDefaultSettings(context).clamped()
            val isSandbox = com.example.training.SandboxTrainingManager.isSandboxModeActive()
            val sdf = SimpleDateFormat("dd MMMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
            val printDate = sdf.format(Date())

            var currentPageNumber = 1
            var currentPage = pdfDoc.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNumber).create()
            )
            var canvas: Canvas = currentPage.canvas
            var y = ReportExporter.drawKopSuratResmi(
                context = context,
                canvas = canvas,
                pageWidth = pageWidth,
                margin = margin,
                pageNumber = currentPageNumber,
                documentSettings = settings
            )

            val docTitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 11.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
            )
            val docSubPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 8.8f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
            )
            val metaTextPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 8.0f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
            )
            val sectionHeaderPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 9.0f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            )
            val itemTitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 8.6f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            )
            val itemBodyPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 7.9f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
            )

            fun startNewPageIfNeeded(requiredHeight: Float) {
                if (y + requiredHeight > maxBottomY) {
                    ReportExporter.drawFooterAtribusiResmi(
                        canvas = canvas,
                        pageWidth = pageWidth,
                        pageHeight = pageHeight,
                        margin = margin,
                        documentSettings = settings
                    )
                    pdfDoc.finishPage(currentPage)
                    currentPageNumber += 1
                    currentPage = pdfDoc.startPage(
                        PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNumber).create()
                    )
                    canvas = currentPage.canvas
                    if (isSandbox) {
                        ReportExporter.drawSandboxTrainingWatermark(canvas, pageWidth, pageHeight, margin)
                    }
                    y = if (isSandbox) 42f else margin + 8f
                }
            }

            fun drawSectionBanner(title: String, bgColor: Int) {
                startNewPageIfNeeded(30f)
                val rect = RectF(margin, y, pageWidth - margin, y + 22f)
                canvas.drawRoundRect(rect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(241, 245, 249) })
                canvas.drawRoundRect(rect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(148, 163, 184)
                    style = Paint.Style.STROKE
                    strokeWidth = 0.9f
                })
                canvas.drawRoundRect(
                    RectF(margin, y, margin + 4.5f, y + 22f),
                    3f,
                    3f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
                )
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = title,
                    x = margin + 12f,
                    y = y + 14.5f,
                    maxWidth = contentWidth - 22f,
                    basePaint = sectionHeaderPaint,
                    initialFontSize = 8.8f,
                    minFontSize = 7.0f
                )
                y += 28f
            }

            fun buildStaticLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
                val pdfText = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(text)
                val configuredPaint = PdfTextAutoShrinkHelper.configurePdfPaint(TextPaint(paint), letterSpacingEm = 0.03f)
                return StaticLayout.Builder.obtain(pdfText, 0, pdfText.length, configuredPaint, width.coerceAtLeast(100))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2.0f, 1.15f)
                    .setIncludePad(false)
                    .build()
            }

            fun drawLegalCard(badge: String, title: String, body: String, accentRgb: Int) {
                val innerWidth = (contentWidth - 24f).toInt()
                val titleLayout = buildStaticLayout("[$badge] $title", itemTitlePaint, innerWidth)
                val bodyLayout = buildStaticLayout(body, itemBodyPaint, innerWidth)
                val cardHeight = 10f + titleLayout.height + 4f + bodyLayout.height + 10f

                startNewPageIfNeeded(cardHeight + 8f)

                val cardRect = RectF(margin, y, pageWidth - margin, y + cardHeight)
                canvas.drawRoundRect(
                    cardRect,
                    6f,
                    6f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) }
                )
                canvas.drawRoundRect(
                    cardRect,
                    6f,
                    6f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(203, 213, 225)
                        style = Paint.Style.STROKE
                        strokeWidth = 0.8f
                    }
                )
                val accentRect = RectF(margin, y, margin + 4.5f, y + cardHeight)
                canvas.drawRoundRect(
                    accentRect,
                    3f,
                    3f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentRgb }
                )

                canvas.save()
                canvas.translate(margin + 12f, y + 8f)
                titleLayout.draw(canvas)
                canvas.restore()

                canvas.save()
                canvas.translate(margin + 12f, y + 8f + titleLayout.height + 4f)
                bodyLayout.draw(canvas)
                canvas.restore()

                y += cardHeight + 6.5f
            }

            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "PERBENDAHARAAN ATURAN & DASAR HUKUM PENANGGULANGAN BENCANA",
                x = centerX,
                y = y,
                maxWidth = contentWidth,
                basePaint = docTitlePaint,
                initialFontSize = 11.5f,
                minFontSize = 8.5f
            )
            y += 13f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "UU NO. 24 TAHUN 2007 & PERATURAN KEPALA BNPB PADA PENERAPAN TAB, FITUR & FUNGSI SIPAGAR KITA",
                x = centerX,
                y = y,
                maxWidth = contentWidth,
                basePaint = docSubPaint,
                initialFontSize = 8.6f,
                minFontSize = 6.8f
            )
            y += 14f

            val metaRect = RectF(margin, y, pageWidth - margin, y + 32f)
            canvas.drawRoundRect(metaRect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(241, 245, 249) })
            canvas.drawRoundRect(metaRect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(148, 163, 184)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            })
            val legalDocKey = com.example.model.TteDocumentCategory.buildStableKey(
                com.example.model.TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI,
                "LIT_HUKUM_PB_SIPAGAR"
            )
            val officialLegalDocNo = com.example.model.OfficialDocumentNumbering.resolveSequentialOfficialNumber(
                context = context,
                classification = com.example.model.ArchiveClassification.KEBIJAKAN_SOP,
                subTag = "LIT-HUKUM",
                documentKey = legalDocKey
            )
            val legalMetaMaxW = (contentWidth - 20f).coerceAtLeast(160f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "Nomor Dokumen : $officialLegalDocNo • Waktu Cetak : $printDate",
                x = margin + 10f,
                y = y + 12.5f,
                maxWidth = legalMetaMaxW,
                basePaint = metaTextPaint,
                initialFontSize = 8.0f,
                minFontSize = 5.8f
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = ReportExporter.resolveOfficerMetaTextForMode(
                    context = context,
                    officialText = "Sumber Referensi : UU No. 24/2007, PP No. 21/2008, Perka BNPB, UU No. 43/2009 (Kearsipan), UU ITE & SPBE | Pencetak: ${officerName.ifBlank { "Petugas Pusdalops-PB" }}",
                    publicModeText = "Sumber Referensi : UU No. 24/2007, PP No. 21/2008, Perka BNPB, UU No. 43/2009 (Kearsipan), UU ITE & SPBE | Akses Publik: Mode Warga"
                ),
                x = margin + 10f,
                y = y + 24.5f,
                maxWidth = legalMetaMaxW,
                basePaint = metaTextPaint,
                initialFontSize = 8.0f,
                minFontSize = 5.4f
            )
            y += 40f

            drawSectionBanner(
                title = "BAGIAN I — PEMETAAN TAB, HALAMAN FITUR & FUNGSI APLIKASI TERHADAP DASAR HUKUM",
                bgColor = Color.rgb(30, 64, 175)
            )
            com.example.model.DisasterRegulationCatalog.featureLegalMappings.forEach { item ->
                val extraLegalLine = if (item.additionalLegalRefs.isNotBlank()) {
                    "\nKearsipan, SPBE & TTE: ${item.additionalLegalRefs}"
                } else {
                    ""
                }
                drawLegalCard(
                    badge = item.code,
                    title = item.featureName,
                    body = "Fungsi: ${item.functionSummary}\nUU 24/2007: ${item.uu24Articles}\nPerka BNPB: ${item.perkaBnpbRefs}$extraLegalLine\nLiterasi & Kajian: ${item.literacyNote}",
                    accentRgb = if (item.targetTabIndex != null && item.code.startsWith("TAB")) {
                        Color.rgb(2, 132, 199)
                    } else {
                        Color.rgb(21, 128, 61)
                    }
                )
            }

            y += 4f
            drawSectionBanner(
                title = "BAGIAN II — PASAL-PASAL KUNCI UU NO. 24 TAHUN 2007 TENTANG PENANGGULANGAN BENCANA",
                bgColor = Color.rgb(15, 23, 42)
            )
            com.example.model.DisasterRegulationCatalog.uu24Articles.forEach { art ->
                drawLegalCard(
                    badge = art.articleRef,
                    title = "${art.title} (${art.phaseTag})",
                    body = "Substansi Aturan: ${art.summary}\nPenerapan di SIPAGAR KITA: ${art.sipagarImplementation}",
                    accentRgb = Color.rgb(220, 38, 38)
                )
            }

            y += 4f
            drawSectionBanner(
                title = "BAGIAN III — PERBENDAHARAAN PERATURAN KEPALA BNPB (PERKA / PERATURAN BNPB)",
                bgColor = Color.rgb(21, 128, 61)
            )
            com.example.model.DisasterRegulationCatalog.bnpbRegulations.forEach { reg ->
                drawLegalCard(
                    badge = reg.categoryTag,
                    title = "${reg.regulationNumber} — ${reg.title}",
                    body = "Ruang Lingkup: ${reg.scopeSummary}\nPenerapan Fitur: ${reg.appliedModules}",
                    accentRgb = Color.rgb(217, 119, 6)
                )
            }

            y += 4f
            drawSectionBanner(
                title = "BAGIAN IV — LITERASI & DASAR HUKUM KEARSIPAN DIGITAL, SPBE, TATA NASKAH DINAS & TTE",
                bgColor = Color.rgb(180, 83, 9)
            )
            com.example.model.DisasterRegulationCatalog.digitalArchivingRegulations.forEach { reg ->
                drawLegalCard(
                    badge = reg.categoryTag,
                    title = "${reg.regulationNumber} — ${reg.title}",
                    body = "Pokok Pengaturan: ${reg.scopeSummary}\nKajian & Rasional: ${reg.studyAndRationale}\nPenerapan Fitur: ${reg.appliedModules}",
                    accentRgb = Color.rgb(13, 148, 136)
                )
            }

            // Blok Pengesahan Pejabat / Administrator (ruang tengah proporsional untuk dropdown/stempel QR TTE)
            val resolvedLegalOfficer = DocumentSettingsRepository.resolveOfficerIdentity(
                context = context,
                rawName = officerName,
                rawNip = officerNip,
                settings = settings
            )
            val legalSigBoxH = 106f
            startNewPageIfNeeded(legalSigBoxH + 16f)
            y += 6f
            val legalSigW = contentWidth * 0.44f
            val legalSigBox = RectF(pageWidth - margin - legalSigW, y, pageWidth - margin, y + legalSigBoxH)
            canvas.drawRoundRect(legalSigBox, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) })
            canvas.drawRoundRect(legalSigBox, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            })
            val legalSigCenterX = legalSigBox.centerX()
            val legalSigMaxW = (legalSigW - 12f).coerceAtLeast(80f)
            val legalSigBoldCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 7.2f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val legalSigSubCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 6.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val approvedLegalTte = try {
                val repo = com.example.data.repository.TteApprovalRepository.getInstance(context)
                repo.allRequests.value.firstOrNull { rec ->
                    rec.isApproved &&
                        rec.docId.isNotBlank() &&
                        rec.mailId.equals(legalDocKey, ignoreCase = true)
                }
            } catch (_: Exception) {
                null
            }
            val legalSigState = ReportExporter.resolveDocumentSignatureBoxState(
                context = context,
                defaultRoleTitle = "Pejabat / Manajer Pusdalops-PB",
                resolvedOfficer = resolvedLegalOfficer,
                approvedTte = approvedLegalTte
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = legalSigState.headerText,
                x = legalSigCenterX,
                y = legalSigBox.top + 11.5f,
                maxWidth = legalSigMaxW,
                basePaint = legalSigBoldCenter,
                initialFontSize = 7.0f,
                minFontSize = 5.4f
            )
            legalSigState.approvedTte?.let { tte ->
                TteSignaturePlacementStandard.drawQrCenteredInBounds(
                    canvas = canvas,
                    centerXPt = legalSigCenterX,
                    topPt = legalSigBox.top + 16f,
                    bottomPt = legalSigBox.bottom - 23f,
                    maxWidthPt = legalSigMaxW,
                    verifyUrl = tte.effectiveVerifyUrl,
                    preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
                )
            }
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = legalSigState.primaryText,
                x = legalSigCenterX,
                y = legalSigBox.bottom - 14.5f,
                maxWidth = legalSigMaxW,
                basePaint = Paint(legalSigBoldCenter).apply { isUnderlineText = legalSigState.showOfficerIdentity },
                initialFontSize = 7.2f,
                minFontSize = 5.5f
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = legalSigState.secondaryText,
                x = legalSigCenterX,
                y = legalSigBox.bottom - 5.5f,
                maxWidth = legalSigMaxW,
                basePaint = legalSigSubCenter,
                initialFontSize = 6.5f,
                minFontSize = 5.0f
            )

            ReportExporter.drawFooterAtribusiResmi(
                canvas = canvas,
                pageWidth = pageWidth,
                pageHeight = pageHeight,
                margin = margin,
                documentSettings = settings
            )
            pdfDoc.finishPage(currentPage)

            val legalSignAnchor = TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                slotTag = TteSignaturePlacementStandard.SLOT_RIGHT_PANEL,
                pageIndex = (currentPageNumber - 1).coerceAtLeast(0),
                centerXPt = legalSigCenterX,
                topPt = legalSigBox.top + 16f,
                bottomPt = legalSigBox.bottom - 23f,
                maxWidthPt = legalSigMaxW,
                preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
            )
            val fileName = "Literasi_Dasar_Hukum_UU24_2007_Perka_BNPB_SIPAGAR_KITA.pdf"
            val exportDir = File(context.cacheDir, "exported_reports").apply {
                if (!exists()) mkdirs()
            }
            val pdfFile = File(exportDir, fileName)
            FileOutputStream(pdfFile).use { out ->
                pdfDoc.writeTo(out)
            }
            TteSignaturePlacementStandard.appendAnchorsToPdfFile(pdfFile, listOf(legalSignAnchor))

            savePdfToPublicDownloads(context, pdfFile, fileName)

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
            if (preferDirectView) {
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    context.startActivity(viewIntent)
                    Toast.makeText(
                        context,
                        "Berhasil! PDF Dasar Hukum & Literasi PB disimpan di Downloads/$fileName.",
                        Toast.LENGTH_LONG
                    ).show()
                    return
                } catch (_: Exception) {
                }
            }

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Literasi Dasar Hukum UU 24/2007 & Perka BNPB — SIPAGAR KITA")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Terlampir dokumen PDF Perbendaharaan Aturan UU No. 24 Tahun 2007 & Peraturan Kepala BNPB terkait penerapan Tab, Halaman Fitur, dan Fungsi Aplikasi SIPAGAR KITA."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(shareIntent, "Buka / Bagikan PDF Literasi Dasar Hukum").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Gagal membuat PDF Dasar Hukum: ${e.localizedMessage}",
                Toast.LENGTH_LONG
            ).show()
        } finally {
            try {
                pdfDoc.close()
            } catch (_: Exception) {
            }
        }
    }

    // =========================================================================================
    // DOKUMEN 2: NASKAH KEYNOTE SPEAKER & CEO — RILIS PERDANA SIPAGAR KITA
    // (POLOS TANPA KOP SURAT — LANGSUNG JUDUL PRESENTASI, NON-TEKNIS, PADAT & MENGESANKAN AUDIENS)
    // =========================================================================================
    val keynoteLaunchingItems: List<DocSectionItem> = listOf(
        DocSectionItem(
            badgeCode = "PEMBUKAAN",
            title = "Visi Utama: Sistem Informasi & Komando Terpadu Kebencanaan dalam Satu Genggaman",
            body = "Yang terhormat Bupati dan Wakil Bupati Mukomuko Bapak CHOIRUL HUDA dan Bapak RAHMADI AB, jajaran Forkopimda, para Kepala OPD, Camat, Kepala Desa, rekan-rekan Relawan, serta hadirin sekalian. Bencana tidak pernah memberi jadwal, namun kesiapsiagaan adalah keputusan yang bisa kita ambil hari ini. SIPAGAR KITA — Sistem Informasi & Komando Terpadu Kebencanaan PUSDALOPS-PB BPBD Kabupaten Mukomuko — hadir bukan sekadar sebagai aplikasi di layar ponsel, melainkan sebagai perisai keselamatan bersama yang menghubungkan setiap keluarga di 15 Kecamatan Kabupaten Mukomuko langsung ke pusat komando penyelamatan daerah dalam hitungan detik.",
            accentRgb = Color.rgb(30, 64, 175)
        ),
        DocSectionItem(
            badgeCode = "URGENSI & REALITAS",
            title = "Risiko Multibahaya Tinggi (IRBI 164,32), Keterbatasan Sarpras (IKD 0,29) & Solusi Tanpa Beban Alat Mahal",
            body = "Bentang Wilayah Luas dengan Risiko Multibahaya Tinggi: Berdasarkan Dokumen KRB Kabupaten Mukomuko 2026–2030, Kabupaten Mukomuko memiliki skor Indeks Risiko Bencana Indonesia (IRBI) 164,32 (Kelas Risiko TINGGI) dengan 205.602 jiwa penduduk terpapar di 15 kecamatan (151 desa/kelurahan) dan potensi kerugian multibahaya mencapai Rp 6,74 Triliun.\nRealitas Keterbatasan Sarana & Prasarana (Sarpras) BPBD Mukomuko: Di tengah ancaman tersebut, Indeks Kapasitas Daerah (IKD) Kabupaten Mukomuko masih berada di angka 0,29 (Kategori RENDAH). BPBD Mukomuko menghadapi keterbatasan nyata dari sisi Sarpras fisik—mulai dari terbatasnya jumlah sensor peringatan dini (Early Warning System / EWS) di lapangan, keterbatasan armada dan alat komunikasi jarak jauh, hingga keterbatasan jangkauan pantau simultan dari pesisir Samudra Hindia sampai perbukitan TNKS.\nSolusi Inovatif Tanpa Beban Pengadaan Alat Mahal: SIPAGAR KITA menjawab keterbatasan sarpras tersebut dengan mengubah ponsel Android yang sudah ada di genggaman setiap petugas dan warga menjadi jaringan sensor pelaporan bergeotag GPS, penerima alarm peringatan dini 24 jam, dan pusat komando bergerak (mobile command center).",
            accentRgb = Color.rgb(185, 28, 28)
        ),
        DocSectionItem(
            badgeCode = "KEUNGGULAN 1",
            title = "Perlindungan Dini Anti-Spam (2 Jam), Edukasi Kesiapsiagaan Acak & Audio Sirine Darurat Autentik",
            body = "Melalui SIPAGAR KITA, warga dan petugas memantau cuaca lokal 15 kecamatan, Nowcasting resmi Common Alerting Protocol (CAP XML) BMKG Bengkulu, Monitor Anomali Cuaca & Hidrometeorologi, serta Tinggi Muka Air (TMA / Peilschaal) nyata pada Bendung Air Manjunto, DAS Selagan, Air Dikit, dan Air Bantal secara 100% faktual (Zero Dummy). Demi kenyamanan tanpa spam, notifikasi Triase Kuning & Oranye dikalibrasi menjadi jeda minimal 2 jam secara kondisional (fokus Nowcasting BMKG & Anomali Hidrometeorologi, sedangkan Merah & Gempa Bengkulu tetap segera). Sistem juga dilengkapi 36 Notifikasi Edukasi Kesiapsiagaan Acak (prinsip 'Early Warning harus menghasilkan Early Action') plus Panel Cloud Pusdalops, Panduan Evakuasi Mandiri 20-20-20 dengan tombol Tes Alarm Sirene bersuara sirine darurat autentik (Wail/Yelp + pengumuman suara Bahasa Indonesia offline + getaran), serta Simulasi & Kuis Kesiapsiagaan Offline untuk 15 Kecamatan.",
            accentRgb = Color.rgb(2, 132, 199)
        ),
        DocSectionItem(
            badgeCode = "KEUNGGULAN 2",
            title = "Suara Warga 24 Jam, Validasi Anti-HOAX (Pembuktian Terbalik) hingga Bukti Penanganan TRC (Proof of Work)",
            body = "Ketika banjir, tanah longsor, atau pohon tumbang terjadi di desa, warga cukup memotret dan mengirim laporan; meski sinyal lemah, laporan tersimpan aman (Offline-First) dan otomatis terkirim begitu koneksi pulih untuk membunyikan alarm di Pusdalops-PB. Sistem dilengkapi Validasi Anti-HOAX terintegrasi Metode Pembuktian Terbalik (Cross-Check ke Kades, Lurah, atau Camat tanpa membuka identitas pelapor, alasan wajib, audit NIP, dan blokir hash SHA-256) serta Validasi Keras Proof of Work: laporan tidak dapat ditutup 'Selesai' sebelum Petugas TRC mengunggah Foto Bukti Penanganan ber-watermark GPS permanen, lengkap dengan fitur Bagikan Laporan ke WhatsApp dalam format JPG resolusi tinggi.",
            accentRgb = Color.rgb(22, 163, 74)
        ),
        DocSectionItem(
            badgeCode = "KEUNGGULAN 3",
            title = "Ruang Komando Terpadu ('Ruang Perang'), Skema Khusus SKPDB (Perka BNPB 3/2016) & Upload SK Setda",
            body = "Bagi pimpinan daerah dan petugas, SIPAGAR KITA menghadirkan Ruang Komando Taktis yang menyatukan seluruh informasi krisis dalam satu layar jernih di ponsel maupun Tablet. Saat status tanggap darurat ditetapkan berdasarkan hasil Kaji Cepat TRC, Skema Khusus SKPDB (Perka BNPB No. 3 Tahun 2016) langsung aktif mencakup Panel 2B Posko Utama & Staf Komando, penunjukan Incident Commander (IC) yang mutlak menjadi kewenangan Kepala Daerah berdasarkan hasil kaji cepat TRC, melalui Kalaksa BPBD (Bupati, Dandim, Kapolres, atau Kalaksa BPBD), penerbitan PDF Keputusan Bupati Aktivasi SKPDB ber-Kop Lambang Negara Garuda Pancasila (sesuai Perbup Mukomuko No. 16 Tahun 2024 tanpa gelar/NIP Bupati) beserta fitur Upload SK Resmi Setda tersinkron Cloud, penyiaran Notifikasi Primer Komando Puncak IC real-time, dan Sirene Peringatan Dini ber-pengaman ganda (Four-Eyes Principle) bersuara sirine darurat autentik.",
            accentRgb = Color.rgb(220, 38, 38)
        ),
        DocSectionItem(
            badgeCode = "KEUNGGULAN 4",
            title = "Distribusi Logistik Anti-Kecurangan (Scan Cepat e-KTP/NIK Terkunci) & Auto-Sinkron Sinergi ASN–Relawan",
            body = "Dalam setiap bencana, ketepatan sasaran bantuan dan akuntabilitas petugas adalah kunci kemanusiaan. SIPAGAR KITA memantau stok gudang FEFO & kapasitas posko secara transparan serta mengunci penyaluran bantuan melalui Scan Cepat e-KTP / NIK Terkunci Anti-Kecurangan (Wajib Scan — Non-Manual, ML Kit Play Services OCR ringan tanpa pernah menyimpan foto KTP warga sesuai UU PDP No. 27/2022), lengkap dengan validasi kode wilayah 15 Kecamatan Mukomuko (170601–170615), Pengaman KTP Luar Daerah (UU 24/2007), deteksi Lansia, Anti-Data Ganda, jalur siap-API PKS Disdukcapil, dan stempel audit 'Terkunci Scan e-KTP' di Berita Acara Stock Opname. Seluruh SPT TRC/DaLA, SPT Respon Warga, dan Surat Jalan otomatis mensinkronkan Nama & NIP ASN dari direktori resmi 34 ASN BPBD serta Relawan terverifikasi ber-ID Relawan.",
            accentRgb = Color.rgb(217, 119, 6)
        ),
        DocSectionItem(
            badgeCode = "KEUNGGULAN 5",
            title = "Berpijak Kokoh pada Amanat UU No. 24 Tahun 2007, Peraturan Kepala BNPB & Trilogi Kebijakan Daerah",
            body = "Hadirin sekalian, SIPAGAR KITA merupakan wujud nyata penerapan Undang-Undang Nomor 24 Tahun 2007 tentang Penanggulangan Bencana, UU PDP Nomor 27 Tahun 2022, PP Nomor 21 Tahun 2008, 13 Peraturan Kepala BNPB (termasuk Perka BNPB No. 3/2016 tentang SKPDB), Tata Naskah Dinas Permendagri No. 1/2023, No. 83/2022 & Perbup Mukomuko No. 16 Tahun 2024, serta Trilogi Kebijakan Daerah (KRB 2026–2030, RPB 2025–2029, dan Perda RTRW No. 12 Tahun 2025). Developer telah merancang dan memetakan setiap Tab 0–12 dan setiap Modul ke UU No. 24 Tahun 2007, Perka BNPB, KRB, RPB, serta Perda RTRW terkait — hal yang paling dicari oleh auditor atau tim Kominfo karena membuktikan bahwa aplikasi ini secara \"by design\" patuh hukum, lengkap dengan 7 Langkah Penguatan Lokal Khas Kabupaten Mukomuko dan 8 Langkah Kesiapsiagaan Nasional dalam bahasa rilis resmi maupun laporan berjenjang kepada Pimpinan.",
            accentRgb = Color.rgb(124, 58, 237)
        ),
        DocSectionItem(
            badgeCode = "KEUNGGULAN 6",
            title = "Tata Kelola Baku SOP 5 Bab & Pemisahan Otomatis Folder Arsip Bulanan Laporan Harian Siap Audit",
            body = "Agar keberlanjutan sistem dan akuntabilitas pemeriksaan/audit terjaga lintas periode, SIPAGAR KITA dilengkapi SOP Resmi 5 Bab (${SopOperasionalSipagarPdfExporter.DOCUMENT_NUMBER}) serta fitur Rollover Kearsipan Bulanan Otomatis: setiap memasuki tanggal 1 bulan berikutnya, seluruh Laporan Harian Pusdalops-PB bulan lalu yang telah disahkan dengan TTE otomatis dipisahkan ke dalam Folder Arsip Bulanan tersendiri, lengkap dengan Halaman Sampul (Cover) Resmi Rekapitulasi Bulanan dan opsi Cetak Fisik Bundel Laporan A4 maupun Lembar Bukti Audit TTE untuk keperluan pemeriksaan.",
            accentRgb = Color.rgb(5, 150, 105)
        ),
        DocSectionItem(
            badgeCode = "KEUNGGULAN 7",
            title = "Standar 1-Klik Arsip/Cetak + TTE Berjenjang (Slide Kolom Kiri) & Akun Demo Bersama BPBD se-Indonesia",
            body = "Seluruh 14 kategori dokumen pengesahan BPBD Kabupaten Mukomuko menerapkan TTE Internal BPBD QR Code berjenjang dengan standar penempatan koordinat presisi (`TteSignaturePlacementStandard`) serta opsi Slide ON/OFF Kolom TTE Kiri pada Rilis & Laporan Berjenjang J1–J4, dengan verifikasi QR Code terbuka bagi publik. Selain itu, SIPAGAR KITA menyediakan Akun Demo Bersama BPBD ber-mode Sandbox Terisolasi penuh sehingga BPBD dan pegiat kebencanaan se-Indonesia dapat melakukan studi tiru dan menguji seluruh alur Lapor–Tanggap secara aman tanpa menyentuh server operasional Mukomuko.",
            accentRgb = Color.rgb(30, 64, 175)
        ),
        DocSectionItem(
            badgeCode = "KEUNGGULAN 8",
            title = "Ekosistem 6 Klaster Komando TRC (Tab 0–22): Mesh Offline, Kesehatan Posko, Rehab, Donasi TTE, EWS IoT & Routing Dinamis",
            body = "Pada rilis v${com.example.BuildConfig.VERSION_NAME} (Build ${com.example.BuildConfig.VERSION_CODE} • Room v43), layar Komando TRC terstruktur dalam 6 Klaster Induk (Tab 0–22+): mencakup Mesh Offline TRC berbasis Nearby Connections (Fix Error 8032) lengkap dengan Mesh Chat TRC MVP (channel GENERAL, multi-hop maks 5 hop, balas/salin, badge unread, audit log & retensi 30 hari), Inventaris Aset TRC ber-QR/GPS, Surveilans Kesehatan & Psikososial Posko (WASPADA_KLB & rujukan IGD), Kapasitas Shelter Real-Time, Koordinasi Klaster OPD RBAC, Rehabilitasi Rumah Pasca-DALA, Manajemen Donasi CSR ber-Kwitansi TTE QR Petugas Login, Portal Transparansi Publik Non-PII patuh UU PDP, Sensor EWS IoT, Overlay Zonasi GeoJSON KRB, Pemeliharaan Alat Berat BPBD, dan Routing Evakuasi Dinamis.",
            accentRgb = Color.rgb(16, 185, 129)
        ),
        DocSectionItem(
            badgeCode = "KEUNGGULAN 9",
            title = "Rangkaian Lengkap v2.1.1–v2.1.2: Dapur/WASH, Rapid TTE, Siklus SK, RFL/DVI, BTT/DSP, Huntara, Ternak, Destana & Evakuasi Rentan",
            body = "Seluruh modul darurat lanjutan kini aktif dan diamankan aturan Cloud Firestore produksi yang telah diterapkan (deploy): Dapur Umum & WASH Posko (Tab 16 • guard Demo/Sandbox, input porsi cepat, validasi jamban berfungsi), Cetak PDF/TTE QR Form Kaji Cepat Ketua TRC, Siklus Waktu Resmi Status Keadaan Darurat (Room v25 di Tab 0 SKPDB), RFL/PHK & Antemortem DVI aman UU PDP (Tab 17), Realisasi Anggaran BTT & DSP dengan pemisahan SPJ (Tab 18 • dikecualikan dari Laporan Harian), Huntara & Perlindungan Rentan GEDSI/Disabilitas/GBV/CFS anonim (Tab 19), Evakuasi Ternak & Aset Mata Pencaharian (Tab 20), Destana 20 Indikator, KSB & SPAB (Tab 21), serta Daftar Prioritas Evakuasi Warga Rentan Pra-Bencana By-Name By-Address bermasking bawaan UU PDP (Tab 22 • Room v31). Melalui CrossModuleOpsAggregator, seluruh aktivitas operasional lintas modul otomatis tersaji bagi pimpinan di Laporan Harian Pusdalops & PDF (RFL/GBV/Rentan hanya angka agregat anonim, sedangkan BTT & DSP tetap terpisah sebagai tanggung jawab keuangan spesifik).",
            accentRgb = Color.rgb(2, 132, 199)
        ),
        DocSectionItem(
            badgeCode = "PENUTUP & RILIS",
            title = "Pernyataan Pengembang, Filosofi Pengabdian (Zero APBD) & Aplikasi Rujukan Dual-Entry",
            body = "Hadirin yang kami muliakan, SIPAGAR KITA lahir dari ketulusan dan kemandirian (Zero APBD) untuk menjawab keterbatasan sarpras dengan inovasi teknologi. Kami menyatakan dan meyakini SIPAGAR KITA sebagai pionir Aplikasi Rujukan resmi informasi kebencanaan, pelaporan, dan komando terpadu bagi masyarakat, petugas, dan pemangku kebijakan di Kabupaten Mukomuko yang bersifat Dual-Entry—berani melampaui capaian aplikasi kebencanaan konvensional yang hanya berfokus pada satu aspek penilaian dan capaian tertentu. Ketika hak pengelolaannya diserahkan kepada Pusdalops-PB BPBD Kabupaten Mukomuko, aplikasi ini bukan untuk mengambil alih peran ASN, melainkan menjadi perisai (Pagar) yang memperkuat pengabdian ASN dan melindungi keselamatan seluruh masyarakat Kabupaten Mukomuko. Dari desa terjauh hingga meja komando pimpinan daerah, kita berdiri dalam satu barisan — Lebih Cepat Merespons, Lebih Tepat Melindungi, dan Lebih Tangguh Bangkit Bersama!",
            accentRgb = Color.rgb(15, 118, 110)
        )
    )

    val keynoteLegalPillars: List<Pair<String, String>> = listOf(
        "Prabencana, EWS & Hak Informasi Warga (Tab 0, 2, 4–12)" to
            "UU No. 24/2007 Pasal 26, 35–36, 44–47 • UU PDP No. 27/2022 • PP No. 21/2008 • Perka BNPB No. 2/2012 (KRB), No. 1/2025 & 3/2026 (Renas/RPBD), No. 1/2018 (EWS), No. 13/2010 & 7/2015 (Evakuasi)",
        "Tanggap Darurat, Pusdalops-PB, SKPDB/ICS & Tata Naskah Dinas" to
            "UU No. 24/2007 Pasal 18–21, 27, 48–50 • Perka BNPB No. 15/2012 (Pusdalops-PB), No. 3/2016 (SKPDB/ICS), No. 9/2008 (TRC), No. 8/2019 (Satu Data Bencana) • Permendagri No. 1/2023 & Perbup Mukomuko No. 16/2024 (Tata Naskah Dinas)",
        "Logistik Anti-Kecurangan, Posko GEDSI, Relawan & Pascabencana DaLA" to
            "UU No. 24/2007 Pasal 51–55, 57–65, 74–75 • UU PDP No. 27/2022 • Perka BNPB No. 13/2008 & 18/2009 (Logistik), No. 14/2014 (Disabilitas), No. 17/2011 & 1/2012 (Relawan/Destana), No. 15/2011 & 5/2017 (Jitupasna/R3P)"
    )

    /**
     * Ekspor PDF Dokumen 2: Naskah Keynote Speaker & CEO pada Acara Launching Perdana SIPAGAR KITA.
     * CATATAN WAJIB: Dokumen POLOS TANPA KOP SURAT, langsung diawali Judul Presentasi di bagian atas.
     */
    fun exportKeynoteLaunchingToPdf(
        context: Context,
        preferDirectView: Boolean = true,
        shareAfterExport: Boolean = true
    ): File? {
        val pdfDoc = PdfDocument()
        try {
            val pageWidth = ReportExporter.A4_PAGE_WIDTH
            val pageHeight = ReportExporter.A4_PAGE_HEIGHT
            val margin = ReportExporter.STANDARD_MARGIN
            val contentWidth = pageWidth - (margin * 2f)
            val centerX = pageWidth / 2f
            val maxBottomY = pageHeight - 46f

            val isSandbox = com.example.training.SandboxTrainingManager.isSandboxModeActive()
            val sdf = SimpleDateFormat("dd MMMM yyyy", Locale.forLanguageTag("id-ID"))
            val launchDate = sdf.format(Date())

            var currentPageNumber = 1
            var currentPage = pdfDoc.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNumber).create()
            )
            var canvas: Canvas = currentPage.canvas
            if (isSandbox) {
                ReportExporter.drawSandboxTrainingWatermark(canvas, pageWidth, pageHeight, margin)
            }
            var y = if (isSandbox) 44f else margin + 12f

            val overlinePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 8.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    letterSpacing = 0.08f
                }
            )
            val mainTitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 15.0f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
            )
            val subTitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
            )
            val roleMetaPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 8.2f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                }
            )
            val itemTitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            )
            val itemBodyPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 8.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
            )
            val plainFooterPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 7.8f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                }
            )

            fun drawPlainFooter(pageNo: Int) {
                canvas.drawLine(
                    margin,
                    pageHeight - 34f,
                    pageWidth - margin,
                    pageHeight - 34f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(226, 232, 240)
                        strokeWidth = 0.8f
                    }
                )
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = "Presentasi Keynote SIPAGAR KITA ($DEV_KEYNOTE_DOCUMENT_NUMBER) • Pribadi Developer (ARSITEK SISTEM) • Hal. $pageNo",
                    x = centerX,
                    y = pageHeight - 22f,
                    maxWidth = contentWidth,
                    basePaint = plainFooterPaint,
                    initialFontSize = 7.4f,
                    minFontSize = 5.6f
                )
            }

            fun startNewPageIfNeeded(requiredHeight: Float) {
                if (y + requiredHeight > maxBottomY) {
                    drawPlainFooter(currentPageNumber)
                    pdfDoc.finishPage(currentPage)
                    currentPageNumber += 1
                    currentPage = pdfDoc.startPage(
                        PdfDocument.PageInfo.Builder(pageWidth, pageHeight, currentPageNumber).create()
                    )
                    canvas = currentPage.canvas
                    if (isSandbox) {
                        ReportExporter.drawSandboxTrainingWatermark(canvas, pageWidth, pageHeight, margin)
                    }
                    y = if (isSandbox) 44f else margin + 12f
                }
            }

            fun buildStaticLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
                val pdfText = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(text)
                val configuredPaint = PdfTextAutoShrinkHelper.configurePdfPaint(TextPaint(paint), letterSpacingEm = 0.03f)
                return StaticLayout.Builder.obtain(pdfText, 0, pdfText.length, configuredPaint, width.coerceAtLeast(100))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2.5f, 1.18f)
                    .setIncludePad(false)
                    .build()
            }

            // HEADER PRESENTASI POLOS (DOKUMEN PRIBADI DEVELOPER — TANPA KOP DINAS)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "KEYNOTE PRESENTATION • DOKUMEN PRIBADI DEVELOPER (ARSITEK SISTEM)",
                x = centerX,
                y = y,
                maxWidth = contentWidth,
                basePaint = overlinePaint,
                initialFontSize = 8.4f,
                minFontSize = 6.5f
            )
            y += 18f

            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "SIPAGAR KITA: PERISAI KESELAMATAN & KETANGGUHAN BENCANA",
                x = centerX,
                y = y,
                maxWidth = contentWidth,
                basePaint = mainTitlePaint,
                initialFontSize = 14.5f,
                minFontSize = 10.5f
            )
            y += 14f

            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "Paparan Pengembang Mandiri kepada Pemerintah Daerah / BPBD — Kemampuan, Keunggulan & Dampak Nyata",
                x = centerX,
                y = y,
                maxWidth = contentWidth,
                basePaint = subTitlePaint,
                initialFontSize = 9.2f,
                minFontSize = 7.2f
            )
            y += 13f

            val keynoteDocKey = com.example.model.TteDocumentCategory.buildStableKey(
                com.example.model.TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI,
                "KEYNOTE_LAUNCHING_SIPAGAR"
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "Ref. Developer : $DEV_KEYNOTE_DOCUMENT_NUMBER • SIPAGAR KITA v${com.example.BuildConfig.VERSION_NAME} • Kepada: Pemerintah / BPBD Kab. Mukomuko • $launchDate",
                x = centerX,
                y = y,
                maxWidth = contentWidth,
                basePaint = roleMetaPaint,
                initialFontSize = 7.8f,
                minFontSize = 5.6f
            )
            y += 12f

            // Garis pembatas elegan di bawah Judul Presentasi
            canvas.drawLine(
                margin,
                y,
                pageWidth - margin,
                y,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(30, 64, 175)
                    strokeWidth = 1.5f
                }
            )
            y += 16f

            keynoteLaunchingItems.forEach { item ->
                val innerWidth = (contentWidth - 26f).toInt()
                val titleText = "[${item.badgeCode}]  ${item.title}"
                val titleLayout = buildStaticLayout(titleText, itemTitlePaint, innerWidth)
                val bodyLayout = buildStaticLayout(item.body, itemBodyPaint, innerWidth)
                val cardHeight = 12f + titleLayout.height + 6f + bodyLayout.height + 12f

                startNewPageIfNeeded(cardHeight + 10f)

                val cardRect = RectF(margin, y, pageWidth - margin, y + cardHeight)
                canvas.drawRoundRect(
                    cardRect,
                    7f,
                    7f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) }
                )
                canvas.drawRoundRect(
                    cardRect,
                    7f,
                    7f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(203, 213, 225)
                        style = Paint.Style.STROKE
                        strokeWidth = 0.9f
                    }
                )
                val accentRect = RectF(margin, y, margin + 5f, y + cardHeight)
                canvas.drawRoundRect(
                    accentRect,
                    3.5f,
                    3.5f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = item.accentRgb }
                )

                canvas.save()
                canvas.translate(margin + 14f, y + 10f)
                titleLayout.draw(canvas)
                canvas.restore()

                canvas.save()
                canvas.translate(margin + 14f, y + 10f + titleLayout.height + 5f)
                bodyLayout.draw(canvas)
                canvas.restore()

                y += cardHeight + 9f
            }

            // Ringkasan Payung Hukum Eksekutif (UU 24/2007, PP 21/2008, Perka BNPB & Trilogi Kebijakan Daerah)
            val legalHeaderLayout = buildStaticLayout(
                "PAYUNG HUKUM NASIONAL, PERDA RTRW & REGULASI BNPB DALAM SIPAGAR KITA (TAB 0–12 & 8 MODUL)",
                itemTitlePaint,
                (contentWidth - 26f).toInt()
            )
            val legalBodyText = keynoteLegalPillars.joinToString("\n") { (pillar, laws) ->
                "• $pillar: $laws"
            }
            val legalBodyLayout = buildStaticLayout(
                legalBodyText,
                itemBodyPaint,
                (contentWidth - 26f).toInt()
            )
            val legalCardHeight = 12f + legalHeaderLayout.height + 6f + legalBodyLayout.height + 12f
            startNewPageIfNeeded(legalCardHeight + 10f)
            val legalRect = RectF(margin, y, pageWidth - margin, y + legalCardHeight)
            canvas.drawRoundRect(
                legalRect,
                7f,
                7f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(239, 246, 255) }
            )
            canvas.drawRoundRect(
                legalRect,
                7f,
                7f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(30, 64, 175)
                    style = Paint.Style.STROKE
                    strokeWidth = 1.0f
                }
            )
            canvas.save()
            canvas.translate(margin + 13f, y + 10f)
            legalHeaderLayout.draw(canvas)
            canvas.restore()
            canvas.save()
            canvas.translate(margin + 13f, y + 10f + legalHeaderLayout.height + 6f)
            legalBodyLayout.draw(canvas)
            canvas.restore()
            y += legalCardHeight + 8f

            // Blok Pengesahan Pimpinan / Presenter Keynote (ruang tengah proporsional untuk stempel QR TTE)
            val approvedKeynoteTte = try {
                val repo = com.example.data.repository.TteApprovalRepository.getInstance(context)
                val keynoteLegacyKey = com.example.model.TteDocumentCategory.buildStableKey(
                    com.example.model.TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI,
                    "KEYNOTE_LAUNCHING_SIPAGAR_KITA"
                )
                repo.allRequests.value.firstOrNull { rec ->
                    rec.isApproved &&
                        rec.docId.isNotBlank() &&
                        (rec.mailId.equals(keynoteDocKey, ignoreCase = true) ||
                            rec.mailId.equals(keynoteLegacyKey, ignoreCase = true))
                }
            } catch (_: Exception) {
                null
            }
            val keynoteSigBoxH = 106f
            startNewPageIfNeeded(keynoteSigBoxH + 16f)
            y += 6f
            val keynoteSigW = contentWidth * 0.44f
            val keynoteSigBox = RectF(pageWidth - margin - keynoteSigW, y, pageWidth - margin, y + keynoteSigBoxH)
            canvas.drawRoundRect(keynoteSigBox, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) })
            canvas.drawRoundRect(keynoteSigBox, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            })
            val keynoteSigCenterX = keynoteSigBox.centerX()
            val keynoteSigMaxW = (keynoteSigW - 12f).coerceAtLeast(80f)
            val keynoteSigBoldCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 7.2f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val keynoteSigSubCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 6.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val keynoteSigState = ReportExporter.resolveDeveloperDocumentSignatureBoxState(
                approvedTte = approvedKeynoteTte
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = keynoteSigState.headerText,
                x = keynoteSigCenterX,
                y = keynoteSigBox.top + 11.5f,
                maxWidth = keynoteSigMaxW,
                basePaint = keynoteSigBoldCenter,
                initialFontSize = 7.0f,
                minFontSize = 5.4f
            )
            val keynoteSlotTop = keynoteSigBox.top + 16f
            val keynoteSlotBottom = keynoteSigBox.bottom - 23f
            val keynoteSignAnchor = TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                slotTag = TteSignaturePlacementStandard.SLOT_RIGHT_PANEL,
                pageIndex = (currentPageNumber - 1).coerceAtLeast(0),
                centerXPt = keynoteSigCenterX,
                topPt = keynoteSlotTop,
                bottomPt = keynoteSlotBottom,
                maxWidthPt = keynoteSigMaxW,
                preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
            )
            keynoteSigState.approvedTte?.let { tte ->
                TteSignaturePlacementStandard.drawQrCenteredInBounds(
                    canvas = canvas,
                    centerXPt = keynoteSigCenterX,
                    topPt = keynoteSlotTop,
                    bottomPt = keynoteSlotBottom,
                    maxWidthPt = keynoteSigMaxW,
                    verifyUrl = tte.effectiveVerifyUrl,
                    preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
                )
            }
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = keynoteSigState.primaryText,
                x = keynoteSigCenterX,
                y = keynoteSigBox.bottom - 14.5f,
                maxWidth = keynoteSigMaxW,
                basePaint = Paint(keynoteSigBoldCenter).apply { isUnderlineText = keynoteSigState.showOfficerIdentity },
                initialFontSize = 7.2f,
                minFontSize = 5.5f
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = keynoteSigState.secondaryText,
                x = keynoteSigCenterX,
                y = keynoteSigBox.bottom - 5.5f,
                maxWidth = keynoteSigMaxW,
                basePaint = keynoteSigSubCenter,
                initialFontSize = 6.5f,
                minFontSize = 5.0f
            )

            drawPlainFooter(currentPageNumber)
            pdfDoc.finishPage(currentPage)

            val fileName = "Keynote_Launching_Perdana_SIPAGAR_KITA.pdf"
            val exportDir = File(context.cacheDir, "exported_reports").apply {
                if (!exists()) mkdirs()
            }
            val pdfFile = File(exportDir, fileName)
            FileOutputStream(pdfFile).use { out ->
                pdfDoc.writeTo(out)
            }
            TteSignaturePlacementStandard.appendAnchorsToPdfFile(pdfFile, listOf(keynoteSignAnchor))

            savePdfToPublicDownloads(context, pdfFile, fileName)

            if (!shareAfterExport) {
                return pdfFile
            }

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
            if (preferDirectView) {
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    context.startActivity(viewIntent)
                    Toast.makeText(
                        context,
                        "Berhasil! PDF Keynote Launching disimpan di Downloads/$fileName & dibuka.",
                        Toast.LENGTH_LONG
                    ).show()
                    return pdfFile
                } catch (_: Exception) {
                }
            }

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "Presentasi Keynote & Rilis Perdana SIPAGAR KITA"
                )
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Terlampir dokumen PDF Naskah Keynote Speaker pada Acara Perkenalan dan Rilis Perdana Aplikasi SIPAGAR KITA."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(shareIntent, "Buka / Bagikan PDF Keynote Launching").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Toast.makeText(
                context,
                "PDF Keynote Launching disimpan di folder Downloads/$fileName!",
                Toast.LENGTH_LONG
            ).show()
            return pdfFile
        } catch (e: Exception) {
            if (shareAfterExport) {
                Toast.makeText(
                    context,
                    "Gagal membuat PDF Keynote Launching: ${e.localizedMessage}",
                    Toast.LENGTH_LONG
                ).show()
            }
            return null
        } finally {
            try {
                pdfDoc.close()
            } catch (_: Exception) {
            }
        }
    }

    @Composable
    fun KeynoteLaunchingPreviewDialog(
        onDismiss: () -> Unit
    ) {
        val context = androidx.compose.ui.platform.LocalContext.current
        com.example.ui.components.BalancedModalDialog(
            onDismissRequest = onDismiss,
            horizontalMargin = 10.dp,
            extraVerticalMargin = 8.dp,
            maxWidth = 640.dp
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = androidx.compose.ui.graphics.Color(0xFF0F141A),
                border = BorderStroke(1.5.dp, androidx.compose.ui.graphics.Color(0xFF38BDF8)),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header Dialog Polos Langsung Judul Presentasi
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(androidx.compose.ui.graphics.Color(0xFF14181F))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "KEYNOTE SPEAKER • PAPARAN UTAMA & RILIS",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = androidx.compose.ui.graphics.Color(0xFF38BDF8)
                            )
                            Text(
                                text = "Dokumen Pribadi Developer (ARSITEK SISTEM) • Polos Tanpa Kop Dinas",
                                fontSize = 10.5.sp,
                                color = androidx.compose.ui.graphics.Color(0xFF94A3B8)
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup",
                                tint = androidx.compose.ui.graphics.Color.White
                            )
                        }
                    }

                    HorizontalDivider(color = androidx.compose.ui.graphics.Color(0xFF2D3748))

                    val keynoteScope = androidx.compose.runtime.rememberCoroutineScope()
                    val keynoteCanRequestTte = androidx.compose.runtime.remember(context) {
                        val authMgr = com.example.data.local.OfficerAuthManager(context)
                        val rawRole = authMgr.getRawStoredRoleFromPrefs().ifBlank { authMgr.getOfficerRole() }
                        authMgr.isOfficerLoggedIn() &&
                            com.example.security.UserRole.canRequestTteForDocument(
                                role = rawRole,
                                category = com.example.model.TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI,
                                isAdminSessionActive = authMgr.isAdministratorSessionActive(),
                                isMasterAdminLoggedIn = authMgr.isAdminLoggedIn()
                            )
                    }
                    val keynoteDocKey = com.example.model.TteDocumentCategory.buildStableKey(
                        com.example.model.TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI,
                        "KEYNOTE_LAUNCHING_SIPAGAR"
                    )
                    val keynoteTteSpec = com.example.model.TteDocumentDraftSpec(
                        documentKey = keynoteDocKey,
                        category = com.example.model.TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI,
                        nomorSurat = DEV_KEYNOTE_DOCUMENT_NUMBER,
                        docTitle = "Naskah Keynote Launching SIPAGAR KITA (Dev)",
                        perihal = "Naskah Paparan Utama Pengembang Mandiri (Arsitek Sistem) kepada Pimpinan Pemerintah Daerah / BPBD",
                        pengirimTujuan = "Dari: ARSITEK SISTEM (Pengembang Mandiri) • Kepada: Pimpinan Pemerintah Daerah / BPBD",
                        isDeveloperPersonalDocument = true,
                        generateDraftPdfFile = {
                            exportKeynoteLaunchingToPdf(
                                context = context,
                                preferDirectView = false,
                                shareAfterExport = false
                            ) ?: File(context.cacheDir, "Draft_Keynote_SIPAGAR_KITA.pdf")
                        }
                    )

                    // Action Bar Cetak / Unduh & Bagikan PDF Polos (+ Auto-Ajukan TTE 1-Klik)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(androidx.compose.ui.graphics.Color(0xFF181C24))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                exportKeynoteLaunchingToPdf(
                                    context = context,
                                    preferDirectView = true
                                )
                                if (keynoteCanRequestTte) {
                                    keynoteScope.launch {
                                        com.example.ui.components.autoSubmitTteSpecIfNeeded(context, keynoteTteSpec)
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = androidx.compose.ui.graphics.Color(0xFF0284C7)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "Unduh & Buka PDF Keynote",
                                tint = androidx.compose.ui.graphics.Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (keynoteCanRequestTte) "Simpan PDF + TTE" else "Simpan PDF",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = androidx.compose.ui.graphics.Color.White
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                exportKeynoteLaunchingToPdf(
                                    context = context,
                                    preferDirectView = false
                                )
                                if (keynoteCanRequestTte) {
                                    keynoteScope.launch {
                                        com.example.ui.components.autoSubmitTteSpecIfNeeded(context, keynoteTteSpec)
                                    }
                                }
                            },
                            border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFF38BDF8)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Bagikan PDF Keynote",
                                tint = androidx.compose.ui.graphics.Color(0xFF38BDF8),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (keynoteCanRequestTte) "Bagikan PDF + TTE" else "Bagikan PDF",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = androidx.compose.ui.graphics.Color(0xFFE2E8F0)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(androidx.compose.ui.graphics.Color(0xFF181C24))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        com.example.ui.components.UniversalTteActionBar(
                            spec = keynoteTteSpec,
                            darkSurface = true,
                            compact = true
                        )
                    }

                    HorizontalDivider(color = androidx.compose.ui.graphics.Color(0xFF2D3748))

                    // Isi Presentasi Keynote di Layar
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = androidx.compose.ui.graphics.Color(0xFF132032),
                                border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFF38BDF8)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "SIPAGAR KITA: PERISAI KESELAMATAN & KETANGGUHAN BENCANA",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = androidx.compose.ui.graphics.Color.White
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Paparan Utama Keynote Speaker pada Acara Perkenalan & Rilis Perdana Aplikasi",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = androidx.compose.ui.graphics.Color(0xFF7DD3FC)
                                    )
                                }
                            }
                        }

                        items(keynoteLaunchingItems) { item ->
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = androidx.compose.ui.graphics.Color(0xFF181C24)
                                ),
                                border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFF2D3748)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = androidx.compose.ui.graphics.Color(0xFF1E1E1E),
                                            border = BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFF38BDF8))
                                        ) {
                                            Text(
                                                text = item.badgeCode,
                                                fontSize = 9.5.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = androidx.compose.ui.graphics.Color(0xFF38BDF8),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = item.title,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = androidx.compose.ui.graphics.Color(0xFFF8FAFC)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = item.body,
                                        fontSize = 11.sp,
                                        lineHeight = 16.5.sp,
                                        color = androidx.compose.ui.graphics.Color(0xFFCBD5E1)
                                    )
                                }
                            }
                        }

                        item {
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = androidx.compose.ui.graphics.Color(0xFF122138)
                                ),
                                border = BorderStroke(1.2.dp, androidx.compose.ui.graphics.Color(0xFF60A5FA)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "PAYUNG HUKUM NASIONAL, PERDA RTRW & REGULASI BNPB (TAB 0–12 & 8 MODUL)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = androidx.compose.ui.graphics.Color(0xFF93C5FD)
                                    )
                                    keynoteLegalPillars.forEach { (pillar, laws) ->
                                        Text(
                                            text = "• $pillar:\n  $laws",
                                            fontSize = 10.5.sp,
                                            lineHeight = 15.sp,
                                            color = androidx.compose.ui.graphics.Color(0xFFE2E8F0)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

