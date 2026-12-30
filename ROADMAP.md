# Peta Jalan Pengembangan (Product Roadmap & Backlog) — SIPAGAR KITA

Dokumen ini memuat daftar rencana pengembangan fitur (*product backlog*) beserta status realisasi implementasi aplikasi **SIPAGAR KITA (Sistem Informasi & Mitigasi Kebencanaan Terpadu)** Pusdalops-PB BPBD Kabupaten Mukomuko.

> **Status Pembaruan Terakhir:** 30 Desember 2026 (`v2.2.1` / `Build 36` / Room `v48`)  
> **Keterangan Status:** `[x]` = **Selesai Diterapkan & Terverifikasi** | `[ ]` = *Belum Terpasang / Antrean Rilis Berikutnya*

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

- [x] **Pemasangan Lintas Modul Komando TRC Terpadu (`Tab 8–16`, `v2.1.0–v2.1.2`) — [SELESAI DITERAPKAN]**
  - [x] **Shelter Real-Time (`Tab 8`), Klaster OPD Internal (`Tab 9`), Rehabilitasi Rumah (`Tab 10`), Donasi CSR (`Tab 11/15`), & Portal Transparansi Non-PII (`Tab 12`)**: Terpasang penuh dengan perapian UI/UX bebas teks tergencet dan sentuhan minimal `48.dp`.
  - [x] **Kerangka Sensor EWS & Zonasi GeoJSON KRB (`Tab 13`)**: Panel HUD taktis terhubung ke `EwsSensorRepository` dan `GeoJsonZonasiRepository` (*saat ini masih preset/simulasi memori*).
  - [x] **Pemeliharaan Alat Berat BPBD & Simulasi Rute Evakuasi (`Tab 14`)**: Panel HUD taktis terhubung ke `HeavyEquipmentAssetRepository` dan `EvacuationRoutingRepository` (*rute masih daftar statis memori*).
  - [x] **Dapur Umum & WASH Posko Standar Sphere / Perka BNPB (`Tab 16`, `v2.1.1–v2.1.2`)**: Room v24 (`dapur_umum_logs`, `wash_posko_daily`), input cepat porsi `-10/angka/+10`, validasi rasio jamban & air bersih, badge `PERLU_BILIK_AMAN`, peringatan porsi MPASI/busui/lansia, auto-sync Firestore resmi offline-first (dengan guard Demo/Sandbox), RBAC, ekspor ringkasan Pusdalops, & aturan produksi ter-deploy.
  - [x] **Cetak PDF & TTE QR Form Kaji Cepat (Rapid) TRC (`v2.1.1`)**: Generator PDF A4 bukti pendukung rekomendasi penetapan status darurat ke Kepala Daerah dengan penanda tangan TTE QR khusus jabatan **`Ketua TRC BPBD Kabupaten Mukomuko`**.

- [x] **Otomatisasi Backup Terjadwal Mingguan/Bulanan Firestore ke Cloud Storage — [SELESAI DITERAPKAN]**
  Menjalankan Cloud Functions terjadwal (`scheduledWeeklyFirestoreBackup` setiap Minggu 02:00 WIB & `scheduledMonthlyFirestoreBackup` setiap tanggal 1 pukul 03:00 WIB) untuk ekspor database Firestore bernama ke Cloud Storage bucket, dilengkapi `WorkManager` periodik terkompresi `.json.gz`, kontrol jadwal Admin Tier 1 (`ScheduledBackupControlCard`), serta aturan keamanan `firestore.rules` untuk `app_settings/backup_schedule` dan `scheduled_backup_logs`.

---

## 5. Backlog Master PRD Khusus Belum Terpasang di Aplikasi (Gap Standar Nasional)

### Prioritas Jangka Pendek (Operasional Lapangan Krusial)
- [x] **Siklus Waktu Resmi Status Keadaan Darurat (`Normal -> Siaga -> Tanggap -> Transisi Darurat ke Pemulihan`, `Room v25`)** — *Selesai diterapkan*: Pengingat H-3/H-1/kedaluwarsa SK, evaluasi SAR optimal 7 hari (PP 21/2008), perpanjangan SK ke-N, katalog 8 regulasi riil (UU 24/2007, PP 21/2008, PP 22/2008, Perka 3/2016, Perban 4/2020, Perban 3/2022, Permendagri 77/2020, Permendagri 83/2022), audit log append-only Room ↔ Firestore *(rules produksi menunggu deploy akhir)*, & konsideran hukum PDF SK Bupati diperkaya.
- [x] **Pelacakan Korban Hilang, Reuni Keluarga (*Restoring Family Links*), & Antemortem DVI (`Tab 17 • Room v26`)** — *Selesai diterapkan*: Batas SAR 7 hari (UU 29/2014 Ps. 34), layanan PHK/RFL PMI (UU 1/2018 & PP 7/2019), Form Ante-Mortem Merah/Pink 5 fase (Perkap 12/2011 & 5/2014), pencarian aman UU PDP (UU 27/2022 Ps. 4 ayat 2), perlindungan khusus anak (UU 35/2014 & PP 78/2021), data terpilah (Perban BNPB 9/2023), & sync Firestore *(rules produksi menunggu deploy akhir)*.
- [x] **Modul Operasional Realisasi Anggaran BTT & DSP (`Tab 18 • Room v27`)** — *Selesai diterapkan*: RKB & Pagu BTT/DSP/Refocusing DPA, checklist 7 syarat DSP (Perban BNPB 4/2020), serapan harian Swakelola/Penunjukan Langsung (PerLKPP 6/2024 pencabut 13/2018), verifikasi SPJ dengan pemisahan fungsi (Permendagri 77/2020), 8 regulasi riil (PP 12/2019 Ps. 68–69, PP 22/2008 Ps. 6, Perpres 16/2018 jo. 12/2021, UU 24/2007 Ps. 60–61, Permendagri 83/2022), & sync Firestore *(rules produksi menunggu deploy akhir)*.
- [x] **Manajemen Huntara & Layanan Perlindungan Rentan (GEDSI, Disabilitas, GBV/TPKS & CFS, `Tab 19 • Room v28`)** — *Selesai diterapkan*: Standar ≥3,5 m²/jiwa (Perka BNPB 3/2023), sekat privasi/ventilasi (Perka 13/2014), ramp disabilitas & CFS (UU 8/2016, PP 42/2020, PP 78/2021), alat bantu ULD-PB terpilah (Perka 14/2014 & Perban 9/2023), kanal aman GBV/TPKS anonim bebas PII & RBAC ketat (UU 12/2022 Ps. 68 & UU PDP 27/2022), 8 dasar hukum riil, & sync Firestore *(rules produksi menunggu deploy akhir)*.
- [x] **Penanganan Aset Mata Pencaharian, Perahu Kerja & Evakuasi Ternak (`Tab 20 • Room v29`)** — *Selesai diterapkan*: Kandang sementara, air/pakan/dokter hewan, segregasi sehat/sakit & sanitasi bangkai (Permentan 14/2024, PP 95/2012 Ps. 107, UU 18/2009 jo. 41/2014), aset kerja/perahu/sawah + status AUTP/AUTS/Asuransi Nelayan (UU 19/2013, Permentan 40/2015, UU 7/2016, Permen KP 12/2014 & 18/2016), log distribusi pakan lintas Dinas, 8 dasar hukum riil, & sync Firestore *(rules produksi menunggu deploy akhir)*.
- [x] **Modul SLA & Akuntabilitas Kalaksa (25 Menit) & Tanggapan Wajib** — *Selesai diterapkan (Room v39)*: SLA 25 menit (1.500.000 ms) sejak `receivedByOfficerAt` hingga `sptIssuedAt`, WorkManager periodik (15m) + one-time (25m), AlertDialog wajib Kalaksa/Manajer (RBAC ketat, min. 10 karakter, non-dismissible), & Card Umpan Balik Warga ber-Toast SharedPreferences.

### Prioritas Jangka Menengah (Integrasi Nyata & Lintas Instansi)
- [ ] **Manajemen Operasional Destana (20 Indikator Perka BNPB No. 1/2012), KSB & SPAB** + **Daftar Prioritas Evakuasi Warga Rentan Pra-Bencana (*By-Name By-Address*)**.
- [ ] **Telemetri Sensor EWS Real-Time (AWLR/ARR BBWS/PUPR)** & **Overlay Interaktif `res/raw/krb_mukomuko.geojson` + Estimasi Jiwa Terpapar** *(menggantikan preset memori Tab 13)*.
- [ ] **Routing Evakuasi Dinamis *Turn-by-Turn* (OSRM Anti-Jalan Putus) & Peta Sektor/Grid SAR Gabungan** *(menggantikan simulasi statis Tab 14)*.
- [ ] **Portal/Akun Eksternal 2-Arah Lintas OPD, TNI/Polri, Basarnas, & PMI** *(mengubah Tab 9 dari internal BPBD menjadi kolaborasi lintas instansi)*.
- [ ] **Mode Offline SMS Fallback & Buku Log Radio Komunikasi Darurat (VHF/HF/Repeater BPBD–RAPI–ORARI)**.

### Pembaruan Rilis v2.1.4–v2.2.1 (Selesai Diterapkan)
- [x] **SOP In-App Terpusat (18 SOP, `SopGate` & Audit Log) & Glosarium Offline (69 Istilah)** (`v2.1.4`).
- [x] **JITUPASNA Lengkap 5 Sektor (`Perka BNPB No. 15/2011 • Room v44`)** dengan pemisahan eksplisit **Damage vs Loss**, ekspor PDF/CSV, serta **Standarisasi Footer Logo BPBD PDF** (`v2.1.5`).
- [x] **Dokumentasi Lapangan Real-Time SHA-256 (`Room v45`)**, watermark 2 baris anti-tabrakan, tautan Laporan Harian (`v2.2.0`), serta **`pullRemoteFieldDocs()` (`v2.2.1`)** agar operator piket Pusdalops dapat langsung mengakses foto tersinkron.
- [x] **Manajemen Shift Langsung 3 Slot (`PAGI`/`SIANG`/`MALAM`) Khusus Sesi Admin & Checklist Kesiapan (`Room v46`)**, pull listener real-time Firestore, serta **FCM Token Registry (`Room v47`)** & penyelarasan skema **`citizen_disaster_reports` (`Room v48`)** (`v2.2.0`).
- [x] **Diagnostik & Uji Push FCM via Supabase Edge Function (`fcm-push`, `v2.2.1`)**: Pemetaan 8 channel notifikasi tanpa Blaze / Cloud Functions melalui `SupabaseFcmPushClient` berbasis `HttpURLConnection` + `org.json`.
- [x] **Distribusi Logistik Darurat Multi-Komoditas & 11 Satuan Cepat (`v2.2.1`)**: `+ Tambah Item` atomik untuk mode Item Non-Register maupun Dari Stok Gudang, 6 satuan baru (`Buah, Karpet, Kg, Gulung, Batang, Lusin`), serta penayangan konsisten panel Cetak SPT & Surat Jalan di Tab 4.
- [x] **Pemulihan Aturan Pengajuan QR TTE & Hardening `firestore.rules` (`v2.2.0`)**: Laporan Harian Pusdalops tetap Operator + Sesi Admin Audit; dokumen resmi lainnya (Logistik, E-Office, SPT TRC, Tren Bencana, Prakiraan Cuaca, DaLA, Relawan, PDF SOP/Teknis/Presentasi/Proposal) kembali terbuka bagi seluruh Petugas Resmi BPBD. Helper `firestore.rules` aman berbasis `exists()` dan pencocokan peran BPBD *case-insensitive*.
- [x] **Perbaikan Area Aman Bilah Gestur (*Gesture Navigation*)** pada modul Dokumentasi Lapangan & Manajemen Shift (`v2.2.0`).

### Prioritas Jangka Panjang & Pra-Rilis Google Play Store
- [ ] **Ekspor Otomatis Terstandar ke DIBI BNPB & Satu Data Kebencanaan** (kode Kemendagri & taksonomi DIBI format Excel/JSON/XML).
- [ ] **Koneksi Live API Resmi Pemerintah**: PKS **Disdukcapil**, **BSrE BSSN**, serta **Live API InaRISK BNPB & GEOMIMO BRIN**.
- [ ] **Finalisasi Pra-Rilis Google Play Store (`PRE_RELEASE_PENDING_CHECKLIST.md`)**: Atribusi resmi instansi, Google Play In-App Updates API, `applicationId` resmi Pemkab/BPBD, URL Kebijakan Privasi `.go.id` & Data Safety, deploy final `firestore.rules`, serta akun uji (*App Access*).

