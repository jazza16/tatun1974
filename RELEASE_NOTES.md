# Catatan Rilis Resmi SIPAGAR KITA v2.3.0 — "[FORCE_UPDATE] Clean Slate Pra-Launching 1 Januari 2027 BPBD Kabupaten Mukomuko"

**Pusdalops-PB Badan Penanggulangan Bencana Daerah (BPBD) Kabupaten Mukomuko**  
*Versi Rilis: **v2.3.0** (versionCode 37) | Tanggal Rilis: **31 Desember 2026***

---

## Ringkasan Pembaruan Utama (v2.3.0 • Build 37)
**[FORCE_UPDATE] Rilis wajib pra-launching 1 Januari 2027** (selaras UU 27/2022 PDP, UU 12/2022 TPKS, dan Perka BNPB 3/2016):
1. **Pembaruan Wajib In-Place v2.3.0 (`versionCode = 37`)**: Seluruh perangkat `v2.2.x` dan di bawahnya wajib memperbarui ke `v2.3.0` (`MIN_SUPPORTED_VERSION_CODE = 37`, `FORCE_UPDATE_REQUIRED = true`, dialog OTA non-dismissible).
2. **One-Time Local Purge Otomatis (`CLEAN_SLATE_EPOCH = 20270101`)**: Menghapus Room lokal, cache offline Firestore, antrean `WorkManager` lama (`PENDING_RELAY`), preferensi/cache operasional, serta memaksa logout petugas dan pairing ulang QR TTE pribadi sambil mempertahankan konfigurasi master QR TTE non-rahasia.
3. **Sentralisasi Metadata Versi (`appVersionCode >= 37` & `appVersionName`)**: Seluruh **49 file / 110 titik tulis Firestore operasional** (non-whitelist) melalui `CleanSlateVersionStamp` serta seluruh **5 uploader Firebase Storage** kini menyematkan `appVersionCode = 37`.
4. **Perlindungan 6 Koleksi Whitelist & Cutover 6 Tahap**: Koleksi `officers`, `officer_credentials`, `app_settings` (termasuk reset `emergency_mode` ke `kondusif`), `ews_sensors`, `bpbd_volunteers`, dan `preparedness_education_messages` tetap utuh. `rules/firestore.version_guard.rules` belum di-deploy sebelum APK `v2.3.0` lolos uji di HP fisik.

---

## Ringkasan Rilis Sebelumnya (v2.2.1 • Build 36)
**SIPAGAR KITA v2.2.1 (Build 36 • Room v48)** berfokus pada pemantapan **diagnostik push FCM via Supabase Edge Function**, **perluasan form distribusi logistik darurat multi-komoditas**, serta **akses foto dokumentasi lapangan oleh operator piket Pusdalops**:
1. **Integrasi Diagnostik & Uji Push FCM via Supabase Edge Function (`fcm-push`)**: Menambahkan `SupabaseFcmPushClient` (`HttpURLConnection` + `org.json` tanpa dependensi Gradle tambahan) sebagai pengganti endpoint Cloud Function 404 pada paket Firebase Spark. Mendukung pemetaan 8 channel notifikasi (`sos_critical`, `citizen_report`, `sla_overdue`, `early_warning`, `delegation`, `shift_reminder`, `checklist_failed`, `gbv_silent`), proteksi privasi **GBV (Senyap)**, pembacaan aman `BuildConfig.SUPABASE_URL` & `BuildConfig.EDGE_FCM_SECRET` tanpa log rahasia, serta pelaporan kode HTTP/timeout yang jelas. *(Tombol Uji Notifikasi Lokal tetap tidak berubah.)*
2. **Form Distribusi Darurat (Non-Scan e-KTP) Multi-Komoditas (`+ Tambah Item`)**: Petugas kini dapat mencatat lebih dari 1 komoditas dalam satu transaksi pada **Tab 3. Distribusi Warga (NIK / Darurat)** baik untuk mode **Item Non-Register** maupun **Dari Stok Gudang**, lengkap dengan tombol hapus baris item, penyimpanan draft tahan rotasi layar, validasi atomik menyeluruh (`distributeEmergencyRapidAidBatch`) anti-pencatatan parsial, serta deteksi anti-duplikat komoditas.
3. **Perluasan 6 Pilihan Cepat Satuan Item Non-Register**: Menambahkan chip satuan baru **`Buah, Karpet, Kg, Gulung, Batang, Lusin`** melengkapi **`Paket, Bungkus, Dus, Lembar, Unit`** pada setiap baris item bantuan non-register.
4. **Sinkronisasi Foto Dokumentasi Lapangan untuk Operator Piket Pusdalops**: Menambahkan `pullRemoteFieldDocs()` pada `FieldDocSyncManager` untuk menarik hingga 200 dokumentasi lapangan terbaru dari Firestore (`field_documentations`) ke Room lokal secara otomatis saat modul dibuka maupun melalui tombol sinkronisasi manual, sehingga operator *standby* dapat langsung menyajikan foto lapangan ke dalam laporan pimpinan.
5. **Ketersediaan Cetak SPT & Surat Jalan + Sinkronisasi Rilis Build 36**: Memastikan panel **Cetak SPT Petugas & Surat Jalan Distribusi** selalu tampil pada **Tab 4. Mutasi & Rantai Pasok**, serta menyinkronkan `versionCode = 36` / `versionName = "2.2.1"`, `DEFAULT_LATEST_VERSION`, `AppUpdateInfo.kt`, `AdminMasterPrdSection.kt`, `CHANGELOG.md`, `MASTER_PRD.md`, dan `ROADMAP.md` tanpa mengubah skema Room `v48`.

---

## Ringkasan Rilis Sebelumnya (v2.2.0 • Build 35)
- **Manajemen Shift Langsung 3 Slot (`PAGI`/`SIANG`/`MALAM`) Khusus Sesi Admin (`Room v46`)**, **Dokumentasi Lapangan SHA-256 (`Room v45`)**, **FCM Token Registry (`Room v47`)**, dan penyelarasan skema **`citizen_disaster_reports` (`Room v48`)**.
- **Pemulihan Aturan Pengajuan QR TTE**, **Hardening `firestore.rules`**, dan perbaikan area aman bilah gestur (`navigationBarsPadding()`).

---

## Ringkasan Rilis Sebelumnya (v2.1.2 • Build 31)
**SIPAGAR KITA v2.1.2 (Build 31 • Room v31)** mengonsolidasikan penguatan operasional **Dapur Umum & WASH Posko (`Tab 16`)**, seluruh modul baru `v2.1.1–v2.1.2` dalam **6 Klaster Induk Komando TRC (`Tab 0–22`)**, penerapan aturan keamanan produksi Cloud Firestore (`17/17 pass` & *deployed*), serta sinkronisasi penuh seluruh dokumen sesi Administrator:
1. **Penguatan Modul Dapur Umum & WASH Posko Standar Sphere / Perka BNPB (`Tab 16 • Room v24`)**: Koneksi Firestore diarahkan ke database bernama resmi (`FirestoreHelper`), guard otomatis mode Demo/Sandbox agar data latihan tidak masuk produksi, kontrol cepat porsi (`-10` / input langsung / `+10`), total pengungsi WASH adaptif, validasi jamban berfungsi terhadap total jamban, fallback posko siaga, perluasan RBAC petugas BPBD, serta validasi skema `firestore.rules` produksi (`dapur_umum_logs`, `wash_posko_daily`).
2. **Cetak PDF & TTE QR Form Kaji Cepat (Rapid) TRC & Siklus Waktu Resmi Status Keadaan Darurat (`Room v25` di Tab 0 ICS)**: PDF A4 pendukung penetapan status darurat ber-TTE QR **`Ketua TRC BPBD Kabupaten Mukomuko`**, hitung mundur H-3/H-1/kedaluwarsa SK, evaluasi SAR 7 hari (PP 21/2008), perpanjangan ke-N, fase **Transisi Darurat ke Pemulihan**, 8 regulasi riil, audit log append-only, & pengayaan PDF SK Bupati.
3. **Pelacakan Korban Hilang, RFL/PHK & Antemortem DVI (`Tab 17 • Room v26`)**: Batas SAR 7 hari (UU 29/2014 Ps. 34), PHK/RFL PMI (UU 1/2018 & PP 7/2019), Form AM Merah/Pink (Perkap 12/2011 & 5/2014), pencarian keluarga aman UU PDP (masking tanpa HP/medis), perlindungan anak (UU 35/2014 & PP 78/2021), dan data terpilah (Perban 9/2023).
4. **Operasional Realisasi Anggaran BTT & DSP (`Tab 18 • Room v27`)**: RKB & Pagu BTT/DSP/Refocusing DPA (PP 12/2019 Ps. 68–69), checklist 7 syarat DSP (Perban 4/2020), serapan Swakelola/Penunjukan Langsung (PerLKPP 6/2024), serta verifikasi SPJ dengan pemisahan fungsi (Permendagri 77/2020). **Dikecualikan secara tegas dari Laporan Harian Pusdalops** sebagai tanggung jawab keuangan spesifik.
5. **Huntara & Perlindungan Rentan GEDSI/Disabilitas/GBV/CFS (`Tab 19 • Room v28`)**: Ruang ≥3,5 m²/jiwa (Perka BNPB 3/2023), sekat privasi/ventilasi, akses ramp & CFS (UU 8/2016, PP 42/2020, PP 78/2021), alat bantu ULD-PB terpilah (Perka 14/2014 & Perban 9/2023), serta kanal aman GBV/TPKS anonim bebas PII ber-RBAC ketat (UU 12/2022 Ps. 68 & UU PDP 27/2022).
6. **Penanganan Aset Mata Pencaharian, Perahu Kerja & Evakuasi Ternak (`Tab 20 • Room v29`)**: Kandang evakuasi ternak, segregasi sehat/sakit & sanitasi bangkai (Permentan 14/2024, PP 95/2012 Ps. 107), inventaris perahu/sawah/alsintan + status AUTP/AUTS/Asuransi Nelayan, & log pakan/veteriner lintas Dinas.
7. **Manajemen Operasional Destana (20 Indikator), KSB & SPAB (`Tab 21 • Room v30`)**: Skoring 20 indikator resmi Perka BNPB 1/2012 (Pratama 20–35, Madya 36–50, Utama 51–60) & SNI 8357:2017, KSB & Lumbung Sosial (Permensos 128/2011), 3 Pilar SPAB (Permendikbud 33/2019), jadwal & BA gladi evakuasi, rujukan UU Desa 6/2014 & Permendesa 7/2023, serta aturan Firestore produksi aktif (`destana_assessments`, `ksb_spab_units`, `community_drill_logs`).
8. **Daftar Prioritas Evakuasi Warga Rentan Pra-Bencana By-Name By-Address (`Tab 22 • Room v31`)**: Basis data lintas Desa/Puskesmas/ULD-PB/TRC dengan skoring otomatis P1 Merah (≥70)/P2 Oranye (45–69)/P3 Kuning (<45), persetujuan wajib & masking bawaan **UU PDP No. 27/2022**, 8 dasar hukum resmi, rekap desa & kebutuhan medis/perahu karet non-PII untuk **Laporan Harian Pusdalops**, serta aturan Firestore produksi aktif (`vulnerable_evac_priorities`).
9. **Koneksi Otomatis Lintas Modul, Kwitansi TTE Donasi & Keamanan Rilis**: `CrossModuleOpsAggregator` & Bilah Koordinasi HUD otomatis menyajikan seluruh modul aktif (RFL/GBV/Evakuasi Rentan hanya angka agregat anonim, **BTT & DSP dikecualikan**) ke Laporan Harian Pusdalops & PDF Pimpinan; Kwitansi Donasi & CSR ber-TTE QR Petugas Sesi Login; perbaikan fungsi *scroll* penuh pada Tab 17 & Tab 18; hardening R8/ProGuard & `FileProvider ClipData` Android 10–16; serta sinkronisasi penuh **5 Dokumen PDF Sesi Login Admin**, **Master PRD Checklist (35 selesai / 16 tertunda)**, dan **In-Place Upgrade Build 31**.

---

## Ringkasan Rilis Sebelumnya (v2.1.0 • Build 29)
**SIPAGAR KITA v2.1.0 (Build 29)** merampungkan pemasangan lintas seluruh modul strategis PRD ke dalam layar **Komando TRC (Tab 5–15 + Tab 5 Posko)** beserta sinkronisasi penuh seluruh dokumen sesi Administrator:
1. **Pemasangan Penuh Tab 13 (`Sensor EWS & Zonasi`) & Tab 14 (`Alat Berat & Rute`) pada Komando TRC**: Mengintegrasikan `EwsSensorRepository`, `GeoJsonZonasiRepository`, `HeavyEquipmentAssetRepository`, dan `EvacuationRoutingRepository` dalam panel Tactical Dark HUD lengkap dengan aksi simulasi eskalasi sensor EWS, pembaruan status alat berat, dan toggling hambatan jalur evakuasi dinamis.
2. **Perapian Menyeluruh UI/UX Tab 8–12 & 15 (Anti-Tergencet & Anti-Bertumpuk)**: Optimalisasi tata letak Kapasitas Shelter (`Tab 8`), Koordinasi Klaster OPD (`Tab 9`), Rehabilitasi & Stimulan Rumah (`Tab 10`), Manajemen Donasi CSR (`Tab 11`), Portal Transparansi Publik Non-PII (`Tab 12`), dan Distribusi (`Tab 15`) agar seluruh teks, filter chip, dan tombol `48.dp` tampil lega di berbagai ukuran layar.
3. **Sinkronisasi Penuh Dokumen Sesi Login Admin & Checklist Master PRD**: Pembaruan status checklist PRD (`defaultCompleted = true` untuk 11 item modul terpasang lengkap migrasi versi skema checklist), Kartu Informasi Pengembang, serta kelima Dokumen PDF Developer (**Teknis & Alur**, **Keynote Launching**, **SOP 5 Bab + Sub-Bab 2.7 & 3.9**, **Proposal Kerja Sama Mandiri**, dan **Naskah Ringkas Presentasi Pimpinan**).
4. **Pembaruan Langsung (*In-Place Upgrade* Build 29)**: Menaikkan `versionCode` menjadi **29** dan `versionName` menjadi **2.1.0** dengan mempertahankan `applicationId` dan kunci penandatanganan agar perangkat **v1.0.0–v2.0.1** langsung terpasang tanpa *uninstall* dan tanpa menghapus data maupun sesi petugas.

---


## Ringkasan Rilis Sebelumnya (v2.0.1 • Build 28)
**SIPAGAR KITA v2.0.1 (Build 28)** mengintegrasikan fondasi modul lanjutan **Roadmap & PRD Utama SIPAGAR KITA**:
1. **Komunikasi Offline Mesh TRC (`Tab 6 Komando TRC`)**: Pertukaran paket taktis darurat antarperangkat tanpa seluler menggunakan Google Nearby Connections API (lengkap dengan perbaikan izin `ACCESS_WIFI_STATE` untuk mengatasi Error `8032`), antrean lokal Room (`TacticalMeshPacketEntity`), validasi session key, serta auto-relay ke Cloud Firestore (`trc_mesh_messages`) saat online.
2. **Inventaris & Kesiapan Aset TRC (`Tab 7 Komando TRC`)**: Manajemen peralatan darurat (Perahu Karet, Genset, Pompa Air, Chainsaw, Kendaraan, Komunikasi) lengkap dengan Room DAO, checkout/checkin GPS, penjadwalan servis berkala, riwayat timeline, dan QR Label aset.
3. **Surveilans Kesehatan & Psikososial Posko (`Tab 8 Komando TRC` & `Tab 5 Posko`)**: Pelaporan harian surveilans pengungsi dengan deteksi dini **`WASPADA_KLB`**, pemantauan stok obat P3K kritis & kedaluwarsa (*FEFO*), rujukan medis IGD instan via WhatsApp/Telepon, log psikososial, RBAC petugas, dan aturan `firestore.rules`.
4. **Repository Dasar EWS IoT, Zonasi GeoJSON, Alat Berat BPBD, & Routing Evakuasi Dinamis**: Persiapan mesin data lintas modul sebelum integrasi penuh antarmuka Komando TRC pada v2.1.0.

---

## ✨ Pembaruan Utama pada v2.0.0 (Build 27)
- **Scan Cepat e-KTP / NIK Terkunci Anti-Kecurangan (Non-Manual) & Validasi Kode Wilayah Mukomuko (`170601–170615`) pada Distribusi Posko & Logistik**:
  - **Penguncian Anti-Kecurangan Kolom NIK & Nama (Wajib Hasil Scan e-KTP)**: Kolom **NIK Penerima Bantuan** dan **Nama Lengkap Kepala Keluarga** dikunci secara mutlak (`read-only`, tidak dapat diketik/diubah manual) baik pada antarmuka maupun penyimpanan data, sehingga penyaluran bantuan logistik hanya dapat dicatat bila **NIK 16 Digit & Nama pemilik e-KTP** terbaca utuh dari pemindaian e-KTP asli guna mencegah kecurangan dan memastikan tepat sasaran.
  - **Pemindaian Cepat e-KTP Presisi & Ringan untuk Antrian Darurat ("Chaos")**: Membaca otomatis **NIK 16 Digit**, **Nama Lengkap** (penguncian kolom kanan sejajar label `Nama` dengan penolakan label e-KTP seperti `Tempat/Tgl Lahir`), deteksi perkiraan kategori **Lansia**, serta peringatan instan **Anti-Data Ganda** lewat kamera langsung (bingkai e-KTP, senter/flash, ketuk-fokus, resolusi analisis tinggi dengan konsensus 3 frame identik, layar penuh aman gestur HP) maupun opsi baca **Dari Foto** (Photo Picker tanpa izin penyimpanan), menggunakan **ML Kit Play Services OCR** yang memangkas ukuran APK tanpa pernah menyimpan foto KTP warga (**UU PDP No. 27/2022**).
  - **Validasi Kode Wilayah Kemendagri (`170601–170615`) & Jalur Siap-API PKS Disdukcapil**: Mengenali otomatis 15 Kecamatan resmi Kabupaten Mukomuko beserta validitas struktur tanggal lahir dan jenis kelamin pada NIK, serta menyiapkan antarmuka siap-sambung apabila PKS hak akses Disdukcapil tersedia.
  - **Pengaman KTP Luar Daerah (Non-`1706`) & Stempel Audit Berita Acara**: Menolak distribusi KTP luar daerah secara bawaan, dengan opsi **Bantuan Bersyarat (UU 24/2007)** wajib verifikator wilayah (Kades/Lurah, RT/RW, atau Pengungsi Terdampak) dan catatan domisili (min. 10 karakter), serta mencantumkan stempel **Terkunci Scan e-KTP** pada **Log Audit Distribusi** dan ekspor **Berita Acara Stock Opname (CSV & PDF)**.
- **Pengembangan Skema Khusus SKPDB (Perka BNPB No. 3 Tahun 2016) & Penegakan Aturan Mutlak Lintas Modul**:
  - **Penugasan Khusus Darurat `IC` & `SKPDB` di Direktori Personil**: Penambahan penugasan `IC` (*Incident Commander*) dan `SKPDB` (Tim SKPDB) lengkap dengan tab filter, lencana khusus, dan sinkronisasi langsung ke modul Komando.
  - **Panel 2B. Posko Utama & Staf Komando SKPDB**: Pengelolaan **Pos Komando Utama (Posko Utama)**, **Pos Komando Lapangan (Poslap)**, **Wakil Komandan**, serta **3 Staf Komando** (*Safety Officer*/Keselamatan, *PIO*/Humas, dan *Liaison Officer*/Penghubung Lintas Sektor), disertai pemrioritasan otomatis personil berstatus `IC`/`SKPDB` paling atas di seluruh dropdown komando.
  - **Keputusan Bupati Aktivasi SKPDB (`300.2.6/BUPATI-MMK`) & Opsi Upload SK Resmi Setda**: Ekspor PDF A4 dan Cetak langsung **Keputusan Bupati Mukomuko Aktivasi SKPDB** ber-Kop Lambang Negara **Garuda Pancasila** (2,5 cm) di tengah atas tanpa logo Pemerintah Daerah maupun logo BPBD, tinta nomor surat hitam, margin & penomoran halaman resmi, serta blok pengesahan langsung **Bupati Mukomuko** tanpa gelar maupun NIP sesuai **Perbup Mukomuko No. 16 Tahun 2024 Pasal 22–44** dan **Permendagri No. 1/2023**; dilengkapi tombol **Upload SK Resmi Setda (PDF / Foto Scan maks. 2 MB)** dengan sinkronisasi Cloud Storage & Firestore sebagai antisipasi apabila Sekretariat Daerah memfasilitasi SK terpisah.
  - **Aturan Mutlak Lintas Modul & Cloud Firestore**: Validasi kelengkapan wajib (`IC`, Nomor SK, Posko Utama, Wadan/Staf Komando, dan 4 Seksi Komando) sebelum penetapan status **Tanggap Darurat**, ekspor SK PDF, maupun penerbitan **SPT TRC/DALA** saat Tanggap Darurat, lengkap dengan penguncian **RBAC Cloud Firestore** atas perubahan status darurat, data IC/SKPDB, dan siaran **MANDAT IC**.
- **Fitur Tandai Sebagai HOAX Terintegrasi Metode Pembuktian Terbalik (*Cross-Check* Wilayah)**:
  - Petugas Pusdalops dapat menandai laporan palsu melalui dialog konfirmasi wajib dengan tombol kirim ringkasan *Cross-Check* ke **Kades, Lurah, atau Camat** tanpa membuka identitas pelapor, pemilihan unsur perangkat wilayah & saluran konfirmasi, alasan wajib, jejak audit NIP petugas otomatis, serta sakelar pemblokiran perangkat/nomor pelapor berbasis hash SHA-256.
- **Modul Simulasi & Kuis Kesiapsiagaan Interaktif Masyarakat (100% Offline)**:
  - Menghadirkan skenario darurat berjenjang (Gempa & Tsunami 20-20-20, Banjir DAS Manjunto/Selagan/Air Dikit, Pembuktian Terbalik & Posko Destana, serta Karhutla Lahan Gambut) dan kuis adaptif ber-pembahasan SOP BPBD untuk 3 jalur peran (Masyarakat Umum, Pelajar/SPAB, & Perangkat Desa/Destana) di 15 Kecamatan Kabupaten Mukomuko.
- **Opsi Slide ON/OFF Kolom TTE Sebelah Kiri pada Form Kop Resmi Rilis & Laporan Berjenjang BPBD**:
  - Fleksibilitas tata naskah dinas untuk menampilkan atau mengosongkan kolom pejabat pelapor (kiri) secara sinkron pada form, pratinjau, cetak PDF A4, dan arsip E-Office.
- **Perapian Tata Letak Tombol Ruang Kerja & Kartu Insiden Petugas**:
  - Penataan ulang tombol aksi kartu insiden menjadi baris simetris penuh sesuai urutan kerja (`Bukti TRC`, `Validasi/Selesai`, `SPT/Rute`, `HOAX/Hapus`) serta perampingan kartu metrik dan tombol menu Ruang Kerja.
- **Sinkronisasi Inovasi BRIN GEOMIMO & Relawan *Device Binding***:
  - Arsitektur siap-API simulasi prediksi AI GEOMIMO BRIN di Monitoring Karhutla (toggle nonaktif bawaan) serta SPT pribadi relawan berbasis pencocokan ID perangkat.
- **Pembaruan Langsung (*In-Place Upgrade* Build 27)**:
  - Meningkatkan `versionCode` menjadi **27** (`v2.0.0`) agar seluruh perangkat **v1.0.0–v1.4.6** dapat langsung memperbarui aplikasi tanpa konflik, tanpa *uninstall*, dan tanpa menghapus arsip laporan maupun sesi login lokal.

---

> 📄 **Riwayat lengkap seluruh versi (v1.0.0 – v2.0.0)** tersedia di berkas [`CHANGELOG.md`](./CHANGELOG.md) serta pada menu **Info Aplikasi → Riwayat Catatan Rilis Versi** di dalam aplikasi.

*Pusdalops-PB BPBD Kabupaten Mukomuko — Siaga, Tanggap, Tangguh Menghadapi Bencana.*
