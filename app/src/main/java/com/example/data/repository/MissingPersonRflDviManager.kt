package com.example.data.repository

import android.content.Context
import com.example.util.setMergeWithVersion
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.local.MissingPersonRflDviDao
import com.example.data.local.MissingPersonRflDviEntity
import com.example.data.local.OfficerAuthManager
import com.example.model.AntemortemReadinessLevel
import com.example.model.DviReconciliationStage
import com.example.model.GenderCategory
import com.example.model.MissingCaseCategory
import com.example.model.MissingCaseStatus
import com.example.model.ReferralAgency
import com.example.model.RflDviEvaluator
import com.example.model.RflPublicSafeMatch
import com.example.model.RflReportInput
import com.example.training.SandboxTrainingManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pengelola offline-first Pelacakan Korban Hilang, RFL (PMI), & Antemortem DVI (Polri).
 * - Menyimpan secara lokal ke Room v26 (`PENDING_RELAY`).
 * - Melakukan relay otomatis ke Cloud Firestore `missing_person_rfl_dvi_records` menggunakan database bernama.
 * - Menyediakan fungsi pencarian publik aman UU PDP (masking nama, tanpa nomor HP/data medis/biometrik).
 */
class MissingPersonRflDviManager(
    private val dao: MissingPersonRflDviDao,
    private val firestoreProvider: () -> FirebaseFirestore? = { null }
) {
    private val isCallbackRegistered = AtomicBoolean(false)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun observeAllCases(): Flow<List<MissingPersonRflDviEntity>> = dao.observeAllRecords()

    suspend fun saveNewCase(
        incidentId: String,
        input: RflReportInput,
        officerName: String,
        officerNip: String,
        amHasFingerprintRef: Boolean = false,
        amHasDentalRecord: Boolean = false,
        amHasDnaFamilySample: Boolean = false,
        amPhysicalMarks: String = "",
        amClothingAndProperty: String = "",
        amMedicalNotes: String = "",
        amBloodType: String = "TIDAK_TAHU",
        notes: String = "",
        context: Context? = null
    ): Result<MissingPersonRflDviEntity> {
        val hasSensitiveAm = amHasFingerprintRef || amHasDentalRecord || amHasDnaFamilySample || amMedicalNotes.isNotBlank()
        RflDviEvaluator.validateMissingReport(input.copy(hasHealthOrBiometricData = hasSensitiveAm))
            .onFailure { return Result.failure(it) }

        val now = System.currentTimeMillis()
        val caseId = "RFL-${now.toString().takeLast(6)}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val defaultReferral = when (input.category) {
            MissingCaseCategory.HILANG_BELUM_DITEMUKAN -> ReferralAgency.BASARNAS_SAR.code
            MissingCaseCategory.TERPISAH_KELUARGA, MissingCaseCategory.ANAK_TERPISAH_UUP -> ReferralAgency.PMI_RFL.code
            MissingCaseCategory.PERLU_DVI_ANTEMORTEM -> ReferralAgency.DVI_POLRI.code
        }
        val entity = MissingPersonRflDviEntity(
            caseId = caseId,
            incidentId = incidentId.ifBlank { IncidentCommandRecord.DEFAULT_COMMAND_DOC_ID },
            caseCategory = input.category.code,
            status = MissingCaseStatus.PENCARIAN_AKTIF.code,
            fullName = input.fullName.trim(),
            ageYears = input.ageYears.coerceIn(0, 120),
            gender = input.gender.code,
            isChildUnder18 = input.ageYears < 18,
            district = input.district.trim(),
            villageOrPosko = input.villageOrPosko.trim(),
            lastSeenLocation = input.lastSeenLocation.trim(),
            lastSeenDateIso = input.lastSeenDateIso.trim().ifBlank { RflDviEvaluator.todayIsoWib() },
            reporterName = input.reporterName.trim(),
            reporterRelation = input.reporterRelation.trim().ifBlank { "Keluarga" },
            reporterPhone = input.reporterPhone.trim(),
            pdpConsentGranted = input.pdpConsentGranted,
            currentPoskoId = "",
            currentPoskoName = "",
            reunionNotes = "",
            dviStage = if (input.category == MissingCaseCategory.PERLU_DVI_ANTEMORTEM) {
                DviReconciliationStage.FASE_3_ANTEMORTEM.code
            } else {
                DviReconciliationStage.FASE_1_TKP.code
            },
            amHasFingerprintRef = amHasFingerprintRef,
            amHasDentalRecord = amHasDentalRecord,
            amHasDnaFamilySample = amHasDnaFamilySample,
            amPhysicalMarks = amPhysicalMarks.trim(),
            amClothingAndProperty = amClothingAndProperty.trim(),
            amMedicalNotes = amMedicalNotes.trim(),
            amBloodType = amBloodType.trim().ifBlank { "TIDAK_TAHU" },
            referralAgency = defaultReferral,
            notes = notes.trim(),
            recordedByName = officerName.trim().ifBlank { "Petugas Posko" },
            recordedByNip = officerNip.trim(),
            recordedByRole = input.officerRole.trim().ifBlank { "Operator" },
            createdAt = now,
            updatedAt = now,
            syncStatus = STATUS_PENDING_RELAY
        )
        dao.upsert(entity)
        attemptImmediateRelay(context)
        return Result.success(entity)
    }

    suspend fun updateProgress(
        caseId: String,
        officerRole: String,
        newStatus: MissingCaseStatus,
        currentPoskoId: String = "",
        currentPoskoName: String = "",
        referralAgency: ReferralAgency,
        dviStage: DviReconciliationStage,
        reunionNotes: String = "",
        context: Context? = null
    ): Result<Unit> {
        if (!RflDviEvaluator.canManageFullRflDvi(officerRole)) {
            return Result.failure(SecurityException("RBAC: Hanya petugas resmi BPBD/TRC/Posko yang dapat memperbarui status RFL/DVI."))
        }
        val existing = dao.getById(caseId)
            ?: return Result.failure(IllegalArgumentException("Kasus $caseId tidak ditemukan."))
        val currentStatus = MissingCaseStatus.fromCode(existing.status)
        if (!RflDviEvaluator.canTransitionStatus(currentStatus, newStatus)) {
            return Result.failure(
                IllegalStateException("Transisi status tidak diizinkan: ${currentStatus.shortLabel} -> ${newStatus.shortLabel}.")
            )
        }
        dao.updateCaseProgress(
            caseId = caseId,
            status = newStatus.code,
            currentPoskoId = currentPoskoId.trim(),
            currentPoskoName = currentPoskoName.trim(),
            referralAgency = referralAgency.code,
            dviStage = dviStage.code,
            reunionNotes = reunionNotes.trim(),
            updatedAt = System.currentTimeMillis()
        )
        attemptImmediateRelay(context)
        return Result.success(Unit)
    }

    private suspend fun attemptImmediateRelay(context: Context?) {
        val isSandboxOrDemo = context != null && (
            OfficerAuthManager.isDemoSessionActive(context) ||
                SandboxTrainingManager.isSandboxModeActive()
            )
        if (!isSandboxOrDemo) {
            try {
                syncPendingToFirestore()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Relay RFL/DVI tertunda (tersimpan di Room): ${e.message}")
            }
        }
    }

    suspend fun syncPendingToFirestore(): Int {
        val db = firestoreProvider() ?: return 0
        val pending = runCatching { dao.getPendingRelay() }.getOrElse {
            Log.w(TAG, "Gagal membaca antrean RFL/DVI: ${it.message}")
            return 0
        }
        var synced = 0
        for (item in pending) {
            try {
                db.collection(COLLECTION_RFL_DVI)
                    .document(item.caseId)
                    .setMergeWithVersion(item.toFirestoreMap())
                    .await()
                dao.updateSyncStatus(item.caseId, STATUS_SENT_CLOUD)
                synced++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal relay kasus ${item.caseId}: ${e.message}")
            }
        }
        return synced
    }

    fun observeConnectivityAndSync(context: Context, scope: CoroutineScope) {
        if (OfficerAuthManager.isDemoSessionActive(context) || SandboxTrainingManager.isSandboxModeActive()) return
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return
        if (isNetworkOnline(cm)) {
            scope.launch(Dispatchers.IO) { runCatching { syncPendingToFirestore() } }
        }
        if (!isCallbackRegistered.compareAndSet(false, true)) return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                scope.launch(Dispatchers.IO) { runCatching { syncPendingToFirestore() } }
            }
        }
        networkCallback = callback
        runCatching {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(req, callback)
        }.onFailure {
            networkCallback = null
            isCallbackRegistered.set(false)
        }
    }

    fun unregisterConnectivityObserver(context: Context) {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return
        val cb = networkCallback ?: return
        runCatching { cm.unregisterNetworkCallback(cb) }
        networkCallback = null
        isCallbackRegistered.set(false)
    }

    private fun isNetworkOnline(cm: ConnectivityManager): Boolean {
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun MissingPersonRflDviEntity.toFirestoreMap(): Map<String, Any> = mapOf(
        "caseId" to caseId,
        "incidentId" to incidentId,
        "caseCategory" to caseCategory,
        "status" to status,
        "fullName" to fullName,
        "ageYears" to ageYears,
        "gender" to gender,
        "isChildUnder18" to isChildUnder18,
        "district" to district,
        "villageOrPosko" to villageOrPosko,
        "lastSeenLocation" to lastSeenLocation,
        "lastSeenDateIso" to lastSeenDateIso,
        "reporterName" to reporterName,
        "reporterRelation" to reporterRelation,
        "reporterPhone" to reporterPhone,
        "pdpConsentGranted" to pdpConsentGranted,
        "currentPoskoId" to currentPoskoId,
        "currentPoskoName" to currentPoskoName,
        "reunionNotes" to reunionNotes,
        "dviStage" to dviStage,
        "amHasFingerprintRef" to amHasFingerprintRef,
        "amHasDentalRecord" to amHasDentalRecord,
        "amHasDnaFamilySample" to amHasDnaFamilySample,
        "amPhysicalMarks" to amPhysicalMarks,
        "amClothingAndProperty" to amClothingAndProperty,
        "amMedicalNotes" to amMedicalNotes,
        "amBloodType" to amBloodType,
        "referralAgency" to referralAgency,
        "notes" to notes,
        "recordedByName" to recordedByName,
        "recordedByNip" to recordedByNip,
        "recordedByRole" to recordedByRole,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt,
        "syncStatus" to STATUS_SENT_CLOUD
    )

    companion object {
        private const val TAG = "RflDviManager"
        const val COLLECTION_RFL_DVI = "missing_person_rfl_dvi_records"
        const val STATUS_PENDING_RELAY = "PENDING_RELAY"
        const val STATUS_SENT_CLOUD = "SENT_CLOUD"

        fun createDefault(context: Context): MissingPersonRflDviManager {
            val appCtx = context.applicationContext ?: context
            val dao = AppDatabase.getInstance(appCtx).missingPersonRflDviDao()
            return MissingPersonRflDviManager(
                dao = dao,
                firestoreProvider = {
                    FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull()
                }
            )
        }

        fun buildSafePublicMatches(
            records: List<MissingPersonRflDviEntity>,
            query: String
        ): List<RflPublicSafeMatch> {
            val q = query.trim().lowercase()
            return records.filter { rec ->
                if (q.isBlank()) true
                else rec.caseId.lowercase().contains(q) ||
                    rec.fullName.lowercase().contains(q) ||
                    rec.district.lowercase().contains(q) ||
                    rec.currentPoskoName.lowercase().contains(q)
            }.map { rec ->
                RflPublicSafeMatch(
                    caseId = rec.caseId,
                    maskedName = RflDviEvaluator.maskNameForPublicSearch(rec.fullName),
                    ageGroupLabel = RflDviEvaluator.ageGroupLabel(rec.ageYears),
                    genderLabel = GenderCategory.fromCode(rec.gender).label,
                    categoryLabel = MissingCaseCategory.fromCode(rec.caseCategory).shortLabel,
                    statusLabel = MissingCaseStatus.fromCode(rec.status).shortLabel,
                    district = rec.district,
                    lastSeenDateIso = rec.lastSeenDateIso,
                    poskoDetectedLabel = rec.currentPoskoName.ifBlank { "Belum terdeteksi di posko" },
                    referralLabel = ReferralAgency.fromCode(rec.referralAgency).label
                )
            }
        }

        fun buildAntemortemHandoverText(record: MissingPersonRflDviEntity): String {
            val readiness = RflDviEvaluator.assessAntemortemReadiness(
                hasFingerprintRef = record.amHasFingerprintRef,
                hasDentalRecord = record.amHasDentalRecord,
                hasDnaFamilySample = record.amHasDnaFamilySample,
                physicalMarks = record.amPhysicalMarks,
                clothingAndProperty = record.amClothingAndProperty,
                medicalNotes = record.amMedicalNotes
            )
            return buildString {
                appendLine("FORMULIR ANTE-MORTEM AWAL (REFERENSI MERAH/PINK)")
                appendLine("Dasar Hukum: Perkap No. 12/2011 & Perkap No. 5/2014 • Kode Arsip 300.2.6")
                appendLine("Klasifikasi: RAHASIA / DATA SPESIFIK (UU PDP No. 27/2022 Ps. 4 ayat 2)")
                appendLine("----------------------------------------")
                appendLine("ID Kasus        : ${record.caseId}")
                appendLine("Kategori        : ${MissingCaseCategory.fromCode(record.caseCategory).displayLabel}")
                appendLine("Fase DVI        : ${DviReconciliationStage.fromCode(record.dviStage).displayLabel}")
                appendLine("Rujukan Instansi: ${ReferralAgency.fromCode(record.referralAgency).label}")
                appendLine("Nama Lengkap    : ${record.fullName}")
                appendLine("Usia / Gender   : ${record.ageYears} th / ${GenderCategory.fromCode(record.gender).label}")
                appendLine("Lokasi Terakhir : ${record.lastSeenLocation}, Kec. ${record.district} (${record.lastSeenDateIso})")
                appendLine("Pelapor / Relasi: ${record.reporterName} (${record.reporterRelation})")
                appendLine("Kontak Pelapor  : ${record.reporterPhone.ifBlank { "-" }}")
                appendLine("Persetujuan PDP : ${if (record.pdpConsentGranted) "YA (Tercatat)" else "BELUM"}")
                appendLine("----------------------------------------")
                appendLine("KESIAPAN REKONSILIASI: ${readiness.level.label}")
                appendLine("• Sidik Jari (e-KTP/Ijazah) : ${if (record.amHasFingerprintRef) "TERSEDIA" else "TIDAK"}")
                appendLine("• Rekam Gigi / Odontologi   : ${if (record.amHasDentalRecord) "TERSEDIA" else "TIDAK"}")
                appendLine("• Sampel Pembanding DNA     : ${if (record.amHasDnaFamilySample) "TERSEDIA" else "TIDAK"}")
                appendLine("• Golongan Darah            : ${record.amBloodType}")
                appendLine("• Ciri Fisik/Tato/Bekas Luka: ${record.amPhysicalMarks.ifBlank { "-" }}")
                appendLine("• Pakaian & Properti Terakhir: ${record.amClothingAndProperty.ifBlank { "-" }}")
                appendLine("• Riwayat Medis / Obat      : ${record.amMedicalNotes.ifBlank { "-" }}")
                appendLine("----------------------------------------")
                appendLine("Dicatat oleh: ${record.recordedByName} (${record.recordedByRole})")
                appendLine("Waktu: ${RflDviEvaluator.formatTimestampWib(record.updatedAt)}")
            }
        }

        fun countAntemortemReady(records: List<MissingPersonRflDviEntity>): Int =
            records.count {
                val res = RflDviEvaluator.assessAntemortemReadiness(
                    hasFingerprintRef = it.amHasFingerprintRef,
                    hasDentalRecord = it.amHasDentalRecord,
                    hasDnaFamilySample = it.amHasDnaFamilySample,
                    physicalMarks = it.amPhysicalMarks,
                    clothingAndProperty = it.amClothingAndProperty,
                    medicalNotes = it.amMedicalNotes
                )
                res.level != AntemortemReadinessLevel.NEEDS_MORE_DATA
            }
    }
}
