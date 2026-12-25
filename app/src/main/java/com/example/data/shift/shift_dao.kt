package com.example.data.shift

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ShiftDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShift(shift: PUSShiftsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChecklist(checklist: ShiftChecklistEntity)

    @Query("SELECT * FROM pusdalops_shifts WHERE status = 'AKTIF' ORDER BY jamMulai DESC LIMIT 1")
    suspend fun getActiveShift(): PUSShiftsEntity?

    @Query("SELECT * FROM pusdalops_shifts WHERE status = 'AKTIF' ORDER BY jamMulai DESC LIMIT 1")
    fun getActiveShiftFlow(): Flow<PUSShiftsEntity?>

    @Query("SELECT * FROM pusdalops_shifts WHERE tanggal >= :startOfDay AND tanggal < :endOfDay ORDER BY jamMulai ASC")
    fun getShiftsByDayFlow(startOfDay: Long, endOfDay: Long): Flow<List<PUSShiftsEntity>>

    @Query("SELECT * FROM pusdalops_shifts WHERE petugasNip = :nip ORDER BY jamMulai DESC LIMIT 30")
    fun getShiftHistoryByPetugasFlow(nip: String): Flow<List<PUSShiftsEntity>>

    @Query("SELECT * FROM pusdalops_shifts WHERE shiftId = :shiftId LIMIT 1")
    suspend fun getShiftById(shiftId: String): PUSShiftsEntity?

    @Query("SELECT * FROM shift_checklists WHERE shiftId = :shiftId")
    fun getChecklistsByShiftFlow(shiftId: String): Flow<List<ShiftChecklistEntity>>

    @Query("SELECT * FROM shift_checklists WHERE shiftId = :shiftId AND checklistType = :type LIMIT 1")
    suspend fun getChecklistByShiftAndType(shiftId: String, type: String): ShiftChecklistEntity?

    @Query("SELECT * FROM pusdalops_shifts WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingShifts(): List<PUSShiftsEntity>

    @Query("SELECT * FROM shift_checklists WHERE syncStatus = 'PENDING_RELAY'")
    suspend fun getPendingChecklists(): List<ShiftChecklistEntity>

    @Query("UPDATE pusdalops_shifts SET syncStatus = :status WHERE shiftId = :shiftId")
    suspend fun updateShiftSync(shiftId: String, status: String)

    @Query("UPDATE shift_checklists SET syncStatus = :status WHERE checklistId = :checklistId")
    suspend fun updateChecklistSync(checklistId: String, status: String)

    @Query("UPDATE pusdalops_shifts SET isSerahTerimaDone = :done, serahTerimaKeNip = :nextNip, serahTerimaKeName = :nextName, serahTerimaAt = :at, catatanSerahTerima = :catatan WHERE shiftId = :shiftId")
    suspend fun updateSerahTerima(
        shiftId: String,
        done: Boolean,
        nextNip: String?,
        nextName: String?,
        at: Long?,
        catatan: String?
    )
}
