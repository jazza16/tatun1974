package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "road_block_reports")
data class RoadBlockReportEntity(
    @PrimaryKey val blockId: String,
    val routeRefId: String,
    val title: String,
    val district: String,
    val obstacleTypeCode: String,
    val statusCode: String,
    val latitude: Double,
    val longitude: Double,
    val severityNote: String,
    val bypassRecommendation: String,
    val photoUri: String,
    val isSimulation: Boolean,
    val reportedByName: String,
    val reportedByNip: String,
    val reportedByRole: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

@Entity(tableName = "sar_search_grids")
data class SarSearchGridEntity(
    @PrimaryKey val gridId: String,
    val gridCode: String,
    val incidentId: String,
    val sectorName: String,
    val district: String,
    val priorityCode: String,
    val statusCode: String,
    val assignedUnit: String,
    val centerLat: Double,
    val centerLon: Double,
    val halfSpanLatDeg: Double,
    val halfSpanLonDeg: Double,
    val victimFoundCount: Int,
    val notes: String,
    val isSimulation: Boolean,
    val recordedByName: String,
    val recordedByNip: String,
    val recordedByRole: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String
)

@Entity(tableName = "evacuation_route_cache")
data class EvacuationRouteCacheEntity(
    @PrimaryKey val cacheKey: String,
    val originLabel: String,
    val destinationLabel: String,
    val distanceKm: Double,
    val durationMinutes: Int,
    val sourceTag: String,
    val polylineCsv: String,
    val stepsJoined: String,
    val avoidsRoadBlockCount: Int,
    val cachedAt: Long
)

@Dao
interface DynamicRoutingAndSarDao {

    @Query("SELECT * FROM road_block_reports ORDER BY CASE statusCode WHEN 'ACTIVE_BLOCKED' THEN 0 WHEN 'PARTIAL_PASSABLE' THEN 1 ELSE 2 END, updatedAt DESC")
    fun observeRoadBlocks(): Flow<List<RoadBlockReportEntity>>

    @Query("SELECT * FROM road_block_reports WHERE syncStatus = 'PENDING_RELAY' ORDER BY updatedAt ASC")
    suspend fun getPendingRoadBlocks(): List<RoadBlockReportEntity>

    @Query("SELECT COUNT(*) FROM road_block_reports")
    suspend fun countRoadBlocks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoadBlock(entity: RoadBlockReportEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoadBlocks(entities: List<RoadBlockReportEntity>)

    @Query("UPDATE road_block_reports SET statusCode = :statusCode, severityNote = :note, updatedAt = :updatedAt, syncStatus = :syncStatus WHERE blockId = :blockId")
    suspend fun updateRoadBlockStatus(blockId: String, statusCode: String, note: String, updatedAt: Long, syncStatus: String)

    @Query("UPDATE road_block_reports SET syncStatus = :syncStatus WHERE blockId = :blockId")
    suspend fun updateRoadBlockSync(blockId: String, syncStatus: String)

    @Query("SELECT * FROM sar_search_grids ORDER BY CASE priorityCode WHEN 'P1_KRITIS' THEN 0 WHEN 'P2_TINGGI' THEN 1 ELSE 2 END, gridCode ASC")
    fun observeSarGrids(): Flow<List<SarSearchGridEntity>>

    @Query("SELECT * FROM sar_search_grids WHERE syncStatus = 'PENDING_RELAY' ORDER BY updatedAt ASC")
    suspend fun getPendingSarGrids(): List<SarSearchGridEntity>

    @Query("SELECT COUNT(*) FROM sar_search_grids")
    suspend fun countSarGrids(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSarGrid(entity: SarSearchGridEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSarGrids(entities: List<SarSearchGridEntity>)

    @Query("UPDATE sar_search_grids SET statusCode = :statusCode, victimFoundCount = :victimFoundCount, notes = :notes, updatedAt = :updatedAt, syncStatus = :syncStatus WHERE gridId = :gridId")
    suspend fun updateSarGridStatus(gridId: String, statusCode: String, victimFoundCount: Int, notes: String, updatedAt: Long, syncStatus: String)

    @Query("UPDATE sar_search_grids SET syncStatus = :syncStatus WHERE gridId = :gridId")
    suspend fun updateSarGridSync(gridId: String, syncStatus: String)

    @Query("SELECT * FROM evacuation_route_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getRouteCache(cacheKey: String): EvacuationRouteCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRouteCache(entity: EvacuationRouteCacheEntity)
}
