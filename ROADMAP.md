# Peta Jalan Pengembangan (Product Roadmap & Backlog) — SIPAGAR KITA

Dokumen ini memuat daftar rencana pengembangan fitur (*product backlog*) beserta status realisasi implementasi aplikasi **SIPAGAR KITA (Sistem Informasi & Mitigasi Kebencanaan Terpadu)** Pusdalops-PB BPBD Kabupaten Mukomuko.

> **Status Pembaruan Terakhir:** 16 Desember 2026 (`v2.1.0` / `Build 29`)  
> **Keterangan Status:** `[x]` = **Selesai Diterapkan & Terverifikasi** | `[ ]` = *Dalam Antrean Rilis Berikutnya*

---

## 1. Fase Tanggap Darurat (*Emergency Response*)

- [x] **Manajemen Pengungsi & Logistik — [SELESAI DITERAPKAN]**
  Mencatat jumlah pengungsi terpilah (lansia, ibu hamil, anak-anak/balita, dan penyandang disabilitas) di setiap titik posko pengungsian secara *real-time* & *offline-first*. Fitur ini juga memantau ketersediaan stok logistik darurat (sembako, tenda, obat-obatan, air bersih) agar distribusi bantuan dari gudang BPBD tepat sasaran.
  - [x] **Monitor Stok Logistik & Indikator Kritis (`Stok < 10`)**: Otomatis memberi label merah menyala **`STATUS KRITIS (< 10)`** pada komoditas yang menipis (Sembako, Tenda, Obat/P3K, Air Bersih, maupun komoditas tambahan).
  - [x] **Pelacakan Masa Kedaluwarsa (*FEFO - First Expired, First Out*)**: Memantau tanggal kedaluwarsa pangan dan obat-obatan dengan peringatan prioritas keluar jika masa berlaku `<= 30 hari` atau sudah kedaluwarsa.
  - [x] **Validasi Matematika Ketat Pengungsi Terpilah**: Menolak input di Posko jika jumlah `(Lansia + Ibu Hamil + Balita + Disabilitas) > Total Jiwa`.
  - [x] **Distribusi Bantuan Anti-Data Ganda (`NIK 16 Digit Primary Key`)**: Memvalidasi NIK 16 digit penerima bantuan, menolak duplikasi penerimaan komoditas yang sama untuk NIK yang sama, dan otomatis mengurangi saldo stok Posko.
  - [x] **Integrasi Auto-Populate & Kunci Snapshot ke Modul DaLA**: Data agregat pengungsi Posko otomatis tampil secara *Read-Only* di bagian atas formulir Pasca-Bencana (DaLA) lengkap dengan tombol **"Ambil Snapshot Data Posko"**.

- [x] **Sirene Digital Otoritas Berlapis (*Four-Eyes Principle*) & Suara Peringatan (*Text-to-Speech / TTS*) — [SELESAI DITERAPKAN]**
  Membunyikan alarm sirene berfrekuensi khusus disertai pembacaan suara otomatis (TTS Bahasa Indonesia) dan kendali otoritas berlapis (`DRAFT -> MENUNGGU PERSETUJUAN -> DIAKTIFKAN` dengan penolakan otomatis *self-approval*). Fitur ini membantu warga dan petugas piket segera menyadari bahaya secara akurat dan aman dari kesalahan aktivasi tunggal.

---

## 2. Fase Pra-Bencana (*Mitigation & Preparedness*)

- [x] **SOP Evakuasi Offline — [SELESAI DITERAPKAN]**
  Menyediakan panduan langkah-langkah penyelamatan diri standar BNPB/BPBD (seperti rumus tsunami 20-20-20, prosedur gempa bumi, banjir, dan tanah longsor) yang tersimpan penuh di memori lokal perangkat (*Visual Messaging* kontras tinggi + pembaca suara TTS). Warga tetap dapat membuka panduan evakuasi dan titik kumpul terdekat meskipun jaringan internet terputus total saat bencana.

- [x] **Simulasi & Kuis Kesiapsiagaan — [SELESAI DITERAPKAN]**
  Menghadirkan modul edukasi interaktif berupa skenario simulasi bencana (Gempa & Tsunami 20-20-20, Banjir DAS, Posko Destana, dan Karhutla) serta kuis adaptif lengkap dengan pembahasan SOP BPBD untuk masyarakat, pelajar, dan perangkat desa di 15 kecamatan Kabupaten Mukomuko (100% *offline*).

- [x] **Checklist Tas Siaga Bencana (*Emergency Go-Bag*) — [SELESAI DITERAPKAN]**
  Menyediakan daftar periksa (*checklist*) interaktif 10 perlengkapan wajib Tas Siaga Bencana (air minum, P3K, dokumen penting, senter, peluit, makanan tahan lama, powerbank, uang tunai, pakaian, dan radio) ditambah fitur `+ Tambah Barang Kustom` serta pelacakan tanggal kedaluwarsa di penyimpanan lokal.

---

## 3. Fase Pasca-Bencana (*Rehabilitation & Reconstruction*)

- [x] **Formulir DALA (*Damage and Loss Assessment* / Data Kerusakan) — [SELESAI DITERAPKAN]**
  Mendukung petugas lapangan dalam mendata tingkat kerusakan pasca-bencana (Rusak Berat, Rusak Sedang, Rusak Ringan) pada rumah warga, fasilitas umum, infrastruktur jalan/jembatan, dan estimasi kerugian lengkap dengan panel **Auto-Populate Read-Only Snapshot Pengungsi dari Modul Posko** dan ekspor dokumen resmi **PDF** standar BNPB.

- [x] **Pendataan & Koordinasi Relawan — [SELESAI DITERAPKAN]**
  Memfasilitasi registrasi dengan proteksi **NIK 16 Digit (Anti-Data Ganda)**, alur verifikasi keahlian (`Pending -> Verified -> Assigned`), penugasan ke Posko aktif, serta pengunduhan arsip PDF daftar relawan untuk pelaporan berjenjang.

---

## 4. Peningkatan Teknis (*Technical Enhancements*)

- [x] **Peta Jalur Evakuasi & Titik Kumpul Lokal (*Google Maps & Offline Cache*) — [SELESAI DITERAPKAN]**
  Mengintegrasikan peta titik evakuasi, zona bahaya, dan navigasi menuju Tempat Evakuasi Sementara (TES) atau Tempat Evakuasi Akhir (TEA) terdekat di Kabupaten Mukomuko.

- [ ] **Mode Offline (*SMS Fallback*)**
  Mengaktifkan mekanisme pengiriman laporan bencana terkompresi melalui jalur SMS standar ke nomor gateway resmi Pusdalops BPBD ketika koneksi data seluler (3G/4G/5G) lumpuh di wilayah terdampak.

- [x] **Sandbox Training Mode (*Mode Latihan Petugas*) — [SELESAI DITERAPKAN]**
  Menyediakan lingkungan simulasi terisolasi bagi operator Pusdalops dan personil TRC untuk berlatih menangani pelaporan darurat, validasi insiden, serta pencetakan laporan harian tanpa mencemari basis data produksi (*production database*) atau memicu notifikasi publik ke masyarakat.

- [x] **Notifikasi Triase Pewarnaan Siaga Bencana (`v1.2.0`) — [SELESAI DITERAPKAN]**
  Menilai tingkat siaga secara otomatis menggunakan triase berwarna (Hijau, Kuning, Oranye, Merah) serta memisahkan kanal notifikasi antara warga umum dan petugas Pusdalops BPBD.

- [x] **Penguatan Anti-Reset PIN, Isolasi Mode Warga, & Desain Adaptif (`v1.2.0`) — [SELESAI DITERAPKAN]**
  Menutup seluruh jalur pengembalian PIN sepihak dengan aturan anti-downgrade Cloud Firestore, mengunci modul internal di balik sesi petugas aktif, menghapus izin `SET_WALLPAPER`, melepas kunci orientasi peta, serta menonjolkan 4 aksi darurat instan di beranda warga.

- [x] **E-Office Kesekretariatan, TTE QR Berjenjang, & Kop Surat Perbup 16/2024 (`v1.4.0–v2.0.1`) — [SELESAI DITERAPKAN]**
  Menyediakan manajemen surat masuk/keluar dengan alur disposisi RBAC, kotak masuk persetujuan TTE QR Code berjenjang dengan verifikasi 2FA (Biometrik/PIN), halaman verifikasi publik tanpa login, penyeragaman Kop Surat 1 logo kiri berfont Sans-Serif/Arial 3:4 sesuai Perbup Mukomuko No. 16 Tahun 2024, serta *print centering* otomatis ISO A4 & US Letter.

- [x] **Scan Cepat e-KTP/NIK Terkunci, SKPDB Penuh, & Anti-HOAX Pembuktian Terbalik (`v1.4.6–v2.0.0`) — [SELESAI DITERAPKAN]**
  Mengunci distribusi logistik berbasis pemindaian e-KTP CameraX + ML Kit OCR *on-device* beserta validasi 15 Kecamatan (`170601–170615`), mengaktifkan struktur komando khusus SKPDB (`Perka BNPB No. 3/2016`) + SK Bupati PDF, serta fitur validasi Anti-HOAX lintas perangkat wilayah + pemblokiran hash perangkat.

- [x] **Komunikasi Mesh Offline TRC, Inventaris Aset TRC, & Surveilans Kesehatan Posko (`v2.0.1–v2.1.0`) — [SELESAI DITERAPKAN]**
  - [x] **Mesh Offline TRC (`Tab 6 Komando TRC`)**: Pertukaran pesan taktis jarak dekat berbasis Nearby Connections API (lengkap perbaikan `ACCESS_WIFI_STATE` untuk Error `8032`) + auto-relay Firestore saat online.
  - [x] **Inventaris & Kesiapan Aset TRC (`Tab 7 Komando TRC`)**: Pencatatan aset peralatan darurat Room + auto-sync Firestore, checkout/checkin GPS, jadwal servis berkala, dan QR Label aset.
  - [x] **Surveilans Kesehatan & Psikososial Posko (`Tab 8 Komando TRC` & `Tab 5 Posko`)**: Laporan harian surveilans dengan deteksi dini **`WASPADA_KLB`**, kontrol stok obat P3K kritis/kedaluwarsa, rujukan medis IGD + kirim lokasi via WhatsApp/telepon, log dukungan psikososial, RBAC petugas, dan aturan `firestore.rules`.

- [x] **Pemasangan Lintas Modul Komando TRC Terpadu (`Tab 9–15`, `v2.1.0`) — [SELESAI DITERAPKAN]**
  - [x] **Shelter Real-Time (`Tab 9`), Klaster OPD RBAC (`Tab 10`), Rehabilitasi Rumah (`Tab 11`), Donasi CSR (`Tab 12`), & Portal Transparansi Non-PII (`Tab 13`)**: Terpasang penuh dengan perapian UI/UX bebas teks tergencet dan sentuhan minimal `48.dp`.
  - [x] **Telemetri Sensor EWS IoT & Overlay Zonasi GeoJSON KRB (`Tab 14`)**: Panel HUD taktis terhubung ke `EwsSensorRepository` dan `GeoJsonZonasiRepository`.
  - [x] **Pemeliharaan Alat Berat BPBD & Routing Evakuasi Dinamis (`Tab 15`)**: Panel HUD taktis terhubung ke `HeavyEquipmentAssetRepository` dan `EvacuationRoutingRepository` dengan aksi status kesiapan dan blokade jalan putus.

- [x] **Otomatisasi Backup Terjadwal Mingguan/Bulanan Firestore ke Cloud Storage — [SELESAI DITERAPKAN]**
  Menjalankan Cloud Functions terjadwal (`scheduledWeeklyFirestoreBackup` setiap Minggu 02:00 WIB & `scheduledMonthlyFirestoreBackup` setiap tanggal 1 pukul 03:00 WIB) untuk ekspor database Firestore bernama ke Cloud Storage bucket, dilengkapi `WorkManager` periodik terkompresi `.json.gz`, kontrol jadwal Admin Tier 1 (`ScheduledBackupControlCard`), serta aturan keamanan `firestore.rules` untuk `app_settings/backup_schedule` dan `scheduled_backup_logs`.

- [ ] **Finalisasi Pra-Rilis Google Play Store (`PRE_RELEASE_PENDING_CHECKLIST.md`)**
  Menyelesaikan atribusi resmi instansi, migrasi ke Google Play In-App Updates API, penetapan `applicationId` resmi Pemkab/BPBD, publikasi URL Kebijakan Privasi `.go.id` & formulir Data Safety, serta penyediaan akun uji (*App Access*) untuk tim peninjau Google Play.
