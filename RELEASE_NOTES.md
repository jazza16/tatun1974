# Catatan Rilis Resmi SIPAGAR KITA v1.4.5 — "In-App SOP Kontekstual, Telemetri Resmi & Kalibrasi Laporan Harian, Peta Taktis Hemat Baterai & Proteksi SPT Relawan"

**Pusdalops-PB Badan Penanggulangan Bencana Daerah (BPBD) Kabupaten Mukomuko**  
*Versi Rilis: **v1.4.5** (versionCode 25) | Tanggal Rilis: **8 Desember 2026***

---

## Ringkasan Rilis
Rilis **SIPAGAR KITA v1.4.5 (Build 25)** menghadirkan **Fitur In-App SOP & Panduan Kontekstual** lintas seluruh modul utama dengan penempatan ikon info yang disesuaikan secara ketat tanpa mengubah tata letak UI, penguatan keamanan akses SPT Relawan berbasis **ID Perangkat (Device-ID Binding)**, optimasi **Peta Taktis WRS-NTWC & Karhutla Hemat Baterai** dengan tile caching lokal dan Dark Mode otomatis, aksi cepat tindak lanjut **Rilis Resmi Hotspot BMKG / Sipongi**, serta integrasi **Telemetri Resmi & Kalibrasi Lapangan** pada Form Laporan Harian Pusdalops.

---

## ✨ Pembaruan Terbaru pada v1.4.5 (Build 25)
- **Fitur In-App SOP & Panduan Kontekstual**:
  - Menghadirkan panduan operasional kontekstual berbasis Bottom Sheet bernomor yang dapat di-scroll dengan tombol **Mengerti** serta penyimpanan teks SOP terpisah di seluruh 9 modul utama (Laporan Warga, Logistik, Sirene, ICS, DALA & TRC, Laporan Harian, Kesekretariatan, Relawan, dan Karhutla).
- **Penempatan ikon info In-App SOP & Panduan Kontekstual telah disesuaikan secara ketat**:
  - Ikon info (20–22dp) diletakkan di ujung paling kanan AppBar untuk modul ber-AppBar dan menggunakan overlay pojok kanan atas untuk kartu tanpa AppBar sehingga tata letak, font, padding, dan elemen yang sudah ada tetap utuh tanpa terpotong atau bergeser.
- **Sinkronisasi Otomatis untuk Relawan Pendaftar: SPT pribadi relawan berbasis pencocokan ID Perangkat (*Device Binding*)**:
  - Memastikan hanya perangkat pendaftar yang cocok dengan ID Perangkat saat registrasi atau Admin Pusdalops yang dapat mengunduh dokumen SPT pribadi serta melakukan Check-in/Check-out Posko, disertai penyamaran otomatis NIK & No. HP di ruang publik.
- **Integrasi Inovasi BRIN `"Aktifkan Prediksi AI (Simulasi GEOMIMO BRIN)"`**:
  - Tersedia tombol toggle yang nonaktif secara bawaan di atas peta Monitoring Karhutla. Saat diaktifkan, peta menampilkan banner **`"AI PREDICTION ACTIVE: Data Simulasi BRIN"`**, vektor panah arah sebaran angin/asap beserta kartu prediksi risiko berbasis arsitektur *Abstraction Layer* (`GeomimoService` & `GeomimoViewModel`), serta memperbarui legenda sumber di bawah peta menjadi **`"Sumber: FIRMS, BMKG, & Prediksi AI GEOMIMO (Simulasi)"`**.
- **Optimasi Peta Geospasial Taktis (WRS-NTWC & Karhutla) Hemat Baterai & Kuota**:
  - Aktivasi tile caching lokal persisten, pergantian otomatis CartoDB Positron Light / CartoDB Dark Matter sesuai tema perangkat, pelacakan GPS *on-demand* (nonaktif secara default demi hemat baterai), serta pembersihan memori controller saat keluar peta.
- **Filter High Confidence (>80%) & Aksi Cepat "Tindak Lanjuti" Hotspot BMKG / Sipongi**:
  - Penyaringan titik panas kategori Tinggi (>80%) dan autofill langsung ke Form Laporan Harian / Laporan Warga Karhutla berdasarkan kecamatan dominan dan data rilis Sipongi BMKG.
- **Integrasi Sumber Data Resmi, Mode Kondusif Bersih & Grid Presisi 15 Kecamatan (3×5)**:
  - Form Laporan Harian dimulai bersih dalam mode default **Kondusif**, dilengkapi blok otomatis CAP XML BMKG, Anomali Hidrometeorologi 30 Hari, TMA Sungai Nyata, Referensi Gempa WRS, serta ekspor PDF/JPG resolusi tinggi berstandar TTE QR Code berjenjang.
- **Pembaruan Langsung (*In-Place Upgrade* Build 25)**:
  - Meningkatkan `versionCode` menjadi **25** (`v1.4.5`) agar petugas mudah membedakan APK terbaru dan perangkat versi sebelumnya dapat langsung memperbarui tanpa menghapus arsip laporan maupun sesi login lokal.

---

> 📄 **Riwayat lengkap seluruh versi (v1.0.0 – v1.4.5)** tersedia di berkas [`CHANGELOG.md`](./CHANGELOG.md) serta pada menu **Info Aplikasi → Riwayat Catatan Rilis Versi** di dalam aplikasi.

*Pusdalops-PB BPBD Kabupaten Mukomuko — Siaga, Tanggap, Tangguh Menghadapi Bencana.*
