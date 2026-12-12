# Catatan Rilis Resmi SIPAGAR KITA v2.0.0 — "Rilis Besar Generasi Baru: Scan Cepat e-KTP/NIK Terkunci Anti-Kecurangan & Wilayah Mukomuko (170601–170615), Skema Khusus SKPDB (Perka BNPB No. 3 Tahun 2016), Validasi Anti-HOAX & Pembuktian Terbalik, Simulasi 15 Kecamatan & Arsitektur Ringan"

**Pusdalops-PB Badan Penanggulangan Bencana Daerah (BPBD) Kabupaten Mukomuko**  
*Versi Rilis: **v2.0.0** (versionCode 27) | Tanggal Rilis: **11 Desember 2026***

---

## Ringkasan Rilis Besar (v2.0.0)
**SIPAGAR KITA v2.0.0 (Build 27)** merupakan rilis generasi baru (*Major Release*) yang mengonsolidasikan lompatan besar kapabilitas operasional lintas modul BPBD Kabupaten Mukomuko: **Scan Cepat e-KTP / NIK Terkunci Anti-Kecurangan (Wajib Scan — Non-Manual)** via **CameraX & ML Kit Play Services OCR** yang ringan di APK disertai **Validasi Kode Wilayah Kemendagri 15 Kecamatan Kabupaten Mukomuko (`170601–170615`) & Pengaman KTP Luar Daerah** pada Distribusi Posko & Logistik, **Skema Khusus SKPDB (Perka BNPB No. 3 Tahun 2016)** beserta **Penegakan Aturan Mutlak Lintas Modul & RBAC Cloud Firestore**, **Validasi Anti-HOAX & Metode Pembuktian Terbalik (*Cross-Check* Wilayah)**, **Modul Simulasi & Kuis Kesiapsiagaan Interaktif 15 Kecamatan (100% Offline)**, **Opsi Slide ON/OFF Kolom TTE Sebelah Kiri**, serta **Perapian Tata Letak Ruang Kerja & Kartu Insiden Petugas**.

Rilis **v2.0.0 (Build 27)** tetap mempertahankan `applicationId` dan kunci penandatanganan yang sama sehingga seluruh perangkat pengguna **v1.0.0 hingga v1.4.6** dapat langsung melakukan **Pembaruan Langsung (*In-Place Upgrade*)** tanpa *uninstall*, tanpa menghapus arsip lokal, dan tanpa memutus sesi login maupun PIN Cloud petugas.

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
