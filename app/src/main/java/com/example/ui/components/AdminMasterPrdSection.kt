package com.example.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.ui.theme.OrangePrimary

data class PrdChecklistItem(
    val id: String,
    val title: String,
    val category: String,
    val note: String,
    val defaultCompleted: Boolean
)

/**
 * Penyimpanan status checklist Master Dokumen & PRD SIPAGAR KITA (khusus Admin)
 * berbasis SharedPreferences dengan baseline sinkron terhadap MASTER_PRD.md,
 * ROADMAP.md, dan PRE_RELEASE_PENDING_CHECKLIST.md.
 */
object AdminPrdChecklistStore {
    private const val PREFS_NAME = "sipagar_admin_prd_checklist"
    private const val KEY_PREFIX = "item_done_"
    private const val KEY_SYNC_SCHEMA_VERSION = "sync_schema_version"
    private const val CURRENT_SYNC_SCHEMA_VERSION = 23

    val defaultItems: List<PrdChecklistItem> = listOf(
        // --- SUDAH SELESAI ---
        PrdChecklistItem(
            id = "prd_bab1_rbac_isolation",
            title = "Fondasi 15 Kecamatan, RBAC 8 Role & Isolasi Mode Warga",
            category = "Bab 1 • Fondasi",
            note = "Skema 15 kecamatan, 8 role (3 tier otoritas), serta penguncian modul internal di balik sesi petugas.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_bab2_ews_24h",
            title = "Cuaca, Maritim, Gempa WRS, Karhutla & Notifikasi 24 Jam",
            category = "Bab 2 • Warga",
            note = "Akses darurat tanpa login dengan triase 4 warna & porsi terpisah Mode Warga vs Mode Petugas.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_bab2_sop_gobag",
            title = "SOP Evakuasi Offline (+ Audio TTS), Kompas & Tas Siaga",
            category = "Bab 2 • Pra-Bencana",
            note = "Panduan gempa/tsunami/banjir/longsor 100% offline, pembaca suara TTS, dan checklist Go-Bag.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_bab3_posko_fefo",
            title = "Manajemen Posko, Logistik FEFO (<10 Kritis) & Validasi Jiwa",
            category = "Bab 3 • Posko",
            note = "Pelacakan kedaluwarsa FEFO, alarm stok kritis <10, validasi kelompok rentan, & anti-duplikasi NIK 16 digit.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_bab4_four_eyes_sirene",
            title = "Sirene Otoritas Berlapis (Four-Eyes Principle)",
            category = "Bab 4 • Komando",
            note = "Pemisahan pembuat draf & pejabat penyetuju (DRAFT -> MENUNGGU PERSETUJUAN -> DIAKTIFKAN).",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_bab5_dala_volunteer",
            title = "Modul DaLA/JITUPASNA Auto-Snapshot, PDF Resmi & Relawan TRC",
            category = "Bab 5 • Pasca-Bencana",
            note = "Tarik snapshot pengungsi Posko, cetak PDF kop 2 logo, serta registrasi & Surat Tugas relawan NIK PK.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_bab6_pin_hardening",
            title = "Anti-Reset PIN Cloud Firestore, R8 Hardening & Audit Login",
            category = "Bab 6 • Keamanan",
            note = "Verifikasi PIN Cloud PBKDF2/SHA-256, proteksi ProGuard v1.3.0, & jejak audit NIP petugas.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_trilogi_kebijakan",
            title = "Trilogi Kebijakan Daerah (KRB 2026–2030, RPB 2025–2029, RTRW 12/2025)",
            category = "v1.3.0 • Kebijakan",
            note = "12 matriks bahaya KRB, 31 strategi & 11 shelter RPB, ketentuan KKPR RTRW, & banner collapsible.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_sandbox_training",
            title = "Mode Latihan Petugas (Sandbox Simulasi) & Peta Jalur Evakuasi",
            category = "Roadmap • Teknis",
            note = "Simulasi terisolasi agar uji lapangan tidak mencemari database operasional warga.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_live_usage_guide",
            title = "Panduan Penggunaan Warga & Petugas Tersinkron Cloud",
            category = "v1.3.0 • Dokumentasi",
            note = "Tersinkron via app_settings/usage_guide + cache offline sehingga bisa diperbarui tanpa update APK.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_trc_proof_of_work",
            title = "Bukti Penanganan Lapangan TRC (Proof of Work) Ber-Watermark GPS & Validasi Keras 'Selesai'",
            category = "v1.3.4 • Operasional TRC",
            note = "Kamera in-app ber-watermark GPS/Waktu/Petugas, sinkronisasi URL foto ke citizen_disaster_reports, & penguncian tombol 'Selesai'.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_sop_5bab_pdf",
            title = "Pemisahan 6 Dokumen Pribadi Developer (TTE ARSITEK SISTEM) vs Naskah Dinas BPBD",
            category = "v1.3.4 • Tata Kelola & Proposal",
            note = "Dokumen Teknis, Keynote, Referensi SOP (${com.example.util.SopOperasionalSipagarPdfExporter.DOCUMENT_NUMBER}), Proposal Kerja Sama Mandiri (${com.example.util.RegionalReplicationNotePdfExporter.DOCUMENT_NUMBER}), Naskah Presentasi, & Working Paper IADI v1.0 memakai TTE ARSITEK SISTEM, terpisah dari TTE Dinas BPBD.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_spt_warga_waybill_pow",
            title = "Dokumentasi Proof of Work Laporan Harian, SPT Respon Cepat Warga & Surat Jalan Distribusi Logistik",
            category = "v1.3.5 • Operasional & Logistik",
            note = "Tampilan ganda Foto GPS Warga + Foto Bukti TRC, Bagian V PDF Laporan Harian, SPT Tindak Lanjut Laporan Warga, & Cetak SPT/Surat Jalan Distribusi Gudang.",
            defaultCompleted = true
        ),

        PrdChecklistItem(
            id = "prd_quiz_simulasi_v146",
            title = "Modul Simulasi & Kuis Kesiapsiagaan Interaktif Masyarakat",
            category = "v1.4.6 • Pra-Bencana & Edukasi",
            note = "Skenario darurat berjenjang & kuis interaktif 100% offline untuk Masyarakat, Pelajar (SPAB), & Perangkat Desa (Destana) di 15 Kecamatan Mukomuko (terhubung dengan modul operasional 20 indikator Destana/KSB/SPAB di Tab 21).",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_dapur_umum_wash",
            title = "Dapur Umum & WASH Posko Standar Sphere / Perka BNPB (Tab 16)",
            category = "v2.1.2 • Tab 16 Komando TRC",
            note = "Room v24 (dapur_umum_logs, wash_posko_daily), input cepat porsi, validasi rasio jamban & liter air/jiwa/hari, deteksi PERLU_BILIK_AMAN, auto-relay Firestore resmi, guard Demo/Sandbox, & aturan produksi terpasang.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_form_rapid_pdf_tte",
            title = "Cetak PDF & TTE QR Ketua TRC BPBD pada Form Kaji Cepat (Rapid)",
            category = "v2.1.1 • Komando TRC & TTE",
            note = "Ekspor PDF A4 bukti pendukung rekomendasi status darurat ke Kepala Daerah dengan penanda tangan TTE QR khusus jabatan Ketua TRC BPBD Kabupaten Mukomuko (SLOT_RIGHT_STANDARD).",
            defaultCompleted = true
        ),

        // --- SUDAH TERPASANG (MODUL LINTAS KLASTER & INFRASTRUKTUR v2.1.0) ---
        PrdChecklistItem(
            id = "prd_roadmap_iot_ews",
            title = "Telemetri Sensor EWS Real-Time & Persisten (AWLR BWS / ARR / Open-Meteo)",
            category = "v2.1.2 • Tab 13 (Room v35)",
            note = "Terpasang via EwsTelemetryManager & EwsAndGeoJsonZonasiPanel (Tab 13): Room v35 (ews_sensors, ews_reading_history), grafik deret waktu Canvas persisten, jembatan TMA nyata BWS Sumatera VII, sync curah hujan Open-Meteo Live, pemisahan DATA SIMULASI vs TELEMETRI NYATA, & aturan Firestore aktif.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_geojson_krb",
            title = "Overlay Poligon Interaktif krb_mukomuko.geojson & Jiwa Terpapar KRB",
            category = "v2.1.2 • Tab 13 (OSMDroid)",
            note = "Terpasang via KrbGeoJsonParser & KrbGeoJsonInteractiveOsmMap (Tab 13): parsing res/raw/krb_mukomuko.geojson + zona RTRW, render poligon & marker sensor di peta OSMDroid, kalkulasi otomatis jiwa terpapar & radius Waspada/Siaga/Awas terhubung Tab 22.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_asset_maintenance",
            title = "Modul Pemeliharaan Aset & Alat Berat BPBD (Perahu Karet, Genset, Chainsaw, Excavator)",
            category = "v2.1.0 • Tab 6 & Tab 14 TRC",
            note = "Terpasang via TrcAssetPanel (Tab 6 Room + QR + GPS) & HeavyEquipmentAndRoutingPanel (Tab 14: inventaris alat berat, jadwal servis, jam mesin, & status operasional).",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_dynamic_routing",
            title = "Routing Evakuasi Dinamis Turn-by-Turn (OSRM) & Blokade Jalan Putus",
            category = "v2.1.2 • Tab 14 (Room v36)",
            note = "Terpasang via DynamicRoutingAndSarManager & HeavyEquipmentAndRoutingPanel (Tab 14): routing OSRM live dengan detour otomatis + fallback estimasi luring, peta OSMDroid, & blokade jalan persisten Room v36.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_mesh_offline",
            title = "Jaringan Komunikasi Offline Antar-TRC (Bluetooth Mesh / Wi-Fi Direct / Nearby Connections)",
            category = "v2.1.0 • Tab 5 Komando TRC",
            note = "Terpasang via TacticalMeshManager & TacticalMeshPanel (Tab 5 Komando TRC): Nearby Connections P2P_CLUSTER, perbaikan izin Wi-Fi Error 8032, antrean Room, & auto-relay Firestore.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_medical_surveillance",
            title = "Surveilans Kesehatan Posko, P3K, Penyakit Menular & Rujukan IGD Otomatis",
            category = "v2.1.0 • Tab 7 TRC & Tab 5 Posko",
            note = "Terpasang via PoskoHealthPanel (Tab 7 Komando TRC & Tab 5 Posko): 4 DAO Room, deteksi dini WASPADA_KLB, kontrol obat P3K FEFO, rujukan IGD WA/Telp, & sync Firestore.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_shelter_realtime",
            title = "Monitoring Real-Time Kapasitas & Fasilitas Shelter (MCK, Air Bersih, Dapur)",
            category = "v2.1.0 • Tab 8 Komando TRC",
            note = "Terpasang via ShelterFacilityEntity/Dao & ShelterFacilityPanel (Tab 8 Komando TRC): pantauan kapasitas pengungsi, alert overcapacity, MCK, air bersih, & dapur umum.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_cluster_rbac",
            title = "Koordinasi Klaster Lintas OPD Internal BPBD (Dinkes, PUPR, Dinsos, TNI/Polri)",
            category = "v2.1.0 • Tab 9 Komando TRC",
            note = "Terpasang via ClusteredOpdCoordinationPanel (Tab 9): penugasan aksi lintas klaster masih dikelola internal petugas BPBD, belum portal akun eksternal 2-arah OPD/TNI/Basarnas.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_rehab_reconstruct",
            title = "Monitoring Progres Rehabilitasi–Rekonstruksi Pasca-DALA & Stimulan Rumah",
            category = "v2.1.0 • Tab 10 Komando TRC",
            note = "Terpasang via RehabilitationProgressEntity/Dao & RehabilitationProgressPanel (Tab 10): progres fisik RB/RS/RR, pencairan dana stimulan, & BAST rumah (belum R3P multi-sektor & Huntap).",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_donation_csr",
            title = "Manajemen Donasi & Bantuan Pihak Ketiga (CSR/Donatur) & Tanda Terima Digital",
            category = "v2.1.0 • Tab 11 & 15 TRC",
            note = "Terpasang via DonationRecordEntity/Dao & DonationManagementPanel (Tab 11 & 15): pembukuan donasi dana/logistik CSR & generator tanda terima digital donatur.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_public_portal",
            title = "Portal Transparansi Publik Terkendali (Agregat Korban & Kerusakan Tanpa PII)",
            category = "v2.1.0 • Tab 12 Komando TRC",
            note = "Terpasang via PublicTransparencySummaryEntity/Dao & PublicTransparencyPortalPanel (Tab 12): agregat korban, kerusakan, & logistik bebas PII sesuai UU PDP.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_scheduled_backup",
            title = "Otomatisasi Backup Terjadwal Mingguan/Bulanan Firestore ke Cloud Storage",
            category = "v2.1.0 • Infrastruktur",
            note = "Terpasang: Cloud Functions terjadwal Mingguan (0 2 * * 0 WIB) & Bulanan (0 3 1 * * WIB) di functions/index.js + WorkManager periodik & panel kontrol Admin Tier 1 ke Cloud Storage.",
            defaultCompleted = true
        ),

        // --- MASTER PRD GAP: BELUM TERPASANG (PRIORITAS JANGKA PENDEK) ---
        PrdChecklistItem(
            id = "pending_gap_missing_person_rfl",
            title = "Pelacakan Korban Hilang, Reuni Keluarga (RFL) & Antemortem DVI",
            category = "v2.1.1 • Tab 17 (RFL & DVI)",
            note = "Terpasang (Tab 17 • Room v26): pencatatan orang hilang/anak terpisah/DVI, batas SAR 7 hari (UU 29/2014 Ps. 34), pencarian keluarga aman UU PDP (masking nama tanpa HP/medis), form Ante-Mortem Merah/Pink (Perkap 12/2011: ≥1 primer / ≥2 sekunder), 8 dasar hukum (UU 1/2018 & PP 7/2019, UU 35/2014, Perban 9/2023), scroll penuh, & aturan Firestore aktif.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "pending_gap_emergency_status_cycle",
            title = "Siklus Waktu Resmi Status Keadaan Darurat (Siaga -> Tanggap -> Transisi)",
            category = "v2.1.1 • Tab 0 (SKPDB)",
            note = "Terpasang (Room v25): countdown H-3/H-1/kedaluwarsa SK, evaluasi SAR 7 hari (PP 21/2008), perpanjangan SK ke-N, katalog 8 regulasi riil (UU 24/2007, PP 21/2008, PP 22/2008, Perka 3/2016, Perban 4/2020, Perban 3/2022, Permendagri 77/2020, 83/2022), audit log append-only & pengayaan PDF SK Bupati.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "pending_gap_btt_dsp_budget",
            title = "Modul Operasional Realisasi Belanja Tidak Terduga (BTT) & DSP BNPB",
            category = "v2.1.1 • Tab 18 (BTT & DSP)",
            note = "Terpasang (Tab 18 • Room v27): RKB & Pagu BTT/DSP/Refocusing DPA, checklist 7 syarat dokumen DSP (Perban BNPB 4/2020), serapan harian Swakelola/Penunjukan Langsung (PerLKPP 6/2024), verifikasi SPJ dengan pemisahan fungsi (Permendagri 77/2020), scroll penuh, dikecualikan dari Laporan Harian Pusdalops, & aturan Firestore aktif.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "pending_gap_huntara_gedsi_gbv",
            title = "Pengelolaan Huntara & Perlindungan Rentan (GEDSI, Disabilitas, GBV, CFS)",
            category = "v2.1.1 • Tab 19 (Huntara & GEDSI)",
            note = "Terpasang (Tab 19 • Room v28): standar ruang Huntara ≥3,5 m²/jiwa (Perka BNPB 3/2023), sekat privasi/ventilasi, akses ramp & CFS (PP 42/2020 & PP 78/2021), inventaris alat bantu disabilitas terpilah ULD-PB (Perka 14/2014 & Perban 9/2023), kanal aman GBV/TPKS anonim dengan RBAC ketat (UU 12/2022 Ps. 68 & UU PDP 27/2022), & aturan Firestore aktif.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "pending_gap_livestock_livelihood",
            title = "Penanganan Aset Mata Pencaharian, Perahu Kerja & Evakuasi Ternak",
            category = "v2.1.1 • Tab 20 (Ternak & Aset)",
            note = "Terpasang (Tab 20 • Room v29): kandang evakuasi ternak & segregasi sehat/sakit serta sanitasi bangkai (Permentan 14/2024, PP 95/2012 Ps. 107, UU 18/2009 jo. 41/2014), aset perahu/sawah/alsintan + status AUTP/AUTS/Asuransi Nelayan (UU 19/2013, Permentan 40/2015, UU 7/2016, Permen KP 12/2014 & 18/2016), log distribusi pakan/veteriner lintas Dinas, & aturan Firestore aktif.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_kalaksa_sla",
            title = "SLA & Akuntabilitas Kalaksa (25 Menit) & Tanggapan Wajib",
            category = "v2.1.2 • Akuntabilitas Kalaksa",
            note = "Terpasang (Room v39): SLA 25 menit (1.500.000 ms) sejak receivedByOfficerAt hingga sptIssuedAt, WorkManager periodik 15m + one-time 25m, AlertDialog wajib Kalaksa/Manajer (RBAC ketat, min. 10 karakter, non-dismissible), Card Umpan Balik Warga (SharedPreferences Toast), & aturan Firestore rules ter-deploy.",
            defaultCompleted = true
        ),

        // --- MASTER PRD GAP: BELUM TERPASANG (PRIORITAS JANGKA MENENGAH) ---
        PrdChecklistItem(
            id = "pending_gap_destana_spab_ops",
            title = "Manajemen Operasional Destana (20 Indikator Perka 1/2012), KSB & SPAB",
            category = "v2.1.2 • Tab 21 (Destana/KSB/SPAB)",
            note = "Terpasang (Tab 21 • Room v30): 20 indikator resmi Perka BNPB 1/2012 (Pratama 20–35, Madya 36–50, Utama 51–60), SNI 8357:2017, KSB/Lumbung Sosial (Permensos 128/2011), SPAB 3 Pilar (Permendikbud 33/2019), jadwal & BA gladi evakuasi, koneksi Laporan Harian Pusdalops & aturan Firestore aktif.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "pending_gap_vulnerable_evac_priority",
            title = "Daftar Prioritas Evakuasi Warga Rentan Pra-Bencana (By-Name By-Address)",
            category = "v2.1.2 • Tab 22 (Evakuasi Rentan)",
            note = "Terpasang (Tab 22 • Room v31): skoring prioritas otomatis P1/P2/P3 (Merah/Oranye/Kuning), masking bawaan UU PDP No. 27/2022 + persetujuan wajib, 8 dasar hukum resmi, rekap agregat non-PII otomatis ke Laporan Harian Pusdalops, & aturan Firestore aktif.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "pending_gap_ews_realtime_geojson_pop",
            title = "Telemetri Sensor EWS Real-Time (AWLR/ARR) & Overlay Interaktif krb_mukomuko.geojson",
            category = "v2.1.2 • Tab 13 (Room v35)",
            note = "Terpasang (Tab 13 • Room v35): grafik muka air/curah hujan persisten (ews_reading_history), jembatan TMA nyata BWS (TmaMonitoringRepository) + sync Open-Meteo Live, peta poligon interaktif krb_mukomuko.geojson (OSMDroid), kalkulasi jiwa terpapar & radius siaga non-PII, serta aturan Firestore aktif.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "pending_gap_dynamic_osrm_sar_grid",
            title = "Routing Evakuasi Dinamis Turn-by-Turn (OSRM) & Peta Sektor/Grid SAR Gabungan",
            category = "v2.1.2 • Tab 14 (Room v36)",
            note = "Terpasang (Tab 14 • Room v36): kalkulasi rute OSRM turn-by-turn dengan detour otomatis menghindari blokade aktif + fallback estimasi luring, laporan blokade jalan persisten (road_block_reports), peta sektor/grid SAR gabungan (sar_search_grids), laporan non-PII, & aturan Firestore aktif.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "pending_gap_closure_sweep_v37",
            title = "Penutupan Celah Lintas Modul (Room v37, Cache Luring, Badge Klaster & Hardening Rilis)",
            category = "v2.1.2 • Room v37",
            note = "Terpasang: family_reunion_queries & findCandidates advisory (RFL), krb_zone_cache (EWS/KRB), evacuation_route_cache + badge CACHE LURING (OSRM), nikMasked (Evakuasi Rentan), beritaAcaraPhotoUri (Destana), PERLU_PERPANJANGAN & isModulAktif advisory (Siklus Status), agregat anonim BTT/DSP di Transparansi Publik, badge live 6 klaster, serta guard BuildConfig.DEBUG pada allowMainThreadQueries().",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "pending_gap_external_cluster_portal",
            title = "Portal / Akun Eksternal 2-Arah Lintas OPD, TNI/Polri, Basarnas & PMI",
            category = "v2.1.2 • Tab 26 (Room v38)",
            note = "Terpasang (Tab 26 • Room v38): akun eksternal least-privilege dengan approval Manajer/Kalaksa, disposisi tugas 2-arah terhubung Tab 9, log BKO/SPMT masked, ringkasan non-PII, & aturan Firestore aktif.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "pending_gap_multihop_drone_relay",
            title = "Multi-Hop Mesh Relay (TTL, seenBy, Dedupe) & Soket Drone Relay",
            category = "v2.1.2 • Tab 27 (Room v38)",
            note = "Terpasang (Tab 27 • Room v38): wrapper additive TacticalMeshRelay.kt tanpa menyentuh Mesh frozen core, aturan TTL & seenBy anti-loop, dedupe packetId, prioritas SOS, kontrak JSON soket drone standby, & aturan Firestore aktif.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "mesh_chat_trc_mvp",
            title = "Mesh Chat TRC MVP (Channel GENERAL, Multi-Hop Offline & Auto-Sync Cloud)",
            category = "Terpasang • Tab 5 Mesh (Room v43)",
            note = "Terpasang (Tab 5 → tab Chat • Room v43): MeshChatPanel bergaya WA Tactical Dark HUD, tabel lokal mesh_chat_messages (MIGRATION_42_43), multi-hop maks 5 hop + dedupe seenBy, fitur balas/salin teks, badge unread (SharedPreferences), Audit Trail (MESH_CHAT_SEND/OPEN/RECEIVED), cleanup otomatis 30 hari di Application.onCreate, & aturan lokal firestore.rules mesh_chat_messages (siap deploy).",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "pending_sms_fallback",
            title = "Mode Offline SMS Fallback Saat Jaringan Data Seluler Lumpuh Total",
            category = "Belum Terpasang • Jangka Menengah",
            note = "Kompresi dan pengiriman SOS/laporan darurat via jalur SMS gateway Pusdalops BPBD ketika BTS internet padam.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "pending_gap_vhf_radio_log",
            title = "Buku Log Lalu Lintas Radio Komunikasi Darurat (VHF/HF BPBD–RAPI–ORARI)",
            category = "Belum Terpasang • Jangka Menengah",
            note = "Pencatatan komunikasi radio antarkecamatan saat blackout: call sign, frekuensi/repeater, jam kontak, dan isi berita lapangan.",
            defaultCompleted = false
        ),

        // --- MASTER PRD GAP: BELUM TERPASANG (PRIORITAS JANGKA PANJANG & INTEROPERABILITAS) ---
        PrdChecklistItem(
            id = "pending_gap_jitupasna_5_sector",
            title = "JITUPASNA Lengkap 5 Sektor & Pemisahan Damage vs Loss (Perka BNPB 15/2011)",
            category = "v2.1.2 • Tab 24 (JITUPASNA)",
            note = "Terpasang (Tab 24 • Room v33): pemisahan ketat Kerusakan Fisik (Damage) vs Kerugian Ekonomi (Loss) lintas 5 sektor resmi Perka BNPB 15/2011, jembatan baseline SSOT DALA, mesin status verifikasi DALA -> R3P, ekspor BNPB/CSV, agregasi non-PII Pusdalops, & aturan Firestore aktif.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "pending_gap_r3p_huntap_relocation",
            title = "Penyusunan Dokumen R3P Multi-Pendanaan (Perban 5/2017) & Pemantauan Huntap",
            category = "v2.1.2 • Tab 25 (R3P & Huntap)",
            note = "Terpasang (Tab 25 • Room v34): matriks R3P multi-tahun & 5 sumber pendanaan (APBD/APBN Hibah RR/K-L/CSR/APBDes), jembatan impor langsung JITUPASNA terverifikasi (Perka 15/2011), alur validasi berjenjang (Usulan -> Tervalidasi R3P -> Pelaksanaan -> BAST), pemantauan Hunian Tetap/relokasi KRB-aman RTRW 12/2025 + PSU, agregasi non-PII Pusdalops, & aturan Firestore aktif.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "pending_gap_dibi_satudata_export",
            title = "Ekspor Otomatis Terstandar ke DIBI BNPB & Satu Data Kebencanaan",
            category = "v2.1.2 • Tab 28 (Room v38)",
            note = "Terpasang (Tab 28 • Room v38): ekspor JSON/CSV/XML terpetakan kode Kemendagri 17.06 (15 kec. Mukomuko) & taksonomi DIBI BNPB langsung dari SSOT non-PII lengkap dengan checksum SHA-256 & log audit append-only Firestore.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_geomimo_api",
            title = "Live API Resmi BRIN GEOMIMO & InaRISK BNPB (Menggantikan Simulasi)",
            category = "Belum Terpasang • Jangka Panjang",
            note = "Koneksi dinamis indeks risiko nasional InaRISK dan prediksi sebaran asap/hotspot GEOMIMO BRIN setelah MoU & endpoint tersedia.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "prd_roadmap_dukcapil_api",
            title = "Integrasi API PKS Disdukcapil (Validasi Langsung Database Kependudukan)",
            category = "Belum Terpasang • Jangka Panjang",
            note = "Koneksi real-time Kependudukan Kemendagri untuk verifikasi NIK/KK otomatis (saat ini verifikasi memakai OCR e-KTP + digit wilayah offline).",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "prd_roadmap_bsre_tte",
            title = "Integrasi TTE Resmi Tersertifikasi BSrE BSSN",
            category = "Belum Terpasang • Jangka Panjang",
            note = "Peningkatan TTE QR internal aplikasi menjadi TTE bersertifikat elektronik resmi BSrE BSSN untuk kekuatan hukum nasional.",
            defaultCompleted = false
        ),

        // --- PRA-RILIS GOOGLE PLAY STORE (PRE_RELEASE_PENDING_CHECKLIST.md) ---
        PrdChecklistItem(
            id = "pending_play_appid_branding",
            title = "Atribusi Resmi Instansi & Penggantian applicationId Final BPBD",
            category = "Pra-Play Store #1 & #3",
            note = "Penetapan applicationId permanen instansi (.go.id/bpbd) & profil resmi BPBD sebelum rilis Play Store.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "pending_in_app_update_migration",
            title = "Migrasi ke Google Play In-App Updates & Nonaktifkan Panduan Sideload",
            category = "Pra-Play Store #2",
            note = "Ganti AppUpdater APK eksternal ke Play Core In-App Updates agar lolos kebijakan Device & Network Abuse.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "pending_play_console_admin",
            title = "Kelengkapan Play Console: Surat Tugas, URL Privasi .go.id, Data Safety & Akun Uji",
            category = "Pra-Play Store #4 & #5",
            note = "Unggah verifikasi aplikasi pemerintah, publikasikan URL Kebijakan Privasi UU PDP web .go.id, & siapkan akun demo reviewer.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "pending_twotier_decision_rules",
            title = "Keputusan 1-APK vs 2-APK & Finalisasi Play Console",
            category = "Pra-Play Store #6",
            note = "Aturan keamanan firestore.rules produksi sudah diterapkan (deploy); menunggu keputusan resmi pimpinan BPBD untuk arsitektur 1-APK vs 2-APK di Play Store.",
            defaultCompleted = false
        ),

        // --- TEMUAN AUDIT INTEGRASI & KONEKTIVITAS SISTEM (v2.2.0) ---
        // (Prefix id 'audit_' ditampilkan terpisah pada Tab 3: Temuan Audit)
        PrdChecklistItem(
            id = "audit_fcm_service_unified",
            title = "Penyatuan Layanan FCM di AndroidManifest (Hapus Duplikat OfficerFcmMessagingService)",
            category = "Temuan Audit • Selesai (FCM)",
            note = "Selesai v2.2.0: SipagarFcmService menjadi satu-satunya listener MESSAGING_EVENT sambil tetap mendelegasikan alur legacy (IC Command, Triase, Sync Latar Belakang, Laporan Warga).",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "audit_fcm_bootstrap_startup",
            title = "Pemanggilan FcmTokenManager.bootstrapOnAppStart di SipagarApplication",
            category = "Temuan Audit • Selesai (FCM)",
            note = "Selesai v2.2.0: Registrasi kanal, token FCM, dan auto-retry jaringan offline kini aktif sejak proses aplikasi dimulai tanpa menunggu login ulang.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "audit_fcm_gbv_collection_sync",
            title = "Sinkronisasi Koleksi gbv_protection_reports pada Trigger sendGbvDaruratNotification",
            category = "Temuan Audit • Selesai (FCM)",
            note = "Selesai v2.2.0: Trigger Cloud Functions diselaraskan dari gbv_reports ke gbv_protection_reports dan membaca field asli (category, immediateSafetyAction, incidentSummary, caseStatus, isMinorUnder18).",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "audit_fcm_deeplink_and_tester",
            title = "Consumer Deep Link FCM di UI & Dialog Diagnostik/Uji FCM Panel Petugas",
            category = "Temuan Audit • Selesai (FCM)",
            note = "Selesai v2.2.0: FcmDeepLinkRouter.pendingTarget diamati di MainActivity (tab Peringatan Dini diperbaiki ke Tab 5 & key EXTRA_NAVIGATE_TAB diselaraskan), plus dialog diagnostik pada badge FCM.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "audit_sos_alerts_unwired",
            title = "Trigger sendSosNotification & Koleksi sos_alerts Belum Ada Penulis Aplikasi & Aturan Rules",
            category = "Temuan Audit • Koordinasi",
            note = "Belum ada tombol/writer sos_alerts di sisi aplikasi dan belum ada rule sos_alerts di firestore.rules. Sengaja ditunda menunggu koordinasi pimpinan BPBD terkait risiko alarm palsu & edukasi publik.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "audit_functions_not_deployed",
            title = "Cloud Functions (functions/) & File .firebaserc Belum Di-deploy ke Proyek jazzakallah",
            category = "Temuan Audit • Deploy Server",
            note = "Seluruh 8 trigger FCM (termasuk sendTestFcmNotification & sendGbvDaruratNotification) serta triggerScheduledFirestoreBackup perlu 'firebase deploy --only functions --project jazzakallah' (paket Blaze).",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "audit_send_peringatan_dini_unwired",
            title = "Cloud Function sendPeringatanDiniNotification Belum Dihubungkan ke Tombol UI / EWS",
            category = "Temuan Audit • Belum Dipanggil",
            note = "Fungsi onCall sudah tersedia di functions/fcm_notifications.js, tetapi belum ada tombol Admin/Kalaksa atau pemicu EWS di aplikasi yang memanggilnya.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "audit_play_integrity_endpoints_unused",
            title = "Endpoint Play Integrity generateIntegrityNonce & verifyIntegrityToken Belum Dipanggil Android",
            category = "Temuan Audit • Belum Dipanggil (Region Diselaraskan)",
            note = "Region generateIntegrityNonce & verifyIntegrityToken di functions/index.js sudah diselaraskan ke asia-southeast2. Android (PlayIntegritySecurityManager.kt) tetap memakai fallback sesi lokal sampai Cloud Functions di-deploy.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "audit_fcm_logout_login_gap",
            title = "Sinkronisasi Token FCM Belum Merata di Jalur OfficerAuthManager Login/Logout",
            category = "Temuan Audit • Baru Dipicu Sebagian",
            note = "deactivateTokensForLogoutAsync & registerCurrentTokenAsync saat ini hanya dipanggil lewat SessionManager. Perlu diverifikasi & disamakan di seluruh jalur login/logout termasuk logoutAdmin().",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "audit_backup_collections_incomplete",
            title = "Daftar SIPAGAR_BACKUP_COLLECTIONS di Cloud Functions Baru Mencakup 23 dari 75 Koleksi",
            category = "Temuan Audit • Selesai (Backup Firestore)",
            note = "Selesai v2.2.0: SIPAGAR_BACKUP_COLLECTIONS di functions/index.js kini mencakup seluruh 75 koleksi firestore.rules, dan BACKUP_COLLECTIONS di ScheduledFirestoreBackupManager.kt sudah diselaraskan ke 69 koleksi operasional.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "audit_sync_managers_panel_only",
            title = "±16 observeConnectivityAndSync() Modul Operasional Baru Dipicu Saat Panel Dibuka",
            category = "Temuan Audit • Sengaja Panel-Scoped",
            note = "Antrean PENDING_RELAY 16 modul petugas sengaja diaktifkan saat panel masing-masing dibuka agar mode Warga tidak membuka 16 database Room / listener tambahan sebelum petugas login.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "audit_duplicate_shift_notif_helper",
            title = "Duplikat util/ShiftNotificationHelper.kt Tidak Terpakai & Salah Tujuan Tab (Tab 4)",
            category = "Temuan Audit • Selesai (Hapus Duplikat)",
            note = "Selesai v2.2.0: File duplikat tidak terpakai util/ShiftNotificationHelper.kt (yang salah mengarahkan ke Tab 4) sudah dihapus. Seluruh alur kini terpusat di data/shift/ShiftNotificationHelper.kt.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "audit_notif_report_mail_id_dropped",
            title = "Extra extra_open_report_id & EXTRA_OPEN_EOFFICE_MAIL_ID Belum Diteruskan ke Detail Item",
            category = "Temuan Audit • Selesai (Deep-Link Detail)",
            note = "Selesai v2.2.0: extra_open_report_id kini diteruskan ke OfficerDashboardState (reset filter, pilih tab aktif/arsip, pin peta, & fokus ID) dan EXTRA_OPEN_EOFFICE_MAIL_ID otomatis membuka EOfficeSecretariatScreen beserta dialog detail surat terkait.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "audit_prd_version_doc_drift",
            title = "Inkonsistensi Teks Versi & Jumlah Dokumen di Ringkasan PRD Admin",
            category = "Temuan Audit • Selesai (Sinkron Dokumen)",
            note = "Selesai v2.2.0: Ringkasan PRD Admin diperbarui ke v2.2.0 / Tab 0–29 / Room v48, SOP DeveloperInfoCard diperbarui ke Room v48, dan checklist diselaraskan ke 6 Dokumen Pribadi Developer (termasuk Working Paper IADI v1.0).",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "audit_functions_gen1_gen2_mixed",
            title = "Campuran API Cloud Functions Gen 1 (index.js) dan Gen 2 (fcm_notifications.js)",
            category = "Temuan Audit • Teknis Server",
            note = "functions/index.js memakai Gen 1 (functions.pubsub / https.onCall) sementara fcm_notifications.js memakai Gen 2 (firebase-functions/v2). Masih berjalan di Node 20, tetapi perlu diseragamkan agar deploy & konfigurasi IAM lebih rapi.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "audit_trc_assets_missing_rules",
            title = "Koleksi trc_assets & trc_asset_logs Belum Punya Aturan di firestore.rules (KRITIS)",
            category = "Temuan Audit • Selesai (Aset TRC)",
            note = "Selesai v2.2.0: Aturan keamanan trc_assets & trc_asset_logs (Section 45) sudah ditambahkan ke firestore.rules dan di-deploy ke produksi (akses baca/tulis khusus petugas BPBD, hapus khusus Admin; dilengkapi helper bersama agar ukuran terkompilasi tetap di bawah batas 256 KB).",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "audit_duplicate_jitupasna_modules",
            title = "Dua Modul JITUPASNA Aktif Bersamaan (Tab 24 vs Tab 29) dengan Tabel & Koleksi Berbeda",
            category = "Temuan Audit • Duplikat Modul (Menunggu Keputusan)",
            note = "Tab 24 (JitupasnaFiveSectorPanel) memakai jitupasna_damage_records/loss_records, sedangkan Tab 29 (JitupasnaPanel) memakai jitupasna_damage/loss. Keduanya sengaja dipertahankan agar data eksisting aman sampai pimpinan menentukan satu sumber kebenaran.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "audit_siren_dedup_unused",
            title = "SirenDeduplicationManager.kt Sudah Dibuat Tetapi Belum Dipanggil",
            category = "Temuan Audit • Sirene (Teruji Unit Test)",
            note = "Logika deduplikasi ID alert, TTL, dan cooldown anti-spam sirene sudah teruji di SirenDeduplicationAndValidationTest.kt dan siap dihubungkan saat jalur pemicu sirene otomatis diaktifkan (kontrol manual Four-Eyes tetap aktif).",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "audit_orphan_ai_and_weather_ui",
            title = "Komponen UI AirQualityAndUvCard, GeminiWeatherSection & GeminiDirectApiClient Tidak Terpakai",
            category = "Temuan Audit • Selesai (Disambungkan / Dibersihkan)",
            note = "Selesai v2.2.0: AirQualityAndUvCard disambungkan kembali ke Tab 4 Prakiraan Cuaca (ketuk untuk membuka detail Tab 11); file tidak terpakai GeminiWeatherSection.kt & GeminiDirectApiClient.kt sudah dihapus.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "audit_unused_legacy_classes",
            title = "File Legacy & Utilitas Belum Terhubung (FormLaporanHarianActivity, EwsSensorRepository, LanguageManager, dll.)",
            category = "Temuan Audit • Selesai (Pembersihan Legacy)",
            note = "Selesai v2.2.0: File mati CitizenReportCloudSyncService, EwsSensorRepository, LaporanHarianRepository, & LanguageManager sudah dihapus. FormLaporanHarianActivity sengaja dipertahankan karena aktif diuji oleh CitizenModeIsolationAndModuleGatingTest.kt.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "audit_fallback_destructive_migration",
            title = "Pemeriksaan fallbackToDestructiveMigration di AppDatabase.kt (Aman untuk Produksi)",
            category = "Temuan Audit • Selesai (Debug-Only)",
            note = "Selesai diverifikasi v2.2.0: fallbackToDestructiveMigration(true), fallbackToDestructiveMigrationOnDowngrade(true), dan allowMainThreadQueries() sudah terkunci di dalam blok if (BuildConfig.DEBUG) sehingga build Release produksi aman dengan 34 migrasi (9→48).",
            defaultCompleted = true
        )
    )

    fun loadCompletionMap(context: Context): Map<String, Boolean> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val storedVersion = prefs.getInt(KEY_SYNC_SCHEMA_VERSION, 1)
        if (storedVersion < CURRENT_SYNC_SCHEMA_VERSION) {
            val editor = prefs.edit()
            defaultItems.forEach { item ->
                if (item.defaultCompleted) {
                    editor.putBoolean("$KEY_PREFIX${item.id}", true)
                }
            }
            editor.putInt(KEY_SYNC_SCHEMA_VERSION, CURRENT_SYNC_SCHEMA_VERSION)
            editor.apply()
        }
        return defaultItems.associate { item ->
            item.id to prefs.getBoolean("$KEY_PREFIX${item.id}", item.defaultCompleted)
        }
    }

    fun saveCompletion(context: Context, id: String, completed: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("$KEY_PREFIX$id", completed)
            .apply()
    }

    fun resetDefaults(context: Context): Map<String, Boolean> {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .putInt(KEY_SYNC_SCHEMA_VERSION, CURRENT_SYNC_SCHEMA_VERSION)
            .apply()
        return defaultItems.associate { it.id to it.defaultCompleted }
    }
}

private enum class ChecklistFilter {
    ALL,
    COMPLETED,
    PENDING
}

/**
 * Panel khusus Administrator di Informasi Pengembang Aplikasi:
 * Menampilkan Master Dokumen & PRD Ringkas SIPAGAR KITA serta Checklist Status Selesai / Belum Selesai.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminMasterPrdSection(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isExpanded by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = PRD Ringkas, 1 = Checklist, 2 = Temuan Audit
    var selectedFilter by remember { mutableStateOf(ChecklistFilter.ALL) }
    var selectedAuditFilter by remember { mutableStateOf(ChecklistFilter.ALL) }
    var completionMap by remember { mutableStateOf(AdminPrdChecklistStore.loadCompletionMap(context)) }

    val prdItems = remember { AdminPrdChecklistStore.defaultItems.filterNot { it.id.startsWith("audit_") } }
    val auditItems = remember { AdminPrdChecklistStore.defaultItems.filter { it.id.startsWith("audit_") } }

    val completedCount = prdItems.count { completionMap[it.id] == true }
    val pendingCount = prdItems.size - completedCount
    val auditCompletedCount = auditItems.count { completionMap[it.id] == true }
    val auditPendingCount = auditItems.size - auditCompletedCount

    val filteredItems = remember(completionMap, selectedFilter) {
        prdItems.filter { item ->
            val isDone = completionMap[item.id] == true
            when (selectedFilter) {
                ChecklistFilter.ALL -> true
                ChecklistFilter.COMPLETED -> isDone
                ChecklistFilter.PENDING -> !isDone
            }
        }
    }

    val filteredAuditItems = remember(completionMap, selectedAuditFilter) {
        auditItems.filter { item ->
            val isDone = completionMap[item.id] == true
            when (selectedAuditFilter) {
                ChecklistFilter.ALL -> true
                ChecklistFilter.COMPLETED -> isDone
                ChecklistFilter.PENDING -> !isDone
            }
        }
    }

    val greenBg = Color(0xFF16A34A).copy(alpha = if (isDark) 0.24f else 0.13f)
    val greenText = if (isDark) Color(0xFF86EFAC) else Color(0xFF15803D)
    val pendingBg = OrangePrimary.copy(alpha = if (isDark) 0.24f else 0.13f)
    val pendingText = if (isDark) Color(0xFFFDBA74) else Color(0xFFC2410C)
    val auditBg = if (auditPendingCount > 0) {
        Color(0xFFDC2626).copy(alpha = if (isDark) 0.24f else 0.12f)
    } else {
        greenBg
    }
    val auditText = if (auditPendingCount > 0) {
        if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
    } else {
        greenText
    }

    Surface(
        color = if (isDark) Color(0xFF11211E) else Color(0xFFF0FDF9),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.2.dp,
            if (isDark) Color(0xFF235347) else Color(0xFF99F6E4)
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .testTag("developer_master_prd_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header Expand/Collapse
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { isExpanded = !isExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.FactCheck,
                        contentDescription = null,
                        tint = if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Master Dokumen & PRD Ringkas SIPAGAR KITA (Khusus Admin)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) Color(0xFF99F6E4) else Color(0xFF115E59)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PrdStatusBadge(
                                text = "$completedCount Selesai",
                                backgroundColor = greenBg,
                                textColor = greenText
                            )
                            PrdStatusBadge(
                                text = "$pendingCount Belum Selesai",
                                backgroundColor = pendingBg,
                                textColor = pendingText
                            )
                            PrdStatusBadge(
                                text = if (auditPendingCount > 0) "$auditPendingCount Temuan Audit" else "Audit Beres",
                                backgroundColor = auditBg,
                                textColor = auditText
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) "Tutup" else "Buka",
                    tint = if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E),
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Tab Switcher: PRD Ringkas vs Checklist Status vs Temuan Audit
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = if (selectedTab == 0) Color(0xFF0F766E) else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selectedTab == 0) Color(0xFF0F766E) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedTab = 0 }
                                .testTag("tab_admin_prd_summary")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                                Text(
                                    text = "1. PRD Ringkas",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedTab == 0) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            color = if (selectedTab == 1) Color(0xFF0F766E) else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selectedTab == 1) Color(0xFF0F766E) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedTab = 1 }
                                .testTag("tab_admin_prd_checklist")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                                Text(
                                    text = "2. Checklist",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedTab == 1) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            color = if (selectedTab == 2) Color(0xFFB91C1C) else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selectedTab == 2) Color(0xFFB91C1C) else Color(0xFFDC2626).copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedTab = 2 }
                                .testTag("tab_admin_prd_audit")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
                                Text(
                                    text = "3. Temuan Audit",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedTab == 2) Color.White else if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (selectedTab == 0) {
                        PrdSummaryBlock(
                            title = "Identitas & Arsitektur Sistem (v${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE})",
                            body = "• Pengampu: Pusdalops-PB BPBD Kabupaten Mukomuko (15 Kecamatan).\n" +
                                "• Arsitektur Two-Tier: Memisahkan Portal Warga (tanpa login) & Konsol Petugas (8-Role RBAC, 3 Tier otoritas).\n" +
                                "• Offline-First & Anti-Data Ganda: Room SQLite (v25, 6 Klaster Komando TRC Tab 0–16) + sinkron Cloud Firestore dengan validasi Scan Cepat e-KTP NIK 16-digit terkunci.",
                            isDark = isDark
                        )
                        PrdSummaryBlock(
                            title = "Pilar 1 — Aplikasi Warga (Pra-Bencana & Darurat Terpasang)",
                            body = "• Pemantauan Cuaca, Kualitas Udara, Maritim, Gempa WRS-BMKG & Hotspot Karhutla 24 jam tanpa login.\n" +
                                "• Aksi Cepat Tanggap Darurat: Lapor Kejadian Bencana (GPS & foto offline-first) & panggilan cepat Pusdalops 117/112.\n" +
                                "• SOP Evakuasi Mandiri 100% Offline (Gempa, Tsunami 20-20-20, Banjir, Longsor + Audio TTS & Sirine Wail/Yelp), Tas Siaga Bencana, Kompas, Peta 11 Shelter & Kuis Simulasi Kesiapsiagaan 15 Kecamatan.",
                            isDark = isDark
                        )
                        PrdSummaryBlock(
                            title = "Pilar 2 — Aplikasi Petugas, Lintas Modul & Ketangguhan v2.2.1 (Terpasang Tab 0–29 • Room v48)",
                            body = "• Manajemen Posko & Logistik FEFO (<10 kritis, wajib scan e-KTP 170601–170615, distribusi darurat multi-komoditas + 11 satuan cepat), SKPDB (Perka BNPB 3/2016), Cetak PDF & TTE QR Form Rapid khusus Ketua TRC BPBD Kabupaten Mukomuko, serta Siklus Waktu Status Keadaan Darurat (Room v48).\n" +
                                "• Lintas Modul Komando TRC (6 Klaster Induk, Tab 5–29): Mesh Offline TRC (Fix Error 8032) & Mesh Chat TRC MVP (tab Chat • Room v43: multi-hop maks 5 hop, balas/salin, badge unread, audit log & retensi 30 hari), Aset TRC QR/GPS, Kesehatan Posko (WASPADA_KLB & rujukan IGD), Kapasitas Shelter, Klaster OPD, Rehabilitasi Rumah, Donasi CSR ber-Kwitansi TTE QR Petugas Login, Portal Transparansi Non-PII, Telemetri EWS Persisten + Grafik AWLR/ARR + Overlay Poligon Interaktif krb_mukomuko.geojson (Tab 13), Routing Evakuasi OSRM Dinamis + Blokade Jalan + Grid SAR Gabungan & Alat Berat (Tab 14), Distribusi, Dapur Umum & WASH Sphere (Tab 16), RFL/PHK & DVI (Tab 17), BTT & DSP (Tab 18 • dikecualikan dari Laporan Harian), Huntara/GEDSI/GBV/CFS (Tab 19), Evakuasi Ternak & Aset Kerja (Tab 20), Destana 20 Indikator/KSB/SPAB (Tab 21), Daftar Prioritas Evakuasi Warga Rentan Pra-Bencana bermasking UU PDP 27/2022 (Tab 22), JITUPASNA 5 Sektor Penuh Damage vs Loss Perka BNPB 15/2011 & Jembatan SSOT DALA (Tab 24), Dokumen R3P Multi-Pendanaan Perban BNPB 5/2017 & Pemantauan Huntap Relokasi KRB (Tab 25), serta Shift Pusdalops, FieldDoc (akses foto tersinkron operator piket), & JITUPASNA Lanjutan (Tab 26–29).\n" +
                                "• Koneksi Otomatis Laporan Harian Pusdalops (CrossModuleOpsAggregator non-PII), E-Office/TTE QR, Trilogi Kebijakan (KRB/RPB/RTRW), Diagnostik & Uji Push FCM via Supabase Edge Function (fcm-push), Backup Terjadwal Firestore ke Cloud Storage (75 koleksi), & aturan Firestore produksi aktif.",
                            isDark = isDark
                        )
                        PrdSummaryBlock(
                            title = "Master PRD — Status Khusus Kebijakan Pimpinan (Ditunda)",
                            body = "• SLA Keterlambatan Tindak Lanjut Kalaksa (1 Jam) & Alasan Wajib SPT: ditahan sementara menunggu izin resmi Bupati Mukomuko (catatan: Siklus Waktu Resmi Status Keadaan Darurat sudah terpasang & tersinkron di Room v48).",
                            isDark = isDark
                        )
                        PrdSummaryBlock(
                            title = "Master PRD Gap — Prioritas Jangka Menengah (Integrasi Nyata & Blackout)",
                            body = "• Terpasang Terbaru: v2.2.1 / Build 36 / Room v48 (Uji Push FCM Supabase Edge, Distribusi Darurat Multi-Komoditas + 6 Satuan Baru, Tarik Foto Lapangan Operator Piket, & Cetak SPT/Surat Jalan selalu tampil).\n" +
                                "• Masih Dalam Antrean: Portal/Akun Eksternal 2-Arah OPD/TNI/Polri/Basarnas/PMI (BKO/SPMT), Mode Offline SMS Fallback, & Buku Log Radio VHF/HF BPBD–RAPI–ORARI.",
                            isDark = isDark
                        )
                        PrdSummaryBlock(
                            title = "Master PRD Gap — Prioritas Jangka Panjang & Pra-Play Store",
                            body = "• Pasca-Bencana Lanjutan: JITUPASNA 5 Sektor Damage vs Loss (Tab 24 • Room v33) & Dokumen R3P Multi-Pendanaan + Pemantauan Huntap Relokasi KRB (Tab 25 • Room v34) sudah terpasang.\n" +
                                "• Interoperabilitas & API Resmi: Ekspor otomatis DIBI BNPB & Satu Data (kode Kemendagri/XML/JSON) serta koneksi live PKS Disdukcapil, TTE tersertifikasi BSrE BSSN, & Live API InaRISK/BRIN GEOMIMO.\n" +
                                "• Pra-Rilis Play Console: Atribusi resmi instansi, applicationId permanen, Google Play In-App Updates, URL Privasi .go.id + Data Safety, & Akun Uji App Access.",
                            isDark = isDark
                        )
                    } else {
                        val isAuditTab = selectedTab == 2
                        val tabItems = if (isAuditTab) auditItems else prdItems
                        val tabDoneCount = if (isAuditTab) auditCompletedCount else completedCount
                        val tabPendingCount = if (isAuditTab) auditPendingCount else pendingCount
                        val activeFilter = if (isAuditTab) selectedAuditFilter else selectedFilter
                        val activeFilteredList = if (isAuditTab) filteredAuditItems else filteredItems

                        // Filter Bar + Reset
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            PrdFilterPill(
                                label = "Semua (${tabItems.size})",
                                selected = activeFilter == ChecklistFilter.ALL,
                                onClick = {
                                    if (isAuditTab) selectedAuditFilter = ChecklistFilter.ALL
                                    else selectedFilter = ChecklistFilter.ALL
                                },
                                isDark = isDark
                            )
                            PrdFilterPill(
                                label = "Selesai ($tabDoneCount)",
                                selected = activeFilter == ChecklistFilter.COMPLETED,
                                onClick = {
                                    if (isAuditTab) selectedAuditFilter = ChecklistFilter.COMPLETED
                                    else selectedFilter = ChecklistFilter.COMPLETED
                                },
                                isDark = isDark
                            )
                            PrdFilterPill(
                                label = "Belum ($tabPendingCount)",
                                selected = activeFilter == ChecklistFilter.PENDING,
                                onClick = {
                                    if (isAuditTab) selectedAuditFilter = ChecklistFilter.PENDING
                                    else selectedFilter = ChecklistFilter.PENDING
                                },
                                isDark = isDark
                            )
                            OutlinedButton(
                                onClick = {
                                    completionMap = AdminPrdChecklistStore.resetDefaults(context)
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_reset_prd_checklist"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset", fontSize = 10.5.sp, maxLines = 1, softWrap = false)
                            }
                        }

                        Text(
                            text = if (isAuditTab) {
                                "Daftar temuan audit integrasi sistem (tersinkron dengan BAB 14 MASTER_PRD.md). Ketuk item untuk memperbarui progres:"
                            } else {
                                "Ketuk item di bawah untuk menandai status Selesai / Belum Selesai (tersimpan di perangkat Admin):"
                            },
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            activeFilteredList.forEach { item ->
                                val isDone = completionMap[item.id] == true
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isDone) {
                                            Color(0xFF16A34A).copy(alpha = 0.35f)
                                        } else {
                                            OrangePrimary.copy(alpha = 0.4f)
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            val next = !isDone
                                            AdminPrdChecklistStore.saveCompletion(context, item.id, next)
                                            completionMap = completionMap.toMutableMap().apply {
                                                put(item.id, next)
                                            }
                                        }
                                        .testTag("prd_checklist_item_${item.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Checkbox(
                                            checked = isDone,
                                            onCheckedChange = { next ->
                                                AdminPrdChecklistStore.saveCompletion(context, item.id, next)
                                                completionMap = completionMap.toMutableMap().apply {
                                                    put(item.id, next)
                                                }
                                            },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = Color(0xFF16A34A),
                                                uncheckedColor = OrangePrimary
                                            )
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                PrdStatusBadge(
                                                    text = if (isDone) "Selesai" else "Belum Selesai",
                                                    backgroundColor = if (isDone) greenBg else pendingBg,
                                                    textColor = if (isDone) greenText else pendingText,
                                                    icon = if (isDone) Icons.Default.CheckCircle else Icons.Default.PendingActions
                                                )
                                                PrdStatusBadge(
                                                    text = item.category,
                                                    backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                                                    textColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = item.title,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = item.note,
                                                fontSize = 10.5.sp,
                                                lineHeight = 14.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrdSummaryBlock(
    title: String,
    body: String,
    isDark: Boolean
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E)
            )
            Text(
                text = body,
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PrdStatusBadge(
    text: String,
    backgroundColor: Color,
    textColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = backgroundColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(11.dp)
                )
            }
            Text(
                text = text,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun PrdFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    isDark: Boolean
) {
    Surface(
        color = if (selected) Color(0xFF0F766E) else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            1.dp,
            if (selected) Color(0xFF0F766E) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
