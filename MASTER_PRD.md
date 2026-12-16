# MASTER DOKUMEN PRD (Product Requirements Document) — SIPAGAR KITA

**Instansi:** Pusdalops-PB Badan Penanggulangan Bencana Daerah (BPBD) Kabupaten Mukomuko  
**Versi Rilis Aktif:** `v2.1.0` (`versionCode = 29`)  
**Arsitektur:** Two-Tier Frontend (`sipagar-warga` & `sipagar-petugas`), Offline-First Local Storage (Room/SQLite v22 + Auto-Relay Cloud Firestore), 15 Tab Komando TRC Terpadu, RBAC Ketat, & Anti-Data Ganda (`NIK 16 Digit` sebagai Primary Key)  
**Tanggal Pembaruan Status:** 16 Desember 2026

> **Keterangan Checklist:** `[x]` = **Selesai Diterapkan & Terverifikasi** | `[ ]` = *Ditunda Sementara / Antrean Berikutnya*

---

## BAB 1: FONDASI MASTER DATA, RBAC 8 ROLE, & ANTI-DATA GANDA (TAHAP 1)

- [x] **Skema Master Wilayah (`regions`)**: Hierarki wilayah administratif Kabupaten Mukomuko (15 Kecamatan & Desa/Kelurahan) beserta penanda zona pesisir rawan tsunami (`is_coastal_tsunami_zone`).
- [x] **Master Kependudukan Tunggal (`persons`)**: Menggunakan **`nik CHAR(16)`** sebagai Primary Key dengan validasi regex 16 digit angka murni (`^[0-9]{16}$`) serta kolom `vulnerability_category` (*Lansia, Ibu Hamil, Ibu Menyusui, Balita, Disabilitas*).
- [x] **Otorisasi RBAC 8 Role (`users`)**: Pemisahan hak akses ketat untuk `warga`, `operator_pusdalops`, `kepala_pusdalops`, `kalak`, `trc`, `petugas_posko`, `petugas_dala`, dan `relawan`.
- [x] **Isolasi Token Autentikasi**: Pemisahan kredensial & sesi antara Tier-1 (`JWT_SECRET_WARGA`) dan Tier-2 (`JWT_SECRET_PETUGAS`).
- [x] **Master Fasilitas (`facilities`) & Kejadian Bencana (`incidents`)**: Dilengkapi kolom `sync_version` dan trigger otomatis `fn_update_timestamp_and_sync_version()` untuk sinkronisasi *Offline-First*.

---

## BAB 2: APLIKASI WARGA (`sipagar-warga`) — PRA-BENCANA & DARURAT (TAHAP 2A & 2B)

- [x] **Akses Darurat Tanpa Hambatan (*Zero-Barrier Offline Entry*)**: Tombol besar **"Masuk Sebagai Tamu / Warga"** yang dapat dibuka 100% tanpa koneksi internet, berdampingan dengan Login Petugas & Login Biometrik.
- [x] **Modul SOP Evakuasi Offline (*Visual Messaging & TTS*)**:
  - [x] Kartu panduan visual kontras tinggi (Merah/Kuning/Hijau) untuk **Gempa Bumi, Tsunami Pesisir (20-20-20), Banjir, dan Tanah Longsor**.
  - [x] Tombol **Speaker (Text-to-Speech Bahasa Indonesia)** pada setiap langkah SOP.
  - [x] Fitur **Tes Alarm Sirene Lokal** untuk melatih pendengaran keluarga terhadap bunyi sirene bahaya.
  - [x] Auto-seeding otomatis ke memori SQLite lokal saat aplikasi pertama kali dibuka.
- [x] **Modul Tas Siaga Bencana (*Emergency Go-Bag*)**:
  - [x] Checklist 10 barang wajib (Air Minum, P3K, Dokumen, Senter, Peluit, Makanan Tahan Lama, Powerbank, Uang Tunai, Pakaian, Radio).
  - [x] Fitur **`+ Tambah Barang Kustom`** sesuai kebutuhan spesifik keluarga.
  - [x] Pencatatan & peringatan **Tanggal Kedaluwarsa** untuk makanan/obat di memori lokal.

---

## BAB 3: PENGELOLAAN LOGISTIK & MANAJEMEN POSKO PENGUNGSIAN (TAHAP 3A — SELESAI)

### 3.1. Tujuan & Wewenang RBAC
- [x] **Akses Khusus Petugas Posko & Pusdalops**: Dikelola oleh role `petugas_posko`, `operator_pusdalops`, `kepala_pusdalops`, dan `kalak` melalui modul **Manajemen Posko & Logistik** di Ruang Kerja Konsol Pusdalops.
- [x] **Pemantauan Multi-Posko per Kejadian (`incident_id`)**: Menampilkan daftar seluruh Posko Pengungsian aktif beserta kapasitas tampung dan keterisian aktual.

### 3.2. Pengelolaan Stok Logistik Darurat & Aturan Ambang Kritis
- [x] **4 Komoditas Wajib & Komoditas Tambahan**: Memantau stok **Paket Sembako/Pangan**, **Tenda Pengungsi**, **Paket Obat & P3K**, serta **Air Bersih/Mineral**, dilengkapi fitur **`+ Tambah Komoditas Logistik`**.
- [x] **Indikator Status Kritis Otomatis (`Stok < 10`)**:
  - [x] Jika `currentStock < 10`, sistem otomatis memberi label merah menyala **`STATUS KRITIS (< 10)`** dan mengangkat jumlah komoditas kritis ke kartu ringkasan utama serta badge tombol Konsol Pusdalops.
  - [x] Jika `currentStock >= 10`, sistem menampilkan status hijau **`STOK AMAN`**.
- [x] **Pelacakan Masa Kedaluwarsa (*FEFO - First Expired, First Out*)**:
  - [x] Setiap komoditas pangan/medis memiliki atribut tanggal kedaluwarsa (`expiryDateIso`).
  - [x] Sistem memberikan peringatan kuning **`FEFO PRIORITAS KELUAR (<= 30 Hari)`** dan peringatan merah **`KEDALUWARSA - TARIK DARI POSKO`** apabila melewati tanggal berlaku.

### 3.3. Validasi Matematika Ketat Data Pengungsi Posko
- [x] **Input Terpilah Kelompok Rentan**: Mencatat `Total Jiwa`, `Lansia`, `Ibu Hamil`, `Balita`, dan `Disabilitas` di masing-masing Posko.
- [x] **Guard Validasi Matematika Ketat**:
  - [x] Sistem menolak penyimpanan dan memunculkan pesan error tegas apabila **`(Lansia + Ibu Hamil + Balita + Disabilitas) > Total Jiwa`**.

### 3.4. Distribusi Bantuan Berbasis NIK 16 Digit (Anti-Data Ganda)
- [x] **Validasi Format NIK 16 Digit**: Penerima bantuan wajib memiliki NIK 16 digit angka murni (`^[0-9]{16}$`).
- [x] **Proteksi Anti-Duplikasi Penerima Bantuan**: Sistem memeriksa buku besar distribusi (*Distribution Ledger*) dan **menolak otomatis** apabila NIK yang sama sudah pernah menerima komoditas bantuan yang sama.
- [x] **Pemotongan Stok Otomatis**: Setiap penyerahan bantuan yang lolos verifikasi NIK otomatis mengurangi saldo stok komoditas di Posko terkait dan tercatat di Log Audit Distribusi.

---

## BAB 4: SIRENE OTORITAS BERLAPIS (TAHAP 3B)

- [x] **Sirene Otoritas Berlapis (*Four-Eyes Principle*)**:
  - [x] Pemisahan pembuatan draf sirene (`operator_pusdalops`) dan persetujuan aktivasi sirene (`kepala_pusdalops` / `kalak`).
  - [x] Penolakan otomatis jika pembuat draf mencoba menyetujui drafnya sendiri, dengan alur state **`DRAFT -> MENUNGGU PERSETUJUAN -> DIAKTIFKAN`** melalui `FourEyesSirenManager` & `FourEyesSirenControlScreen`.

---

## BAB 5: MODUL DALA (AUTO-POPULATE SNAPSHOT POSKO) & MANAJEMEN RELAWAN (TAHAP 4)

- [x] **Modul DaLA (*Damage and Loss Assessment*)**:
  - [x] Formulir kerusakan rumah (**Rusak Berat / RB, Rusak Sedang / RS, Rusak Ringan / RR**), fasilitas umum, dan estimasi kerugian ekonomi.
  - [x] **Panel Read-Only Auto-Populate dari Modul Posko**: Menampilkan angka Total Jiwa Pengungsi & rincian Kelompok Rentan yang ditarik langsung dari `PoskoLogisticsRepository` di bagian paling atas Tab 1 DaLA.
  - [x] **Tombol `"Ambil Snapshot Data Posko"`**: Mengunci angka pengungsi beserta timestamp snapshot sehingga laporan DaLA tidak berubah meskipun Posko melakukan pembaruan data sesudahnya.
  - [x] **Ekspor Dokumen Resmi ke PDF**: Mencetak laporan kaji cepat / DaLA ke dokumen PDF resmi standar BNPB.
- [x] **Manajemen & Koordinasi Relawan**:
  - [x] Registrasi dengan proteksi **NIK 16 Digit (Anti-Data Ganda)**.
  - [x] Alur status **`Pending -> Verified -> Assigned`** beserta pemilihan Posko penugasan dan unduh arsip data seluruh relawan.

---

## BAB 6: PENGUATAN KEAMANAN PIN, ISOLASI MODE WARGA, & NOTIFIKASI TRIASE (RILIS v1.2.0 — SELESAI)

- [x] **Perlindungan Anti-Reset PIN Sepihak & Anti-Downgrade Cloud Firestore**:
  - [x] Menonaktifkan seluruh API/tombol reset PIN sepihak dan mewajibkan ubah PIN pribadi langsung melalui verifikasi Cloud Firestore.
  - [x] Pembaruan profil maupun pasca-login/biometrik hanya menulis metadata parsial tanpa menimpa `pinHash`, `salt`, atau `isCustomPinSet`.
  - [x] Menegakkan aturan anti-downgrade di `firestore.rules` serta menyensor nilai PIN pada log diagnostik keamanan.
- [x] **Penguncian Ketat Modul Internal & Isolasi Mode Warga**:
  - [x] Mengunci seluruh modul internal petugas (*DatabaseExplorer*, DALA, Manajemen Posko/Logistik, Form Laporan Harian, Panel Keamanan) hanya saat sesi petugas terverifikasi aktif (`isOfficerLoggedIn`).
  - [x] Menghentikan penarikan/penyimpanan data sensitif internal petugas ketika berada di Mode Warga.
- [x] **Notifikasi Triase Pewarnaan Siaga Bencana**:
  - [x] Evaluasi tingkat siaga berwarna (**Hijau / Kuning / Oranye / Merah**) dengan kanal notifikasi terpisah antara Warga dan Petugas serta peredam pengulangan (*cooldown*) dan eskalasi prioritas tinggi.
- [x] **Fokus Darurat Beranda Warga, Kepatuhan Izin Minimalis, & Desain Adaptif**:
  - [x] Menonjolkan 4 aksi darurat cepat di beranda warga (117/112, Lapor Cepat, Peringatan Dini, Evakuasi Offline), melepas kunci orientasi layar pada `MapActivity`, memisahkan *Data Baseline Historis* dari *LIVE DATA*, dan menghapus izin `SET_WALLPAPER`.

---

## BAB 7: TRILOGI KEBIJAKAN DAERAH, SIMULASI KESIAPSIAGAAN, & IN-APP SOP (RILIS v1.3.0–v1.4.6 — SELESAI)

- [x] **Trilogi Kebijakan Kebencanaan Daerah (`KRB, RPB & RTRW`)**:
  - [x] Integrasi penuh **KRB 2026–2030**, **RPB 2025–2029** (termasuk 11 lokasi resmi shelter pengungsi `1.06.06.2.01.0007`), dan **Perda RTRW No. 12 Tahun 2025** beserta banner buka-tutup lintas tab operasional.
- [x] **Simulasi & Kuis Kesiapsiagaan Interaktif 15 Kecamatan (`PreparednessSimulationQuizScreen`)**:
  - [x] Skenario darurat berjenjang 100% *offline* (Gempa & Tsunami 20-20-20, Banjir DAS, Pembuktian Terbalik & Posko Destana, serta Karhutla) lengkap dengan kuis adaptif dan pembahasan SOP BPBD.
- [x] **In-App SOP Kontekstual & Prediksi AI GEOMIMO BRIN (Simulasi)**:
  - [x] Panduan operasional kontekstual *Bottom Sheet* (`SopBottomSheet`) di seluruh modul utama dan integrasi sakelar simulasi prediksi sebaran asap/angin GEOMIMO BRIN pada Monitoring Karhutla.

---

## BAB 8: E-OFFICE KESEKRETARIATAN, TTE QR BERJENJANG, & TATA NASKAH DINAS PERBUP 16/2024 (RILIS v1.4.0–v2.0.1 — SELESAI)

- [x] **Modul Kesekretariatan (E-Office) & Tanda Tangan Elektronik (TTE QR Code)**:
  - [x] Arsip surat masuk/keluar (`incoming_mails`, `outgoing_mails`), alur disposisi RBAC (`Baru -> Didisposisi -> Selesai`), persetujuan TTE multi-jenjang (`signature_requests`) dengan faktor kedua Biometrik/PIN, serta halaman verifikasi QR publik tanpa login (`DocumentVerificationScreen`) dengan masking 8 digit terakhir NIP ASN.
- [x] **Kepatuhan Kop Surat Resmi & Cetak PDF Centering (Perbup Mukomuko No. 16 Tahun 2024)**:
  - [x] Pembaruan `drawKopSuratResmi` & `StandardKopSuratHeader` menjadi 1 logo Kabupaten Mukomuko di kiri (tanpa logo kanan), huruf Sans-Serif/Arial perbandingan **3:4**, serta penyeragaman pemusatan cetak (*print centering*) ISO A4 & US Letter (`PdfPrintCenteringHelper`) di seluruh 6 `PrintDocumentAdapter`.

---

## BAB 9: SCAN CEPAT e-KTP/NIK TERKUNCI, SKPDB PENUH, & ANTI-HOAX PEMBUKTIAN TERBALIK (RILIS v1.4.6–v2.0.0 — SELESAI)

- [x] **Distribusi Logistik Cerdas Berbasis Scan Cepat e-KTP/NIK Terkunci (`KtpRapidScannerDialog`)**:
  - [x] CameraX + ML Kit Play Services OCR *on-device* (APK ringan tanpa izin penyimpanan foto via Android Photo Picker), penguncian kolom NIK & Nama non-manual, validasi kode wilayah Kemendagri 15 Kecamatan (`170601–170615`), dan opsi Bantuan Bersyarat (UU 24/2007) dengan wajib verifikator wilayah.
- [x] **Skema Khusus Komando Darurat SKPDB (`Perka BNPB No. 3 Tahun 2016`)**:
  - [x] Penugasan peran `IC` & `SKPDB`, panel Posko Utama & Staf Komando, ekspor PDF Keputusan Bupati Aktivasi SKPDB (`300.2.6/BUPATI-MMK`) ber-Kop Garuda Pancasila, upload SK resmi Setda, serta validasi kelengkapan wajib lintas modul sebelum status **Tanggap Darurat**.
- [x] **Validasi Anti-HOAX Pembuktian Terbalik (*Cross-Check* Wilayah)**:
  - [x] Dialog konfirmasi wajib (`HoaxReportConfirmationDialog`) dengan kirim ringkasan ke Kades/Lurah/Camat tanpa membuka identitas pelapor, audit NIP petugas, dan pemblokiran perangkat berbasis hash SHA-256 (`blocked_citizen_reporters`).

---

## BAB 10: MESH OFFLINE TRC, INVENTARIS ASET TRC, & SURVEILANS KESEHATAN POSKO (RILIS v2.0.1 — SELESAI)

- [x] **Komunikasi Mesh Offline TRC (`TacticalMeshPanel`, Tab 6 Komando TRC & Fix Error 8032)**:
  - [x] Pertukaran paket taktis darurat antarperangkat tanpa seluler menggunakan Google Nearby Connections API (lengkap dengan izin `ACCESS_WIFI_STATE` & `CHANGE_WIFI_STATE` untuk mencegah Error `8032`), antrean lokal Room (`TacticalMeshPacketEntity`), serta auto-relay ke Firestore (`trc_mesh_messages`) saat terhubung internet.
- [x] **Inventaris & Kesiapan Aset TRC (`TrcAssetPanel`, Tab 7 Komando TRC)**:
  - [x] Basis data Room (`TrcAssetEntity`, `TrcAssetLogEntity`), manajer operasional checkout/checkin/servis berkala (`TrcAssetManager`), sinkronisasi otomatis Cloud (`TrcAssetSyncWorker`), label QR aset (`SIPAGAR-ASSET:<assetId>`), koordinat GPS otomatis, serta UI Tactical/Dark HUD lengkap.
- [x] **Surveilans Kesehatan & Psikososial Posko (`PoskoHealthPanel`, Tab 8 Komando TRC & Tab 5 Posko)**:
  - [x] 4 entitas & DAO Room (`ShelterHealthDailyEntity`, `ShelterMedicineStockEntity`, `PatientReferralEntity`, `PsychosocialLogEntity`), deteksi dini **`WASPADA_KLB`** (`>= 3` kasus Diare/Demam/ISPA per 24 jam atau `> 5%` pengungsi), peringatan stok obat kritis & kedaluwarsa `<= 7 hari`, rujukan IGD (`Intent` WhatsApp + Telepon RS/IGD + koordinat Posko), RBAC sesi petugas, auto-relay ke 4 koleksi Firestore (`PoskoHealthSyncManager`), serta penguncian aturan `firestore.rules`.

---

## BAB 11: PEMASANGAN LINTAS MODUL KOMANDO TRC TERPADU (TAB 9–15 — RILIS v2.1.0 — SELESAI)

- [x] **Kapasitas Shelter Real-Time (`Tab 9 Komando TRC`)**: Manajemen kapasitas dan keterisian posko/shelter darurat beserta bar okupansi visual anti-tumpang tindih.
- [x] **Koordinasi Klaster OPD RBAC (`Tab 10 Komando TRC`)**: Penugasan dan pemantauan klaster lintas instansi (BPBD, Dinkes, Dinsos, PUPR, TNI/Polri) dengan pembatasan hak akses sesi petugas.
- [x] **Rehabilitasi & Stimulan Rumah Pasca-DALA (`Tab 11 Komando TRC`)**: Pencatatan verifikasi rumah rusak (`RB/RS/RR`) dan progres pencairan stimulan pemulihan.
- [x] **Manajemen Donasi CSR & Tanda Terima Digital (`Tab 12 Komando TRC`)**: Pencatatan penerimaan dan penyaluran donasi pihak ketiga/CSR secara transparan.
- [x] **Portal Transparansi Publik Non-PII (`Tab 13 Komando TRC`)**: Pratinjau rekap agregat kinerja tanggap darurat dan donasi yang mematuhi **UU PDP No. 27/2022** tanpa data pribadi warga.
- [x] **Telemetri Sensor EWS IoT & Overlay Zonasi GeoJSON KRB (`EwsAndGeoJsonZonasiPanel`, Tab 14 Komando TRC)**: Pemantauan sensor EWS lapangan (`EwsSensorRepository`), uji simulasi eskalasi peringatan dini, serta poligon zonasi bahaya KRB berbasis GeoJSON per desa (`GeoJsonZonasiRepository`).
- [x] **Pemeliharaan Alat Berat BPBD & Routing Evakuasi Dinamis (`HeavyEquipmentAndRoutingPanel`, Tab 15 Komando TRC)**: Manajemen kesiapan dan status operasi alat berat (`HeavyEquipmentAssetRepository`) serta rute evakuasi alternatif anti-jalan putus/longsor (`EvacuationRoutingRepository`).
- [x] **Otomatisasi Backup Terjadwal Mingguan/Bulanan Firestore ke Cloud Storage (`functions/index.js`, `ScheduledFirestoreBackupManager`, `ScheduledBackupControlCard`)**: Cloud Functions terjadwal (`asia-southeast2`, Mingguan `0 2 * * 0` WIB & Bulanan `0 3 1 * *` WIB), WorkManager periodik terkompresi `.json.gz`, aturan keamanan `app_settings/backup_schedule` + `scheduled_backup_logs`, serta panel kontrol Admin Tier 1.

---

## BAB 12: ITEM ANTREAN & PRA-RILIS GOOGLE PLAY STORE (BELUM SELESAI)

- [ ] **Mode Offline SMS Fallback**: Kompresi dan pengiriman laporan darurat via jalur SMS gateway BPBD saat koneksi data seluler lumpuh total.
- [ ] **Integrasi API Eksternal Resmi & SLA Kalaksa**: Sambungan API PKS Disdukcapil aktif, live AI GEOMIMO BRIN, sertifikasi BSrE BSSN, dan SLA persetujuan Kalaksa 1 jam.
- [ ] **Penyelesaian Akhir Pra-Rilis Play Console** *(mengacu `PRE_RELEASE_PENDING_CHECKLIST.md`)*: Atribusi resmi instansi penuh, migrasi Google Play In-App Updates API, finalisasi `applicationId` resmi instansi, URL Kebijakan Privasi `.go.id` & formulir Data Safety, serta akun uji (*App Access*) Google Play.

