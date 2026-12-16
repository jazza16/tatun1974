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
    private const val CURRENT_SYNC_SCHEMA_VERSION = 3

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
            title = "Pemisahan 5 Dokumen Pribadi Developer (TTE ARSITEK SISTEM) vs Naskah Dinas BPBD",
            category = "v1.3.4 • Tata Kelola & Proposal",
            note = "Dokumen Teknis, Keynote, Referensi SOP (${com.example.util.SopOperasionalSipagarPdfExporter.DOCUMENT_NUMBER}), Proposal Kerja Sama Mandiri (${com.example.util.RegionalReplicationNotePdfExporter.DOCUMENT_NUMBER}), & Naskah Presentasi memakai TTE ARSITEK SISTEM, terpisah dari TTE Dinas BPBD.",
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
            note = "Skenario darurat berjenjang & kuis interaktif 100% offline untuk Masyarakat, Pelajar (SPAB), & Perangkat Desa (Destana) di 15 Kecamatan Mukomuko (aktif di Peta & SOP Evakuasi).",
            defaultCompleted = true
        ),

        // --- BELUM SELESAI / DITUNDA / PRA-PLAY STORE ---
        PrdChecklistItem(
            id = "pending_sms_fallback",
            title = "Mode Offline SMS Fallback Saat Jaringan Data Seluler Lumpuh",
            category = "Backlog • Teknis",
            note = "Pengiriman laporan terkompresi via gateway SMS Pusdalops saat sinyal internet terputus total.",
            defaultCompleted = false
        ),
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
            note = "Unggah verifikasi aplikasi pemerintah, publikasikan URL Kebijakan Privasi web, & siapkan akun demo reviewer.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "pending_twotier_decision_rules",
            title = "Keputusan Arsitektur 1-APK vs 2-APK Terpisah & Audit Final Rules",
            category = "Pra-Play Store #6",
            note = "Konfirmasi resmi pimpinan BPBD serta pengetatan akhir koleksi Firestore publik.",
            defaultCompleted = false
        ),
        // --- ROADMAP LANJUTAN NASIONAL & SIKLUS BENCANA (INTEGRASI LINTAS MODUL v2.1.0) ---
        PrdChecklistItem(
            id = "prd_roadmap_iot_ews",
            title = "Integrasi Sensor EWS / IoT Lapangan (Rain Gauge, Water Level, Accelerometer)",
            category = "v2.1.0 • Tab 14 Komando TRC",
            note = "Terpasang via EwsSensorRepository & EwsAndGeoJsonZonasiPanel (Tab 14 Komando TRC): telemetri Rain Gauge, Water Level, Seismograf/Akselerometer + simulasi uji eskalasi.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_geojson_krb",
            title = "Overlay Dinamis Zonasi KRB & RPB/RTRW Berbasis GeoJSON per Desa",
            category = "v2.1.0 • Tab 14 Komando TRC",
            note = "Terpasang via GeoJsonZonasiRepository & EwsAndGeoJsonZonasiPanel (Tab 14 Komando TRC): poligon zona tsunami, banjir DAS, longsor, dan zona aman evakuasi.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_asset_maintenance",
            title = "Modul Pemeliharaan Aset & Alat Berat BPBD (Perahu Karet, Genset, Chainsaw, Excavator)",
            category = "v2.1.0 • Tab 7 & Tab 15 TRC",
            note = "Terpasang via TrcAssetPanel (Tab 7 Room + QR + GPS) & HeavyEquipmentAndRoutingPanel (Tab 15: inventaris alat berat, jadwal servis, jam mesin, & status operasional).",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_dynamic_routing",
            title = "Routing Jalur Evakuasi Dinamis (Menghindari Jalan Putus/Longsor)",
            category = "v2.1.0 • Tab 15 Komando TRC",
            note = "Terpasang via EvacuationRoutingRepository & HeavyEquipmentAndRoutingPanel (Tab 15 Komando TRC): pemantauan hambatan jalur dan pengalihan rute evakuasi alternatif.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_sms_fallback",
            title = "Mode Offline SMS Fallback Saat Jaringan Data Seluler Lumpuh",
            category = "Backlog • Tanggap Darurat",
            note = "Pengiriman SOS/laporan terkompresi via SMS Gateway/telefoni saat internet mati total.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "prd_roadmap_mesh_offline",
            title = "Jaringan Komunikasi Offline Antar-TRC (Bluetooth Mesh / Wi-Fi Direct / Nearby Connections)",
            category = "v2.1.0 • Tab 6 Komando TRC",
            note = "Terpasang via TacticalMeshManager & TacticalMeshPanel (Tab 6 Komando TRC): Nearby Connections P2P_CLUSTER, perbaikan izin Wi-Fi Error 8032, antrean Room, & auto-relay Firestore.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_kalaksa_sla",
            title = "SLA Keterlambatan Tindak Lanjut Kalaksa (1 Jam) & Alasan Wajib SPT",
            category = "Backlog • Tanggap Darurat",
            note = "Alert eskalasi dan kolom wajib alasan jika laporan belum terbit SPT > 1 jam.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "prd_roadmap_medical_surveillance",
            title = "Surveilans Kesehatan Posko, P3K, Penyakit Menular & Rujukan IGD Otomatis",
            category = "v2.1.0 • Tab 8 TRC & Tab 5 Posko",
            note = "Terpasang via PoskoHealthPanel (Tab 8 Komando TRC & Tab 5 Posko): 4 DAO Room, deteksi dini WASPADA_KLB, kontrol obat P3K FEFO, rujukan IGD WA/Telp, & sync Firestore.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_shelter_realtime",
            title = "Monitoring Real-Time Kapasitas & Fasilitas Shelter (MCK, Air Bersih, Dapur)",
            category = "v2.1.0 • Tab 9 Komando TRC",
            note = "Terpasang via ShelterFacilityEntity/Dao & ShelterFacilityPanel (Tab 9 Komando TRC): pantauan kapasitas pengungsi, alert overcapacity, MCK, air bersih, & dapur umum.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_cluster_rbac",
            title = "Koordinasi Klaster Lintas OPD (Dinkes, PUPR, Dinsos, TNI/Polri) via RBAC",
            category = "v2.1.0 • Tab 10 Komando TRC",
            note = "Terpasang via ClusteredOpdCoordinationEntity/Dao & ClusteredOpdCoordinationPanel (Tab 10 Komando TRC): penugasan aksi lintas klaster OPD & status respons SKPDB.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_rehab_reconstruct",
            title = "Monitoring Progres Rehabilitasi–Rekonstruksi Pasca-DALA & Stimulan Rumah",
            category = "v2.1.0 • Tab 11 Komando TRC",
            note = "Terpasang via RehabilitationProgressEntity/Dao & RehabilitationProgressPanel (Tab 11 Komando TRC): progres fisik RB/RS/RR, pencairan dana stimulan, & BAST rumah.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_donation_csr",
            title = "Manajemen Donasi & Bantuan Pihak Ketiga (CSR/Donatur) & Tanda Terima Digital",
            category = "v2.1.0 • Tab 12 Komando TRC",
            note = "Terpasang via DonationRecordEntity/Dao & DonationManagementPanel (Tab 12 Komando TRC): pembukuan donasi dana/logistik CSR & generator tanda terima digital donatur.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_public_portal",
            title = "Portal Transparansi Publik Terkendali (Agregat Korban & Kerusakan Tanpa PII)",
            category = "v2.1.0 • Tab 13 Komando TRC",
            note = "Terpasang via PublicTransparencySummaryEntity/Dao & PublicTransparencyPortalPanel (Tab 13 Komando TRC): agregat korban, kerusakan, & logistik bebas PII sesuai UU PDP.",
            defaultCompleted = true
        ),
        PrdChecklistItem(
            id = "prd_roadmap_geomimo_api",
            title = "Integrasi API Resmi BRIN GEOMIMO (Live Endpoint Menggantikan Simulasi)",
            category = "Roadmap • Integrasi Eksternal",
            note = "Koneksi live AI prediksi longsor/karhutla setelah MoU dan API publik tersedia.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "prd_roadmap_dukcapil_api",
            title = "Integrasi API PKS Disdukcapil (Validasi Langsung Database Kependudukan)",
            category = "Roadmap • Integrasi Eksternal",
            note = "Koneksi real-time Kependudukan Kemendagri untuk verifikasi NIK otomatis.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "prd_roadmap_bsre_tte",
            title = "Integrasi TTE Resmi BSrE (Badan Siber dan Sandi Negara)",
            category = "Roadmap • Integrasi Eksternal",
            note = "Peningkatan TTE internal BPBD menjadi TTE tersertifikasi BSrE untuk kekuatan hukum mutlak.",
            defaultCompleted = false
        ),
        PrdChecklistItem(
            id = "prd_roadmap_scheduled_backup",
            title = "Otomatisasi Backup Terjadwal Mingguan/Bulanan Firestore ke Cloud Storage",
            category = "v2.1.0 • Infrastruktur",
            note = "Terpasang: Cloud Functions terjadwal Mingguan (0 2 * * 0 WIB) & Bulanan (0 3 1 * * WIB) di functions/index.js + WorkManager periodik & panel kontrol Admin Tier 1 ke Cloud Storage.",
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
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = PRD Ringkas, 1 = Checklist
    var selectedFilter by remember { mutableStateOf(ChecklistFilter.ALL) }
    var completionMap by remember { mutableStateOf(AdminPrdChecklistStore.loadCompletionMap(context)) }

    val items = AdminPrdChecklistStore.defaultItems
    val completedCount = items.count { completionMap[it.id] == true }
    val pendingCount = items.size - completedCount

    val filteredItems = remember(completionMap, selectedFilter) {
        items.filter { item ->
            val isDone = completionMap[item.id] == true
            when (selectedFilter) {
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
                    // Tab Switcher: PRD Ringkas vs Checklist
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
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedTab = 0 }
                                .testTag("tab_admin_prd_summary")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                                Text(
                                    text = "1. Master PRD Ringkas",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedTab == 0) Color.White else MaterialTheme.colorScheme.onSurface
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
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedTab = 1 }
                                .testTag("tab_admin_prd_checklist")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                                Text(
                                    text = "2. Checklist Status",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedTab == 1) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (selectedTab == 0) {
                        PrdSummaryBlock(
                            title = "Identitas & Arsitektur Sistem (v${BuildConfig.VERSION_NAME} • Build ${BuildConfig.VERSION_CODE})",
                            body = "• Pengampu: Pusdalops-PB BPBD Kabupaten Mukomuko (15 Kecamatan).\n" +
                                "• Arsitektur Two-Tier: Memisahkan Portal Warga (tanpa login) & Konsol Petugas (8-Role RBAC, 3 Tier otoritas).\n" +
                                "• Offline-First & Anti-Data Ganda: Room SQLite (v22, 15 Tab Komando TRC) + sinkron Cloud Firestore dengan validasi Scan Cepat e-KTP NIK 16-digit terkunci.",
                            isDark = isDark
                        )
                        PrdSummaryBlock(
                            title = "Pilar 1 — Aplikasi Warga (Pra-Bencana & Darurat)",
                            body = "• Pemantauan Cuaca, Kualitas Udara, Maritim, Gempa WRS-BMKG & Hotspot Karhutla 24 jam tanpa login.\n" +
                                "• Aksi Cepat Tanggap Darurat: Lapor Kejadian Bencana (GPS & foto offline-first) & panggilan cepat Pusdalops 117/112.\n" +
                                "• SOP Evakuasi Mandiri 100% Offline (Gempa, Tsunami 20-20-20, Banjir, Longsor + Audio TTS & Sirine Wail/Yelp), Tas Siaga Bencana, Kompas, Peta 11 Shelter & Modul Simulasi/Kuis Kesiapsiagaan 15 Kecamatan.",
                            isDark = isDark
                        )
                        PrdSummaryBlock(
                            title = "Pilar 2 — Aplikasi Petugas, Pemasangan Lintas Modul & Tata Kelola",
                            body = "• Manajemen Posko & Logistik FEFO (<10 kritis, distribusi anti-ganda wajib scan e-KTP 170601–170615), Komando Insiden (ICS/SKPDB Perka BNPB 3/2016) & Penugasan TRC.\n" +
                                "• Pemasangan Lintas Modul Komando TRC (Tab 6–15 & Tab 5 Posko): Mesh Offline TRC Nearby Connections (Fix Error 8032), Inventaris Aset TRC QR/GPS, Surveilans Kesehatan Posko (WASPADA_KLB & rujukan IGD), Kapasitas Shelter, Koordinasi Klaster OPD, Rehabilitasi & Stimulan Rumah, Donasi CSR & Tanda Terima Digital, Portal Transparansi Publik Non-PII (UU PDP), Telemetri Sensor EWS IoT, Overlay Zonasi GeoJSON KRB, Pemeliharaan Alat Berat BPBD, & Routing Evakuasi Dinamis.\n" +
                                "• Modul DaLA/JITUPASNA Auto-Snapshot Posko, E-Office/TTE QR Berjenjang, Trilogi Kebijakan Daerah (KRB, RPB, RTRW), Panduan Live Cloud, serta Backup Otomatis Terjadwal Mingguan/Bulanan Firestore ke Cloud Storage (Cloud Functions + WorkManager).",
                            isDark = isDark
                        )
                        PrdSummaryBlock(
                            title = "Fokus Antrean Berikutnya & Pra-Play Store",
                            body = "• Backlog pengembangan lanjutan: Mode Offline SMS Fallback, SLA eskalasi Kalaksa 1 jam, serta integrasi API eksternal (BRIN GEOMIMO live, PKS Disdukcapil, BSrE TTE).\n" +
                                "• Pra-rilis Google Play Store: Finalisasi applicationId instansi, migrasi Play In-App Updates API, kelengkapan Play Console (.go.id Privasi, Surat Tugas, Data Safety, Akun Uji App Access).",
                            isDark = isDark
                        )
                    } else {
                        // Filter Bar + Reset
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            PrdFilterPill(
                                label = "Semua (${items.size})",
                                selected = selectedFilter == ChecklistFilter.ALL,
                                onClick = { selectedFilter = ChecklistFilter.ALL },
                                isDark = isDark
                            )
                            PrdFilterPill(
                                label = "Selesai ($completedCount)",
                                selected = selectedFilter == ChecklistFilter.COMPLETED,
                                onClick = { selectedFilter = ChecklistFilter.COMPLETED },
                                isDark = isDark
                            )
                            PrdFilterPill(
                                label = "Belum ($pendingCount)",
                                selected = selectedFilter == ChecklistFilter.PENDING,
                                onClick = { selectedFilter = ChecklistFilter.PENDING },
                                isDark = isDark
                            )
                            OutlinedButton(
                                onClick = {
                                    completionMap = AdminPrdChecklistStore.resetDefaults(context)
                                },
                                modifier = Modifier
                                    .heightIn(min = 34.dp)
                                    .testTag("btn_reset_prd_checklist"),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset", fontSize = 10.5.sp, maxLines = 1, softWrap = false)
                            }
                        }

                        Text(
                            text = "Ketuk item di bawah untuk menandai status Selesai / Belum Selesai (tersimpan di perangkat Admin):",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            filteredItems.forEach { item ->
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
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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
