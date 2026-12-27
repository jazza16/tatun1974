package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.local.PatientReferralEntity
import com.example.data.local.PoskoHealthDao
import com.example.data.local.PoskoHealthSyncStatus
import com.example.data.local.PsychosocialLogEntity
import com.example.data.local.ShelterHealthDailyEntity
import com.example.data.local.ShelterMedicineStockEntity
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object PoskoKlbStatus {
    const val NORMAL = "NORMAL"
    const val WASPADA_KLB = "WASPADA_KLB"
}

data class PoskoKlbEvaluationResult(
    val status: String,
    val poskoId: String,
    val tanggal: String,
    val totalKasus24Jam: Int,
    val totalPengungsi: Int,
    val persentaseKasus: Double,
    val alasan: String
)

data class MedicineCriticalAlert(
    val stock: ShelterMedicineStockEntity,
    val isLowStock: Boolean,
    val isExpiringSoonOrExpired: Boolean,
    val reasonLabel: String
)

data class EmergencyReferralResult(
    val referral: PatientReferralEntity,
    val sharePayloadText: String
)

/**
 * Lapisan logika operasional untuk modul "Surveilans Kesehatan & Psikososial Posko".
 * Seluruh operasi tulis disimpan terlebih dahulu ke Room lokal dengan status `PENDING_RELAY`
 * agar tetap tangguh saat offline, lalu disinkronkan ke Firestore oleh [com.example.data.sync.PoskoHealthSyncManager].
 */
class PoskoHealthManager(
    private val dao: PoskoHealthDao,
    private val firestore: FirebaseFirestore
) {

    fun observeHealthDaily(poskoId: String): Flow<List<ShelterHealthDailyEntity>> =
        dao.getHealthDailyByPoskoFlow(poskoId)

    fun observeMedicineStock(poskoId: String): Flow<List<ShelterMedicineStockEntity>> =
        dao.getMedicineStockByPoskoFlow(poskoId)

    fun observePatientReferrals(poskoId: String): Flow<List<PatientReferralEntity>> =
        dao.getPatientReferralsByPoskoFlow(poskoId)

    fun observePsychosocialLogs(poskoId: String): Flow<List<PsychosocialLogEntity>> =
        dao.getPsychosocialLogsByPoskoFlow(poskoId)

    suspend fun simpanLaporanHarian(
        poskoId: String,
        tanggal: String,
        totalPengungsi: Int,
        balita: Int = 0,
        ibuHamil: Int = 0,
        lansia: Int = 0,
        disabilitas: Int = 0,
        kasusDiare: Int = 0,
        kasusDemam: Int = 0,
        kasusIspa: Int = 0,
        kasusLain: Int = 0,
        keluhanUtama: String? = null,
        catatan: String? = null,
        petugasNip: String,
        petugasName: String,
        healthDailyId: String = ""
    ): ShelterHealthDailyEntity {
        val now = System.currentTimeMillis()
        val resolvedId = healthDailyId.trim().ifBlank { generateHealthDailyId(poskoId, tanggal) }
        val entity = ShelterHealthDailyEntity(
            healthDailyId = resolvedId,
            poskoId = poskoId.trim(),
            tanggal = tanggal.trim(),
            totalPengungsi = totalPengungsi.coerceAtLeast(0),
            balita = balita.coerceAtLeast(0),
            ibuHamil = ibuHamil.coerceAtLeast(0),
            lansia = lansia.coerceAtLeast(0),
            disabilitas = disabilitas.coerceAtLeast(0),
            kasusDiare = kasusDiare.coerceAtLeast(0),
            kasusDemam = kasusDemam.coerceAtLeast(0),
            kasusIspa = kasusIspa.coerceAtLeast(0),
            kasusLain = kasusLain.coerceAtLeast(0),
            keluhanUtama = keluhanUtama?.trim()?.ifBlank { null },
            catatan = catatan?.trim()?.ifBlank { null },
            petugasNip = petugasNip.trim(),
            petugasName = petugasName.trim(),
            timestamp = now,
            syncStatus = PoskoHealthSyncStatus.PENDING_RELAY
        )
        dao.upsertHealthDaily(entity)
        return entity
    }

    suspend fun simpanStokObat(
        poskoId: String,
        namaObat: String,
        kategori: String,
        stok: Int,
        satuan: String,
        expiredAt: Long? = null,
        stokKritisMin: Int = 0,
        medicineId: String = ""
    ): ShelterMedicineStockEntity {
        val now = System.currentTimeMillis()
        val resolvedId = medicineId.trim().ifBlank { generateMedicineId(poskoId) }
        val entity = ShelterMedicineStockEntity(
            medicineId = resolvedId,
            poskoId = poskoId.trim(),
            namaObat = namaObat.trim(),
            kategori = kategori.trim(),
            stok = stok.coerceAtLeast(0),
            satuan = satuan.trim(),
            expiredAt = expiredAt,
            stokKritisMin = stokKritisMin.coerceAtLeast(0),
            updatedAt = now,
            syncStatus = PoskoHealthSyncStatus.PENDING_RELAY
        )
        dao.upsertMedicineStock(entity)
        return entity
    }

    suspend fun simpanLogPsikososial(
        poskoId: String,
        kelompokSasaran: String,
        metode: String,
        jumlahPeserta: Int,
        fasilitator: String,
        catatan: String? = null,
        butuhRujukanPsikolog: Boolean = false,
        sessionId: String = ""
    ): PsychosocialLogEntity {
        val now = System.currentTimeMillis()
        val resolvedId = sessionId.trim().ifBlank { generateSessionId(poskoId) }
        val entity = PsychosocialLogEntity(
            sessionId = resolvedId,
            poskoId = poskoId.trim(),
            kelompokSasaran = kelompokSasaran.trim(),
            metode = metode.trim(),
            jumlahPeserta = jumlahPeserta.coerceAtLeast(0),
            fasilitator = fasilitator.trim(),
            catatan = catatan?.trim()?.ifBlank { null },
            butuhRujukanPsikolog = butuhRujukanPsikolog,
            timestamp = now,
            syncStatus = PoskoHealthSyncStatus.PENDING_RELAY
        )
        dao.upsertPsychosocialLog(entity)
        return entity
    }

    /**
     * Menghitung status kewaspadaan Kejadian Luar Biasa (KLB) harian posko dalam rentang 24 jam:
     * - Jika (kasusDiare + kasusDemam + kasusIspa) >= 3 dalam 24 jam ATAU > 5% dari totalPengungsi
     *   -> mengembalikan [PoskoKlbStatus.WASPADA_KLB] ("WASPADA_KLB").
     * - Selain itu -> mengembalikan [PoskoKlbStatus.NORMAL] ("NORMAL").
     */
    suspend fun hitungStatusKlb(poskoId: String, tanggal: String): String {
        return evaluasiDetailKlb(poskoId = poskoId, tanggal = tanggal).status
    }

    suspend fun evaluasiDetailKlb(
        poskoId: String,
        tanggal: String,
        fallbackRefugees: Int = 0
    ): PoskoKlbEvaluationResult {
        val cleanPosko = poskoId.trim()
        val cleanTanggal = tanggal.trim()
        val allDaily = dao.getHealthDailyByPoskoFlow(cleanPosko).first()

        val sameDateEntries = allDaily.filter { it.tanggal.equals(cleanTanggal, ignoreCase = true) }
        val anchorTime = sameDateEntries.maxOfOrNull { it.timestamp } ?: System.currentTimeMillis()
        val windowStart = anchorTime - TWENTY_FOUR_HOURS_MILLIS

        val entriesIn24h = if (sameDateEntries.isNotEmpty()) {
            sameDateEntries.filter { it.timestamp in windowStart..anchorTime }.ifEmpty { sameDateEntries }
        } else {
            allDaily.filter { it.timestamp in (System.currentTimeMillis() - TWENTY_FOUR_HOURS_MILLIS)..System.currentTimeMillis() }
        }

        val totalCases = entriesIn24h.sumOf { it.kasusDiare + it.kasusDemam + it.kasusIspa }
        val reportPengungsi = entriesIn24h.maxOfOrNull { it.totalPengungsi } ?: 0
        val totalPengungsi = if (reportPengungsi > 0) reportPengungsi else fallbackRefugees
        val pct = if (totalPengungsi > 0) (totalCases.toDouble() / totalPengungsi.toDouble()) * 100.0 else 0.0

        val isCaseThresholdMet = totalCases >= 3
        val isRatioThresholdMet = totalPengungsi > 0 && (totalCases.toDouble() / totalPengungsi.toDouble()) > 0.05
        val status = if (isCaseThresholdMet || isRatioThresholdMet) {
            PoskoKlbStatus.WASPADA_KLB
        } else {
            PoskoKlbStatus.NORMAL
        }

        val alasan = when {
            isCaseThresholdMet && isRatioThresholdMet ->
                "Kasus Diare/Demam/ISPA ($totalCases) >= 3 dan melebihi 5% populasi (${String.format(Locale.US, "%.1f", pct)}%)"
            isCaseThresholdMet ->
                "Total kasus Diare + Demam + ISPA mencapai $totalCases kasus (>= 3 dalam 24 jam)"
            isRatioThresholdMet ->
                "Rasio kasus mencapai ${String.format(Locale.US, "%.1f", pct)}% (> 5% dari $totalPengungsi pengungsi)"
            else ->
                "Terkendali ($totalCases kasus dari $totalPengungsi pengungsi)"
        }

        return PoskoKlbEvaluationResult(
            status = status,
            poskoId = cleanPosko,
            tanggal = cleanTanggal,
            totalKasus24Jam = totalCases,
            totalPengungsi = totalPengungsi,
            persentaseKasus = pct,
            alasan = alasan
        )
    }

    /**
     * Memeriksa stok obat kritis pada suatu posko:
     * stok < stokKritisMin ATAU expiredAt <= 7 hari dari sekarang.
     */
    suspend fun cekStokKritis(poskoId: String): List<MedicineCriticalAlert> {
        val stocks = dao.getMedicineStockByPoskoFlow(poskoId.trim()).first()
        val now = System.currentTimeMillis()
        val sevenDaysThreshold = now + SEVEN_DAYS_MILLIS

        return stocks.mapNotNull { stock ->
            val lowStock = stock.stok < stock.stokKritisMin
            val expAt = stock.expiredAt
            val expSoon = expAt != null && expAt <= sevenDaysThreshold
            if (!lowStock && !expSoon) {
                null
            } else {
                val reason = buildList {
                    if (lowStock) add("Stok menipis (${stock.stok} < min ${stock.stokKritisMin} ${stock.satuan})")
                    if (expSoon) {
                        if (expAt != null && expAt <= now) {
                            add("Kedaluwarsa")
                        } else {
                            add("Mendekati kedaluwarsa <= 7 hari")
                        }
                    }
                }.joinToString(" • ")
                MedicineCriticalAlert(
                    stock = stock,
                    isLowStock = lowStock,
                    isExpiringSoonOrExpired = expSoon,
                    reasonLabel = reason
                )
            }
        }
    }

    /**
     * Menyimpan rujukan pasien IGD ke Room (`PENDING_RELAY`) sekaligus membentuk payload teks
     * rujukan standar BPBD untuk dibagikan melalui WhatsApp atau panggilan telepon ke RS/IGD tujuan.
     */
    suspend fun buatRujukanIgd(
        poskoId: String,
        poskoName: String = poskoId,
        patientLabel: String,
        nikMasked: String = "",
        keluhan: String,
        triase: String,
        tujuanRs: String,
        statusAmbulans: String = "SIAP_BERANGKAT",
        petugasNip: String,
        latitude: Double? = null,
        longitude: Double? = null,
        referralId: String = ""
    ): EmergencyReferralResult {
        val now = System.currentTimeMillis()
        val resolvedId = referralId.trim().ifBlank { generateReferralId(poskoId) }
        val sanitizedNik = maskNikIfNeeded(nikMasked)

        val entity = PatientReferralEntity(
            referralId = resolvedId,
            poskoId = poskoId.trim(),
            patientLabel = patientLabel.trim(),
            nikMasked = sanitizedNik,
            keluhan = keluhan.trim(),
            triase = triase.trim(),
            tujuanRs = tujuanRs.trim(),
            statusAmbulans = statusAmbulans.trim(),
            petugasNip = petugasNip.trim(),
            timestamp = now,
            syncStatus = PoskoHealthSyncStatus.PENDING_RELAY
        )
        dao.upsertPatientReferral(entity)

        val payload = buildEmergencyReferralSharePayload(
            referral = entity,
            poskoName = poskoName.trim().ifBlank { poskoId.trim() },
            latitude = latitude,
            longitude = longitude
        )
        return EmergencyReferralResult(
            referral = entity,
            sharePayloadText = payload
        )
    }

    fun buildEmergencyReferralSharePayload(
        referral: PatientReferralEntity,
        poskoName: String = referral.poskoId,
        latitude: Double? = null,
        longitude: Double? = null
    ): String {
        val timeText = SimpleDateFormat("dd MMM yyyy HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
            .format(Date(referral.timestamp))
        val coordText = if (latitude != null && longitude != null) {
            val latStr = String.format(Locale.US, "%.5f", latitude)
            val lonStr = String.format(Locale.US, "%.5f", longitude)
            "$latStr, $lonStr (https://maps.google.com/?q=$latStr,$lonStr)"
        } else {
            "Koordinat belum tersedia"
        }

        return buildString {
            appendLine("*RUJUKAN MEDIS DARURAT POSKO BPBD MUKOMUKO*")
            appendLine("ID Rujukan : ${referral.referralId}")
            appendLine("Posko      : $poskoName (${referral.poskoId})")
            appendLine("Pasien     : ${referral.patientLabel}" + if (referral.nikMasked.isNotBlank()) " (NIK: ${referral.nikMasked})" else "")
            appendLine("Triase     : ${referral.triase}")
            appendLine("Keluhan    : ${referral.keluhan}")
            appendLine("Tujuan RS  : ${referral.tujuanRs}")
            appendLine("Ambulans   : ${referral.statusAmbulans}")
            appendLine("Koordinat  : $coordText")
            appendLine("Waktu      : $timeText")
            append("Petugas NIP: ${referral.petugasNip}")
        }
    }

    fun buildWhatsAppShareIntent(payloadText: String, phoneNumber: String? = null): Intent {
        val cleanPhone = phoneNumber?.filter { it.isDigit() }?.let { digits ->
            when {
                digits.startsWith("0") -> "62${digits.drop(1)}"
                else -> digits
            }
        }
        if (!cleanPhone.isNullOrBlank()) {
            val encoded = Uri.encode(payloadText)
            return Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$cleanPhone?text=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, payloadText)
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildHospitalPhoneDialIntent(phoneNumber: String): Intent {
        val clean = phoneNumber.trim()
        return Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun firestoreInstance(): FirebaseFirestore = firestore

    companion object {
        private const val SEVEN_DAYS_MILLIS = 7L * 24L * 60L * 60L * 1000L
        private const val TWENTY_FOUR_HOURS_MILLIS = 24L * 60L * 60L * 1000L

        fun getInstance(context: Context): PoskoHealthManager {
            val appCtx = context.applicationContext
            val dao = AppDatabase.getDatabase(appCtx).poskoHealthDao()
            val fs = FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull() ?: com.example.data.local.SipagarFirestore.get()
            return PoskoHealthManager(dao = dao, firestore = fs)
        }

        fun evaluateKlbStatus(totalKasusDiareDemamIspa: Int, totalPengungsi: Int): String {
            if (totalKasusDiareDemamIspa >= 3) return PoskoKlbStatus.WASPADA_KLB
            if (totalPengungsi > 0 && (totalKasusDiareDemamIspa.toDouble() / totalPengungsi.toDouble()) > 0.05) {
                return PoskoKlbStatus.WASPADA_KLB
            }
            return PoskoKlbStatus.NORMAL
        }

        fun maskNikIfNeeded(rawNik: String): String {
            val trimmed = rawNik.trim()
            if (trimmed.isEmpty()) return ""
            val digitsOnly = trimmed.filter { it.isDigit() }
            return if (digitsOnly.length == 16 && !trimmed.contains('*')) {
                "${digitsOnly.take(4)}********${digitsOnly.takeLast(4)}"
            } else {
                trimmed
            }
        }

        fun generateHealthDailyId(poskoId: String, tanggal: String): String {
            val cleanPosko = poskoId.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "").take(8).ifBlank { "POSKO" }
            val cleanDate = tanggal.trim().replace(Regex("[^0-9]"), "").take(8).ifBlank { "NOW" }
            val suffix = UUID.randomUUID().toString().take(6).uppercase(Locale.US)
            return "HLD-$cleanPosko-$cleanDate-$suffix"
        }

        fun generateMedicineId(poskoId: String): String {
            val cleanPosko = poskoId.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "").take(8).ifBlank { "POSKO" }
            val suffix = UUID.randomUUID().toString().take(6).uppercase(Locale.US)
            return "MED-$cleanPosko-$suffix"
        }

        fun generateReferralId(poskoId: String): String {
            val cleanPosko = poskoId.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "").take(8).ifBlank { "POSKO" }
            val suffix = UUID.randomUUID().toString().take(6).uppercase(Locale.US)
            return "REF-$cleanPosko-$suffix"
        }

        fun generateSessionId(poskoId: String): String {
            val cleanPosko = poskoId.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "").take(8).ifBlank { "POSKO" }
            val suffix = UUID.randomUUID().toString().take(6).uppercase(Locale.US)
            return "PSY-$cleanPosko-$suffix"
        }
    }
}
