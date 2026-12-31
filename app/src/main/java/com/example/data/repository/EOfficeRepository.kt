package com.example.data.repository

import android.content.Context
import com.example.util.setMergeWithVersion
import com.example.util.setWithVersion
import com.example.util.updateWithVersion
import android.util.Log
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficerProfile
import com.example.data.local.OfficialAsnBpbdPersonnel
import com.example.model.EOfficeMailRecord
import com.example.model.EOfficeMailStatus
import com.example.model.EOfficeMailType
import com.example.model.EOfficeOfficerOption
import com.example.security.UserRole
import com.example.util.EOfficeNotificationHelper
import com.example.util.QrCodeGenerator
import com.example.util.TrcAssignmentPdfGenerator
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
import java.util.Locale
import java.util.UUID

/**
 * Repository modul Kesekretariatan (E-Office) BPBD Kabupaten Mukomuko.
 * Terintegrasi real-time dengan Cloud Firestore (`incoming_mails`, `outgoing_mails`, `officers`)
 * serta menyertakan cache lokal offline-first dan notifikasi Disposisi otomatis.
 */
class EOfficeRepository private constructor(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _incomingMails = MutableStateFlow<List<EOfficeMailRecord>>(
        run {
            val auth = OfficerAuthManager(appContext)
            when {
                auth.isDemoSession() -> buildDemoIncomingMails()
                auth.isOfficerLoggedIn() -> loadLocalCache(EOfficeMailType.INCOMING)
                else -> emptyList()
            }
        }
    )
    val incomingMails: StateFlow<List<EOfficeMailRecord>> = _incomingMails.asStateFlow()

    private val _outgoingMails = MutableStateFlow<List<EOfficeMailRecord>>(
        run {
            val auth = OfficerAuthManager(appContext)
            when {
                auth.isDemoSession() -> buildDemoOutgoingMails()
                auth.isOfficerLoggedIn() -> loadLocalCache(EOfficeMailType.OUTGOING)
                else -> emptyList()
            }
        }
    )
    val outgoingMails: StateFlow<List<EOfficeMailRecord>> = _outgoingMails.asStateFlow()

    private val _officers = MutableStateFlow<List<EOfficeOfficerOption>>(loadLocalOfficers())
    val officers: StateFlow<List<EOfficeOfficerOption>> = _officers.asStateFlow()

    private val _syncStatus = MutableStateFlow("Memeriksa sesi autentikasi E-Office...")
    val syncStatus: StateFlow<String> = _syncStatus.asStateFlow()

    private val _requiresFirebaseAuth = MutableStateFlow(!isFirebaseSignedIn())
    val requiresFirebaseAuth: StateFlow<Boolean> = _requiresFirebaseAuth.asStateFlow()

    private val _myPendingDispositions = MutableStateFlow<List<EOfficeMailRecord>>(emptyList())
    val myPendingDispositions: StateFlow<List<EOfficeMailRecord>> = _myPendingDispositions.asStateFlow()

    private var incomingListener: ListenerRegistration? = null
    private var outgoingListener: ListenerRegistration? = null
    private var officersListener: ListenerRegistration? = null
    private var authStateListener: FirebaseAuth.AuthStateListener? = null

    init {
        attachAuthStateListener()
        startRealtimeListeners()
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
                    loadDemoSandboxSampleData()
                    return@AuthStateListener
                }
                val signedIn = firebaseAuth.currentUser != null
                _requiresFirebaseAuth.value = !signedIn
                if (signedIn && officerAuth.isOfficerLoggedIn()) {
                    startRealtimeListeners()
                } else if (!signedIn) {
                    detachMailListeners()
                    _syncStatus.value = "Hubungkan Akun Google Petugas (Arsip Rahasia)"
                }
            }
            authStateListener = listener
            auth.addAuthStateListener(listener)
        } catch (_: Throwable) {
            // Abaikan saat Firebase belum terinisialisasi pada JVM/Robolectric
        }
    }

    private fun detachMailListeners() {
        try {
            incomingListener?.remove()
        } catch (_: Throwable) {
        } finally {
            incomingListener = null
        }
        try {
            outgoingListener?.remove()
        } catch (_: Throwable) {
        } finally {
            outgoingListener = null
        }
    }

    /**
     * Menghapus seluruh cache surat rahasia dari memori & SharedPreferences saat petugas logout.
     */
    fun clearConfidentialCache() {
        detachMailListeners()
        _incomingMails.value = emptyList()
        _outgoingMails.value = emptyList()
        _myPendingDispositions.value = emptyList()
        _requiresFirebaseAuth.value = !isFirebaseSignedIn()
        _syncStatus.value = "Sesi petugas berakhir • Arsip rahasia dikunci"
        try {
            prefs.edit()
                .remove(KEY_CACHE_INCOMING)
                .remove(KEY_CACHE_OUTGOING)
                .apply()
        } catch (_: Throwable) {
        }
    }

    private fun buildDemoIncomingMails(): List<EOfficeMailRecord> {
        val now = System.currentTimeMillis()
        val today = EOfficeMailRecord.todayIsoDate(now)
        return listOf(
            EOfficeMailRecord(
                id = "DEMO_IN_001",
                mailType = EOfficeMailType.INCOMING,
                nomorSurat = "300.2.1/015/SIM-BPBD/2026",
                tanggal = today,
                pengirimTujuan = "BMKG Stasiun Meteorologi Fatmawati (Contoh Demo)",
                perihal = "[CONTOH DEMO] Peringatan Dini Cuaca Ekstrem & Potensi Hujan Lebat Wilayah Pesisir",
                status = EOfficeMailStatus.DIDISPOSISI,
                disposisiPenerimaNama = "Regu Piket Pusdalops-PB (Simulasi)",
                disposisiPenerimaNip = OfficerAuthManager.DEMO_OFFICER_NIP,
                disposisiPenerimaRole = "Operator Pusdalops-PB",
                disposisiInstruksi = "[SIMULASI DISPOSISI] Monitor TMA Sungai secara berkala, siagakan Tim TRC, dan teruskan informasi kewaspadaan ke Camat & Kades.",
                disposisiBy = "Pimpinan BPBD (Simulasi)",
                disposisiByNip = OfficerAuthManager.DEMO_OFFICER_NIP,
                disposisiByRole = "Supervisor BPBD (Demo)",
                disposisiAtMillis = now - 3_600_000L,
                createdAtMillis = now - 7_200_000L,
                createdBy = "Tamu Demo BPBD (Sandbox)",
                createdByNip = OfficerAuthManager.DEMO_OFFICER_NIP,
                createdByRole = OfficerAuthManager.DEMO_OFFICER_ROLE,
                updatedAtMillis = now - 3_600_000L
            )
        )
    }

    private fun buildDemoOutgoingMails(): List<EOfficeMailRecord> {
        val now = System.currentTimeMillis()
        val today = EOfficeMailRecord.todayIsoDate(now)
        return listOf(
            EOfficeMailRecord(
                id = "DEMO_OUT_001",
                mailType = EOfficeMailType.OUTGOING,
                nomorSurat = "300.2.3/024/PUSDALOPS-DEMO/2026",
                tanggal = today,
                pengirimTujuan = "Camat & Kepala Desa Se-Wilayah Rawan (Contoh Demo)",
                perihal = "[CONTOH DEMO] Laporan Harian Kesiapsiagaan & Imbauan Antisipasi Hidrometeorologi",
                status = EOfficeMailStatus.SELESAI,
                createdAtMillis = now - 5_400_000L,
                createdBy = "Tamu Demo BPBD (Sandbox)",
                createdByNip = OfficerAuthManager.DEMO_OFFICER_NIP,
                createdByRole = OfficerAuthManager.DEMO_OFFICER_ROLE,
                updatedAtMillis = now - 1_800_000L,
                tteStatus = com.example.model.TteWorkflowStatus.APPROVED,
                tteTargetSignatory = OfficerAuthManager.DEMO_OFFICER_NIP,
                tteTargetSignatoryName = OfficerAuthManager.DEMO_OFFICER_NAME
            )
        )
    }

    private fun loadDemoSandboxSampleData() {
        detachMailListeners()
        _requiresFirebaseAuth.value = false
        _incomingMails.value = buildDemoIncomingMails()
        _outgoingMails.value = buildDemoOutgoingMails()
        _myPendingDispositions.value = emptyList()
        _syncStatus.value = "Mode Demo Sandbox • Data contoh simulasi (Arsip asli BPBD Mukomuko terlindungi)"
    }

    fun startRealtimeListeners() {
        val officerAuth = OfficerAuthManager(appContext)
        if (officerAuth.isDemoSession()) {
            loadDemoSandboxSampleData()
            return
        }
        val officerLoggedIn = officerAuth.isOfficerLoggedIn()
        if (!officerLoggedIn) {
            detachMailListeners()
            _syncStatus.value = "Login Petugas diperlukan untuk mengakses arsip E-Office"
            return
        }

        val firebaseSignedIn = isFirebaseSignedIn()
        _requiresFirebaseAuth.value = !firebaseSignedIn

        val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrNull()
        if (!firebaseSignedIn) {
            detachMailListeners()
            _syncStatus.value = "Hubungkan Akun Google Petugas (Arsip Rahasia)"
        } else if (db == null) {
            _syncStatus.value = "Mode cache lokal (Firestore belum siap)"
        } else {
            if (incomingListener == null) {
                try {
                    incomingListener = db.collection(EOfficeMailType.INCOMING.collectionName)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                Log.w(TAG, "incoming_mails listener error: ${error.message}")
                                if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                                    detachMailListeners()
                                    _requiresFirebaseAuth.value = true
                                    _syncStatus.value = "Akses ditolak: Hubungkan Akun Google Petugas"
                                } else {
                                    _syncStatus.value = "Sinkronisasi tertunda: ${error.localizedMessage ?: "Periksa koneksi"}"
                                }
                                return@addSnapshotListener
                            }
                            if (snapshot != null) {
                                _requiresFirebaseAuth.value = false
                                val parsed = snapshot.documents.mapNotNull { doc ->
                                    val data = doc.data ?: return@mapNotNull null
                                    EOfficeMailRecord.fromMap(doc.id, EOfficeMailType.INCOMING, data)
                                }.sortedByDescending { it.createdAtMillis }
                                _incomingMails.value = parsed
                                saveLocalCache(EOfficeMailType.INCOMING, parsed)
                                evaluateDispositionAlerts(parsed)
                                _syncStatus.value = "Tersinkron aman (${parsed.size} Surat Masuk)"
                            }
                        }
                } catch (e: Exception) {
                    Log.w(TAG, "Gagal pasang listener incoming_mails: ${e.message}")
                }
            }

            if (outgoingListener == null) {
                try {
                    outgoingListener = db.collection(EOfficeMailType.OUTGOING.collectionName)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                Log.w(TAG, "outgoing_mails listener error: ${error.message}")
                                if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                                    detachMailListeners()
                                    _requiresFirebaseAuth.value = true
                                }
                                return@addSnapshotListener
                            }
                            if (snapshot != null) {
                                val parsed = snapshot.documents.mapNotNull { doc ->
                                    val data = doc.data ?: return@mapNotNull null
                                    EOfficeMailRecord.fromMap(doc.id, EOfficeMailType.OUTGOING, data)
                                }.sortedByDescending { it.createdAtMillis }
                                _outgoingMails.value = parsed
                                saveLocalCache(EOfficeMailType.OUTGOING, parsed)
                            }
                        }
                } catch (e: Exception) {
                    Log.w(TAG, "Gagal pasang listener outgoing_mails: ${e.message}")
                }
            }
        }

        if (officersListener == null) {
            try {
                officersListener = FirestoreHelper.listenOfficersRealtime(
                    onUpdate = { cloudOfficers ->
                        val merged = mergeOfficers(cloudOfficers)
                        if (merged.isNotEmpty()) {
                            _officers.value = merged
                        }
                    }
                )
            } catch (e: Exception) {
                Log.w(TAG, "Gagal pasang listener officers: ${e.message}")
            }
        }

        evaluateDispositionAlerts(_incomingMails.value)
    }

    fun refreshOfficers() {
        val local = loadLocalOfficers()
        val current = _officers.value
        val byKey = linkedMapOf<String, EOfficeOfficerOption>()
        (current + local).forEach { opt ->
            val key = opt.nip.trim().lowercase(Locale.ROOT).ifBlank { opt.fullName.trim().lowercase(Locale.ROOT) }
            if (!byKey.containsKey(key)) {
                byKey[key] = opt
            }
        }
        _officers.value = byKey.values.sortedBy { it.fullName }
    }

    fun refreshAlertsForActiveOfficer() {
        evaluateDispositionAlerts(_incomingMails.value)
    }

    fun generateNextOutgoingNumber(
        classification: com.example.model.ArchiveClassification = com.example.model.ArchiveClassification.KEBENCANAAN_UMUM,
        dateIso: String = ""
    ): String {
        val targetMillis = com.example.model.OfficialDocumentNumbering.parseIsoDateOrFallback(dateIso)
        return EOfficeMailRecord.generateAutoOutgoingNumber(
            existingCount = _outgoingMails.value.size,
            nowMillis = targetMillis,
            classification = classification,
            existingNumbers = _outgoingMails.value.map { it.nomorSurat }
        )
    }

    suspend fun createIncomingMail(
        nomorSurat: String,
        tanggal: String,
        pengirim: String,
        perihal: String,
        fileUrl: String,
        fileName: String,
        fileMimeType: String,
        createdByName: String,
        createdByNip: String,
        createdByRole: String
    ): Result<EOfficeMailRecord> = withContext(Dispatchers.IO) {
        if (OfficerAuthManager.isDemoSessionActive(appContext)) {
            return@withContext Result.failure(
                SecurityException("Mode Demo Sandbox: Penambahan surat ke server E-Office BPBD Mukomuko dinonaktifkan demi keamanan arsip asli.")
            )
        }
        if (!isFirebaseSignedIn()) {
            _requiresFirebaseAuth.value = true
            return@withContext Result.failure(
                SecurityException("Sesi Google Petugas belum terhubung. Ketuk \"Hubungkan Akun Google Petugas\" untuk menyimpan Surat Masuk rahasia.")
            )
        }
        if (!UserRole.canCreateEOfficeMail(createdByRole)) {
            return@withContext Result.failure(
                SecurityException("Akses ditolak: Role Anda tidak memiliki izin menambah Surat Masuk.")
            )
        }
        val cleanNomor = nomorSurat.trim()
        val cleanTanggal = tanggal.trim().ifBlank { EOfficeMailRecord.todayIsoDate() }
        val cleanPengirim = pengirim.trim()
        val cleanPerihal = perihal.trim()
        val cleanFileUrl = fileUrl.trim()

        if (cleanNomor.isBlank() || cleanPengirim.isBlank() || cleanPerihal.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Nomor Surat, Asal/Pengirim, dan Perihal wajib diisi.")
            )
        }
        if (cleanFileUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Harap unggah file scan PDF atau Foto surat terlebih dahulu.")
            )
        }

        val docId = "IN_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val now = System.currentTimeMillis()
        val creatorDisplay = if (createdByNip.isNotBlank()) {
            "${createdByName.trim()} (NIP. ${createdByNip.trim()})"
        } else {
            createdByName.trim().ifBlank { "Petugas Pusdalops" }
        }
        val record = EOfficeMailRecord(
            id = docId,
            mailType = EOfficeMailType.INCOMING,
            nomorSurat = cleanNomor,
            tanggal = cleanTanggal,
            pengirimTujuan = cleanPengirim,
            perihal = cleanPerihal,
            fileUrl = cleanFileUrl,
            fileName = fileName.trim(),
            fileMimeType = fileMimeType.trim(),
            status = EOfficeMailStatus.BARU,
            createdAtMillis = now,
            createdBy = creatorDisplay,
            createdByNip = createdByNip.trim(),
            createdByRole = createdByRole.trim().ifBlank { "Operator Pusdalops-PB" },
            updatedAtMillis = now,
            updatedByRole = createdByRole.trim().ifBlank { "Operator Pusdalops-PB" }
        )

        return@withContext try {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrThrow()
            db.collection(EOfficeMailType.INCOMING.collectionName)
                .document(docId)
                .setWithVersion(record.toCreateFirestoreMap())
                .await()

            val updated = (listOf(record) + _incomingMails.value.filterNot { it.id == docId })
                .sortedByDescending { it.createdAtMillis }
            _incomingMails.value = updated
            saveLocalCache(EOfficeMailType.INCOMING, updated)
            Result.success(record)
        } catch (t: Throwable) {
            Log.e(TAG, "createIncomingMail failed: ${t.message}", t)
            Result.failure(
                IllegalStateException("Gagal menyimpan Surat Masuk ke Firestore: ${t.localizedMessage}", t)
            )
        }
    }

    suspend fun createOutgoingMail(
        nomorSurat: String,
        isAutoNumber: Boolean,
        tanggal: String,
        tujuan: String,
        perihal: String,
        fileUrl: String,
        fileName: String,
        fileMimeType: String,
        status: String,
        createdByName: String,
        createdByNip: String,
        createdByRole: String,
        tteDocId: String = "",
        pejabatNama: String = "",
        pejabatJabatan: String = "",
        pejabatNip: String = ""
    ): Result<EOfficeMailRecord> = withContext(Dispatchers.IO) {
        if (OfficerAuthManager.isDemoSessionActive(appContext)) {
            return@withContext Result.failure(
                SecurityException("Mode Demo Sandbox: Penyimpanan Surat Keluar ke server E-Office BPBD Mukomuko dinonaktifkan demi keamanan arsip asli.")
            )
        }
        if (!isFirebaseSignedIn()) {
            _requiresFirebaseAuth.value = true
            return@withContext Result.failure(
                SecurityException("Sesi Google Petugas belum terhubung. Ketuk \"Hubungkan Akun Google Petugas\" untuk menyimpan Surat Keluar.")
            )
        }
        if (!UserRole.canCreateEOfficeMail(createdByRole)) {
            return@withContext Result.failure(
                SecurityException("Akses ditolak: Role Anda tidak memiliki izin menambah Surat Keluar.")
            )
        }
        val cleanNomor = if (isAutoNumber && nomorSurat.isBlank()) {
            generateNextOutgoingNumber()
        } else {
            nomorSurat.trim()
        }
        val cleanTanggal = tanggal.trim().ifBlank { EOfficeMailRecord.todayIsoDate() }
        val cleanTujuan = tujuan.trim()
        val cleanPerihal = perihal.trim()
        val cleanFileUrl = fileUrl.trim()

        if (cleanNomor.isBlank() || cleanTujuan.isBlank() || cleanPerihal.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Nomor Surat, Tujuan, dan Perihal wajib diisi.")
            )
        }
        if (cleanFileUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Harap unggah file scan surat yang sudah ditandatangani terlebih dahulu.")
            )
        }

        val normalizedStatus = if (EOfficeMailStatus.normalize(status) == EOfficeMailStatus.SELESAI) {
            EOfficeMailStatus.SELESAI
        } else {
            EOfficeMailStatus.BARU
        }
        val docId = "OUT_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        // TTE QR tidak boleh menempel otomatis saat pembuatan draf oleh Operator.
        // Hanya simpan tteDocId jika memang sudah diberikan secara eksplisit (mis. kompatibilitas tes);
        // alur normal memulai tteStatus = NONE lalu diajukan lewat "Ajukan TTE" ke Pejabat.
        val cleanTteDocId = tteDocId.trim()
        val tteVerifyUrl = if (cleanTteDocId.isNotBlank()) QrCodeGenerator.buildVerifyUrl(cleanTteDocId) else ""
        val resolvedTteStatus = if (cleanTteDocId.isNotBlank()) {
            com.example.model.TteWorkflowStatus.APPROVED
        } else {
            com.example.model.TteWorkflowStatus.NONE
        }

        val now = System.currentTimeMillis()
        val creatorDisplay = if (createdByNip.isNotBlank()) {
            "${createdByName.trim()} (NIP. ${createdByNip.trim()})"
        } else {
            createdByName.trim().ifBlank { "Petugas Pusdalops" }
        }
        val record = EOfficeMailRecord(
            id = docId,
            mailType = EOfficeMailType.OUTGOING,
            nomorSurat = cleanNomor,
            tanggal = cleanTanggal,
            pengirimTujuan = cleanTujuan,
            perihal = cleanPerihal,
            fileUrl = cleanFileUrl,
            fileName = fileName.trim(),
            fileMimeType = fileMimeType.trim(),
            status = normalizedStatus,
            createdAtMillis = now,
            createdBy = creatorDisplay,
            createdByNip = createdByNip.trim(),
            createdByRole = createdByRole.trim().ifBlank { "Operator Pusdalops-PB" },
            updatedAtMillis = now,
            updatedByRole = createdByRole.trim().ifBlank { "Operator Pusdalops-PB" },
            isAutoNumber = isAutoNumber,
            selesaiBy = if (normalizedStatus == EOfficeMailStatus.SELESAI) creatorDisplay else "",
            selesaiByNip = if (normalizedStatus == EOfficeMailStatus.SELESAI) createdByNip.trim() else "",
            selesaiByRole = if (normalizedStatus == EOfficeMailStatus.SELESAI) createdByRole.trim() else "",
            selesaiAtMillis = if (normalizedStatus == EOfficeMailStatus.SELESAI) now else 0L,
            tteDocId = cleanTteDocId,
            tteVerifyUrl = tteVerifyUrl,
            tteStatus = resolvedTteStatus,
            tteTargetSignatory = pejabatNip.trim(),
            tteTargetSignatoryName = pejabatNama.trim()
        )

        return@withContext try {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrThrow()
            db.collection(EOfficeMailType.OUTGOING.collectionName)
                .document(docId)
                .setWithVersion(record.toCreateFirestoreMap())
                .await()

            val updated = (listOf(record) + _outgoingMails.value.filterNot { it.id == docId })
                .sortedByDescending { it.createdAtMillis }
            _outgoingMails.value = updated
            saveLocalCache(EOfficeMailType.OUTGOING, updated)
            Result.success(record)
        } catch (t: Throwable) {
            Log.e(TAG, "createOutgoingMail failed: ${t.message}", t)
            Result.failure(
                IllegalStateException("Gagal menyimpan Surat Keluar ke Firestore: ${t.localizedMessage}", t)
            )
        }
    }

    /**
     * Mencatat dan mengarsipkan Naskah Dinas Resmi BPBD (Pemberitahuan/Rilis Resmi atau Laporan Berjenjang Pimpinan)
     * langsung ke daftar Surat Keluar E-Office (`outgoing_mails`), sekaligus otomatis mengajukan
     * permohonan Tanda Tangan Elektronik (TTE) ke Kotak Masuk Pejabat tujuan (`autoSubmitTte = true`)
     * agar petugas tidak bekerja dua kali.
     * Hanya dapat dijalankan apabila sesi login Petugas Resmi (`OfficerAuthManager.isOfficerLoggedIn()`) aktif.
     */
    suspend fun registerOfficialReleaseOrLeadershipReportToOutgoing(
        payload: com.example.util.OfficialBpbdReleaseReportPayload,
        autoSubmitTte: Boolean = true,
        submitDualHierarchicalSignatories: Boolean = payload.includeLeftSignatureColumn
    ): Result<EOfficeMailRecord> = withContext(Dispatchers.IO) {
        val officerAuth = OfficerAuthManager(appContext)
        if (officerAuth.isDemoSession()) {
            return@withContext Result.failure(
                SecurityException("Mode Demo Sandbox: Pengarsipan otomatis ke E-Office & TTE server dinonaktifkan. Gunakan Pratinjau/Cetak PDF lokal bertanda Sandbox.")
            )
        }
        if (!officerAuth.isOfficerLoggedIn()) {
            return@withContext Result.failure(
                SecurityException("Akses Ditolak: Hanya Petugas Resmi BPBD yang telah login yang dapat menerbitkan dan mengarsipkan Pemberitahuan/Rilis & Laporan Berjenjang Pimpinan.")
            )
        }
        val activeName = officerAuth.getOfficerName().trim().ifBlank { payload.pelaporNama }
        val activeNip = officerAuth.getOfficerBadgeId().trim().ifBlank { payload.pelaporNip }
        val activeRole = officerAuth.getOfficerRole().trim().ifBlank { payload.pelaporJabatan }

        val draftFile = runCatching {
            com.example.util.OfficialBpbdReleaseReportPdfGenerator.generateDraftPdfFile(appContext, payload)
        }.getOrElse { err ->
            return@withContext Result.failure(err)
        }

        val docId = "OUT_RILIS_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val uploadedCloud = runCatching {
            if (isFirebaseSignedIn()) {
                com.example.data.api.FirebaseStorageEOfficeUploader.uploadMailAttachment(
                    context = appContext,
                    uri = android.net.Uri.fromFile(draftFile),
                    mailType = EOfficeMailType.OUTGOING,
                    mailId = docId
                ).getOrNull()
            } else {
                null
            }
        }.getOrNull()

        val now = System.currentTimeMillis()
        val creatorDisplay = if (activeNip.isNotBlank()) {
            "$activeName (NIP. $activeNip)"
        } else {
            activeName.ifBlank { "Petugas Resmi Pusdalops-PB" }
        }
        val record = EOfficeMailRecord(
            id = docId,
            mailType = EOfficeMailType.OUTGOING,
            nomorSurat = payload.nomorSurat.trim(),
            tanggal = payload.tanggalIso.trim().ifBlank { EOfficeMailRecord.todayIsoDate() },
            pengirimTujuan = payload.kepadaYth.replace("\n", " ").trim(),
            perihal = "[${payload.hierarchyTier.shortBadge}] ${payload.perihal.trim()}",
            fileUrl = uploadedCloud?.downloadUrl?.takeIf { it.isNotBlank() } ?: android.net.Uri.fromFile(draftFile).toString(),
            fileName = uploadedCloud?.fileName?.takeIf { it.isNotBlank() } ?: draftFile.name,
            fileMimeType = "application/pdf",
            status = EOfficeMailStatus.BARU,
            createdAtMillis = now,
            createdBy = creatorDisplay,
            createdByNip = activeNip,
            createdByRole = activeRole,
            updatedAtMillis = now,
            updatedByRole = activeRole,
            isAutoNumber = true,
            tteStatus = com.example.model.TteWorkflowStatus.NONE,
            tteTargetSignatory = payload.penandatanganNip.trim(),
            tteTargetSignatoryName = payload.penandatanganNama.trim()
        )

        // Simpan ke cache lokal terlebih dahulu (offline-first) dan sinkronkan ke Firestore bila terhubung
        val updated = (listOf(record) + _outgoingMails.value.filterNot { it.id == docId })
            .sortedByDescending { it.createdAtMillis }
        _outgoingMails.value = updated
        saveLocalCache(EOfficeMailType.OUTGOING, updated)

        if (isFirebaseSignedIn()) {
            runCatching {
                val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrThrow()
                db.collection(EOfficeMailType.OUTGOING.collectionName)
                    .document(docId)
                    .setWithVersion(record.toCreateFirestoreMap())
                    .await()
            }
        }

        // Otomatis ajukan permohonan TTE 1-klik ke Kotak Masuk Pejabat bila diaktifkan oleh Petugas Resmi BPBD
        val rawStoredRole = officerAuth.getRawStoredRoleFromPrefs().ifBlank { activeRole }
        if (autoSubmitTte &&
            UserRole.canRequestTteForDocument(
                role = rawStoredRole,
                category = com.example.model.TteDocumentCategory.OUTGOING_MAIL,
                isAdminSessionActive = officerAuth.isAdministratorSessionActive(),
                isMasterAdminLoggedIn = officerAuth.isAdminLoggedIn()
            )
        ) {
            val tteRepo = runCatching { TteApprovalRepository.getInstance(appContext) }.getOrNull()
            val allAuthorized = _officers.value.filter { UserRole.canSignTte(it.role) }

            fun resolveSignatoryOption(
                rawNip: String,
                rawName: String,
                rawJabatan: String
            ): EOfficeOfficerOption {
                val cleanNip = com.example.model.SignatureRequestRecord.normalizeNip(rawNip)
                val byNip = allAuthorized.firstOrNull {
                    com.example.model.SignatureRequestRecord.normalizeNip(it.nip).equals(cleanNip, ignoreCase = true)
                }
                if (byNip != null) return byNip
                val byName = allAuthorized.firstOrNull {
                    it.fullName.equals(rawName.trim(), ignoreCase = true)
                }
                if (byName != null) return byName
                val inferredRole = when {
                    rawJabatan.contains("Kalak", ignoreCase = true) ||
                        rawJabatan.contains("Kepala Pelaksana", ignoreCase = true) ||
                        rawJabatan.contains("Pengawas", ignoreCase = true) -> "Pengawas"
                    rawJabatan.contains("Manajer", ignoreCase = true) ||
                        rawJabatan.contains("Kabid", ignoreCase = true) ||
                        rawJabatan.contains("Sekretaris", ignoreCase = true) -> "Manajer Pusdalops-PB"
                    rawJabatan.contains("Koord", ignoreCase = true) -> "Koord. Administrasi"
                    else -> "Pengawas"
                }
                val finalNip = cleanNip.ifBlank { "197906072006041011" }
                return EOfficeOfficerOption(
                    id = "SIG_$finalNip",
                    nip = finalNip,
                    fullName = rawName.trim().ifBlank { "RURI IRWANDI, ST, MT" },
                    role = inferredRole,
                    unit = rawJabatan.ifBlank { "BPBD Kab. Mukomuko" }
                )
            }

            val mainSignatory = resolveSignatoryOption(
                rawNip = payload.penandatanganNip,
                rawName = payload.penandatanganNama,
                rawJabatan = payload.penandatanganJabatan
            )

            if (tteRepo != null) {
                if (submitDualHierarchicalSignatories &&
                    payload.includeLeftSignatureColumn &&
                    payload.pelaporNama.isNotBlank()
                ) {
                    val pelaporOption = resolveSignatoryOption(
                        rawNip = payload.pelaporNip,
                        rawName = payload.pelaporNama,
                        rawJabatan = payload.pelaporJabatan
                    )
                    val pelaporSlotKey = "PELAPOR_KIRI"
                    val mengetahuiSlotKey = "MENGETAHUI_KANAN"
                    val dualSpec = com.example.model.TteDocumentDraftSpec(
                        documentKey = record.id,
                        category = com.example.model.TteDocumentCategory.OUTGOING_MAIL,
                        nomorSurat = record.nomorSurat,
                        docTitle = "${record.nomorSurat} • ${record.perihal}".take(220),
                        perihal = record.perihal,
                        pengirimTujuan = record.pengirimTujuan,
                        tanggal = record.tanggal,
                        signatoryTargets = listOf(
                            com.example.model.TteSignatoryTarget(
                                slotKey = pelaporSlotKey,
                                roleLabel = payload.pelaporJabatan.ifBlank { "Pejabat Penyusun & Pelapor" },
                                fullName = pelaporOption.fullName,
                                nip = pelaporOption.nip,
                                role = pelaporOption.role
                            ),
                            com.example.model.TteSignatoryTarget(
                                slotKey = mengetahuiSlotKey,
                                roleLabel = payload.penandatanganJabatan.ifBlank { "Mengetahui / Atasan Penerima Laporan" },
                                fullName = mainSignatory.fullName,
                                nip = mainSignatory.nip,
                                role = mainSignatory.role
                            )
                        ),
                        generateDraftPdfFile = { draftFile }
                    )
                    val assignments = dualSpec.signatoryTargets.mapIndexed { idx, slot ->
                        slot to if (idx == 0) pelaporOption else mainSignatory
                    }
                    val multiRes = tteRepo.submitMultiSignatoryDocumentForTteApproval(
                        spec = dualSpec,
                        signatoryAssignments = assignments,
                        actorName = activeName.ifBlank { "Petugas Pusdalops-PB" },
                        actorNip = activeNip,
                        actorRole = activeRole
                    )
                    val firstReq = multiRes.getOrNull()?.firstOrNull()
                    if (firstReq != null) {
                        val pendingRecord = record.copy(
                            tteStatus = com.example.model.TteWorkflowStatus.PENDING,
                            tteRequestId = firstReq.id,
                            tteTargetSignatory = mainSignatory.nip,
                            tteTargetSignatoryName = "${pelaporOption.fullName} & ${mainSignatory.fullName}",
                            updatedAtMillis = System.currentTimeMillis()
                        )
                        applyLocalTteUpdate(record.id, EOfficeMailType.OUTGOING) { pendingRecord }
                        if (isFirebaseSignedIn()) {
                            runCatching {
                                val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrThrow()
                                db.collection(EOfficeMailType.OUTGOING.collectionName)
                                    .document(record.id)
                                    .updateWithVersion(
                                        mapOf(
                                            "tte_status" to com.example.model.TteWorkflowStatus.PENDING,
                                            "tte_request_id" to firstReq.id,
                                            "tte_target_signatory" to mainSignatory.nip,
                                            "tte_target_signatory_name" to "${pelaporOption.fullName} & ${mainSignatory.fullName}".take(150),
                                            "updated_at" to System.currentTimeMillis()
                                        )
                                    )
                                    .await()
                            }
                        }
                        return@withContext Result.success(pendingRecord)
                    }
                }

                // Pengajuan TTE 1 Pejabat Penandatangan Utama (atau fallback jika dual-column melewati slot yang sama)
                val singleRes = tteRepo.submitSignatureRequest(
                    mail = record,
                    targetSignatory = mainSignatory,
                    actorName = activeName.ifBlank { "Petugas Pusdalops-PB" },
                    actorNip = activeNip,
                    actorRole = activeRole
                )
                val createdReq = singleRes.getOrNull()
                if (createdReq != null) {
                    val refreshed = _outgoingMails.value.firstOrNull { it.id == record.id } ?: record.copy(
                        tteStatus = com.example.model.TteWorkflowStatus.PENDING,
                        tteRequestId = createdReq.id,
                        tteTargetSignatory = mainSignatory.nip,
                        tteTargetSignatoryName = mainSignatory.fullName
                    )
                    return@withContext Result.success(refreshed)
                }
            }
        }

        Result.success(record)
    }

    internal fun applyLocalTteUpdate(
        mailId: String,
        mailType: EOfficeMailType,
        transform: (EOfficeMailRecord) -> EOfficeMailRecord
    ) {
        if (mailType == EOfficeMailType.OUTGOING) {
            val updated = _outgoingMails.value.map { if (it.id == mailId) transform(it) else it }
            _outgoingMails.value = updated
            saveLocalCache(EOfficeMailType.OUTGOING, updated)
        } else {
            val updated = _incomingMails.value.map { if (it.id == mailId) transform(it) else it }
            _incomingMails.value = updated
            saveLocalCache(EOfficeMailType.INCOMING, updated)
        }
    }

    suspend fun issueDisposition(
        mail: EOfficeMailRecord,
        recipient: EOfficeOfficerOption,
        instruksi: String,
        actorName: String,
        actorNip: String,
        actorRole: String
    ): Result<EOfficeMailRecord> = withContext(Dispatchers.IO) {
        if (OfficerAuthManager.isDemoSessionActive(appContext)) {
            return@withContext Result.failure(
                SecurityException("Mode Demo Sandbox: Pengiriman Disposisi ke server E-Office BPBD Mukomuko dinonaktifkan demi keamanan arsip asli.")
            )
        }
        if (!isFirebaseSignedIn()) {
            _requiresFirebaseAuth.value = true
            return@withContext Result.failure(
                SecurityException("Sesi Google Petugas belum terhubung. Hubungkan Akun Google Petugas untuk menyimpan Disposisi.")
            )
        }
        if (!UserRole.canIssueEOfficeDisposition(actorRole)) {
            return@withContext Result.failure(
                SecurityException("Akses ditolak (RBAC): Hanya Manajer / Sekretaris / Kalak yang dapat memberikan Disposisi.")
            )
        }
        val cleanInstruction = instruksi.trim()
        if (cleanInstruction.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Instruksi disposisi wajib diisi.")
            )
        }
        if (recipient.fullName.isBlank() || recipient.nip.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Pilih petugas penerima disposisi dari koleksi officers.")
            )
        }

        val now = System.currentTimeMillis()
        val actorDisplay = if (actorNip.isNotBlank()) {
            "${actorName.trim()} (NIP. ${actorNip.trim()})"
        } else {
            actorName.trim().ifBlank { "Manajer / Sekretaris" }
        }

        val updatePayload = mapOf(
            "status" to EOfficeMailStatus.DIDISPOSISI,
            "disposisi_penerima_nama" to recipient.fullName.trim().take(150),
            "disposisi_penerima_nip" to recipient.nip.trim().take(64),
            "disposisi_penerima_role" to recipient.role.trim().take(80),
            "disposisi_instruksi" to cleanInstruction.take(2000),
            "disposisi_by" to actorDisplay.take(150),
            "disposisi_by_nip" to actorNip.trim().take(64),
            "disposisi_by_role" to actorRole.trim().take(80),
            "disposisi_at" to now,
            "updated_at" to now,
            "updated_by_role" to actorRole.trim().take(80)
        )

        return@withContext try {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrThrow()
            db.collection(EOfficeMailType.INCOMING.collectionName)
                .document(mail.id)
                .setMergeWithVersion(updatePayload)
                .await()

            val updatedRecord = mail.copy(
                status = EOfficeMailStatus.DIDISPOSISI,
                disposisiPenerimaNama = recipient.fullName.trim(),
                disposisiPenerimaNip = recipient.nip.trim(),
                disposisiPenerimaRole = recipient.role.trim(),
                disposisiInstruksi = cleanInstruction,
                disposisiBy = actorDisplay,
                disposisiByNip = actorNip.trim(),
                disposisiByRole = actorRole.trim(),
                disposisiAtMillis = now,
                updatedAtMillis = now,
                updatedByRole = actorRole.trim()
            )
            val newList = _incomingMails.value.map { if (it.id == mail.id) updatedRecord else it }
            _incomingMails.value = newList
            saveLocalCache(EOfficeMailType.INCOMING, newList)
            evaluateDispositionAlerts(newList)

            // Kirim notifikasi langsung ke perangkat penerima jika penerima sedang aktif di perangkat ini
            val activeSessionNip = OfficerAuthManager(appContext).getOfficerBadgeId().trim()
            if (activeSessionNip.equals(recipient.nip.trim(), ignoreCase = true) ||
                recipient.nip.trim().equals(actorNip.trim(), ignoreCase = true)
            ) {
                EOfficeNotificationHelper.sendDispositionNotification(appContext, updatedRecord, recipient.nip)
            }
            Result.success(updatedRecord)
        } catch (t: Throwable) {
            Log.e(TAG, "issueDisposition failed: ${t.message}", t)
            Result.failure(
                IllegalStateException("Gagal menyimpan Disposisi ke Firestore: ${t.localizedMessage}", t)
            )
        }
    }

    suspend fun markMailAsCompleted(
        mail: EOfficeMailRecord,
        completionNote: String,
        actorName: String,
        actorNip: String,
        actorRole: String
    ): Result<EOfficeMailRecord> = withContext(Dispatchers.IO) {
        if (OfficerAuthManager.isDemoSessionActive(appContext)) {
            return@withContext Result.failure(
                SecurityException("Mode Demo Sandbox: Perubahan status arsip E-Office server dinonaktifkan demi keamanan data asli.")
            )
        }
        if (!isFirebaseSignedIn()) {
            _requiresFirebaseAuth.value = true
            return@withContext Result.failure(
                SecurityException("Sesi Google Petugas belum terhubung. Hubungkan Akun Google Petugas untuk memperbarui status surat.")
            )
        }
        if (!UserRole.canCompleteEOfficeMail(actorRole)) {
            return@withContext Result.failure(
                SecurityException("Akses ditolak: Role Anda tidak memiliki izin menyelesaikan surat.")
            )
        }
        val now = System.currentTimeMillis()
        val actorDisplay = if (actorNip.isNotBlank()) {
            "${actorName.trim()} (NIP. ${actorNip.trim()})"
        } else {
            actorName.trim().ifBlank { "Koord. Administrasi / Operator" }
        }
        val cleanNote = completionNote.trim().ifBlank { "Disposisi telah dilaksanakan dan ditindaklanjuti." }
        val payload = mapOf(
            "status" to EOfficeMailStatus.SELESAI,
            "selesai_by" to actorDisplay.take(150),
            "selesai_by_nip" to actorNip.trim().take(64),
            "selesai_by_role" to actorRole.trim().ifBlank { "Koord. Administrasi" }.take(80),
            "selesai_catatan" to cleanNote.take(1000),
            "selesai_at" to now,
            "updated_at" to now,
            "updated_by_role" to actorRole.trim().ifBlank { "Koord. Administrasi" }.take(80)
        )

        return@withContext try {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrThrow()
            db.collection(mail.mailType.collectionName)
                .document(mail.id)
                .setMergeWithVersion(payload)
                .await()

            val updatedRecord = mail.copy(
                status = EOfficeMailStatus.SELESAI,
                selesaiBy = actorDisplay,
                selesaiByNip = actorNip.trim(),
                selesaiByRole = actorRole.trim(),
                selesaiCatatan = cleanNote,
                selesaiAtMillis = now,
                updatedAtMillis = now,
                updatedByRole = actorRole.trim()
            )
            if (mail.mailType == EOfficeMailType.INCOMING) {
                val newList = _incomingMails.value.map { if (it.id == mail.id) updatedRecord else it }
                _incomingMails.value = newList
                saveLocalCache(EOfficeMailType.INCOMING, newList)
                evaluateDispositionAlerts(newList)
            } else {
                val newList = _outgoingMails.value.map { if (it.id == mail.id) updatedRecord else it }
                _outgoingMails.value = newList
                saveLocalCache(EOfficeMailType.OUTGOING, newList)
            }
            Result.success(updatedRecord)
        } catch (t: Throwable) {
            Log.e(TAG, "markMailAsCompleted failed: ${t.message}", t)
            Result.failure(
                IllegalStateException("Gagal memperbarui status Selesai di Firestore: ${t.localizedMessage}", t)
            )
        }
    }

    private fun evaluateDispositionAlerts(incomingList: List<EOfficeMailRecord>) {
        val officerAuth = OfficerAuthManager(appContext)
        val activeNip = officerAuth.getOfficerBadgeId().trim().replace(Regex("[\\s\\-]+"), "")
        val activeName = officerAuth.getOfficerName().trim()

        val mine = incomingList.filter { mail ->
            mail.status == EOfficeMailStatus.DIDISPOSISI && (
                (activeNip.isNotBlank() && mail.disposisiPenerimaNip.replace(Regex("[\\s\\-]+"), "").equals(activeNip, ignoreCase = true)) ||
                    (activeName.isNotBlank() && mail.disposisiPenerimaNama.equals(activeName, ignoreCase = true))
                )
        }
        _myPendingDispositions.value = mine

        if (officerAuth.isOfficerLoggedIn() && activeNip.isNotBlank()) {
            mine.forEach { mail ->
                val ts = if (mail.disposisiAtMillis > 0L) mail.disposisiAtMillis else mail.updatedAtMillis
                if (!EOfficeNotificationHelper.wasDispositionNotified(appContext, activeNip, mail.id, ts)) {
                    EOfficeNotificationHelper.sendDispositionNotification(appContext, mail, activeNip)
                }
            }
        }
    }

    private fun mergeOfficers(cloudProfiles: List<OfficerProfile>): List<EOfficeOfficerOption> {
        val local = loadLocalOfficers()
        val byNip = linkedMapOf<String, EOfficeOfficerOption>()
        cloudProfiles.forEach { p ->
            val cleanNip = p.nip.trim().replace(Regex("[\\s\\-]+"), "")
            val key = cleanNip.lowercase(Locale.ROOT).ifBlank { p.fullName.trim().lowercase(Locale.ROOT) }
            if (p.fullName.isNotBlank()) {
                byNip[key] = EOfficeOfficerOption(
                    id = p.id.ifBlank { cleanNip },
                    nip = cleanNip.ifBlank { p.nip.trim() },
                    fullName = p.fullName.trim(),
                    role = p.role.trim(),
                    unit = p.unit.trim()
                )
            }
        }
        local.forEach { opt ->
            val key = opt.nip.lowercase(Locale.ROOT).ifBlank { opt.fullName.lowercase(Locale.ROOT) }
            if (!byNip.containsKey(key)) {
                byNip[key] = opt
            }
        }
        return byNip.values.sortedBy { it.fullName }
    }

    private fun loadLocalOfficers(): List<EOfficeOfficerOption> {
        val roster = try {
            OfficerAuthManager(appContext).getOfficerRoster()
        } catch (_: Exception) {
            emptyList()
        }
        val byNip = linkedMapOf<String, EOfficeOfficerOption>()
        roster.forEach { p ->
            val cleanNip = p.nip.trim().replace(Regex("[\\s\\-]+"), "")
            val key = cleanNip.lowercase(Locale.ROOT).ifBlank { p.fullName.trim().lowercase(Locale.ROOT) }
            if (p.fullName.isNotBlank()) {
                byNip[key] = EOfficeOfficerOption(
                    id = p.id.ifBlank { cleanNip },
                    nip = cleanNip.ifBlank { p.nip.trim() },
                    fullName = p.fullName.trim(),
                    role = p.role.trim(),
                    unit = p.unit.trim()
                )
            }
        }
        OfficialAsnBpbdPersonnel.ALL_OFFICIAL_PERSONNEL.forEach { asn ->
            val cleanNip = asn.nip.trim().replace(Regex("[\\s\\-]+"), "")
            val key = cleanNip.lowercase(Locale.ROOT)
            if (!byNip.containsKey(key)) {
                byNip[key] = EOfficeOfficerOption(
                    id = "asn_$cleanNip",
                    nip = cleanNip,
                    fullName = asn.name,
                    role = asn.role,
                    unit = asn.unit
                )
            }
        }
        return byNip.values.sortedBy { it.fullName }
    }

    private fun saveLocalCache(mailType: EOfficeMailType, records: List<EOfficeMailRecord>) {
        try {
            val arr = JSONArray()
            records.take(300).forEach { record ->
                arr.put(JSONObject(record.toLocalSerializationMap()))
            }
            val key = if (mailType == EOfficeMailType.INCOMING) KEY_CACHE_INCOMING else KEY_CACHE_OUTGOING
            prefs.edit().putString(key, arr.toString()).apply()
        } catch (e: Exception) {
            Log.w(TAG, "Cache save warning: ${e.message}")
        }
    }

    private fun loadLocalCache(mailType: EOfficeMailType): List<EOfficeMailRecord> {
        return try {
            val key = if (mailType == EOfficeMailType.INCOMING) KEY_CACHE_INCOMING else KEY_CACHE_OUTGOING
            val raw = prefs.getString(key, null) ?: return emptyList()
            val arr = JSONArray(raw)
            val result = mutableListOf<EOfficeMailRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val map = linkedMapOf<String, Any?>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map[k] = obj.opt(k)
                }
                val id = obj.optString("id", "cached_$i")
                result.add(EOfficeMailRecord.fromMap(id, mailType, map))
            }
            result.sortedByDescending { it.createdAtMillis }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private const val TAG = "EOfficeRepository"
        private const val PREFS_NAME = "bpbd_eoffice_cache_prefs"
        private const val KEY_CACHE_INCOMING = "cache_incoming_mails_json"
        private const val KEY_CACHE_OUTGOING = "cache_outgoing_mails_json"

        @Volatile
        private var INSTANCE: EOfficeRepository? = null

        fun getInstance(context: Context): EOfficeRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: EOfficeRepository(context.applicationContext).also { INSTANCE = it }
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
