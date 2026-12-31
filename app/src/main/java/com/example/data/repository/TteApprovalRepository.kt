package com.example.data.repository

import android.content.Context
import com.example.util.setMergeWithVersion
import com.example.util.setWithVersion
import android.net.Uri
import android.util.Log
import com.example.data.api.FirebaseStorageEOfficeUploader
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.data.local.PersonnelAuditLogEntity
import com.example.model.DigitalSignatureRecord
import com.example.model.EOfficeMailRecord
import com.example.model.EOfficeMailStatus
import com.example.model.EOfficeMailType
import com.example.model.EOfficeOfficerOption
import com.example.model.SignatureRequestRecord
import com.example.model.SignatureRequestStatus
import com.example.model.TteDocumentCategory
import com.example.model.TteDocumentDraftSpec
import com.example.model.TteWorkflowStatus
import com.example.security.UserRole
import com.example.training.SandboxTrainingManager
import com.example.util.EOfficeNotificationHelper
import com.example.util.QrCodeGenerator
import com.example.util.SuratKeluarPdfGenerator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Repository Alur Persetujuan Tanda Tangan Elektronik (TTE) QR Code (`signature_requests`).
 *
 * Prinsip Keamanan:
 * 1. TTE QR tidak pernah menempel otomatis saat Operator membuat dokumen.
 * 2. Operator mengajukan permohonan ke ASN/Pejabat berwenang -> status `PENDING`.
 * 3. Pejabat menerima notifikasi & banner `"Anda memiliki [X] dokumen yang menunggu TTE."`
 *    secara real-time lewat listener Firestore `signature_requests`.
 * 4. Setelah verifikasi 2FA (Biometrik / PIN pribadi), "Setujui & TTE" menempelkan QR Code
 *    ke pojok kanan bawah PDF asli, mengunggah PDF baru ke Firebase Storage, mencatat
 *    `digital_signatures/{doc_id}` sebagai `VALID`, memperbarui `signature_requests` -> `APPROVED`,
 *    dan mengirim notifikasi balik ke Operator.
 */
class TteApprovalRepository private constructor(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _allRequests = MutableStateFlow<List<SignatureRequestRecord>>(
        run {
            val auth = OfficerAuthManager(appContext)
            when {
                auth.isDemoSession() -> buildDemoSignatureRequests()
                auth.isOfficerLoggedIn() -> loadLocalCache()
                else -> emptyList()
            }
        }
    )
    val allRequests: StateFlow<List<SignatureRequestRecord>> = _allRequests.asStateFlow()

    private val _pendingForCurrentSignatory = MutableStateFlow<List<SignatureRequestRecord>>(emptyList())
    val pendingForCurrentSignatory: StateFlow<List<SignatureRequestRecord>> = _pendingForCurrentSignatory.asStateFlow()

    private val _historyForCurrentSignatory = MutableStateFlow<List<SignatureRequestRecord>>(emptyList())
    val historyForCurrentSignatory: StateFlow<List<SignatureRequestRecord>> = _historyForCurrentSignatory.asStateFlow()

    private val _mySubmittedRequests = MutableStateFlow<List<SignatureRequestRecord>>(emptyList())
    val mySubmittedRequests: StateFlow<List<SignatureRequestRecord>> = _mySubmittedRequests.asStateFlow()

    private val _requiresFirebaseAuth = MutableStateFlow(!isFirebaseSignedIn())
    val requiresFirebaseAuth: StateFlow<Boolean> = _requiresFirebaseAuth.asStateFlow()

    private var requestListener: ListenerRegistration? = null
    private var authStateListener: FirebaseAuth.AuthStateListener? = null

    init {
        attachAuthStateListener()
        startRealtimeListener()
        recomputeForActiveOfficer(_allRequests.value)
    }

    private fun isFirebaseSignedIn(): Boolean {
        return try {
            FirebaseAuth.getInstance().currentUser != null
        } catch (_: Throwable) {
            false
        }
    }

    private fun attachAuthStateListener() {
        if (authStateListener != null) return
        try {
            val auth = FirebaseAuth.getInstance()
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                val officerAuth = OfficerAuthManager(appContext)
                if (officerAuth.isDemoSession()) {
                    loadDemoSandboxRequests()
                    return@AuthStateListener
                }
                val signedIn = firebaseAuth.currentUser != null
                _requiresFirebaseAuth.value = !signedIn
                if (signedIn && officerAuth.isOfficerLoggedIn()) {
                    startRealtimeListener()
                } else if (!signedIn) {
                    detachRequestListener()
                }
            }
            authStateListener = listener
            auth.addAuthStateListener(listener)
        } catch (_: Throwable) {
        }
    }

    private fun detachRequestListener() {
        try {
            requestListener?.remove()
        } catch (_: Throwable) {
        } finally {
            requestListener = null
        }
    }

    fun clearConfidentialCache() {
        detachRequestListener()
        _allRequests.value = emptyList()
        _pendingForCurrentSignatory.value = emptyList()
        _historyForCurrentSignatory.value = emptyList()
        _mySubmittedRequests.value = emptyList()
        _requiresFirebaseAuth.value = !isFirebaseSignedIn()
        try {
            prefs.edit().remove(KEY_CACHE_REQUESTS).apply()
        } catch (_: Throwable) {
        }
    }

    private fun buildDemoSignatureRequests(): List<SignatureRequestRecord> {
        val now = System.currentTimeMillis()
        val today = EOfficeMailRecord.todayIsoDate(now)
        val demoNip = SignatureRequestRecord.normalizeNip(OfficerAuthManager.DEMO_OFFICER_NIP)
        return listOf(
            SignatureRequestRecord(
                id = "DEMO_TTE_REQ_001",
                docId = "demo-tte-001",
                docTitle = "[CONTOH DEMO] Laporan Harian Pusdalops-PB • 300.2.3/024/DEMO/2026",
                pdfUrl = "",
                requestedBy = demoNip,
                targetSignatory = demoNip,
                status = SignatureRequestStatus.PENDING,
                timestampMillis = now - 1_800_000L,
                mailId = "DEMO_OUT_001",
                mailType = TteDocumentCategory.LAPORAN_HARIAN,
                nomorSurat = "300.2.3/024/DEMO/2026",
                perihal = "[CONTOH DEMO] Pengesahan Berjenjang Laporan Harian Situasi & Peringatan Dini Cuaca",
                pengirimTujuan = "Pimpinan BPBD (Simulasi Sandbox)",
                tanggal = today,
                requestedByName = "Operator Pusdalops (Simulasi)",
                requestedByRole = "Operator Pusdalops-PB",
                targetSignatoryName = OfficerAuthManager.DEMO_OFFICER_NAME,
                targetSignatoryJabatan = "Supervisor BPBD (Demo Sandbox)",
                targetSignatoryRole = OfficerAuthManager.DEMO_OFFICER_ROLE,
                createdAtMillis = now - 1_800_000L
            ),
            SignatureRequestRecord(
                id = "DEMO_TTE_REQ_002",
                docId = "demo-tte-002",
                docTitle = "[CONTOH DEMO] SPT Respon Cepat TRC • 090/011/SPT-DEMO/2026",
                pdfUrl = "",
                requestedBy = demoNip,
                targetSignatory = demoNip,
                status = SignatureRequestStatus.APPROVED,
                timestampMillis = now - 7_200_000L,
                mailId = "DEMO_SPT_001",
                mailType = TteDocumentCategory.SPT_TRC,
                nomorSurat = "090/011/SPT-DEMO/2026",
                perihal = "[CONTOH DEMO] Surat Perintah Tugas Kaji Cepat Lapangan Tim Reaksi Cepat (TRC)",
                pengirimTujuan = "Regu TRC BPBD (Simulasi)",
                tanggal = today,
                requestedByName = "Koord. Administrasi (Simulasi)",
                requestedByRole = "Koord. Administrasi",
                targetSignatoryName = OfficerAuthManager.DEMO_OFFICER_NAME,
                targetSignatoryJabatan = "Supervisor BPBD (Demo Sandbox)",
                targetSignatoryRole = OfficerAuthManager.DEMO_OFFICER_ROLE,
                approvedAtMillis = now - 5_400_000L,
                authFactor = "SANDBOX_DEMO",
                createdAtMillis = now - 7_200_000L
            )
        )
    }

    private fun loadDemoSandboxRequests() {
        detachRequestListener()
        _requiresFirebaseAuth.value = false
        val demoList = buildDemoSignatureRequests()
        _allRequests.value = demoList
        recomputeForActiveOfficer(demoList)
    }

    fun startRealtimeListener() {
        val officerAuth = OfficerAuthManager(appContext)
        if (officerAuth.isDemoSession()) {
            loadDemoSandboxRequests()
            return
        }
        if (!officerAuth.isOfficerLoggedIn()) {
            detachRequestListener()
            return
        }
        val firebaseSignedIn = isFirebaseSignedIn()
        _requiresFirebaseAuth.value = !firebaseSignedIn
        if (!firebaseSignedIn) {
            detachRequestListener()
            return
        }
        val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrNull() ?: return
        if (requestListener != null) return
        try {
            requestListener = db.collection(SignatureRequestRecord.COLLECTION_SIGNATURE_REQUESTS)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(TAG, "signature_requests listener error: ${error.message}")
                        if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                            detachRequestListener()
                            _requiresFirebaseAuth.value = true
                        }
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        _requiresFirebaseAuth.value = false
                        val parsed = snapshot.documents.mapNotNull { doc ->
                            val data = doc.data ?: return@mapNotNull null
                            SignatureRequestRecord.fromMap(doc.id, data)
                        }.sortedByDescending { it.timestampMillis }
                        _allRequests.value = parsed
                        saveLocalCache(parsed)
                        recomputeForActiveOfficer(parsed)
                    }
                }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal memasang listener signature_requests: ${e.message}")
        }
    }

    fun refreshForActiveOfficer() {
        recomputeForActiveOfficer(_allRequests.value)
    }

    fun findLatestRequestForDocument(documentKey: String): SignatureRequestRecord? {
        val key = documentKey.trim()
        if (key.isBlank()) return null
        return _allRequests.value.firstOrNull { it.mailId.equals(key, ignoreCase = true) }
    }

    fun findAllRequestsForDocument(documentKey: String): List<SignatureRequestRecord> {
        val key = documentKey.trim()
        if (key.isBlank()) return emptyList()
        return _allRequests.value.filter { it.mailId.equals(key, ignoreCase = true) }
    }

    fun findApprovedRequestForDocument(documentKey: String): SignatureRequestRecord? {
        val key = documentKey.trim()
        if (key.isBlank()) return null
        return _allRequests.value.firstOrNull {
            it.mailId.equals(key, ignoreCase = true) && it.isApproved
        }
    }

    /**
     * Mengajukan dokumen dengan 2, 3, 4 atau lebih Penandatangan sekaligus (Auto-Request Sekaligus)
     * kepada masing-masing akun ASN terkait (`target_signatory` = NIP 18 digit ASN bersangkutan).
     * Draf PDF dibuat & diunggah 1 kali ke Firebase Storage, lalu setiap slot penandatangan
     * dibuatkan dokumen `signature_requests` (`status = PENDING`) secara simultan agar notifikasi
     * permintaan TTE langsung muncul HANYA pada akun ASN yang bersangkutan.
     */
    suspend fun submitMultiSignatoryDocumentForTteApproval(
        spec: TteDocumentDraftSpec,
        signatoryAssignments: List<Pair<com.example.model.TteSignatoryTarget, EOfficeOfficerOption>>,
        actorName: String,
        actorNip: String,
        actorRole: String
    ): Result<List<SignatureRequestRecord>> = withContext(Dispatchers.IO) {
        if (OfficerAuthManager.isDemoSessionActive(appContext)) {
            return@withContext Result.failure(
                SecurityException("Mode Demo Sandbox: Pengajuan TTE ke server dokumen resmi BPBD Mukomuko dinonaktifkan.")
            )
        }
        if (!isFirebaseSignedIn()) {
            _requiresFirebaseAuth.value = true
            return@withContext Result.failure(
                SecurityException("Sesi Google Petugas belum terhubung. Hubungkan Akun Google Petugas untuk mengajukan TTE.")
            )
        }
        val authMgr = OfficerAuthManager(appContext)
        val isDemoOrSandbox = OfficerAuthManager.isDemoSessionActive(appContext) ||
            SandboxTrainingManager.isSandboxModeActive()
        val isAdminAuditSession = !isDemoOrSandbox && authMgr.isAdministratorSessionActive()
        val isMasterAdmin = !isDemoOrSandbox && authMgr.isAdminLoggedIn()
        val isLaporanHarianDoc = spec.category.trim().equals(TteDocumentCategory.LAPORAN_HARIAN, ignoreCase = true)
        if (!UserRole.canRequestTteForDocument(
                role = actorRole,
                category = spec.category,
                isAdminSessionActive = isAdminAuditSession,
                isMasterAdminLoggedIn = isMasterAdmin
            )
        ) {
            return@withContext Result.failure(
                SecurityException(
                    if (isLaporanHarianDoc) {
                        "Tertib Administrasi: Pengajuan QR TTE Laporan Harian Pusdalops hanya dapat dilakukan oleh Operator Pusdalops atau Sesi Admin untuk Audit."
                    } else {
                        "Pengajuan QR TTE hanya dapat dilakukan oleh akun Petugas Resmi BPBD."
                    }
                )
            )
        }
        if (signatoryAssignments.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Daftar penandatangan dokumen tidak boleh kosong.")
            )
        }
        val cleanDocKey = spec.documentKey.trim().take(128)
        if (cleanDocKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Identitas dokumen TTE tidak valid."))
        }

        signatoryAssignments.forEach { (slot, officer) ->
            if (!UserRole.canSignTte(officer.role)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Akun tujuan (${officer.fullName} - ${slot.roleLabel}) tidak berwenang menandatangani TTE.")
                )
            }
            val cleanNip = SignatureRequestRecord.normalizeNip(officer.nip)
            if (cleanNip.isBlank()) {
                return@withContext Result.failure(
                    IllegalArgumentException("NIP ASN penandatangan untuk ${slot.roleLabel} wajib valid.")
                )
            }
        }

        // Saring hanya slot penandatangan yang belum PENDING dan belum APPROVED pada dokumen ini
        val existingForDoc = _allRequests.value.filter { it.mailId.equals(cleanDocKey, ignoreCase = true) }
        val slotsToSubmit = signatoryAssignments.filter { (slot, officer) ->
            val targetNip = SignatureRequestRecord.normalizeNip(officer.nip)
            val slotTag = "[SLOT:${slot.slotKey.uppercase()}]"
            val alreadyActive = existingForDoc.any { req ->
                (req.isPending || req.isApproved) && (
                    req.targetSignatoryJabatan.contains(slotTag, ignoreCase = true) ||
                        (SignatureRequestRecord.normalizeNip(req.targetSignatory).equals(targetNip, ignoreCase = true) &&
                            req.targetSignatoryJabatan.contains(slot.roleLabel.take(18), ignoreCase = true))
                    )
            }
            !alreadyActive
        }

        if (slotsToSubmit.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("Seluruh penandatangan pada dokumen ini sudah diajukan (Menunggu Persetujuan / Disetujui).")
            )
        }

        // Gunakan URL PDF terbaru jika sebagian pejabat sudah menyetujui, atau buat & unggah draf baru sekali
        val existingPdfUrl = existingForDoc
            .filter { it.isApproved && it.signedPdfUrl.isNotBlank() }
            .maxByOrNull { it.approvedAtMillis }
            ?.signedPdfUrl
            ?: existingForDoc.firstOrNull { it.pdfUrl.isNotBlank() }?.pdfUrl

        val draftDownloadUrl = if (!existingPdfUrl.isNullOrBlank()) {
            existingPdfUrl
        } else {
            val draftFile = try {
                spec.generateDraftPdfFile()
            } catch (t: Throwable) {
                return@withContext Result.failure(
                    IllegalStateException("Gagal menyusun draf PDF dokumen untuk TTE: ${t.localizedMessage ?: "Kesalahan PDF"}", t)
                )
            }
            if (!draftFile.exists() || draftFile.length() <= 0L) {
                return@withContext Result.failure(IllegalStateException("Berkas draf PDF kosong dan tidak dapat diajukan TTE."))
            }
            val uploadRes = FirebaseStorageEOfficeUploader.uploadMailAttachment(
                context = appContext,
                uri = Uri.fromFile(draftFile),
                mailType = EOfficeMailType.OUTGOING,
                mailId = cleanDocKey.take(64)
            )
            uploadRes.getOrElse { err ->
                return@withContext Result.failure(err)
            }.downloadUrl
        }

        val baseNow = System.currentTimeMillis()
        val safeCategory = spec.category.trim().uppercase().take(32).ifBlank { TteDocumentCategory.OUTGOING_MAIL }
        val isLaporanHarian = safeCategory == TteDocumentCategory.LAPORAN_HARIAN
        val isAdminAuditRequest = isLaporanHarian &&
            (!UserRole.canRequestTte(actorRole) || isAdminAuditSession || isMasterAdmin)
        val cleanOperatorNip = SignatureRequestRecord.normalizeNip(actorNip)
            .ifBlank {
                if (isAdminAuditRequest) "ADMIN_AUDIT"
                else "OP_${actorName.trim().take(16)}"
            }
        val effectiveRequestedByRole = if (isAdminAuditRequest) {
            val baseRole = actorRole.trim().ifBlank { "Administrator" }
            if (baseRole.contains("Audit", ignoreCase = true)) {
                baseRole.take(80)
            } else {
                "$baseRole (Audit)".take(80)
            }
        } else {
            actorRole.trim().ifBlank { "Operator Pusdalops-PB" }.take(80)
        }
        val totalSlotsCount = signatoryAssignments.size

        return@withContext try {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrThrow()
            val createdRecords = mutableListOf<SignatureRequestRecord>()

            slotsToSubmit.forEachIndexed { idx, (slot, officer) ->
                val ts = baseNow + idx
                val requestId = "TTE_REQ_${ts}_${UUID.randomUUID().toString().take(6)}"
                val tteDocId = UUID.randomUUID().toString()
                val cleanTargetNip = SignatureRequestRecord.normalizeNip(officer.nip)
                val slotOrder = signatoryAssignments.indexOfFirst { it.first.slotKey == slot.slotKey } + 1
                val jabatanWithSlot = "${slot.roleLabel.trim()} [SLOT:${slot.slotKey.uppercase()}]".take(150)
                val titleWithSlot = if (totalSlotsCount > 1) {
                    "${spec.docTitle.trim()} • TTD #$slotOrder/${totalSlotsCount} (${slot.roleLabel.trim()})".take(240)
                } else {
                    spec.docTitle.trim().ifBlank { "${TteDocumentCategory.toDisplayLabel(safeCategory)} • ${spec.nomorSurat}" }.take(240)
                }

                val record = SignatureRequestRecord(
                    id = requestId,
                    docId = tteDocId,
                    docTitle = titleWithSlot,
                    pdfUrl = draftDownloadUrl,
                    requestedBy = cleanOperatorNip,
                    targetSignatory = cleanTargetNip,
                    status = SignatureRequestStatus.PENDING,
                    timestampMillis = ts,
                    mailId = cleanDocKey,
                    mailType = safeCategory,
                    nomorSurat = spec.nomorSurat.trim().take(120),
                    perihal = spec.perihal.trim().take(500),
                    pengirimTujuan = spec.pengirimTujuan.trim().take(200),
                    tanggal = spec.tanggal.trim().ifBlank { EOfficeMailRecord.todayIsoDate(baseNow) }.take(40),
                    requestedByName = actorName.trim().ifBlank {
                        if (isAdminAuditRequest) "Administrator Pusdalops-PB" else "Petugas Pusdalops-PB"
                    }.take(150),
                    requestedByRole = effectiveRequestedByRole,
                    targetSignatoryName = officer.fullName.trim().take(150),
                    targetSignatoryJabatan = jabatanWithSlot,
                    targetSignatoryRole = officer.role.trim().ifBlank { slot.role.ifBlank { "Pengawas" } }.take(80),
                    verifyUrl = QrCodeGenerator.buildVerifyUrl(tteDocId),
                    createdAtMillis = ts
                )

                db.collection(SignatureRequestRecord.COLLECTION_SIGNATURE_REQUESTS)
                    .document(requestId)
                    .setWithVersion(record.toCreateFirestoreMap())
                    .await()
                createdRecords.add(record)
            }

            val createdIds = createdRecords.map { it.id }.toSet()
            val updatedList = (createdRecords + _allRequests.value.filterNot { it.id in createdIds })
                .sortedByDescending { it.timestampMillis }
            _allRequests.value = updatedList
            saveLocalCache(updatedList)
            recomputeForActiveOfficer(updatedList)
            if (isAdminAuditRequest) {
                recordAdminAuditTteSubmission(
                    spec = spec,
                    actorName = actorName,
                    actorNip = cleanOperatorNip,
                    effectiveRole = effectiveRequestedByRole,
                    targetSummary = createdRecords.joinToString(", ") { it.targetSignatoryName },
                    requestCount = createdRecords.size
                )
            }
            Result.success(createdRecords)
        } catch (t: Throwable) {
            Log.e(TAG, "submitMultiSignatoryDocumentForTteApproval failed: ${t.message}", t)
            Result.failure(
                IllegalStateException("Gagal mengirim pengajuan TTE simultan ke Firestore: ${t.localizedMessage ?: "Kesalahan jaringan"}", t)
            )
        }
    }

    /**
     * Mengajukan dokumen resmi BPBD (SPT TRC, Surat Jalan Logistik, Surat Tugas Relawan,
     * Laporan Harian, DaLA, Stock Opname, Tren Bencana, Direktori Relawan, SOP) ke alur
     * persetujuan TTE QR Pejabat. Draf PDF dikompresi otomatis <= 5 MB lalu diunggah ke
     * Firebase Storage sebelum dicatat di `signature_requests` berstatus `PENDING`.
     */
    suspend fun submitDocumentForTteApproval(
        spec: TteDocumentDraftSpec,
        targetSignatory: EOfficeOfficerOption,
        actorName: String,
        actorNip: String,
        actorRole: String
    ): Result<SignatureRequestRecord> = withContext(Dispatchers.IO) {
        if (OfficerAuthManager.isDemoSessionActive(appContext)) {
            return@withContext Result.failure(
                SecurityException("Mode Demo Sandbox: Pengajuan TTE ke server dokumen resmi BPBD Mukomuko dinonaktifkan.")
            )
        }
        if (!isFirebaseSignedIn()) {
            _requiresFirebaseAuth.value = true
            return@withContext Result.failure(
                SecurityException("Sesi Google Petugas belum terhubung. Hubungkan Akun Google Petugas untuk mengajukan TTE.")
            )
        }
        val authMgr = OfficerAuthManager(appContext)
        val isDemoOrSandbox = OfficerAuthManager.isDemoSessionActive(appContext) ||
            SandboxTrainingManager.isSandboxModeActive()
        val isAdminAuditSession = !isDemoOrSandbox && authMgr.isAdministratorSessionActive()
        val isMasterAdmin = !isDemoOrSandbox && authMgr.isAdminLoggedIn()
        val isLaporanHarianDoc = spec.category.trim().equals(TteDocumentCategory.LAPORAN_HARIAN, ignoreCase = true)
        if (!UserRole.canRequestTteForDocument(
                role = actorRole,
                category = spec.category,
                isAdminSessionActive = isAdminAuditSession,
                isMasterAdminLoggedIn = isMasterAdmin
            )
        ) {
            return@withContext Result.failure(
                SecurityException(
                    if (isLaporanHarianDoc) {
                        "Tertib Administrasi: Pengajuan QR TTE Laporan Harian Pusdalops hanya dapat dilakukan oleh Operator Pusdalops atau Sesi Admin untuk Audit."
                    } else {
                        "Pengajuan QR TTE hanya dapat dilakukan oleh akun Petugas Resmi BPBD."
                    }
                )
            )
        }
        if (!UserRole.canSignTte(targetSignatory.role)) {
            return@withContext Result.failure(
                IllegalArgumentException("Pejabat tujuan (${targetSignatory.fullName}) tidak berwenang menandatangani TTE.")
            )
        }
        val cleanDocKey = spec.documentKey.trim().take(128)
        if (cleanDocKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Identitas dokumen TTE tidak valid."))
        }
        val cleanTargetNip = SignatureRequestRecord.normalizeNip(targetSignatory.nip)
        if (cleanTargetNip.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("NIP Pejabat penandatangan wajib valid."))
        }
        val existingPending = _allRequests.value.firstOrNull {
            it.mailId.equals(cleanDocKey, ignoreCase = true) &&
                it.isPending &&
                SignatureRequestRecord.normalizeNip(it.targetSignatory).equals(cleanTargetNip, ignoreCase = true)
        }
        if (existingPending != null) {
            return@withContext Result.failure(
                IllegalStateException("Dokumen ini sedang Menunggu Persetujuan TTE dari ${existingPending.targetSignatoryName}.")
            )
        }

        val draftFile = try {
            spec.generateDraftPdfFile()
        } catch (t: Throwable) {
            return@withContext Result.failure(
                IllegalStateException("Gagal menyusun draf PDF dokumen untuk TTE: ${t.localizedMessage ?: "Kesalahan PDF"}", t)
            )
        }
        if (!draftFile.exists() || draftFile.length() <= 0L) {
            return@withContext Result.failure(IllegalStateException("Berkas draf PDF kosong dan tidak dapat diajukan TTE."))
        }

        val uploadRes = FirebaseStorageEOfficeUploader.uploadMailAttachment(
            context = appContext,
            uri = Uri.fromFile(draftFile),
            mailType = EOfficeMailType.OUTGOING,
            mailId = cleanDocKey.take(64)
        )
        val uploadedDraft = uploadRes.getOrElse { err ->
            return@withContext Result.failure(err)
        }

        val now = System.currentTimeMillis()
        val requestId = "TTE_REQ_${now}_${UUID.randomUUID().toString().take(6)}"
        val tteDocId = UUID.randomUUID().toString()
        val safeCategory = spec.category.trim().uppercase().take(32).ifBlank { TteDocumentCategory.OUTGOING_MAIL }
        val isLaporanHarian = safeCategory == TteDocumentCategory.LAPORAN_HARIAN
        val isAdminAuditRequest = isLaporanHarian &&
            (!UserRole.canRequestTte(actorRole) || isAdminAuditSession || isMasterAdmin)
        val cleanOperatorNip = SignatureRequestRecord.normalizeNip(actorNip)
            .ifBlank {
                if (isAdminAuditRequest) "ADMIN_AUDIT"
                else "OP_${actorName.trim().take(16)}"
            }
        val effectiveRequestedByRole = if (isAdminAuditRequest) {
            val baseRole = actorRole.trim().ifBlank { "Administrator" }
            if (baseRole.contains("Audit", ignoreCase = true)) {
                baseRole.take(80)
            } else {
                "$baseRole (Audit)".take(80)
            }
        } else {
            actorRole.trim().ifBlank { "Operator Pusdalops-PB" }.take(80)
        }
        val isDevPersonalDoc = spec.isDeveloperPersonalDocument ||
            TteDocumentCategory.isDeveloperDocumentKey(cleanDocKey, safeCategory)
        val isFormRapidDoc = TteDocumentCategory.isFormRapidTrc(cleanDocKey, safeCategory)

        val record = SignatureRequestRecord(
            id = requestId,
            docId = tteDocId,
            docTitle = spec.docTitle.trim().ifBlank { "${TteDocumentCategory.toDisplayLabel(safeCategory)} • ${spec.nomorSurat}" }.take(240),
            pdfUrl = uploadedDraft.downloadUrl,
            requestedBy = cleanOperatorNip,
            targetSignatory = cleanTargetNip,
            status = SignatureRequestStatus.PENDING,
            timestampMillis = now,
            mailId = cleanDocKey,
            mailType = safeCategory,
            nomorSurat = spec.nomorSurat.trim().take(120),
            perihal = spec.perihal.trim().take(500),
            pengirimTujuan = spec.pengirimTujuan.trim().take(200),
            tanggal = spec.tanggal.trim().ifBlank { EOfficeMailRecord.todayIsoDate(now) }.take(40),
            requestedByName = actorName.trim().ifBlank {
                if (isAdminAuditRequest) "Administrator Pusdalops-PB" else "Petugas Pusdalops-PB"
            }.take(150),
            requestedByRole = effectiveRequestedByRole,
            targetSignatoryName = if (isDevPersonalDoc) {
                TteDocumentCategory.DEVELOPER_PERSONAL_NAME
            } else {
                targetSignatory.fullName.trim().take(150)
            },
            targetSignatoryJabatan = when {
                isDevPersonalDoc -> TteDocumentCategory.DEVELOPER_JABATAN_LABEL
                isFormRapidDoc -> TteDocumentCategory.KETUA_TRC_JABATAN_LABEL
                else -> buildJabatanLabel(targetSignatory).take(150)
            },
            targetSignatoryRole = when {
                isDevPersonalDoc -> TteDocumentCategory.DEVELOPER_ROLE_TITLE
                isFormRapidDoc -> TteDocumentCategory.KETUA_TRC_JABATAN_LABEL
                else -> targetSignatory.role.trim().take(80)
            },
            verifyUrl = QrCodeGenerator.buildVerifyUrl(tteDocId),
            createdAtMillis = now
        )

        return@withContext try {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrThrow()
            db.collection(SignatureRequestRecord.COLLECTION_SIGNATURE_REQUESTS)
                .document(requestId)
                .setWithVersion(record.toCreateFirestoreMap())
                .await()

            val updatedList = (listOf(record) + _allRequests.value.filterNot { it.id == requestId })
                .sortedByDescending { it.timestampMillis }
            _allRequests.value = updatedList
            saveLocalCache(updatedList)
            recomputeForActiveOfficer(updatedList)
            if (isAdminAuditRequest) {
                recordAdminAuditTteSubmission(
                    spec = spec,
                    actorName = actorName,
                    actorNip = cleanOperatorNip,
                    effectiveRole = effectiveRequestedByRole,
                    targetSummary = record.targetSignatoryName,
                    requestCount = 1
                )
            }
            Result.success(record)
        } catch (t: Throwable) {
            Log.e(TAG, "submitDocumentForTteApproval failed: ${t.message}", t)
            Result.failure(
                IllegalStateException("Gagal mengirim pengajuan TTE ke Firestore: ${t.localizedMessage ?: "Kesalahan jaringan"}", t)
            )
        }
    }

    private suspend fun recordAdminAuditTteSubmission(
        spec: TteDocumentDraftSpec,
        actorName: String,
        actorNip: String,
        effectiveRole: String,
        targetSummary: String,
        requestCount: Int
    ) {
        runCatching {
            val now = System.currentTimeMillis()
            val dao = AppDatabase.getInstance(appContext).auditLogDao()
            dao.insertAuditLog(
                PersonnelAuditLogEntity(
                    nip = actorNip.trim().ifBlank { "ADMIN_AUDIT" },
                    name = actorName.trim().ifBlank { "Administrator Pusdalops-PB" },
                    role = effectiveRole.take(80),
                    shift = "Audit QR TTE Lap. Harian ($requestCount target)",
                    action = "TTE_AUDIT_LAPORAN_HARIAN",
                    timestamp = now,
                    deviceInfo = "[AUDIT] Dok: ${spec.documentKey.take(64)} • Nomor: ${spec.nomorSurat.take(40)} • Target: ${targetSummary.take(120)}"
                )
            )
        }.onFailure { err ->
            Log.w(TAG, "Gagal mencatat audit log pengajuan TTE Sesi Admin: ${err.message}")
        }
    }

    suspend fun submitSignatureRequest(
        mail: EOfficeMailRecord,
        targetSignatory: EOfficeOfficerOption,
        actorName: String,
        actorNip: String,
        actorRole: String
    ): Result<SignatureRequestRecord> = withContext(Dispatchers.IO) {
        if (OfficerAuthManager.isDemoSessionActive(appContext)) {
            return@withContext Result.failure(
                SecurityException("Mode Demo Sandbox: Pengajuan TTE ke server dokumen resmi BPBD Mukomuko dinonaktifkan.")
            )
        }
        if (!isFirebaseSignedIn()) {
            _requiresFirebaseAuth.value = true
            return@withContext Result.failure(
                SecurityException("Sesi Google Petugas belum terhubung. Hubungkan Akun Google Petugas untuk mengajukan TTE.")
            )
        }
        val authMgr = OfficerAuthManager(appContext)
        val isDemoOrSandbox = OfficerAuthManager.isDemoSessionActive(appContext) ||
            SandboxTrainingManager.isSandboxModeActive()
        val isAdminAuditSession = !isDemoOrSandbox && authMgr.isAdministratorSessionActive()
        val isMasterAdmin = !isDemoOrSandbox && authMgr.isAdminLoggedIn()
        if (!UserRole.canRequestTteForDocument(
                role = actorRole,
                category = mail.mailType.name,
                isAdminSessionActive = isAdminAuditSession,
                isMasterAdminLoggedIn = isMasterAdmin
            )
        ) {
            return@withContext Result.failure(
                SecurityException("Pengajuan QR TTE hanya dapat dilakukan oleh akun Petugas Resmi BPBD.")
            )
        }
        if (!UserRole.canSignTte(targetSignatory.role)) {
            return@withContext Result.failure(
                IllegalArgumentException("Pejabat tujuan (${targetSignatory.fullName}) tidak memiliki kewenangan menandatangani TTE.")
            )
        }
        val cleanPdfUrl = mail.fileUrl.trim()
        if (cleanPdfUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Dokumen belum memiliki berkas PDF/lampiran untuk diajukan TTE.")
            )
        }
        val cleanTargetNip = SignatureRequestRecord.normalizeNip(targetSignatory.nip)
        if (cleanTargetNip.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("NIP Pejabat penandatangan wajib valid.")
            )
        }
        val cleanOperatorNip = SignatureRequestRecord.normalizeNip(actorNip)
            .ifBlank { "OP_${actorName.trim().take(16)}" }

        val existingPending = _allRequests.value.firstOrNull {
            it.mailId == mail.id && it.isPending
        }
        if (existingPending != null) {
            return@withContext Result.failure(
                IllegalStateException("Dokumen ini sudah dalam status Menunggu Persetujuan dari ${existingPending.targetSignatoryName}.")
            )
        }

        val now = System.currentTimeMillis()
        val requestId = "TTE_REQ_${now}_${UUID.randomUUID().toString().take(6)}"
        val tteDocId = mail.tteDocId.trim().takeIf { it.isNotBlank() && mail.isTteApproved.not() }
            ?: UUID.randomUUID().toString()
        val docTitle = buildString {
            append(mail.nomorSurat.ifBlank { "Dokumen Tanpa Nomor" })
            if (mail.perihal.isNotBlank()) {
                append(" • ")
                append(mail.perihal.trim())
            }
        }.take(240)

        val record = SignatureRequestRecord(
            id = requestId,
            docId = tteDocId,
            docTitle = docTitle,
            pdfUrl = cleanPdfUrl,
            requestedBy = cleanOperatorNip,
            targetSignatory = cleanTargetNip,
            status = SignatureRequestStatus.PENDING,
            timestampMillis = now,
            mailId = mail.id,
            mailType = mail.mailType.name,
            nomorSurat = mail.nomorSurat,
            perihal = mail.perihal,
            pengirimTujuan = mail.pengirimTujuan,
            tanggal = mail.tanggal,
            requestedByName = actorName.trim().ifBlank { "Operator E-Office" },
            requestedByRole = actorRole.trim().ifBlank { "Operator Pusdalops-PB" },
            targetSignatoryName = targetSignatory.fullName.trim(),
            targetSignatoryJabatan = buildJabatanLabel(targetSignatory),
            targetSignatoryRole = targetSignatory.role.trim(),
            verifyUrl = QrCodeGenerator.buildVerifyUrl(tteDocId),
            createdAtMillis = now
        )

        return@withContext try {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrThrow()
            db.collection(SignatureRequestRecord.COLLECTION_SIGNATURE_REQUESTS)
                .document(requestId)
                .setWithVersion(record.toCreateFirestoreMap())
                .await()

            // Sinkronkan status TTE pada arsip surat keluar jika berasal dari `outgoing_mails`
            if (mail.mailType == EOfficeMailType.OUTGOING && mail.id.isNotBlank()) {
                val mailUpdate = mapOf(
                    "tte_status" to TteWorkflowStatus.PENDING,
                    "tte_request_id" to requestId,
                    "tte_target_signatory" to cleanTargetNip,
                    "tte_target_signatory_name" to targetSignatory.fullName.trim().take(150),
                    "tte_rejection_reason" to "",
                    "updated_at" to now,
                    "updated_by_role" to actorRole.trim().ifBlank { "Operator Pusdalops-PB" }.take(80)
                )
                db.collection(EOfficeMailType.OUTGOING.collectionName)
                    .document(mail.id)
                    .setMergeWithVersion(mailUpdate)
                    .await()

                EOfficeRepository.getInstance(appContext).applyLocalTteUpdate(mail.id, EOfficeMailType.OUTGOING) {
                    it.copy(
                        tteStatus = TteWorkflowStatus.PENDING,
                        tteRequestId = requestId,
                        tteTargetSignatory = cleanTargetNip,
                        tteTargetSignatoryName = targetSignatory.fullName.trim(),
                        tteRejectionReason = "",
                        updatedAtMillis = now,
                        updatedByRole = actorRole.trim()
                    )
                }
            }

            val updatedList = (listOf(record) + _allRequests.value.filterNot { it.id == requestId })
                .sortedByDescending { it.timestampMillis }
            _allRequests.value = updatedList
            saveLocalCache(updatedList)
            recomputeForActiveOfficer(updatedList)
            Result.success(record)
        } catch (t: Throwable) {
            Log.e(TAG, "submitSignatureRequest failed: ${t.message}", t)
            Result.failure(
                IllegalStateException("Gagal mengajukan TTE ke Firestore: ${t.localizedMessage ?: "Kesalahan jaringan"}", t)
            )
        }
    }

    suspend fun approveAndSignRequest(
        request: SignatureRequestRecord,
        actorName: String,
        actorNip: String,
        actorRole: String,
        authFactor: String
    ): Result<SignatureRequestRecord> = withContext(Dispatchers.IO) {
        if (OfficerAuthManager.isDemoSessionActive(appContext)) {
            return@withContext Result.failure(
                SecurityException("Mode Demo Sandbox: Penandatanganan TTE resmi dinonaktifkan agar tidak memodifikasi server BPBD Mukomuko.")
            )
        }
        if (!isFirebaseSignedIn()) {
            _requiresFirebaseAuth.value = true
            return@withContext Result.failure(
                SecurityException("Sesi Google Petugas belum terhubung. Hubungkan Akun Google Petugas sebelum menyetujui TTE.")
            )
        }
        if (!UserRole.canSignTte(actorRole)) {
            return@withContext Result.failure(
                SecurityException("Akses ditolak: Role Anda ($actorRole) tidak berwenang menandatangani TTE.")
            )
        }
        val cleanActorNip = SignatureRequestRecord.normalizeNip(actorNip)
        val cleanTargetNip = SignatureRequestRecord.normalizeNip(request.targetSignatory)
        if (cleanTargetNip.isNotBlank() && !cleanActorNip.equals(cleanTargetNip, ignoreCase = true)) {
            return@withContext Result.failure(
                SecurityException("Dokumen ini ditujukan untuk pejabat NIP $cleanTargetNip, bukan NIP Anda ($cleanActorNip).")
            )
        }
        val cleanFactor = authFactor.trim().uppercase()
        if (cleanFactor != AUTH_FACTOR_BIOMETRIC && cleanFactor != AUTH_FACTOR_PIN) {
            return@withContext Result.failure(
                SecurityException("Verifikasi keamanan 2FA (Biometrik atau PIN Pribadi) wajib diselesaikan sebelum TTE.")
            )
        }
        if (!request.isPending) {
            return@withContext Result.failure(
                IllegalStateException("Permintaan TTE ini sudah diproses sebelumnya (${request.status}).")
            )
        }

        val now = System.currentTimeMillis()
        val effectiveDocId = request.docId.trim().ifBlank { UUID.randomUUID().toString() }
        val verifyUrl = QrCodeGenerator.buildVerifyUrl(effectiveDocId)
        val isDevPersonalDoc = TteDocumentCategory.isDeveloperDocumentKey(request.mailId, request.mailType)
        val isFormRapidDoc = TteDocumentCategory.isFormRapidTrc(request.mailId, request.mailType)
        val signerName = if (isDevPersonalDoc) {
            request.targetSignatoryName.ifBlank { TteDocumentCategory.DEVELOPER_PERSONAL_NAME }
        } else {
            request.targetSignatoryName.ifBlank { actorName.trim() }
        }
        val signerJabatan = when {
            isDevPersonalDoc -> TteDocumentCategory.DEVELOPER_JABATAN_LABEL
            isFormRapidDoc -> TteDocumentCategory.KETUA_TRC_JABATAN_LABEL
            else -> request.targetSignatoryJabatan.ifBlank { actorRole.trim() }
        }
        val signerNip = cleanActorNip.ifBlank { cleanTargetNip }
        val signedDateLabel = DigitalSignatureRecord.formatSignatureDateWib(now)

        val fallbackMail = if (request.mailId.isNotBlank()) {
            EOfficeRepository.getInstance(appContext).outgoingMails.value.find { it.id == request.mailId }
        } else {
            null
        } ?: EOfficeMailRecord(
            id = request.mailId.ifBlank { effectiveDocId },
            mailType = EOfficeMailType.OUTGOING,
            nomorSurat = request.nomorSurat,
            tanggal = request.tanggal.ifBlank { EOfficeMailRecord.todayIsoDate(now) },
            pengirimTujuan = request.pengirimTujuan,
            perihal = request.perihal,
            createdBy = if (isDevPersonalDoc) {
                "${TteDocumentCategory.DEVELOPER_PERSONAL_NAME} (${TteDocumentCategory.DEVELOPER_ROLE_TITLE})"
            } else {
                "${request.requestedByName} (NIP. ${request.requestedBy})"
            }
        )

        // 1. Tempel QR Code tepat di tengah kolom tanda tangan Pejabat pada PDF asli
        // Jika dokumen memiliki beberapa penandatangan (2, 3, 4 penandatangan), gunakan signedPdfUrl terbaru dari
        // penandatangan sebelumnya pada mailId yang sama agar seluruh QR Code terkumpul pada 1 dokumen PDF utuh.
        val latestSignedSiblingUrl = if (request.mailId.isNotBlank()) {
            _allRequests.value
                .filter {
                    it.id != request.id &&
                        it.mailId.equals(request.mailId, ignoreCase = true) &&
                        it.isApproved &&
                        it.signedPdfUrl.isNotBlank()
                }
                .maxByOrNull { it.approvedAtMillis }
                ?.signedPdfUrl
        } else {
            null
        }
        val effectiveSourcePdfUrl = latestSignedSiblingUrl?.takeIf { it.isNotBlank() } ?: request.pdfUrl

        val preferredStampColumn = com.example.util.TteSignaturePlacementStandard.resolvePreferredColumn(
            mailType = request.mailType,
            nomorSurat = request.nomorSurat,
            perihal = request.perihal,
            targetSignatoryJabatan = signerJabatan,
            targetSignatoryRole = request.targetSignatoryRole,
            signerName = signerName,
            actorRole = actorRole
        )
        val stampedFileRes = SuratKeluarPdfGenerator.stampQrOnExistingPdfAndSave(
            context = appContext,
            sourcePdfUrl = effectiveSourcePdfUrl,
            tteDocId = effectiveDocId,
            signerName = signerName,
            signerJabatan = signerJabatan,
            signerNip = if (isDevPersonalDoc) "DEV-ARSITEK-SISTEM" else signerNip,
            signedDateLabel = signedDateLabel,
            fallbackMail = fallbackMail,
            mailType = request.mailType,
            preferredColumn = preferredStampColumn
        )
        val stampedFile = stampedFileRes.getOrElse { err ->
            return@withContext Result.failure(err)
        }

        // 2. Unggah PDF bertanda tangan QR baru ke Firebase Storage
        val uploadRes = FirebaseStorageEOfficeUploader.uploadMailAttachment(
            context = appContext,
            uri = Uri.fromFile(stampedFile),
            mailType = EOfficeMailType.OUTGOING,
            mailId = "TTE_SIGNED_${effectiveDocId.take(12)}"
        )
        val uploadedSigned = uploadRes.getOrElse { err ->
            return@withContext Result.failure(
                IllegalStateException("PDF QR berhasil dibuat, namun gagal diunggah ke Firebase Storage: ${err.localizedMessage}", err)
            )
        }

        return@withContext try {
            // 3. Catat keabsahan TTE pada koleksi `digital_signatures/{doc_id}`
            DigitalSignatureRepository.getInstance(appContext).registerSignature(
                docId = effectiveDocId,
                namaPejabat = signerName,
                jabatan = signerJabatan,
                nipPejabat = if (isDevPersonalDoc) "DEV-ARSITEK-SISTEM" else signerNip,
                tanggalTtd = signedDateLabel,
                nomorSurat = request.nomorSurat,
                jenisDokumen = TteDocumentCategory.toDisplayLabel(request.mailType).take(60),
                perihal = request.perihal.ifBlank { request.docTitle },
                mailId = request.mailId,
                createdBy = if (isDevPersonalDoc) {
                    "$signerName (${TteDocumentCategory.DEVELOPER_ROLE_TITLE})"
                } else {
                    "$signerName (NIP. $signerNip)"
                },
                createdByRole = when {
                    isDevPersonalDoc -> TteDocumentCategory.DEVELOPER_ROLE_TITLE
                    isFormRapidDoc -> TteDocumentCategory.KETUA_TRC_JABATAN_LABEL
                    else -> actorRole.trim().ifBlank { request.targetSignatoryRole.ifBlank { "Manajer Pusdalops-PB" } }
                }
            ).getOrThrow()

            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrThrow()

            // 4. Ubah status di `signature_requests` -> APPROVED & simpan `signed_pdf_url`
            val reqUpdate = mapOf(
                "status" to SignatureRequestStatus.APPROVED,
                "signed_pdf_url" to uploadedSigned.downloadUrl,
                "verify_url" to verifyUrl,
                "auth_factor" to cleanFactor,
                "approved_at" to now,
                "timestamp" to now
            )
            db.collection(SignatureRequestRecord.COLLECTION_SIGNATURE_REQUESTS)
                .document(request.id)
                .setMergeWithVersion(reqUpdate)
                .await()

            // 5. Update URL PDF bertanda tangan + status pada koleksi `outgoing_mails`
            val signerDisplay = if (signerNip.isNotBlank()) "$signerName (NIP. $signerNip)" else signerName
            val actorRoleClean = actorRole.trim().ifBlank { request.targetSignatoryRole.ifBlank { "Manajer Pusdalops-PB" } }
            if (request.mailType == EOfficeMailType.OUTGOING.name && request.mailId.isNotBlank()) {
                val mailUpdate = mapOf(
                    "file_url" to uploadedSigned.downloadUrl,
                    "file_name" to stampedFile.name.take(200),
                    "file_mime_type" to "application/pdf",
                    "status" to EOfficeMailStatus.SELESAI,
                    "selesai_by" to signerDisplay.take(150),
                    "selesai_by_nip" to signerNip.take(64),
                    "selesai_by_role" to actorRoleClean.take(80),
                    "selesai_catatan" to "Disetujui & ditandatangani elektronik (TTE QR) melalui verifikasi $cleanFactor.",
                    "selesai_at" to now,
                    "tte_doc_id" to effectiveDocId.take(128),
                    "tte_verify_url" to verifyUrl.take(300),
                    "tte_status" to TteWorkflowStatus.APPROVED,
                    "tte_request_id" to request.id.take(128),
                    "tte_target_signatory" to signerNip.take(64),
                    "tte_target_signatory_name" to signerName.take(150),
                    "tte_rejection_reason" to "",
                    "updated_at" to now,
                    "updated_by_role" to actorRoleClean.take(80)
                )
                db.collection(EOfficeMailType.OUTGOING.collectionName)
                    .document(request.mailId)
                    .setMergeWithVersion(mailUpdate)
                    .await()

                EOfficeRepository.getInstance(appContext).applyLocalTteUpdate(request.mailId, EOfficeMailType.OUTGOING) {
                    it.copy(
                        fileUrl = uploadedSigned.downloadUrl,
                        fileName = stampedFile.name,
                        fileMimeType = "application/pdf",
                        status = EOfficeMailStatus.SELESAI,
                        selesaiBy = signerDisplay,
                        selesaiByNip = signerNip,
                        selesaiByRole = actorRoleClean,
                        selesaiCatatan = "Disetujui & ditandatangani elektronik (TTE QR) melalui verifikasi $cleanFactor.",
                        selesaiAtMillis = now,
                        tteDocId = effectiveDocId,
                        tteVerifyUrl = verifyUrl,
                        tteStatus = TteWorkflowStatus.APPROVED,
                        tteRequestId = request.id,
                        tteTargetSignatory = signerNip,
                        tteTargetSignatoryName = signerName,
                        tteRejectionReason = "",
                        updatedAtMillis = now,
                        updatedByRole = actorRoleClean
                    )
                }
            }

            val updatedRecord = request.copy(
                docId = effectiveDocId,
                status = SignatureRequestStatus.APPROVED,
                signedPdfUrl = uploadedSigned.downloadUrl,
                verifyUrl = verifyUrl,
                authFactor = cleanFactor,
                approvedAtMillis = now,
                timestampMillis = now
            )
            val newList = _allRequests.value.map { if (it.id == request.id) updatedRecord else it }
                .sortedByDescending { it.timestampMillis }
            _allRequests.value = newList
            saveLocalCache(newList)
            recomputeForActiveOfficer(newList)

            // Jika pengaju juga sedang aktif / untuk log perangkat
            if (cleanActorNip.equals(SignatureRequestRecord.normalizeNip(request.requestedBy), ignoreCase = true)) {
                EOfficeNotificationHelper.sendTteResultNotification(appContext, updatedRecord, cleanActorNip)
            }
            Result.success(updatedRecord)
        } catch (t: Throwable) {
            Log.e(TAG, "approveAndSignRequest failed: ${t.message}", t)
            Result.failure(
                IllegalStateException("Gagal menyimpan persetujuan TTE ke Firestore: ${t.localizedMessage}", t)
            )
        }
    }

    suspend fun rejectSignatureRequest(
        request: SignatureRequestRecord,
        reason: String,
        actorName: String,
        actorNip: String,
        actorRole: String
    ): Result<SignatureRequestRecord> = withContext(Dispatchers.IO) {
        if (OfficerAuthManager.isDemoSessionActive(appContext)) {
            return@withContext Result.failure(
                SecurityException("Mode Demo Sandbox: Penolakan TTE pada server BPBD Mukomuko dinonaktifkan.")
            )
        }
        if (!isFirebaseSignedIn()) {
            _requiresFirebaseAuth.value = true
            return@withContext Result.failure(
                SecurityException("Sesi Google Petugas belum terhubung. Hubungkan Akun Google Petugas terlebih dahulu.")
            )
        }
        if (!UserRole.canSignTte(actorRole)) {
            return@withContext Result.failure(
                SecurityException("Akses ditolak: Role Anda tidak berwenang menolak pengajuan TTE.")
            )
        }
        val cleanActorNip = SignatureRequestRecord.normalizeNip(actorNip)
        val cleanTargetNip = SignatureRequestRecord.normalizeNip(request.targetSignatory)
        if (cleanTargetNip.isNotBlank() && !cleanActorNip.equals(cleanTargetNip, ignoreCase = true)) {
            return@withContext Result.failure(
                SecurityException("Dokumen ini ditujukan untuk pejabat NIP $cleanTargetNip.")
            )
        }
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) {
            return@withContext Result.failure(
                IllegalArgumentException("Harap isi alasan penolakan minimal 3 karakter.")
            )
        }
        if (!request.isPending) {
            return@withContext Result.failure(
                IllegalStateException("Permintaan TTE ini sudah berstatus ${request.status}.")
            )
        }

        val now = System.currentTimeMillis()
        val actorRoleClean = actorRole.trim().ifBlank { request.targetSignatoryRole.ifBlank { "Manajer Pusdalops-PB" } }

        return@withContext try {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrThrow()
            val reqUpdate = mapOf(
                "status" to SignatureRequestStatus.REJECTED,
                "rejection_reason" to cleanReason.take(500),
                "rejected_at" to now,
                "timestamp" to now
            )
            db.collection(SignatureRequestRecord.COLLECTION_SIGNATURE_REQUESTS)
                .document(request.id)
                .setMergeWithVersion(reqUpdate)
                .await()

            if (request.mailType == EOfficeMailType.OUTGOING.name && request.mailId.isNotBlank()) {
                val mailUpdate = mapOf(
                    "tte_status" to TteWorkflowStatus.REJECTED,
                    "tte_request_id" to request.id.take(128),
                    "tte_target_signatory" to cleanTargetNip.take(64),
                    "tte_target_signatory_name" to request.targetSignatoryName.ifBlank { actorName }.take(150),
                    "tte_rejection_reason" to cleanReason.take(500),
                    "updated_at" to now,
                    "updated_by_role" to actorRoleClean.take(80)
                )
                db.collection(EOfficeMailType.OUTGOING.collectionName)
                    .document(request.mailId)
                    .setMergeWithVersion(mailUpdate)
                    .await()

                EOfficeRepository.getInstance(appContext).applyLocalTteUpdate(request.mailId, EOfficeMailType.OUTGOING) {
                    it.copy(
                        tteStatus = TteWorkflowStatus.REJECTED,
                        tteRequestId = request.id,
                        tteRejectionReason = cleanReason,
                        updatedAtMillis = now,
                        updatedByRole = actorRoleClean
                    )
                }
            }

            val updatedRecord = request.copy(
                status = SignatureRequestStatus.REJECTED,
                rejectionReason = cleanReason,
                rejectedAtMillis = now,
                timestampMillis = now
            )
            val newList = _allRequests.value.map { if (it.id == request.id) updatedRecord else it }
                .sortedByDescending { it.timestampMillis }
            _allRequests.value = newList
            saveLocalCache(newList)
            recomputeForActiveOfficer(newList)
            Result.success(updatedRecord)
        } catch (t: Throwable) {
            Log.e(TAG, "rejectSignatureRequest failed: ${t.message}", t)
            Result.failure(
                IllegalStateException("Gagal menyimpan penolakan TTE ke Firestore: ${t.localizedMessage}", t)
            )
        }
    }

    /**
     * Pembatalan Dokumen Resmi (Revoke) oleh Manajer / Pimpinan:
     * 1. Memperbarui status di `digital_signatures/{doc_id}` -> `REVOKED` (sehingga saat QR dipindai
     *    halaman verifikasi publik menampilkan tanda silang merah "DOKUMEN TELAH DIBATALKAN").
     * 2. Menyinkronkan status `REVOKED` pada `signature_requests` dan `outgoing_mails` (jika terkait).
     */
    suspend fun revokeApprovedDocument(
        docId: String,
        reason: String,
        actorName: String,
        actorNip: String,
        actorRole: String,
        requestId: String = "",
        mailId: String = "",
        mailType: String = ""
    ): Result<DigitalSignatureRecord> = withContext(Dispatchers.IO) {
        if (OfficerAuthManager.isDemoSessionActive(appContext)) {
            return@withContext Result.failure(
                SecurityException("Mode Demo Sandbox: Pembatalan dokumen resmi TTE dinonaktifkan.")
            )
        }
        if (!isFirebaseSignedIn()) {
            _requiresFirebaseAuth.value = true
            return@withContext Result.failure(
                SecurityException("Sesi Google Petugas belum terhubung. Hubungkan Akun Google Petugas untuk membatalkan dokumen.")
            )
        }
        if (!UserRole.canRevokeDocument(actorRole)) {
            return@withContext Result.failure(
                SecurityException("Akses ditolak: Hanya Manajer / Kalak / Sekretaris / Pengawas yang dapat membatalkan dokumen.")
            )
        }
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) {
            return@withContext Result.failure(
                IllegalArgumentException("Harap isi alasan pembatalan dokumen minimal 3 karakter.")
            )
        }

        val revokeRes = DigitalSignatureRepository.getInstance(appContext).revokeSignature(
            docId = docId,
            reason = cleanReason,
            actorName = actorName,
            actorNip = actorNip,
            actorRole = actorRole
        )
        val revokedSig = revokeRes.getOrElse { err ->
            return@withContext Result.failure(err)
        }

        val now = revokedSig.revokedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        val actorRoleClean = actorRole.trim().ifBlank { "Manajer Pusdalops-PB" }.take(80)
        val actorDisplay = revokedSig.revokedBy.ifBlank { actorName.trim() }.take(150)

        val matchedRequest = _allRequests.value.firstOrNull { req ->
            (requestId.isNotBlank() && req.id == requestId) ||
                req.docId.equals(revokedSig.docId, ignoreCase = true)
        }
        val resolvedRequestId = requestId.ifBlank { matchedRequest?.id.orEmpty() }
        val resolvedMailId = mailId.ifBlank { matchedRequest?.mailId.orEmpty() }.ifBlank { revokedSig.mailId }
        val resolvedMailType = mailType.ifBlank { matchedRequest?.mailType.orEmpty() }

        runCatching {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrThrow()
            if (resolvedRequestId.isNotBlank() && (matchedRequest == null || matchedRequest.isApproved)) {
                val reqUpdate = mapOf(
                    "status" to SignatureRequestStatus.REVOKED,
                    "revoked_by" to actorDisplay,
                    "revoked_by_role" to actorRoleClean,
                    "revoked_reason" to cleanReason.take(500),
                    "revoked_at" to now,
                    "timestamp" to now
                )
                db.collection(SignatureRequestRecord.COLLECTION_SIGNATURE_REQUESTS)
                    .document(resolvedRequestId)
                    .setMergeWithVersion(reqUpdate)
                    .await()
            }

            if (resolvedMailId.isNotBlank() &&
                (resolvedMailType.equals(EOfficeMailType.OUTGOING.name, ignoreCase = true) ||
                    EOfficeRepository.getInstance(appContext).outgoingMails.value.any { it.id == resolvedMailId })
            ) {
                val mailUpdate = mapOf(
                    "tte_status" to TteWorkflowStatus.REVOKED,
                    "tte_rejection_reason" to "Dibatalkan oleh $actorDisplay: $cleanReason".take(500),
                    "updated_at" to now,
                    "updated_by_role" to actorRoleClean
                )
                db.collection(EOfficeMailType.OUTGOING.collectionName)
                    .document(resolvedMailId)
                    .setMergeWithVersion(mailUpdate)
                    .await()

                EOfficeRepository.getInstance(appContext).applyLocalTteUpdate(resolvedMailId, EOfficeMailType.OUTGOING) {
                    it.copy(
                        tteStatus = TteWorkflowStatus.REVOKED,
                        tteRejectionReason = "Dibatalkan oleh $actorDisplay: $cleanReason".take(500),
                        updatedAtMillis = now,
                        updatedByRole = actorRoleClean
                    )
                }
            }
        }.onFailure { err ->
            Log.w(TAG, "Sinkronisasi sekunder REVOKED pada signature_requests/outgoing_mails: ${err.message}")
        }

        if (resolvedRequestId.isNotBlank()) {
            val updatedList = _allRequests.value.map { item ->
                if (item.id == resolvedRequestId || item.docId.equals(revokedSig.docId, ignoreCase = true)) {
                    item.copy(
                        status = SignatureRequestStatus.REVOKED,
                        revokedBy = actorDisplay,
                        revokedByRole = actorRoleClean,
                        revokedReason = cleanReason.take(500),
                        revokedAtMillis = now,
                        timestampMillis = now
                    )
                } else {
                    item
                }
            }.sortedByDescending { it.timestampMillis }
            _allRequests.value = updatedList
            saveLocalCache(updatedList)
            recomputeForActiveOfficer(updatedList)
        }

        Result.success(revokedSig)
    }

    private fun recomputeForActiveOfficer(list: List<SignatureRequestRecord>) {
        val auth = OfficerAuthManager(appContext)
        val activeNip = SignatureRequestRecord.normalizeNip(auth.getOfficerBadgeId())
        val activeRole = auth.getOfficerRole().trim()
        val isLoggedIn = auth.isOfficerLoggedIn()
        val isExcludedAdminSession = auth.isAdminTteNotificationExcludedSession()

        val myPending = if (activeNip.isNotBlank() && !isExcludedAdminSession) {
            list.filter {
                it.isPending &&
                    it.isIntendedForSignatorySession(
                        activeNip = activeNip,
                        activeRole = activeRole,
                        isPureSystemAdminSession = isExcludedAdminSession
                    )
            }
        } else {
            emptyList()
        }
        val mySignatoryHistory = if (activeNip.isNotBlank() && !isExcludedAdminSession) {
            list.filter {
                !it.isPending &&
                    it.isIntendedForSignatorySession(
                        activeNip = activeNip,
                        activeRole = activeRole,
                        isPureSystemAdminSession = isExcludedAdminSession
                    )
            }
        } else {
            emptyList()
        }
        val mySubmitted = if (activeNip.isNotBlank()) {
            list.filter {
                SignatureRequestRecord.normalizeNip(it.requestedBy).equals(activeNip, ignoreCase = true)
            }
        } else {
            emptyList()
        }

        _pendingForCurrentSignatory.value = myPending
        _historyForCurrentSignatory.value = mySignatoryHistory
        _mySubmittedRequests.value = mySubmitted

        if (isLoggedIn && !auth.isDemoSession() && activeNip.isNotBlank()) {
            // Notifikasi Permintaan TTE HANYA dimunculkan secara dinamis pada akun ASN/Pejabat
            // sesuai peruntukan tujuan pengajuan (NIP cocok & slot/jabatan tujuan sesuai kewenangan).
            if (!isExcludedAdminSession) {
                val unnotifiedPendingForActiveAsn = myPending.filter { req ->
                    !EOfficeNotificationHelper.wasTteEventNotified(
                        appContext,
                        activeNip,
                        req.id,
                        req.status,
                        req.timestampMillis
                    )
                }
                if (unnotifiedPendingForActiveAsn.isNotEmpty()) {
                    val latestPending = unnotifiedPendingForActiveAsn.first()
                    EOfficeNotificationHelper.sendTtePendingNotification(
                        context = appContext,
                        pendingCount = myPending.size,
                        latestRequest = latestPending,
                        signatoryNip = activeNip
                    )
                    // Tandai setiap permintaan baru untuk NIP aktif ini agar tidak terlewat jika ada multi-pengajuan
                    unnotifiedPendingForActiveAsn.drop(1).forEach { extraReq ->
                        EOfficeNotificationHelper.sendTtePendingNotification(
                            context = appContext,
                            pendingCount = myPending.size,
                            latestRequest = extraReq,
                            signatoryNip = activeNip
                        )
                    }
                }

                // Pengingat SLA otomatis jika ada dokumen menunggu TTE lebih dari 24 jam khusus ASN bersangkutan
                val overduePending = myPending.filter { it.isSlaOverdue() }
                if (overduePending.isNotEmpty()) {
                    EOfficeNotificationHelper.sendTteSlaOverdueReminderNotification(
                        context = appContext,
                        overdueRequests = overduePending,
                        signatoryNip = activeNip
                    )
                }
            }

            mySubmitted.filter { !it.isPending }.forEach { req ->
                val ts = if (req.isApproved) req.approvedAtMillis else req.rejectedAtMillis
                if (!EOfficeNotificationHelper.wasTteEventNotified(
                        appContext,
                        activeNip,
                        req.id,
                        req.status,
                        ts
                    )
                ) {
                    EOfficeNotificationHelper.sendTteResultNotification(
                        context = appContext,
                        request = req,
                        operatorNip = activeNip
                    )
                }
            }
        }
    }

    private fun saveLocalCache(records: List<SignatureRequestRecord>) {
        try {
            val arr = JSONArray()
            records.take(250).forEach { arr.put(JSONObject(it.toLocalCacheMap())) }
            prefs.edit().putString(KEY_CACHE_REQUESTS, arr.toString()).apply()
        } catch (e: Exception) {
            Log.w(TAG, "Cache save warning: ${e.message}")
        }
    }

    private fun loadLocalCache(): List<SignatureRequestRecord> {
        return try {
            val raw = prefs.getString(KEY_CACHE_REQUESTS, null) ?: return emptyList()
            val arr = JSONArray(raw)
            val result = mutableListOf<SignatureRequestRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val map = linkedMapOf<String, Any?>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map[k] = obj.opt(k)
                }
                val id = obj.optString("id", "req_$i")
                result.add(SignatureRequestRecord.fromMap(id, map))
            }
            result.sortedByDescending { it.timestampMillis }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private const val TAG = "TteApprovalRepository"
        private const val PREFS_NAME = "bpbd_tte_requests_cache_prefs"
        private const val KEY_CACHE_REQUESTS = "cache_signature_requests_json"
        const val AUTH_FACTOR_BIOMETRIC = "BIOMETRIC"
        const val AUTH_FACTOR_PIN = "PIN"

        fun buildJabatanLabel(officer: EOfficeOfficerOption): String {
            val role = officer.role.trim()
            return when {
                role.contains("Pengawas", ignoreCase = true) || role.contains("Kalak", ignoreCase = true) ->
                    "Kepala Pelaksana BPBD Kabupaten Mukomuko"
                role.contains("Manajer", ignoreCase = true) ->
                    "Manajer Pusdalops-PB BPBD Kabupaten Mukomuko"
                role.contains("Sekretaris", ignoreCase = true) ->
                    "Sekretaris BPBD Kabupaten Mukomuko"
                else -> if (officer.unit.isNotBlank()) "$role — ${officer.unit}" else role
            }
        }

        @Volatile
        private var INSTANCE: TteApprovalRepository? = null

        fun getInstance(context: Context): TteApprovalRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: TteApprovalRepository(context.applicationContext).also { INSTANCE = it }
            }
        }

        fun clearConfidentialCacheIfInitialized(context: Context) {
            INSTANCE?.clearConfidentialCache()
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .clear()
                    .commit()
            } catch (_: Throwable) {
            }
        }
    }
}
