package com.example.data.repository

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.local.PersonnelAuditLogEntity
import com.example.data.local.SlaDelegationMandateEntity
import com.example.data.local.SlaDelegationStandbyEntity
import com.example.data.local.SlaDelegationStatus
import com.example.data.local.SlaDelegationSyncStatus
import com.example.util.NotificationFactory
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class SlaDelegationResult<out T> {
    data class Success<T>(val data: T, val relayedToCloud: Boolean) : SlaDelegationResult<T>()
    data class Error(val message: String) : SlaDelegationResult<Nothing>()
}

/**
 * Manager for SLA Delegation Mandate ("Ban Sarep").
 * Enforces strict Kalaksa RBAC, offline-first Room persistence (PENDING_RELAY),
 * Firestore SetOptions.merge() relay, audit trail logging, and local mandate notifications.
 */
class SlaDelegationManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val database = AppDatabase.getInstance(appContext)
    private val dao = database.slaDelegationDao()
    private val auditDao = database.auditLogDao()

    fun observeStandby(): Flow<SlaDelegationStandbyEntity?> = dao.observeStandby()

    fun observeActiveMandate(now: Long): Flow<SlaDelegationMandateEntity?> =
        dao.observeActiveMandate(now)

    fun observeMandateHistory(limit: Int = 20): Flow<List<SlaDelegationMandateEntity>> =
        dao.observeMandateHistory(limit)

    suspend fun getActiveMandateSync(now: Long = System.currentTimeMillis()): SlaDelegationMandateEntity? =
        withContext(Dispatchers.IO) {
            dao.expireOldMandates(now)
            dao.getActiveMandateSync(now)
        }

    suspend fun expireOldMandates(now: Long = System.currentTimeMillis()): Int =
        withContext(Dispatchers.IO) {
            dao.expireOldMandates(now)
        }

    suspend fun setStandby(
        actorNip: String,
        actorName: String,
        actorRole: String,
        delegateNip: String,
        delegateName: String,
        delegateRole: String,
        isDemoOrSandbox: Boolean = false
    ): SlaDelegationResult<SlaDelegationStandbyEntity> = withContext(Dispatchers.IO) {
        if (!isKalaksaRole(actorRole)) {
            return@withContext SlaDelegationResult.Error(
                "Akses ditolak: Hanya Kalaksa BPBD yang berwenang menetapkan Pejabat Standby (Ban Sarep)."
            )
        }
        val cleanDelegateNip = delegateNip.trim()
        val cleanDelegateName = delegateName.trim()
        val cleanDelegateRole = delegateRole.trim().ifBlank { "Pejabat Pengganti SLA" }
        if (cleanDelegateNip.isBlank() || cleanDelegateName.isBlank()) {
            return@withContext SlaDelegationResult.Error(
                "Nama dan NIP pejabat standby wajib diisi."
            )
        }
        if (cleanDelegateNip.equals(actorNip.trim(), ignoreCase = true)) {
            return@withContext SlaDelegationResult.Error(
                "Pejabat standby tidak boleh sama dengan Kalaksa pemberi mandat."
            )
        }

        val now = System.currentTimeMillis()
        val entity = SlaDelegationStandbyEntity(
            slotId = SlaDelegationStandbyEntity.DEFAULT_SLOT_ID,
            delegateNip = cleanDelegateNip,
            delegateName = cleanDelegateName,
            delegateRole = cleanDelegateRole,
            setByNip = actorNip.trim(),
            setByName = actorName.trim(),
            updatedAt = now,
            syncStatus = SlaDelegationSyncStatus.PENDING_RELAY
        )

        dao.upsertStandby(entity)
        writeAuditLog(
            actorNip = actorNip,
            actorName = actorName,
            actorRole = actorRole,
            action = ACTION_SET_STANDBY_DELEGATE,
            detail = "Standby: $cleanDelegateName ($cleanDelegateNip • $cleanDelegateRole)",
            timestamp = now
        )

        var relayed = false
        if (!isDemoOrSandbox) {
            relayed = relayStandbyToFirestore(entity)
            if (relayed) dao.markStandbySynced(entity.slotId)
        }
        SlaDelegationResult.Success(
            data = if (relayed) entity.copy(syncStatus = SlaDelegationSyncStatus.SYNCED) else entity,
            relayedToCloud = relayed
        )
    }

    suspend fun activateMandate(
        actorNip: String,
        actorName: String,
        actorRole: String,
        durationHours: Int,
        reason: String,
        confirmationText: String,
        scope: String = SCOPE_SLA_REASON,
        isDemoOrSandbox: Boolean = false
    ): SlaDelegationResult<SlaDelegationMandateEntity> = withContext(Dispatchers.IO) {
        if (!isKalaksaRole(actorRole)) {
            return@withContext SlaDelegationResult.Error(
                "Akses ditolak: Hanya Kalaksa BPBD yang berwenang mengaktifkan Mandat Delegasi SLA."
            )
        }
        if (durationHours !in 1..168) {
            return@withContext SlaDelegationResult.Error(
                "Durasi mandat harus antara 1 hingga 168 jam (maks. 7 hari)."
            )
        }
        val cleanReason = reason.trim()
        if (cleanReason.length < 10) {
            return@withContext SlaDelegationResult.Error(
                "Alasan aktivasi mandat wajib minimal 10 karakter."
            )
        }
        if (!confirmationText.trim().equals(CONFIRMATION_PHRASE, ignoreCase = true)) {
            return@withContext SlaDelegationResult.Error(
                "Ketik \"$CONFIRMATION_PHRASE\" secara tepat untuk mengonfirmasi aktivasi mandat."
            )
        }

        val now = System.currentTimeMillis()
        dao.expireOldMandates(now)
        val existingActive = dao.getActiveMandateSync(now)
        if (existingActive != null) {
            return@withContext SlaDelegationResult.Error(
                "Masih ada mandat aktif (${existingActive.mandateId}). Cabut terlebih dahulu sebelum membuat mandat baru."
            )
        }

        val standby = dao.getStandbySync()
            ?: return@withContext SlaDelegationResult.Error(
                "Pejabat Standby (Ban Sarep) belum ditetapkan."
            )

        val datePart = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(now))
        val mandateId = "MND-SLA-$datePart-${(now % 1000).toString().padStart(3, '0')}"
        val expiresAt = now + durationHours.toLong() * 3_600_000L
        val entity = SlaDelegationMandateEntity(
            mandateId = mandateId,
            delegatorNip = actorNip.trim(),
            delegatorName = actorName.trim(),
            delegatorRole = actorRole.trim(),
            delegateNip = standby.delegateNip,
            delegateName = standby.delegateName,
            delegateRole = standby.delegateRole,
            scope = scope,
            reason = cleanReason,
            durationHours = durationHours,
            activatedAt = now,
            expiresAt = expiresAt,
            status = SlaDelegationStatus.ACTIVE,
            updatedAt = now,
            syncStatus = SlaDelegationSyncStatus.PENDING_RELAY
        )

        dao.upsertMandate(entity)
        writeAuditLog(
            actorNip = actorNip,
            actorName = actorName,
            actorRole = actorRole,
            action = ACTION_ACTIVATE_DELEGATION,
            detail = "Mandat $mandateId -> ${standby.delegateName} (${standby.delegateNip}) | ${durationHours}j | $cleanReason",
            timestamp = now
        )
        notifyMandateActivated(entity)

        var relayed = false
        if (!isDemoOrSandbox) {
            relayed = relayMandateToFirestore(entity)
            if (relayed) dao.markMandateSynced(entity.mandateId)
        }
        SlaDelegationResult.Success(
            data = if (relayed) entity.copy(syncStatus = SlaDelegationSyncStatus.SYNCED) else entity,
            relayedToCloud = relayed
        )
    }

    suspend fun revokeMandate(
        actorNip: String,
        actorName: String,
        actorRole: String,
        mandateId: String,
        revokeReason: String = "Dicabut oleh Kalaksa BPBD",
        isDemoOrSandbox: Boolean = false
    ): SlaDelegationResult<Unit> = withContext(Dispatchers.IO) {
        if (!isKalaksaRole(actorRole)) {
            return@withContext SlaDelegationResult.Error(
                "Akses ditolak: Hanya Kalaksa BPBD yang berwenang mencabut Mandat Delegasi SLA."
            )
        }
        val cleanReason = revokeReason.trim().ifBlank { "Dicabut oleh Kalaksa BPBD" }
        val now = System.currentTimeMillis()
        val updated = dao.revokeMandate(mandateId, now, actorNip.trim(), cleanReason)
        if (updated == 0) {
            return@withContext SlaDelegationResult.Error(
                "Mandat tidak ditemukan atau sudah tidak aktif."
            )
        }

        writeAuditLog(
            actorNip = actorNip,
            actorName = actorName,
            actorRole = actorRole,
            action = ACTION_REVOKE_DELEGATION,
            detail = "Cabut mandat $mandateId | $cleanReason",
            timestamp = now
        )

        var relayed = false
        if (!isDemoOrSandbox) {
            relayed = runCatching {
                val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrNull() ?: return@runCatching false
                db.collection(COLLECTION_MANDATES)
                    .document(mandateId)
                    .set(
                        mapOf(
                            "mandateId" to mandateId,
                            "status" to SlaDelegationStatus.REVOKED,
                            "revokedAt" to now,
                            "revokedByNip" to actorNip.trim(),
                            "revokeReason" to cleanReason.take(500),
                            "delegatorRole" to actorRole.trim(),
                            "updatedAt" to now
                        ),
                        SetOptions.merge()
                    )
                    .await()
                true
            }.getOrDefault(false)
            if (relayed) dao.markMandateSynced(mandateId)
        }
        SlaDelegationResult.Success(data = Unit, relayedToCloud = relayed)
    }

    suspend fun syncPendingRelays() = withContext(Dispatchers.IO) {
        val pending = dao.getPendingMandates()
        for (mandate in pending) {
            if (relayMandateToFirestore(mandate)) {
                dao.markMandateSynced(mandate.mandateId)
            }
        }
        val standby = dao.getStandbySync()
        if (standby != null && standby.syncStatus == SlaDelegationSyncStatus.PENDING_RELAY) {
            if (relayStandbyToFirestore(standby)) {
                dao.markStandbySynced(standby.slotId)
            }
        }
    }

    suspend fun notifyDelegateIfActiveOnDevice(currentNip: String) = withContext(Dispatchers.IO) {
        val cleanNip = currentNip.trim()
        if (cleanNip.isBlank()) return@withContext
        val now = System.currentTimeMillis()
        dao.expireOldMandates(now)
        val active = dao.getActiveMandateSync(now) ?: return@withContext
        if (active.delegateNip.equals(cleanNip, ignoreCase = true)) {
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val notifiedKey = "notified_${active.mandateId}_$cleanNip"
            if (!prefs.getBoolean(notifiedKey, false)) {
                notifyMandateActivated(active)
                prefs.edit().putBoolean(notifiedKey, true).apply()
            }
        }
    }

    private suspend fun relayStandbyToFirestore(entity: SlaDelegationStandbyEntity): Boolean =
        runCatching {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrNull() ?: return@runCatching false
            db.collection(COLLECTION_STANDBY)
                .document(entity.slotId)
                .set(
                    mapOf(
                        "slotId" to entity.slotId,
                        "delegateNip" to entity.delegateNip,
                        "delegateName" to entity.delegateName,
                        "delegateRole" to entity.delegateRole,
                        "setByNip" to entity.setByNip,
                        "setByName" to entity.setByName,
                        "delegatorRole" to "Kalaksa",
                        "updatedAt" to entity.updatedAt
                    ),
                    SetOptions.merge()
                )
                .await()
            true
        }.onFailure { e ->
            Log.w(TAG, "Relay standby SLA tertunda (PENDING_RELAY): ${e.message}")
        }.getOrDefault(false)

    private suspend fun relayMandateToFirestore(entity: SlaDelegationMandateEntity): Boolean =
        runCatching {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrNull() ?: return@runCatching false
            val payload = mutableMapOf<String, Any?>(
                "mandateId" to entity.mandateId,
                "delegatorNip" to entity.delegatorNip,
                "delegatorName" to entity.delegatorName,
                "delegatorRole" to entity.delegatorRole,
                "delegateNip" to entity.delegateNip,
                "delegateName" to entity.delegateName,
                "delegateRole" to entity.delegateRole,
                "scope" to entity.scope,
                "reason" to entity.reason.take(500),
                "durationHours" to entity.durationHours,
                "activatedAt" to entity.activatedAt,
                "expiresAt" to entity.expiresAt,
                "status" to entity.status,
                "updatedAt" to entity.updatedAt
            )
            entity.revokedAt?.let { payload["revokedAt"] = it }
            entity.revokedByNip?.let { payload["revokedByNip"] = it }
            entity.revokeReason?.let { payload["revokeReason"] = it.take(500) }
            db.collection(COLLECTION_MANDATES)
                .document(entity.mandateId)
                .set(payload, SetOptions.merge())
                .await()
            true
        }.onFailure { e ->
            Log.w(TAG, "Relay mandat SLA tertunda (PENDING_RELAY): ${e.message}")
        }.getOrDefault(false)

    private suspend fun writeAuditLog(
        actorNip: String,
        actorName: String,
        actorRole: String,
        action: String,
        detail: String,
        timestamp: Long
    ) {
        runCatching {
            auditDao.insertAuditLog(
                PersonnelAuditLogEntity(
                    nip = actorNip.trim(),
                    name = actorName.trim(),
                    role = actorRole.trim(),
                    shift = "MANDAT_SLA",
                    action = action,
                    timestamp = timestamp,
                    deviceInfo = detail.take(240)
                )
            )
        }.onFailure { e ->
            Log.w(TAG, "Gagal mencatat audit log $action: ${e.message}")
        }
    }

    private fun notifyMandateActivated(mandate: SlaDelegationMandateEntity) {
        runCatching {
            val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Mandat Delegasi SLA Kalaksa",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifikasi aktivasi delegasi wewenang tanggapan SLA 25 menit."
                }
                nm.createNotificationChannel(channel)
            }
            val endStr = SimpleDateFormat("dd MMM HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
                .format(Date(mandate.expiresAt))
            val notification = NotificationFactory.buildStandardNotification(
                context = appContext,
                channelId = CHANNEL_ID,
                title = "Mandat Delegasi SLA Aktif (${mandate.mandateId})",
                message = "Kalaksa ${mandate.delegatorName} mendelegasikan wewenang SLA kepada ${mandate.delegateName} (NIP. ${mandate.delegateNip}) s.d. $endStr."
            )
            NotificationManagerCompat.from(appContext)
                .notify(mandate.mandateId.hashCode(), notification)
        }.onFailure { e ->
            Log.w(TAG, "Notifikasi lokal mandat delegasi dilewati: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "SlaDelegationManager"
        private const val PREFS_NAME = "sla_delegation_prefs"
        private const val CHANNEL_ID = "sla_delegation_channel"

        const val COLLECTION_MANDATES = "sla_delegation_mandates"
        const val COLLECTION_STANDBY = "sla_delegation_standby"

        const val SCOPE_SLA_REASON = "SLA_REASON"
        const val ACTION_SET_STANDBY_DELEGATE = "SET_STANDBY_DELEGATE"
        const val ACTION_ACTIVATE_DELEGATION = "ACTIVATE_DELEGATION"
        const val ACTION_REVOKE_DELEGATION = "REVOKE_DELEGATION"
        const val CONFIRMATION_PHRASE = "AKTIFKAN MANDAT"

        private val KALAKSA_ROLES = setOf("kalaksa", "kepala pelaksana", "kalaksa bpbd")
        private val DIRECT_SLA_ROLES = setOf(
            "kalaksa",
            "kepala pelaksana",
            "kalaksa bpbd",
            "manajer",
            "manajer pusdalops",
            "pengawas bpbd"
        )

        fun isKalaksaRole(role: String): Boolean {
            val normalized = role.trim().lowercase(Locale.ROOT)
            return normalized in KALAKSA_ROLES || normalized.contains("kalaksa") || normalized.contains("kepala pelaksana")
        }

        fun isDirectSlaRole(role: String): Boolean =
            role.trim().lowercase(Locale.ROOT) in DIRECT_SLA_ROLES || isKalaksaRole(role)
    }
}
