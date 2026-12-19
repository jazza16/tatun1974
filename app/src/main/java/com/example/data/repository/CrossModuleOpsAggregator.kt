package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.model.AidFulfillmentStatus
import com.example.model.BkoDeploymentStatus
import com.example.model.CommunityProgramType
import com.example.model.CrossModuleOpsSnapshot
import com.example.model.DestanaTier
import com.example.model.DrillStatus
import com.example.model.EvacPriorityTier
import com.example.model.ExternalTaskStatus
import com.example.model.EwsAlertStatus
import com.example.model.EvacReadinessStatus
import com.example.model.HuntaraComplianceLevel
import com.example.model.HuntaraGedsiEvaluator
import com.example.model.InsuranceProgramType
import com.example.model.JitupasnaVerificationStatus
import com.example.model.LivestockLivelihoodEvaluator
import com.example.model.MissingCaseStatus
import com.example.model.R3pProgramStatus
import com.example.model.ReferralAgency
import com.example.model.RoadBlockStatus
import com.example.model.SarGridStatus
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

        val evacAndJitupasnaFlow = combine(
            db.vulnerableEvacPriorityDao().observeAll(),
            db.jitupasnaDao().observeDamages(),
            db.jitupasnaDao().observeLosses(),
            db.r3pHuntapDao().observePrograms(),
            db.r3pHuntapDao().observeHuntaps()
        ) { evacList, jtpDamages, jtpLosses, r3pPrograms, huntaps ->
            PostRecoveryBundle(evacList, jtpDamages, jtpLosses, r3pPrograms, huntaps)
        }

        val ewsFlow = combine(
            db.ewsTelemetryDao().observeSensors(),
            db.ewsTelemetryDao().observeRecentReadings(),
            db.dynamicRoutingAndSarDao().observeRoadBlocks(),
            db.dynamicRoutingAndSarDao().observeSarGrids()
        ) { ewsSensors, ewsReadings, roadBlocks, sarGrids ->
            EwsBundle(ewsSensors, ewsReadings.size, roadBlocks, sarGrids)
        }

        val interopFlow = combine(
            db.externalClusterPortalDao().observeTasks(),
            db.externalClusterPortalDao().observeBkoLogs(),
            db.tacticalMeshRelayDao().observePackets(),
            db.dibiExportAuditDao().observeExports()
        ) { extTasks, extBko, meshPackets, dibiLogs ->
            InteropBundle(
                externalTasksActiveCount = extTasks.count { it.statusCode != ExternalTaskStatus.COMPLETED.code },
                externalBkoPersonnelCount = extBko.filter { it.statusCode == BkoDeploymentStatus.ACTIVE_BKO.code }.sumOf { it.personnelCount },
                meshRelayPendingCount = meshPackets.count { it.syncStatus != "SENT_CLOUD" },
                dibiExportsCount = dibiLogs.size
            )
        }

        val combinedOpsFlow = combine(coreFlow, humanitarianFlow, gbvAndLivelihoodFlow, recoveryFlow, evacAndJitupasnaFlow) { core, hum, gl, rec, postRec ->
            OpsIntermediateBundle(core, hum, gl, rec, postRec)
        }

        return combine(combinedOpsFlow, ewsFlow, interopFlow) { ops, ews, interop ->
            val core = ops.core
            val hum = ops.hum
            val gl = ops.gl
            val rec = ops.rec
            val postRec = ops.postRec
            val evacList = postRec.evacList
            val jtpDamages = postRec.jtpDamages
            val jtpLosses = postRec.jtpLosses
            val r3pPrograms = postRec.r3pPrograms
            val huntaps = postRec.huntaps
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
                jitupasnaDamageCount = jtpDamages.size,
                jitupasnaLossCount = jtpLosses.size,
                jitupasnaDamageRupiah = jtpDamages.sumOf { it.damageValueRupiah.coerceAtLeast(0L) },
                jitupasnaLossRupiah = jtpLosses.sumOf { it.lossValueRupiah.coerceAtLeast(0L) },
                jitupasnaVerifiedCount = jtpDamages.count {
                    it.statusCode == JitupasnaVerificationStatus.TERVERIFIKASI_DALA.code ||
                        it.statusCode == JitupasnaVerificationStatus.MASUK_R3P.code
                } + jtpLosses.count {
                    it.statusCode == JitupasnaVerificationStatus.TERVERIFIKASI_DALA.code ||
                        it.statusCode == JitupasnaVerificationStatus.MASUK_R3P.code
                },
                r3pProgramCount = r3pPrograms.size,
                r3pCompletedProgramCount = r3pPrograms.count { it.statusCode == R3pProgramStatus.SELESAI.code },
                huntapSiteCount = huntaps.size,
                huntapCompletedUnitCount = huntaps.sumOf { it.completedUnits.coerceAtLeast(0) },
                huntapTargetUnitCount = huntaps.sumOf { it.targetUnits.coerceAtLeast(0) },
                ewsTotalSensors = ews.sensors.size,
                ewsActiveAlertCount = ews.sensors.count {
                    val st = EwsAlertStatus.fromCode(it.statusCode)
                    st == EwsAlertStatus.WASPADA || st == EwsAlertStatus.SIAGA || st == EwsAlertStatus.AWAS
                },
                ewsAwasCount = ews.sensors.count { EwsAlertStatus.fromCode(it.statusCode) == EwsAlertStatus.AWAS },
                ewsReadingHistoryCount = ews.readingsCount,
                activeRoadBlocksCount = ews.roadBlocks.count { RoadBlockStatus.fromCode(it.statusCode) == RoadBlockStatus.ACTIVE_BLOCKED },
                sarActiveGridsCount = ews.sarGrids.count { SarGridStatus.fromCode(it.statusCode) == SarGridStatus.SEARCHING },
                sarTotalVictimFoundCount = ews.sarGrids.sumOf { it.victimFoundCount.coerceAtLeast(0) },
                externalTasksActiveCount = interop.externalTasksActiveCount,
                externalBkoPersonnelCount = interop.externalBkoPersonnelCount,
                meshRelayPendingCount = interop.meshRelayPendingCount,
                dibiExportsCount = interop.dibiExportsCount,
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

    private data class PostRecoveryBundle(
        val evacList: List<com.example.data.local.VulnerableEvacPriorityEntity>,
        val jtpDamages: List<com.example.data.local.JitupasnaDamageEntity>,
        val jtpLosses: List<com.example.data.local.JitupasnaLossEntity>,
        val r3pPrograms: List<com.example.data.local.R3pProgramEntity>,
        val huntaps: List<com.example.data.local.HuntapProgressEntity>
    )

    private data class EwsBundle(
        val sensors: List<com.example.data.local.EwsSensorEntity>,
        val readingsCount: Int,
        val roadBlocks: List<com.example.data.local.RoadBlockReportEntity>,
        val sarGrids: List<com.example.data.local.SarSearchGridEntity>
    )

    private data class InteropBundle(
        val externalTasksActiveCount: Int,
        val externalBkoPersonnelCount: Int,
        val meshRelayPendingCount: Int,
        val dibiExportsCount: Int
    )

    private data class OpsIntermediateBundle(
        val core: CoreBundle,
        val hum: HumanitarianBundle,
        val gl: GbvLivestockBundle,
        val rec: RecoveryAndResilienceBundle,
        val postRec: PostRecoveryBundle
    )
}
