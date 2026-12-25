package com.example.data.jitupasna

import androidx.room.Entity
import androidx.room.PrimaryKey

object JitupasnaSektor {
    const val PERMUKIMAN = "PERMUKIMAN"
    const val INFRASTRUKTUR = "INFRASTRUKTUR"
    const val EKONOMI_PRODUKTIF = "EKONOMI_PRODUKTIF"
    const val SOSIAL = "SOSIAL"
    const val LINTAS_SEKTOR = "LINTAS_SEKTOR"
}

@Entity(tableName = "jitupasna_damage")
data class JitupasnaDamageEntity(
    @PrimaryKey val damageId: String,
    val incidentId: String,
    val sektor: String,
    val subSektor: String,
    val lokasi: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val volume: Double,
    val satuan: String,
    val nilaiKerusakan: Long,
    val sumberData: String = "DALA",
    val dalaRefId: String? = null,
    val fotoUri: String? = null,
    val catatan: String? = null,
    val petugasNip: String,
    val petugasName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_RELAY"
)

@Entity(tableName = "jitupasna_loss")
data class JitupasnaLossEntity(
    @PrimaryKey val lossId: String,
    val incidentId: String,
    val sektor: String,
    val jenisKerugian: String,
    val subjekTerdampak: String,
    val jumlahTerdampak: Int,
    val durasiHari: Int,
    val nilaiKerugianPerHari: Long,
    val nilaiKerugianTotal: Long,
    val lokasi: String,
    val catatan: String? = null,
    val petugasNip: String,
    val petugasName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_RELAY"
)
