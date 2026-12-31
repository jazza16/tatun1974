package com.example.data.sop

import android.content.Context
import com.example.util.setMergeWithVersion
import android.os.Build
import com.example.data.local.AppDatabase
import com.example.data.local.OfficerAuthManager
import com.example.data.local.PersonnelAuditLogEntity
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Audit logger & penyimpanan flag ACK terpusat untuk modul SOP In-App SIPAGAR KITA.
 *
 * - Flag ACK disimpan offline di SharedPreferences `"sipagar_sop_prefs"` dengan format
 *   kunci `"sop_ack_{nip}_{sopId}_{versi}"`.
 * - Setiap event ditulis ke Immutable Audit Trail lokal yang sudah ada di proyek
 *   ([AppDatabase.auditLogDao] / tabel `audit_logs` Room) dan diteruskan ke koleksi
 *   Firestore `"audit_logs"` (`SetOptions.merge()`).
 * - Jika pengiriman cloud gagal/offline, event disimpan pada antrean JSON lokal dan
 *   dapat dikirim ulang melalui [flushPending].
 * - Seluruh operasi dibungkus try-catch agar kegagalan logging tidak pernah crash aplikasi.
 * - Tidak melakukan pemeriksaan RBAC; validasi kewenangan dilakukan oleh pemanggil.
 */
object SopAuditLogger {

    private const val PREFS_NAME = "sipagar_sop_prefs"
    private const val KEY_PENDING_QUEUE = "sop_audit_pending_queue"
    private const val FIRESTORE_COLLECTION = "audit_logs"
    private const val SOURCE_SOP_IN_APP = "SOP_IN_APP"
    private const val MAX_PENDING_QUEUE = 200
    private const val FIRESTORE_TIMEOUT_SECONDS = 5L

    const val ACTION_SOP_OPEN = "SOP_OPEN"
    const val ACTION_SOP_ACK = "SOP_ACK"
    const val ACTION_SOP_ACK_DELEGATED = "SOP_ACK_DELEGATED"

    private val defaultScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queueLock = Any()

    // =========================================================================
    // 1. HELPER SHAREDPREFERENCES UNTUK FLAG ACK (VERSIONED)
    // =========================================================================

    private fun sanitize(raw: String, fallback: String): String =
        raw.trim().ifBlank { fallback }.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")

    private fun ackKeyPrefix(nip: String, sopId: String): String =
        "sop_ack_${sanitize(nip, "PETUGAS")}_${sanitize(sopId, "SOP")}_"

    private fun ackFlagKey(nip: String, sopId: String, versi: String): String =
        "${ackKeyPrefix(nip, sopId)}${sanitize(versi, "v1")}"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Mengecek apakah petugas dengan [nip] sudah menyetujui [sopId] pada [versi] terbaru.
     * Sekaligus mereset kunci ACK lama apabila versi SOP berubah.
     */
    fun isAcked(
        context: Context,
        nip: String,
        sopId: String,
        versi: String
    ): Boolean {
        return try {
            val appCtx = context.applicationContext
            resetAckOnVersionChange(appCtx, nip, sopId, versi)
            prefs(appCtx).getBoolean(ackFlagKey(nip, sopId, versi), false)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Menyimpan flag bahwa petugas dengan [nip] telah membaca & menyetujui [sopId] versi [versi].
     */
    fun markAcked(
        context: Context,
        nip: String,
        sopId: String,
        versi: String
    ) {
        try {
            val appCtx = context.applicationContext
            resetAckOnVersionChange(appCtx, nip, sopId, versi)
            prefs(appCtx).edit()
                .putBoolean(ackFlagKey(nip, sopId, versi), true)
                .apply()
        } catch (_: Exception) {
            // Aman: kegagalan tulis preferences tidak boleh membuat aplikasi crash.
        }
    }

    /**
     * Menghapus seluruh kunci ACK lama untuk kombinasi [nip] dan [sopId] jika versinya
     * berbeda dengan [currentVersi], agar petugas diminta ACK ulang pada versi terbaru.
     */
    fun resetAckOnVersionChange(
        context: Context,
        nip: String,
        sopId: String,
        currentVersi: String
    ) {
        try {
            val sp = prefs(context)
            val prefix = ackKeyPrefix(nip, sopId)
            val currentKey = ackFlagKey(nip, sopId, currentVersi)
            val staleKeys = sp.all.keys.filter { it.startsWith(prefix) && it != currentKey }
            if (staleKeys.isNotEmpty()) {
                val editor = sp.edit()
                staleKeys.forEach { editor.remove(it) }
                editor.apply()
            }
        } catch (_: Exception) {
            // Aman: tidak crash bila preferences gagal dibaca.
        }
    }

    // =========================================================================
    // 2. FUNGSI LOGGING UTAMA (SUSPEND)
    // =========================================================================

    /**
     * Mencatat event pembukaan SOP (`action = "SOP_OPEN"`).
     * Field yang disimpan: `nip`, `action`, `sopId`, `versi`, `konteks`, `timestamp`, `source`.
     */
    suspend fun logOpen(
        context: Context,
        nip: String,
        sopId: String,
        versi: String,
        konteks: String = "PANEL"
    ) {
        val appCtx = context.applicationContext
        val auth = runCatching { OfficerAuthManager(appCtx) }.getOrNull()
        val resolvedNip = nip.trim().ifBlank { auth?.getOfficerBadgeId().orEmpty().ifBlank { "PETUGAS" } }
        val resolvedName = auth?.getOfficerName().orEmpty().ifBlank { "Petugas BPBD" }
        val resolvedRole = auth?.getOfficerRole().orEmpty().ifBlank { "Petugas" }

        persistAndRelay(
            context = appCtx,
            action = ACTION_SOP_OPEN,
            nip = resolvedNip,
            officerName = resolvedName,
            officerRole = resolvedRole,
            sopId = sopId,
            versi = versi,
            konteks = konteks.trim().ifBlank { "PANEL" }
        )
    }

    /**
     * Mencatat persetujuan SOP (`action = "SOP_ACK"`) sekaligus menandai flag lokal via [markAcked].
     */
    suspend fun logAck(
        context: Context,
        nip: String,
        sopId: String,
        versi: String
    ) {
        val appCtx = context.applicationContext
        val auth = runCatching { OfficerAuthManager(appCtx) }.getOrNull()
        val resolvedNip = nip.trim().ifBlank { auth?.getOfficerBadgeId().orEmpty().ifBlank { "PETUGAS" } }
        val resolvedName = auth?.getOfficerName().orEmpty().ifBlank { "Petugas BPBD" }
        val resolvedRole = auth?.getOfficerRole().orEmpty().ifBlank { "Petugas" }

        markAcked(appCtx, resolvedNip, sopId, versi)

        persistAndRelay(
            context = appCtx,
            action = ACTION_SOP_ACK,
            nip = resolvedNip,
            officerName = resolvedName,
            officerRole = resolvedRole,
            sopId = sopId,
            versi = versi,
            konteks = "ACK"
        )
    }

    /**
     * Mencatat persetujuan SOP melalui delegasi otoritas Kalaksa (`action = "SOP_ACK_DELEGATED"`).
     * Selaras dengan skema mandat delegasi (`SlaDelegationManager`). Tidak pernah crash bila delegasi kosong.
     */
    suspend fun logAckFromDelegate(
        context: Context,
        nipDelegate: String,
        nipKalaksa: String,
        mandatId: String,
        sopId: String,
        versi: String
    ) {
        val appCtx = context.applicationContext
        val auth = runCatching { OfficerAuthManager(appCtx) }.getOrNull()
        val safeDelegate = nipDelegate.trim().ifBlank { auth?.getOfficerBadgeId().orEmpty().ifBlank { "DELEGATE" } }
        val safeKalaksa = nipKalaksa.trim().ifBlank { "-" }
        val safeMandat = mandatId.trim().ifBlank { "-" }
        val resolvedName = auth?.getOfficerName().orEmpty().ifBlank { "Pejabat Delegasi" }
        val resolvedRole = auth?.getOfficerRole().orEmpty().ifBlank { "Delegate" }

        markAcked(appCtx, safeDelegate, sopId, versi)

        persistAndRelay(
            context = appCtx,
            action = ACTION_SOP_ACK_DELEGATED,
            nip = safeDelegate,
            officerName = resolvedName,
            officerRole = resolvedRole,
            sopId = sopId,
            versi = versi,
            konteks = "DELEGATED",
            extraFields = mapOf(
                "nipKalaksa" to safeKalaksa.take(64),
                "mandatId" to safeMandat.take(128)
            )
        )
    }

    // =========================================================================
    // 3. OVERLOAD KOMPATIBILITAS NON-SUSPEND (UNTUK SopBottomSheet.kt YANG ADA)
    // =========================================================================

    /**
     * Overload non-suspend agar pemanggil UI yang sudah ada (`SopBottomSheet.kt`) tetap kompatibel
     * tanpa perlu diubah. Menjalankan pencatatan pada coroutine IO secara aman.
     */
    fun logOpen(
        context: Context,
        sopId: String,
        versi: String,
        nip: String? = null,
        officerName: String? = null,
        officerRole: String? = null,
        konteks: String = "PANEL",
        scope: CoroutineScope? = null
    ) {
        val appCtx = context.applicationContext
        val auth = runCatching { OfficerAuthManager(appCtx) }.getOrNull()
        val resolvedNip = nip?.trim()?.ifBlank { null } ?: auth?.getOfficerBadgeId().orEmpty().ifBlank { "PETUGAS" }
        val resolvedName = officerName?.trim()?.ifBlank { null } ?: auth?.getOfficerName().orEmpty().ifBlank { "Petugas BPBD" }
        val resolvedRole = officerRole?.trim()?.ifBlank { null } ?: auth?.getOfficerRole().orEmpty().ifBlank { "Petugas" }

        (scope ?: defaultScope).launch(Dispatchers.IO) {
            persistAndRelay(
                context = appCtx,
                action = ACTION_SOP_OPEN,
                nip = resolvedNip,
                officerName = resolvedName,
                officerRole = resolvedRole,
                sopId = sopId,
                versi = versi,
                konteks = konteks.trim().ifBlank { "PANEL" }
            )
        }
    }

    /**
     * Overload non-suspend untuk persetujuan SOP dari `SopBottomSheet.kt`.
     */
    fun logAck(
        context: Context,
        sopId: String,
        versi: String,
        nip: String? = null,
        officerName: String? = null,
        officerRole: String? = null,
        scope: CoroutineScope? = null
    ) {
        val appCtx = context.applicationContext
        val auth = runCatching { OfficerAuthManager(appCtx) }.getOrNull()
        val resolvedNip = nip?.trim()?.ifBlank { null } ?: auth?.getOfficerBadgeId().orEmpty().ifBlank { "PETUGAS" }
        val resolvedName = officerName?.trim()?.ifBlank { null } ?: auth?.getOfficerName().orEmpty().ifBlank { "Petugas BPBD" }
        val resolvedRole = officerRole?.trim()?.ifBlank { null } ?: auth?.getOfficerRole().orEmpty().ifBlank { "Petugas" }

        markAcked(appCtx, resolvedNip, sopId, versi)

        (scope ?: defaultScope).launch(Dispatchers.IO) {
            persistAndRelay(
                context = appCtx,
                action = ACTION_SOP_ACK,
                nip = resolvedNip,
                officerName = resolvedName,
                officerRole = resolvedRole,
                sopId = sopId,
                versi = versi,
                konteks = "ACK"
            )
        }
    }

    // =========================================================================
    // 4. ANTREAN OFFLINE & FUNGSI BANTU
    // =========================================================================

    /**
     * Mengembalikan jumlah log SOP yang masih tertunda di antrean lokal (belum terkirim ke Firestore).
     */
    fun getPendingCount(context: Context): Int {
        return try {
            synchronized(queueLock) {
                readPendingArray(context).length()
            }
        } catch (_: Exception) {
            0
        }
    }

    /**
     * Mengirim ulang seluruh log pending lokal ke Firestore koleksi `"audit_logs"`.
     * Mengembalikan jumlah log yang berhasil dikirim.
     */
    suspend fun flushPending(context: Context): Int = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val snapshot = synchronized(queueLock) {
            val arr = readPendingArray(appCtx)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(it) }
                }
            }
        }
        if (snapshot.isEmpty()) return@withContext 0

        var sentCount = 0
        val remaining = JSONArray()
        for (item in snapshot) {
            val docId = item.optString("id").ifBlank {
                "${item.optString("action", ACTION_SOP_OPEN)}_${item.optLong("timestamp", System.currentTimeMillis())}_${(100..999).random()}"
            }
            val payload = jsonToPayloadMap(item)
            if (sendToFirestore(docId, payload)) {
                sentCount++
            } else {
                remaining.put(item)
            }
        }

        synchronized(queueLock) {
            prefs(appCtx).edit()
                .putString(KEY_PENDING_QUEUE, remaining.toString())
                .apply()
        }
        sentCount
    }

    /**
     * Menghapus seluruh flag ACK dan antrean log SOP lokal.
     * Hanya untuk keperluan reset/pengembangan (jangan dipasang di UI produksi).
     */
    fun clearAll(context: Context) {
        try {
            synchronized(queueLock) {
                prefs(context).edit().clear().apply()
            }
        } catch (_: Exception) {
            // Aman: no-op bila gagal.
        }
    }

    // =========================================================================
    // 5. INTERNAL: ROOM AUDIT TRAIL + FIRESTORE + PENDING QUEUE JSON
    // =========================================================================

    private suspend fun persistAndRelay(
        context: Context,
        action: String,
        nip: String,
        officerName: String,
        officerRole: String,
        sopId: String,
        versi: String,
        konteks: String,
        extraFields: Map<String, String> = emptyMap()
    ) = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val now = System.currentTimeMillis()
        val safeNip = nip.trim().ifBlank { "PETUGAS" }.take(64)
        val safeSopId = sopId.trim().ifBlank { "SOP" }.take(64)
        val safeVersi = versi.trim().ifBlank { "v1" }.take(32)
        val safeKonteks = konteks.trim().ifBlank { "PANEL" }.take(64)
        val docId = "${action}_${sanitize(safeSopId, "SOP")}_${now}_${(100..999).random()}"
        val extraSummary = if (extraFields.isNotEmpty()) {
            extraFields.entries.joinToString(", ") { "${it.key}=${it.value}" }
        } else {
            ""
        }

        // 1. Tulis ke Immutable Audit Trail lokal (Room `audit_logs` via PersonnelAuditLogDao)
        try {
            val detailAction = buildString {
                append("$action | sopId=$safeSopId | versi=$safeVersi | konteks=$safeKonteks | source=$SOURCE_SOP_IN_APP")
                if (extraSummary.isNotBlank()) append(" | $extraSummary")
            }
            AppDatabase.getDatabase(appCtx).auditLogDao().insertAuditLog(
                PersonnelAuditLogEntity(
                    nip = safeNip,
                    name = officerName.trim().ifBlank { "Petugas BPBD" }.take(150),
                    role = officerRole.trim().ifBlank { "Petugas" }.take(80),
                    shift = "-",
                    action = detailAction,
                    timestamp = now,
                    deviceInfo = Build.MODEL ?: "Android"
                )
            )
        } catch (_: Exception) {
            // Aman: kegagalan tulis Room tidak membatalkan antrean Firestore.
        }

        // 2. Payload terstruktur untuk koleksi Firestore "audit_logs" (bebas PII korban)
        val payload = linkedMapOf<String, Any>(
            "id" to docId,
            "nip" to safeNip,
            "action" to action,
            "sopId" to safeSopId,
            "versi" to safeVersi,
            "konteks" to safeKonteks,
            "timestamp" to now,
            "source" to SOURCE_SOP_IN_APP,
            "deviceModel" to (Build.MODEL ?: "Android").take(120)
        )
        extraFields.forEach { (k, v) -> payload[k] = v }

        // 3. Kirim ke Firestore; jika offline/gagal, simpan ke antrean JSON SharedPreferences
        val sent = sendToFirestore(docId, payload)
        if (!sent) {
            enqueuePending(appCtx, payload)
        }
    }

    private fun sendToFirestore(docId: String, payload: Map<String, Any>): Boolean {
        return try {
            val task = com.example.data.local.SipagarFirestore.get()
                .collection(FIRESTORE_COLLECTION)
                .document(docId)
                .setMergeWithVersion(payload)
            Tasks.await(task, FIRESTORE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun enqueuePending(context: Context, payload: Map<String, Any>) {
        try {
            synchronized(queueLock) {
                val arr = readPendingArray(context)
                val obj = JSONObject()
                payload.forEach { (k, v) -> obj.put(k, v) }
                arr.put(obj)
                // Jaga ukuran antrean agar tidak membebani SharedPreferences
                val trimmed = if (arr.length() > MAX_PENDING_QUEUE) {
                    JSONArray().also { next ->
                        for (i in (arr.length() - MAX_PENDING_QUEUE) until arr.length()) {
                            next.put(arr.get(i))
                        }
                    }
                } else {
                    arr
                }
                prefs(context).edit()
                    .putString(KEY_PENDING_QUEUE, trimmed.toString())
                    .apply()
            }
        } catch (_: Exception) {
            // Aman: tidak crash.
        }
    }

    private fun readPendingArray(context: Context): JSONArray {
        val raw = prefs(context).getString(KEY_PENDING_QUEUE, null).orEmpty()
        if (raw.isBlank()) return JSONArray()
        return try {
            JSONArray(raw)
        } catch (_: Exception) {
            JSONArray()
        }
    }

    private fun jsonToPayloadMap(obj: JSONObject): Map<String, Any> {
        val map = linkedMapOf<String, Any>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            map[key] = obj.opt(key) ?: continue
        }
        return map
    }
}
