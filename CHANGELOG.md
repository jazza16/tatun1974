# Catatan Perubahan & Riwayat Rilis (CHANGELOG) — SIPAGAR KITA

**Pusdalops-PB Badan Penanggulangan Bencana Daerah (BPBD) Kabupaten Mukomuko**

Dokumen ini mencatat seluruh **penambahan fitur**, **fungsi baru**, **peningkatan performa & tampilan**, serta **perbaikan bug & keamanan** pada setiap versi rilis aplikasi **SIPAGAR KITA** dalam bahasa Indonesia, dan disinkronkan langsung dengan catatan rilis di dalam aplikasi maupun GitHub Releases.

---

## [2.3.0] — "Pengosongan Data Dummy Bawaan & Integrasi Jarvis Standby Auto-Capture WA Resmi" (31 Desember 2026 • Build 37)

### 🤖 Jarvis Standby Auto-Capture Grup Resmi WhatsApp & Draf AI (Room v49)
- **Listener Notifikasi WA Whitelist (`WhatsappReportNotificationListener`) & Kebijakan Dinamis (`WaCapturePolicyRepository`)**: Penangkapan otomatis notifikasi grup WhatsApp resmi (`com.whatsapp` / `com.whatsapp.w4b`) berbasis kebijakan Firestore `app_settings/wa_capture_policy` (bawaan aman `enabled = false`), opt-in PDP eksplisit per perangkat, filter `allowedGroups`/`allowedSenders`/`requiredKeywords`, pengabaian pesan media-only atau pesan terpotong dengan notifikasi lokal fallback, deduplikasi hash SHA-256, serta nonaktif otomatis pada Mode Demo/Sandbox.
- **Ekstraksi AI Teredaksi PII (`SupabaseAiClient.ekstrakLaporanBencanaWa` & `AiRedactor`)**: Redaksi PII lokal sebelum dikirim ke Supabase Edge Function `ai-proxy` (`HttpURLConnection` + `org.json`, timeout 15s/30s, tanpa dependency Gradle baru & tanpa log isi mentah), mendukung pemisahan otomatis beberapa kejadian dalam satu pesan menjadi draf terpisah sesuai format resmi Perka BNPB.
- **Antrean Draf Room (`ai_report_drafts`), Layar Izin NLS & Pratinjau Jarvis**: Menambahkan entity Room v49 berstatus awal `DRAFT_AI` (tanpa auto-save/auto-sync Firestore), layar pengelolaan izin `JarvisNlsPermissionScreen`, layar tinjau `JarvisDraftPreviewScreen` (panel teks teredaksi vs hasil ekstraksi, toggle koreksi singkatan, sorotan `warnings`/`uncertainFields`), jalur fallback **Share Intent (`ACTION_SEND text/plain`)**, serta tombol terapkan ke **Form Laporan Harian** (status `PENDING_RELAY` dan sinkron Firestore memakai `CleanSlateVersionStamp` `appVersionCode = 37`).

### 🧹 Pengosongan Data Dummy Bawaan & Pemulihan QR TTE v2.3.0
- **Penghapusan Auto-Seed & Angka Baseline Dummy**: Menghapus data contoh dan nilai baseline dummy pada `AppDatabase` (`onCreate`), `IncidentCommandRepository`, `IncidentSummaryRepository`, `PoskoLogisticsRepository` (15 Posko Induk tetap siaga dengan `0` jiwa; stok gudang, mutasi, & distribusi NIK kosong), `RehabilitationProgressPanel`, dan `ShelterFacilityPanel` sehingga aplikasi tampil bersih (**0**) tanpa data simulasi.
- **Pembaruan Standar Tanpa Reset Paksa**: Penghapusan pembersihan otomatis, listener epoch jarak jauh, penguncian versi wajib, serta pembatasan versi di `firestore.rules` & `storage.rules` agar sesi login petugas, pairing QR TTE, dan APK versi sebelumnya tetap berjalan normal.
- **Kepatuhan Aturan & Stabilitas Dropdown QR TTE**: Deployment aturan live `firestore.rules` (lolos kompilasi <256 KB & 24/24 uji emulator) untuk mendukung metadata `appVersionCode`/`appVersionName` pada `signature_requests` dan `digital_signatures` (Petugas & Sesi Admin), serta stabilisasi pilihan dropdown penandatangan di `UniversalTteActionComponents.kt`.
- **Data Master Tetap Utuh**: Direktori 34 ASN resmi BPBD Kabupaten Mukomuko, konfigurasi master QR TTE, dan 6 koleksi whitelist tetap dipertahankan.

---

## [2.2.1] — "Uji Push FCM Supabase Edge, Distribusi Darurat Multi-Komoditas (+6 Satuan), & Akses Foto Lapangan Operator Piket" (30 Desember 2026 • Build 36)

### 🔔 Notifikasi FCM (Supabase Edge Function)
- **Klien Uji Push Server Tanpa Blaze (`SupabaseFcmPushClient`)**: Menambahkan klien ringan berbasis `HttpURLConnection` + `org.json` tanpa dependensi Gradle baru untuk menggantikan endpoint Cloud Function yang gagal `HTTP 404` pada paket Firebase Spark.
- **Integrasi Dialog Diagnostik & Uji FCM**: Mengalihkan tombol **Uji Push Server** ke Supabase Edge Function (`fcm-push`) dengan pemetaan 8 channel (`sos_critical`, `citizen_report`, `sla_overdue`, `early_warning`, `delegation`, `shift_reminder`, `checklist_failed`, `gbv_silent`), proteksi privasi **GBV (Senyap)**, pembacaan aman `BuildConfig.SUPABASE_URL` & `BuildConfig.EDGE_FCM_SECRET` tanpa log rahasia, serta pelaporan kode HTTP/timeout yang jelas. *(Tombol Uji Notifikasi Lokal tidak berubah.)*

### 📦 Distribusi Logistik Darurat Multi-Komoditas & Perluasan Satuan
- **Fitur `+ Tambah Item` Multi-Komoditas**: Mendukung pencatatan lebih dari satu komoditas dalam satu transaksi pada **Tab 3. Distribusi Warga (NIK / Darurat)** baik untuk mode **Item Non-Register** maupun **Dari Stok Gudang**, lengkap dengan tombol hapus baris item dan penyimpanan draft tahan rotasi layar.
- **Validasi Atomik Batch (`distributeEmergencyRapidAidBatch`)**: Memvalidasi seluruh baris item sebelum pencatatan agar tidak terjadi data parsial dan menolak duplikat komoditas dalam satu transaksi.
- **6 Pilihan Cepat Satuan Baru**: Menambahkan chip satuan **`Buah, Karpet, Kg, Gulung, Batang, Lusin`** melengkapi `Paket, Bungkus, Dus, Lembar, Unit` pada setiap baris Item Non-Register.
- **Ketersediaan Cetak SPT & Surat Jalan**: Memastikan bagian **Cetak SPT Petugas & Surat Jalan Distribusi** selalu tampil pada **Tab 4. Mutasi & Rantai Pasok** di modul Manajemen Posko & Logistik.

### 📷 Dokumentasi Lapangan Operator Piket Pusdalops
- **Akses Foto Tersinkron (`pullRemoteFieldDocs`)**: Menambahkan penarikan otomatis hingga 200 dokumentasi lapangan terbaru dari Firestore (`field_documentations`) ke Room lokal saat modul dibuka maupun melalui tombol sinkronisasi manual agar operator piket yang *standby* di Pusdalops dapat langsung mengakses foto lapangan untuk penyusunan laporan ke Pimpinan.

### 📱 Peningkatan Versi Aplikasi (`v2.2.1`)
- **In-Place Upgrade Build 36**: Meningkatkan `versionCode` menjadi **`36`** dan `versionName` menjadi **`2.2.1`** serta menyinkronkan `AppUpdateInfo.kt`, `DEFAULT_LATEST_VERSION`, `AdminMasterPrdSection.kt`, `RELEASE_NOTES.md`, `MASTER_PRD.md`, dan `ROADMAP.md` tanpa mengubah skema Room `v48`.

---

## [2.2.0] — "Penjadwalan Shift Langsung Sesi Admin, Dokumentasi Lapangan SHA-256 (Room v48), Pemulihan Aturan QR TTE & Hardening Firestore" (28 Desember 2026 • Build 35)
- **Manajemen Shift Langsung 3 Slot (PAGI/SIANG/MALAM) Khusus Sesi Admin & Sinkronisasi Real-Time** (`Room v46`), **Dokumentasi Lapangan SHA-256 (`Room v45`)**, **FCM Token Registry (`Room v47`)**, dan penyelarasan skema **`citizen_disaster_reports` (`Room v48`)**.
- **Pemulihan Aturan Pengajuan QR TTE Lintas Dokumen** & **Hardening `firestore.rules`** (helper `exists()` aman & pencocokan peran BPBD *case-insensitive*) serta perbaikan area aman gestur bawah (`navigationBarsPadding()`).
- **In-Place Upgrade Build 35**: `versionCode = 35`, `versionName = "2.2.0"`.

---

## [2.1.2] — "Rilis Stabil Penguatan Dapur Umum & WASH Posko + Prioritas Evakuasi Warga Rentan & Konsolidasi Lintas Modul" (19 Desember 2026 • Build 31)

### 🛠️ Penguatan Modul Dapur Umum & WASH Posko (`Tab 16 • Room v24`) & Daftar Prioritas Evakuasi Warga Rentan (`Tab 22 • Room v31`)
- **Daftar Prioritas Evakuasi Warga Rentan Pra-Bencana By-Name By-Address (`Tab 22 • Room v31`)**: Basis data lintas Desa/Puskesmas/ULD-PB/TRC dengan skoring otomatis P1 Merah (≥70)/P2 Oranye (45–69)/P3 Kuning (<45), persetujuan wajib & masking bawaan **UU PDP No. 27/2022**, 8 dasar hukum resmi, rekap desa & kebutuhan alat medis/ambulans/perahu karet non-PII untuk **Laporan Harian Pusdalops** (`CrossModuleOpsAggregator`), pintasan koordinasi lintas Tab (`Tab 7, 8, 17, 19`), serta aturan Firestore produksi aktif (`vulnerable_evac_priorities`, terverifikasi `17/17 pass` & *deployed*).
- **Sinkronisasi Cloud Resmi & Guard Demo/Sandbox (`Tab 16`)**: Memperbaiki fallback koneksi Firestore di `PoskoKitchenWashPanel` agar selalu mengarah ke database bernama resmi aplikasi (`FirestoreHelper`), serta menambahkan pengaman mode Demo/Sandbox pada `PoskoKitchenWashSyncManager` supaya log latihan tidak terunggah ke database produksi.
- **Usabilitas Lapangan & Validasi Form**: Menambahkan tombol cepat porsi makan (`-10` / input angka langsung / `+10`), kolom total pengungsi WASH adaptif dengan nilai otomatis posko, validasi jamban berfungsi terhadap total jamban, penanganan fallback posko siaga saat daftar posko belum terisi, serta perluasan izin simpan RBAC lintas jabatan petugas BPBD.
- **Keamanan, Navigasi & Sinkronisasi Dokumen Admin**: Memperketat validasi skema `firestore.rules` pada koleksi `dapur_umum_logs`, `wash_posko_daily`, dan `vulnerable_evac_priorities`, menyelaraskan pemetaan indeks `Tab 0–22` pada layar Komando TRC, serta menyinkronkan checklist Master PRD Admin (`35 selesai / 16 tertunda`) dan 5 Dokumen PDF Sesi Admin.

### 📱 Peningkatan Versi Aplikasi (`v2.1.2`)
- **In-Place Upgrade Build 31**: Meningkatkan `versionCode` menjadi **`31`** dan `versionName` menjadi **`2.1.2`** dengan tetap menjaga kompatibilitas pembaruan langsung tanpa menghapus data lokal atau sesi login petugas.

---

## [2.1.1] — "Rilis Lengkap Operasional Darurat & Lintas Modul: Dapur/WASH, Cetak Rapid TTE, Siklus Status SK, RFL/DVI, BTT/DSP, Huntara/GEDSI, Ternak & Aset, Koneksi Laporan Harian Pusdalops & Kwitansi TTE Donasi" (18 Desember 2026 • Build 30)

### 🚀 Modul Operasional Baru Terpasang (`Tab 16–20` & Komando SKPDB)
- **Dapur Umum & WASH Posko Standar Sphere / Perka BNPB (`Tab 16 • Room v24`)**: Validasi rasio jamban & air bersih, badge `PERLU_BILIK_AMAN`, peringatan porsi MPASI/busui/lansia, auto-sync Firestore offline-first, ekspor ringkasan, serta perapian tab ganda.
- **Cetak PDF & TTE QR Form Kaji Cepat (Rapid) TRC**: Generator PDF A4 bukti pendukung rekomendasi penetapan status darurat ke Kepala Daerah dengan penanda tangan TTE QR khusus jabatan **`Ketua TRC BPBD Kabupaten Mukomuko`**.
- **Siklus Waktu Resmi Status Keadaan Darurat (`Room v25` di `IncidentCommandSystemTab`)**: Hitung mundur H-3/H-1/kedaluwarsa SK, evaluasi SAR optimal 7 hari (PP 21/2008), perpanjangan SK ke-N, fase formal **Transisi Darurat ke Pemulihan**, 8 regulasi riil (UU 24/2007, PP 21 & 22/2008, Perka 3/2016, Perban 4/2020 & 3/2022, Permendagri 77/2020 & 83/2022), audit log append-only & pengayaan PDF SK Bupati.
- **Pelacakan Korban Hilang, Reuni Keluarga (RFL/PHK) & Antemortem DVI (`Tab 17 • Room v26`)**: Batas SAR 7 hari (UU 29/2014 Ps. 34), layanan PHK/RFL PMI (UU 1/2018 & PP 7/2019), Form Ante-Mortem Merah/Pink (Perkap 12/2011 & 5/2014), pencarian keluarga aman UU PDP (masking nama tanpa HP/medis), perlindungan anak (UU 35/2014 & PP 78/2021), data terpilah (Perban 9/2023), serta sinkronisasi Firestore.
- **Operasional Realisasi Anggaran BTT & DSP (`Tab 18 • Room v27`)**: RKB & Pagu BTT/DSP/Refocusing DPA (PP 12/2019 Ps. 68–69), checklist 7 syarat DSP (Perban 4/2020), serapan harian Swakelola/Penunjukan Langsung (Peraturan LKPP 6/2024 pencabut 13/2018), verifikasi SPJ dengan pemisahan fungsi (Permendagri 77/2020), serta penegasan pengecualian dari Laporan Harian Pusdalops.
- **Manajemen Huntara & Perlindungan Rentan GEDSI/Disabilitas/GBV/CFS (`Tab 19 • Room v28`)**: Standar ruang ≥3,5 m²/jiwa (Perka BNPB 3/2023), sekat privasi/ventilasi (Perka 13/2014), ramp disabilitas & Ruang Ramah Anak/CFS (UU 8/2016, PP 42/2020, PP 78/2021), alat bantu ULD-PB terpilah (Perka 14/2014 & Perban 9/2023), serta kanal aman GBV/TPKS anonim bebas PII dengan isolasi RBAC ketat (UU 12/2022 Ps. 68 & UU PDP 27/2022).
- **Penanganan Aset Mata Pencaharian, Perahu Kerja & Evakuasi Ternak (`Tab 20 • Room v29`)**: Kandang evakuasi ternak, air/pakan/dokter hewan, segregasi sehat/sakit & sanitasi bangkai (Permentan 14/2024, PP 95/2012 Ps. 107, UU 18/2009 jo. 41/2014), inventaris perahu/sawah/alsintan + status AUTP/AUTS/Asuransi Nelayan (UU 19/2013, Permentan 40/2015, UU 7/2016, Permen KP 12/2014 & 18/2016), log distribusi pakan/veteriner lintas Dinas, & ringkasan non-PII.
- **Manajemen Operasional Destana (20 Indikator), KSB & SPAB (`Tab 21 • Room v30`)**: Skoring 20 indikator resmi Perka BNPB 1/2012 (Pratama 20–35, Madya 36–50, Utama 51–60) & SNI 8357:2017, unit KSB & lumbung sosial (Permensos 128/2011), 3 Pilar SPAB (Permendikbud 33/2019), jadwal & berita acara gladi evakuasi, rujukan UU Desa 6/2014 & Permendesa PDTT 7/2023, serta ringkasan non-PII.

### 🔗 Integrasi Lintas Modul, Perbaikan Bug & Keamanan Rilis
- **Koneksi Otomatis Lintas Modul ke Laporan Harian Pusdalops (`CrossModuleOpsAggregator`)**: Seluruh modul operasional (termasuk Destana/KSB/SPAB) otomatis tersaji untuk pimpinan pada **Form Laporan Harian Pusdalops & PDF** saat terjadi kejadian bencana/data aktif (RFL/GBV hanya angka agregat anonim), dilengkapi bilah navigasi koordinasi lintas modul di layar Komando TRC; **penggunaan BTT & DSP dikecualikan secara tegas** sebagai tanggung jawab keuangan spesifik.
- **Perbaikan Fungsi *Scroll* Penuh**: Memperbaiki masalah tidak bisa digulir pada panel **BTT & DSP** (`Tab 18`) dan **RFL & DVI** (`Tab 17`) setelah audit menyeluruh seluruh tab Komando TRC.
- **Kwitansi Donasi & CSR Ber-TTE Petugas Sesi Login, Hardening R8/ProGuard & *In-Place Upgrade* Build 30**: PDF kwitansi resmi terkunci pada petugas login, perlindungan `FileProvider ClipData` Android 10–16, sinkronisasi Master PRD/Checklist Admin (34 selesai, 17 tertunda), serta `versionCode = 30` / `versionName = "2.1.1"`.
- **Status Aturan Cloud**: Aturan keamanan `firestore.rules` untuk seluruh koleksi operasional termasuk `destana_assessments`, `ksb_spab_units`, dan `community_drill_logs` telah diterapkan (*deployed*) ke server produksi.

---

## [2.1.0] — "Pemasangan Lintas Modul 15 Tab Komando TRC Terpadu, Optimasi Layar Tab 9–13, Sensor EWS IoT & GeoJSON KRB, Alat Berat & Routing Dinamis, Fix Nearby 8032 & Sinkronisasi Penuh Dokumen Admin" (16 Desember 2026 • Build 29)

### 🚀 Pemasangan Lintas Modul Komando TRC (`Tab 6–15` & `Tab 5 Posko`)
- **Peningkatan Versi & Pembaruan Langsung (*In-Place Upgrade* Build 29)**: Menaikkan `versionName` ke **`2.1.0`** dan `versionCode` ke **`29`** dengan tetap menjaga `applicationId` serta kunci penandatanganan agar perangkat **`v1.0.0–v2.0.1`** langsung terpasang tanpa *uninstall* dan tanpa menghapus sesi maupun arsip lokal.
- **Panel UI Baru Tab 14 (`14. Sensor EWS & Zonasi`) & Tab 15 (`15. Alat Berat & Rute`)**: Memasang `EwsAndGeoJsonZonasiPanel` dan `HeavyEquipmentAndRoutingPanel` pada `TrcCommandAndRapidAssessmentScreen` (dilindungi RBAC sesi petugas) untuk pemantauan telemetri sensor EWS IoT, uji eskalasi peringatan dini, poligon zonasi KRB GeoJSON per desa, status kesiapan alat berat BPBD, serta manajemen hambatan rute evakuasi dinamis.
- **Perapian Menyeluruh UI/UX Tab 9–13 (Anti-Tergencet & Anti-Bertumpuk)**: Mengoptimalkan tata letak kartu metrik, header `weight(1f)`, serta tombol sentuh minimal `48.dp` pada Tab 9 Kapasitas Shelter, Tab 10 Klaster OPD, Tab 11 Rehabilitasi Rumah, Tab 12 Donasi CSR, dan Tab 13 Portal Transparansi Publik Non-PII.
- **Sinkronisasi Penuh Dokumen Sesi Login Admin & Master PRD**: Memperbarui checklist Master PRD sesi Admin (`defaultCompleted = true` untuk 11 item pemasangan lintas modul + migrasi versi skema checklist), Kartu Info Pengembang, serta 5 Dokumen PDF Developer (**Teknis & Alur**, **Keynote Launching**, **SOP 5 Bab + Sub-Bab 2.7/3.9**, **Proposal Kerja Sama Mandiri**, dan **Naskah Ringkas Presentasi Pimpinan**).

---

## [2.0.1] — "Rilis Puncak Integrasi Lanjutan PRD & RoadMap: Komunikasi Offline Mesh TRC (Nearby Connections + Fix 8032), Inventaris Aset TRC, Surveilans Kesehatan & Psikososial Posko, Telemetri EWS IoT, Overlay GeoJSON Zonasi, Pemeliharaan Alat Berat BPBD, & Routing Evakuasi Dinamis" (16 Desember 2026 • Build 28)

### 🚀 Konsolidasi Rilis Puncak Lanjutan (`v2.0.1`)
- **Peningkatan Versi Mayor & Pembaruan Langsung (*In-Place Upgrade* Build 28)**: Menaikkan `versionName` ke **`2.0.1`** dan `versionCode` ke **`28`** dengan tetap mempertahankan `applicationId` dan kunci penandatanganan resmi sehingga seluruh perangkat **`v1.0.0–v2.0.0`** dapat langsung memperbarui aplikasi tanpa *uninstall* serta tanpa menghapus arsip laporan, sesi login, maupun PIN Cloud petugas.
- **Komunikasi Offline Mesh TRC (`Tab 6 Komando TRC`)**: Pertukaran paket taktis darurat antarperangkat tanpa seluler menggunakan Google Nearby Connections API (lengkap dengan perbaikan izin `ACCESS_WIFI_STATE` untuk mengatasi Error `8032`), antrean lokal Room (`TacticalMeshPacketEntity`), validasi session key, serta auto-relay ke Cloud Firestore (`trc_mesh_messages`) saat online.
- **Inventaris & Kesiapan Aset TRC (`Tab 7 Komando TRC`)**: Manajemen peralatan darurat (Perahu Karet, Genset, Pompa Air, Chainsaw, Kendaraan, Komunikasi) lengkap dengan Room DAO, checkout/checkin GPS, penjadwalan servis berkala, riwayat timeline, dan QR Label aset.
- **Surveilans Kesehatan & Psikososial Posko (`Tab 8 Komando TRC` & `Tab 5 Posko`)**: Pelaporan harian surveilans pengungsi dengan deteksi dini **`WASPADA_KLB`**, pemantauan stok obat P3K kritis & kedaluwarsa (*FEFO*), rujukan medis IGD instan via WhatsApp/Telepon, log psikososial, RBAC petugas, dan aturan `firestore.rules`.
- **Integrasi Telemetri Sensor EWS / IoT Lapangan**: Pemantauan langsung telemetri sensor mandiri desa/kecamatan (Rain Gauge, Water Level, Accelerometer).
- **Overlay Dinamis Zonasi KRB & RPB/RTRW Berbasis GeoJSON per Desa**: Peta interaktif poligon wilayah rawan bencana langsung pada peta warga.
- **Modul Pemeliharaan Aset & Alat Berat BPBD**: Inventarisasi kesiapan alat, riwayat servis, dan penugasan piket logistik alat berat.
- **Routing Jalur Evakuasi Dinamis (Menghindari Jalan Putus/Longsor)**: Navigasi alternatif otomatis saat jalur evakuasi utama terhalang bencana.

---

## [2.0.0] — "Rilis Besar Generasi Baru: Scan Cepat e-KTP/NIK Terkunci Anti-Kecurangan & Wilayah Mukomuko (170601–170615), Skema Khusus SKPDB (Perka BNPB No. 3 Tahun 2016), Validasi Anti-HOAX & Pembuktian Terbalik, Simulasi 15 Kecamatan & Arsitektur Ringan" (11 Desember 2026 • Build 27)

### 🚀 Konsolidasi Rilis Besar Generasi Baru (`v2.0.0`)
- **Peningkatan Versi Mayor & Pembaruan Langsung (*In-Place Upgrade* Build 27)**: Menaikkan `versionName` ke **`2.0.0`** dan `versionCode` ke **`27`** dengan tetap mempertahankan `applicationId` dan kunci penandatanganan resmi sehingga seluruh perangkat **`v1.0.0–v1.4.6`** dapat langsung memperbarui aplikasi tanpa *uninstall* serta tanpa menghapus arsip laporan, sesi login, maupun PIN Cloud petugas.
- **Optimasi Arsitektur APK Ringan (ML Kit Play Services OCR)**: Beralih ke modul OCR tipis berbasis Google Play Services yang memangkas ~40+ MB ukuran paket instalasi tanpa mengurangi akurasi maupun kemampuan pemindaian e-KTP *on-device*, disertai sinkronisasi otomatis nomor versi pada User-Agent peta dan ekspor dokumen eksekutif pimpinan.

### 🪪 Distribusi Logistik Cerdas: Scan Cepat e-KTP/NIK Terkunci Anti-Kecurangan & Wilayah Mukomuko (`170601–170615`)
- **Penguncian Anti-Kecurangan Kolom NIK & Nama (Wajib Scan Cepat e-KTP — Non-Manual)**: Kolom **NIK Penerima Bantuan** dan **Nama Lengkap Kepala Keluarga** dikunci mutlak (`read-only` di UI & tervalidasi di repository) sehingga penyaluran logistik hanya sah bila **NIK 16 Digit & Nama pemilik e-KTP** terbaca utuh dari pemindaian e-KTP asli dan tercetak dengan stempel **Terkunci Scan e-KTP** pada **Log Audit Distribusi** serta **Berita Acara Stock Opname (CSV & PDF)**.
- **Scan Cepat e-KTP / NIK Presisi (CameraX + ML Kit Play Services OCR)**: Kamera langsung dengan bingkai e-KTP, senter/flash, ketuk-fokus, konsensus 3 frame identik, penguncian pembacaan Nama pada kolom kanan sejajar label `Nama`, layar penuh adaptif aman gestur HP, serta opsi baca **Dari Foto** (Photo Picker tanpa izin penyimpanan) tanpa menyimpan foto KTP warga (**UU PDP No. 27/2022**).
- **Validasi 15 Kecamatan Resmi Mukomuko (`170601–170615`) & Pengaman KTP Luar Daerah**: Verifikasi otomatis kode wilayah Kemendagri, deteksi perkiraan Lansia, peringatan instan Anti-Data Ganda, jalur siap-API PKS Disdukcapil, serta opsi **Bantuan Bersyarat (UU 24/2007)** wajib verifikator wilayah & catatan domisili.

### 🚨 Skema Khusus Komando Darurat (SKPDB — Perka BNPB No. 3 Tahun 2016) & Modul Lintas Lini
- **SKPDB Penuh & Aturan Mutlak Lintas Modul**: Penugasan khusus `IC`/`SKPDB` di Direktori Personil, Panel `2B. Posko Utama & Staf Komando SKPDB`, penerbitan & cetak PDF **Keputusan Bupati Mukomuko Aktivasi SKPDB (`300.2.6/BUPATI-MMK`)** ber-Kop **Garuda Pancasila** tanpa logo Daerah & BPBD, nomor surat tinta hitam, margin & nomor halaman resmi, dan pengesahan **Bupati Mukomuko** tanpa gelar/NIP sesuai **Perbup Mukomuko No. 16 Tahun 2024 Pasal 22–44**, dilengkapi **Upload SK Resmi Setda (PDF / Foto Scan maks. 2 MB)** tersinkron Cloud sebagai antisipasi fasilitasi SK dari Sekretariat Daerah, disertai validasi kelengkapan wajib sebelum status **Tanggap Darurat** / penerbitan **SPT TRC/DALA** serta penguncian **RBAC Cloud Firestore**.
- **Anti-HOAX Pembuktian Terbalik (*Cross-Check* Wilayah)**, **Simulasi & Kuis Kesiapsiagaan 15 Kecamatan (100% Offline)**, **Opsi Slide ON/OFF Kolom TTE Kiri**, **Perapian Ruang Kerja & Kartu Insiden**, serta **Sinkronisasi BRIN GEOMIMO & Relawan *Device Binding***.

---

## [1.4.6] — "Scan Cepat e-KTP/NIK Terkunci Anti-Kecurangan & Validasi Wilayah Mukomuko (170601–170615), Skema Khusus SKPDB (Perka BNPB No. 3 Tahun 2016), Validasi Anti-HOAX & Pembuktian Terbalik, Simulasi 15 Kecamatan & Perapian Ruang Kerja" (10 Desember 2026 • Build 26)

### 🪪 Distribusi Logistik Cerdas: Scan Cepat e-KTP/NIK Terkunci Anti-Kecurangan & Wilayah Mukomuko (`170601–170615`)
- **Penguncian Anti-Kecurangan Kolom NIK & Nama (Wajib Scan Cepat e-KTP — Non-Manual)**: Kolom **NIK Penerima Bantuan** dan **Nama Lengkap Kepala Keluarga** dikunci secara mutlak (`read-only` di UI & divalidasi di repository) agar tidak dapat diisi atau diubah secara manual, sehingga penyaluran logistik hanya sah jika **NIK 16 Digit & Nama pemilik e-KTP** terbaca utuh dari pemindaian e-KTP serta tercetak dengan stempel **Terkunci Scan e-KTP** di **Log Audit Distribusi** dan ekspor **Berita Acara Stock Opname (CSV & PDF)**.
- **Scan Cepat e-KTP / NIK Presisi (CameraX + ML Kit Play Services OCR On-Device)**: Pemindaian cepat e-KTP via kamera langsung (bingkai rasio e-KTP, senter/flash, ketuk-fokus, resolusi analisis tinggi dengan konsensus 3 frame identik, ekstraksi presisi Nama kolom kanan sejajar label `Nama` dengan penolakan label `Tempat/Tgl Lahir`, layar penuh adaptif aman gestur & navigasi 3-tombol) maupun opsi baca **Dari Foto** (Android Photo Picker tanpa izin penyimpanan). Mengisi otomatis **NIK 16 Digit**, **Nama Lengkap**, deteksi perkiraan kategori **Lansia**, serta peringatan instan **Anti-Data Ganda** tanpa pernah menyimpan atau mengunggah foto KTP warga (**UU PDP No. 27/2022**), dengan optimasi ukuran APK ringan melalui Play Services OCR.
- **Validasi Kode Wilayah Kemendagri (`170601–170615`) & Pengaman KTP Luar Daerah**: Verifikasi otomatis 15 Kecamatan resmi Kabupaten Mukomuko beserta validitas struktur tanggal lahir & jenis kelamin pada NIK, dilengkapi jalur siap-sambung API PKS Disdukcapil. KTP non-`1706` ditolak secara bawaan kecuali petugas mengaktifkan **Bantuan Bersyarat (UU 24/2007)** dengan wajib memilih verifikator wilayah (Kades/Lurah, RT/RW, atau Pengungsi Terdampak) dan mengisi catatan domisili (min. 10 karakter) yang terekam pada **Log Audit Distribusi** serta **Berita Acara Stock Opname (CSV & PDF)**.

### 🚨 Skema Khusus Komando Darurat (SKPDB — Perka BNPB No. 3 Tahun 2016)
- **Pengembangan Skema Khusus SKPDB (Perka BNPB No. 3 Tahun 2016) & Penegakan Aturan Mutlak Lintas Modul**:
  - **Penugasan Khusus Darurat `IC` & `SKPDB` di Direktori Personil Pusdalops & TRC**: Penambahan penugasan `IC` (*Incident Commander*) dan `SKPDB` (Tim SKPDB) lengkap dengan tab filter, lencana khusus, serta sinkronisasi langsung ke modul Komando.
  - **Panel `2B. Posko Utama & Staf Komando SKPDB`**: Pengelolaan **Pos Komando Utama (Posko Utama)**, **Pos Komando Lapangan (Poslap)**, **Wakil Komandan**, dan **3 Staf Komando** (*Safety Officer*/Keselamatan, *PIO*/Humas, serta *Liaison Officer*/Penghubung Lintas Sektor), dengan pemrioritasan otomatis personil berstatus `IC`/`SKPDB` paling atas pada seluruh dropdown komando.
  - **Penerbitan SK Aktivasi SKPDB (`300.2.6`)**: Ekspor PDF A4 dan Cetak langsung **Surat Keputusan Aktivasi SKPDB** berstandar Permendagri No. 1/2023 & 83/2022.
  - **Aturan Mutlak Lintas Modul & Cloud Firestore**: Penegakan validasi wajib kelengkapan (`IC`, Nomor SK, Posko Utama, Wadan/Staf Komando, dan 4 Seksi Komando) sebelum penetapan status **Tanggap Darurat**, ekspor SK PDF, maupun penerbitan **SPT TRC/DALA** saat Tanggap Darurat, disertai penguncian **RBAC Cloud Firestore** atas perubahan status darurat, data IC/SKPDB, dan siaran **MANDAT IC**.

### ✨ Penambahan Fitur & Keamanan Operasional
- **Fitur Tandai Sebagai HOAX Terintegrasi Metode Pembuktian Terbalik (*Cross-Check* Wilayah)**: Petugas Pusdalops kini dapat menandai laporan palsu melalui dialog konfirmasi wajib dengan tombol kirim ringkasan *Cross-Check* ke **Kades, Lurah, atau Camat** tanpa membuka identitas pelapor, pemilihan unsur perangkat wilayah & saluran konfirmasi, alasan wajib, jejak audit NIP petugas otomatis, serta sakelar pemblokiran perangkat/nomor pelapor berbasis hash SHA-256.
- **Modul Simulasi & Kuis Kesiapsiagaan Interaktif Masyarakat (100% Offline)**: Menghadirkan skenario darurat berjenjang (Gempa & Tsunami 20-20-20, Banjir DAS Manjunto/Selagan/Air Dikit, Pembuktian Terbalik & Posko Destana, serta Karhutla Lahan Gambut) dan kuis adaptif ber-pembahasan SOP BPBD untuk 3 jalur peran di **15 Kecamatan Kabupaten Mukomuko**.
- **Opsi Slide ON/OFF Kolom TTE Sebelah Kiri pada Form Kop Resmi Rilis & Laporan Berjenjang BPBD**: Fleksibilitas tata naskah dinas untuk menampilkan atau mengosongkan kolom pejabat pelapor (kiri) secara sinkron pada tampilan form, pratinjau, cetak PDF A4, dan arsip E-Office.

### ⚡ Peningkatan Tata Letak & Pembaruan Sistem
- **Perapian Tata Letak Tombol Ruang Kerja & Kartu Insiden Petugas**: Penataan ulang tombol aksi kartu insiden menjadi baris simetris penuh (`Bukti TRC`, `Validasi/Selesai`, `SPT/Rute`, `HOAX/Hapus`) serta perampingan kartu metrik dan tombol menu Ruang Kerja.
- **Sinkronisasi Inovasi BRIN GEOMIMO & Relawan *Device Binding***: Arsitektur siap-API simulasi prediksi AI GEOMIMO BRIN di Monitoring Karhutla dan penguncian SPT pribadi relawan berbasis ID perangkat.
- **Pembaruan Langsung (*In-Place Upgrade* Build 26)**: Peningkatan ke `v1.4.6` (`versionCode = 26`) agar perangkat `v1.4.5` maupun versi sebelumnya dapat langsung memperbarui aplikasi tanpa menghapus arsip laporan maupun sesi login lokal.

---

## [1.4.5] — "In-App SOP Kontekstual, Telemetri Resmi & Kalibrasi Laporan Harian, Peta Taktis Hemat Baterai & Proteksi SPT Relawan" (8 Desember 2026 • Build 25)

### ✨ Penambahan Fitur & Panduan Operasional
- **Fitur In-App SOP & Panduan Kontekstual**: Menghadirkan panduan operasional kontekstual berbasis Bottom Sheet bernomor yang dapat di-scroll dengan tombol **Mengerti** serta penyimpanan teks SOP terpisah di seluruh 9 modul utama (**Laporan Warga, Logistik, Sirene, ICS, DALA & TRC, Laporan Harian, Kesekretariatan, Relawan, dan Karhutla**).
- **Penempatan ikon info In-App SOP & Panduan Kontekstual telah disesuaikan secara ketat**: Ikon info (20–22dp) diletakkan di ujung paling kanan AppBar untuk modul ber-AppBar dan menggunakan overlay pojok kanan atas untuk kartu tanpa AppBar sehingga tata letak, font, padding, dan elemen yang sudah ada tetap utuh tanpa terpotong atau bergeser.
- **Sinkronisasi Otomatis untuk Relawan Pendaftar: SPT pribadi relawan berbasis pencocokan ID Perangkat (*Device Binding*)**: Memastikan hanya perangkat relawan pendaftar yang cocok dengan ID Perangkat saat registrasi atau Admin Pusdalops yang dapat mengakses dokumen SPT pribadi serta Check-in/Check-out Posko, sambil menyamarkan NIK & No. HP di ruang publik.
- **Integrasi Inovasi BRIN `"Aktifkan Prediksi AI (Simulasi GEOMIMO BRIN)"`**: Tersedia tombol toggle yang nonaktif secara bawaan di atas peta Monitoring Karhutla. Saat diaktifkan, peta menampilkan banner **`"AI PREDICTION ACTIVE: Data Simulasi BRIN"`**, vektor panah arah sebaran angin/asap serta kartu risiko berbasis *Abstraction Layer* (`GeomimoService` & `GeomimoViewModel`), dan memperbarui legenda sumber di bawah peta menjadi **`"Sumber: FIRMS, BMKG, & Prediksi AI GEOMIMO (Simulasi)"`**.
- **Optimasi Peta Geospasial Taktis (WRS-NTWC & Karhutla) Hemat Baterai**: Penerapan tile caching lokal, otomatisasi CartoDB Light/Dark sesuai tema perangkat, GPS *on-demand* (mati secara default), serta pembersihan memori otomatis saat halaman peta ditutup.
- **Filter High Confidence (>80%) & Aksi Cepat "Tindak Lanjuti" Hotspot BMKG / Sipongi**: Penyaringan titik panas kategori Tinggi (>80%) dan autofill langsung ke Form Laporan Harian / Laporan Warga Karhutla.
- **Form Laporan Harian Bersih (Default Kondusif), Telemetri Resmi & Pembaruan In-Place (Build 25)**: Form mulai bersih pada mode **Kondusif**, terintegrasi CAP BMKG, Anomali Hidrometeorologi, TMA Nyata, Gempa WRS, dan peningkatan ke `v1.4.5` (`versionCode = 25`).

---

## [1.4.2] — "Privasi Data ASN, Arah Tepat Notifikasi Triase & Notifikasi Primer Komando Puncak IC" (4 Desember 2026 • Build 22)

### 🔒 Privasi & Perlindungan Data Publik
- **Masking 8 Digit Terakhir NIP ASN di Ruang Publik**: Penyamaran otomatis 8 digit terakhir NIP ASN (`1974012820********`) pada layar **Verifikasi TTE Internal BPBD** (dokumen valid maupun dibatalkan) serta kartu pelacakan laporan di Ruang Publik demi perlindungan data pribadi ASN.
- **Privasi Kontak Pengembang Berbasis Logo (*Logo-Only*)**: Kartu Informasi Pengembang kini menyembunyikan teks alamat email dan nickname Telegram di balik tombol logo interaktif Email & Telegram yang tetap mengarah ke alamat tujuan resmi saat diketuk.

### 🔔 Peningkatan Notifikasi Operasional & Komando Puncak IC
- **Kejelasan Tujuan Aksi Notifikasi Triase & Tautan Langsung Dokumen TTE**: Mengganti tombol generik `"Respon & Tindak Lanjut"` menjadi tombol aksi dengan tujuan eksplisit (`"Buka Komando TRC"`, `"Cek Posko & Logistik"`, `"Buka Ruang Kerja"`, dan `"Peta & SOP Evakuasi"`) terpisah untuk Mode Warga vs Petugas, serta mengarahkan notifikasi permohonan TTE langsung ke dokumen target yang harus ditandatangani.
- **Notifikasi Primer Komando Puncak IC (*Priority Peak Alert*)**: Menjadikan siaran instruksi Incident Commander (**"SIARKAN INSTRUKSI IC KE TIMELINE KOMANDO"**) sebagai notifikasi puncak prioritas tertinggi lintas perangkat secara *real-time* dengan kanal alarm darurat khusus, getaran/sirine siaga, banner merah mencolok di Ruang Kerja, dan *deep-link* langsung ke modul Insiden Komando (IC).
- **Pembaruan Versi *In-Place* (Build 22)**: Peningkatan ke `v1.4.2` (`versionCode = 22`) agar pembaruan dari `v1.4.0` maupun `v1.4.1` berjalan mulus tanpa konflik maupun penghapusan data lokal.

---

## [1.4.1] — "Kearsipan Digital & SPBE, Bilah Minimalis E-Office/TTE & Kredensial Firebase" (3 Desember 2026 • Build 21)

### ✨ Penambahan Fitur & Peningkatan UI
- **Literasi & Dasar Hukum Kearsipan Digital, SPBE, Tata Naskah Dinas & TTE**: Penambahan tab filter baru **"Kearsipan Digital & SPBE (6)"** pada menu **Dasar Hukum**, pemetaan lengkap `MODUL E-OFFICE` dan `MODUL TTE` beserta kajian ketahanan arsip vital & keabsahan elektronik (`UU No. 43/2009`, `PP No. 28/2012`, `UU ITE & PP No. 71/2019`, `Perpres No. 95/2018 SPBE`, `Kepmenpan RB No. 679/2020 SRIKANDI`, `Peraturan ANRI No. 4 & 5/2021`, `Permendagri No. 1/2023`, `Peraturan BNPB No. 3/2022`), serta sinkronisasi **Bagian IV** pada ekspor PDF Literasi Dasar Hukum.
- **Bilah Keselarasan Minimalis Satu Baris (`Aturan ↗`) pada E-Office & Kotak Masuk TTE**: Menyeragamkan penunjuk dasar hukum satu baris di bagian atas layar **Kesekretariatan (E-Office)** dan **Kotak Masuk TTE** (seragam seperti Manajemen Posko & Logistik) lengkap dengan dialog rincian aturan Kearsipan Digital & SPBE.
- **Pembaruan Kredensial Firebase & Kelancaran Google Sign-In Petugas ASN**: Sinkronisasi `google-services.json` serta verifikasi sertifikat SHA-1/SHA-256 untuk kelancaran login akun Google ASN BPBD pada arsip rahasia E-Office, Kotak Masuk TTE, dan Sunting Panduan Live Cloud.

---

## [1.4.0] — "Landing Page 3-Zona, TTE Internal BPBD Berjenjang, Verifikasi Publik & Google Sign-In Petugas" (2 Desember 2026 • Build 20)

### ✨ Penambahan Fitur & Fungsi Baru
- **Pembaruan Landing Page 3-Zona Ramah End User**: Tata letak lebih lega dengan identitas BPBD & badge status siaga di atas, ruang pandang foto pesisir & armada TRC di tengah, serta dock tombol ergonomis di bawah.
- **Penerapan TTE Internal BPBD pada Semua Dokumen Pengesahan Secara Berjenjang**: Pengajuan Tanda Tangan Elektronik (TTE) QR Code terintegrasi dengan konfigurasi otomatis multi-penandatangan berjenjang (`Operator Pusdalops`, `Koord. Administrasi`, `Manajer Pusdalops-PB`, hingga `Pengawas/Kalaksa`) dan halaman verifikasi QR Code publik tanpa login.
- **Perbaikan Login Akun Google Petugas & Penguatan Keamanan Firestore Rules**: Registrasi SHA-1 pada Firebase, dukungan silent auto sign-in petugas, penguatan ProGuard rilis, serta verifikasi Firestore Security Rules.

---

## [1.3.0] — "Trilogi Kebijakan Kebencanaan Daerah" (27 November 2026 • Build 14)

### ✨ Penambahan Fitur & Fungsi Baru
- **Trilogi Kebijakan Kebencanaan Daerah (Tab Khusus `KRB, RPB & RTRW`)**: Menyatukan secara penuh tiga dokumen induk daerah—**KRB 2026–2030** (12 matriks bahaya, 205.602 jiwa terpapar, potensi rugi Rp 6,74 T), **RPB 2025–2029** (3 isu strategis, 5 target dampak 2029 termasuk pembaruan IRBI 228,28→136,87 & IKD 0,29→0,57, 31 strategi, matriks nomenklatur Kepmendagri 900.1-861/2026, 11 lokasi resmi shelter pengungsi `1.06.06.2.01.0007`, kinerja SPM & analisis fiskal BPKAD 0,59% APBD, rekap 184 bencana historis 2014–2024, serta kelembagaan Hexahelix/GEDSI & Monev), dan **Perda RTRW No. 12 Tahun 2025** (Pasal 42, 83, 92–94, KKPR Pasal 95–108, Lampiran XII BPBD)—pada tab khusus tepat setelah Tab Laporan Warga.
- **Banner Kebijakan Buka-Tutup (*Collapsible*) Lintas Seluruh Tab Operasional**: Menambahkan dan menyelaraskan kartu ringkasan KRB, RPB & RTRW model buka-tutup (seperti Catatan Rilis Aplikasi) pada seluruh 12 tab operasional serta rincian shelter resmi RPB pada setiap kartu di Tab 15 Kecamatan.
- **Notifikasi Latar Belakang 24 Jam Tanpa Login (Porsi Warga vs Petugas)**: Memastikan notifikasi laporan warga baru, potensi ancaman, dan kejadian bencana langsung muncul di perangkat pengguna tanpa harus login, dengan porsi kegunaan berbeda antara Mode Warga (evakuasi & keselamatan diri) dan Mode Petugas/TRC (koordinat GPS & komando respon).

### ⚡ Peningkatan & Optimalisasi
- **Efek Gemini Spin & Tata Letak Beranda**: Memasang efek warna *Gemini Spin* pada kartu **Aksi Cepat Tanggap** dan menata ulang posisi kartu Info Cuaca agar langsung berada di bawahnya.
- **Pembaruan Versi In-Place (v1.3.0 / versionCode 14)**: Memastikan seluruh perangkat pengguna v1.0.0–v1.2.0 dapat memperbarui aplikasi secara langsung tanpa menghapus data maupun PIN Cloud pribadi.

### 🐛 Perbaikan Bug & Tata Letak
- **Perapian Badge Utuh & Penghapusan Bingkai Bayangan Ganda Lintas Modul**: Memastikan seluruh *badge* tampil utuh tanpa terpotong (`FlowRow`), menghapus efek bingkai/bayangan abu-abu di sekeliling kartu berbingkai oranye, serta merapikan seluruh kartu **SOP Evakuasi Mandiri (Offline)** dan tombol *"Bacakan Semua"* (TTS Bahasa Indonesia).

---

## [1.2.0] - 26 November 2026 (Build 13)

### ✨ Penambahan Fitur & Fungsi Baru
- **Notifikasi Triase Pewarnaan Siaga Bencana (Hijau / Kuning / Oranye / Merah)**: Menambahkan evaluasi tingkat siaga otomatis berbasis triase pewarnaan serta fitur uji preview notifikasi dan pemisahan kanal khusus Warga vs Petugas.
- **Beranda Aksi Darurat Cepat Warga**: Menambahkan tombol aksi cepat darurat (Call Center 117/112, Lapor Bencana Cepat, Peringatan Dini/Gempa, Panduan Evakuasi Offline) di atas lipatan layar beranda warga.

### ⚡ Peningkatan & Optimalisasi
- **Kepatuhan Izin Minimalis & Desain Adaptif**: Mengganti izin `SET_WALLPAPER` dengan simpan/bagikan poster edukasi, melepas kunci orientasi potret pada `MapActivity`, dan memisahkan *Data Baseline Historis* secara transparan dari data langsung.
- **Pembaruan Versi In-Place (v1.2.0 / versionCode 13)**: Memastikan perangkat petugas dan warga dapat memperbarui aplikasi secara langsung tanpa menghapus data maupun PIN Cloud pribadi.

### 🐛 Perbaikan Bug & Keamanan
- **Perlindungan Anti-Reset PIN Sepihak & Anti-Downgrade Cloud Firestore**: Menutup seluruh jalur reset PIN sepihak, mengganti pembaruan profil dan pasca-login menjadi metadata parsial, dan menegakkan aturan anti-downgrade di Cloud Firestore.
- **Penguncian Ketat Modul Internal & Isolasi Mode Warga**: Mengunci seluruh modul internal petugas di balik sesi petugas terverifikasi dan mencegah kebocoran sinkronisasi maupun PIN pada log diagnostik.

---

## [1.1.0] - 24 November 2026

### ✨ Penambahan Fitur & Fungsi Baru
- **Modul Disklaimer Resmi & Kebijakan Privasi (UU PDP No. 27 Tahun 2022)**:
  - Menambahkan pop-up **Disklaimer Singkat** pada saat aplikasi pertama kali dijalankan dengan kotak centang persetujuan eksplisit (*informed consent*) sebelum tombol `[ Lanjutkan ]` aktif.
  - Menambahkan pembaca dokumen 2 tab (**Disklaimer Lengkap** & **Kebijakan Privasi UU PDP**) yang dapat diakses kapan saja melalui menu **Info Aplikasi → Disklaimer & Kebijakan Privasi** maupun dari tautan pada halaman **Lapor Bencana**.
- **Prosedur Verifikasi Lapangan (*Cross-Check* / Pembuktian Terbalik)**:
  - Mencantumkan penjelasan resmi pada Disklaimer bahwa Petugas Piket Resmi Pusdalops-PB BPBD melakukan *cross-check* kebenaran laporan warga kepada **Kepala Desa, Lurah, dan/atau Camat** selaku pemangku kepentingan wilayah administratif di Kabupaten Mukomuko via telepon dan saluran komunikasi resmi, dengan mempertimbangkan luasan wilayah Kabupaten Mukomuko, jarak tempuh, ketersediaan SDM, serta efisiensi anggaran.
- **Integrasi Nomor Tunggal Panggilan Darurat 112 (Dinas Kominfo Kabupaten Mukomuko)**:
  - Menambahkan **Nomor Tunggal Panggilan Darurat 112** (bebas pulsa 24 jam, dikelola Dinas Kominfo Kabupaten Mukomuko) ke dalam daftar **Kontak Darurat Publik 24 Jam**, pop-up Disklaimer, dan menu Pusat Panggilan Darurat berdampingan dengan **Call Center 117 (BPBD / Pusdalops)**.

### ⚡ Peningkatan & Optimalisasi
- **Penghapusan Nomor Telepon Lokal Lama `(0737) 71112`**: Menghapus nomor telepon lokal lama di seluruh fitur dan dokumen aplikasi karena layanan panggilan darurat telah terintegrasi ke dalam **Call Center 117** dan **Nomor Tunggal Panggilan Darurat 112**.
- **Presisi Tata Letak Dialog Disklaimer & Pelindungan Privasi Pelapor**:
  - Merapikan tombol tautan dokumen dan tombol panggilan darurat (`117` & `112`) dalam grid 2 kolom yang simetris dan presisi.
  - Menyembunyikan tombol **Foto Bukti** pada tab publik **Lacak ID** bagi pengunjung umum/warga demi melindungi privasi foto laporan warga sesuai UU PDP, namun tetap menampilkannya secara penuh bagi Petugas BPBD yang telah login resmi.

### 🐛 Perbaikan Bug & Keamanan
- **Perbaikan Sinkronisasi CRUD Kelola Personil & Aturan Cloud Firestore**: Memperbarui aturan keamanan Cloud Firestore (`firestore.rules`) dan alur pemeliharaan data personil sehingga proses tambah, ubah, dan hapus personil oleh Administrator tersimpan permanen di server dan tidak muncul kembali dari data bawaan (*seed*).

---

## [1.0.10] - 23 November 2026

### ✨ Penambahan Fitur & Fungsi Baru
- **Perlindungan Sesi Reset PIN Cerdas**: Menambahkan mekanisme peredam pencabutan sesi palsu (*PIN Reset suppression*) saat petugas melakukan Reset PIN ke 6 digit terakhir NIP sehingga perangkat asli tetap diizinkan login kembali tanpa kendala.
- **Otomatisasi Catatan Rilis GitHub (Bahasa Indonesia)**: Menambahkan `CHANGELOG.md`, konfigurasi kategori rilis GitHub berbahasa Indonesia, serta alur kerja GitHub Actions otomatis yang menerbitkan catatan rilis berbahasa Indonesia setiap kali tag versi dirilis.

### ⚡ Peningkatan & Optimalisasi
- **Optimalisasi Performa & Hemat Baterai Mode Administrator (Ruang Kerja)**:
  - Memutus siklus penulisan berulang antara database lokal dan Cloud Firestore pada daftar personil sehingga layar Ruang Kerja bebas *lag*/*freeze* di perangkat fisik.
  - Mengganti pelacakan aktivitas sentuhan/gulir agar tidak memicu penggambaran ulang (*recomposition*) seluruh layar setiap sentuhan.
  - Memindahkan pemrosesan data sesi keamanan, aktivitas login, dan rekonsiliasi detak jantung perangkat (*Device Heartbeat*) ke *background thread*.
  - Melonggarkan jadwal sinkronisasi cadangan menjadi setiap 60 detik (karena pembaruan laporan sudah mengalir secara *real-time*), serta membatasi waktu tunggu ping/heartbeat maksimal 5 detik untuk menghemat baterai.
  - Membatasi pemuatan awal kartu sesi keamanan dan menggunakan cache perhitungan statistik laporan agar transisi tab Administrator berjalan mulus.
- **Batas Waktu Terukur pada Proses Login & Reset PIN**: Menambahkan *timeout* terukur serta jaminan penutupan indikator *loading* pada proses login PIN Cloud, login Biometrik, Reset PIN, dan verifikasi sesi Ruang Kerja agar logo *spin* tidak pernah menggantung.
- **Kompatibilitas Pembaruan Langsung (*In-Place Update*)**: Menaikkan versi ke `v1.0.10` (`versionCode 11`) agar seluruh perangkat pengguna versi `v1.0.0` hingga `v1.0.9` otomatis menerima notifikasi pembaruan dan dapat langsung memperbarui tanpa *uninstall* serta tanpa mengubah PIN Cloud.

### 🐛 Perbaikan Bug & Keamanan
- **Perbaikan Notifikasi "Sesi Dicabut" Palsu saat Reset PIN**: Menghapus penulisan status `REVOKED` / `is_active = false` ketika petugas menjalankan Reset PIN, lalu mengarahkan petugas secara bersih ke halaman awal untuk langsung login kembali dengan 6 digit terakhir NIP.
- **Perbaikan Skema Login, Logout, & Biometrik**:
  - Memulihkan alur login petugas pasca-logout resmi menggunakan PIN pribadi yang tersimpan di Cloud Firestore.
  - Mengembalikan dukungan **Biometrik Native Android (`BiometricPrompt`)** pada halaman awal (*Landing Page*) dan dialog login petugas.
  - Menutup celah keamanan **Mode Warga** agar pemilihan masuk sebagai warga selalu mengisolasi dan menghapus sesi petugas yang tersisa sehingga tidak pernah langsung membuka Ruang Kerja tanpa input PIN.

---

## [1.0.9] - 23 November 2026

### ✨ Penambahan Fitur & Fungsi Baru
- **Integrasi Info Lanskap & Wallpaper HD ke Info Aplikasi**: Memindahkan akses dialog *"Info Lanskap & Wallpaper HD Kabupaten Mukomuko"* ke dalam menu **Info Aplikasi** agar tampilan utama lebih ringkas namun tetap mudah diakses kapan saja.

### ⚡ Peningkatan & Optimalisasi
- **Presisi Tata Letak Tombol Alarm Sirene**: Menyelaraskan ukuran huruf dan ruang dalam tombol **"SEGERA CEK & MATIKAN ALARM"** dan **"MATIKAN SIRENE"** agar proporsional, rapi, dan tidak terpotong di berbagai ukuran layar.

### 🐛 Perbaikan Bug & Keamanan
- **Perbaikan Audio Sirene (`ToneGenerator`)**: Menangani potensi *timeout* saat menghentikan nada alarm agar pemutaran dan pematian sirene darurat berlangsung stabil tanpa error sistem.

---

## [1.0.8] - 21 November 2026

### ✨ Penambahan Fitur & Fungsi Baru
- **Autentikasi PIN Cloud Ketat (`Source.SERVER`)**: Seluruh verifikasi PIN petugas kini diverifikasi langsung ke server Cloud Firestore tanpa menyimpan PIN mentah ataupun hash PIN secara lokal di perangkat.
- **Pendaftaran Personil Manual & Sinkronisasi Lintas Perangkat**: Administrator dapat menambahkan petugas baru (Nama & NIP) melalui menu **Kelola Personil** dan petugas dapat langsung login menggunakan Nama atau NIP dari perangkat lain.
- **Kontrol Akses Berbasis Peran (RBAC Dinamis)**: Penerapan pemisahan hak akses dinamis berdasarkan peran di Cloud Firestore (**Manajer / Tier 1 Full Access**, **Pengawas / Koord. Administrasi**, dan **Operator Pusdalops**).

### ⚡ Peningkatan & Optimalisasi
- **Ubah PIN Pribadi Permanen di Cloud**: PIN pribadi yang sudah diubah oleh petugas dipertahankan secara permanen di server meskipun aplikasi diperbarui atau dipasang ulang (*reinstall*).

### 🐛 Perbaikan Bug & Keamanan
- **Penghapusan Permanen PIN Default Umum**: Memblokir secara penuh penggunaan PIN default umum (`117`, `BPBD117`, `TRC2026`, `0000`, `1234`) pada seluruh jalur autentikasi.

---

## [1.0.7] - 20 November 2026

### ✨ Penambahan Fitur & Fungsi Baru
- **Panel Inspeksi Keamanan Perangkat & Sesi (Play Integrity Classic)**: Administrator dapat memantau daftar perangkat aktif petugas, riwayat kronologis aktivitas login, status verifikasi admin, serta melakukan pencabutan akses perangkat secara *real-time*.
- **Detak Jantung Perangkat (*Device Heartbeat*) & Pemantauan Latensi**: Pemantauan konektivitas jaringan dan perangkat petugas yang aktif secara langsung di Ruang Kerja.
- **Banner & Alarm Sirene Darurat Real-Time**: Peringatan darurat otomatis berwarna merah disertai sirene saat laporan bencana baru masuk dari warga.

### ⚡ Peningkatan & Optimalisasi
- **Otorisasi Sandi Master Admin Sisi Server**: Menu sensitif (Kelola Personil, Database Explorer, Cabut Akses) dilindungi verifikasi sandi admin sisi server disertai Token Akses Sementara (TTL 5–15 menit) dan pencatatan Audit Log otomatis.

---

## [1.0.6] - 19 November 2026

### ✨ Penambahan Fitur & Fungsi Baru
- **Kop Laporan PDF Resmi Dua Logo**: Pemasangan logo resmi BPBD Kabupaten Mukomuko (kiri) dan lambang perisai *"Kapuang Sakti Ratau Batuah"* Kabupaten Mukomuko (kanan) pada ekspor PDF rekap cuaca dan laporan kejadian bencana.
- **Catatan Operasional Adaptif & Ringkasan AI**: Tampilan *split dual-pane* pada tablet/layar lipat dan *single-pane* pada ponsel, lengkap dengan fitur ringkasan catatan dan draf SOP rekomendasi.
- **Pemisahan Otoritas Aksi Laporan**: Aksi **Validasi Laporan** dikhususkan bagi Operator Pusdalops, sedangkan aksi **Selesai (Finalisasi)** dikhususkan bagi Manajer Pusdalops / Koord. Administrasi.

### ⚡ Peningkatan & Optimalisasi
- **Penyeragaman Tata Letak 8dp & Badge 24dp**: Menyeragamkan jarak antar kartu Ruang Kerja sebesar 8dp dan ketinggian badge status agar konsisten di ponsel, foldable, dan tablet.
- **Peta Interaktif Responsif**: Pembatasan kontainer adaptif pada peta sebaran laporan warga agar presisi di semua ukuran layar.
- **Desain Badge Bulat Kontak Darurat**: Pembaruan tombol panggil darurat menjadi badge melingkar modern yang serasi dengan direktori kontak penting.

---

## [1.0.5] - 18 November 2026

### ✨ Penambahan Fitur & Fungsi Baru
- **Penguncian Otomatis Identitas Petugas pada Formulir**: Kolom Nama Operator dan ID Stasiun otomatis terkunci (*Read-Only*) sesuai akun petugas yang sedang aktif login.

### ⚡ Peningkatan & Optimalisasi
- **Otomatisasi Waktu Komunikasi Log BPBD**: Waktu komunikasi pada formulir log Pusdalops otomatis terisi sesuai waktu perangkat saat pencatatan.

### 🐛 Perbaikan Bug & Keamanan
- **Aktivasi Tombol GPS Formulir Pelaporan**: Pengambilan koordinat Lintang & Bujur lokasi kejadian bencana kini berfungsi otomatis dan akurat.

---

## [1.0.4] - 17 November 2026

### ⚡ Peningkatan & Optimalisasi
- **Pembaruan Direktori Kontak Darurat**: Penyesuaian kontak bantuan kepolisian dari *"Jajaran Polsek"* menjadi **"Polres Mukomuko"** pada menu Pusat Bantuan.
- **Optimalisasi Sinkronisasi Laporan Lapangan**: Mengurangi jeda (*delay*) pengiriman laporan dari petugas lapangan menuju konsol Pusdalops.

---

## [1.0.3] - 17 November 2026

### ⚡ Peningkatan & Optimalisasi
- **Penyempurnaan UI/UX Formulir Pelaporan**: Perbaikan tata letak formulir laporan warga agar lebih nyaman digunakan pada layar ponsel.
- **Pembaruan Data Peta Geospasial**: Penambahan dan pemutakhiran data titik rawan bencana wilayah Kabupaten Mukomuko.

---

## [1.0.2] - 16 November 2026

### ⚡ Peningkatan & Optimalisasi
- **Peningkatan Stabilitas Aplikasi**: Mengoptimalkan manajemen memori dan *lifecycle* sehingga aplikasi lebih stabil dan tidak mudah tertutup paksa (*force close*).

### 🐛 Perbaikan Bug & Keamanan
- **Perbaikan Unggah Foto Laporan Warga**: Memperbaiki kendala saat melampirkan dan mengunggah foto kejadian bencana dari perangkat warga.

---

## [1.0.1] - 16 November 2026

### ⚡ Peningkatan & Optimalisasi
- **Penyesuaian Teks Modul Cuaca BMKG**: Perbaikan redaksi dan format tampilan informasi prakiraan cuaca serta peringatan dini BMKG.

### 🐛 Perbaikan Bug & Keamanan
- **Perbaikan Login Biometrik Awal**: Menyempurnakan kestabilan verifikasi sidik jari/wajah saat masuk ke aplikasi.

---

## [1.0.0] - 15 November 2026

### ✨ Penambahan Fitur & Fungsi Baru
- **Rilis Perdana SIPAGAR KITA v1.0.0**: Aplikasi resmi pemantauan cuaca, maritim, dan kesiapsiagaan bencana Kabupaten Mukomuko oleh Pusdalops-PB BPBD Kabupaten Mukomuko.
- **Prakiraan Cuaca & Peringatan Dini BMKG**: Pemantauan cuaca 15 kecamatan, kualitas udara (ISPU), indeks UV, gelombang laut, dan informasi gempa bumi InaTEWS *real-time*.
- **Peta Interaktif GIS & SOP Evakuasi**: Peta titik rawan bencana, panduan jalur evakuasi mandiri, serta akses cepat Call Center 117 BPBD.
- **Pelaporan Bencana Warga Real-Time**: Pengiriman laporan kejadian bencana warga dilengkapi verifikasi GPS dan foto langsung ke Ruang Kerja Pusdalops BPBD.
- **Keamanan Berlapis & Login Biometrik**: Perlindungan sesi petugas dengan autentikasi biometrik, enkripsi lokal AES-256-GCM, serta isolasi data cloud terproteksi.
