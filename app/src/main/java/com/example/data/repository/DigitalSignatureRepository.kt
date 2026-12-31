package com.example.data.repository

import android.content.Context
import com.example.util.setWithVersion
import com.example.util.updateWithVersion
import android.util.Log
import com.example.data.local.FirestoreHelper
import com.example.model.DigitalSignatureRecord
import com.example.model.DigitalSignatureStatus
import com.example.model.SignatureVerificationResult
import com.example.model.TteLegalClassification
import com.example.security.UserRole
import com.example.util.QrCodeGenerator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

/**
 * Repository terpusat Tanda Tangan Elektronik (TTE) Internal BPBD berbasis QR Code
 * pada koleksi Cloud Firestore `digital_signatures`.
 *
 * Keamanan:
 * - Pembacaan per-dokumen (`get`) terbuka untuk publik (tanpa login) agar Kepolisian, BNPB,
 *   instansi mitra, dan masyarakat dapat memindai QR Code verifikasi secara langsung.
 * - Penerbitan (`VALID`) & pembatalan (`REVOKED`) dikunci di sisi server & Firestore Rules.
 */
class DigitalSignatureRepository private constructor(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun registerSignature(
        docId: String = UUID.randomUUID().toString(),
        namaPejabat: String,
        jabatan: String,
        nipPejabat: String = "",
        tanggalTtd: String = DigitalSignatureRecord.formatSignatureDateWib(),
        nomorSurat: String = "",
        jenisDokumen: String = "Surat Keluar",
        perihal: String = "",
        mailId: String = "",
        createdBy: String = namaPejabat,
        createdByRole: String = "Operator Pusdalops-PB"
    ): Result<DigitalSignatureRecord> = withContext(Dispatchers.IO) {
        val cleanDocId = docId.trim().ifBlank { UUID.randomUUID().toString() }
        val record = DigitalSignatureRecord(
            docId = cleanDocId,
            namaPejabat = namaPejabat.trim().ifBlank { "Pejabat BPBD Mukomuko" },
            jabatan = jabatan.trim().ifBlank { "Kepala Pelaksana BPBD Kabupaten Mukomuko" },
            tanggalTtd = tanggalTtd.trim().ifBlank { DigitalSignatureRecord.formatSignatureDateWib() },
            status = DigitalSignatureStatus.VALID,
            nipPejabat = nipPejabat.trim(),
            nomorSurat = nomorSurat.trim(),
            jenisDokumen = jenisDokumen.trim().ifBlank { "Dokumen Dinas" },
            perihal = perihal.trim(),
            mailId = mailId.trim(),
            verifyUrl = QrCodeGenerator.buildVerifyUrl(cleanDocId),
            tteLevel = TteLegalClassification.INTERNAL_BPBD_LABEL,
            createdBy = createdBy.trim().ifBlank { namaPejabat.trim() },
            createdByRole = createdByRole.trim().ifBlank { "Operator Pusdalops-PB" }
        )
        if (com.example.data.local.OfficerAuthManager.isDemoSessionActive(appContext) ||
            com.example.training.SandboxTrainingManager.isSandboxModeActive()
        ) {
            return@withContext Result.success(record)
        }
        saveToLocalCache(record)

        return@withContext try {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrThrow()
            val docRef = db.collection(DigitalSignatureRecord.COLLECTION_DIGITAL_SIGNATURES)
                .document(cleanDocId)
            docRef.setWithVersion(record.toCreateFirestoreMap()).await()
            // Konfirmasi langsung ke server Firebase Cloud Firestore agar langsung diakui saat QR dipindai
            runCatching { docRef.get(Source.SERVER).await() }
            Log.i(TAG, "TTE Internal BPBD tersimpan & diakui Firebase di digital_signatures/$cleanDocId (${record.nomorSurat})")
            Result.success(record)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w(TAG, "Gagal sinkron TTE ke Firestore (tersimpan di cache lokal): ${t.message}")
            Result.failure(t)
        }
    }

    fun registerSignatureAsync(
        docId: String,
        namaPejabat: String,
        jabatan: String,
        nipPejabat: String = "",
        tanggalTtd: String = DigitalSignatureRecord.formatSignatureDateWib(),
        nomorSurat: String = "",
        jenisDokumen: String = "Surat Tugas",
        perihal: String = "",
        mailId: String = "",
        createdBy: String = namaPejabat,
        createdByRole: String = "Manajer Pusdalops-PB"
    ) {
        val cleanDocId = docId.trim().ifBlank { UUID.randomUUID().toString() }
        saveToLocalCache(
            DigitalSignatureRecord(
                docId = cleanDocId,
                namaPejabat = namaPejabat.trim().ifBlank { "Pejabat BPBD Mukomuko" },
                jabatan = jabatan.trim().ifBlank { "Kepala Pelaksana BPBD Kabupaten Mukomuko" },
                tanggalTtd = tanggalTtd,
                status = DigitalSignatureStatus.VALID,
                nipPejabat = nipPejabat.trim(),
                nomorSurat = nomorSurat.trim(),
                jenisDokumen = jenisDokumen.trim(),
                perihal = perihal.trim(),
                mailId = mailId.trim(),
                verifyUrl = QrCodeGenerator.buildVerifyUrl(cleanDocId),
                tteLevel = TteLegalClassification.INTERNAL_BPBD_LABEL,
                createdBy = createdBy.trim(),
                createdByRole = createdByRole.trim()
            )
        )
        ioScope.launch {
            registerSignature(
                docId = cleanDocId,
                namaPejabat = namaPejabat,
                jabatan = jabatan,
                nipPejabat = nipPejabat,
                tanggalTtd = tanggalTtd,
                nomorSurat = nomorSurat,
                jenisDokumen = jenisDokumen,
                perihal = perihal,
                mailId = mailId,
                createdBy = createdBy,
                createdByRole = createdByRole
            )
        }
    }

    /**
     * Pembatalan Dokumen (Revoke) — KHUSUS Manajer / Kalak / Sekretaris / Pengawas.
     * Mengubah status di Cloud Firestore `digital_signatures/{doc_id}` dari `VALID` menjadi `REVOKED`
     * beserta jejak audit pejabat pembatal dan alasan pembatalan.
     * Saat QR Code dipindai kembali, halaman verifikasi langsung menampilkan tanda silang merah:
     * `"DOKUMEN TELAH DIBATALKAN"`.
     */
    suspend fun revokeSignature(
        docId: String,
        reason: String,
        actorName: String,
        actorNip: String,
        actorRole: String
    ): Result<DigitalSignatureRecord> = withContext(Dispatchers.IO) {
        if (com.example.data.local.OfficerAuthManager.isDemoSessionActive(appContext) ||
            com.example.training.SandboxTrainingManager.isSandboxModeActive()
        ) {
            return@withContext Result.failure(
                SecurityException("Mode Demo Sandbox: Pembatalan dokumen resmi dinonaktifkan agar arsip produksi BPBD Mukomuko tetap terlindungi.")
            )
        }
        val signedIn = runCatching { FirebaseAuth.getInstance().currentUser != null }.getOrDefault(false)
        if (!signedIn) {
            return@withContext Result.failure(
                SecurityException("Hubungkan Akun Google Petugas terlebih dahulu untuk membatalkan dokumen di server Firebase.")
            )
        }
        if (!UserRole.canRevokeDocument(actorRole)) {
            return@withContext Result.failure(
                SecurityException("Akses ditolak: Hanya Manajer / Kalak / Sekretaris / Pengawas yang berwenang membatalkan dokumen (Revoke).")
            )
        }
        val cleanDocId = QrCodeGenerator.extractDocIdFromVerifyUrl(docId) ?: docId.trim()
        if (cleanDocId.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("ID Dokumen (doc_id) tidak valid."))
        }
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) {
            return@withContext Result.failure(
                IllegalArgumentException("Harap isi alasan pembatalan dokumen minimal 3 karakter.")
            )
        }
        val cleanActorName = actorName.trim().ifBlank { "Manajer BPBD Mukomuko" }.take(150)
        val cleanActorNip = actorNip.trim().take(64)
        val cleanActorRole = actorRole.trim().ifBlank { "Manajer Pusdalops-PB" }.take(80)
        val now = System.currentTimeMillis()

        return@withContext try {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrThrow()
            val docRef = db.collection(DigitalSignatureRecord.COLLECTION_DIGITAL_SIGNATURES)
                .document(cleanDocId)
            val existingSnap = docRef.get(Source.SERVER).await()
            if (!existingSnap.exists() || existingSnap.data == null) {
                return@withContext Result.failure(
                    IllegalStateException("Dokumen TTE ($cleanDocId) tidak ditemukan pada koleksi digital_signatures.")
                )
            }
            val currentRecord = DigitalSignatureRecord.fromMap(existingSnap.id, existingSnap.data!!)
            if (currentRecord.isRevokedStatus) {
                saveToLocalCache(currentRecord)
                return@withContext Result.success(currentRecord)
            }

            val revokeDisplay = if (cleanActorNip.isNotBlank()) {
                "$cleanActorName (NIP. $cleanActorNip)".take(150)
            } else {
                cleanActorName
            }
            val updatePayload = mapOf<String, Any>(
                "status" to DigitalSignatureStatus.REVOKED,
                "revoked_by" to revokeDisplay,
                "revoked_by_nip" to cleanActorNip,
                "revoked_by_role" to cleanActorRole,
                "revoked_reason" to cleanReason.take(500),
                "revoked_at" to now
            )
            docRef.updateWithVersion(updatePayload).await()

            val updatedRecord = currentRecord.copy(
                status = DigitalSignatureStatus.REVOKED,
                revokedBy = revokeDisplay,
                revokedByNip = cleanActorNip,
                revokedByRole = cleanActorRole,
                revokedReason = cleanReason.take(500),
                revokedAtMillis = now
            )
            saveToLocalCache(updatedRecord)
            Log.i(TAG, "Dokumen TTE digital_signatures/$cleanDocId berhasil DIBATALKAN (REVOKED) oleh $revokeDisplay")
            Result.success(updatedRecord)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.e(TAG, "Gagal membatalkan dokumen TTE $cleanDocId: ${t.message}", t)
            Result.failure(
                IllegalStateException(
                    "Gagal memperbarui status REVOKED di Firebase: ${t.localizedMessage ?: "Periksa koneksi & hak akses Manajer"}",
                    t
                )
            )
        }
    }

    /**
     * Verifikasi publik keaslian dokumen (TANPA LOGIN) langsung ke Server Cloud Firestore `digital_signatures/{doc_id}`.
     * Dapat dipindai langsung oleh Kepolisian, BNPB, instansi mitra, maupun masyarakat tanpa akun aplikasi.
     */
    suspend fun verifySignature(rawDocIdOrUrl: String): SignatureVerificationResult = withContext(Dispatchers.IO) {
        val docId = QrCodeGenerator.extractDocIdFromVerifyUrl(rawDocIdOrUrl)
            ?: return@withContext SignatureVerificationResult.InvalidFormat(rawDocIdOrUrl)

        val verifiedNowWib = DigitalSignatureRecord.formatSignatureDateWib()
        return@withContext try {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrThrow()
            val projectId = runCatching { db.app.options.projectId.orEmpty() }
                .getOrDefault("")
                .ifBlank { "jazzakallah" }
            val docRef = db.collection(DigitalSignatureRecord.COLLECTION_DIGITAL_SIGNATURES)
                .document(docId)

            // 1. Verifikasi langsung ke Server Firebase Cloud Firestore (Source.SERVER — publik tanpa login)
            val serverResult = runCatching { docRef.get(Source.SERVER).await() }
            if (serverResult.isSuccess) {
                val snapshot = serverResult.getOrThrow()
                if (snapshot.exists()) {
                    val data = snapshot.data
                    if (data != null) {
                        val record = DigitalSignatureRecord.fromMap(snapshot.id, data)
                        saveToLocalCache(record)
                        if (record.isValidStatus) {
                            SignatureVerificationResult.Valid(
                                record = record,
                                verifiedByFirebaseServer = true,
                                verifiedAtWib = verifiedNowWib,
                                firestoreProjectId = projectId
                            )
                        } else {
                            SignatureVerificationResult.Revoked(
                                record = record,
                                verifiedByFirebaseServer = true,
                                verifiedAtWib = verifiedNowWib,
                                firestoreProjectId = projectId
                            )
                        }
                    } else {
                        SignatureVerificationResult.NotFound(docId)
                    }
                } else {
                    SignatureVerificationResult.NotFound(docId)
                }
            } else {
                // 2. Fallback hanya jika perangkat sedang offline / jaringan terputus
                val cacheSnapshot = runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
                val cachedRecord = if (cacheSnapshot != null && cacheSnapshot.exists() && cacheSnapshot.data != null) {
                    DigitalSignatureRecord.fromMap(cacheSnapshot.id, cacheSnapshot.data!!)
                } else {
                    loadFromLocalCache(docId)
                }
                if (cachedRecord != null) {
                    if (cachedRecord.isValidStatus) {
                        SignatureVerificationResult.Valid(
                            record = cachedRecord,
                            verifiedByFirebaseServer = false,
                            verifiedAtWib = verifiedNowWib,
                            firestoreProjectId = projectId
                        )
                    } else {
                        SignatureVerificationResult.Revoked(
                            record = cachedRecord,
                            verifiedByFirebaseServer = false,
                            verifiedAtWib = verifiedNowWib,
                            firestoreProjectId = projectId
                        )
                    }
                } else {
                    val cause = serverResult.exceptionOrNull()
                    SignatureVerificationResult.Error(
                        "Gagal terhubung ke server Firebase untuk memverifikasi dokumen: ${cause?.localizedMessage ?: "Periksa koneksi internet"}"
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val cached = loadFromLocalCache(docId)
            if (cached != null) {
                if (cached.isValidStatus) {
                    SignatureVerificationResult.Valid(
                        record = cached,
                        verifiedByFirebaseServer = false,
                        verifiedAtWib = verifiedNowWib
                    )
                } else {
                    SignatureVerificationResult.Revoked(
                        record = cached,
                        verifiedByFirebaseServer = false,
                        verifiedAtWib = verifiedNowWib
                    )
                }
            } else {
                SignatureVerificationResult.Error(
                    "Gagal memverifikasi dokumen dari Firestore: ${t.localizedMessage ?: "Periksa koneksi internet"}"
                )
            }
        }
    }

    private fun saveToLocalCache(record: DigitalSignatureRecord) {
        try {
            val json = JSONObject(record.toLocalCacheMap()).toString()
            prefs.edit().putString("sig_${record.docId}", json).apply()
        } catch (_: Exception) {
        }
    }

    private fun loadFromLocalCache(docId: String): DigitalSignatureRecord? {
        return try {
            val raw = prefs.getString("sig_$docId", null) ?: return null
            val obj = JSONObject(raw)
            val map = linkedMapOf<String, Any?>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.opt(k)
            }
            DigitalSignatureRecord.fromMap(docId, map)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val TAG = "DigitalSignatureRepo"
        private const val PREFS_NAME = "bpbd_digital_signatures_cache"

        @Volatile
        private var INSTANCE: DigitalSignatureRepository? = null

        fun getInstance(context: Context): DigitalSignatureRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: DigitalSignatureRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
