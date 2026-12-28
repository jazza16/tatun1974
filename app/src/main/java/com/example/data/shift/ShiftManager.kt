package com.example.data.shift

import android.content.Context
import com.example.data.local.OfficerAuthManager
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * Manajer logika bisnis offline-first untuk modul Manajemen Shift Petugas Pusdalops
 * dan Checklist Kesiapan Harian BPBD Kabupaten Mukomuko.
 */
class ShiftManager(
    private val dao: ShiftDao,
    @Suppress("unused") private val firestore: FirebaseFirestore?,
    private val appContext: Context,
    private val dispatchSideEffects: Boolean = true
) {
    private val safeAppContext: Context = appContext.applicationContext ?: appContext

    /**
     * Memulai shift baru. Gagal jika masih ada shift berstatus `AKTIF`.
     * `jamMulai` dan `jamSelesai` dihitung otomatis berdasarkan zona waktu WIB (`Asia/Jakarta`):
     * - PAGI: 07:00 - 15:00 (hari yang sama)
     * - SIANG: 15:00 - 23:00 (hari yang sama)
     * - MALAM: 23:00 - 07:00 (melewati tengah malam -> selesai hari berikutnya)
     */
    suspend fun mulaiShift(
        shiftType: String,
        tanggal: Long,
        petugasNip: String,
        petugasName: String,
        petugasRole: String,
        catatanShift: String? = null
    ): Result<PUSShiftsEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val active = dao.getActiveShift()
            if (active != null) {
                throw IllegalStateException("Masih ada shift aktif — selesaikan serah terima dulu")
            }

            val normalizedType = shiftType.trim().uppercase(Locale.ROOT)
            require(normalizedType in VALID_SHIFT_TYPES) {
                "Jenis shift tidak valid: $shiftType. Pilihan valid: ${VALID_SHIFT_TYPES.joinToString()}"
            }

            val cleanNip = petugasNip.trim()
            val cleanName = petugasName.trim()
            require(cleanNip.isNotEmpty() && cleanName.isNotEmpty()) {
                "NIP dan nama petugas wajib diisi."
            }
            val cleanCatatan = catatanShift?.trim()?.takeIf { it.isNotEmpty() }

            val (midnightTanggal, jamMulai, jamSelesai) = computeShiftWindow(normalizedType, tanggal)
            val endOfDay = midnightTanggal + 24L * 60L * 60L * 1000L
            val existingScheduled = dao.getShiftsByDayFlow(midnightTanggal, endOfDay).first()
                .firstOrNull {
                    it.shiftType.equals(normalizedType, ignoreCase = true) &&
                        it.status == ShiftStatus.TERJADWAL
                }

            val now = System.currentTimeMillis()
            val entity = if (existingScheduled != null) {
                existingScheduled.copy(
                    jamMulai = jamMulai,
                    jamSelesai = jamSelesai,
                    petugasNip = cleanNip,
                    petugasName = cleanName,
                    petugasRole = petugasRole.trim().ifEmpty { "Operator" },
                    status = ShiftStatus.AKTIF,
                    catatanShift = cleanCatatan ?: existingScheduled.catatanShift,
                    timestamp = now,
                    syncStatus = SYNC_PENDING_RELAY
                )
            } else {
                PUSShiftsEntity(
                    shiftId = UUID.randomUUID().toString(),
                    shiftType = normalizedType,
                    tanggal = midnightTanggal,
                    jamMulai = jamMulai,
                    jamSelesai = jamSelesai,
                    petugasNip = cleanNip,
                    petugasName = cleanName,
                    petugasRole = petugasRole.trim().ifEmpty { "Operator" },
                    status = ShiftStatus.AKTIF,
                    catatanShift = cleanCatatan,
                    timestamp = now,
                    syncStatus = SYNC_PENDING_RELAY
                )
            }

            dao.upsertShift(entity)
            if (dispatchSideEffects) {
                ShiftAuditLogger.logStart(
                    context = safeAppContext,
                    nip = entity.petugasNip,
                    name = entity.petugasName,
                    role = entity.petugasRole,
                    shiftId = entity.shiftId,
                    shiftType = entity.shiftType,
                    timestamp = entity.timestamp
                )
                ShiftNotificationHelper.scheduleShiftReminders(safeAppContext, entity)
                com.example.data.fcm.FcmTokenManager.subscribeShiftTopic(entity.shiftType)
            }
            entity
        }
    }

    /**
     * Mengatur atau memperbarui petugas piket secara langsung pada salah satu dari 3 slot shift
     * (PAGI / SIANG / MALAM) tanpa harus menunggu pergantian/serah terima shift sebelumnya.
     * HANYA diizinkan pada sesi login Admin.
     */
    suspend fun aturJadwalPetugasShift(
        shiftType: String,
        tanggal: Long,
        petugasNip: String,
        petugasName: String,
        petugasRole: String,
        catatanShift: String? = null,
        isAdminSession: Boolean
    ): Result<PUSShiftsEntity> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isAdminSession) {
                throw SecurityException("Pengaturan dan pemilihan petugas shift hanya diizinkan pada sesi login Admin.")
            }

            val normalizedType = shiftType.trim().uppercase(Locale.ROOT)
            require(normalizedType in VALID_SHIFT_TYPES) {
                "Jenis shift tidak valid: $shiftType. Pilihan valid: ${VALID_SHIFT_TYPES.joinToString()}"
            }

            val cleanNip = petugasNip.trim()
            val cleanName = petugasName.trim()
            require(cleanNip.isNotEmpty() && cleanName.isNotEmpty()) {
                "NIP dan nama petugas wajib diisi."
            }
            val cleanRole = petugasRole.trim().ifEmpty { "Operator Pusdalops" }
            val cleanCatatan = catatanShift?.trim()?.takeIf { it.isNotEmpty() }

            val (midnightTanggal, jamMulai, jamSelesai) = computeShiftWindow(normalizedType, tanggal)
            val endOfDay = midnightTanggal + 24L * 60L * 60L * 1000L
            val dayShifts = dao.getShiftsByDayFlow(midnightTanggal, endOfDay).first()
                .filter { it.shiftType.equals(normalizedType, ignoreCase = true) }

            val existingEditable = dayShifts.firstOrNull { it.status == ShiftStatus.AKTIF }
                ?: dayShifts.firstOrNull { it.status == ShiftStatus.TERJADWAL }

            val now = System.currentTimeMillis()
            val entity = if (existingEditable != null) {
                existingEditable.copy(
                    petugasNip = cleanNip,
                    petugasName = cleanName,
                    petugasRole = cleanRole,
                    catatanShift = cleanCatatan,
                    timestamp = now,
                    syncStatus = SYNC_PENDING_RELAY
                )
            } else {
                PUSShiftsEntity(
                    shiftId = UUID.randomUUID().toString(),
                    shiftType = normalizedType,
                    tanggal = midnightTanggal,
                    jamMulai = jamMulai,
                    jamSelesai = jamSelesai,
                    petugasNip = cleanNip,
                    petugasName = cleanName,
                    petugasRole = cleanRole,
                    status = ShiftStatus.TERJADWAL,
                    catatanShift = cleanCatatan,
                    timestamp = now,
                    syncStatus = SYNC_PENDING_RELAY
                )
            }

            dao.upsertShift(entity)
            if (dispatchSideEffects) {
                ShiftAuditLogger.logStart(
                    context = safeAppContext,
                    nip = entity.petugasNip,
                    name = entity.petugasName,
                    role = entity.petugasRole,
                    shiftId = entity.shiftId,
                    shiftType = entity.shiftType,
                    timestamp = entity.timestamp
                )
            }
            entity
        }
    }

    fun getActiveShiftFlow(): Flow<PUSShiftsEntity?> = dao.getActiveShiftFlow()

    fun getShiftsByDayFlow(startOfDay: Long, endOfDay: Long): Flow<List<PUSShiftsEntity>> =
        dao.getShiftsByDayFlow(startOfDay, endOfDay)

    /**
     * Memvalidasi & menyimpan checklist kesiapan harian (AWAL_SHIFT / AKHIR_SHIFT).
     * Menghitung `allChecksPassed` dan `warningList` (JSON array) secara ketat.
     */
    suspend fun simpanChecklist(checklist: ShiftChecklistEntity): Result<ShiftChecklistEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanShiftId = checklist.shiftId.trim()
                require(cleanShiftId.isNotEmpty()) { "shiftId wajib diisi." }

                val shift = dao.getShiftById(cleanShiftId)
                    ?: throw IllegalArgumentException("Shift tidak ditemukan: $cleanShiftId")

                val normalizedType = checklist.checklistType.trim().uppercase(Locale.ROOT)
                require(normalizedType in VALID_CHECKLIST_TYPES) {
                    "Tipe checklist tidak valid: ${checklist.checklistType}. Pilihan valid: ${VALID_CHECKLIST_TYPES.joinToString()}"
                }

                val warnings = buildWarningList(checklist)
                val allPassed = evaluateAllChecksPassed(checklist)
                val warningJson = if (warnings.isEmpty()) null else JSONArray(warnings).toString()

                val finalEntity = checklist.copy(
                    checklistId = checklist.checklistId.trim().ifEmpty { UUID.randomUUID().toString() },
                    shiftId = shift.shiftId,
                    checklistType = normalizedType,
                    allChecksPassed = allPassed,
                    warningList = warningJson,
                    timestamp = System.currentTimeMillis(),
                    syncStatus = SYNC_PENDING_RELAY
                )

                dao.upsertChecklist(finalEntity)
                ShiftAuditLogger.logChecklistSave(
                    context = safeAppContext,
                    nip = shift.petugasNip,
                    name = shift.petugasName,
                    role = shift.petugasRole,
                    checklistId = finalEntity.checklistId,
                    shiftId = shift.shiftId,
                    checklistType = finalEntity.checklistType,
                    allChecksPassed = finalEntity.allChecksPassed,
                    timestamp = finalEntity.timestamp
                )
                if (!finalEntity.allChecksPassed) {
                    ShiftNotificationHelper.notifyChecklistFailed(
                        context = safeAppContext,
                        shift = shift,
                        warnings = warnings
                    )
                    com.example.data.fcm.FcmEventDispatcher.queueChecklistFailedAlert(
                        context = safeAppContext,
                        shift = shift,
                        failedCount = warnings.size,
                        warnings = warnings
                    )
                }
                finalEntity
            }
        }

    /**
     * Menutup shift aktif dengan serah terima ke petugas shift berikutnya.
     * Wajib menyertakan catatan serah terima minimal 10 karakter.
     */
    suspend fun serahTerimaShift(
        shiftId: String,
        keNip: String,
        keName: String,
        catatanSerahTerima: String
    ): Result<PUSShiftsEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanShiftId = shiftId.trim()
            val shift = dao.getShiftById(cleanShiftId)
                ?: throw IllegalArgumentException("Shift tidak ditemukan.")

            if (shift.status != ShiftStatus.AKTIF) {
                throw IllegalStateException("Hanya shift berstatus AKTIF yang dapat diserahterimakan.")
            }

            val cleanKeNip = keNip.trim()
            val cleanKeName = keName.trim()
            val cleanCatatan = catatanSerahTerima.trim()

            require(cleanKeNip.isNotEmpty() && cleanKeName.isNotEmpty()) {
                "NIP dan nama petugas penerima serah terima wajib diisi."
            }
            require(cleanCatatan.length >= MIN_HANDOVER_NOTE_LEN) {
                "Catatan serah terima wajib diisi minimal $MIN_HANDOVER_NOTE_LEN karakter."
            }

            val now = System.currentTimeMillis()
            val updated = shift.copy(
                status = ShiftStatus.SELESAI,
                isSerahTerimaDone = true,
                serahTerimaKeNip = cleanKeNip,
                serahTerimaKeName = cleanKeName,
                serahTerimaAt = now,
                catatanSerahTerima = cleanCatatan,
                timestamp = now,
                syncStatus = SYNC_PENDING_RELAY
            )

            dao.upsertShift(updated)
            ShiftAuditLogger.logSerahTerima(
                context = safeAppContext,
                nip = shift.petugasNip,
                name = shift.petugasName,
                role = shift.petugasRole,
                shiftId = shift.shiftId,
                keNip = cleanKeNip,
                keName = cleanKeName,
                timestamp = now
            )
            ShiftNotificationHelper.cancelShiftReminders(safeAppContext, shift.shiftId)
            com.example.data.fcm.FcmTokenManager.unsubscribeShiftTopic(shift.shiftType)
            updated
        }
    }

    /**
     * Menghitung jumlah shift pada hari ini (zona WIB).
     */
    fun hitungJumlahShiftHariIni(): Int = runCatching {
        runBlocking(Dispatchers.IO) {
            hitungJumlahShiftHariIniSuspend()
        }
    }.getOrDefault(0)

    suspend fun hitungJumlahShiftHariIniSuspend(): Int = withContext(Dispatchers.IO) {
        val (startOfDay, endOfDay) = todayBoundsWib()
        dao.getShiftsByDayFlow(startOfDay, endOfDay).first().size
    }

    /**
     * Mengembalikan Flow string JSON array `warningList` dari checklist `AWAL_SHIFT`.
     */
    fun getWarningSummaryFlow(shiftId: String): Flow<String?> =
        dao.getChecklistsByShiftFlow(shiftId).map { list ->
            list.firstOrNull { it.checklistType.equals(CHECKLIST_AWAL, ignoreCase = true) }?.warningList
        }

    /**
     * Menutup/mereset shift untuk koreksi kesalahan input.
     * Hanya diizinkan bagi peran Manajer atau Kalaksa. Data TIDAK dihapus (audit trail terjaga).
     */
    suspend fun resetShift(
        shiftId: String,
        callerRole: String = "",
        alasan: String = "Koreksi kesalahan input shift"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val effectiveRole = callerRole.trim().ifEmpty {
                runCatching {
                    val auth = OfficerAuthManager(safeAppContext)
                    auth.getRawStoredRoleFromPrefs().ifBlank { auth.getOfficerRole() }
                }.getOrDefault("")
            }

            if (!isManagerOrKalaksa(effectiveRole)) {
                throw SecurityException("Hanya Manajer atau Kalaksa yang berwenang mereset shift.")
            }

            val shift = dao.getShiftById(shiftId.trim())
                ?: throw IllegalArgumentException("Shift tidak ditemukan.")

            val now = System.currentTimeMillis()
            val resetTime = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).apply {
                timeZone = WIB_ZONE
            }.format(Date(now))
            val resetNote = "[RESET $resetTime oleh $effectiveRole] ${alasan.trim()}"
            val combinedCatatan = if (shift.catatanShift.isNullOrBlank()) {
                resetNote
            } else {
                "${shift.catatanShift}\n$resetNote"
            }

            val updated = shift.copy(
                status = ShiftStatus.DITUTUP,
                catatanShift = combinedCatatan,
                timestamp = now,
                syncStatus = SYNC_PENDING_RELAY
            )
            dao.upsertShift(updated)
            val callerNip = runCatching {
                OfficerAuthManager(safeAppContext).getOfficerBadgeId()
            }.getOrDefault("").ifBlank { shift.petugasNip }
            val callerName = runCatching {
                OfficerAuthManager(safeAppContext).getOfficerName()
            }.getOrDefault("").ifBlank { effectiveRole }
            ShiftAuditLogger.logReset(
                context = safeAppContext,
                nip = callerNip,
                name = callerName,
                role = effectiveRole,
                shiftId = shift.shiftId,
                alasan = alasan.trim(),
                timestamp = now
            )
            ShiftNotificationHelper.cancelShiftReminders(safeAppContext, shift.shiftId)
            com.example.data.fcm.FcmTokenManager.unsubscribeShiftTopic(shift.shiftType)
        }
    }

    private fun evaluateAllChecksPassed(c: ShiftChecklistEntity): Boolean {
        return c.htBerfungsi == true &&
            c.kendaraanSiap == true &&
            c.sirineBerfungsi == true &&
            c.p3kLengkap == true &&
            c.laptopBerfungsi == true &&
            c.gensetBerfungsi == true &&
            c.pompaAirBerfungsi == true &&
            c.perahuKaretSiap == true &&
            c.htBateraiPersen != null && c.htBateraiPersen >= MIN_HT_BATTERY_PERCENT &&
            c.kendaraanBbmPersen != null && c.kendaraanBbmPersen >= MIN_VEHICLE_FUEL_PERCENT &&
            c.logistikStokKritis != null && c.logistikStokKritis == 0
    }

    private fun buildWarningList(c: ShiftChecklistEntity): List<String> = buildList {
        if (c.htBerfungsi == false) add("HT tidak berfungsi")
        if (c.htBateraiPersen != null && c.htBateraiPersen < MIN_HT_BATTERY_PERCENT) {
            add("Baterai HT rendah (<20%)")
        }
        if (c.kendaraanSiap == false) add("Kendaraan tidak siap")
        if (c.kendaraanBbmPersen != null && c.kendaraanBbmPersen < MIN_VEHICLE_FUEL_PERCENT) {
            add("BBM kendaraan rendah (<25%)")
        }
        if (c.sirineBerfungsi == false) add("Sirine tidak berfungsi")
        if (c.p3kLengkap == false) add("P3K tidak lengkap")
        if (c.logistikStokKritis != null && c.logistikStokKritis > 0) {
            add("Ada ${c.logistikStokKritis} item logistik stok kritis")
        }
        if (c.laptopBerfungsi == false) add("Laptop tidak berfungsi")
        if (c.gensetBerfungsi == false) add("Genset tidak berfungsi")
        if (c.pompaAirBerfungsi == false) add("Pompa air tidak berfungsi")
        if (c.perahuKaretSiap == false) add("Perahu karet tidak siap")
    }

    private fun computeShiftWindow(shiftType: String, tanggalEpoch: Long): Triple<Long, Long, Long> {
        val baseCal = Calendar.getInstance(WIB_ZONE).apply {
            timeInMillis = tanggalEpoch
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val midnight = baseCal.timeInMillis

        val startCal = (baseCal.clone() as Calendar)
        val endCal = (baseCal.clone() as Calendar)

        when (shiftType) {
            ShiftType.PAGI -> {
                startCal.set(Calendar.HOUR_OF_DAY, 7)
                endCal.set(Calendar.HOUR_OF_DAY, 15)
            }
            ShiftType.SIANG -> {
                startCal.set(Calendar.HOUR_OF_DAY, 15)
                endCal.set(Calendar.HOUR_OF_DAY, 23)
            }
            ShiftType.MALAM -> {
                startCal.set(Calendar.HOUR_OF_DAY, 23)
                endCal.add(Calendar.DAY_OF_YEAR, 1)
                endCal.set(Calendar.HOUR_OF_DAY, 7)
            }
        }

        return Triple(midnight, startCal.timeInMillis, endCal.timeInMillis)
    }

    private fun todayBoundsWib(): Pair<Long, Long> {
        val cal = Calendar.getInstance(WIB_ZONE).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val end = cal.timeInMillis
        return start to end
    }

    private fun isManagerOrKalaksa(role: String): Boolean {
        val r = role.trim().lowercase(Locale.ROOT)
        return r.contains("manajer") || r.contains("manager") ||
            r.contains("kalaksa") || r.contains("kepala") ||
            r.contains("superadmin") || r.contains("admin")
    }

    companion object {
        const val CHECKLIST_AWAL = "AWAL_SHIFT"
        const val CHECKLIST_AKHIR = "AKHIR_SHIFT"
        const val SYNC_PENDING_RELAY = "PENDING_RELAY"
        const val MIN_HT_BATTERY_PERCENT = 20
        const val MIN_VEHICLE_FUEL_PERCENT = 25
        const val MIN_HANDOVER_NOTE_LEN = 10

        val VALID_SHIFT_TYPES: Set<String> = setOf(
            ShiftType.PAGI,
            ShiftType.SIANG,
            ShiftType.MALAM
        )
        val VALID_CHECKLIST_TYPES: Set<String> = setOf(
            CHECKLIST_AWAL,
            CHECKLIST_AKHIR
        )
        fun isAdminRoleEligibleForShiftRoster(
            isDemoOrSandbox: Boolean,
            isAuthAdminActive: Boolean,
            officerRole: String
        ): Boolean {
            if (isDemoOrSandbox) return false
            if (isAuthAdminActive) return true
            val cleanRole = officerRole.trim()
            return com.example.security.UserRole.isManajer(cleanRole) ||
                com.example.security.OfficerRbacManager.isSuperAdminRole(cleanRole)
        }

        private val WIB_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
    }
}
