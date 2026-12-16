package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entitas Room untuk Monitoring Real-Time Kapasitas & Fasilitas Shelter (MCK, Air Bersih, Dapur Umum)
 * di Posko Pengungsian Kabupaten Mukomuko (Sipagar Kita).
 */
@Entity(tableName = "shelter_facilities")
data class ShelterFacilityEntity(
    @PrimaryKey
    val facilityId: String,
    val poskoId: String,
    val poskoName: String,
    val mckCount: Int = 0,
    val mckStatus: String = "BAIK", // BAIK, PADAT, RUSAK
    val cleanWaterStatus: String = "CUKUP", // CUKUP, KRITIS, HABIS
    val publicKitchenActive: Boolean = true,
    val capacityMax: Int = 100,
    val currentOccupancy: Int = 0,
    val overcapacityAlert: Boolean = false,
    val catatanFasilitas: String? = null,
    val petugasNip: String,
    val petugasName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = PoskoHealthSyncStatus.PENDING_RELAY
)
