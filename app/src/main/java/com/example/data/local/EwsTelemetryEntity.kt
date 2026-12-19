package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "ews_sensors")
data class EwsSensorEntity(
    @PrimaryKey
    val sensorId: String,
    val sensorName: String,
    val district: String,
    val riverOrStation: String,
    val sensorTypeCode: String, // "WATER_LEVEL_AWLR" | "RAIN_GAUGE" | "ACCELEROMETER"
    val currentValue: Double,
    val unitLabel: String,
    val waspadaThreshold: Double,
    val siagaThreshold: Double,
    val awasThreshold: Double,
    val statusCode: String, // "NORMAL" | "WASPADA" | "SIAGA" | "AWAS"
    val batteryPct: Int,
    val latitude: Double,
    val longitude: Double,
    val isSimulation: Boolean,
    val dataSource: String, // "PRESET_SIMULASI" | "INPUT_PETUGAS_LAPANGAN" | "TMA_BWS_AWLR" | "OPEN_METEO_LIVE"
    val linkedTmaStationId: String = "",
    val recordedByName: String,
    val recordedByNip: String,
    val recordedByRole: String,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String // "PENDING_RELAY" | "SENT_CLOUD"
)

@Entity(tableName = "ews_reading_history")
data class EwsReadingHistoryEntity(
    @PrimaryKey
    val readingId: String,
    val sensorId: String,
    val sensorName: String,
    val district: String,
    val sensorTypeCode: String,
    val readingValue: Double,
    val unitLabel: String,
    val statusCode: String,
    val isSimulation: Boolean,
    val dataSource: String,
    val notes: String,
    val recordedByName: String,
    val recordedByNip: String,
    val recordedByRole: String,
    val recordedAt: Long,
    val syncStatus: String
)

@Entity(tableName = "krb_zone_cache")
data class KrbZoneCacheEntity(
    @PrimaryKey val zoneId: String,
    val zoneName: String,
    val district: String,
    val hazardType: String,
    val riskLevelCode: String,
    val colorRgbHex: String,
    val exposedPopulation: Int,
    val geoJsonCoordsJson: String,
    val cachedAt: Long
)

@Dao
interface EwsTelemetryDao {
    @Query("SELECT * FROM ews_sensors ORDER BY updatedAt DESC")
    fun observeSensors(): Flow<List<EwsSensorEntity>>

    @Query("SELECT * FROM ews_sensors WHERE sensorId = :sensorId LIMIT 1")
    suspend fun getSensorById(sensorId: String): EwsSensorEntity?

    @Query("SELECT COUNT(*) FROM ews_sensors")
    suspend fun countSensors(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSensor(entity: EwsSensorEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSensorsIfAbsent(entities: List<EwsSensorEntity>)

    @Query("SELECT * FROM ews_reading_history ORDER BY recordedAt DESC LIMIT 200")
    fun observeRecentReadings(): Flow<List<EwsReadingHistoryEntity>>

    @Query("SELECT * FROM ews_reading_history WHERE sensorId = :sensorId ORDER BY recordedAt ASC LIMIT 40")
    fun observeReadingsForSensor(sensorId: String): Flow<List<EwsReadingHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReading(entity: EwsReadingHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReadingsIfAbsent(entities: List<EwsReadingHistoryEntity>)

    @Query("SELECT * FROM ews_sensors WHERE syncStatus != 'SENT_CLOUD'")
    suspend fun getPendingSensors(): List<EwsSensorEntity>

    @Query("UPDATE ews_sensors SET syncStatus = :syncStatus WHERE sensorId = :sensorId")
    suspend fun updateSensorSyncStatus(sensorId: String, syncStatus: String)

    @Query("SELECT * FROM ews_reading_history WHERE syncStatus != 'SENT_CLOUD'")
    suspend fun getPendingReadings(): List<EwsReadingHistoryEntity>

    @Query("UPDATE ews_reading_history SET syncStatus = :syncStatus WHERE readingId = :readingId")
    suspend fun updateReadingSyncStatus(readingId: String, syncStatus: String)

    @Query("SELECT * FROM krb_zone_cache ORDER BY exposedPopulation DESC")
    fun observeKrbZoneCache(): Flow<List<KrbZoneCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKrbZones(zones: List<KrbZoneCacheEntity>)
}
