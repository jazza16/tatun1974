package com.example.data.jitupasna

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Ringkasan agregat Kerusakan (Damage) dan Kerugian (Loss) untuk satu sektor JITUPASNA.
 */
data class SectorSummary(
    val sektor: String,
    val totalDamage: Long,
    val totalLoss: Long,
    val jumlahItemDamage: Int,
    val jumlahItemLoss: Int
)

/**
 * Grand total lintas 5 sektor JITUPASNA sesuai Perka BNPB No. 15 Tahun 2011.
 */
data class GrandTotal(
    val totalDamageAllSectors: Long,
    val totalLossAllSectors: Long,
    val grandTotal: Long,
    val perSektor: Map<String, SectorSummary>
)

/**
 * Snapshot read-only kerusakan rumah dari modul DALA/Kaji Cepat (SSOT).
 * Digunakan sebagai adapter karena repositori tidak memiliki interface DalaDao terpisah.
 */
data class DalaHousingBaseline(
    val refId: String,
    val lokasi: String,
    val rusakBerat: Int,
    val rusakSedang: Int,
    val rusakRingan: Int,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val petugasNip: String = "",
    val petugasName: String = "Petugas DALA"
)

/**
 * Manajer logika bisnis dan agregasi offline-first untuk modul
 * JITUPASNA 5 Sektor (Damage vs Loss) — Perka BNPB 15/2011.
 *
 * Seluruh operasi tulis selalu disimpan ke Room dengan status `PENDING_RELAY`
 * terlebih dahulu. Relai ke Firestore dijalankan melalui [JitupasnaSyncManager].
 */
class JitupasnaManager(
    private val dao: JitupasnaDao,
    private val firestore: FirebaseFirestore,
    private val dalaHousingProvider: (suspend (String) -> DalaHousingBaseline?)? = null
) {

    fun createSyncManager(context: Context? = null): JitupasnaSyncManager {
        return JitupasnaSyncManager(
            dao = dao,
            firestore = firestore,
            context = context
        )
    }

    suspend fun simpanDamage(damage: JitupasnaDamageEntity): JitupasnaDamageEntity {
        val normalizedSektor = damage.sektor.trim().uppercase()
        require(normalizedSektor in VALID_SECTORS) {
            "Sektor damage tidak valid: '${damage.sektor}'. Harus salah satu dari 5 sektor JITUPASNA."
        }
        require(damage.volume.isFinite() && damage.volume > 0.0) {
            "Volume kerusakan harus lebih besar dari 0."
        }
        require(damage.nilaiKerusakan >= 0L) {
            "Nilai kerusakan tidak boleh negatif."
        }

        val resolvedId = damage.damageId.trim().ifBlank { UUID.randomUUID().toString() }
        val toSave = damage.copy(
            damageId = resolvedId,
            sektor = normalizedSektor,
            syncStatus = SYNC_PENDING_RELAY
        )
        dao.upsertDamage(toSave)
        return toSave
    }

    suspend fun simpanLoss(loss: JitupasnaLossEntity): JitupasnaLossEntity {
        val normalizedSektor = loss.sektor.trim().uppercase()
        require(normalizedSektor in VALID_SECTORS) {
            "Sektor loss tidak valid: '${loss.sektor}'. Harus salah satu dari 5 sektor JITUPASNA."
        }
        require(loss.jumlahTerdampak > 0) {
            "Jumlah terdampak harus lebih besar dari 0."
        }
        require(loss.durasiHari > 0) {
            "Durasi hari kerugian harus lebih besar dari 0."
        }
        require(loss.nilaiKerugianPerHari >= 0L) {
            "Nilai kerugian per hari tidak boleh negatif."
        }

        val computedTotal = if (loss.nilaiKerugianTotal > 0L) {
            loss.nilaiKerugianTotal
        } else {
            loss.jumlahTerdampak.toLong() * loss.durasiHari.toLong() * loss.nilaiKerugianPerHari
        }
        val resolvedId = loss.lossId.trim().ifBlank { UUID.randomUUID().toString() }
        val toSave = loss.copy(
            lossId = resolvedId,
            sektor = normalizedSektor,
            nilaiKerugianTotal = computedTotal,
            syncStatus = SYNC_PENDING_RELAY
        )
        dao.upsertLoss(toSave)
        return toSave
    }

    suspend fun hapusDamage(damageId: String) {
        dao.deleteDamage(damageId)
    }

    suspend fun hapusLoss(lossId: String) {
        dao.deleteLoss(lossId)
    }

    fun getTotalDamageFlow(incidentId: String): Flow<Long> {
        return dao.getTotalDamageFlow(incidentId).map { it ?: 0L }
    }

    fun getTotalLossFlow(incidentId: String): Flow<Long> {
        return dao.getTotalLossFlow(incidentId).map { it ?: 0L }
    }

    fun getRingkasanPerSektorFlow(incidentId: String): Flow<Map<String, SectorSummary>> {
        val damageTotalBySectorFlow: Flow<Map<String, Long>> = combine(
            ALL_SECTORS.map { sektor ->
                dao.getDamageBySectorTotalFlow(incidentId, sektor).map { sektor to (it ?: 0L) }
            }
        ) { entries -> entries.toMap() }

        val lossTotalBySectorFlow: Flow<Map<String, Long>> = combine(
            ALL_SECTORS.map { sektor ->
                dao.getLossBySectorTotalFlow(incidentId, sektor).map { sektor to (it ?: 0L) }
            }
        ) { entries -> entries.toMap() }

        val damageCountBySectorFlow: Flow<Map<String, Int>> =
            dao.getDamageByIncidentFlow(incidentId).map { list ->
                list.groupingBy { it.sektor.trim().uppercase() }.eachCount()
            }

        val lossCountBySectorFlow: Flow<Map<String, Int>> =
            dao.getLossByIncidentFlow(incidentId).map { list ->
                list.groupingBy { it.sektor.trim().uppercase() }.eachCount()
            }

        return combine(
            damageTotalBySectorFlow,
            lossTotalBySectorFlow,
            damageCountBySectorFlow,
            lossCountBySectorFlow
        ) { damageTotals, lossTotals, damageCounts, lossCounts ->
            linkedMapOf<String, SectorSummary>().apply {
                for (sektor in ALL_SECTORS) {
                    put(
                        sektor,
                        SectorSummary(
                            sektor = sektor,
                            totalDamage = damageTotals[sektor] ?: 0L,
                            totalLoss = lossTotals[sektor] ?: 0L,
                            jumlahItemDamage = damageCounts[sektor] ?: 0,
                            jumlahItemLoss = lossCounts[sektor] ?: 0
                        )
                    )
                }
            }
        }
    }

    fun getGrandTotalFlow(incidentId: String): Flow<GrandTotal> {
        return getRingkasanPerSektorFlow(incidentId).map { perSektor ->
            val totalDamage = perSektor.values.sumOf { it.totalDamage }
            val totalLoss = perSektor.values.sumOf { it.totalLoss }
            GrandTotal(
                totalDamageAllSectors = totalDamage,
                totalLossAllSectors = totalLoss,
                grandTotal = totalDamage + totalLoss,
                perSektor = perSektor
            )
        }
    }

    fun isJitupasnaComplete(incidentId: String): Flow<Boolean> {
        return getRingkasanPerSektorFlow(incidentId).map { perSektor ->
            ALL_SECTORS.all { sektor ->
                val summary = perSektor[sektor]
                summary != null && summary.jumlahItemDamage >= 1 && summary.jumlahItemLoss >= 1
            }
        }
    }

    /**
     * Membaca baseline kerusakan rumah (RB/RS/RR) dari DALA secara read-only lalu
     * mengonversinya menjadi entri Damage sektor `PERMUKIMAN` / sub-sektor `RUMAH`.
     * Tidak pernah mengubah data sumber DALA.
     *
     * @return jumlah item Damage yang berhasil disinkronkan ke tabel `jitupasna_damage`.
     */
    suspend fun tarikDariDala(incidentId: String): Int {
        val baseline = dalaHousingProvider?.invoke(incidentId) ?: return 0
        val sanitizedIncident = incidentId.trim().replace(Regex("[^A-Za-z0-9_-]"), "_")
        val sanitizedRef = baseline.refId.trim().ifBlank { "SSOT" }
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
        val now = System.currentTimeMillis()

        val categories = listOf(
            Triple("RB", "Rumah Rusak Berat (SSOT DALA)", baseline.rusakBerat to UNIT_COST_RUMAH_RB),
            Triple("RS", "Rumah Rusak Sedang (SSOT DALA)", baseline.rusakSedang to UNIT_COST_RUMAH_RS),
            Triple("RR", "Rumah Rusak Ringan (SSOT DALA)", baseline.rusakRingan to UNIT_COST_RUMAH_RR)
        )

        var syncedCount = 0
        for ((code, note, qtyAndCost) in categories) {
            val (count, unitCost) = qtyAndCost
            if (count <= 0) continue

            val entity = JitupasnaDamageEntity(
                damageId = "DALA_${sanitizedIncident}_${sanitizedRef}_$code",
                incidentId = incidentId,
                sektor = JitupasnaSektor.PERMUKIMAN,
                subSektor = SUB_SEKTOR_RUMAH,
                lokasi = baseline.lokasi,
                latitude = baseline.latitude,
                longitude = baseline.longitude,
                volume = count.toDouble(),
                satuan = SATUAN_UNIT,
                nilaiKerusakan = count.toLong() * unitCost,
                sumberData = SUMBER_DATA_DALA,
                dalaRefId = baseline.refId,
                fotoUri = null,
                catatan = note,
                petugasNip = baseline.petugasNip,
                petugasName = baseline.petugasName,
                timestamp = now,
                syncStatus = SYNC_PENDING_RELAY
            )
            dao.upsertDamage(entity)
            syncedCount++
        }
        return syncedCount
    }

    companion object {
        val ALL_SECTORS: List<String> = listOf(
            JitupasnaSektor.PERMUKIMAN,
            JitupasnaSektor.INFRASTRUKTUR,
            JitupasnaSektor.EKONOMI_PRODUKTIF,
            JitupasnaSektor.SOSIAL,
            JitupasnaSektor.LINTAS_SEKTOR
        )
        val VALID_SECTORS: Set<String> = ALL_SECTORS.toSet()

        const val SYNC_PENDING_RELAY = "PENDING_RELAY"
        const val SYNC_SENT_CLOUD = "SENT_CLOUD"

        const val SUMBER_DATA_DALA = "DALA"
        const val SUB_SEKTOR_RUMAH = "RUMAH"
        const val SATUAN_UNIT = "unit"

        // Standar estimasi biaya satuan perbaikan rumah (Perban 6/2017, selaras SSOT repo)
        const val UNIT_COST_RUMAH_RB = 50_000_000L
        const val UNIT_COST_RUMAH_RS = 25_000_000L
        const val UNIT_COST_RUMAH_RR = 10_000_000L
    }
}
