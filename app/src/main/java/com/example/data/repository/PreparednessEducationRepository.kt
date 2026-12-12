package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.local.FirestoreHelper
import com.example.model.PreparednessBuiltInBank
import com.example.model.PreparednessCategory
import com.example.model.PreparednessEducationMessage
import com.example.model.PreparednessNotificationPrefs
import com.example.security.PrdOperationalRole
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Repository offline-first + sinkronisasi Cloud Firestore (`preparedness_education_messages`)
 * untuk fitur Notifikasi Edukasi Kesiapsiagaan Acak BPBD Kabupaten Mukomuko.
 *
 * Fitur utama:
 * - Menggabungkan 36 pesan bawaan offline dengan pesan edukasi tambahan dari Pusdalops via Cloud.
 * - Menggunakan algoritma antrean acak anti-pengulangan (*non-repeating shuffle bag*) sehingga
 *   pesan yang tampil selalu berbeda sampai seluruh bank pesan selesai tayang satu putaran penuh.
 * - Penegakan RBAC ketat: seluruh masyarakat dapat membaca/menerima edukasi tanpa login,
 *   sedangkan tambah/ubah/hapus pesan Cloud hanya diizinkan bagi petugas resmi BPBD/Pusdalops.
 */
class PreparednessEducationRepository private constructor(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _cloudMessages = MutableStateFlow<List<PreparednessEducationMessage>>(loadCachedCloudMessages())
    val cloudMessages: StateFlow<List<PreparednessEducationMessage>> = _cloudMessages.asStateFlow()

    private val _notificationPrefs = MutableStateFlow(loadNotificationPrefs())
    val notificationPrefs: StateFlow<PreparednessNotificationPrefs> = _notificationPrefs.asStateFlow()

    private val _currentFeaturedMessage = MutableStateFlow(loadOrSelectInitialFeaturedMessage())
    val currentFeaturedMessage: StateFlow<PreparednessEducationMessage> = _currentFeaturedMessage.asStateFlow()

    private var cloudListener: ListenerRegistration? = null

    init {
        startRealtimeListener()
    }

    /**
     * Mengembalikan gabungan seluruh pesan aktif (Cloud Pusdalops aktif + bank bawaan offline).
     */
    fun getAllActiveMessages(): List<PreparednessEducationMessage> {
        val activeCloud = _cloudMessages.value.filter { it.isActive && it.title.isNotBlank() && it.body.isNotBlank() }
        val byId = LinkedHashMap<String, PreparednessEducationMessage>()
        // Pesan Cloud Pusdalops diprioritaskan jika ada ID yang sama
        activeCloud.forEach { byId[it.id] = it }
        PreparednessBuiltInBank.MESSAGES.forEach { builtIn ->
            if (!byId.containsKey(builtIn.id)) {
                byId[builtIn.id] = builtIn
            }
        }
        return byId.values.toList()
    }

    fun findMessageById(messageId: String?): PreparednessEducationMessage? {
        if (messageId.isNullOrBlank()) return null
        return _cloudMessages.value.firstOrNull { it.id == messageId }
            ?: PreparednessBuiltInBank.MESSAGES.firstOrNull { it.id == messageId }
    }

    /**
     * Memulai listener real-time Firestore ke koleksi `preparedness_education_messages`.
     * Aman berjalan untuk masyarakat tanpa login (public read).
     */
    fun startRealtimeListener() {
        if (cloudListener != null) return
        try {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrNull() ?: return
            cloudListener = db.collection(PreparednessEducationMessage.COLLECTION_PREPAREDNESS_EDUCATION)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(TAG, "Listener edukasi kesiapsiagaan warning: ${error.message}")
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val parsed = snapshot.documents.mapNotNull { doc ->
                            val data = doc.data ?: return@mapNotNull null
                            parseFromFirestoreMap(doc.id, data)
                        }.sortedByDescending { it.createdAt }
                        _cloudMessages.value = parsed
                        persistCachedCloudMessages(parsed)
                    }
                }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal memasang listener cloud edukasi kesiapsiagaan (mode offline tetap aktif): ${e.message}")
        }
    }

    /**
     * Sinkronisasi satu kali dari Cloud Firestore (digunakan oleh WorkManager di latar belakang).
     */
    suspend fun syncCloudMessagesOnce(): List<PreparednessEducationMessage> = withContext(Dispatchers.IO) {
        try {
            val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrNull() ?: return@withContext _cloudMessages.value
            val snapshot = db.collection(PreparednessEducationMessage.COLLECTION_PREPAREDNESS_EDUCATION)
                .get()
                .await()
            val parsed = snapshot.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                parseFromFirestoreMap(doc.id, data)
            }.sortedByDescending { it.createdAt }
            _cloudMessages.value = parsed
            persistCachedCloudMessages(parsed)
            parsed
        } catch (e: Exception) {
            Log.w(TAG, "Sinkronisasi satu kali pesan edukasi cloud dilewati (pakai cache/offline): ${e.message}")
            _cloudMessages.value
        }
    }

    /**
     * Mengambil pesan kesiapsiagaan berikutnya secara acak TANPA pengulangan (*shuffle bag*).
     * Pesan tidak akan muncul kembali sebelum seluruh bank pesan aktif habis satu putaran.
     */
    @Synchronized
    fun pickNextNonRepeatingMessage(
        recordAsDelivered: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): PreparednessEducationMessage {
        val pool = getAllActiveMessages()
        if (pool.isEmpty()) {
            return PreparednessBuiltInBank.MESSAGES.first()
        }
        val poolById = pool.associateBy { it.id }
        val lastId = prefs.getString(KEY_LAST_DELIVERED_ID, "").orEmpty()

        // Muat antrean acak tersimpan & buang ID yang sudah nonaktif/dihapus
        val queue = loadShuffleQueue().filter { poolById.containsKey(it) }.toMutableList()

        // Masukkan pesan Cloud baru yang belum pernah masuk ke antrean aktif agar cepat tampil
        val knownDeliveredIds = loadSeenInCycleIds()
        val unseenIds = pool.map { it.id }.filter { id ->
            id !in queue && id !in knownDeliveredIds && id != lastId
        }
        if (unseenIds.isNotEmpty()) {
            queue.addAll(0, unseenIds.shuffled())
        }

        // Jika antrean habis, buat putaran acak baru untuk seluruh pesan aktif
        if (queue.isEmpty()) {
            val freshOrder = pool.map { it.id }.shuffled().toMutableList()
            // Pastikan item pertama putaran baru tidak sama dengan pesan terakhir yang baru saja tampil
            if (freshOrder.size > 1 && freshOrder.first() == lastId) {
                val swapIdx = (1 until freshOrder.size).random()
                val tmp = freshOrder[0]
                freshOrder[0] = freshOrder[swapIdx]
                freshOrder[swapIdx] = tmp
            }
            queue.addAll(freshOrder)
            saveSeenInCycleIds(emptySet())
        }

        val nextId = queue.removeAt(0)
        val picked = poolById[nextId] ?: pool.first()

        saveShuffleQueue(queue)
        val updatedSeen = loadSeenInCycleIds().toMutableSet().apply { add(picked.id) }
        saveSeenInCycleIds(updatedSeen)

        prefs.edit()
            .putString(KEY_LAST_DELIVERED_ID, picked.id)
            .apply {
                if (recordAsDelivered) {
                    putLong(KEY_LAST_DELIVERED_AT_MS, nowMs)
                }
            }
            .apply()

        _currentFeaturedMessage.value = picked
        return picked
    }

    fun getLastDeliveredAtMs(): Long = prefs.getLong(KEY_LAST_DELIVERED_AT_MS, 0L)

    fun saveNotificationPrefs(newPrefs: PreparednessNotificationPrefs) {
        val sanitized = newPrefs.copy(
            intervalDays = newPrefs.intervalDays.coerceIn(1, 7),
            quietStartHourWib = newPrefs.quietStartHourWib.coerceIn(18, 23),
            quietEndHourWib = newPrefs.quietEndHourWib.coerceIn(5, 10)
        )
        prefs.edit()
            .putBoolean(KEY_PREF_ENABLED, sanitized.enabled)
            .putInt(KEY_PREF_INTERVAL_DAYS, sanitized.intervalDays)
            .putInt(KEY_PREF_QUIET_START_HOUR, sanitized.quietStartHourWib)
            .putInt(KEY_PREF_QUIET_END_HOUR, sanitized.quietEndHourWib)
            .apply()
        _notificationPrefs.value = sanitized
    }

    /**
     * Menambahkan pesan edukasi kesiapsiagaan baru dari Pusdalops BPBD ke Cloud Firestore
     * agar otomatis tersinkron ke perangkat seluruh masyarakat.
     */
    fun addCloudMessage(
        title: String,
        body: String,
        category: PreparednessCategory,
        actionTip: String,
        officerName: String,
        officerNip: String,
        officerRole: String
    ): Result<PreparednessEducationMessage> {
        if (!isValidOfficerRole(officerRole)) {
            return Result.failure(
                SecurityException("Akses Ditolak: Hanya petugas resmi Pusdalops/BPBD yang dapat menambahkan pesan edukasi Cloud.")
            )
        }
        val cleanTitle = sanitizeSingleLine(title, 120)
        val cleanBody = sanitizeMultiline(body, 600)
        val cleanTip = sanitizeSingleLine(actionTip, 220)

        if (cleanTitle.length < 5) {
            return Result.failure(IllegalArgumentException("Judul pesan edukasi wajib minimal 5 karakter."))
        }
        if (cleanBody.length < 15) {
            return Result.failure(IllegalArgumentException("Isi pesan kesiapsiagaan wajib minimal 15 karakter agar informatif."))
        }

        val now = System.currentTimeMillis()
        val docId = "edu_cloud_${now}_${UUID.randomUUID().toString().take(6)}"
        val msg = PreparednessEducationMessage(
            id = docId,
            title = cleanTitle,
            body = cleanBody,
            category = category.name,
            actionTip = cleanTip,
            isCloudCurated = true,
            isActive = true,
            createdByName = officerName.trim().ifBlank { "Petugas Pusdalops-PB" }.take(150),
            createdByNip = officerNip.trim().take(64),
            createdByRole = officerRole.trim().ifBlank { "Pusdalops-PB" }.take(80),
            createdAt = now,
            updatedAt = now
        )

        val updatedList = listOf(msg) + _cloudMessages.value.filterNot { it.id == msg.id }
        _cloudMessages.value = updatedList
        persistCachedCloudMessages(updatedList)
        _currentFeaturedMessage.value = msg

        ioScope.launch {
            try {
                val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrNull() ?: return@launch
                db.collection(PreparednessEducationMessage.COLLECTION_PREPAREDNESS_EDUCATION)
                    .document(msg.id)
                    .set(msg.toFirestoreMap(), SetOptions.merge())
                    .await()
            } catch (e: Exception) {
                Log.w(TAG, "Sinkronisasi tambah pesan edukasi cloud tertunda: ${e.message}")
            }
        }

        return Result.success(msg)
    }

    /**
     * Mengaktifkan atau menonaktifkan pesan edukasi Cloud tertentu tanpa menghapus arsipnya.
     */
    fun toggleCloudMessageActive(
        messageId: String,
        isActive: Boolean,
        officerName: String,
        officerNip: String,
        officerRole: String
    ): Result<PreparednessEducationMessage> {
        if (!isValidOfficerRole(officerRole)) {
            return Result.failure(
                SecurityException("Akses Ditolak: Hanya petugas resmi Pusdalops/BPBD yang berwenang mengubah status pesan edukasi.")
            )
        }
        val existing = _cloudMessages.value.firstOrNull { it.id == messageId }
            ?: return Result.failure(IllegalArgumentException("Pesan edukasi Cloud tidak ditemukan."))

        val updated = existing.copy(
            isActive = isActive,
            updatedAt = System.currentTimeMillis()
        )
        val newList = _cloudMessages.value.map { if (it.id == messageId) updated else it }
        _cloudMessages.value = newList
        persistCachedCloudMessages(newList)

        ioScope.launch {
            try {
                val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrNull() ?: return@launch
                db.collection(PreparednessEducationMessage.COLLECTION_PREPAREDNESS_EDUCATION)
                    .document(messageId)
                    .set(updated.toFirestoreMap(), SetOptions.merge())
                    .await()
            } catch (e: Exception) {
                Log.w(TAG, "Gagal memperbarui status pesan edukasi cloud: ${e.message}")
            }
        }
        return Result.success(updated)
    }

    /**
     * Menghapus pesan edukasi Cloud tertentu oleh petugas resmi BPBD/Pusdalops.
     */
    fun deleteCloudMessage(
        messageId: String,
        officerRole: String
    ): Result<Unit> {
        if (!isValidOfficerRole(officerRole)) {
            return Result.failure(
                SecurityException("Akses Ditolak: Hanya petugas resmi Pusdalops/BPBD yang berwenang menghapus pesan edukasi.")
            )
        }
        if (messageId.isBlank()) {
            return Result.failure(IllegalArgumentException("ID pesan edukasi tidak valid."))
        }
        val newList = _cloudMessages.value.filterNot { it.id == messageId }
        _cloudMessages.value = newList
        persistCachedCloudMessages(newList)

        ioScope.launch {
            try {
                val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrNull() ?: return@launch
                val docRef = db.collection(PreparednessEducationMessage.COLLECTION_PREPAREDNESS_EDUCATION)
                    .document(messageId)
                try {
                    docRef.delete().await()
                } catch (deleteErr: Exception) {
                    // Fallback aman jika sesi petugas PIN belum terhubung Google Auth: nonaktifkan di Cloud
                    docRef.set(
                        mapOf(
                            "isActive" to false,
                            "updatedAt" to System.currentTimeMillis()
                        ),
                        SetOptions.merge()
                    ).await()
                    Log.i(TAG, "Pesan edukasi [$messageId] dinonaktifkan di Cloud (soft-archive): ${deleteErr.message}")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menghapus pesan edukasi cloud: ${e.message}")
            }
        }
        return Result.success(Unit)
    }

    private fun isValidOfficerRole(role: String): Boolean {
        val clean = role.trim()
        if (clean.isBlank()) return false
        return PrdOperationalRole.fromRoleString(clean).isOfficerTier
    }

    private fun sanitizeSingleLine(raw: String, maxLen: Int): String =
        raw.replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
            .take(maxLen)

    private fun sanitizeMultiline(raw: String, maxLen: Int): String =
        raw.replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), "")
            .trim()
            .take(maxLen)

    private fun loadNotificationPrefs(): PreparednessNotificationPrefs {
        return PreparednessNotificationPrefs(
            enabled = prefs.getBoolean(KEY_PREF_ENABLED, true),
            intervalDays = prefs.getInt(KEY_PREF_INTERVAL_DAYS, 1).coerceIn(1, 7),
            quietStartHourWib = prefs.getInt(KEY_PREF_QUIET_START_HOUR, 20).coerceIn(18, 23),
            quietEndHourWib = prefs.getInt(KEY_PREF_QUIET_END_HOUR, 8).coerceIn(5, 10)
        )
    }

    private fun loadOrSelectInitialFeaturedMessage(): PreparednessEducationMessage {
        val lastId = prefs.getString(KEY_LAST_DELIVERED_ID, null)
        return findMessageById(lastId) ?: PreparednessBuiltInBank.MESSAGES.first()
    }

    private fun loadShuffleQueue(): List<String> {
        val raw = prefs.getString(KEY_SHUFFLE_QUEUE, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i).trim()
                    if (id.isNotBlank()) add(id)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveShuffleQueue(ids: List<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        prefs.edit().putString(KEY_SHUFFLE_QUEUE, arr.toString()).apply()
    }

    private fun loadSeenInCycleIds(): Set<String> {
        val raw = prefs.getString(KEY_SEEN_CYCLE_IDS, null) ?: return emptySet()
        return try {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i).trim()
                    if (id.isNotBlank()) add(id)
                }
            }
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun saveSeenInCycleIds(ids: Set<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        prefs.edit().putString(KEY_SEEN_CYCLE_IDS, arr.toString()).apply()
    }

    private fun persistCachedCloudMessages(items: List<PreparednessEducationMessage>) {
        try {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject()
                        .put("id", item.id)
                        .put("title", item.title)
                        .put("body", item.body)
                        .put("category", item.categoryEnum.name)
                        .put("actionTip", item.actionTip)
                        .put("isActive", item.isActive)
                        .put("createdByName", item.createdByName)
                        .put("createdByNip", item.createdByNip)
                        .put("createdByRole", item.createdByRole)
                        .put("createdAt", item.createdAt)
                        .put("updatedAt", item.updatedAt)
                )
            }
            prefs.edit().putString(KEY_CLOUD_CACHE_JSON, arr.toString()).apply()
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menyimpan cache lokal pesan edukasi cloud: ${e.message}")
        }
    }

    private fun loadCachedCloudMessages(): List<PreparednessEducationMessage> {
        val raw = prefs.getString(KEY_CLOUD_CACHE_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val title = obj.optString("title").trim()
                    val body = obj.optString("body").trim()
                    if (id.isNotBlank() && title.isNotBlank() && body.isNotBlank()) {
                        add(
                            PreparednessEducationMessage(
                                id = id,
                                title = title,
                                body = body,
                                category = PreparednessCategory.fromCode(obj.optString("category")).name,
                                actionTip = obj.optString("actionTip").trim(),
                                isCloudCurated = true,
                                isActive = obj.optBoolean("isActive", true),
                                createdByName = obj.optString("createdByName", "Pusdalops-PB BPBD Mukomuko"),
                                createdByNip = obj.optString("createdByNip", ""),
                                createdByRole = obj.optString("createdByRole", "Pusdalops-PB"),
                                createdAt = obj.optLong("createdAt", 0L),
                                updatedAt = obj.optLong("updatedAt", 0L)
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseFromFirestoreMap(docId: String, data: Map<String, Any>): PreparednessEducationMessage? {
        val title = (data["title"] as? String)?.trim().orEmpty()
        val body = (data["body"] as? String)?.trim().orEmpty()
        if (title.isBlank() || body.isBlank()) return null
        return PreparednessEducationMessage(
            id = (data["id"] as? String)?.trim()?.ifBlank { docId } ?: docId,
            title = title.take(120),
            body = body.take(600),
            category = PreparednessCategory.fromCode(data["category"] as? String).name,
            actionTip = (data["actionTip"] as? String)?.trim().orEmpty().take(220),
            isCloudCurated = true,
            isActive = (data["isActive"] as? Boolean) ?: true,
            createdByName = (data["createdByName"] as? String)?.trim().orEmpty()
                .ifBlank { "Pusdalops-PB BPBD Mukomuko" }.take(150),
            createdByNip = (data["createdByNip"] as? String)?.trim().orEmpty().take(64),
            createdByRole = (data["createdByRole"] as? String)?.trim().orEmpty()
                .ifBlank { "Pusdalops-PB" }.take(80),
            createdAt = (data["createdAt"] as? Number)?.toLong() ?: 0L,
            updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0L
        )
    }

    companion object {
        private const val TAG = "PreparednessEduRepo"
        private const val PREFS_NAME = "bpbd_preparedness_edu_v1"
        private const val KEY_CLOUD_CACHE_JSON = "cloud_messages_cache_json"
        private const val KEY_SHUFFLE_QUEUE = "shuffle_queue_ids_json"
        private const val KEY_SEEN_CYCLE_IDS = "seen_cycle_ids_json"
        private const val KEY_LAST_DELIVERED_ID = "last_delivered_message_id"
        private const val KEY_LAST_DELIVERED_AT_MS = "last_delivered_at_ms"
        private const val KEY_PREF_ENABLED = "pref_edu_notif_enabled"
        private const val KEY_PREF_INTERVAL_DAYS = "pref_edu_notif_interval_days"
        private const val KEY_PREF_QUIET_START_HOUR = "pref_edu_quiet_start_hour"
        private const val KEY_PREF_QUIET_END_HOUR = "pref_edu_quiet_end_hour"

        @Volatile
        private var INSTANCE: PreparednessEducationRepository? = null

        fun getInstance(context: Context): PreparednessEducationRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PreparednessEducationRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
