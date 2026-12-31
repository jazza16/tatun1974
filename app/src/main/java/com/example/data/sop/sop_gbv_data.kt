package com.example.data.sop

import android.content.Context
import com.example.util.setMergeWithVersion
import android.os.Build
import com.example.data.local.AppDatabase
import com.example.data.local.PersonnelAuditLogEntity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// SopStep dan SopContent kini didefinisikan terpusat di sop_models.kt.

/**
 * Data statis offline-first SOP Kanal Aman GBV / TPKS BPBD Kab. Mukomuko.
 */
object SopGbvData {
    val content: SopContent = SopContent(
        judul = "SOP Pelaporan & Penanganan Awal TPKS / GBV",
        subtitle = "Prosedur Operasional Standar Kanal Aman Berbasis Penyintas (Offline-First)",
        acuan = listOf(
            "UU No. 12 Tahun 2022 tentang TPKS (khususnya Pasal 68 kerahasiaan korban)",
            "UU No. 27 Tahun 2022 tentang Pelindungan Data Pribadi (PDP)",
            "UU No. 35 Tahun 2014 & PP No. 78 Tahun 2021 tentang Perlindungan Anak",
            "Perka BNPB No. 3 Tahun 2023 tentang Standar Hunian Sementara & Privasi Pengungsi"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Amankan Lokasi & Lindungi Penyintas",
                poin = listOf(
                    "Pastikan penyintas/pelapor berada di area aman, terpisah dari terduga pelaku.",
                    "Utamakan keselamatan jiwa dan kebutuhan darurat medis segera (bila terluka).",
                    "Libatkan pendamping perempuan/petugas berwenang sesuai kenyamanan penyintas."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Prinsip Anonimitas & Tanpa PII",
                poin = listOf(
                    "Gunakan kode alias/inisial — JANGAN menuliskan nama lengkap, NIK, atau nomor HP korban di aplikasi.",
                    "Jelaskan secara tenang bahwa informasi dijaga ketat dan hanya diakses petugas berwenang."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Dengarkan Tanpa Menghakimi (Psychological First Aid)",
                poin = listOf(
                    "Dengarkan secara empatik, tanpa menyalahkan, memotong, atau menekan penyintas.",
                    "Hindari pertanyaan yang berulang atau bersifat investigasi hukum (wewenang PPA/Kepolisian)."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Catat Fakta Minimal & Tandai Risiko",
                poin = listOf(
                    "Catat lokasi Huntara/posko, kecamatan, kategori insiden, serta uraian singkat bebas PII.",
                    "Tandai indikator khusus bila melibatkan anak (< 18 tahun) atau kondisi KRITIS/berbahaya."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Konfirmasi Persetujuan & Tindakan Pengamanan",
                poin = listOf(
                    "Pastikan komitmen kerahasiaan dicentang sebelum laporan rahasia dikirim.",
                    "Lakukan langkah pengamanan fisik segera (penerangan, sekat privasi, penjagaan area MCK/Huntara)."
                )
            ),
            SopStep(
                nomor = 6,
                judul = "Rujuk Segera ke Instansi Berwenang",
                poin = listOf(
                    "Koordinasikan rujukan tertutup ke UPTD PPA, Unit PPA Polres Mukomuko, RSUD/Puskesmas, Dinsos/P3A, atau LPSK.",
                    "Untuk kasus KRITIS atau anak (< 18 tahun), eskalasikan langsung kepada Pimpinan/Koordinator Perlindungan."
                )
            ),
            SopStep(
                nomor = 7,
                judul = "Tindak Lanjut Aman & Audit Tertutup",
                poin = listOf(
                    "Perbarui status kasus secara berkala (Diterima Rahasia → Pendampingan → Dirujuk Resmi → Selesai Aman).",
                    "Jangan mempublikasikan identitas/kronologi detail pada Laporan Harian publik, grup WA umum, atau media sosial."
                )
            )
        ),
        larangan = listOf(
            "DILARANG menulis nama asli, alamat rumah lengkap, foto wajah, atau nomor HP korban di aplikasi maupun grup chat umum.",
            "DILARANG menyalahkan penyintas, meragukan laporan, atau memaksa mediasi/damai dengan terduga pelaku.",
            "DILARANG melakukan interogasi mendalam, menyebarluaskan rumor, atau mengambil dokumentasi foto korban.",
            "DILARANG membiarkan penyintas berhadapan langsung dengan terduga pelaku."
        ),
        kewajiban = listOf(
            "WAJIB menjaga kerahasiaan penuh identitas & kronologi penyintas sesuai UU TPKS Pasal 68.",
            "WAJIB mengutamakan keselamatan fisik, layanan medis darurat, dan dukungan psikososial awal.",
            "WAJIB segera merujuk kasus ke instansi resmi (UPTD PPA / Unit PPA Polres / RSUD / Dinsos P3A / LPSK).",
            "WAJIB memberikan perlindungan prioritas khusus apabila korban/pelapor berusia di bawah 18 tahun.",
            "WAJIB memastikan seluruh akses dan pembaruan status tercatat dalam audit trail tertutup."
        ),
        versi = "v1.0-2026"
    )

    const val ACTION_SOP_GBV_ACK = "SOP_GBV_ACK"
    const val ACTION_SOP_GBV_OPEN = "SOP_GBV_OPEN"
}

/**
 * Penyimpanan lokal flag onboarding SOP per NIP petugas (SharedPreferences, offline-first).
 */
object SopGbvPrefs {
    private const val PREFS_NAME = "sipagar_sop_gbv_prefs"

    private fun keyAck(nip: String): String {
        val safeNip = nip.trim().ifBlank { "default_officer" }
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return "sop_gbv_ack_$safeNip"
    }

    fun isAcknowledged(context: Context, nip: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(keyAck(nip), false)
    }

    fun markAcknowledged(context: Context, nip: String, version: String = SopGbvData.content.versi) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val k = keyAck(nip)
        prefs.edit()
            .putBoolean(k, true)
            .putString("${k}_ver", version)
            .putLong("${k}_at", System.currentTimeMillis())
            .apply()
    }
}

/**
 * Pencatat audit trail khusus akses & persetujuan SOP TPKS/GBV (BEBAS PII korban).
 */
object SopGbvAuditLogger {
    fun logAck(
        context: Context,
        scope: CoroutineScope,
        nip: String,
        officerName: String,
        officerRole: String,
        versi: String = SopGbvData.content.versi
    ) {
        logEvent(
            context = context,
            scope = scope,
            actionCode = SopGbvData.ACTION_SOP_GBV_ACK,
            nip = nip,
            officerName = officerName,
            officerRole = officerRole,
            detail = "Petugas membaca & menyetujui SOP TPKS/GBV (versi=$versi, konteks=dari onboarding)."
        )
    }

    fun logOpen(
        context: Context,
        scope: CoroutineScope,
        nip: String,
        officerName: String,
        officerRole: String,
        konteks: String,
        versi: String = SopGbvData.content.versi
    ) {
        logEvent(
            context = context,
            scope = scope,
            actionCode = SopGbvData.ACTION_SOP_GBV_OPEN,
            nip = nip,
            officerName = officerName,
            officerRole = officerRole,
            detail = "Membuka SOP TPKS/GBV (versi=$versi, konteks=$konteks)."
        )
    }

    private fun logEvent(
        context: Context,
        scope: CoroutineScope,
        actionCode: String,
        nip: String,
        officerName: String,
        officerRole: String,
        detail: String
    ) {
        val appCtx = context.applicationContext
        val now = System.currentTimeMillis()
        val safeNip = nip.trim().ifBlank { "PETUGAS" }
        val safeName = officerName.trim().ifBlank { "Petugas BPBD" }
        val safeRole = officerRole.trim().ifBlank { "Petugas" }
        scope.launch(Dispatchers.IO) {
            runCatching {
                AppDatabase.getDatabase(appCtx).auditLogDao().insertAuditLog(
                    PersonnelAuditLogEntity(
                        nip = safeNip,
                        name = safeName,
                        role = safeRole,
                        shift = "-",
                        action = "$actionCode | $detail",
                        timestamp = now,
                        deviceInfo = Build.MODEL ?: "Android"
                    )
                )
            }
            runCatching {
                val docId = "${actionCode}_${now}_${(100..999).random()}"
                com.example.data.local.SipagarFirestore.get()
                    .collection("admin_access_audit_logs")
                    .document(docId)
                    .setMergeWithVersion(
                        mapOf(
                            "officerNip" to safeNip.take(64),
                            "officerName" to safeName.take(150),
                            "officerRole" to safeRole.take(80),
                            "actionCode" to actionCode,
                            "actionTitle" to "SOP Kanal Aman GBV/TPKS",
                            "success" to true,
                            "detail" to detail.take(500),
                            "timestamp" to now,
                            "deviceModel" to (Build.MODEL ?: "Android").take(120)
                        )
                    )
            }
        }
    }
}
