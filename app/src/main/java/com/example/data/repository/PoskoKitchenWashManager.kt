package com.example.data.repository

import com.example.data.local.DapurUmumLogEntity
import com.example.data.local.PoskoKitchenWashDao
import com.example.data.local.WashPoskoDailyEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

data class DapurUmumRingkasan(
    val poskoId: String,
    val latestLog: DapurUmumLogEntity?,
    val totalPorsiHarian: Int,
    val totalPorsiKeseluruhan: Int,
    val totalBayiMpasi: Int,
    val totalIbuMenyusui: Int,
    val totalLansia: Int,
    val peringatan: List<String>,
    val jumlahLog: Int,
    val pendingSyncCount: Int
)

data class WashPoskoRingkasan(
    val poskoId: String,
    val latestWash: WashPoskoDailyEntity?,
    val statusWash: String, // AMAN / WASPADA / KRITIS / BELUM_ADA_DATA
    val rasioJamban: Double,
    val literPerJiwa: Double,
    val jambanBerfungsi: Int,
    val jumlahJamban: Int,
    val bilikAmanPerempuan: Int,
    val bilikAmanAnak: Int,
    val pendingSyncCount: Int
)

/**
 * Manager operasional modul Dapur Umum & WASH Posko berbasis Room offline-first.
 */
class PoskoKitchenWashManager(
    private val dao: PoskoKitchenWashDao
) {

    suspend fun simpanDapur(log: DapurUmumLogEntity): DapurUmumLogEntity {
        val cleanLog = log.copy(
            logId = log.logId.trim().ifBlank { "DPR-${UUID.randomUUID().toString().take(8).uppercase()}" },
            poskoId = log.poskoId.trim(),
            porsiPagi = log.porsiPagi.coerceAtLeast(0),
            porsiSiang = log.porsiSiang.coerceAtLeast(0),
            porsiMalam = log.porsiMalam.coerceAtLeast(0),
            porsiBayiMpasi = log.porsiBayiMpasi.coerceAtLeast(0),
            porsiIbuMenyusui = log.porsiIbuMenyusui.coerceAtLeast(0),
            porsiLansia = log.porsiLansia.coerceAtLeast(0),
            timestamp = System.currentTimeMillis(),
            syncStatus = "PENDING_RELAY"
        )
        dao.upsertDapur(cleanLog)
        return cleanLog
    }

    suspend fun simpanWash(wash: WashPoskoDailyEntity): WashPoskoDailyEntity {
        val cleanWash = wash.copy(
            washId = wash.washId.trim().ifBlank { "WSH-${UUID.randomUUID().toString().take(8).uppercase()}" },
            poskoId = wash.poskoId.trim(),
            totalPengungsi = wash.totalPengungsi.coerceAtLeast(0),
            jumlahJamban = wash.jumlahJamban.coerceAtLeast(0),
            jambanBerfungsi = wash.jambanBerfungsi.coerceAtLeast(0),
            airBersihLiterPerHari = wash.airBersihLiterPerHari.coerceAtLeast(0.0),
            bilikAmanPerempuan = wash.bilikAmanPerempuan.coerceAtLeast(0),
            bilikAmanAnak = wash.bilikAmanAnak.coerceAtLeast(0),
            timestamp = System.currentTimeMillis(),
            syncStatus = "PENDING_RELAY"
        )
        dao.upsertWash(cleanWash)
        return cleanWash
    }

    fun hitungStatusWash(wash: WashPoskoDailyEntity): String {
        if (wash.jambanBerfungsi <= 0) return "KRITIS"
        val rasioJamban = wash.totalPengungsi.toDouble() / wash.jambanBerfungsi.coerceAtLeast(1)
        val literPerJiwa = wash.airBersihLiterPerHari / wash.totalPengungsi.coerceAtLeast(1)
        return when {
            rasioJamban > 25.0 || literPerJiwa < 10.0 -> "KRITIS"
            rasioJamban <= 20.0 && literPerJiwa >= 15.0 -> "AMAN"
            else -> "WASPADA"
        }
    }

    fun cekPeringatanDapur(
        log: DapurUmumLogEntity,
        jumlahBalita: Int = 0,
        jumlahIbuMenyusui: Int = 0,
        jumlahLansia: Int = 0
    ): List<String> {
        val warnings = mutableListOf<String>()
        if (jumlahBalita > 0 && log.porsiBayiMpasi <= 0) {
            warnings += "Porsi Bayi/MPASI 0 padahal terdapat $jumlahBalita balita di posko."
        }
        if (jumlahIbuMenyusui > 0 && log.porsiIbuMenyusui <= 0) {
            warnings += "Porsi Ibu Menyusui 0 padahal terdapat $jumlahIbuMenyusui ibu menyusui di posko."
        }
        if (jumlahLansia > 0 && log.porsiLansia <= 0) {
            warnings += "Porsi Khusus Lansia 0 padahal terdapat $jumlahLansia lansia di posko."
        }
        return warnings
    }

    fun hitungTotalPorsi(log: DapurUmumLogEntity): Int =
        log.porsiPagi + log.porsiSiang + log.porsiMalam

    fun getRingkasanWashFlow(poskoId: String): Flow<WashPoskoRingkasan> {
        return dao.getWashByPoskoFlow(poskoId).map { logs ->
            val latest = logs.firstOrNull()
            if (latest == null) {
                WashPoskoRingkasan(
                    poskoId = poskoId,
                    latestWash = null,
                    statusWash = "BELUM_ADA_DATA",
                    rasioJamban = 0.0,
                    literPerJiwa = 0.0,
                    jambanBerfungsi = 0,
                    jumlahJamban = 0,
                    bilikAmanPerempuan = 0,
                    bilikAmanAnak = 0,
                    pendingSyncCount = 0
                )
            } else {
                val rasio = latest.totalPengungsi.toDouble() / latest.jambanBerfungsi.coerceAtLeast(1)
                val liter = latest.airBersihLiterPerHari / latest.totalPengungsi.coerceAtLeast(1)
                WashPoskoRingkasan(
                    poskoId = poskoId,
                    latestWash = latest,
                    statusWash = hitungStatusWash(latest),
                    rasioJamban = rasio,
                    literPerJiwa = liter,
                    jambanBerfungsi = latest.jambanBerfungsi,
                    jumlahJamban = latest.jumlahJamban,
                    bilikAmanPerempuan = latest.bilikAmanPerempuan,
                    bilikAmanAnak = latest.bilikAmanAnak,
                    pendingSyncCount = logs.count { it.syncStatus == "PENDING_RELAY" }
                )
            }
        }
    }

    fun getRingkasanDapurFlow(
        poskoId: String,
        jumlahBalita: Int = 0,
        jumlahIbuMenyusui: Int = 0,
        jumlahLansia: Int = 0
    ): Flow<DapurUmumRingkasan> {
        return dao.getDapurByPoskoFlow(poskoId).map { logs ->
            val latest = logs.firstOrNull()
            DapurUmumRingkasan(
                poskoId = poskoId,
                latestLog = latest,
                totalPorsiHarian = latest?.let { hitungTotalPorsi(it) } ?: 0,
                totalPorsiKeseluruhan = logs.sumOf { hitungTotalPorsi(it) },
                totalBayiMpasi = latest?.porsiBayiMpasi ?: 0,
                totalIbuMenyusui = latest?.porsiIbuMenyusui ?: 0,
                totalLansia = latest?.porsiLansia ?: 0,
                peringatan = latest?.let {
                    cekPeringatanDapur(it, jumlahBalita, jumlahIbuMenyusui, jumlahLansia)
                } ?: emptyList(),
                jumlahLog = logs.size,
                pendingSyncCount = logs.count { it.syncStatus == "PENDING_RELAY" }
            )
        }
    }
}
