package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entitas Room untuk Koordinasi Klaster Lintas OPD (Dinkes, PUPR, Dinsos, TNI/Polri) via RBAC
 * dalam struktur SKPDB penanganan bencana Kabupaten Mukomuko (Sipagar Kita).
 */
@Entity(tableName = "clustered_opd_coordinations")
data class ClusteredOpdCoordinationEntity(
    @PrimaryKey
    val coordinationId: String,
    val clusterName: String, // KESEHATAN_DINKES, INFRASTRUKTUR_PUPR, SOSIAL_DINSOS, KEAMANAN_TNI_POLRI, LOGISTIK_BPBD
    val taskTitle: String,
    val description: String,
    val priority: String = "TINGGI", // DARURAT, TINGGI, RUTIN
    val assignedAgency: String,
    val status: String = "PENDING", // PENDING, DIPROSES, SELESAI
    val officerNip: String,
    val officerName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = PoskoHealthSyncStatus.PENDING_RELAY
)
