package com.example.data.shift

import android.content.Context
import android.content.ContextWrapper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ShiftSchedulingAndAdminAccessTest {

    private lateinit var fakeDao: InMemoryShiftDao
    private lateinit var shiftManager: ShiftManager

    @Before
    fun setUp() {
        fakeDao = InMemoryShiftDao()
        val stubContext: Context = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
        }
        shiftManager = ShiftManager(
            dao = fakeDao,
            firestore = null,
            appContext = stubContext,
            dispatchSideEffects = false
        )
    }

    @Test
    fun adminSession_canScheduleAllThreeShiftsDirectlyWithoutWaitingForHandover() = runTest {
        val today = System.currentTimeMillis()

        // 1. Shift PAGI sudah AKTIF berjalan
        val pagiRes = shiftManager.mulaiShift(
            shiftType = ShiftType.PAGI,
            tanggal = today,
            petugasNip = "198501012010011001",
            petugasName = "BUDI SANTOSO",
            petugasRole = "Operator Pusdalops"
        )
        assertTrue(pagiRes.isSuccess)
        assertEquals(ShiftStatus.AKTIF, pagiRes.getOrThrow().status)

        // 2. Admin langsung mengatur petugas untuk SIANG & MALAM tanpa serah terima PAGI lebih dulu
        val siangSchedule = shiftManager.aturJadwalPetugasShift(
            shiftType = ShiftType.SIANG,
            tanggal = today,
            petugasNip = "198902022014021002",
            petugasName = "ANDI PRATAMA",
            petugasRole = "Operator Pusdalops",
            catatanShift = "Tim Piket: RINA (199203032018032001)",
            isAdminSession = true
        )
        assertTrue(siangSchedule.isSuccess)
        assertEquals(ShiftStatus.TERJADWAL, siangSchedule.getOrThrow().status)

        val malamSchedule = shiftManager.aturJadwalPetugasShift(
            shiftType = ShiftType.MALAM,
            tanggal = today,
            petugasNip = "199004042015041003",
            petugasName = "DEDI KURNIAWAN",
            petugasRole = "TRC",
            catatanShift = null,
            isAdminSession = true
        )
        assertTrue(malamSchedule.isSuccess)
        assertEquals(ShiftStatus.TERJADWAL, malamSchedule.getOrThrow().status)

        // 3. Admin juga bisa langsung mengganti petugas pada shift PAGI yang sedang AKTIF maupun SIANG yang TERJADWAL
        val updatedPagi = shiftManager.aturJadwalPetugasShift(
            shiftType = ShiftType.PAGI,
            tanggal = today,
            petugasNip = "197401282006041006",
            petugasName = "HITATUN ARAZAK",
            petugasRole = "Manajer Pusdalops-PB",
            catatanShift = "Tim Piket: BUDI SANTOSO (198501012010011001)",
            isAdminSession = true
        )
        assertTrue(updatedPagi.isSuccess)
        assertEquals(pagiRes.getOrThrow().shiftId, updatedPagi.getOrThrow().shiftId)
        assertEquals(ShiftStatus.AKTIF, updatedPagi.getOrThrow().status)
        assertEquals("HITATUN ARAZAK", updatedPagi.getOrThrow().petugasName)

        val updatedSiang = shiftManager.aturJadwalPetugasShift(
            shiftType = ShiftType.SIANG,
            tanggal = today,
            petugasNip = "199105052019052004",
            petugasName = "SITI RAHMA",
            petugasRole = "Operator Pusdalops",
            catatanShift = null,
            isAdminSession = true
        )
        assertTrue(updatedSiang.isSuccess)
        assertEquals(siangSchedule.getOrThrow().shiftId, updatedSiang.getOrThrow().shiftId)
        assertEquals("SITI RAHMA", updatedSiang.getOrThrow().petugasName)

        // Tidak ada duplikasi slot — tepat 3 shift (PAGI, SIANG, MALAM)
        val allShifts = fakeDao.snapshot()
        assertEquals(3, allShifts.size)
    }

    @Test
    fun nonAdminSession_isRejectedWithSecurityExceptionWhenSchedulingShiftOfficers() = runTest {
        val result = shiftManager.aturJadwalPetugasShift(
            shiftType = ShiftType.SIANG,
            tanggal = System.currentTimeMillis(),
            petugasNip = "198902022014021002",
            petugasName = "ANDI PRATAMA",
            petugasRole = "Operator Pusdalops",
            catatanShift = null,
            isAdminSession = false
        )
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is SecurityException)
        assertTrue(fakeDao.snapshot().isEmpty())
    }

    @Test
    fun startingScheduledShift_promotesExistingTerjadwalRowInsteadOfCreatingDuplicate() = runTest {
        val today = System.currentTimeMillis()
        val scheduled = shiftManager.aturJadwalPetugasShift(
            shiftType = ShiftType.MALAM,
            tanggal = today,
            petugasNip = "199004042015041003",
            petugasName = "DEDI KURNIAWAN",
            petugasRole = "TRC",
            catatanShift = "Tim Piket: RINA (199203032018032001)",
            isAdminSession = true
        ).getOrThrow()

        val started = shiftManager.mulaiShift(
            shiftType = ShiftType.MALAM,
            tanggal = today,
            petugasNip = scheduled.petugasNip,
            petugasName = scheduled.petugasName,
            petugasRole = scheduled.petugasRole,
            catatanShift = null
        ).getOrThrow()

        assertEquals(scheduled.shiftId, started.shiftId)
        assertEquals(ShiftStatus.AKTIF, started.status)
        assertEquals("Tim Piket: RINA (199203032018032001)", started.catatanShift)
        assertEquals(1, fakeDao.snapshot().size)
        assertNotNull(fakeDao.getActiveShift())
    }

    @Test
    fun adminRoleEligibility_allowsOnlyAdminAndManajerOutsideDemoMode() {
        assertTrue(
            ShiftManager.isAdminRoleEligibleForShiftRoster(
                isDemoOrSandbox = false,
                isAuthAdminActive = false,
                officerRole = "Manajer Pusdalops-PB"
            )
        )
        assertTrue(
            ShiftManager.isAdminRoleEligibleForShiftRoster(
                isDemoOrSandbox = false,
                isAuthAdminActive = false,
                officerRole = "Administrator"
            )
        )
        assertTrue(
            ShiftManager.isAdminRoleEligibleForShiftRoster(
                isDemoOrSandbox = false,
                isAuthAdminActive = true,
                officerRole = "Operator Pusdalops"
            )
        )

        // Non-admin roles must be denied
        assertFalse(
            ShiftManager.isAdminRoleEligibleForShiftRoster(
                isDemoOrSandbox = false,
                isAuthAdminActive = false,
                officerRole = "Koord. Administrasi"
            )
        )
        assertFalse(
            ShiftManager.isAdminRoleEligibleForShiftRoster(
                isDemoOrSandbox = false,
                isAuthAdminActive = false,
                officerRole = "Operator Pusdalops"
            )
        )
        assertFalse(
            ShiftManager.isAdminRoleEligibleForShiftRoster(
                isDemoOrSandbox = false,
                isAuthAdminActive = false,
                officerRole = "Supervisor BPBD"
            )
        )
        assertFalse(
            ShiftManager.isAdminRoleEligibleForShiftRoster(
                isDemoOrSandbox = false,
                isAuthAdminActive = false,
                officerRole = "TRC"
            )
        )

        // Demo / Sandbox mode must ALWAYS be denied
        assertFalse(
            ShiftManager.isAdminRoleEligibleForShiftRoster(
                isDemoOrSandbox = true,
                isAuthAdminActive = true,
                officerRole = "Manajer Pusdalops-PB"
            )
        )
    }

    private class InMemoryShiftDao : ShiftDao {
        private val shiftsFlow = MutableStateFlow<Map<String, PUSShiftsEntity>>(emptyMap())
        private val checklistsFlow = MutableStateFlow<Map<String, ShiftChecklistEntity>>(emptyMap())

        fun snapshot(): List<PUSShiftsEntity> = shiftsFlow.value.values.toList()

        override suspend fun upsertShift(shift: PUSShiftsEntity) {
            shiftsFlow.value = shiftsFlow.value + (shift.shiftId to shift)
        }

        override suspend fun upsertChecklist(checklist: ShiftChecklistEntity) {
            checklistsFlow.value = checklistsFlow.value + (checklist.checklistId to checklist)
        }

        override suspend fun getActiveShift(): PUSShiftsEntity? =
            shiftsFlow.value.values
                .filter { it.status == ShiftStatus.AKTIF }
                .maxByOrNull { it.jamMulai }

        override fun getActiveShiftFlow(): Flow<PUSShiftsEntity?> =
            shiftsFlow.map { map ->
                map.values
                    .filter { it.status == ShiftStatus.AKTIF }
                    .maxByOrNull { it.jamMulai }
            }

        override fun getShiftsByDayFlow(startOfDay: Long, endOfDay: Long): Flow<List<PUSShiftsEntity>> =
            shiftsFlow.map { map ->
                map.values
                    .filter { it.tanggal in startOfDay until endOfDay }
                    .sortedBy { it.jamMulai }
            }

        override fun getShiftHistoryByPetugasFlow(nip: String): Flow<List<PUSShiftsEntity>> =
            shiftsFlow.map { map ->
                map.values
                    .filter { it.petugasNip == nip }
                    .sortedByDescending { it.jamMulai }
                    .take(30)
            }

        override suspend fun getShiftById(shiftId: String): PUSShiftsEntity? =
            shiftsFlow.value[shiftId]

        override fun getChecklistsByShiftFlow(shiftId: String): Flow<List<ShiftChecklistEntity>> =
            checklistsFlow.map { map -> map.values.filter { it.shiftId == shiftId } }

        override suspend fun getChecklistByShiftAndType(shiftId: String, type: String): ShiftChecklistEntity? =
            checklistsFlow.value.values.firstOrNull {
                it.shiftId == shiftId && it.checklistType == type
            }

        override suspend fun getPendingShifts(): List<PUSShiftsEntity> =
            shiftsFlow.value.values.filter { it.syncStatus == "PENDING_RELAY" }

        override suspend fun getPendingChecklists(): List<ShiftChecklistEntity> =
            checklistsFlow.value.values.filter { it.syncStatus == "PENDING_RELAY" }

        override suspend fun updateShiftSync(shiftId: String, status: String) {
            shiftsFlow.value[shiftId]?.let { existing ->
                shiftsFlow.value = shiftsFlow.value + (shiftId to existing.copy(syncStatus = status))
            }
        }

        override suspend fun updateChecklistSync(checklistId: String, status: String) {
            checklistsFlow.value[checklistId]?.let { existing ->
                checklistsFlow.value = checklistsFlow.value + (checklistId to existing.copy(syncStatus = status))
            }
        }

        override suspend fun updateSerahTerima(
            shiftId: String,
            done: Boolean,
            nextNip: String?,
            nextName: String?,
            at: Long?,
            catatan: String?
        ) {
            shiftsFlow.value[shiftId]?.let { existing ->
                shiftsFlow.value = shiftsFlow.value + (
                    shiftId to existing.copy(
                        isSerahTerimaDone = done,
                        serahTerimaKeNip = nextNip,
                        serahTerimaKeName = nextName,
                        serahTerimaAt = at,
                        catatanSerahTerima = catatan
                    )
                )
            }
        }
    }
}
