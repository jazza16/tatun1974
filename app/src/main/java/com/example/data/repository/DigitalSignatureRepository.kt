package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.local.FirestoreHelper
import com.example.model.DigitalSignatureRecord
import com.example.model.DigitalSignatureStatus
import com.example.model.SignatureVerificationResult
import com.example.util.QrCodeGenerator
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

/**
 * Repository terpusat Tanda Tangan Elektronik (TTE) berbasis QR Code
 * pada koleksi Cloud Firestore `digital_signatures`.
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
            createdBy = createdBy.trim().ifBlank { namaPejabat.trim() },
            createdByRole = createdByRole.trim().ifBlank { "Operator Pusdalops-PB" }
        )
        saveToLocalCache(record)

        return@withContext try {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrThrow()
            val docRef = db.collection(DigitalSignatureRecord.COLLECTION_DIGITAL_SIGNATURES)
                .document(cleanDocId)
            docRef.set(record.toCreateFirestoreMap()).await()
            // Konfirmasi langsung ke server Firebase Cloud Firestore agar langsung diakui saat QR dipindai
            runCatching { docRef.get(Source.SERVER).await() }
            Log.i(TAG, "TTE QR tersimpan & diakui Firebase Cloud Firestore di digital_signatures/$cleanDocId (${record.nomorSurat})")
            Result.success(record)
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
        // Immediately persist local cache so offline/same-device verification succeeds instantly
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

            // 1. Verifikasi langsung ke Server Firebase Cloud Firestore (Source.SERVER)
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
                            SignatureVerificationResult.Revoked(record)
                        }
                    } else {
                        SignatureVerificationResult.NotFound(docId)
                    }
                } else {
                    // Server Firebase mengonfirmasi dokumen tidak terdaftar pada digital_signatures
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
                        SignatureVerificationResult.Revoked(cachedRecord)
                    }
                } else {
                    val cause = serverResult.exceptionOrNull()
                    SignatureVerificationResult.Error(
                        "Gagal terhubung ke server Firebase untuk memverifikasi dokumen: ${cause?.localizedMessage ?: "Periksa koneksi internet"}"
                    )
                }
            }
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
                    SignatureVerificationResult.Revoked(cached)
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
