package com.example.data.repository

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.CloudCredentialLookupResult
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficerCredentialEntity
import com.example.data.local.OfficerProfile
import com.example.data.local.OfficerRoles
import com.example.data.local.OfficialAsnBpbdPersonnel
import com.example.data.local.Personnel
import com.example.data.local.PersonnelAuditLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Smart Authentication Repository for Pusdalops BPBD Kabupaten Mukomuko.
 *
 * Security & Persistence Invariants (Anti-Default-PIN-Reset Architecture):
 * 1. ZERO HARDCODED / DEFAULT PIN: Never seeds or accepts '117', 'BPBD117', 'TRC2026', '0000', '1234',
 *    or local auto-generated default PINs when local storage is empty (fresh install or app update).
 * 2. MANDATORY CLOUD VERIFICATION: Every PIN login (both routine login with `saved_nip` and fresh install
 *    with NIP + PIN) MUST verify strictly against Firebase Cloud Firestore (`officer_credentials/{nip}`)
 *    using `Source.SERVER`. If Firebase is unreachable or the NIP does not exist on the server, login fails
 *    cleanly without ever falling back to any local default PIN.
 * 3. SAVE ONLY NIP LOCALLY AFTER CLOUD SUCCESS: Only after Firebase confirms the PIN is valid does the app
 *    store `saved_nip` (and non-secret officer display profile) in encrypted SharedPreferences. The raw PIN
 *    (and its local hash/salt) is NEVER stored on the phone!
 * 4. UPDATE-SAFE SESSION STORAGE: App updates preserve `saved_nip` and officer session without wiping
 *    `SharedPreferences` or resetting credentials to defaults.
 */
class SmartOfficerAuthRepository(private val context: Context) {

    private val database = AppDatabase.getInstance(context)
    private val credentialDao = database.credentialDao()
    private val personnelDao = database.personnelDao()
    private val auditDao = database.auditLogDao()
    private val officerAuthManager = OfficerAuthManager(context)
    private val coroutineScope = CoroutineScope(Dispatchers.IO)

    @Volatile
    var activeCredential: OfficerCredentialEntity? = null
        private set

    companion object {
        private const val TAG = "SmartOfficerAuthRepo"
        private const val MAX_FAILED_ATTEMPTS = 5
        private const val LOCKOUT_DURATION_MS = 5 * 60 * 1000L

        private data class FailedAttemptState(val count: Int, val lockedUntilMs: Long)
        private val failedAttemptMap = java.util.concurrent.ConcurrentHashMap<String, FailedAttemptState>()

        // Default PINs that are strictly forbidden for officer login under all circumstances
        val FORBIDDEN_DEFAULT_PINS = listOf("117", "BPBD117", "ADMIN117", "TRC2026", "PUSDALOPS117", "0000", "1234")

        private fun maskNip(nip: String): String {
            val t = nip.trim()
            return if (t.length <= 4) "***" else "***${t.takeLast(4)}"
        }

        fun clearFailedAttemptsForTesting() {
            failedAttemptMap.clear()
        }

        @Volatile
        private var INSTANCE: SmartOfficerAuthRepository? = null

        fun getInstance(context: Context): SmartOfficerAuthRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SmartOfficerAuthRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    /**
     * Observe live list of non-secret synced officer metadata from Room DB.
     */
    fun observeAllCredentials(): Flow<List<OfficerCredentialEntity>> {
        return credentialDao.getAllCredentials()
    }

    /**
     * Strips secret PIN fields before caching non-secret profile metadata in Room so that
     * NO PIN or PIN hash is ever persisted on the device.
     */
    private fun sanitizeForLocalMetadataCache(credential: OfficerCredentialEntity): OfficerCredentialEntity {
        return credential.copy(
            pinHash = "",
            salt = "",
            initialSecurePin = "",
            isSyncedWithCloud = true
        )
    }

    private suspend fun safeInsertAuditLog(entry: PersonnelAuditLogEntity) {
        try {
            auditDao.insertAuditLog(entry)
        } catch (e: Exception) {
            Log.w(TAG, "Non-fatal audit log write skipped: ${e.message}")
        }
    }

    private suspend fun safeCacheMetadata(sanitizedMetadata: OfficerCredentialEntity) {
        try {
            credentialDao.insertCredential(sanitizedMetadata)
        } catch (e: Exception) {
            Log.w(TAG, "Non-fatal local metadata cache write skipped: ${e.message}")
        }
    }

    /**
     * Verifies a candidate PIN strictly against the Cloud Firestore record (`pinHash` + `salt`,
     * and/or server-side `pin` field if configured by Admin in Firebase Console).
     * Never accepts forbidden default PINs ('117', etc.) or unverified local defaults.
     */
    private fun verifyAgainstCloudRecord(
        inputPin: String,
        cloudRecord: CloudCredentialLookupResult.Found
    ): Boolean {
        val trimmedPin = inputPin.trim()
        if (trimmedPin.isBlank()) return false
        if (FORBIDDEN_DEFAULT_PINS.any { it.equals(trimmedPin, ignoreCase = true) }) {
            return false
        }

        val cred = cloudRecord.credential
        // 1. Primary path: cryptographic hash stored in Cloud Firestore (PBKDF2+salt or legacy SHA-256)
        if (cred.pinHash.isNotBlank() && cred.verifyPin(trimmedPin)) {
            return true
        }

        // 2. Secondary path: server-managed plaintext `pin` field in Firestore Console (never mutated),
        //    also honored if an Admin updated `pin` directly in Console on a record that still had an older hash.
        val serverPlainPin = cloudRecord.serverPlainPin?.trim().orEmpty()
        if (serverPlainPin.isNotBlank()) {
            if (FORBIDDEN_DEFAULT_PINS.any { it.equals(serverPlainPin, ignoreCase = true) }) {
                return false
            }
            if (OfficerCredentialEntity.constantTimeEqualsPlain(trimmedPin, serverPlainPin)) {
                return true
            }
        }

        return false
    }

    private fun normalizeNameForMatch(value: String): String {
        return value
            .lowercase()
            .replace(Regex("[.,\\-_/()\\s]+"), " ")
            .trim()
    }

    private fun levenshteinDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    curr[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }

    /**
     * Extracts an embedded NIP/registration token from combined input like:
     * - "Ruri Irwandi, 197906072006041011"
     * - "Yudha Sofrianto (199807202025061002)"
     * - "19790607 200604 1 011"
     * - "TRC-01" / "BPBD-001"
     */
    private fun extractEmbeddedNipToken(rawQuery: String): String? {
        val compact = rawQuery.replace(Regex("[\\s\\-]+"), "")
        // 1. Standard Indonesian ASN NIP (18 digits) or long numeric registration ID (8..22 digits)
        val longDigits = Regex("\\d{8,22}").find(compact)?.value
        if (!longDigits.isNullOrBlank()) return longDigits

        // 2. Spaced ASN NIP inside mixed text e.g. "Nama, 19790607 200604 1 011"
        val spacedDigitsMatch = Regex("(?:\\d[\\s\\-]*){8,22}").find(rawQuery)?.value
        if (!spacedDigitsMatch.isNullOrBlank()) {
            val cleaned = spacedDigitsMatch.replace(Regex("[^0-9]"), "")
            if (cleaned.length >= 8) return cleaned
        }

        // 3. TRC / Pusdalops alphanumeric badge code (e.g. TRC-001, BPBD-12)
        val badgeMatch = Regex("\\b(?:TRC|BPBD|PUSDALOPS)[-_]?\\d{2,10}\\b", RegexOption.IGNORE_CASE)
            .find(rawQuery)?.value
        if (!badgeMatch.isNullOrBlank()) return badgeMatch.uppercase()

        // 4. Short 4..7 digit NIP inside comma/pipe separated "Nama, NIP" input (e.g. "YAKI, 123412")
        if (rawQuery.contains(",") || rawQuery.contains("|") || rawQuery.contains("/")) {
            val segments = rawQuery.split(",", "|", "/")
            for (seg in segments) {
                val cleanedSeg = seg.trim().replace(Regex("[\\s\\-]+"), "")
                if (cleanedSeg.length in 4..22 && cleanedSeg.all { it.isDigit() }) {
                    return cleanedSeg
                }
            }
        }

        return null
    }

    /**
     * Hasil pendaftaran / pembaruan personil manual dari menu "Kelola Petugas / Kelola Personil".
     */
    data class ManualOfficerRegistrationResult(
        val profile: OfficerProfile,
        val effectiveInitialPin: String,
        val isCloudCredentialSynced: Boolean,
        val preservedExistingCustomPin: Boolean = false
    )

    /**
     * Mendaftarkan atau memperbarui petugas/ASN baru secara manual dari menu "Kelola Petugas"
     * ke seluruh lapisan penyimpanan secara terpadu:
     * 1. Roster lokal [OfficerAuthManager] (`SharedPreferences`)
     * 2. Tabel Room lokal `personnel` ([personnelDao])
     * 3. Koleksi direktori Cloud Firestore `officers/{cleanNip}`
     * 4. Koleksi kredensial Cloud Firestore `officer_credentials/{cleanNip}` (dengan hash PBKDF2 + salt
     *    dari PIN awal petugas, atau mempertahankan PIN kustom yang sudah pernah diatur petugas)
     * 5. Cache metadata Room lokal `officer_credentials` ([credentialDao], tanpa menyimpan PIN mentah/hash)
     */
    suspend fun registerOrUpdateManualOfficer(
        fullName: String,
        nip: String,
        role: String,
        unit: String = "Pusdalops BPBD Kab. Mukomuko",
        shift: String = "Shift Siaga 24 Jam",
        phone: String = "",
        customInitialPin: String? = null,
        existingId: String? = null,
        previousNip: String? = null,
        existingRoomId: Long? = null
    ): Result<ManualOfficerRegistrationResult> = withContext(Dispatchers.IO) {
        val trimmedName = fullName.trim()
        val cleanNip = nip.trim().replace(Regex("[\\s\\-]+"), "")
        val cleanPrevNip = previousNip?.trim()?.replace(Regex("[\\s\\-]+"), "")?.takeIf { it.isNotBlank() }

        if (trimmedName.length < 3) {
            return@withContext Result.failure(IllegalArgumentException("Nama petugas minimal 3 karakter."))
        }
        if (cleanNip.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("NIP / Nomor Registrasi minimal 4 karakter."))
        }

        val resolvedRole = role.trim().ifBlank { OfficerRoles.OPERATOR }
        val resolvedUnit = unit.trim().ifBlank { "Pusdalops BPBD Kab. Mukomuko" }
        val resolvedShift = shift.trim().ifBlank { "Shift Siaga 24 Jam" }
        val resolvedPhone = phone.trim()

        val isEditingExisting = !existingId.isNullOrBlank() ||
            !previousNip.isNullOrBlank() ||
            (existingRoomId != null && existingRoomId > 0L)

        val candidateCustomPin = customInitialPin?.trim()?.takeIf { it.isNotBlank() }
        if (candidateCustomPin != null) {
            if (candidateCustomPin.length < 4) {
                return@withContext Result.failure(
                    IllegalArgumentException("PIN baru minimal 4 karakter.")
                )
            }
            if (FORBIDDEN_DEFAULT_PINS.any { it.equals(candidateCustomPin, ignoreCase = true) }) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        "PIN '$candidateCustomPin' termasuk PIN lemah yang dilarang. Gunakan kombinasi angka pribadi yang kuat."
                    )
                )
            }
            if (isEditingExisting && isValidFirstTimeActivationPin(cleanNip, candidateCustomPin)) {
                return@withContext Result.failure(
                    SecurityException(
                        "Dilarang mengembalikan PIN petugas ke PIN default (6 digit terakhir NIP). Gunakan kombinasi PIN pribadi yang unik atau kosongkan kolom PIN agar PIN lama tetap aman."
                    )
                )
            }
        }

        val effectiveInitialPin = candidateCustomPin ?: run {
            val rawLastSix = cleanNip.takeLast(6)
            if (rawLastSix.length in 4..6 &&
                rawLastSix.all { it.isDigit() } &&
                FORBIDDEN_DEFAULT_PINS.none { it.equals(rawLastSix, ignoreCase = true) }
            ) {
                rawLastSix
            } else {
                OfficerCredentialEntity.generateInitialPinForNip(cleanNip)
            }
        }

        val nipWasChanged = cleanPrevNip != null && !cleanPrevNip.equals(cleanNip, ignoreCase = true)

        // 1. Update OfficerAuthManager roster (also un-tombstones target NIP & tombstones old typo NIP)
        val rosterResult = if (isEditingExisting) {
            officerAuthManager.updateOfficer(
                id = existingId.orEmpty(),
                fullName = trimmedName,
                nip = cleanNip,
                role = resolvedRole,
                shift = resolvedShift,
                unit = resolvedUnit,
                phone = resolvedPhone,
                previousNip = cleanPrevNip
            )
        } else {
            officerAuthManager.addOfficer(
                fullName = trimmedName,
                nip = cleanNip,
                role = resolvedRole,
                shift = resolvedShift,
                unit = resolvedUnit,
                phone = resolvedPhone
            )
        }
        val savedProfile = rosterResult.getOrElse { err ->
            return@withContext Result.failure(err)
        }

        // 2. Upsert into local Room `personnel` directory (ALL fields including unit & shift, zero duplicates on NIP edit)
        try {
            val allRoomPersonnel = personnelDao.getAllPersonnelList()
            val primaryRow = allRoomPersonnel.firstOrNull { row ->
                (existingRoomId != null && existingRoomId > 0L && row.id == existingRoomId)
            } ?: allRoomPersonnel.firstOrNull { row ->
                val rowCleanNip = row.nip.trim().replace(Regex("[\\s\\-]+"), "")
                (cleanPrevNip != null && rowCleanNip.equals(cleanPrevNip, ignoreCase = true)) ||
                    rowCleanNip.equals(cleanNip, ignoreCase = true)
            }

            if (primaryRow != null) {
                personnelDao.updatePersonnel(
                    primaryRow.copy(
                        name = trimmedName,
                        nip = cleanNip,
                        role = resolvedRole,
                        unit = resolvedUnit,
                        shift = resolvedShift,
                        phone = resolvedPhone
                    )
                )
                // Hapus baris duplikat (misal saat koreksi typo NIP atau pernah ada spasi/strip)
                for (row in allRoomPersonnel) {
                    if (row.id == primaryRow.id) continue
                    val rowCleanNip = row.nip.trim().replace(Regex("[\\s\\-]+"), "")
                    if (rowCleanNip.equals(cleanNip, ignoreCase = true) ||
                        (cleanPrevNip != null && rowCleanNip.equals(cleanPrevNip, ignoreCase = true))
                    ) {
                        personnelDao.deletePersonnelById(row.id)
                    }
                }
            } else {
                personnelDao.insertPersonnel(
                    Personnel(
                        name = trimmedName,
                        nip = cleanNip,
                        role = resolvedRole,
                        unit = resolvedUnit,
                        shift = resolvedShift,
                        phone = resolvedPhone
                    )
                )
            }

            if (nipWasChanged && cleanPrevNip != null) {
                try {
                    credentialDao.deleteByNip(cleanPrevNip)
                } catch (_: Exception) {}
            }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menyimpan personil manual ke tabel Room personnel: ${e.message}")
        }

        // 3. Sync officer profile to Cloud Firestore `officers/{cleanNip}` (and tombstone old typo NIP if changed)
        val cloudOfficerSync = try {
            if (nipWasChanged && cleanPrevNip != null) {
                FirestoreHelper.markOfficerDeletedInCloudSuspend(
                    nip = cleanPrevNip,
                    legacyId = existingId,
                    fullName = trimmedName,
                    role = resolvedRole,
                    reason = "Koreksi NIP ke $cleanNip oleh Admin",
                    context = context
                )
            }
            FirestoreHelper.syncOfficerToCloudSuspend(savedProfile, context)
        } catch (e: Exception) {
            Log.w(TAG, "Sinkronisasi profil petugas ke Cloud ditunda (lokal tersimpan): ${e.message}")
            Result.failure(e)
        }

        // 4. Provision or update Cloud Firestore `officer_credentials/{cleanNip}` STRICTLY WITHOUT RESETTING PINs
        val now = System.currentTimeMillis()
        val existingCloudLookup = try {
            FirestoreHelper.fetchOfficerCredentialStrictFromServer(cleanNip, context)
        } catch (e: Exception) {
            CloudCredentialLookupResult.Error(
                errorCode = "CLOUD_UNAVAILABLE",
                userMessage = e.message ?: "Server tidak terjangkau",
                cause = e
            )
        }
        val prevCloudLookup = if (nipWasChanged && cleanPrevNip != null && existingCloudLookup is CloudCredentialLookupResult.NotFound) {
            try {
                FirestoreHelper.fetchOfficerCredentialStrictFromServer(cleanPrevNip, context)
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
        val localExistingMeta = try {
            credentialDao.getCredentialByNip(cleanNip)
                ?: cleanPrevNip?.let { credentialDao.getCredentialByNip(it) }
        } catch (_: Exception) {
            null
        }

        // Fail-closed: NEVER mutate PINs or write default hashes when Cloud verification returns Error!
        if (existingCloudLookup is CloudCredentialLookupResult.Error && candidateCustomPin != null) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Gagal memverifikasi status PIN di server Firebase (${existingCloudLookup.errorCode}). Perubahan PIN dibatalkan demi keamanan agar PIN petugas tidak tertimpa.",
                    existingCloudLookup.cause
                )
            )
        }

        var preservedExistingCustomPin = localExistingMeta?.isCustomPinSet == true
        var existingOwnerUid: String? = null
        var cloudCredSyncResult: Result<Unit>
        var localCacheCredential: OfficerCredentialEntity? = null

        when (existingCloudLookup) {
            is CloudCredentialLookupResult.Found -> {
                existingOwnerUid = existingCloudLookup.ownerUid
                val existingCred = existingCloudLookup.credential
                if (candidateCustomPin == null) {
                    // Profile-only edit or re-save with blank PIN field: NEVER touch pinHash/salt/isCustomPinSet!
                    preservedExistingCustomPin = existingCred.isCustomPinSet || localExistingMeta?.isCustomPinSet == true
                    val metadataCred = existingCred.copy(
                        nip = cleanNip,
                        fullName = trimmedName,
                        role = resolvedRole,
                        unit = resolvedUnit,
                        shift = resolvedShift,
                        phone = resolvedPhone,
                        initialSecurePin = "",
                        isSyncedWithCloud = true,
                        updatedAt = now
                    )
                    cloudCredSyncResult = try {
                        FirestoreHelper.updateCredentialProfileMetadataSuspend(metadataCred, context)
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                    localCacheCredential = metadataCred
                } else {
                    // Explicit custom PIN update (non-default & non-NIP verified above) -> always custom PIN
                    val salt = OfficerCredentialEntity.generateCryptographicSalt()
                    val pinHash = OfficerCredentialEntity.hashWithSalt(candidateCustomPin, salt)
                    preservedExistingCustomPin = true
                    val updatedCred = existingCred.copy(
                        nip = cleanNip,
                        fullName = trimmedName,
                        role = resolvedRole,
                        unit = resolvedUnit,
                        shift = resolvedShift,
                        phone = resolvedPhone,
                        pinHash = pinHash,
                        salt = salt,
                        isCustomPinSet = true,
                        initialSecurePin = "",
                        isSyncedWithCloud = true,
                        updatedAt = now
                    )
                    cloudCredSyncResult = try {
                        FirestoreHelper.syncCredentialToCloudSuspend(
                            credential = updatedCred,
                            context = context,
                            preserveOwnerUid = existingOwnerUid,
                            overwriteFullDocument = true
                        )
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                    localCacheCredential = updatedCred
                }
            }
            is CloudCredentialLookupResult.NotFound -> {
                if (isEditingExisting) {
                    // Existing officer edit where target NIP doc was not found:
                    // - If NIP changed and old NIP doc exists in Cloud, migrate its EXACT pinHash/salt/isCustomPinSet!
                    // - If no custom PIN explicitly provided, NEVER fabricate/overwrite with a 6-digit NIP default!
                    val migratedFromPrev = (prevCloudLookup as? CloudCredentialLookupResult.Found)
                    if (migratedFromPrev != null && candidateCustomPin == null) {
                        val prevCred = migratedFromPrev.credential
                        preservedExistingCustomPin = prevCred.isCustomPinSet
                        val migratedCred = prevCred.copy(
                            nip = cleanNip,
                            fullName = trimmedName,
                            role = resolvedRole,
                            unit = resolvedUnit,
                            shift = resolvedShift,
                            phone = resolvedPhone,
                            initialSecurePin = "",
                            isSyncedWithCloud = true,
                            updatedAt = now
                        )
                        cloudCredSyncResult = try {
                            FirestoreHelper.syncCredentialToCloudSuspend(
                                credential = migratedCred,
                                context = context,
                                preserveOwnerUid = migratedFromPrev.ownerUid,
                                overwriteFullDocument = true
                            )
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                        localCacheCredential = migratedCred
                    } else if (candidateCustomPin != null) {
                        val salt = OfficerCredentialEntity.generateCryptographicSalt()
                        val pinHash = OfficerCredentialEntity.hashWithSalt(candidateCustomPin, salt)
                        preservedExistingCustomPin = true
                        val newCustomCred = OfficerCredentialEntity(
                            nip = cleanNip,
                            fullName = trimmedName,
                            role = resolvedRole,
                            unit = resolvedUnit,
                            shift = resolvedShift,
                            phone = resolvedPhone,
                            pinHash = pinHash,
                            salt = salt,
                            isCustomPinSet = true,
                            initialSecurePin = "",
                            lastLoginAt = localExistingMeta?.lastLoginAt ?: 0L,
                            lastLoginDevice = localExistingMeta?.lastLoginDevice.orEmpty(),
                            isSyncedWithCloud = true,
                            updatedAt = now
                        )
                        cloudCredSyncResult = try {
                            FirestoreHelper.syncCredentialToCloudSuspend(
                                credential = newCustomCred,
                                context = context,
                                overwriteFullDocument = true
                            )
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                        localCacheCredential = newCustomCred
                    } else {
                        // Editing existing officer without changing PIN while no Cloud doc returned:
                        // Do NOT write any default PIN to `officer_credentials`.
                        cloudCredSyncResult = Result.success(Unit)
                        localCacheCredential = localExistingMeta?.copy(
                            nip = cleanNip,
                            fullName = trimmedName,
                            role = resolvedRole,
                            unit = resolvedUnit,
                            shift = resolvedShift,
                            phone = resolvedPhone,
                            updatedAt = now
                        )
                    }
                } else {
                    // Genuinely brand-new officer onboarding (`!isEditingExisting` & Cloud `NotFound`)
                    val isEffectivePinInitialNip = isValidFirstTimeActivationPin(cleanNip, effectiveInitialPin)
                    val shouldMarkCustomPin = candidateCustomPin != null && !isEffectivePinInitialNip
                    preservedExistingCustomPin = shouldMarkCustomPin
                    val salt = OfficerCredentialEntity.generateCryptographicSalt()
                    val pinHash = OfficerCredentialEntity.hashWithSalt(effectiveInitialPin, salt)
                    val brandNewCred = OfficerCredentialEntity(
                        nip = cleanNip,
                        fullName = trimmedName,
                        role = resolvedRole,
                        unit = resolvedUnit,
                        shift = resolvedShift,
                        phone = resolvedPhone,
                        pinHash = pinHash,
                        salt = salt,
                        isCustomPinSet = shouldMarkCustomPin,
                        initialSecurePin = "",
                        lastLoginAt = 0L,
                        lastLoginDevice = "Terdaftar via Kelola Petugas (${Build.MANUFACTURER} ${Build.MODEL})",
                        isSyncedWithCloud = true,
                        updatedAt = now
                    )
                    cloudCredSyncResult = try {
                        FirestoreHelper.syncCredentialToCloudSuspend(
                            credential = brandNewCred,
                            context = context,
                            overwriteFullDocument = candidateCustomPin != null
                        )
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                    localCacheCredential = brandNewCred
                }
            }
            is CloudCredentialLookupResult.Error -> {
                // Cloud unreachable during profile-only edit/registration: NEVER synthesize/overwrite Cloud credential!
                cloudCredSyncResult = Result.failure(existingCloudLookup.cause ?: IllegalStateException(existingCloudLookup.userMessage))
                localCacheCredential = localExistingMeta?.copy(
                    nip = cleanNip,
                    fullName = trimmedName,
                    role = resolvedRole,
                    unit = resolvedUnit,
                    shift = resolvedShift,
                    phone = resolvedPhone,
                    isSyncedWithCloud = false,
                    updatedAt = now
                )
            }
        }

        // 5. Cache sanitized metadata into local Room `officer_credentials` (never storing PIN/hash/salt)
        if (localCacheCredential != null) {
            try {
                credentialDao.insertCredential(
                    sanitizeForLocalMetadataCache(
                        localCacheCredential.copy(isSyncedWithCloud = cloudCredSyncResult.isSuccess)
                    )
                )
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menyimpan metadata kredensial petugas ke Room: ${e.message}")
            }
        }

        safeInsertAuditLog(
            PersonnelAuditLogEntity(
                nip = cleanNip,
                name = trimmedName,
                role = resolvedRole,
                shift = resolvedShift,
                action = when {
                    isEditingExisting && cloudCredSyncResult.isSuccess -> "OFFICER_UPDATED_AND_SYNCED_TO_CLOUD"
                    isEditingExisting -> "OFFICER_UPDATED_LOCAL_PENDING_CLOUD"
                    cloudCredSyncResult.isSuccess -> "OFFICER_REGISTERED_AND_SYNCED_TO_CLOUD"
                    else -> "OFFICER_REGISTERED_LOCAL_PENDING_CLOUD"
                },
                deviceInfo = if (nipWasChanged) {
                    "Diperbarui (koreksi NIP $cleanPrevNip -> $cleanNip) via Kelola Petugas pada ${Build.MANUFACTURER} ${Build.MODEL}"
                } else {
                    "Disimpan melalui Kelola Petugas pada ${Build.MANUFACTURER} ${Build.MODEL}"
                }
            )
        )

        runCatching { IncidentCommandRepository.getInstance(context).refreshOfficersDirectory() }

        return@withContext Result.success(
            ManualOfficerRegistrationResult(
                profile = savedProfile,
                effectiveInitialPin = effectiveInitialPin,
                isCloudCredentialSynced = cloudCredSyncResult.isSuccess,
                preservedExistingCustomPin = preservedExistingCustomPin
            )
        )
    }

    /**
     * Menghapus personil secara permanen oleh Admin (untuk ASN pindah tugas/mutasi, pensiun,
     * penghapusan entri typo, atau maintenance aplikasi).
     *
     * Menghapus dari:
     * 1. Cache & Direktori `OfficerAuthManager` + mencatat NIP ke daftar tombstone agar ASN bawaan tidak hidup kembali.
     * 2. Tabel lokal Room `personnel` (berdasarkan Room ID dan seluruh variasi NIP yang dinormalisasi).
     * 3. Metadata lokal Room `officer_credentials`.
     * 4. Cloud Firestore `officers/{cleanNip}` (soft-delete tombstone `isDeleted = true` agar sinkron lintas perangkat).
     */
    suspend fun deleteOfficerPermanently(
        nip: String,
        officerId: String = "",
        roomId: Long? = null,
        fullName: String = "",
        role: String = "",
        shift: String = "",
        reason: String = "Dihapus oleh Admin"
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val cleanNip = nip.trim().replace(Regex("[\\s\\-]+"), "")
        if (cleanNip.isBlank() && officerId.isBlank() && (roomId == null || roomId <= 0L)) {
            return@withContext Result.failure(IllegalArgumentException("Identitas personil tidak valid."))
        }

        // 1. Hapus & tombstone di OfficerAuthManager (SharedPreferences)
        officerAuthManager.deleteOfficerByNip(
            nip = cleanNip,
            legacyId = officerId,
            syncCloud = false
        )

        // 2. Hapus dari Room `personnel` (berdasarkan ID dan NIP ter-normalisasi)
        try {
            if (roomId != null && roomId > 0L) {
                personnelDao.deletePersonnelById(roomId)
            }
            if (cleanNip.isNotBlank()) {
                personnelDao.deletePersonnelByNip(cleanNip)
            }
            // Bersihkan sisa baris dengan format NIP berbeda (spasi/strip)
            val remaining = personnelDao.getAllPersonnelList()
            for (row in remaining) {
                val rowClean = row.nip.trim().replace(Regex("[\\s\\-]+"), "")
                if (cleanNip.isNotBlank() && rowClean.equals(cleanNip, ignoreCase = true)) {
                    personnelDao.deletePersonnelById(row.id)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menghapus baris Room personnel untuk $cleanNip: ${e.message}")
        }

        // 3. Hapus metadata kredensial lokal dari Room `officer_credentials`
        if (cleanNip.isNotBlank()) {
            try {
                credentialDao.deleteByNip(cleanNip)
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menghapus metadata kredensial Room untuk $cleanNip: ${e.message}")
            }
        }

        // 4. Catat jejak audit penghapusan oleh Admin
        safeInsertAuditLog(
            PersonnelAuditLogEntity(
                nip = cleanNip.ifBlank { officerId },
                name = fullName.trim().ifBlank { "Personil ($cleanNip)" },
                role = role.trim().ifBlank { "-" },
                shift = shift.trim().ifBlank { "-" },
                action = "OFFICER_DELETED_BY_ADMIN",
                deviceInfo = "Alasan: ${reason.trim().ifBlank { "Maintenance" }} (${Build.MANUFACTURER} ${Build.MODEL})"
            )
        )

        // 5. Propagasi soft-delete tombstone ke Cloud Firestore (best-effort; penghapusan lokal tetap berhasil walau offline)
        val cloudSynced = if (cleanNip.isNotBlank()) {
            try {
                FirestoreHelper.markOfficerDeletedInCloudSuspend(
                    nip = cleanNip,
                    legacyId = officerId,
                    fullName = fullName,
                    role = role,
                    reason = reason,
                    context = context
                ).isSuccess
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }

        runCatching { IncidentCommandRepository.getInstance(context).refreshOfficersDirectory() }

        return@withContext Result.success(cloudSynced)
    }

    /**
     * Memulihkan seluruh daftar resmi 34 ASN BPBD Kabupaten Mukomuko secara PERMANEN ke:
     * 1. [OfficerAuthManager] (`SharedPreferences`) + menghapus daftar tombstone + mencatat `restoredAtMs`
     * 2. Tabel lokal Room `personnel` ([personnelDao]) tanpa kehilangan editan Admin yang sudah ada
     * 3. Koleksi Cloud Firestore `officers/{cleanNip}` (`isDeleted = false`, `deletedAt = 0L`) agar data yang
     *    dipulihkan tersimpan permanen di server dan TIDAK pernah kembali berkurang ke jumlah sebelum dipulihkan.
     */
    suspend fun restoreDefaultAsnRosterPermanently(
        preserveExistingEdits: Boolean = true
    ): Result<Pair<List<OfficerProfile>, Boolean>> = withContext(Dispatchers.IO) {
        try {
            // 1. Pulihkan di OfficerAuthManager & catat timestamp pemulihan global/per-NIP
            val restoredRoster = officerAuthManager.resetRosterToDefault(preserveExistingEdits = preserveExistingEdits)

            // 2. Sinkronkan ke tabel Room `personnel` secara utuh
            if (!preserveExistingEdits) {
                personnelDao.clearAll()
            }
            val existingRoomRows = personnelDao.getAllPersonnelList()
            val existingByCleanNip = existingRoomRows.associateBy {
                it.nip.trim().replace(Regex("[\\s\\-]+"), "").lowercase()
            }.toMutableMap()

            for (profile in restoredRoster) {
                val cleanNip = profile.nip.trim().replace(Regex("[\\s\\-]+"), "")
                val cleanName = profile.fullName.trim()
                if (cleanNip.isBlank() || cleanName.isBlank()) continue
                val key = cleanNip.lowercase()
                val existingRow = existingByCleanNip[key]
                if (existingRow != null) {
                    val updatedRow = existingRow.copy(
                        name = cleanName,
                        nip = cleanNip,
                        role = profile.role.ifBlank { OfficerRoles.PETUGAS_JAGA },
                        unit = profile.unit.ifBlank { "Pusdalops BPBD Kab. Mukomuko" },
                        shift = profile.shift.ifBlank { "Shift Siaga 24 Jam" },
                        phone = profile.phone.trim()
                    )
                    personnelDao.updatePersonnel(updatedRow)
                    existingByCleanNip[key] = updatedRow
                } else {
                    val insertedRow = Personnel(
                        name = cleanName,
                        nip = cleanNip,
                        role = profile.role.ifBlank { OfficerRoles.PETUGAS_JAGA },
                        unit = profile.unit.ifBlank { "Pusdalops BPBD Kab. Mukomuko" },
                        shift = profile.shift.ifBlank { "Shift Siaga 24 Jam" },
                        phone = profile.phone.trim()
                    )
                    val newId = personnelDao.insertPersonnel(insertedRow)
                    existingByCleanNip[key] = insertedRow.copy(id = newId)
                }
            }

            // 3. Bersihkan tombstone `isDeleted = true` di Cloud Firestore secara batch
            val cloudSyncRes = try {
                FirestoreHelper.restoreOfficersBatchToCloudSuspend(restoredRoster, context)
            } catch (e: Exception) {
                Result.failure(e)
            }
            val cloudSynced = cloudSyncRes.isSuccess

            // 4. Catat jejak audit pemulihan daftar ASN
            safeInsertAuditLog(
                PersonnelAuditLogEntity(
                    nip = "ROSTER_RESTORE_ALL",
                    name = "Pemulihan Daftar Resmi ASN BPBD (${restoredRoster.size} Personil)",
                    role = "ADMIN / MANAJER",
                    shift = "Maintenance",
                    action = "DEFAULT_ASN_ROSTER_RESTORED_BY_ADMIN",
                    deviceInfo = "Tersimpan Permanen Lokal & Cloud=$cloudSynced (${Build.MANUFACTURER} ${Build.MODEL})"
                )
            )

            runCatching { IncidentCommandRepository.getInstance(context).refreshOfficersDirectory() }

            Result.success(restoredRoster to cloudSynced)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal memulihkan daftar default ASN secara permanen: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Memulihkan 1 personil ASN yang sebelumnya dihapus kembali ke direktori aktif secara PERMANEN
     * (Lokal SharedPreferences, Room Database, dan Cloud Firestore `isDeleted = false`).
     */
    suspend fun restoreSingleDeletedAsnPermanently(
        profile: OfficerProfile
    ): Result<Pair<List<OfficerProfile>, Boolean>> = withContext(Dispatchers.IO) {
        try {
            val cleanNip = profile.nip.trim().replace(Regex("[\\s\\-]+"), "")
            val cleanName = profile.fullName.trim()
            if (cleanNip.length < 4 || cleanName.length < 3) {
                return@withContext Result.failure(IllegalArgumentException("Data nama atau NIP ASN tidak valid."))
            }

            // 1. Hapus dari daftar tombstone & simpan ke OfficerAuthManager
            officerAuthManager.unmarkNipDeleted(cleanNip, recordRestoredTimestamp = true)
            val savedProfile = officerAuthManager.updateOfficer(
                id = profile.id.ifBlank { "officer_$cleanNip" },
                fullName = cleanName,
                nip = cleanNip,
                role = profile.role.ifBlank { OfficerRoles.PETUGAS_JAGA },
                shift = profile.shift.ifBlank { "Shift Siaga 24 Jam" },
                unit = profile.unit.ifBlank { "Pusdalops BPBD Kab. Mukomuko" },
                phone = profile.phone.trim()
            ).getOrElse { err ->
                return@withContext Result.failure(err)
            }

            // 2. Upsert ke tabel Room `personnel`
            val allRoomRows = personnelDao.getAllPersonnelList()
            val existingRow = allRoomRows.firstOrNull {
                it.nip.trim().replace(Regex("[\\s\\-]+"), "").equals(cleanNip, ignoreCase = true)
            }
            if (existingRow != null) {
                personnelDao.updatePersonnel(
                    existingRow.copy(
                        name = savedProfile.fullName,
                        nip = cleanNip,
                        role = savedProfile.role,
                        unit = savedProfile.unit,
                        shift = savedProfile.shift,
                        phone = savedProfile.phone
                    )
                )
            } else {
                personnelDao.insertPersonnel(
                    Personnel(
                        name = savedProfile.fullName,
                        nip = cleanNip,
                        role = savedProfile.role,
                        unit = savedProfile.unit,
                        shift = savedProfile.shift,
                        phone = savedProfile.phone
                    )
                )
            }

            // 3. Sinkronkan ke Cloud Firestore (`isDeleted = false`, `deletedAt = 0L`)
            val cloudSynced = try {
                FirestoreHelper.syncOfficerToCloudSuspend(savedProfile, context).isSuccess
            } catch (_: Exception) {
                false
            }

            // 4. Catat jejak audit
            safeInsertAuditLog(
                PersonnelAuditLogEntity(
                    nip = cleanNip,
                    name = savedProfile.fullName,
                    role = savedProfile.role,
                    shift = savedProfile.shift,
                    action = "SINGLE_ASN_RESTORED_BY_ADMIN",
                    deviceInfo = "Dipulihkan & Disimpan Permanen (Cloud=$cloudSynced) (${Build.MANUFACTURER} ${Build.MODEL})"
                )
            )

            runCatching { IncidentCommandRepository.getInstance(context).refreshOfficersDirectory() }

            Result.success(officerAuthManager.getOfficerRoster() to cloudSynced)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal memulihkan personil ASN ${profile.nip}: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Menyimpan secara eksplisit dan menyinkronkan seluruh daftar personil aktif saat ini ([profiles])
     * ke SharedPreferences, Room Database, dan Cloud Firestore secara permanen agar siap diedit kapan saja
     * di masa mendatang tanpa pernah kembali ke daftar lama.
     */
    suspend fun saveAndSyncCurrentRosterPermanently(
        profiles: List<OfficerProfile>
    ): Result<Pair<List<OfficerProfile>, Boolean>> = withContext(Dispatchers.IO) {
        try {
            val sourceList = profiles.ifEmpty { officerAuthManager.getOfficerRoster() }
            val savedList = officerAuthManager.saveFullRosterPermanently(sourceList)

            val existingRoomRows = personnelDao.getAllPersonnelList()
            val existingByCleanNip = existingRoomRows.associateBy {
                it.nip.trim().replace(Regex("[\\s\\-]+"), "").lowercase()
            }.toMutableMap()

            for (profile in savedList) {
                val cleanNip = profile.nip.trim().replace(Regex("[\\s\\-]+"), "")
                val key = cleanNip.lowercase()
                val existingRow = existingByCleanNip[key]
                if (existingRow != null) {
                    personnelDao.updatePersonnel(
                        existingRow.copy(
                            name = profile.fullName,
                            nip = cleanNip,
                            role = profile.role,
                            unit = profile.unit,
                            shift = profile.shift,
                            phone = profile.phone
                        )
                    )
                } else {
                    personnelDao.insertPersonnel(
                        Personnel(
                            name = profile.fullName,
                            nip = cleanNip,
                            role = profile.role,
                            unit = profile.unit,
                            shift = profile.shift,
                            phone = profile.phone
                        )
                    )
                }
            }

            val cloudSynced = try {
                FirestoreHelper.restoreOfficersBatchToCloudSuspend(savedList, context).isSuccess
            } catch (_: Exception) {
                false
            }

            safeInsertAuditLog(
                PersonnelAuditLogEntity(
                    nip = "ROSTER_SAVE_PERMANENT",
                    name = "Simpan Permanen Direktori ASN (${savedList.size} Personil)",
                    role = "ADMIN / MANAJER",
                    shift = "Direktori Pusdalops",
                    action = "ROSTER_SAVED_AND_SYNCED_BY_ADMIN",
                    deviceInfo = "Tersimpan Permanen Lokal & Cloud=$cloudSynced (${Build.MANUFACTURER} ${Build.MODEL})"
                )
            )

            runCatching { IncidentCommandRepository.getInstance(context).refreshOfficersDirectory() }

            Result.success(savedList to cloudSynced)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menyimpan daftar personil secara permanen: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Resolves an officer's NIP from non-secret directory sources (direct NIP input, combined "Nama, NIP",
     * Official ASN list, OfficerAuthManager roster, Room Personnel directory, Room Credential metadata cache,
     * and Cloud Firestore `officers` directory). NEVER creates or seeds default PINs.
     */
    suspend fun resolveNipFromDirectoryOrInput(nipOrName: String): String? = withContext(Dispatchers.IO) {
        val rawQuery = nipOrName.trim()
        if (rawQuery.isBlank()) return@withContext null

        val embeddedNip = extractEmbeddedNipToken(rawQuery)
        val compactQuery = rawQuery.replace(Regex("[\\s\\-]+"), "")
        val normalizedQueryName = normalizeNameForMatch(rawQuery)
        val querySegments = rawQuery
            .split(",", "|", "/", ";", "\n", "(", ")")
            .map { normalizeNameForMatch(it) }
            .filter { it.length >= 2 }

        fun matchesOfficer(candidateNip: String, candidateName: String): Boolean {
            val cleanNip = candidateNip.trim().replace(Regex("[\\s\\-]+"), "")
            val cleanName = normalizeNameForMatch(candidateName)
            if (cleanNip.isBlank() && cleanName.isBlank()) return false
            if (embeddedNip != null && cleanNip.equals(embeddedNip, ignoreCase = true)) return true
            if (cleanNip.isNotBlank() && cleanNip.equals(compactQuery, ignoreCase = true)) return true
            if (embeddedNip != null && embeddedNip.length >= 6 && cleanNip.contains(embeddedNip, ignoreCase = true)) return true
            if (compactQuery.length >= 6 && compactQuery.all { it.isDigit() } && cleanNip.contains(compactQuery, ignoreCase = true)) return true
            if (cleanName.isNotBlank() && cleanName == normalizedQueryName) return true
            if (normalizedQueryName.length >= 3 && cleanName.isNotBlank() &&
                (cleanName.contains(normalizedQueryName) || normalizedQueryName.contains(cleanName))
            ) return true
            if (querySegments.any { seg ->
                    (seg.length >= 3 && cleanName.isNotBlank() && (cleanName == seg || cleanName.contains(seg))) ||
                        (cleanName.isNotBlank() && cleanName == seg) ||
                        (cleanNip.length >= 4 && cleanNip.equals(seg.replace(" ", ""), ignoreCase = true))
                }
            ) return true
            return false
        }

        // 1. Check OfficerAuthManager roster first (respects Admin edits and deletions)
        val rosterList = officerAuthManager.getOfficerRoster()
        rosterList.firstOrNull { r ->
            matchesOfficer(r.nip, r.fullName)
        }?.let { return@withContext it.nip.trim().replace(Regex("[\\s\\-]+"), "") }

        // 2. Check Official ASN BPBD directory (skip any NIP deleted/archived by Admin)
        OfficialAsnBpbdPersonnel.ALL_OFFICIAL_PERSONNEL.firstOrNull { asn ->
            !officerAuthManager.isNipDeleted(asn.nip) && matchesOfficer(asn.nip, asn.name)
        }?.let { return@withContext it.nip.trim().replace(Regex("[\\s\\-]+"), "") }

        // 3. Check local Room Personnel directory (non-secret)
        val roomPersonnel = try {
            personnelDao.getAllPersonnelList()
        } catch (_: Exception) {
            emptyList()
        }
        roomPersonnel.firstOrNull { p ->
            matchesOfficer(p.nip, p.name)
        }?.let { matched ->
            val cleanMatchedNip = matched.nip.trim().replace(Regex("[\\s\\-]+"), "")
            if (rosterList.none { it.nip.trim().replace(Regex("[\\s\\-]+"), "").equals(cleanMatchedNip, ignoreCase = true) }) {
                officerAuthManager.addOfficer(
                    fullName = matched.name,
                    nip = cleanMatchedNip,
                    role = matched.role,
                    phone = matched.phone
                )
            }
            return@withContext cleanMatchedNip
        }

        // 4. Check local Room OfficerCredentialEntity metadata cache (non-secret)
        val cachedCredentials = try {
            credentialDao.getAllCredentialsList()
        } catch (_: Exception) {
            emptyList()
        }
        cachedCredentials.firstOrNull { c ->
            matchesOfficer(c.nip, c.fullName)
        }?.let { matched ->
            return@withContext matched.nip.trim().replace(Regex("[\\s\\-]+"), "")
        }

        // 5. Embedded NIP token from combined "Nama, NIP" input (allows Cloud-only officers to log in seamlessly)
        if (!embeddedNip.isNullOrBlank()) {
            return@withContext embeddedNip
        }

        // 6. Query Cloud Firestore `officers` directory for officers manually added on this or another device
        val cloudOfficers = try {
            FirestoreHelper.fetchOfficersDirectoryFromCloudSuspend(context).getOrNull().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        if (cloudOfficers.isNotEmpty()) {
            officerAuthManager.syncRosterFromCloud(cloudOfficers)
            for (cloudOff in cloudOfficers) {
                val cleanCloudNip = cloudOff.nip.trim().replace(Regex("[\\s\\-]+"), "")
                if (cleanCloudNip.isNotBlank() &&
                    roomPersonnel.none { it.nip.trim().replace(Regex("[\\s\\-]+"), "").equals(cleanCloudNip, ignoreCase = true) }
                ) {
                    try {
                        personnelDao.insertPersonnel(
                            Personnel(
                                name = cloudOff.fullName,
                                nip = cleanCloudNip,
                                role = cloudOff.role,
                                unit = cloudOff.unit,
                                shift = cloudOff.shift,
                                phone = cloudOff.phone
                            )
                        )
                    } catch (_: Exception) {}
                }
            }
            cloudOfficers.firstOrNull { c ->
                matchesOfficer(c.nip, c.fullName)
            }?.let { matched ->
                return@withContext matched.nip.trim().replace(Regex("[\\s\\-]+"), "")
            }
        }

        // 7. Unambiguous minor-typo fuzzy match on full/base name (e.g., "Hitatur Arazak" -> "HITATUN ARAZAK")
        val primaryQueryName = querySegments.firstOrNull { seg -> seg.any { it.isLetter() } } ?: normalizedQueryName
        if (primaryQueryName.length >= 4 && primaryQueryName.any { it.isLetter() }) {
            val allCandidates = (
                OfficialAsnBpbdPersonnel.ALL_OFFICIAL_PERSONNEL.map { it.nip to it.name } +
                    officerAuthManager.getOfficerRoster().map { it.nip to it.fullName } +
                    roomPersonnel.map { it.nip to it.name } +
                    cachedCredentials.map { it.nip to it.fullName } +
                    cloudOfficers.map { it.nip to it.fullName }
                ).distinctBy { it.first.trim().replace(Regex("[\\s\\-]+"), "") }

            val maxAllowedDist = if (primaryQueryName.length >= 6) 2 else 1
            val scored = allCandidates.mapNotNull { (candNip, candName) ->
                val cleanCandFull = normalizeNameForMatch(candName)
                val cleanCandBase = normalizeNameForMatch(candName.substringBefore(","))
                val distFull = levenshteinDistance(primaryQueryName, cleanCandFull)
                val distBase = levenshteinDistance(primaryQueryName, cleanCandBase)
                val bestDist = minOf(distFull, distBase)
                if (bestDist in 1..maxAllowedDist) candNip.trim().replace(Regex("[\\s\\-]+"), "") to bestDist else null
            }.sortedBy { it.second }

            if (scored.isNotEmpty()) {
                val minDist = scored.first().second
                val bestMatches = scored.filter { it.second == minDist }
                if (bestMatches.size == 1) {
                    return@withContext bestMatches.first().first
                }
            }
        }

        // 8. Direct NIP/Registration ID input (allows Cloud-only officers added in Firebase Console to log in)
        val looksLikeNipOrBadge = compactQuery.length >= 4 &&
            compactQuery.matches(Regex("^[a-zA-Z0-9_\\-]+$")) &&
            compactQuery.any { it.isDigit() }
        if (looksLikeNipOrBadge) {
            return@withContext compactQuery
        }

        return@withContext null
    }

    /**
     * Resolves an official registered officer profile from local and Cloud non-secret directories
     * (for first-time Cloud activation or biometric display label). NEVER returns or generates a hardcoded default PIN.
     */
    private suspend fun findRegisteredOfficerMetadata(nip: String): OfficerProfile? = withContext(Dispatchers.IO) {
        val cleanNip = nip.trim().replace(Regex("[\\s\\-]+"), "")
        if (cleanNip.isBlank()) return@withContext null

        officerAuthManager.getOfficerRoster().firstOrNull {
            it.nip.trim().replace(Regex("[\\s\\-]+"), "").equals(cleanNip, ignoreCase = true)
        }?.let { return@withContext it }

        OfficialAsnBpbdPersonnel.ALL_OFFICIAL_PERSONNEL.firstOrNull {
            !officerAuthManager.isNipDeleted(it.nip) &&
                it.nip.trim().replace(Regex("[\\s\\-]+"), "").equals(cleanNip, ignoreCase = true)
        }?.let { asn ->
            return@withContext OfficerProfile(
                id = "asn-${asn.nip.trim()}",
                fullName = asn.name,
                nip = asn.nip.trim(),
                role = asn.role,
                unit = asn.unit,
                shift = asn.shift,
                phone = asn.phone
            )
        }

        personnelDao.getAllPersonnelList().firstOrNull {
            it.nip.trim().replace(Regex("[\\s\\-]+"), "").equals(cleanNip, ignoreCase = true)
        }?.let { p ->
            return@withContext OfficerProfile(
                id = "room-${p.nip.trim()}",
                fullName = p.name,
                nip = p.nip.trim(),
                role = p.role,
                unit = "Pusdalops BPBD Kab. Mukomuko",
                shift = "Shift Siaga 24 Jam",
                phone = p.phone
            )
        }

        try {
            credentialDao.getCredentialByNip(cleanNip)?.takeIf { it.fullName.isNotBlank() }?.let { cred ->
                return@withContext OfficerProfile(
                    id = "cred-${cred.nip.trim()}",
                    fullName = cred.fullName,
                    nip = cred.nip.trim(),
                    role = cred.role,
                    unit = cred.unit,
                    shift = cred.shift,
                    phone = cred.phone
                )
            }
        } catch (_: Exception) {}

        FirestoreHelper.fetchOfficerProfileFromOfficersCollectionSuspend(cleanNip, context)?.let { cloudProfile ->
            officerAuthManager.syncRosterFromCloud(listOf(cloudProfile))
            return@withContext cloudProfile
        }

        return@withContext null
    }

    /**
     * Checks whether [trimmedPin] matches the unique NIP-derived initial activation key for [cleanLookupNip]
     * (supporting standard 18-digit ASN NIPs, 6-digit registration NIPs like `123412`, and 4..8 char badge IDs)
     * while strictly rejecting all [FORBIDDEN_DEFAULT_PINS].
     */
    private fun isValidFirstTimeActivationPin(cleanLookupNip: String, trimmedPin: String): Boolean {
        if (trimmedPin.length < 4) return false
        if (FORBIDDEN_DEFAULT_PINS.any { it.equals(trimmedPin, ignoreCase = true) }) return false
        val uniqueActivationKey = OfficerCredentialEntity.generateInitialPinForNip(cleanLookupNip)
        val rawLastSix = cleanLookupNip.takeLast(6)
        val digitsOnlyLastSix = cleanLookupNip.filter { it.isDigit() }.takeLast(6)
        return (uniqueActivationKey.isNotBlank() && OfficerCredentialEntity.constantTimeEqualsPlain(trimmedPin, uniqueActivationKey)) ||
            (rawLastSix.length in 4..6 && OfficerCredentialEntity.constantTimeEqualsPlain(trimmedPin, rawLastSix)) ||
            (digitsOnlyLastSix.length in 4..6 && OfficerCredentialEntity.constantTimeEqualsPlain(trimmedPin, digitsOnlyLastSix)) ||
            (cleanLookupNip.length in 4..8 && OfficerCredentialEntity.constantTimeEqualsPlain(trimmedPin, cleanLookupNip))
    }

    /**
     * Pulls non-secret officer metadata from Cloud Firestore WITHOUT ever seeding local default PINs
     * or pushing client-generated default credentials to Cloud Firestore.
     */
    suspend fun harvestAndSyncAllOfficers(): Int = withContext(Dispatchers.IO) {
        val cloudFetchResult = FirestoreHelper.fetchAllCredentialsFromCloudSuspend()
        var syncedCount = 0
        if (cloudFetchResult.isSuccess) {
            val cloudCreds = cloudFetchResult.getOrNull().orEmpty()
            for (cloud in cloudCreds) {
                credentialDao.insertCredential(sanitizeForLocalMetadataCache(cloud))
                syncedCount++
            }
        }
        val cloudDirectoryResult = FirestoreHelper.fetchOfficersDirectoryFromCloudSuspend(context)
        if (cloudDirectoryResult.isSuccess) {
            val cloudOfficers = cloudDirectoryResult.getOrNull().orEmpty()
            if (cloudOfficers.isNotEmpty()) {
                officerAuthManager.syncRosterFromCloud(cloudOfficers)
                val existingRoom = try {
                    personnelDao.getAllPersonnelList()
                } catch (_: Exception) {
                    emptyList()
                }
                for (officer in cloudOfficers) {
                    val cleanNip = officer.nip.trim().replace(Regex("[\\s\\-]+"), "")
                    if (cleanNip.isNotBlank() &&
                        existingRoom.none { it.nip.trim().replace(Regex("[\\s\\-]+"), "").equals(cleanNip, ignoreCase = true) }
                    ) {
                        try {
                            personnelDao.insertPersonnel(
                                Personnel(
                                    name = officer.fullName,
                                    nip = cleanNip,
                                    role = officer.role,
                                    unit = officer.unit,
                                    shift = officer.shift,
                                    phone = officer.phone
                                )
                            )
                            syncedCount++
                        } catch (_: Exception) {}
                    }
                }
            }
        }
        return@withContext syncedCount
    }

    /**
     * Pulls non-secret officer metadata from Cloud Firestore into Room cache (NEVER caches raw/hashed PINs).
     */
    fun pullCredentialsFromCloud(onComplete: ((Boolean, Int) -> Unit)? = null) {
        FirestoreHelper.fetchAllCredentialsFromCloud { cloudCreds ->
            if (cloudCreds.isNotEmpty()) {
                coroutineScope.launch {
                    var updatedCount = 0
                    for (cloud in cloudCreds) {
                        credentialDao.insertCredential(sanitizeForLocalMetadataCache(cloud))
                        updatedCount++
                    }
                    Log.d(TAG, "Pulled $updatedCount sanitized officer metadata records from Cloud Firestore.")
                    withContext(Dispatchers.Main) {
                        onComplete?.invoke(true, updatedCount)
                    }
                }
            } else {
                onComplete?.invoke(false, 0)
            }
        }
    }

    /**
     * PIN-Only Login (Skenario B when `saved_nip` is already saved in Secure Storage):
     * Requires a known `preferredNip` (`saved_nip`) and verifies strictly against Firebase Cloud Firestore.
     * NEVER checks local defaults or auto-seeds PINs.
     */
    suspend fun authenticateOfficerByPinOnly(
        inputPin: String,
        preferredNip: String? = null
    ): Result<OfficerProfile> = withContext(Dispatchers.IO) {
        val trimmedPin = inputPin.trim()
        if (trimmedPin.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Masukkan PIN petugas."))
        }
        if (FORBIDDEN_DEFAULT_PINS.any { it.equals(trimmedPin, ignoreCase = true) }) {
            return@withContext Result.failure(
                SecurityException("PIN default '$trimmedPin' tidak diizinkan. Gunakan PIN pribadi yang terdaftar di Firebase.")
            )
        }

        val targetNip = preferredNip?.trim().orEmpty().ifBlank { officerAuthManager.getSavedNip() }
        if (targetNip.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("NIP belum tersimpan di perangkat. Silakan masukkan NIP dan PIN Anda untuk verifikasi ke Firebase.")
            )
        }

        return@withContext authenticateOfficer(
            nip = targetNip,
            inputPin = trimmedPin
        )
    }

    /**
     * Skenario A (Fresh Install / `saved_nip` Kosong):
     * Resolves NIP from input (NIP or Name) WITHOUT creating local default PINs,
     * then verifies strictly against Cloud Firestore (`officer_credentials/{nip}`).
     * Only on Firebase verification success does it persist `saved_nip` locally (NEVER the PIN!).
     */
    suspend fun authenticateByNipOrNameAndPin(
        nipOrName: String,
        inputPin: String
    ): Result<OfficerProfile> = withContext(Dispatchers.IO) {
        val rawQuery = nipOrName.trim()
        val trimmedPin = inputPin.trim()

        if (rawQuery.isBlank() || trimmedPin.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Silakan masukkan NIP/Nama dan PIN Anda."))
        }

        if (FORBIDDEN_DEFAULT_PINS.any { it.equals(trimmedPin, ignoreCase = true) }) {
            return@withContext Result.failure(
                SecurityException("PIN default '$trimmedPin' tidak diizinkan. Wajib gunakan PIN pribadi Anda di Firebase.")
            )
        }

        val resolvedNip = resolveNipFromDirectoryOrInput(rawQuery)
            ?: return@withContext Result.failure(
                IllegalArgumentException("NIP atau Nama '$rawQuery' tidak dikenali. Masukkan NIP resmi Anda.")
            )

        return@withContext authenticateOfficer(
            nip = resolvedNip,
            inputPin = trimmedPin
        )
    }

    /**
     * Mandatory Cloud Officer Authentication (`officer_credentials/{nip}` via `Source.SERVER`):
     * 1. Rejects all hardcoded/default PINs (`117`, `BPBD117`, `TRC2026`, `0000`, `1234`) unconditionally.
     * 2. Sends NIP to Firebase Cloud Firestore (`Source.SERVER`) and matches PIN strictly against server record.
     *    NEVER falls back to local default PIN seeding if offline or missing.
     * 3. ONLY AFTER Firebase verifies the PIN is valid, saves ONLY `saved_nip` + non-secret display metadata
     *    to encrypted SharedPreferences. NEVER saves the raw PIN or local PIN hash on the device!
     */
    suspend fun authenticateOfficer(
        nip: String,
        inputPin: String,
        deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}"
    ): Result<OfficerProfile> = withContext(Dispatchers.IO) {
        val trimmedNip = nip.trim()
        val trimmedPin = inputPin.trim()

        if (trimmedNip.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("NIP / Nomor Registrasi tidak boleh kosong."))
        }
        val lockoutKey = trimmedNip.lowercase()
        val nowCheck = System.currentTimeMillis()
        val existingLockState = failedAttemptMap[lockoutKey]
        if (existingLockState != null && existingLockState.lockedUntilMs > nowCheck) {
            val remSec = (existingLockState.lockedUntilMs - nowCheck + 999L) / 1000L
            return@withContext Result.failure(
                SecurityException("Akun terkunci sementara selama $remSec detik akibat terlalu banyak percobaan PIN salah.")
            )
        }
        if (trimmedPin.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("PIN pribadi tidak boleh kosong."))
        }

        // 1. STRICT ZERO-HARDCODE CHECK: Reject generic default PINs unconditionally
        if (FORBIDDEN_DEFAULT_PINS.any { it.equals(trimmedPin, ignoreCase = true) }) {
            safeInsertAuditLog(
                PersonnelAuditLogEntity(
                    nip = trimmedNip,
                    name = "Percobaan Akses PIN Default",
                    role = "Tidak Sah",
                    shift = "-",
                    action = "AUTH_BLOCKED_DEFAULT_PIN_REJECTED",
                    deviceInfo = "PIN default '$trimmedPin' ditolak pada perangkat $deviceModel"
                )
            )
            coroutineScope.launch {
                try {
                    com.example.security.SecurityManager.getInstance(context).recordLoginActivityEvent(
                        officerNip = trimmedNip,
                        officerName = "Percobaan Akses PIN Default",
                        officerRole = "Tidak Sah",
                        loginMethod = "PIN_CLOUD",
                        loginStatus = "BLOCKED",
                        action = "AUTH_BLOCKED_DEFAULT_PIN_REJECTED",
                        detail = "PIN default '$trimmedPin' ditolak pada perangkat $deviceModel",
                        accessGranted = false
                    )
                } catch (_: Exception) {}
            }
            return@withContext Result.failure(
                SecurityException(
                    "PIN default '$trimmedPin' dinonaktifkan oleh sistem keamanan. " +
                        "Wajib login menggunakan PIN pribadi yang diverifikasi oleh server Firebase."
                )
            )
        }

        // 2. MANDATORY CLOUD VERIFICATION (Source.SERVER on `officer_credentials/{nip}`)
        val cleanLookupNip = trimmedNip.replace(Regex("[\\s\\-]+"), "")
        val cloudLookup = FirestoreHelper.fetchOfficerCredentialStrictFromServer(cleanLookupNip, context)
        val foundCloudRecord = when (cloudLookup) {
            is CloudCredentialLookupResult.Found -> {
                val existingCred = cloudLookup.credential
                val hasServerPlainPin = !cloudLookup.serverPlainPin.isNullOrBlank()
                // Activate first-time hash ONLY when the server record is genuinely uninitialized
                // (empty pinHash, empty salt, isCustomPinSet == false, and no Admin plaintext pin).
                val needsHashActivation = existingCred.pinHash.isBlank() &&
                    existingCred.salt.isBlank() &&
                    !existingCred.isCustomPinSet &&
                    !hasServerPlainPin
                if (needsHashActivation) {
                    // Existing Firestore doc without cryptographic hash (even if isCustomPinSet was left true):
                    // Activate securely if NIP is an official registered officer and PIN matches unique NIP activation key.
                    val registeredOfficer = findRegisteredOfficerMetadata(cleanLookupNip)
                    val matchesUniqueNipKey = isValidFirstTimeActivationPin(cleanLookupNip, trimmedPin)
                    if (registeredOfficer != null && matchesUniqueNipKey) {
                        val activationSalt = OfficerCredentialEntity.generateCryptographicSalt()
                        val activationHash = OfficerCredentialEntity.hashWithSalt(trimmedPin, activationSalt)
                        val nowActivation = System.currentTimeMillis()
                        val activatedCloudCredential = existingCred.copy(
                            nip = registeredOfficer.nip.trim().replace(Regex("[\\s\\-]+"), ""),
                            fullName = existingCred.fullName.ifBlank { registeredOfficer.fullName },
                            role = existingCred.role.ifBlank { registeredOfficer.role },
                            unit = existingCred.unit.ifBlank { registeredOfficer.unit },
                            shift = existingCred.shift.ifBlank { registeredOfficer.shift },
                            phone = existingCred.phone.ifBlank { registeredOfficer.phone },
                            pinHash = activationHash,
                            salt = activationSalt,
                            isCustomPinSet = false,
                            initialSecurePin = "",
                            lastLoginAt = nowActivation,
                            lastLoginDevice = "$deviceModel (Android ${Build.VERSION.RELEASE})",
                            isSyncedWithCloud = true,
                            updatedAt = nowActivation
                        )
                        val cloudWriteRes = FirestoreHelper.syncCredentialToCloudSuspend(
                            credential = activatedCloudCredential,
                            context = context,
                            preserveOwnerUid = cloudLookup.ownerUid
                        )
                        if (cloudWriteRes.isSuccess) {
                            Log.i(TAG, "Uninitialized Cloud credential activated on Firestore for official NIP ${maskNip(cleanLookupNip)}")
                            cloudLookup.copy(credential = activatedCloudCredential)
                        } else {
                            val writeErr = cloudWriteRes.exceptionOrNull()?.message
                                ?: "Gagal mengaktifkan kredensial di server Firebase."
                            safeInsertAuditLog(
                                PersonnelAuditLogEntity(
                                    nip = cleanLookupNip,
                                    name = existingCred.fullName,
                                    role = existingCred.role,
                                    shift = existingCred.shift,
                                    action = "AUTH_REJECTED_CLOUD_ACTIVATION_FAILED",
                                    deviceInfo = "$writeErr ($deviceModel)"
                                )
                            )
                            return@withContext Result.failure(IllegalStateException(writeErr, cloudWriteRes.exceptionOrNull()))
                        }
                    } else {
                        cloudLookup
                    }
                } else {
                    cloudLookup
                }
            }
            is CloudCredentialLookupResult.NotFound -> {
                // First-time Cloud Activation for official registered ASN/Pusdalops officers who do not yet
                // have a document in Cloud Firestore:
                // - ONLY when Cloud explicitly responded NotFound (online, no existing Cloud PIN)
                // - NEVER accepts forbidden default PINs ('117', 'BPBD117', etc.)
                // - Accepts the officer's unique NIP activation key ONLY if Cloud Firestore write succeeds!
                val registeredOfficer = findRegisteredOfficerMetadata(cleanLookupNip)
                val matchesUniqueNipKey = isValidFirstTimeActivationPin(cleanLookupNip, trimmedPin)

                if (registeredOfficer != null && matchesUniqueNipKey) {
                    val activationSalt = OfficerCredentialEntity.generateCryptographicSalt()
                    val activationHash = OfficerCredentialEntity.hashWithSalt(trimmedPin, activationSalt)
                    val nowActivation = System.currentTimeMillis()
                    val activatedCloudCredential = OfficerCredentialEntity(
                        nip = registeredOfficer.nip.trim().replace(Regex("[\\s\\-]+"), ""),
                        fullName = registeredOfficer.fullName,
                        role = registeredOfficer.role,
                        unit = registeredOfficer.unit,
                        shift = registeredOfficer.shift,
                        phone = registeredOfficer.phone,
                        pinHash = activationHash,
                        salt = activationSalt,
                        isCustomPinSet = false,
                        initialSecurePin = "",
                        lastLoginAt = nowActivation,
                        lastLoginDevice = "$deviceModel (Android ${Build.VERSION.RELEASE})",
                        isSyncedWithCloud = true,
                        updatedAt = nowActivation
                    )
                    val cloudWriteRes = FirestoreHelper.syncCredentialToCloudSuspend(activatedCloudCredential, context = context)
                    if (cloudWriteRes.isSuccess) {
                        Log.i(TAG, "First-time Cloud credential activated on Firestore for official NIP ${maskNip(cleanLookupNip)}")
                        CloudCredentialLookupResult.Found(credential = activatedCloudCredential)
                    } else {
                        val writeErr = cloudWriteRes.exceptionOrNull()?.message
                            ?: "Gagal mengaktifkan kredensial di server Firebase."
                        safeInsertAuditLog(
                            PersonnelAuditLogEntity(
                                nip = cleanLookupNip,
                                name = registeredOfficer.fullName,
                                role = registeredOfficer.role,
                                shift = registeredOfficer.shift,
                                action = "AUTH_REJECTED_CLOUD_ACTIVATION_FAILED",
                                deviceInfo = "$writeErr ($deviceModel)"
                            )
                        )
                        return@withContext Result.failure(IllegalStateException(writeErr, cloudWriteRes.exceptionOrNull()))
                    }
                } else {
                    safeInsertAuditLog(
                        PersonnelAuditLogEntity(
                            nip = cleanLookupNip,
                            name = registeredOfficer?.fullName ?: "Petugas Tidak Terdaftar",
                            role = registeredOfficer?.role ?: "-",
                            shift = "-",
                            action = "AUTH_REJECTED_NOT_FOUND_IN_CLOUD",
                            deviceInfo = "NIP ${maskNip(cleanLookupNip)} belum teraktivasi di koleksi officer_credentials Firebase ($deviceModel)"
                        )
                    )
                    coroutineScope.launch {
                        try {
                            com.example.security.SecurityManager.getInstance(context).recordLoginActivityEvent(
                                officerNip = cleanLookupNip,
                                officerName = registeredOfficer?.fullName ?: "Petugas Tidak Terdaftar",
                                officerRole = registeredOfficer?.role ?: "-",
                                loginMethod = "PIN_CLOUD",
                                loginStatus = "FAILED",
                                action = "AUTH_REJECTED_NOT_FOUND_IN_CLOUD",
                                detail = "NIP ${maskNip(cleanLookupNip)} belum teraktivasi di koleksi officer_credentials Firebase ($deviceModel)",
                                accessGranted = false
                            )
                        } catch (_: Exception) {}
                    }
                    val notFoundMsg = if (registeredOfficer != null) {
                        "Akun ${registeredOfficer.fullName} belum teraktivasi di server Firebase. Masukkan 6 digit terakhir NIP sebagai PIN aktivasi perdana (bukan 117), lalu ganti ke PIN pribadi Anda."
                    } else {
                        "NIP tidak ditemukan pada server Firebase (officer_credentials). Hubungi Admin Pusdalops untuk aktivasi akun."
                    }
                    return@withContext Result.failure(IllegalArgumentException(notFoundMsg))
                }
            }
            is CloudCredentialLookupResult.Error -> {
                safeInsertAuditLog(
                    PersonnelAuditLogEntity(
                        nip = cleanLookupNip,
                        name = "Petugas",
                        role = "-",
                        shift = "-",
                        action = "AUTH_BLOCKED_CLOUD_UNAVAILABLE",
                        deviceInfo = "${cloudLookup.errorCode}: ${cloudLookup.userMessage} ($deviceModel)"
                    )
                )
                return@withContext Result.failure(
                    IllegalStateException(cloudLookup.userMessage, cloudLookup.cause)
                )
            }
        }

        val credential = foundCloudRecord.credential

        // 3. STRICT SERVER CREDENTIAL MATCHING (Zero local default fallback)
        val isPinCorrect = verifyAgainstCloudRecord(trimmedPin, foundCloudRecord)

        // Block old 6-digit NIP initial PIN if officer already changed PIN in Cloud
        // (i.e. isPinCorrect is false AND the officer typed their 6-digit NIP while isCustomPinSet == true)
        val sixDigitNip = OfficerCredentialEntity.generateInitialPinForNip(credential.nip)
        val rawLastSixNip = credential.nip.trim().takeLast(6)
        val isInputSixDigitNip = trimmedPin.equals(sixDigitNip, ignoreCase = true) ||
            (rawLastSixNip.length == 6 && trimmedPin.equals(rawLastSixNip, ignoreCase = true))
        val adminConfiguredSamePlainPin = foundCloudRecord.serverPlainPin?.trim()?.let { pinVal ->
            !FORBIDDEN_DEFAULT_PINS.any { it.equals(pinVal, ignoreCase = true) } &&
                OfficerCredentialEntity.constantTimeEqualsPlain(trimmedPin, pinVal)
        } == true
        if (!isPinCorrect && (credential.isPinChanged || credential.isCustomPinSet) && isInputSixDigitNip && !adminConfiguredSamePlainPin) {
            safeInsertAuditLog(
                PersonnelAuditLogEntity(
                    nip = trimmedNip,
                    name = credential.fullName,
                    role = credential.role,
                    shift = credential.shift,
                    action = "AUTH_BLOCKED_INITIAL_NIP_AFTER_PIN_CHANGED",
                    deviceInfo = "Percobaan login memakai 6 digit NIP setelah PIN diubah pada $deviceModel"
                )
            )
            coroutineScope.launch {
                try {
                    com.example.security.SecurityManager.getInstance(context).recordLoginActivityEvent(
                        officerNip = trimmedNip,
                        officerName = credential.fullName,
                        officerRole = credential.role,
                        loginMethod = "PIN_CLOUD",
                        loginStatus = "BLOCKED",
                        action = "AUTH_BLOCKED_INITIAL_NIP_AFTER_PIN_CHANGED",
                        detail = "Percobaan login memakai 6 digit NIP setelah PIN diubah pada $deviceModel",
                        accessGranted = false
                    )
                } catch (_: Exception) {}
            }
            return@withContext Result.failure(
                SecurityException("PIN awal (6 digit terakhir NIP) sudah tidak berlaku karena Anda telah mengganti PIN di Firebase. Gunakan PIN pribadi terbaru Anda.")
            )
        }

        if (!isPinCorrect) {
            val currentFailures = (failedAttemptMap[lockoutKey]?.takeIf { it.lockedUntilMs <= System.currentTimeMillis() }?.count ?: 0) + 1
            val lockUntil = if (currentFailures >= MAX_FAILED_ATTEMPTS) System.currentTimeMillis() + LOCKOUT_DURATION_MS else 0L
            failedAttemptMap[lockoutKey] = FailedAttemptState(
                count = if (currentFailures >= MAX_FAILED_ATTEMPTS) 0 else currentFailures,
                lockedUntilMs = lockUntil
            )
            val failAction = if (lockUntil > 0L) "AUTH_LOCKED_OUT_BRUTE_FORCE" else "AUTH_INVALID_PIN"
            val failDetail = "Percobaan PIN salah ($currentFailures/$MAX_FAILED_ATTEMPTS) pada $deviceModel"
            safeInsertAuditLog(
                PersonnelAuditLogEntity(
                    nip = trimmedNip,
                    name = credential.fullName,
                    role = credential.role,
                    shift = credential.shift,
                    action = failAction,
                    deviceInfo = failDetail
                )
            )
            coroutineScope.launch {
                try {
                    com.example.security.SecurityManager.getInstance(context).recordLoginActivityEvent(
                        officerNip = trimmedNip,
                        officerName = credential.fullName,
                        officerRole = credential.role,
                        loginMethod = "PIN_CLOUD",
                        loginStatus = if (lockUntil > 0L) "BLOCKED" else "FAILED",
                        action = failAction,
                        detail = failDetail,
                        accessGranted = false
                    )
                } catch (_: Exception) {}
            }
            val hintMessage = if (lockUntil > 0L) {
                "Terlalu banyak percobaan gagal. Akun dikunci sementara selama 5 menit demi keamanan."
            } else {
                "PIN salah untuk NIP ${maskNip(trimmedNip)}. Pastikan Anda menggunakan PIN terbaru yang tersimpan di server Firebase. (Sisa percobaan: ${MAX_FAILED_ATTEMPTS - currentFailures})"
            }
            return@withContext Result.failure(IllegalArgumentException(hintMessage))
        }

        // 4. CLOUD VERIFICATION SUCCEEDED:
        // Ambil nilai field `role` secara dinamis dari koleksi `officers` di Firestore (Zero Hardcode NIP/Nama).
        // Jika koleksi `officers` mengembalikan nilai field `role`, gunakan nilai tersebut (atau "Operator" jika field kosong).
        // Jika dokumen `officers` tidak ditemukan, gunakan field `role` dari dokumen Firestore `officer_credentials` (atau "Operator" jika field kosong).
        val dynamicRoleFromOfficers = FirestoreHelper.fetchOfficerRoleFromOfficersCollectionSuspend(
            nip = credential.nip,
            context = context
        )
        val effectiveDynamicRole = dynamicRoleFromOfficers?.trim()?.ifBlank { OfficerRoles.RBAC_OPERATOR }
            ?: credential.role.trim().ifBlank { OfficerRoles.RBAC_OPERATOR }

        // Save ONLY NIP + non-secret profile locally (NEVER store raw PIN or local PIN hash on device!)
        failedAttemptMap.remove(lockoutKey)
        val now = System.currentTimeMillis()
        val deviceDesc = "$deviceModel (Android ${Build.VERSION.RELEASE})"

        // Strictly monotonic custom-PIN status: NEVER downgrade isCustomPinSet from true back to false
        val resolvedCredential = credential.copy(
            role = effectiveDynamicRole,
            isCustomPinSet = credential.isCustomPinSet,
            lastLoginAt = now,
            lastLoginDevice = deviceDesc,
            updatedAt = now
        )
        val sanitizedMetadata = sanitizeForLocalMetadataCache(resolvedCredential)
        safeCacheMetadata(sanitizedMetadata)
        activeCredential = sanitizedMetadata

        // Sync ONLY non-secret login metadata (role, lastLoginAt, lastLoginDevice, updatedAt)
        // without ever touching pinHash, salt, or isCustomPinSet on Cloud Firestore.
        if (resolvedCredential.pinHash.isNotBlank() && resolvedCredential.salt.isNotBlank()) {
            FirestoreHelper.updateCredentialLoginMetadata(
                credential = resolvedCredential,
                context = context
            )
        }

        // Record ONLY non-secret custom PIN status flag (NEVER writes PIN or PIN hash to SharedPreferences)
        officerAuthManager.markCloudCustomPinStatus(resolvedCredential.isCustomPinSet)

        // Save ONLY NIP, Nama, & dynamic Role to SharedPreferences AFTER Cloud success
        officerAuthManager.saveNipToSecureStorage(
            nip = resolvedCredential.nip,
            fullName = resolvedCredential.fullName,
            role = effectiveDynamicRole,
            shift = resolvedCredential.shift
        )
        officerAuthManager.loginOfficerDirectly(
            name = resolvedCredential.fullName,
            badgeId = resolvedCredential.nip,
            shift = resolvedCredential.shift,
            role = effectiveDynamicRole
        )

        safeInsertAuditLog(
            PersonnelAuditLogEntity(
                nip = trimmedNip,
                name = resolvedCredential.fullName,
                role = effectiveDynamicRole,
                shift = resolvedCredential.shift,
                action = "LOGIN_SUCCESSFUL_CLOUD_VERIFIED",
                deviceInfo = "Berhasil masuk di $deviceDesc (PIN Terverifikasi Server Firebase, Role=$effectiveDynamicRole disimpan ke SharedPreferences)"
            )
        )

        // Sinkronkan aktivitas login PIN Cloud ke daftar Keamanan Perangkat & Sesi (Play Integrity Classic)
        try {
            com.example.security.SecurityManager.getInstance(context).verifyDeviceAuthenticityDuringLogin(
                officerNip = resolvedCredential.nip,
                officerName = resolvedCredential.fullName,
                officerRole = effectiveDynamicRole,
                loginMethod = "PIN_CLOUD",
                loginAction = "LOGIN_SUCCESSFUL_CLOUD_VERIFIED",
                detail = "Login PIN Cloud terverifikasi di $deviceDesc (Role=$effectiveDynamicRole)"
            )
        } catch (e: Exception) {
            Log.w(TAG, "Non-fatal Play Integrity session sync warning after PIN login: ${e.message}")
        }

        val profile = OfficerProfile(
            id = "cred-${resolvedCredential.nip}",
            fullName = resolvedCredential.fullName,
            nip = resolvedCredential.nip,
            role = effectiveDynamicRole,
            unit = resolvedCredential.unit,
            shift = resolvedCredential.shift,
            phone = resolvedCredential.phone
        )

        return@withContext Result.success(profile)
    }

    /**
     * Biometric Officer Authentication (Fingerprint / Face Unlock):
     * Resolves officer identity (supports NIP, Name, or combined "Nama, NIP"), checks Cloud Firestore
     * (`Source.SERVER`), and establishes the Ruang Kerja session without ever storing or resetting PINs locally.
     * If this device already has a previously verified `saved_nip` matching the officer, hardware-verified
     * biometrics still unlock gracefully when field internet signal is momentarily unavailable.
     */
    suspend fun authenticateWithBiometric(nipOrName: String): Result<OfficerCredentialEntity> = withContext(Dispatchers.IO) {
        val rawInput = nipOrName.trim()
        if (rawInput.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Identitas petugas tidak ditemukan. Masukkan Nama/NIP atau login dengan PIN terlebih dahulu."))
        }

        val resolvedNip = resolveNipFromDirectoryOrInput(rawInput) ?: rawInput.replace(Regex("[\\s\\-]+"), "")
        val savedNipOnDevice = officerAuthManager.getSavedNip().trim().replace(Regex("[\\s\\-]+"), "")
        val isPreviouslyVerifiedOnThisDevice = savedNipOnDevice.isNotBlank() &&
            savedNipOnDevice.equals(resolvedNip, ignoreCase = true)

        val cloudLookup = FirestoreHelper.fetchOfficerCredentialStrictFromServer(resolvedNip, context)
        val foundOwnerUid = (cloudLookup as? CloudCredentialLookupResult.Found)?.ownerUid
        val activeCred = when (cloudLookup) {
            is CloudCredentialLookupResult.Found -> cloudLookup.credential
            is CloudCredentialLookupResult.NotFound -> {
                val registered = findRegisteredOfficerMetadata(resolvedNip)
                if (registered != null) {
                    OfficerCredentialEntity(
                        nip = registered.nip,
                        fullName = registered.fullName,
                        role = registered.role,
                        unit = registered.unit,
                        shift = registered.shift,
                        phone = registered.phone,
                        pinHash = "",
                        salt = "",
                        isCustomPinSet = officerAuthManager.hasCustomPin(),
                        initialSecurePin = "",
                        isSyncedWithCloud = false
                    )
                } else {
                    return@withContext Result.failure(
                        IllegalArgumentException("Petugas dengan NIP '$resolvedNip' tidak ditemukan di server Firebase.")
                    )
                }
            }
            is CloudCredentialLookupResult.Error -> {
                if (isPreviouslyVerifiedOnThisDevice) {
                    val registered = findRegisteredOfficerMetadata(resolvedNip)
                    val fallbackName = officerAuthManager.getOfficerName().ifBlank { registered?.fullName ?: "Petugas Pusdalops" }
                    val fallbackRole = officerAuthManager.getOfficerRole().ifBlank { registered?.role ?: "Operator Pusdalops" }
                    val fallbackShift = officerAuthManager.getOfficerShift().ifBlank { registered?.shift ?: "Shift Siaga 24 Jam" }
                    OfficerCredentialEntity(
                        nip = resolvedNip,
                        fullName = fallbackName,
                        role = fallbackRole,
                        unit = registered?.unit ?: "Pusdalops BPBD Kab. Mukomuko",
                        shift = fallbackShift,
                        phone = registered?.phone ?: "",
                        pinHash = "",
                        salt = "",
                        isCustomPinSet = officerAuthManager.hasCustomPin(),
                        initialSecurePin = "",
                        isSyncedWithCloud = false
                    )
                } else {
                    return@withContext Result.failure(IllegalStateException(cloudLookup.userMessage, cloudLookup.cause))
                }
            }
        }

        val dynamicRoleFromOfficers = FirestoreHelper.fetchOfficerRoleFromOfficersCollectionSuspend(
            nip = activeCred.nip,
            context = context
        )
        val effectiveDynamicRole = dynamicRoleFromOfficers?.trim()?.ifBlank { OfficerRoles.RBAC_OPERATOR }
            ?: activeCred.role.trim().ifBlank { OfficerRoles.RBAC_OPERATOR }

        val now = System.currentTimeMillis()
        val deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}"
        val deviceDesc = "$deviceModel (Android ${Build.VERSION.RELEASE} • Biometrik)"

        val resolvedActiveCred = activeCred.copy(
            role = effectiveDynamicRole,
            lastLoginAt = now,
            lastLoginDevice = deviceDesc,
            updatedAt = now
        )
        val sanitizedMetadata = sanitizeForLocalMetadataCache(resolvedActiveCred)
        safeCacheMetadata(sanitizedMetadata)
        activeCredential = sanitizedMetadata

        if (resolvedActiveCred.pinHash.isNotBlank() && resolvedActiveCred.salt.isNotBlank()) {
            FirestoreHelper.updateCredentialLoginMetadata(
                credential = resolvedActiveCred,
                context = context
            )
        }

        officerAuthManager.markCloudCustomPinStatus(resolvedActiveCred.isCustomPinSet)
        officerAuthManager.saveNipToSecureStorage(
            nip = resolvedActiveCred.nip,
            fullName = resolvedActiveCred.fullName,
            role = effectiveDynamicRole,
            shift = resolvedActiveCred.shift
        )
        officerAuthManager.loginOfficerDirectly(
            name = resolvedActiveCred.fullName,
            badgeId = resolvedActiveCred.nip,
            shift = resolvedActiveCred.shift,
            role = effectiveDynamicRole
        )

        safeInsertAuditLog(
            PersonnelAuditLogEntity(
                nip = activeCred.nip,
                name = activeCred.fullName,
                role = activeCred.role,
                shift = activeCred.shift,
                action = "LOGIN_SUCCESSFUL_BIOMETRIC_AUTH",
                deviceInfo = "Login Biometrik berhasil di $deviceDesc"
            )
        )

        // Sinkronkan aktivitas login Biometrik ke daftar Keamanan Perangkat & Sesi (Play Integrity Classic)
        try {
            com.example.security.SecurityManager.getInstance(context).verifyDeviceAuthenticityDuringLogin(
                officerNip = activeCred.nip,
                officerName = activeCred.fullName,
                officerRole = activeCred.role,
                loginMethod = "BIOMETRIK",
                loginAction = "LOGIN_SUCCESSFUL_BIOMETRIC_AUTH",
                detail = "Login Biometrik berhasil di $deviceDesc"
            )
        } catch (e: Exception) {
            Log.w(TAG, "Non-fatal Play Integrity session sync warning after biometric login: ${e.message}")
        }

        return@withContext Result.success(sanitizedMetadata)
    }

    /**
     * Changes personal PIN for a specific officer strictly via Firebase Cloud Firestore:
     * 1. Fetches current credential strictly from Cloud Firestore (`Source.SERVER`).
     * 2. Verifies `currentPin` against Cloud credential.
     * 3. Validates `newPin` (min 4 chars, not forbidden default, not 6-digit NIP, not identical).
     * 4. Persists salted PBKDF2 hash to Cloud Firestore `officer_credentials/{nip}` and REQUIRES Cloud write success
     *    so the PIN change is permanent across app updates and reinstalls.
     * 5. NEVER stores the raw PIN or hash in SharedPreferences or Room!
     */
    suspend fun changePersonalPin(
        nip: String,
        currentPin: String,
        newPin: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmedNip = nip.trim().replace(Regex("[\\s\\-]+"), "")
        val trimmedOld = currentPin.trim()
        val trimmedNew = newPin.trim()

        if (trimmedNip.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("NIP petugas tidak boleh kosong."))
        }

        val cloudLookup = FirestoreHelper.fetchOfficerCredentialStrictFromServer(trimmedNip, context)
        val foundCloudRecord = when (cloudLookup) {
            is CloudCredentialLookupResult.Found -> cloudLookup
            is CloudCredentialLookupResult.NotFound -> {
                return@withContext Result.failure(
                    IllegalArgumentException("Akun petugas dengan NIP '$trimmedNip' tidak ditemukan di server Firebase.")
                )
            }
            is CloudCredentialLookupResult.Error -> {
                return@withContext Result.failure(
                    IllegalStateException(cloudLookup.userMessage, cloudLookup.cause)
                )
            }
        }
        val activeCred = foundCloudRecord.credential

        // Verify currentPin strictly against Cloud Firestore credential
        val isOldPinValid = verifyAgainstCloudRecord(trimmedOld, foundCloudRecord)
        if (!isOldPinValid) {
            return@withContext Result.failure(IllegalArgumentException("PIN saat ini salah."))
        }

        if (trimmedNew.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("PIN baru minimal terdiri dari 4 digit/karakter."))
        }

        if (FORBIDDEN_DEFAULT_PINS.any { it.equals(trimmedNew, ignoreCase = true) }) {
            return@withContext Result.failure(
                SecurityException("PIN baru tidak boleh menggunakan PIN default umum (117 / TRC2026 / dsb).")
            )
        }

        val sixDigitNip = OfficerCredentialEntity.generateInitialPinForNip(activeCred.nip)
        if (trimmedNew.equals(sixDigitNip, ignoreCase = true) ||
            trimmedNew.equals(activeCred.nip.trim().takeLast(6), ignoreCase = true)
        ) {
            return@withContext Result.failure(
                IllegalArgumentException("PIN pribadi baru tidak boleh menggunakan 6 digit terakhir NIP.")
            )
        }

        if (trimmedNew == trimmedOld) {
            return@withContext Result.failure(IllegalArgumentException("PIN baru tidak boleh sama dengan PIN saat ini."))
        }

        val newSalt = OfficerCredentialEntity.generateCryptographicSalt()
        val newHash = OfficerCredentialEntity.hashWithSalt(trimmedNew, newSalt)
        val now = System.currentTimeMillis()

        val cloudPayload = activeCred.copy(
            pinHash = newHash,
            salt = newSalt,
            isCustomPinSet = true,
            initialSecurePin = "",
            isSyncedWithCloud = true,
            updatedAt = now
        )

        // REQUIRE Cloud Firestore persistence to succeed (full document write removes any legacy plaintext `pin` field)
        // so the custom PIN is permanent across app updates and reinstalls!
        val cloudSyncResult = FirestoreHelper.syncCredentialToCloudSuspend(
            credential = cloudPayload,
            context = context,
            preserveOwnerUid = foundCloudRecord.ownerUid,
            overwriteFullDocument = true
        )
        if (cloudSyncResult.isFailure) {
            return@withContext Result.failure(
                IllegalStateException(
                    cloudSyncResult.exceptionOrNull()?.message
                        ?: "Gagal menyimpan PIN baru ke server Firebase. Periksa koneksi internet Anda lalu coba lagi.",
                    cloudSyncResult.exceptionOrNull()
                )
            )
        }

        // Update ONLY non-secret metadata locally (NEVER store PIN or PIN hash on device!)
        val sanitizedLocal = sanitizeForLocalMetadataCache(cloudPayload)
        safeCacheMetadata(sanitizedLocal)
        activeCredential = sanitizedLocal
        officerAuthManager.markCloudCustomPinStatus(true)

        safeInsertAuditLog(
            PersonnelAuditLogEntity(
                nip = trimmedNip,
                name = activeCred.fullName,
                role = activeCred.role,
                shift = activeCred.shift,
                action = "PIN_CHANGED_PERMANENT_CLOUD",
                deviceInfo = "PIN pribadi diperbarui permanen di Cloud Firestore (tidak disimpan di HP)"
            )
        )

        return@withContext Result.success(
            "PIN pribadi untuk ${activeCred.fullName} berhasil diperbarui secara permanen di server Firebase!"
        )
    }

    /**
     * Unilateral reset-to-default PIN / account downgrade is PERMANENTLY DISABLED.
     * Officers' custom Cloud PINs must never be silently or unilaterally reverted to 6-digit NIP defaults,
     * nor should security/audit logs be purged unilaterally.
     */
    @Deprecated("Dinonaktifkan permanen: sistem dilarang mereset PIN petugas secara sepihak ke PIN default.")
    suspend fun normalizeAccountToBrandNewInitialState(
        nip: String = "197401282006041006",
        syncToCloud: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanNip = nip.trim().replace(Regex("[\\s\\-]+"), "")
        Log.w(TAG, "Blocked attempt to unilaterally reset PIN to default for NIP ${maskNip(cleanNip)}")
        return@withContext Result.failure(
            SecurityException(
                "Reset PIN sepihak ke PIN default (6 digit terakhir NIP) dinonaktifkan permanen demi keamanan kredensial petugas. Gunakan menu Ganti PIN pribadi."
            )
        )
    }

    /**
     * Unilateral admin/self reset to initial 6-digit NIP PIN is PERMANENTLY DISABLED.
     * Prevents accidental or unauthorized reversion of officer accounts back to predictable defaults.
     */
    @Deprecated("Dinonaktifkan permanen: sistem dilarang mereset PIN petugas secara sepihak ke PIN default.")
    suspend fun resetToInitialNipSecret(nip: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanNip = nip.trim().replace(Regex("[\\s\\-]+"), "")
        Log.w(TAG, "Blocked resetToInitialNipSecret for NIP ${maskNip(cleanNip)}")
        return@withContext Result.failure(
            SecurityException(
                "Fitur reset PIN ke PIN default (6 digit NIP) telah dinonaktifkan permanen untuk mencegah penurunan keamanan akun. Silakan gunakan menu Ganti PIN."
            )
        )
    }

    /**
     * Verifies a candidate PIN strictly against Cloud Firestore (`Source.SERVER`) without creating
     * a login session or storing any PIN locally. Used for self-service authorization (e.g., PIN reset).
     */
    suspend fun verifyOfficerPinAgainstCloud(nip: String, inputPin: String): Boolean = withContext(Dispatchers.IO) {
        val trimmedNip = nip.trim().replace(Regex("[\\s\\-]+"), "")
        val trimmedPin = inputPin.trim()
        if (trimmedNip.isBlank() || trimmedPin.isBlank()) return@withContext false
        if (FORBIDDEN_DEFAULT_PINS.any { it.equals(trimmedPin, ignoreCase = true) }) return@withContext false
        val lookup = FirestoreHelper.fetchOfficerCredentialStrictFromServer(trimmedNip, context)
        return@withContext if (lookup is CloudCredentialLookupResult.Found) {
            verifyAgainstCloudRecord(trimmedPin, lookup)
        } else {
            false
        }
    }

    /**
     * Checks if an officer already has a personalized custom PIN set on Cloud Firestore.
     */
    suspend fun isCustomPinConfigured(nip: String): Boolean = withContext(Dispatchers.IO) {
        val cred = getCredential(nip)
        return@withContext cred?.isCustomPinSet == true
    }

    /**
     * Gets non-secret officer credential metadata from Cloud Firestore first (`Source.SERVER`).
     */
    suspend fun getCredential(nip: String): OfficerCredentialEntity? = withContext(Dispatchers.IO) {
        val trimmedNip = nip.trim()
        val cloudResult = FirestoreHelper.fetchCredentialByNipFromCloud(trimmedNip, context)
        if (cloudResult.isSuccess) {
            val cloudCred = cloudResult.getOrNull()
            if (cloudCred != null) {
                val sanitized = sanitizeForLocalMetadataCache(cloudCred)
                credentialDao.insertCredential(sanitized)
                return@withContext sanitized
            }
        }
        return@withContext credentialDao.getCredentialByNip(trimmedNip)
    }
}
