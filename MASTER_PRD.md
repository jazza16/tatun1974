# MASTER DOKUMEN PRD (Product Requirements Document) — SIPAGAR KITA

**Instansi:** Pusdalops-PB Badan Penanggulangan Bencana Daerah (BPBD) Kabupaten Mukomuko  
**Versi Rilis Aktif:** `v2.2.1` (`versionCode = 36`)  
**Arsitektur:** Two-Tier Frontend (`sipagar-warga` & `sipagar-petugas`), Offline-First Local Storage (Room/SQLite v48 + Auto-Relay Cloud Firestore), Komando TRC Terpadu, RBAC Ketat, & Anti-Data Ganda (`NIK 16 Digit` sebagai Primary Key)  
**Tanggal Pembaruan Status:** 30 Desember 2026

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

## BAB 11: PEMASANGAN LINTAS MODUL KOMANDO TRC TERPADU (TAB 9–16 — RILIS v2.1.0–v2.1.1 — SELESAI)

- [x] **Kapasitas Shelter Real-Time (`Tab 8 / Kapasitas Shelter`)**: Manajemen kapasitas dan keterisian posko/shelter darurat beserta bar okupansi visual anti-tumpang tindih.
- [x] **Koordinasi Klaster OPD RBAC (`Tab 9 / Koordinasi OPD`)**: Penugasan dan pemantauan klaster lintas instansi (BPBD, Dinkes, Dinsos, PUPR, TNI/Polri) dengan pembatasan hak akses sesi petugas (*saat ini masih dioperasikan internal oleh petugas BPBD*).
- [x] **Rehabilitasi & Stimulan Rumah Pasca-DALA (`Tab 10 / Rehabilitasi Rumah`)**: Pencatatan verifikasi rumah rusak (`RB/RS/RR`) dan progres pencairan stimulan pemulihan.
- [x] **Manajemen Donasi CSR & Tanda Terima Digital (`Tab 11 & 15`)**: Pencatatan penerimaan dan penyaluran donasi pihak ketiga/CSR secara transparan.
- [x] **Portal Transparansi Publik Non-PII (`Tab 12 / Transparansi Publik`)**: Pratinjau rekap agregat kinerja tanggap darurat dan donasi yang mematuhi **UU PDP No. 27/2022** tanpa data pribadi warga.
- [x] **Telemetri Sensor EWS & Zonasi GeoJSON KRB (`EwsAndGeoJsonZonasiPanel`, `Tab 13`)**: Kerangka HUD pemantauan sensor EWS lapangan (`EwsSensorRepository`), uji simulasi eskalasi peringatan dini, serta poligon zonasi KRB deskriptif (`GeoJsonZonasiRepository`) (*saat ini masih berbasis preset/simulasi memori aplikasi*).
- [x] **Pemeliharaan Alat Berat BPBD & Simulasi Routing Evakuasi (`HeavyEquipmentAndRoutingPanel`, `Tab 14`)**: Manajemen kesiapan dan status operasi alat berat (`HeavyEquipmentAssetRepository`) serta simulasi rute evakuasi alternatif (`EvacuationRoutingRepository`) (*rute masih berbasis daftar statis memori*).
- [x] **Dapur Umum & WASH Posko Standar Sphere / Perka BNPB (`PoskoKitchenWashPanel`, `Tab 16` Klaster Kaji Cepat & Posko — `v2.1.1–v2.1.2`)**:
  - [x] Fondasi Room v24 (`DapurUmumLogEntity`, `WashPoskoDailyEntity`, `PoskoKitchenWashDao`), logika hitung rasio jamban, liter air bersih/jiwa/hari, deteksi badge `PERLU_BILIK_AMAN`, input cepat porsi `-10/angka/+10`, validasi jamban berfungsi & pengungsi WASH adaptif, serta peringatan kesesuaian porsi MPASI/ibu menyusui/lansia (`PoskoKitchenWashManager`).
  - [x] Auto-relay offline-first ke Cloud Firestore resmi (`FirestoreHelper`, `dapur_umum_logs` & `wash_posko_daily`, dengan guard Demo/Sandbox di `PoskoKitchenWashSyncManager`) + aturan `firestore.rules` tervalidasi skema & ter-deploy, kontrol RBAC, dan Ekspor/Share teks ringkas ke Pusdalops.
- [x] **Cetak PDF & TTE QR Form Kaji Cepat (Rapid) TRC (`v2.1.1`)**:
  - [x] Generator PDF A4 resmi BPBD Kabupaten Mukomuko (`TrcRapidAssessmentPdfExporter`) sebagai bukti pendukung rekomendasi penetapan status darurat oleh Kepala Daerah.
  - [x] Alur pengajuan dan pengesahan **TTE QR** khusus jabatan **`Ketua TRC BPBD Kabupaten Mukomuko`** (`TteDocumentCategory.FORM_RAPID_TRC` -> `SLOT_RIGHT_STANDARD`), menggantikan jabatan ASN Tier 1/2/3.
- [x] **Siklus Waktu Resmi Status Keadaan Darurat Bencana (`EmergencyStatusCyclePanel`, `Room v25`, `v2.1.1`)**:
  - [x] Berbasis regulasi riil terverifikasi: **UU No. 24/2007** (Ps. 48, 50 ayat 1, 51 ayat 2), **PP No. 21/2008** (Ps. 23 & 26 — jendela SAR optimal 7 hari), **PP No. 22/2008**, **Perka BNPB No. 3/2016**, **Peraturan BNPB No. 4/2020** (Ps. 1 angka 8 & 9 — definisi Transisi Darurat & DSP), **Peraturan BNPB No. 3/2022**, **Permendagri No. 77/2020** (BTT), dan **Permendagri No. 83/2022 (`300.2.6` / `100.3.3`)**.
  - [x] Hitung mundur masa berlaku SK (`AMAN`, `≤ H-3`, `≤ H-1`, `KEDALUWARSA`), pengingat evaluasi SAR 7 hari, form penetapan/perpanjangan SK ke-N/transisi fase/penutupan terkunci RBAC, sinkronisasi `IncidentCommandRepository` + audit log append-only `emergency_status_cycle_logs` (Room v25 ↔ Firestore lokal; deploy aturan produksi menunggu penggabungan akhir), serta pengayaan konsideran hukum PDF Surat Pernyataan Status Bencana Bupati.
- [x] **Otomatisasi Backup Terjadwal Mingguan/Bulanan Firestore ke Cloud Storage (`functions/index.js`, `ScheduledFirestoreBackupManager`, `ScheduledBackupControlCard`)**: Cloud Functions terjadwal (`asia-southeast2`, Mingguan `0 2 * * 0` WIB & Bulanan `0 3 1 * *` WIB), WorkManager periodik terkompresi `.json.gz`, aturan keamanan `app_settings/backup_schedule` + `scheduled_backup_logs`, serta panel kontrol Admin Tier 1.

---

## BAB 12: MASTER PRD GAP — MODUL STANDAR NASIONAL YANG BELUM TERPASANG DI APLIKASI

Mengacu pada standar penanggulangan bencana nasional (**UU No. 24/2007**, **PP No. 21/2008**, **Perka BNPB SKPDB**, **JITUPASNA Perka 15/2011**, **R3P Perban 5/2017**, **Destana Perka 1/2012**, **SPAB**, **Klaster Nasional**, & **DIBI / Satu Data Bencana**), berikut modul dan integrasi khusus yang **belum terpasang** atau baru tersedia dalam bentuk simulasi/kerangka awal di aplikasi:

### 12.1. Fase Pra-Bencana (Mitigasi & Kesiapsiagaan Komunitas)
- [ ] **Manajemen Operasional Destana (20 Indikator Perka BNPB No. 1/2012), KSB & SPAB** *(Saat ini baru kuis simulasi & catatan RPB)*: Penilaian indeks ketangguhan desa (20 indikator), daftar pengurus/relawan desa, inventaris rambu/titik kumpul mikro RT/RW, serta penjadwalan & berita acara *drill* evakuasi berkala sekolah/desa.
- [ ] **Daftar Prioritas Evakuasi Warga Rentan Pra-Bencana (*By-Name By-Address*)**: Basis data bersama perangkat desa/Puskesmas untuk memetakan lokasi warga berkebutuhan khusus (lansia lumpuh/pasien bergantung alat medis di zona merah) agar dijemput TRC sebelum puncak bencana.
- [ ] **Telemetri Sensor EWS Real-Time (AWLR/ARR) & Overlay Interaktif `krb_mukomuko.geojson`**: Penarikan data persisten lintas perangkat dari perangkat telemetri sungai/hujan BBWS/PUPR beserta grafik elevasi muka air, render penuh `res/raw/krb_mukomuko.geojson` sebagai poligon interaktif pada peta evakuasi, serta kalkulasi otomatis estimasi jiwa terpapar per kecamatan.

### 12.2. Fase Tanggap Darurat (Operasional Lapangan & Klaster Nasional)
- [x] **Pelacakan Korban Hilang, Reuni Keluarga (*Restoring Family Links*), & Antemortem DVI** *(Terpasang `Tab 17 • Room v26` — menunggu deploy gabungan akhir `firestore.rules` produksi)*: Pencatatan orang hilang/anak terpisah/DVI terpilah (Perban BNPB 9/2023), hitung mundur SAR 7 hari (UU 29/2014 Ps. 34), pencarian keluarga aman UU PDP (masking nama tanpa HP/medis), form Ante-Mortem Merah/Pink (Perkap 12/2011: ≥1 primer / ≥2 sekunder), & 8 dasar hukum riil (UU 1/2018 & PP 7/2019, Perkap 5/2014, UU 35/2014 & PP 78/2021, UU 27/2022, UU 24/2007).
- [x] **Pengelolaan Huntara & Layanan Perlindungan Rentan (GEDSI / GBV / Disabilitas / CFS)** *(Terpasang `Tab 19 • Room v28` — menunggu deploy gabungan akhir `firestore.rules` produksi)*: Standar ruang bilik ≥3,5 m²/jiwa (Perka BNPB 3/2023), sekat privasi/ventilasi (Perka 13/2014), akses ramp disabilitas & Ruang Ramah Anak/CFS (UU 8/2016, PP 42/2020, PP 78/2021), alat bantu ULD-PB terpilah (Perka 14/2014 & Perban 9/2023), kanal aman GBV/TPKS anonim bebas PII dengan isolasi RBAC (UU 12/2022 Ps. 68 & UU PDP 27/2022), & 8 dasar hukum riil.
- [x] **Penanganan Aset Mata Pencaharian, Perahu Kerja & Evakuasi Ternak** *(Terpasang `Tab 20 • Room v29` — menunggu deploy gabungan akhir `firestore.rules` produksi)*: Titik kandang evakuasi ternak, air/pakan/dokter hewan, segregasi sehat vs sakit & sanitasi bangkai (Permentan 14/2024, PP 95/2012 Ps. 107, UU 18/2009 jo. 41/2014), aset kerja/perahu/sawah + status AUTP/AUTS/Asuransi Nelayan (UU 19/2013, Permentan 40/2015, UU 7/2016, Permen KP 12/2014 & 18/2016), log distribusi pakan lintas Dinas, & ringkasan agregat non-PII (UU PDP 27/2022).
- [ ] **Routing Evakuasi Dinamis *Turn-by-Turn* (OSRM) & Peta Sektor/Grid SAR Gabungan** *(Prioritas Jangka Menengah — saat ini rute Tab 14 masih simulasi statis memori)*: Navigasi dinamis menghindari titik jalan putus/longsor terverifikasi petugas serta peta pembagian sektor/grid pencarian tim SAR gabungan.
- [ ] **Komunikasi Darurat Jarak Jauh Saat Blackout (SMS Fallback & Buku Log Radio VHF/HF)** *(Prioritas Jangka Menengah)*: Jalur SMS Gateway Terkompresi ketika BTS lumpuh total serta Buku Log Radio Komunikasi Darurat (VHF/HF/Repeater BPBD–RAPI–ORARI) untuk call sign, frekuensi, jam kontak, dan isi berita lapangan.
- [ ] **Portal / Akun Eksternal 2-Arah Lintas OPD, TNI/Polri, Basarnas, & PMI** *(Prioritas Jangka Menengah — saat ini Tab 9 masih dikelola internal BPBD)*: Akses terbatas bagi perwakilan instansi luar BPBD untuk menerima disposisi tugas, memperbarui progres lapangan klaster masing-masing, serta melaporkan BKO/SPMT personel secara dua arah.

### 12.3. Tata Kelola Status Darurat & Keuangan Kebencanaan (BTT / DSP)
- [x] **Siklus Waktu Resmi Status Keadaan Darurat (`Normal -> Siaga -> Tanggap -> Transisi Darurat`)** *(Terpasang `Room v25` di `IncidentCommandSystemTab` — tinggal deploy gabungan akhir `firestore.rules` produksi)*: Pengingat H-3/H-1/kedaluwarsa SK, evaluasi SAR optimal 7 hari (PP 21/2008), perpanjangan SK ke-N, fase formal **Transisi Darurat ke Pemulihan** (Perban BNPB 4/2020 Ps. 1 angka 8), katalog 8 dasar hukum riil, & audit log append-only.
- [x] **Modul Operasional Realisasi Belanja Tidak Terduga (BTT) & Dana Siap Pakai (DSP)** *(Terpasang `Tab 18 • Room v27` — menunggu deploy gabungan akhir `firestore.rules` produksi)*: RKB & Pagu BTT/DSP/Refocusing DPA (PP 12/2019 Ps. 68–69), checklist 7 syarat DSP (Perban BNPB 4/2020), kanal TU/LS/Transfer DSP & BKU/LPJ (Permendagri 77/2020), serapan harian Swakelola/Penunjukan Langsung (Peraturan LKPP 6/2024 pencabut 13/2018), pemisahan fungsi verifikasi SPJ, lampiran bukti Photo Picker, & arsip kode 300.2/900 (Permendagri 83/2022).
- [x] **Modul SLA & Akuntabilitas Kalaksa (25 Menit) & Tanggapan Wajib** *(Terpasang `Room v39` — `firestore.rules` ter-deploy)*: SLA 25 menit (1.500.000 ms) sejak `receivedByOfficerAt` hingga `sptIssuedAt`, WorkManager periodik (15m) + one-time (25m), Dialog Wajib Tanggapan Kalaksa/Manajer (RBAC ketat, min. 10 karakter, non-dismissible), serta Card Umpan Balik Warga ber-Toast SharedPreferences.

### 12.4. Fase Pasca-Bencana (JITUPASNA Lengkap & R3P Multi-Sektor)
- [x] **JITUPASNA Lengkap 5 Sektor & Pemisahan Eksplisit *Damage* vs *Loss* (`Perka BNPB No. 15/2011`)** *(Terpasang `Room v44` — `jitupasna_damage` & `jitupasna_loss`, ekspor PDF/CSV, sinkronisasi Firestore & hardening rules v2.2.0)*.
- [x] **Penyusunan Dokumen R3P (`Perban BNPB No. 5/2017`) & Pemantauan Huntap** *(Terpasang pada modul `R3pHuntapPanel` & `r3p_huntap` Room/Firestore)*.

### 12.5. Operasional Pusdalops, Dokumentasi Lapangan & Tata Kelola Rilis (`v2.1.4–v2.2.1` — SELESAI)
- [x] **SOP In-App Terpusat (18 SOP, `SopGate` & Audit Log) & Glosarium Offline (69 Istilah)** *(Terpasang sejak `v2.1.4`)*.
- [x] **Dokumentasi Lapangan Real-Time SHA-256 (`Room v45` — `field_documentations` & `field_doc_report_links`)**: Watermark 2 baris anti-tabrakan, lampiran Laporan Harian, audit trail, sinkronisasi offline-first ke Firebase Storage/Firestore, dan **`pullRemoteFieldDocs()` (`v2.2.1`)** agar operator piket Pusdalops dapat langsung mengakses foto lapangan tersinkron.
- [x] **Manajemen Shift Langsung 3 Slot (PAGI/SIANG/MALAM) Khusus Sesi Admin & Checklist Kesiapan (`Room v46` — `pusdalops_shifts` & `shift_checklists`)**: Pemilihan petugas langsung oleh Admin tanpa menunggu serah terima (`TERJADWAL`/`AKTIF`), listener real-time Firestore, pembersihan `catatanShift` kosong, dan area aman gestur `navigationBarsPadding()`.
- [x] **FCM Token Registry (`Room v47` — `fcm_tokens`), Penyelarasan Skema `citizen_disaster_reports` (`Room v48`) & Diagnostik Uji Push Supabase Edge (`fcm-push`, `v2.2.1`)**: Pemetaan 8 channel notifikasi tanpa paket Blaze / Cloud Functions dengan pembacaan aman `BuildConfig.EDGE_FCM_SECRET`.
- [x] **Distribusi Logistik Darurat Multi-Komoditas & 11 Satuan Cepat (`v2.2.1`)**: Fitur `+ Tambah Item` atomik (`distributeEmergencyRapidAidBatch`) pada Tab 3 Distribusi Warga untuk mode Item Non-Register maupun Dari Stok Gudang, tambahan satuan `Buah, Karpet, Kg, Gulung, Batang, Lusin`, serta penayangan konsisten panel Cetak SPT & Surat Jalan di Tab 4.
- [x] **Pemulihan Aturan Pengajuan QR TTE & Hardening `firestore.rules` (`v2.2.0`)**: Khusus **Laporan Harian Pusdalops** diajukan Operator Pusdalops dan dibuka bagi Sesi Admin untuk Audit; seluruh dokumen resmi lainnya (Logistik, E-Office, SPT TRC, Tren Bencana, Prakiraan Cuaca, DaLA, Relawan, PDF SOP/Teknis/Presentasi/Proposal) terbuka bagi seluruh akun Petugas Resmi BPBD (tertutup bagi Warga/Relawan & Demo/Sandbox). Helper keamanan `firestore.rules` kini menggunakan pengecekan `exists()` aman & pencocokan peran BPBD *case-insensitive*.

### 12.6. Interoperabilitas Sistem Nasional, API Pemerintah, & Pra-Rilis Google Play Store
- [ ] **Ekspor Terstandar ke DIBI BNPB & Satu Data Kebencanaan** *(Prioritas Jangka Panjang)*: Format ekspor otomatis (Excel/JSON/XML) sesuai kode wilayah Kemendagri & taksonomi kejadian `dibi.bnpb.go.id` tanpa input ulang manual.
- [ ] **Koneksi Live API Resmi Pemerintah (*Saat Ini Offline/Simulasi*)** *(Prioritas Jangka Panjang)*: API **PKS Disdukcapil** untuk verifikasi NIK/KK langsung, **BSrE BSSN** untuk sertifikat TTE nasional, serta **Live API InaRISK BNPB & GEOMIMO BRIN** untuk lapisan indeks risiko dan sebaran asap/hotspot dinamis.
- [ ] **Penyelesaian Akhir Pra-Rilis Play Console** *(mengacu `PRE_RELEASE_PENDING_CHECKLIST.md`)*: Atribusi resmi instansi penuh, migrasi ke **Google Play In-App Updates API**, penetapan `applicationId` resmi instansi, URL Kebijakan Privasi UU PDP pada domain `.go.id` + Data Safety, deploy final aturan produksi `firestore.rules` (termasuk seluruh koleksi modul baru v2.2.0), serta akun uji (*App Access*) Google Play.

---

## BAB 13: PETA PRIORITAS IMPLEMENTASI BERTAHAP (GAP MASTER PRD)

1. **Jangka Pendek (Operasional Lapangan Paling Krusial):**
   - *(Selesai Fondasi + UI + Sync Lokal)* Modul **Dapur Umum & WASH Posko** (`Tab 16` — tinggal penggabungan aturan produksi `firestore.rules`),
   - *(Selesai `Tab 17 • Room v26`)* **Pelacakan Korban Hilang & Reuni Keluarga (*RFL/DVI*)** *(rules produksi menunggu deploy akhir)*,
   - *(Selesai `Room v25`)* **Siklus Waktu Status Keadaan Darurat**, *(Selesai `Tab 18 • Room v27`)* **Realisasi Anggaran BTT/DSP**, *(Selesai `Tab 19 • Room v28`)* **Manajemen Huntara & Perlindungan Rentan (GEDSI/Disabilitas/GBV/CFS)**, & *(Selesai `Tab 20 • Room v29`)* **Penanganan Aset Mata Pencaharian & Evakuasi Ternak** *(rules produksi menunggu deploy akhir; SLA Kalaksa 1 Jam menunggu izin Bupati)*.
2. **Jangka Menengah (Integrasi Nyata & Lintas Instansi):**
   - Mengubah **Sensor EWS**, overlay interaktif **`krb_mukomuko.geojson`**, dan **Routing Evakuasi Dinamis** dari simulasi memori menjadi data persisten/dinamis nyata,
   - **Portal/Akun Eksternal 2-Arah OPD, TNI/Polri, Basarnas, & PMI**,
   - **Mode Offline SMS Fallback & Buku Log Radio VHF/HF**.
3. **Jangka Panjang (Standar Nasional & Pasca-Bencana):**
   - **JITUPASNA 5 Sektor (*Damage vs Loss*) + R3P & Huntap**,
   - **Ekspor Otomatis DIBI BNPB & Satu Data Kebencanaan**,
   - **Live API Resmi Pemerintah (Disdukcapil, BSrE BSSN, InaRISK BNPB, GEOMIMO BRIN)**.

---

## BAB 14: TEMUAN AUDIT INTEGRASI & KONEKTIVITAS SISTEM (v2.2.0)

Catatan audit menyeluruh ini tersinkron langsung dengan tab **3. Temuan Audit** pada kartu **Master Dokumen & PRD Ringkas SIPAGAR KITA (Khusus Admin)**. Perbarui tanda `[x]`/`[ ]` di dokumen ini dan di `AdminMasterPrdSection.kt` (`CURRENT_SYNC_SCHEMA_VERSION`) setiap kali satu temuan selesai diperbaiki.

### A. Sudah Diperbaiki / Terverifikasi Aman (v2.2.0 — 12 Item)
- [x] **`audit_fcm_service_unified`** *(Selesai — Konflik Manifest)*: Layanan FCM disatukan ke `SipagarFcmService` (hapus duplikat `OfficerFcmMessagingService` di `AndroidManifest.xml`), seluruh logika legacy (IC Command, Background Alert Sync, Triase Warna, Laporan Warga) tetap aktif lewat delegasi ke `OfficerPushNotificationHelper`.
- [x] **`audit_fcm_bootstrap_startup`** *(Selesai — Belum Dipanggil)*: `FcmTokenManager.bootstrapOnAppStart` kini dipanggil dari `SipagarApplication.onCreate` sehingga channel, token, dan auto-retry offline aktif sejak aplikasi dimulai.
- [x] **`audit_fcm_gbv_collection_sync`** *(Selesai — Ketidaksesuaian Koleksi)*: Trigger `sendGbvDaruratNotification` diselaraskan dari `gbv_reports` ke `gbv_protection_reports` dan membaca field asli `GbvProtectionReportEntity`.
- [x] **`audit_fcm_deeplink_and_tester`** *(Selesai — Belum Diamati di UI & Diagnostik)*: Consumer `FcmDeepLinkRouter.pendingTarget` aktif di `MainActivity.kt` (tab Peringatan Dini diperbaiki ke Tab 5 & key `EXTRA_NAVIGATE_TAB` diselaraskan) + Dialog Diagnostik & Uji FCM di badge status `FCM: Aktif / Nonaktif`.
- [x] **`audit_trc_assets_missing_rules`** *(Selesai — Aset TRC / Kritis)*: Aturan keamanan `trc_assets` dan `trc_asset_logs` (Section 45) sudah ditambahkan ke `firestore.rules` dan berhasil di-deploy ke produksi (akses baca/tulis khusus petugas BPBD, hapus khusus Admin; dilengkapi helper bersama agar ukuran terkompilasi tetap di bawah batas 256 KB Firestore).
- [x] **`audit_backup_collections_incomplete`** *(Selesai — Backup Firestore)*: `SIPAGAR_BACKUP_COLLECTIONS` di `functions/index.js` diperluas dari 23 menjadi **seluruh 75 koleksi** `firestore.rules`, dan `BACKUP_COLLECTIONS` di `ScheduledFirestoreBackupManager.kt` diselaraskan ke **69 koleksi operasional**.
- [x] **`audit_duplicate_shift_notif_helper`** *(Selesai — Hapus Duplikat)*: File duplikat tidak terpakai `util/ShiftNotificationHelper.kt` (yang salah mengarahkan ke Tab 4) sudah dihapus; seluruh notifikasi shift terpusat di `data/shift/ShiftNotificationHelper.kt`.
- [x] **`audit_notif_report_mail_id_dropped`** *(Selesai — Deep-Link Detail)*: `extra_open_report_id` diteruskan ke `OfficerDashboardState` (reset filter, pilih tab aktif/arsip, pin peta, & fokus ID laporan), dan `EXTRA_OPEN_EOFFICE_MAIL_ID` otomatis membuka `EOfficeSecretariatScreen` beserta dialog detail surat terkait.
- [x] **`audit_prd_version_doc_drift`** *(Selesai — Sinkron Dokumen)*: Ringkasan PRD Admin diperbarui ke `v2.2.0 / Tab 0–29 / Room v48`, deskripsi SOP `DeveloperInfoCard.kt` diperbarui ke `Room v48`, dan checklist diselaraskan ke **6 Dokumen Pribadi Developer** (termasuk `Working Paper IADI v1.0`).
- [x] **`audit_fallback_destructive_migration`** *(Selesai — Terverifikasi Debug-Only)*: `fallbackToDestructiveMigration(true)`, `fallbackToDestructiveMigrationOnDowngrade(true)`, dan `allowMainThreadQueries()` di `AppDatabase.kt` sudah terkunci di dalam `if (BuildConfig.DEBUG)` sehingga build Release produksi aman dengan 34 migrasi (`9→48`).
- [x] **`audit_orphan_ai_and_weather_ui`** *(Selesai — Disambungkan / Dibersihkan)*: `AirQualityAndUvCard` disambungkan kembali ke Tab 4 Prakiraan Cuaca (ketuk untuk membuka detail Tab 11); file tidak terpakai `GeminiWeatherSection.kt` dan `GeminiDirectApiClient.kt` sudah dihapus.
- [x] **`audit_unused_legacy_classes`** *(Selesai — Pembersihan Legacy)*: File mati `CitizenReportCloudSyncService.kt`, `EwsSensorRepository.kt`, `LaporanHarianRepository.kt`, dan `LanguageManager.kt` sudah dihapus; `FormLaporanHarianActivity` sengaja dipertahankan karena masih diuji aktif oleh `CitizenModeIsolationAndModuleGatingTest.kt`.

### B. Belum Selesai / Ditunda Menunggu Keputusan (9 Item)
- [ ] **`audit_sos_alerts_unwired`** *(FCM / Koordinasi — Ditunda)*: Trigger `sendSosNotification` mendengarkan `sos_alerts/{sosId}`, sengaja ditunda menunggu koordinasi pimpinan BPBD (mitigasi alarm palsu & literasi publik).
- [ ] **`audit_functions_not_deployed`** *(Deploy Server)*: Cloud Functions (`functions/`) dan file `.firebaserc` perlu di-deploy manual via `firebase deploy --only functions --project jazzakallah` (paket Blaze).
- [ ] **`audit_send_peringatan_dini_unwired`** *(FCM / UI)*: Callable `sendPeringatanDiniNotification` di `functions/fcm_notifications.js` belum dihubungkan ke tombol UI Admin/Kalaksa atau pemicu EWS mana pun.
- [ ] **`audit_fcm_logout_login_gap`** *(FCM / Auth)*: `FcmTokenManager.registerCurrentTokenAsync` & `deactivateTokensForLogoutAsync` baru dipanggil dari `SessionManager`, belum merata di seluruh jalur `OfficerAuthManager` (termasuk `logoutAdmin()`).
- [ ] **`audit_functions_gen1_gen2_mixed`** *(Teknis Server)*: `functions/index.js` memakai Gen 1 (`functions.pubsub` / `https.onCall`), sedangkan `functions/fcm_notifications.js` memakai Gen 2 (`firebase-functions/v2`).
- [ ] **`audit_play_integrity_endpoints_unused`** *(Region Diselaraskan / Menunggu Deploy)*: Region `generateIntegrityNonce` & `verifyIntegrityToken` di `functions/index.js` sudah diselaraskan ke `asia-southeast2`, tetapi Android (`PlayIntegritySecurityManager.kt`) masih memakai fallback sesi lokal sampai Cloud Functions di-deploy.
- [ ] **`audit_sync_managers_panel_only`** *(Sengaja Panel-Scoped)*: ±16 `observeConnectivityAndSync()` modul operasional sengaja diaktifkan saat panel dibuka agar mode Warga tidak membuka 16 DB Room/listener tambahan sebelum petugas login.
- [ ] **`audit_duplicate_jitupasna_modules`** *(Menunggu Keputusan — Tab 24 vs Tab 29)*: Tab 24 (`JitupasnaFiveSectorPanel`) memakai `jitupasna_damage_records` / `jitupasna_loss_records`, sedangkan Tab 29 (`JitupasnaPanel`) memakai `jitupasna_damage` / `jitupasna_loss`. Dipertahankan agar tidak ada data eksisting yang hilang sebelum pimpinan menentukan satu sumber kebenaran.
- [ ] **`audit_siren_dedup_unused`** *(Sirene — Teruji Unit Test)*: `SirenDeduplicationManager.kt` sudah teruji di `SirenDeduplicationAndValidationTest.kt` dan siap dihubungkan saat jalur pemicu sirene otomatis diaktifkan (kontrol manual Four-Eyes tetap aktif).

