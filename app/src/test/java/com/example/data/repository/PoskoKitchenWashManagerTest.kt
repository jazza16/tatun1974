package com.example.data.repository

import com.example.data.local.DapurUmumLogEntity
import com.example.data.local.PoskoKitchenWashDao
import com.example.data.local.WashPoskoDailyEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PoskoKitchenWashManagerTest {

    private class FakePoskoKitchenWashDao : PoskoKitchenWashDao {
        private val dapurList = MutableStateFlow<List<DapurUmumLogEntity>>(emptyList())
        private val washList = MutableStateFlow<List<WashPoskoDailyEntity>>(emptyList())

        override suspend fun upsertDapur(log: DapurUmumLogEntity) {
            dapurList.value = listOf(log) + dapurList.value.filterNot { it.logId == log.logId }
        }

        override suspend fun upsertWash(log: WashPoskoDailyEntity) {
            washList.value = listOf(log) + washList.value.filterNot { it.washId == log.washId }
        }

        override fun getDapurByPoskoFlow(poskoId: String): Flow<List<DapurUmumLogEntity>> =
            dapurList.map { items ->
                items.filter { it.poskoId == poskoId }.sortedByDescending { it.timestamp }
            }

        override fun getWashByPoskoFlow(poskoId: String): Flow<List<WashPoskoDailyEntity>> =
            washList.map { items ->
                items.filter { it.poskoId == poskoId }.sortedByDescending { it.timestamp }
            }

        override fun observeAllDapur(): Flow<List<DapurUmumLogEntity>> = dapurList

        override fun observeAllWash(): Flow<List<WashPoskoDailyEntity>> = washList

        override suspend fun getLatestWash(poskoId: String): WashPoskoDailyEntity? =
            washList.value.firstOrNull { it.poskoId == poskoId }

        override suspend fun getPendingDapur(): List<DapurUmumLogEntity> =
            dapurList.value.filter { it.syncStatus == "PENDING_RELAY" }

        override suspend fun getPendingWash(): List<WashPoskoDailyEntity> =
            washList.value.filter { it.syncStatus == "PENDING_RELAY" }

        override suspend fun updateDapurSync(logId: String, status: String) {
            dapurList.value = dapurList.value.map {
                if (it.logId == logId) it.copy(syncStatus = status) else it
            }
        }

        override suspend fun updateWashSync(washId: String, status: String) {
            washList.value = washList.value.map {
                if (it.washId == washId) it.copy(syncStatus = status) else it
            }
        }
    }

    @Test
    fun simpanDapur_and_ringkasanFlow_calculatePortionsAndVulnerableWarnings() = runBlocking {
        val dao = FakePoskoKitchenWashDao()
        val manager = PoskoKitchenWashManager(dao)

        val saved = manager.simpanDapur(
            DapurUmumLogEntity(
                logId = "",
                poskoId = "POSKO_AIR_DIKIT",
                tanggal = 1_765_000_000_000L,
                porsiPagi = 120,
                porsiSiang = 130,
                porsiMalam = 125,
                porsiBayiMpasi = 0,
                porsiIbuMenyusui = 5,
                porsiLansia = 0,
                petugasNip = "197401282006041006",
                petugasName = "HITATUN ARAZAK"
            )
        )

        assertTrue(saved.logId.startsWith("DPR-"))
        assertEquals("PENDING_RELAY", saved.syncStatus)

        val ringkasan = manager.getRingkasanDapurFlow(
            poskoId = "POSKO_AIR_DIKIT",
            jumlahBalita = 6,
            jumlahIbuMenyusui = 3,
            jumlahLansia = 4
        ).first()

        assertEquals(375, ringkasan.totalPorsiHarian)
        assertEquals(375, ringkasan.totalPorsiKeseluruhan)
        assertEquals(1, ringkasan.pendingSyncCount)
        assertEquals(2, ringkasan.peringatan.size)
        assertTrue(ringkasan.peringatan.any { it.contains("Balita", ignoreCase = true) })
        assertTrue(ringkasan.peringatan.any { it.contains("Lansia", ignoreCase = true) })
    }

    @Test
    fun hitungStatusWash_followsSphereThresholds() {
        val dao = FakePoskoKitchenWashDao()
        val manager = PoskoKitchenWashManager(dao)

        val aman = WashPoskoDailyEntity(
            washId = "W1",
            poskoId = "P1",
            tanggal = 1_765_000_000_000L,
            totalPengungsi = 60,
            jumlahJamban = 4,
            jambanBerfungsi = 4, // 15 org/jamban <= 20
            airBersihLiterPerHari = 1200.0, // 20 L/jiwa >= 15
            bilikAmanPerempuan = 2,
            bilikAmanAnak = 1,
            tempatSampahTerpisah = true,
            pengelolaanLimbahMedis = false,
            petugasNip = "197401282006041006",
            petugasName = "Petugas"
        )
        assertEquals("AMAN", manager.hitungStatusWash(aman))

        val waspada = aman.copy(airBersihLiterPerHari = 720.0) // 12 L/jiwa -> between 10 and 15
        assertEquals("WASPADA", manager.hitungStatusWash(waspada))

        val kritisAir = aman.copy(airBersihLiterPerHari = 540.0) // 9 L/jiwa < 10
        assertEquals("KRITIS", manager.hitungStatusWash(kritisAir))

        val kritisJamban = aman.copy(jambanBerfungsi = 2) // 30 org/jamban > 25
        assertEquals("KRITIS", manager.hitungStatusWash(kritisJamban))

        val kritisNol = aman.copy(jambanBerfungsi = 0)
        assertEquals("KRITIS", manager.hitungStatusWash(kritisNol))
    }

    @Test
    fun simpanWash_exposesSafeBoothAlertCountsAndPendingSync() = runBlocking {
        val dao = FakePoskoKitchenWashDao()
        val manager = PoskoKitchenWashManager(dao)

        val saved = manager.simpanWash(
            WashPoskoDailyEntity(
                washId = "",
                poskoId = "POSKO_TERAMANG",
                tanggal = 1_765_000_000_000L,
                totalPengungsi = 100,
                jumlahJamban = 5,
                jambanBerfungsi = 5,
                airBersihLiterPerHari = 1500.0,
                bilikAmanPerempuan = 0,
                bilikAmanAnak = 1,
                tempatSampahTerpisah = true,
                pengelolaanLimbahMedis = true,
                kondisiMck = "BAIK",
                petugasNip = "197401282006041006",
                petugasName = "Petugas WASH"
            )
        )

        assertTrue(saved.washId.startsWith("WSH-"))
        val summary = manager.getRingkasanWashFlow("POSKO_TERAMANG").first()
        assertEquals("AMAN", summary.statusWash)
        assertEquals(20.0, summary.rasioJamban, 0.01)
        assertEquals(15.0, summary.literPerJiwa, 0.01)
        assertEquals(0, summary.bilikAmanPerempuan)
        assertEquals(1, summary.pendingSyncCount)
    }
}
