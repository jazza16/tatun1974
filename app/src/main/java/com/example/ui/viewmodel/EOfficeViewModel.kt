package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.api.EOfficeUploadedFile
import com.example.data.api.FirebaseStorageEOfficeUploader
import com.example.data.repository.EOfficeRepository
import com.example.data.repository.TteApprovalRepository
import com.example.model.EOfficeMailRecord
import com.example.model.EOfficeMailStatus
import com.example.model.EOfficeMailType
import com.example.model.EOfficeOfficerOption
import com.example.model.SignatureRequestRecord
import com.example.security.UserRole
import com.example.util.SuratKeluarPdfGenerator
import com.example.util.TrcAssignmentPdfGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class EOfficeViewModel(
    private val appContext: Context,
    private val repository: EOfficeRepository,
    private val tteRepository: TteApprovalRepository
) : ViewModel() {

    val incomingMails: StateFlow<List<EOfficeMailRecord>> = repository.incomingMails
    val outgoingMails: StateFlow<List<EOfficeMailRecord>> = repository.outgoingMails
    val officers: StateFlow<List<EOfficeOfficerOption>> = repository.officers
    val syncStatus: StateFlow<String> = repository.syncStatus
    val requiresFirebaseAuth: StateFlow<Boolean> = repository.requiresFirebaseAuth
    val myPendingDispositions: StateFlow<List<EOfficeMailRecord>> = repository.myPendingDispositions

    val signatureRequests: StateFlow<List<SignatureRequestRecord>> = tteRepository.allRequests
    val pendingTteForMe: StateFlow<List<SignatureRequestRecord>> = tteRepository.pendingForCurrentSignatory
    val mySubmittedTteRequests: StateFlow<List<SignatureRequestRecord>> = tteRepository.mySubmittedRequests

    val authorizedTteSignatories: StateFlow<List<EOfficeOfficerOption>> = repository.officers
        .map { list -> list.filter { UserRole.canSignTte(it.role) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dispositionMails: StateFlow<List<EOfficeMailRecord>> = repository.incomingMails
        .map { list ->
            list.filter {
                it.status == EOfficeMailStatus.DIDISPOSISI ||
                    (it.status == EOfficeMailStatus.SELESAI && it.disposisiInstruksi.isNotBlank())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isUploadingAttachment = MutableStateFlow(false)
    val isUploadingAttachment: StateFlow<Boolean> = _isUploadingAttachment.asStateFlow()

    private val _uploadedAttachment = MutableStateFlow<EOfficeUploadedFile?>(null)
    val uploadedAttachment: StateFlow<EOfficeUploadedFile?> = _uploadedAttachment.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isFeedbackError = MutableStateFlow(false)
    val isFeedbackError: StateFlow<Boolean> = _isFeedbackError.asStateFlow()

    init {
        repository.startRealtimeListeners()
        repository.refreshOfficers()
        repository.refreshAlertsForActiveOfficer()
        tteRepository.startRealtimeListener()
        tteRepository.refreshForActiveOfficer()
    }

    fun onFirebaseAuthConnected() {
        repository.startRealtimeListeners()
        repository.refreshOfficers()
        repository.refreshAlertsForActiveOfficer()
        tteRepository.startRealtimeListener()
        tteRepository.refreshForActiveOfficer()
    }

    fun clearAttachmentState() {
        _uploadedAttachment.value = null
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
        _isFeedbackError.value = false
    }

    fun suggestNextOutgoingNumber(
        classification: com.example.model.ArchiveClassification = com.example.model.ArchiveClassification.KEBENCANAAN_UMUM,
        dateIso: String = ""
    ): String = repository.generateNextOutgoingNumber(classification = classification, dateIso = dateIso)

    fun uploadAttachment(uri: Uri, mailType: EOfficeMailType) {
        if (_isUploadingAttachment.value) return
        _isUploadingAttachment.value = true
        _feedbackMessage.value = null
        _isFeedbackError.value = false
        val tempId = "${mailType.name}_${System.currentTimeMillis()}"
        viewModelScope.launch {
            val res = FirebaseStorageEOfficeUploader.uploadMailAttachment(
                context = appContext,
                uri = uri,
                mailType = mailType,
                mailId = tempId
            )
            res.onSuccess { uploaded ->
                _uploadedAttachment.value = uploaded
                _isFeedbackError.value = false
                _feedbackMessage.value = "File \"${uploaded.fileName}\" berhasil diunggah ke Firebase Storage."
            }.onFailure { err ->
                _isFeedbackError.value = true
                _feedbackMessage.value = err.localizedMessage ?: "Gagal mengunggah lampiran."
            }
            _isUploadingAttachment.value = false
        }
    }

    /**
     * Membuat draf PDF Surat Keluar resmi TANPA QR Code TTE.
     * QR Code TTE baru ditempelkan setelah Operator mengajukan "Ajukan TTE"
     * dan ASN/Pejabat menyetujuinya dengan verifikasi 2FA.
     */
    fun generateAndUploadDraftOutgoingPdf(
        nomorSurat: String,
        tanggal: String,
        tujuan: String,
        perihal: String,
        ringkasanIsi: String,
        pejabatNama: String,
        pejabatJabatan: String,
        pejabatNip: String
    ) {
        if (_isUploadingAttachment.value) return
        if (nomorSurat.isBlank() || tujuan.isBlank() || perihal.isBlank()) {
            _isFeedbackError.value = true
            _feedbackMessage.value = "Isi Nomor Surat, Tujuan, dan Perihal terlebih dahulu sebelum membuat draf PDF."
            return
        }
        _isUploadingAttachment.value = true
        _feedbackMessage.value = null
        _isFeedbackError.value = false

        viewModelScope.launch {
            val (defaultKalaksa, defaultNip) = TrcAssignmentPdfGenerator.resolveKalaksaIdentity(appContext)
            val resolvedName = pejabatNama.trim().ifBlank { defaultKalaksa }
            val resolvedJabatan = pejabatJabatan.trim().ifBlank { "Kepala Pelaksana BPBD Kabupaten Mukomuko" }
            val resolvedNip = pejabatNip.trim().ifBlank { defaultNip }

            val draftFile = runCatching {
                SuratKeluarPdfGenerator.generateUnsignedDraftFileForUpload(
                    context = appContext,
                    nomorSurat = nomorSurat.trim(),
                    tanggal = tanggal.trim().ifBlank { EOfficeMailRecord.todayIsoDate() },
                    tujuan = tujuan.trim(),
                    perihal = perihal.trim(),
                    ringkasanIsi = ringkasanIsi.trim(),
                    namaPejabat = resolvedName,
                    jabatanPejabat = resolvedJabatan,
                    nipPejabat = resolvedNip
                )
            }.getOrNull()

            if (draftFile == null) {
                _isFeedbackError.value = true
                _feedbackMessage.value = "Gagal membuat berkas draf PDF Surat Keluar."
                _isUploadingAttachment.value = false
                return@launch
            }

            val res = FirebaseStorageEOfficeUploader.uploadMailAttachment(
                context = appContext,
                uri = Uri.fromFile(draftFile),
                mailType = EOfficeMailType.OUTGOING,
                mailId = "DRAFT_${System.currentTimeMillis()}"
            )
            res.onSuccess { uploaded ->
                _uploadedAttachment.value = uploaded
                _isFeedbackError.value = false
                _feedbackMessage.value = "Draf PDF (${uploaded.fileName}) berhasil diunggah. Simpan lalu Ajukan TTE ke Pejabat."
            }.onFailure { err ->
                _isFeedbackError.value = true
                _feedbackMessage.value = err.localizedMessage ?: "Gagal mengunggah draf PDF ke Firebase Storage."
            }
            _isUploadingAttachment.value = false
        }
    }

    fun submitIncomingMail(
        nomorSurat: String,
        tanggal: String,
        pengirim: String,
        perihal: String,
        actorName: String,
        actorNip: String,
        actorRole: String,
        onSuccess: (EOfficeMailRecord) -> Unit
    ) {
        val attachment = _uploadedAttachment.value
        if (attachment == null || attachment.downloadUrl.isBlank()) {
            _isFeedbackError.value = true
            _feedbackMessage.value = "Harap unggah file scan PDF atau Foto surat terlebih dahulu."
            return
        }
        if (_isSubmitting.value) return
        _isSubmitting.value = true
        viewModelScope.launch {
            val res = repository.createIncomingMail(
                nomorSurat = nomorSurat,
                tanggal = tanggal,
                pengirim = pengirim,
                perihal = perihal,
                fileUrl = attachment.downloadUrl,
                fileName = attachment.fileName,
                fileMimeType = attachment.mimeType,
                createdByName = actorName,
                createdByNip = actorNip,
                createdByRole = actorRole
            )
            res.onSuccess { saved ->
                _uploadedAttachment.value = null
                _isFeedbackError.value = false
                _feedbackMessage.value = "Surat Masuk ${saved.nomorSurat} tersimpan (Status: Baru)."
                onSuccess(saved)
            }.onFailure { err ->
                _isFeedbackError.value = true
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menyimpan Surat Masuk."
            }
            _isSubmitting.value = false
        }
    }

    fun submitOutgoingMail(
        nomorSurat: String,
        isAutoNumber: Boolean,
        tanggal: String,
        tujuan: String,
        perihal: String,
        status: String,
        actorName: String,
        actorNip: String,
        actorRole: String,
        pejabatNama: String = "",
        pejabatJabatan: String = "",
        pejabatNip: String = "",
        ringkasanIsi: String = "",
        autoSubmitTte: Boolean = true,
        targetSignatoryOption: EOfficeOfficerOption? = null,
        onSuccess: (EOfficeMailRecord) -> Unit
    ) {
        if (_isSubmitting.value) return
        _isSubmitting.value = true
        viewModelScope.launch {
            var attachment = _uploadedAttachment.value
            // Jika petugas belum menekan tombol "Buat Draf PDF" secara manual, buatkan otomatis dalam 1 klik
            if (attachment == null || attachment.downloadUrl.isBlank()) {
                val (defaultKalaksa, defaultNip) = TrcAssignmentPdfGenerator.resolveKalaksaIdentity(appContext)
                val resolvedName = pejabatNama.trim().ifBlank { defaultKalaksa }
                val resolvedJabatan = pejabatJabatan.trim().ifBlank { "Kepala Pelaksana BPBD Kabupaten Mukomuko" }
                val resolvedNip = pejabatNip.trim().ifBlank { defaultNip }

                val draftFile = runCatching {
                    SuratKeluarPdfGenerator.generateUnsignedDraftFileForUpload(
                        context = appContext,
                        nomorSurat = nomorSurat.trim(),
                        tanggal = tanggal.trim().ifBlank { EOfficeMailRecord.todayIsoDate() },
                        tujuan = tujuan.trim(),
                        perihal = perihal.trim(),
                        ringkasanIsi = ringkasanIsi.trim(),
                        namaPejabat = resolvedName,
                        jabatanPejabat = resolvedJabatan,
                        nipPejabat = resolvedNip
                    )
                }.getOrNull()

                if (draftFile != null) {
                    val uploadRes = FirebaseStorageEOfficeUploader.uploadMailAttachment(
                        context = appContext,
                        uri = Uri.fromFile(draftFile),
                        mailType = EOfficeMailType.OUTGOING,
                        mailId = "DRAFT_${System.currentTimeMillis()}"
                    )
                    attachment = uploadRes.getOrNull() ?: com.example.data.api.EOfficeUploadedFile(
                        downloadUrl = Uri.fromFile(draftFile).toString(),
                        fileName = draftFile.name,
                        mimeType = "application/pdf",
                        sizeBytes = draftFile.length()
                    )
                }
            }

            if (attachment == null || attachment.downloadUrl.isBlank()) {
                _isFeedbackError.value = true
                _feedbackMessage.value = "Harap buat Draf PDF atau unggah file scan surat terlebih dahulu."
                _isSubmitting.value = false
                return@launch
            }

            val res = repository.createOutgoingMail(
                nomorSurat = nomorSurat,
                isAutoNumber = isAutoNumber,
                tanggal = tanggal,
                tujuan = tujuan,
                perihal = perihal,
                fileUrl = attachment.downloadUrl,
                fileName = attachment.fileName,
                fileMimeType = attachment.mimeType,
                status = status,
                createdByName = actorName,
                createdByNip = actorNip,
                createdByRole = actorRole,
                tteDocId = "",
                pejabatNama = pejabatNama,
                pejabatNip = pejabatNip
            )
            res.onSuccess { saved ->
                _uploadedAttachment.value = null
                if (autoSubmitTte &&
                    status == EOfficeMailStatus.BARU &&
                    com.example.security.UserRole.canRequestTteForDocument(
                        role = actorRole,
                        category = com.example.model.TteDocumentCategory.OUTGOING_MAIL
                    )
                ) {
                    val resolvedSignatory = targetSignatoryOption ?: run {
                        val cleanNip = com.example.model.SignatureRequestRecord.normalizeNip(pejabatNip)
                        officers.value.firstOrNull {
                            com.example.model.SignatureRequestRecord.normalizeNip(it.nip).equals(cleanNip, ignoreCase = true)
                        } ?: EOfficeOfficerOption(
                            id = "SIG_${cleanNip.ifBlank { "197906072006041011" }}",
                            nip = cleanNip.ifBlank { "197906072006041011" },
                            fullName = pejabatNama.ifBlank { "RURI IRWANDI, ST, MT" },
                            role = "Pengawas",
                            unit = pejabatJabatan.ifBlank { "Kepala Pelaksana BPBD Kab. Mukomuko" }
                        )
                    }
                    val tteRes = tteRepository.submitSignatureRequest(
                        mail = saved,
                        targetSignatory = resolvedSignatory,
                        actorName = actorName,
                        actorNip = actorNip,
                        actorRole = actorRole
                    )
                    tteRes.onSuccess {
                        _isFeedbackError.value = false
                        _feedbackMessage.value =
                            "Surat Keluar ${saved.nomorSurat} tersimpan & pengajuan TTE otomatis terkirim ke ${resolvedSignatory.fullName}."
                    }.onFailure { err ->
                        _isFeedbackError.value = false
                        _feedbackMessage.value =
                            "Surat Keluar ${saved.nomorSurat} tersimpan (Draf). Pengajuan TTE tertunda: ${err.localizedMessage ?: "cek koneksi"}."
                    }
                } else {
                    _isFeedbackError.value = false
                    _feedbackMessage.value = "Surat Keluar ${saved.nomorSurat} berhasil disimpan ke E-Office."
                }
                onSuccess(saved)
            }.onFailure { err ->
                _isFeedbackError.value = true
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menyimpan Surat Keluar."
            }
            _isSubmitting.value = false
        }
    }

    fun submitTteRequest(
        mail: EOfficeMailRecord,
        targetSignatory: EOfficeOfficerOption,
        actorName: String,
        actorNip: String,
        actorRole: String,
        onSuccess: (SignatureRequestRecord) -> Unit = {}
    ) {
        if (_isSubmitting.value) return
        _isSubmitting.value = true
        viewModelScope.launch {
            val res = tteRepository.submitSignatureRequest(
                mail = mail,
                targetSignatory = targetSignatory,
                actorName = actorName,
                actorNip = actorNip,
                actorRole = actorRole
            )
            res.onSuccess { req ->
                _isFeedbackError.value = false
                _feedbackMessage.value =
                    "Pengajuan TTE dikirim ke ${targetSignatory.fullName}. Status: Menunggu Persetujuan."
                onSuccess(req)
            }.onFailure { err ->
                _isFeedbackError.value = true
                _feedbackMessage.value = err.localizedMessage ?: "Gagal mengajukan TTE ke Pejabat."
            }
            _isSubmitting.value = false
        }
    }

    fun submitDisposition(
        mail: EOfficeMailRecord,
        recipient: EOfficeOfficerOption,
        instruksi: String,
        actorName: String,
        actorNip: String,
        actorRole: String,
        onSuccess: (EOfficeMailRecord) -> Unit
    ) {
        if (_isSubmitting.value) return
        _isSubmitting.value = true
        viewModelScope.launch {
            val res = repository.issueDisposition(
                mail = mail,
                recipient = recipient,
                instruksi = instruksi,
                actorName = actorName,
                actorNip = actorNip,
                actorRole = actorRole
            )
            res.onSuccess { updated ->
                _isFeedbackError.value = false
                _feedbackMessage.value =
                    "Disposisi disimpan (Status: Didisposisi). Notifikasi dikirim ke ${recipient.fullName}."
                onSuccess(updated)
            }.onFailure { err ->
                _isFeedbackError.value = true
                _feedbackMessage.value = err.localizedMessage ?: "Gagal memberi disposisi."
            }
            _isSubmitting.value = false
        }
    }

    fun markCompleted(
        mail: EOfficeMailRecord,
        completionNote: String,
        actorName: String,
        actorNip: String,
        actorRole: String,
        onSuccess: (EOfficeMailRecord) -> Unit = {}
    ) {
        if (_isSubmitting.value) return
        _isSubmitting.value = true
        viewModelScope.launch {
            val res = repository.markMailAsCompleted(
                mail = mail,
                completionNote = completionNote,
                actorName = actorName,
                actorNip = actorNip,
                actorRole = actorRole
            )
            res.onSuccess { updated ->
                _isFeedbackError.value = false
                _feedbackMessage.value = "Surat ${updated.nomorSurat} ditandai Selesai."
                onSuccess(updated)
            }.onFailure { err ->
                _isFeedbackError.value = true
                _feedbackMessage.value = err.localizedMessage ?: "Gagal memperbarui status Selesai."
            }
            _isSubmitting.value = false
        }
    }

    fun revokeOutgoingDocument(
        mail: EOfficeMailRecord,
        reason: String,
        actorName: String,
        actorNip: String,
        actorRole: String,
        onSuccess: () -> Unit = {}
    ) {
        if (_isSubmitting.value) return
        val docId = mail.tteDocId.trim()
        if (docId.isBlank()) {
            _isFeedbackError.value = true
            _feedbackMessage.value = "Dokumen ini belum memiliki ID TTE QR untuk dibatalkan."
            return
        }
        _isSubmitting.value = true
        viewModelScope.launch {
            val res = tteRepository.revokeApprovedDocument(
                docId = docId,
                reason = reason,
                actorName = actorName,
                actorNip = actorNip,
                actorRole = actorRole,
                requestId = mail.tteRequestId,
                mailId = mail.id,
                mailType = mail.mailType.name
            )
            res.onSuccess {
                _isFeedbackError.value = false
                _feedbackMessage.value =
                    "Dokumen ${mail.nomorSurat} telah DIBATALKAN (REVOKED). QR Code kini menampilkan status tidak berlaku."
                onSuccess()
            }.onFailure { err ->
                _isFeedbackError.value = true
                _feedbackMessage.value = err.localizedMessage ?: "Gagal membatalkan dokumen TTE."
            }
            _isSubmitting.value = false
        }
    }
}

class EOfficeViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(EOfficeViewModel::class.java)) {
            val appCtx = context.applicationContext
            return EOfficeViewModel(
                appContext = appCtx,
                repository = EOfficeRepository.getInstance(appCtx),
                tteRepository = TteApprovalRepository.getInstance(appCtx)
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
