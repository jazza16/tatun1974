# Catatan Rilis Resmi SIPAGAR KITA v1.4.6 — "Scan Cepat e-KTP/NIK & Validasi Wilayah Mukomuko (170601–170615), Skema Khusus SKPDB (Perka BNPB No. 3 Tahun 2016), Validasi Anti-HOAX & Pembuktian Terbalik, Simulasi 15 Kecamatan & Perapian Ruang Kerja"

**Pusdalops-PB Badan Penanggulangan Bencana Daerah (BPBD) Kabupaten Mukomuko**  
*Versi Rilis: **v1.4.6** (versionCode 26) | Tanggal Rilis: **10 Desember 2026***

---

## Ringkasan Rilis
Rilis **SIPAGAR KITA v1.4.6 (Build 26)** menghadirkan fitur **Scan Cepat e-KTP / NIK Cerdas (On-Device OCR via CameraX & ML Kit Play Services)** disertai **Validasi Kode Wilayah Kemendagri 15 Kecamatan Kabupaten Mukomuko (`170601–170615`) & Pengaman KTP Luar Daerah** pada modul Distribusi Posko & Logistik, **Pengembangan Skema Khusus SKPDB sesuai Perka BNPB No. 3 Tahun 2016** beserta **Penegakan Aturan Mutlak Lintas Modul & Cloud Firestore**, penguatan **Validasi Anti-HOAX & Metode Pembuktian Terbalik (*Cross-Check* Wilayah)**, modul **Simulasi & Kuis Kesiapsiagaan Interaktif 15 Kecamatan (100% Offline)**, **Opsi Slide ON/OFF Kolom TTE Sebelah Kiri**, serta **Perapian Tata Letak Tombol Ruang Kerja & Kartu Insiden Petugas**.

---

## ✨ Pembaruan Terbaru pada v1.4.6 (Build 26)
- **Scan Cepat e-KTP / NIK Cerdas & Validasi Kode Wilayah Mukomuko (`170601–170615`) pada Distribusi Posko & Logistik**:
  - **Pemindaian Cepat e-KTP Anti-Salah Ketik untuk Antrian Darurat ("Chaos")**: Mengisi otomatis **NIK 16 Digit**, **Nama Lengkap**, deteksi perkiraan kategori **Lansia**, dan peringatan instan **Anti-Data Ganda** lewat kamera langsung (bingkai e-KTP, senter/flash, ketuk-fokus, konsensus 2 frame identik, tampilan adaptif layar penuh aman gestur HP) maupun opsi baca **Dari Foto** (Photo Picker tanpa izin penyimpanan), menggunakan **ML Kit Play Services OCR** yang ringan di APK serta memproses gambar murni di RAM tanpa menyimpan foto KTP warga (UU PDP No. 27/2022).
  - **Validasi Kode Wilayah Kemendagri (`170601–170615`) & Jalur Siap-API PKS Disdukcapil**: Mengenali otomatis 15 Kecamatan resmi Kabupaten Mukomuko beserta validitas struktur tanggal lahir dan jenis kelamin pada NIK, serta menyiapkan antarmuka siap-sambung apabila PKS hak akses Disdukcapil tersedia.
  - **Pengaman KTP Luar Daerah (Non-`1706`)**: Menolak distribusi KTP luar daerah secara bawaan, dengan opsi **Bantuan Bersyarat (UU 24/2007)** yang mewajibkan pemilihan verifikator wilayah (Kades/Lurah, RT/RW, atau Pengungsi Terdampak) dan catatan domisili (min. 10 karakter) yang langsung tercatat pada **Log Audit Distribusi** serta **Berita Acara Stock Opname (CSV & PDF)**.
- **Pengembangan Skema Khusus SKPDB (Perka BNPB No. 3 Tahun 2016) & Penegakan Aturan Mutlak Lintas Modul**:
  - **Penugasan Khusus Darurat `IC` & `SKPDB` di Direktori Personil**: Penambahan penugasan `IC` (*Incident Commander*) dan `SKPDB` (Tim SKPDB) lengkap dengan tab filter, lencana khusus, dan sinkronisasi langsung ke modul Komando.
  - **Panel 2B. Posko Utama & Staf Komando SKPDB**: Pengelolaan **Pos Komando Utama (Posko Utama)**, **Pos Komando Lapangan (Poslap)**, **Wakil Komandan**, serta **3 Staf Komando** (*Safety Officer*/Keselamatan, *PIO*/Humas, dan *Liaison Officer*/Penghubung Lintas Sektor), disertai pemrioritasan otomatis personil berstatus `IC`/`SKPDB` paling atas di seluruh dropdown komando.
  - **Penerbitan SK Aktivasi SKPDB (`300.2.6`)**: Ekspor dokumen PDF A4 & Cetak langsung **Surat Keputusan Aktivasi SKPDB** berstandar Permendagri No. 1/2023 & 83/2022.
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
- **Pembaruan Langsung (*In-Place Upgrade* Build 26)**:
  - Meningkatkan `versionCode` menjadi **26** (`v1.4.6`) agar perangkat `v1.4.5` maupun versi sebelumnya dapat langsung memperbarui aplikasi tanpa konflik dan tanpa menghapus arsip laporan maupun sesi login lokal.

---

> 📄 **Riwayat lengkap seluruh versi (v1.0.0 – v1.4.6)** tersedia di berkas [`CHANGELOG.md`](./CHANGELOG.md) serta pada menu **Info Aplikasi → Riwayat Catatan Rilis Versi** di dalam aplikasi.

*Pusdalops-PB BPBD Kabupaten Mukomuko — Siaga, Tanggap, Tangguh Menghadapi Bencana.*
