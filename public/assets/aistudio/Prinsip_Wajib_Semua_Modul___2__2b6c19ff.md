Prinsip Wajib Semua Modul:

* Frozen Core: Mesh, Auth/RBAC, Aset, Notifikasi, OTA, ICS/SKPDB tidak disentuh.  
* Additive Only: file baru \+ snippet integrasi tab; tidak menulis ulang file lama.  
* Offline-First: Room dengan `syncStatus = PENDING_RELAY` → relay Firestore `SetOptions.merge()` → `SENT_CLOUD`.  
* RBAC: `Manajer/Kalaksa`, `Operator`, `Logistik`, `TRC`, `Koord. Administrasi`; warga/tamu read-only terbatas.  
* SSOT: angka ringkasan dari sumber yang sama (Posko/DALA/Logistik/Aset), bukan input manual liar.  
* UU PDP: data sensitif dimask; tidak simpan foto KTP; akses detail hanya petugas berwenang.  
* Tactical Dark HUD: warna klaster, font monospace untuk angka, badge status, testTag.  
* Audit Log: setiap aksi kritis (checkout, TTE, HOAX, eskalasi sensor) tercatat NIP \+ waktu.  
* Hemat kuota: eksekusi per tahap: Entity → Manager/Rule → UI → Integrasi Tab & Rules.

---

# **🏕️ KELOMPOK 1 — POSKO, KESEHATAN & KEMANUSIAAN**

## **Modul 1\. Dapur Umum & WASH Posko**

Tujuan: Memenuhi standar Sphere/Perka BNPB untuk dapur umum dan sanitasi air pengungsi.

Data & Entity:

* `DapurUmumLogEntity` (`logId`, `poskoId`, `tanggal`, `porsiPagi/Siang/Malam`, `porsiBayiMpasi`, `porsiIbuMenyusui`, `porsiLansia`, `bahanBakuHarian`, `kebutuhanBahanKurang`, `petugasNip`, `petugasName`, `catatan`, `timestamp`, `syncStatus`).  
* `WashPoskoDailyEntity` (`washId`, `poskoId`, `tanggal`, `totalPengungsi`, `jumlahJamban`, `jambanBerfungsi`, `airBersihLiterPerHari`, `bilikAmanPerempuan`, `bilikAmanAnak`, `tempatSampahTerpisah`, `pengelolaanLimbahMedis`, `kondisiMck`, `petugasNip`, `petugasName`, `catatan`, `timestamp`, `syncStatus`).

Aturan Wajib:

* WASH: rasio jamban ideal ≤20 org/jamban; air bersih ≥15 L/jiwa/hari. Status `AMAN / WASPADA / KRITIS`.  
* Peringatan: porsi MPASI/Ibu Menyusui/Lansia 0 padahal kelompok tersebut ada di Posko.  
* Flag `PERLU_BILIK_AMAN` jika bilik aman perempuan/anak 0\.  
* Relasi ke Posko SSOT (total pengungsi, kelompok rentan read-only).

UI: Panel Tactical; dropdown Posko; kartu ringkasan WASH & Dapur; sub-tab Harian Dapur, Harian WASH, Riwayat; form counter \+/−; tombol Ekspor/Share ringkasan.

Integrasi: Tab indeks `16` (setelah `DonationPanel` 15); relasi ke `Posko`/`ShelterFacility`; relay ke koleksi `dapur_umum_logs`, `wash_posko_daily`.

Status: Tahap 1–3 selesai; tinggal integrasi tab yang benar (perbaiki signature `PoskoKitchenWashPanel` dan panggil `16 -> ...`).

Risiko: `fallbackToDestructiveMigration` jangan sampai menghapus antrean; `daftarPosko` kosong aman dengan placeholder.

---

## **Modul 2\. Korban Hilang & Reuni Keluarga (RFL/DVI)**

Tujuan: Menghubungkan kembali keluarga terpisah; mendukung Basarnas/PMI/DVI.

Entity:

* `MissingPersonEntity` (`missingId`, `incidentId`, `poskoId?`, `namaHilang`, `usiaPerkiraan`, `jenisKelamin`, `ciriFisik`, `pakaianTerakhir`, `terakhirTerlihat`, `tanggalHilang`, `lokasiLat/Lon`, `fotoUri`, `namaPelapor`, `hubunganPelapor`, `kontakPelapor`, `nikPelaporMasked`, `status: DICARI/DITEMUKAN_AMAN/DITEMUKAN_MENINGGAL/DICABUT`, `sumberLaporan: WARGA/POSKO/TIM_SAR/PMI`, `petugasNip/Name`, `timestamp`, `syncStatus`).  
* `FamilyReunionQueryEntity` (`queryId`, `namaPencari`, `hubungan`, `kontakPencari`, `targetNama`, `targetUsia`, `targetCiri`, `missingIdRef`, `pesan`, `timestamp`, `syncStatus`).  
* `AntemortemFormEntity` (`formId`, `missingId`, `ciriKhusus`, `tato`, `bekasLuka`, `kondisiGigi`, `tinggiBadan`, `infoMedis`, `fotoAntemortemUri`, `petugasNip/Name`, `timestamp`, `syncStatus`).

Logika:

* Lapor hilang (semua peran; validasi minimal).  
* Matching kandidat: nama mirip \+ usia ±3 tahun \+ gender; skor kemiripan.  
* Query reuni tidak langsung membuka kontak; harus ditinjau petugas.  
* Status change hanya oleh petugas berwenang; audit log.  
* Masking: `nama → A*** L**`, NIK → 6 digit awal \+ `******`, kontak → 4 digit akhir.  
* Antemortem hanya petugas/PMI/Basarnas.

UI: Ringkasan DICARI/DITEMUKAN\_AMAN/DITEMUKAN\_MENINGGAL/DICABUT, query, antemortem; filter sumber; form lapor; halaman cari/reuni; form antemortem; badge status.

RBAC: Warga/petugas lapor; petugas lihat nama lengkap; PMI/Basarnas read-only (nanti akun eksternal modul 14).

Integrasi: Terikat `incidentId`; bisa tampil di papan ICS; koleksi Firestore `missing_persons`, `family_reunion_queries`, `antemortem_forms`.

Risiko: privasi (jangan tampilkan data sensitif di publik); penipuan/penyalahgunaan data duka; jangan auto-match langsung.

---

## **Modul 3\. Hunian Sementara (Huntara) & GEDSI/GBV**

Tujuan: Menjamin perlindungan kelompok rentan & hunian layak.

Entity:

* `HuntaraAllocationEntity` (`allocId`, `poskoId`, `huntaraId`, `kkCount`, `bilikCount`, `penyandangDisabilitas`, `alatBantuKebutuhan`, `ruangRamahAnak`, `fasilitasGbv`, `catatan`, `petugasNip`, `timestamp`, `syncStatus`).  
* `GbvReportEntity` (`reportId`, `poskoId`, `jenis`, `deskripsi`, `anonim`, `status`, `tindakLanjut`, `petugasNip`, `timestamp`, `syncStatus`) — akses sangat terbatas.  
* `DisabilityAssistiveNeedEntity` (`needId`, `poskoId`, `jenisAlat`, `jumlah`, `status`).

Logika: alokasi bilik per KK; kebutuhan alat bantu; ruang ramah anak; kanal lapor aman GBV (anonim, terenkripsi/akses khusus).  
UI: Kartu ringkasan Huntara & GEDSI; form alokasi; daftar kebutuhan alat bantu; kanal GBV terpisah.  
RBAC: hanya petugas tertentu untuk GBV; publik tidak bisa akses.  
Integrasi: Posko/ShelterFacility; data pengungsi rentan.  
Risiko: privasi tinggi; jangan tampilkan detail GBV; audit ketat.

---

## **Modul 4\. Evakuasi Ternak & Mata Pencaharian**

Tujuan: Mengurangi penundaan evakuasi karena kekhawatiran ternak/alat kerja.

Entity:

* `LivestockEvacuationEntity` (`evacId`, `kecamatan`, `titikKandangDarurat`, `jenisTernak`, `jumlah`, `pakanKebutuhanKg`, `petugasNip`, `timestamp`, `syncStatus`).  
* `LivelihoodAssetEntity` (`assetId`, `jenis`, `jumlah`, `pemilik`, `lokasi`, `status`, `catatan`).

Logika: pencatatan titik kandang darurat; distribusi pakan; koordinasi Dinas Pertanian/Peternakan (via koordinasi OPD).  
UI: daftar titik kandang, form pakan, peta sederhana.  
RBAC: petugas logistik/koordinasi OPD.  
Integrasi: OPD CoordinationTask, Donasi/CSR pakan.

---

# **🏛️ KELOMPOK 2 — TATA KELOLA STATUS DARURAT & KEUANGAN**

## **Modul 5\. Siklus Status Darurat**

Tujuan: Mengelola status resmi dengan batas waktu & legalitas.

Entity: `EmergencyStatusEntity` (`statusId`, `incidentId`, `fase: SIAGA/TANGGAP_DARURAT/TRANSISI_DARURAT/PEMULIHAN/SELESAI`, `nomorSK`, `tanggalMulai`, `tanggalBerakhir`, `durasiHari`, `perpanjanganKe`, `alasanPerpanjangan`, `dasarTransisi`, `petugasNip/Name`, `timestamp`, `syncStatus`).

Logika:

* Alur fase tidak boleh lompat kecuali SIAGA→SELESAI.  
* Countdown sisa hari; flag `PERLU_PERPANJANGAN` jika ≤2 hari.  
* Perpanjangan: `perpanjanganKe+1`, update `tanggalBerakhir`.  
* Helper `isModulAktif(fase, modul)` untuk gate DALA/Rehab (advisory, jangan hard-block dulu).  
* Audit log transisi.

UI: timeline fase, badge warna, countdown, tombol Perpanjang SK/Ubah Fase/Riwayat.  
RBAC: tetapkan/ubah status hanya Manajer/Kalaksa.  
Integrasi: ICS/SKPDB, SK Bupati, DALA, Rehab.

---

## **Modul 6\. RKB, BTT & DSP**

Tujuan: Akuntabilitas anggaran darurat.

Entity:

* `BudgetRequisitionEntity` (RKB): `rkbId`, `incidentId`, `nomorPengajuan`, `tanggalPengajuan`, `sumberDana: DSP_BNPB/BTT_PEMDA/HIBAH_CSR/LAINNYA`, `status: DRAFT/DIAJUKAN/DISETUJUI/DITOLAK/DICABUT`, `totalEstimasi`, `detailKategori` (JSON), `catatan`, `disetujuiOleh`, `disetujuiPada`, `petugasNip/Name`, `timestamp`, `syncStatus`.  
* `BudgetRealizationEntity`: `realId`, `rkbId?`, `incidentId`, `tanggal`, `kategori: BBM_ALAT_BERAT/LOGISTIK_DARURAT/OPERASIONAL_POSKO/DAPUR_UMUM/LAINNYA`, `deskripsi`, `jumlah`, `buktiSpjUri`, `petugasNip/Name`, `timestamp`, `syncStatus`.

Logika:

* RKB DRAFT→DIAJUKAN→DISETUJUI/DITOLAK; hanya Manajer/Kalaksa menyetujui.  
* Realisasi harian; validasi jumlah \>0; lampirkan bukti SPJ.  
* Ringkasan: pagu disetujui, total realisasi, sisa, persen serapan.  
* Rekap untuk Transparansi Publik (agregat anonim).  
* Audit trail \+ TTE internal untuk pengesahan (Request & Approve).

UI: timeline status \+ ringkasan anggaran; chip RKB/Realisasi/Riwayat; form RKB; form realisasi; tombol ekspor.  
RBAC: Manajer/Kalaksa approve; Operator/Logistik/Koord. Administrasi input.  
Risiko: SPJ sensitif; jangan simpan base64; file di storage dengan nama non-PII.

---

# **🧱 KELOMPOK 3 — PASCA-BENCANA**

## **Modul 7\. JITUPASNA 5 Sektor Penuh (Damage vs Loss)**

Tujuan: Standar Perka BNPB 15/2011; memisahkan Damage (fisik) vs Loss (ekonomi).

Entity:

* `JitupasnaDamageEntity` (`damageId`, `incidentId`, `sektor: PERMUKIMAN/INFRASTRUKTUR/EKONOMI_PRODUKTIF/SOSIAL/LINTAS_SEKTOR`, `subSektor`, `lokasi`, `volume`, `satuan`, `nilaiKerusakan`, `fotoUri`, `petugasNip`, `timestamp`, `syncStatus`).  
* `JitupasnaLossEntity` (`lossId`, `incidentId`, `sektor`, `jenisKerugian` (gagal panen, nelayan, UMKM, biaya layanan), `durasiHari`, `nilaiKerugian`, `catatan`, `petugasNip`, `timestamp`, `syncStatus`).

Logika: agregasi per sektor & total; ekspor format BNPB; validasi satuan/volume; relasi DALA.  
UI: sub-tab Damage/Loss; form per sektor; ringkasan nilai; ekspor PDF/Excel.  
RBAC: petugas DALA/Operator/Manajer.  
Integrasi: DALA, R3P, Transparansi Publik (agregat).

---

## **Modul 8\. R3P & Huntap Tracker**

Tujuan: Rencana Rehab-Rekon lintas tahun & pemantauan Huntap.

Entity:

* `R3PProgramEntity` (`programId`, `incidentId`, `sektor`, `kegiatan`, `sumberDana`, `tahun`, `pagu`, `realisasi`, `status`, `pic`, `timestamp`, `syncStatus`).  
* `HuntapProgressEntity` (`huntapId`, `incidentId`, `lokasi`, `jumlahUnit`, `tahap: LAHAN/PONDASI/BANGUNAN/SERAH_TERIMA`, `progressPercent`, `fotoUri`, `petugasNip`, `timestamp`, `syncStatus`).

Logika: matriks R3P lintas tahun & dana; progres Huntap; persen agregat.  
UI: kartu ringkasan; sub-tab R3P/Huntap; form update progres \+ foto.  
RBAC: Manajer/Koord. Administrasi/PUPR (akun eksternal nanti).  
Integrasi: Rehab Rumah, JITUPASNA, BTT/DSP.

---

# **🏘️ KELOMPOK 4 — PRA-BENCANA BERBASIS KOMUNITAS**

## **Modul 9\. Destana / KSB / SPAB Operasional**

Tujuan: Bukan sekadar edukasi; operasional ketangguhan desa/sekolah.

Entity:

* `DestanaProfileEntity` (`destanaId`, `desa`, `kecamatan`, `indeksKetangguhan` (20 indikator), `pengurus`, `relawanLokal`, `rambuTitikKumpul`, `status`, `timestamp`, `syncStatus`).  
* `DrillScheduleEntity` (`drillId`, `destanaId`/`sekolahId`, `tanggal`, `jenis`, `peserta`, `beritaAcaraUri`, `petugasNip`, `timestamp`, `syncStatus`).  
* `SpabProfileEntity` (`spabId`, `sekolah`, `indeksKetangguhan`, `jalurEvakuasi`, `pengurus`, `timestamp`).

Logika: skor 20 indikator; jadwal drill berkala \+ pengingat; berita acara \+ foto.  
UI: daftar Destana/SPAB, skor ketangguhan, jadwal drill, form berita acara.  
RBAC: Operator/Koord. Administrasi; perangkat desa (akun eksternal nanti).  
Integrasi: KRB/GeoJSON, SOP warga, Transparansi Publik.

---

## **Modul 10\. By-Name By-Address Warga Rentan Pra-Bencana**

Tujuan: Data pra-bencana warga prioritas jemput (lansia lumpuh, pasien alat medis, disabilitas) di zona rawan.

Entity: `VulnerableResidentEntity` (`residentId`, `desa`, `kecamatan`, `nama` (masked di publik), `nikMasked`, `kategori: LANSIA/DISABILITAS/IBU_HAMIL/BALITA/PASIEN_ALAT_MEDIS`, `alamat`, `lat`, `lon`, `kontakKeluarga`, `zonaRisiko`, `catatanMedis`, `petugasNip`, `timestamp`, `syncStatus`).

Logika: akses terbatas perangkat desa/Puskesmas/TRC; prioritas evakuasi di peta; masking untuk tampilan umum; audit akses.  
UI: daftar & peta; filter kategori; form input (terbatas); tombol prioritas jemput.  
RBAC: sangat terbatas; data medis tidak tampil di publik.  
Risiko: privasi UU PDP tinggi; enkripsi/masking; jangan ekspor mentah.

---

## **Modul 11\. Telemetri EWS Nyata & KRB GeoJSON Interaktif**

Tujuan: Mengubah sensor & zonasi dari simulasi menjadi data nyata.

Entity:

* `EwsSensorEntity` (`sensorId`, `nama`, `lokasi`, `kecamatan`, `tipe: RAIN_GAUGE/TMA/SEISMIC`, `nilai`, `satuan`, `status: NORMAL/WASPADA/AWAS`, `lat`, `lon`, `updatedAt`, `isSimulasi`).  
* `EwsReadingHistoryEntity` (`readingId`, `sensorId`, `nilai`, `timestamp`).  
* `KrbZoneEntity` (`zoneId`, `nama`, `kategori`, `geojson`, `jiwaTerpapar`).

Logika: render GeoJSON KRB di peta evakuasi; riwayat grafik; rule eskalasi status; label jelas jika simulasi; integrasi API BBWS/PUPR/BMKG saat tersedia.  
UI: peta overlay poligon; kartu sensor; grafik riwayat; tombol uji eskalasi (simulasi).  
RBAC: petugas; warga read-only.  
Risiko: data sensor nyata butuh MoU; jangan klaim data resmi jika simulasi.

---

## **Modul 12\. Routing Evakuasi Dinamis**

Tujuan: Rute turn-by-turn menghindari jalan putus/longsor terverifikasi.

Entity: `RoadBlockEntity` (`blockId`, `lat`, `lon`, `alasan`, `verifiedBy`, `timestamp`, `status`), `EvacuationRouteCacheEntity`.  
Logika: integrasi OSRM/GraphHopper ringan; hindari `road_blocked`; fallback OSM; cache offline; hemat baterai (GPS on-demand).  
UI: peta rute; tombol "Rute ke Shelter Terdekat"; peringatan jalan putus.  
RBAC: warga & petugas; verifikasi road block oleh petugas.  
Integrasi: laporan warga, peta evakuasi, shelter.

---

# **📡 KELOMPOK 5 — KOMUNIKASI & LINTAS SEKTOR**

## **Modul 13\. SMS Fallback & Log Radio VHF/HF**

Tujuan: Komunikasi saat BTS mati & pencatatan radio.

Entity:

* `SosSmsFallbackLogEntity` (`smsId`, `trcId`, `lat`, `lon`, `status`, `timestamp`, `battery`, `nomorTujuan`, `statusKirim`, `syncStatus`).  
* `RadioLogEntity` (`logId`, `callSign`, `frekuensi`, `jamKontak`, `isiBerita`, `petugasNip`, `timestamp`, `syncStatus`).

Logika: SMS terkompresi format `SIPAGAR-SOS|...`; multi-part; simpan log; relay ke Firestore saat online; log radio manual/voice.  
UI: tombol "Kirim via SMS Darurat"; form log radio; daftar riwayat.  
RBAC: petugas; warga untuk SOS.  
Risiko: izin SEND\_SMS runtime; biaya operator.

---

## **Modul 14\. Akun Eksternal Klaster Nasional**

Tujuan: Akses terbatas OPD/TNI/Polri/Basarnas/PMI untuk disposisi dua arah.

Entity/RBAC: role `EKSTERNAL_OPD`, `EKSTERNAL_TNI_POLRI`, `EKSTERNAL_BASARNAS`, `EKSTERNAL_PMI`; akses baca terbatas \+ update status tugas klaster sendiri; tidak boleh akses data sensitif penuh; audit log.  
UI: panel tugas klaster read/update terbatas; lapor BKO/SPMT personel.  
Integrasi: OPD CoordinationTask, Missing Persons (PMI/Basarnas), ICS.  
Risiko: keamanan akun eksternal; approval admin; batasi koleksi.

---

## **Modul 15\. Multi-Hop Mesh & Soket Drone Relay**

Tujuan: Relay berantai HP1→HP2→HP3 \+ kesiapan Drone Relay.

Entity/tambahan: field `nodeType` (`TRC_HP/DRONE_RELAY/GATEWAY`), `hopCount`, `ttl`, `seenBy`, `priority`; file `TacticalMeshRelay.kt` additive.  
Logika: forwarding jika `hopCount < ttl` dan belum ada di `seenBy`; dedupe `packetId`; prioritas SOS; relay ke Firestore.  
UI: badge `HOP x/y • ORIGIN • VIA`; indikator relay aktif.  
RBAC: petugas TRC.  
Risiko: jangan ubah Mesh frozen; jangkauan 30–100 m per hop; baterai.

---

# **🔗 KELOMPOK 6 — INTEROPERABILITAS & ARSITEKTUR**

## **Modul 16\. Ekspor Terstandar DIBI BNPB & Satu Data**

Tujuan: Ekspor Excel/JSON/XML terpetakan ke kode Kemendagri & taksonomi DIBI.

Logika: mapper kolom; validasi kode wilayah; ekspor agregat & detail; template resmi; audit.  
UI: tombol ekspor per insiden; pilihan format.  
RBAC: Manajer/Operator.  
Integrasi: seluruh modul (DALA, Posko, Logistik, dll).  
Risiko: pemetaan taksonomi berubah; buat versi mapper.

---

## **Modul 17\. Live API Resmi Pemerintah**

Tujuan: Integrasi Disdukcapil, BSrE BSSN, InaRISK, GEOMIMO BRIN.

Logika: abstraction layer/service per API; feature flag `useDummyData`; MoU/PKS dulu; fallback aman; audit.  
UI: status koneksi API; toggle simulasi/nyata.  
RBAC: admin.  
Risiko: belum ada API publik; jangan klaim data resmi; siapkan kontrak/MoU.

---

## **Modul 18\. 6 Klaster Kerja & SSOT**

Tujuan: Konsolidasi navigasi 15+ tab → 6 klaster; angka konsisten.

Logika: enum `KomandoCluster` 6 klaster; peta `cluster → allTabIndices`; `selectedCluster` \+ `selectedSubTab`; `IncidentSummaryProvider` (Flow) untuk total pengungsi, posko, rentan, rumah rusak, logistik, aset, status KLB; semua kartu header baca provider.  
UI: chip klaster \+ sub-tab; badge notifikasi klaster; back bertahap.  
RBAC: tampilan sesuai role.  
Risiko: refactor navigasi dulu, jangan digabung dengan integrasi database; Frozen Core.

---

## **Modul 19\. Hardening Produksi**

Tujuan: Keamanan & rilis berkelanjutan.

Isi:

* `BuildConfig.DEBUG` untuk `fallbackToDestructiveMigration`; `MIGRATION` eksplisit semua versi; hapus `allowMainThreadQueries` di release.  
* Firestore Rules final semua koleksi (publik read terbatas; tulis petugas; data sensitif ketat).  
* App Check Enforced (Play Integrity \+ debug token).  
* Backup otomatis Firestore (Cloud Function terjadwal).  
* Audit trail immutable.  
* Build Signed `.jks`, GitHub Releases, uji OTA HP fisik; rencana migrasi Google Play In-App Update & domain `.go.id`; Kebijakan Privasi UU PDP di domain resmi.  
  Risiko: deploy rules harus digabung, bukan timpa; uji migrasi v23→v24 di HP fisik; jangan sebar sebelum check.

---

## **🎯 USULAN URUTAN EKSEKUSI (Hemat Kuota)**

1. Selesaikan \#1 Dapur/WASH (perbaiki signature panel & tab 16).  
2. \#2 Korban Hilang & RFL.  
3. \#5 Status Darurat \+ \#6 BTT/DSP.  
4. \#7 JITUPASNA 5 Sektor.  
5. \#8 R3P/Huntap.  
6. \#10 By-Name Warga Rentan (privasi ketat).  
7. \#9 Destana/SPAB.  
8. \#11 EWS/KRB \+ \#12 Routing.  
9. \#13 SMS/Radio.  
10. \#14 Akun Eksternal.  
11. \#16 Ekspor DIBI.  
12. \#15 Multi-hop/Drone soket (additive kecil).  
13. \#18 6 Klaster & SSOT (setelah modul stabil).  
14. \#17 API Resmi (setelah MoU).  
15. \#19 Hardening & Rilis Produksi.

Setiap modul: Entity/DAO → Manager/Rule → Sync → UI Panel → Integrasi Tab & Rules → Uji HP fisik. Modul lama tetap FROZEN.

### **🧱 Contoh Apa yang Ditambahkan Jika Diperdalam (mis. Modul \#2 Korban Hilang) dan berlakukan pada semua Modul.**

* Field lengkap \+ tipe \+ nullable untuk 3 entity (sudah ada, tapi perlu dikunci: `String`, `Long`, `Double?`, default value, indeks Room).  
* Signature Manager: `laporOrangHilang(...)`, `ubahStatus(...)`, `findCandidates(...)`, `maskName(...)`, `getRingkasanFlow(...)` — lengkap dengan parameter & return.  
* Aturan validasi: nama minimal 2 karakter, tanggal hilang ≤ sekarang, kontak format angka, NIK 16 digit (masked).  
* State machine status: `DICARI → DITEMUKAN_AMAN / DITEMUKAN_MENINGGAL / DICABUT` (transisi ilegal ditolak).  
* Error handling: gagal jaringan → tetap `PENDING_RELAY`, tampilkan toast, tidak crash.  
* Audit log: setiap ubah status catat NIP, timestamp, alasan.  
* Prompt 4 tahap: Entity/DAO → Manager/Sync → UI Panel → Integrasi Tab \+ Firestore Rules.  
* Test case: lapor dari warga → nama tersamar di publik → petugas lihat lengkap → matching kandidat → query reuni → ubah status → relay Firestore → `SENT_CLOUD`.  
* Kriteria selesai (Definition of Done): 0 error kompilasi, lolos uji di HP fisik, tidak mengubah modul Frozen Core, Firestore rules lokal terpasang.

# **📚 BAHAN BACAAN MALAM SIPAGAR KITA**

## **1\. Landasan Regulasi (Mengapa Modul-Modul Ini Ada)**

Setiap modul dalam PRD bukan ide bebas, tapi menjawab amanat aturan:

* UU No. 24/2007 & PP No. 21/2008 — Penyelenggaraan penanggulangan bencana: pra, tanggap, pasca; hak masyarakat; kewajiban pemerintah daerah.  
* Perka BNPB No. 3/2016 — Standar Pusdalops & SKPDB (struktur komando, ICS, penunjukan IC oleh Kepala Daerah).  
* Perka BNPB No. 15/2011 (JITUPASNA) & Peraturan BNPB No. 5/2017 (R3P) — Kaji kebutuhan pasca-bencana; rencana rehabilitasi-rekonstruksi.  
* Perka BNPB No. 1/2012 — Desa Tangguh Bencana (20 indikator ketangguhan).  
* Standar Sphere — rasio jamban (1:20), air bersih (15–20 L/jiwa/hari), layanan kesehatan & WASH pengungsian.  
* UU No. 27/2022 (PDP) — perlindungan data pribadi: NIK, kontak, data kesehatan tidak boleh dipajang sembarangan.  
* UU ITE & PP 71/2019 — dokumen & tanda tangan elektronik.  
* Perpres 95/2018 (SPBE) — tata kelola sistem pemerintahan berbasis elektronik; interoperabilitas data.  
* Peraturan ANRI No. 4 & 5/2021 — kearsipan digital; tata naskah dinas.  
* Permendagri No. 1/2023 — kode wilayah & data kependudukan.  
* UU 43/2009 Kearsipan — arsip negara daerah harus terkelola & aman.

Intinya: SIPAGAR KITA bukan sekadar aplikasi, tapi instrumen kepatuhan regulasi dan alat akuntabilitas pemerintah daerah.

---

## **2\. Alur Siklus Kebencanaan & Posisi Modul**

`text`

`PRA-BENCANA  →  TANGGAP DARURAT  →  TRANSISI  →  PASCA-BENCANA`

`Mitigasi         Komando & Respon    Transisi     Rehabilitasi & Rekonstruksi`

* Pra-bencana: Destana/SPAB, By-Name Warga Rentan, EWS/KRB, Routing Evakuasi, SOP warga, tas siaga.  
* Tanggap darurat: Kaji Cepat, ICS/SKPDB, Status Darurat, Laporan Warga, SOS, Mesh, Posko, Dapur/WASH, Kesehatan, Korban Hilang, Aset/Alat Berat, Logistik FEFO, Donasi.  
* Transisi: perubahan status resmi, perpanjangan SK, penutupan posko, serah terima.  
* Pasca-bencana: DALA/JITUPASNA (Damage vs Loss), Rehab Rumah, R3P, Huntap, BTT/DSP/SPJ.

Setiap modul baru PRD menyambung mata rantai yang belum ada, bukan menggandakan yang sudah ada.

---

## **3\. Konsep Kunci yang Wajib Dipahami**

| Konsep | Arti Sederhana | Contoh di SIPAGAR KITA |
| :---- | :---- | :---- |
| SSOT (Single Source of Truth) | Satu angka harus berasal dari satu sumber | Header "110 Pengungsi" \= sama dengan data Posko, bukan input manual lain |
| Frozen Core | Modul yang sudah lulus uji tidak disentuh | Mesh, Auth, Aset, Notifikasi, OTA, ICS |
| Additive Only | Fitur baru \= file baru, bukan bongkar lama | Tambah file `PoskoKitchenWashPanel.kt`, bukan ubah panel lama |
| Store-and-Forward | Simpan dulu saat offline, kirim saat online | Antrean `PENDING_RELAY` → Firestore → `SENT_CLOUD` |
| RBAC | Hak akses berbasis peran | Manajer/Kalaksa ≠ Operator ≠ TRC ≠ Warga |
| Four-Eyes Principle | Dua orang berbeda untuk keputusan kritis | Sirene: Operator ajukan, Manajer setujui |
| Proof of Work | Bukti kerja tervalidasi | Foto ber-watermark GPS TRC sebelum laporan "Selesai" |
| Audit Trail | Jejak semua aksi kritis | Siapa mengubah status, kapan, NIP |
| Privacy by Design | Privasi melekat di desain | NIK disamarkan, foto KTP tidak disimpan |
| Idempotency | Aksi berulang tidak menggandakan data | Tekan SOS dua kali → satu tiket (dedupe `packetId`) |

---

## **4\. Makna Tiap Kelompok Modul (Naratif)**

### **🏕️ Posko, Kesehatan & Kemanusiaan**

* Dapur Umum & WASH: menjaga martabat pengungsi; mencegah wabah (diare, ISPA) dan kekurangan gizi khusus (MPASI, ibu menyusui, lansia). Angka rasio jamban & liter/jiwa/hari adalah alarm dini krisis sanitasi.  
* Korban Hilang & RFL: menyatukan keluarga; mendukung Basarnas/PMI/DVI; sangat sensitif privasi — publik hanya boleh melihat info tersamar.  
* Huntara & GEDSI/GBV: melindungi perempuan, anak, disabilitas; menyediakan ruang aman; kanal pelaporan GBV yang terlindungi.  
* Evakuasi Ternak: mengurangi penundaan mengungsi; koordinasi lintas Dinas.

### **🏛️ Status Darurat & Keuangan**

* Siklus Status Darurat: legalitas operasi; countdown SK; perpanjangan; transisi ke pemulihan.  
* RKB/BTT/DSP: akuntabilitas anggaran darurat; SPJ; mencegah temuan audit; transparansi serapan.

### **🧱 Pasca-Bencana**

* JITUPASNA (Damage vs Loss): membedakan kerusakan fisik dan kerugian ekonomi; dasar pengajuan rehab-rekon ke BNPB.  
* R3P & Huntap: rencana multi-tahun & multi-dana; pemantauan pembangunan hunian tetap.

### **🏘️ Pra-Bencana Komunitas**

* Destana/SPAB: ketangguhan desa/sekolah (20 indikator, drill berkala, berita acara).  
* By-Name By-Address: data warga rentan pra-bencana untuk prioritas jemput TRC.  
* EWS/KRB & Routing: dari simulasi ke data nyata; rute dinamis menghindari jalan putus.

### **📡 Komunikasi & Lintas Sektor**

* SMS Fallback & Log Radio: jalur komunikasi saat BTS mati; pencatatan radio VHF/HF.  
* Akun Eksternal: OPD/TNI/Polri/Basarnas/PMI bisa menerima disposisi & lapor dua arah (akses terbatas).  
* Multi-Hop Mesh & Drone Relay: memperluas jangkauan mesh lewat relay berantai; soket drone disiapkan.

### **🔗 Interoperabilitas & Arsitektur**

* Ekspor DIBI: data siap kirim ke BNPB tanpa input ulang.  
* Live API resmi: Disdukcapil, BSrE, InaRISK, GEOMIMO — butuh MoU.  
* 6 Klaster Kerja & SSOT: menata navigasi & menyatukan angka.  
* Hardening Produksi: aturan keamanan, backup, App Check, rilis berkelanjutan.

---

## **5\. Glosarium Istilah Penting**

* DALA / JITUPASNA — Data & Informasi Bencana / Kaji Kebutuhan Pasca-Bencana.  
* R3P — Rencana Rehabilitasi & Rekonstruksi Pascabencana.  
* Huntara / Huntap — Hunian Sementara / Hunian Tetap.  
* Destana / KSB / SPAB — Desa Tangguh Bencana / Keluarga Siaga Bencana / Satuan Pendidikan Aman Bencana.  
* GEDSI — Gender Equality, Disability, Social Inclusion.  
* GBV — Gender-Based Violence.  
* WASH — Water, Sanitation, Hygiene.  
* FEFO — First Expired First Out (manajemen stok obat/logistik).  
* RFL — Restoring Family Links (PMI).  
* DVI — Disaster Victim Identification (Polri).  
* BKO / SPMT — Bawah Kendali Operasi / Surat Perintah Melaksanakan Tugas.  
* BTT / DSP — Belanja Tidak Terduga / Dana Siap Pakai.  
* KRB / RPB / RTRW — Kawasan Rawan Bencana / Rencana Penanggulangan Bencana / Rencana Tata Ruang Wilayah.  
* InaRISK / DIBI / InaTEWS — sistem informasi risiko BNPB / basis data bencana / peringatan tsunami BMKG.  
* TE52/TES — Tempat Evakuasi Sementara.

---

## **6\. Pertanyaan Pimpinan yang Mungkin Muncul \+ Jawaban Singkat**

* *"Apakah aplikasi ini menggantikan InaRISK/DIBI?"* → Tidak. SIPAGAR KITA kepingan puzzle daerah: mengisi data garda depan agar selaras dengan sistem nasional.  
* *"Bagaimana bila sinyal mati?"* → Mesh offline, Store-and-Forward, SMS fallback, log radio; data diantrekan lalu relay saat sinyal kembali.  
* *"Bagaimana privasi warga?"* → UU PDP: NIK/kontak disamarkan, foto KTP tidak disimpan, akses detail hanya petugas berwenang, audit trail.  
* *"Apakah datanya bisa untuk BNPB?"* → Ya, lewat ekspor terstandar DIBI dan pemetaan kode wilayah Kemendagri.  
* *"Apakah anggaran darurat bisa dipertanggungjawabkan?"* → RKB/BTT/DSP \+ SPJ \+ audit trail \+ TTE.

---

## **7\. Prinsip Tata Kelola yang Selalu Dipegang**

1. Frozen Core dijaga — modul lulus uji tidak disentuh.  
2. Aturan resmi BNPB/BNPB/SPBE diacu — bukan asumsi.  
3. Dokumentasi & SOP mengikuti setiap modul — bukan hanya kode.

---

### **💡 Catatan Penutup**

Semua modul pada akhirnya bermuara pada satu hal: masyarakat terlindungi, petugas terkoordinasi, negara dapat dipertanggungjawabkan.

