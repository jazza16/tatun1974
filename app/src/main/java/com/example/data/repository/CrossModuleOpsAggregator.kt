package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.model.AidFulfillmentStatus
import com.example.model.CommunityProgramType
import com.example.model.CrossModuleOpsSnapshot
import com.example.model.DestanaTier
import com.example.model.DrillStatus
import com.example.model.EvacPriorityTier
import com.example.model.EvacReadinessStatus
import com.example.model.HuntaraComplianceLevel
import com.example.model.HuntaraGedsiEvaluator
import com.example.model.InsuranceProgramType
import com.example.model.LivestockLivelihoodEvaluator
import com.example.model.MissingCaseStatus
import com.example.model.ReferralAgency
import com.example.model.ShelterVetReadiness
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Agregator reaktif lintas modul operasional menuju **Laporan Harian Pusdalops** (Sajian Informasi Pimpinan).
 *
 * Secara arsitektural **TIDAK mengakses `emergencyBudgetDao()`** sehingga penggunaan **BTT & DSP**
 * selalu terisolasi sebagai tanggung jawab keuangan spesifik.
 */
object CrossModuleOpsAggregator {

    fun observeSnapshot(context: Context): Flow<CrossModuleOpsSnapshot> {
        val appCtx = context.applicationContext ?: context
        val db = AppDatabase.getInstance(appCtx)
        val icsRepo = IncidentCommandRepository.getInstance(appCtx)

        val coreFlow = combine(
            icsRepo.incidentCommand,
            db.emergencyStatusCycleDao().observeAllLogs(),
            db.shelterFacilityDao().observeAllFacilities(),
            db.poskoHealthDao().getAllHealthDailyFlow(),
            db.poskoHealthDao().getAllPatientReferralsFlow()
        ) { cmd, cycleLogs, shelters, healthDaily, referrals ->
            CoreBundle(cmd, cycleLogs.size, shelters, healthDaily.size, referrals.size)
        }

        val humanitarianFlow = combine(
            db.poskoKitchenWashDao().observeAllDapur(),
            db.poskoKitchenWashDao().observeAllWash(),
            db.missingPersonRflDviDao().observeAllRecords(),
            db.huntaraGedsiDao().observeUnits(),
            db.huntaraGedsiDao().observeAids()
        ) { dapur, wash, rfl, huntara, aids ->
            HumanitarianBundle(dapur, wash, rfl, huntara, aids)
        }

        val gbvAndLivelihoodFlow = combine(
            db.huntaraGedsiDao().observeGbvReports(),
            db.livestockLivelihoodDao().observeShelters(),
            db.livestockLivelihoodDao().observeAssets(),
            db.livestockLivelihoodDao().observeFeedDistributions(),
            db.clusteredOpdDao().observeAllCoordinations()
        ) { gbv, lvkShelters, assets, feeds, opds ->
            GbvLivestockBundle(gbv.size, lvkShelters, assets, feeds.size, opds.size)
        }

        val recoveryFlow = combine(
            db.donationDao().observeAllDonations(),
            db.rehabilitationDao().observeAllRehab(),
            db.destanaKsbSpabDao().observeDestanaAssessments(),
            db.destanaKsbSpabDao().observeKsbSpabUnits(),
            db.destanaKsbSpabDao().observeDrillLogs()
        ) { donations, rehabs, destana, units, drills ->
            RecoveryAndResilienceBundle(donations.size, rehabs.size, destana, units, drills)
        }

        val evacPriorityFlow = db.vulnerableEvacPriorityDao().observeAll()

        return combine(coreFlow, humanitarianFlow, gbvAndLivelihoodFlow, recoveryFlow, evacPriorityFlow) { core, hum, gl, rec, evacList ->
            val cmd = core.cmd
            val shelterAlerts = core.shelters.count {
                it.overcapacityAlert || !it.cleanWaterStatus.equals("CUKUP", ignoreCase = true)
            }
            val totalPortions = hum.dapur.sumOf { it.porsiPagi + it.porsiSiang + it.porsiMalam }
            val specialPortions = hum.dapur.sumOf { it.porsiBayiMpasi + it.porsiIbuMenyusui + it.porsiLansia }
            val washAlerts = hum.wash.count { it.bilikAmanPerempuan <= 0 || it.bilikAmanAnak <= 0 }

            val activeMissing = hum.rfl.count {
                it.status == MissingCaseStatus.PENCARIAN_AKTIF.code ||
                    it.status == MissingCaseStatus.RUJUK_BASARNAS_SAR.code
            }
            val separatedChildren = hum.rfl.count {
                it.isChildUnder18 && it.status != MissingCaseStatus.REUNI_SELESAI.code
            }
            val antemortemReady = MissingPersonRflDviManager.countAntemortemReady(hum.rfl)
            val dviReferred = hum.rfl.count {
                it.referralAgency == ReferralAgency.DVI_POLRI.code ||
                    it.status == MissingCaseStatus.RUJUK_DVI_POLRI.code
            }
            val reunited = hum.rfl.count { it.status == MissingCaseStatus.REUNI_SELESAI.code }

            val huntaraCompliant = hum.huntara.count {
                HuntaraGedsiEvaluator.evaluateUnitCompliance(
                    it.floorAreaSqm, it.occupantCount, it.hasPrivacyPartition, it.hasVentilationLight
                ).level == HuntaraComplianceLevel.LAYAK_STANDAR
            }
            val aidsNeeded = hum.aids.filter { it.fulfillmentStatus != AidFulfillmentStatus.TERPENUHI.code }.sumOf { it.quantity }
            val aidsFulfilled = hum.aids.filter { it.fulfillmentStatus == AidFulfillmentStatus.TERPENUHI.code }.sumOf { it.quantity }

            val lvkCompliant = gl.shelters.count {
                LivestockLivelihoodEvaluator.evaluateShelterReadiness(
                    it.hasCleanWater, it.hasFeedSupply, it.hasVetAccess, it.hasHealthySickSegregation
                ) == ShelterVetReadiness.LAYAK_PERMENTAN_14
            }
            val lvkAlive = gl.shelters.sumOf { (it.headCount - it.deceasedCount).coerceAtLeast(0) }
            val lvkDead = gl.shelters.sumOf { it.deceasedCount }
            val assetUnits = gl.assets.sumOf { it.quantity }
            val insuredAssets = gl.assets.count { it.insuranceCode != InsuranceProgramType.BELUM_TERDAFTAR.code }

            CrossModuleOpsSnapshot(
                incidentName = cmd.incidentName,
                disasterStatus = cmd.status,
                activeSkNumber = cmd.skSkpdbNumber.ifBlank { cmd.skNumber },
                statusCycleLogsCount = core.cycleLogsCount,
                totalShelters = core.shelters.size,
                overcapacityOrWaterAlertShelters = shelterAlerts,
                totalHealthDailyReports = core.healthDailyCount,
                totalPatientReferrals = core.referralsCount,
                totalKitchenPortions = totalPortions,
                totalKitchenSpecialPortions = specialPortions,
                totalWashLogs = hum.wash.size,
                washSafeBoothAlertCount = washAlerts,
                rflActiveMissingCount = activeMissing,
                rflSeparatedChildrenCount = separatedChildren,
                rflAntemortemReadyCount = antemortemReady,
                rflDviReferredCount = dviReferred,
                rflReunitedCount = reunited,
                huntaraUnitsCount = hum.huntara.size,
                huntaraCompliantCount = huntaraCompliant,
                huntaraRampUnitsCount = hum.huntara.count { it.hasDisabilityRamp },
                huntaraCfsUnitsCount = hum.huntara.count { it.hasChildFriendlyAccess },
                disabilityAidsNeededQty = aidsNeeded,
                disabilityAidsFulfilledQty = aidsFulfilled,
                gbvAggregateReportCount = gl.gbvCount,
                livestockSheltersCount = gl.shelters.size,
                livestockCompliantSheltersCount = lvkCompliant,
                livestockAliveCount = lvkAlive,
                livestockDeceasedCount = lvkDead,
                livelihoodAssetsCount = assetUnits,
                livelihoodInsuredCount = insuredAssets,
                feedDistributionsCount = gl.feedsCount,
                opdCoordinationsCount = gl.opdsCount,
                donationRecordsCount = rec.donationsCount,
                rehabRecordsCount = rec.rehabsCount,
                destanaCount = rec.destana.size,
                destanaUtamaMadyaCount = rec.destana.count {
                    it.tierCode == DestanaTier.UTAMA.code || it.tierCode == DestanaTier.MADYA.code
                },
                ksbCount = rec.units.count { it.programTypeCode == CommunityProgramType.KSB.code },
                spabCount = rec.units.count { it.programTypeCode == CommunityProgramType.SPAB.code },
                communityDrillsCompletedCount = rec.drills.count { it.statusCode == DrillStatus.SELESAI_TERVERIFIKASI.code },
                vulnerableEvacTotalCount = evacList.size,
                vulnerableEvacP1Count = evacList.count { it.priorityTierCode == EvacPriorityTier.P1_MERAH.code },
                vulnerableEvacMedDeviceCount = evacList.count { it.needsMedicalDevice },
                vulnerableEvacSafeCount = evacList.count { it.evacStatusCode == EvacReadinessStatus.TEREVAKUASI_AMAN.code },
                generatedAtMillis = System.currentTimeMillis()
            )
        }
    }

    private data class CoreBundle(
        val cmd: IncidentCommandRecord,
        val cycleLogsCount: Int,
        val shelters: List<com.example.data.local.ShelterFacilityEntity>,
        val healthDailyCount: Int,
        val referralsCount: Int
    )

    private data class HumanitarianBundle(
        val dapur: List<com.example.data.local.DapurUmumLogEntity>,
        val wash: List<com.example.data.local.WashPoskoDailyEntity>,
        val rfl: List<com.example.data.local.MissingPersonRflDviEntity>,
        val huntara: List<com.example.data.local.HuntaraUnitEntity>,
        val aids: List<com.example.data.local.DisabilityAidNeedEntity>
    )

    private data class GbvLivestockBundle(
        val gbvCount: Int,
        val shelters: List<com.example.data.local.LivestockShelterEntity>,
        val assets: List<com.example.data.local.LivelihoodAssetEntity>,
        val feedsCount: Int,
        val opdsCount: Int
    )

    private data class RecoveryAndResilienceBundle(
        val donationsCount: Int,
        val rehabsCount: Int,
        val destana: List<com.example.data.local.DestanaAssessmentEntity>,
        val units: List<com.example.data.local.KsbSpabUnitEntity>,
        val drills: List<com.example.data.local.CommunityDrillLogEntity>
    )
}
