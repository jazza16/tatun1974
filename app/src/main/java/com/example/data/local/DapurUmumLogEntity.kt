package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Log operasional harian Dapur Umum Lapangan per Posko Pengungsian.
 */
@Entity(tableName = "dapur_umum_logs")
data class DapurUmumLogEntity(
    @PrimaryKey
    val logId: String,
    val poskoId: String,
    val tanggal: Long,
    val porsiPagi: Int,
    val porsiSiang: Int,
    val porsiMalam: Int,
    val porsiBayiMpasi: Int,
    val porsiIbuMenyusui: Int,
    val porsiLansia: Int,
    val bahanBakuHarian: String? = null,
    val kebutuhanBahanKurang: String? = null,
    val petugasNip: String,
    val petugasName: String,
    val catatan: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: String = "PENDING_RELAY"
)
