package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.jitupasna.JitupasnaDamageEntity as JitupasnaFiveSectorDamageEntity
import com.example.data.jitupasna.JitupasnaDao as JitupasnaFiveSectorDao
import com.example.data.jitupasna.JitupasnaLossEntity as JitupasnaFiveSectorLossEntity
import com.example.data.fielddoc.FieldDocDailyReportLinkEntity
import com.example.data.fielddoc.FieldDocDao
import com.example.data.fielddoc.FieldDocumentationEntity
import com.example.data.meshchat.MeshChatDao
import com.example.data.meshchat.MeshChatMessageEntity
import com.example.data.shift.PUSShiftsEntity
import com.example.data.shift.ShiftChecklistEntity
import com.example.data.shift.ShiftDao
import com.example.data.fcm.FcmTokenDao
import com.example.data.fcm.FcmTokenEntity

@Database(
    entities = [
        LaporanHarianEntity::class,
        LogKomunikasiEntity::class,
        LaporanWargaEntity::class,
        WeatherCacheEntity::class,
        FavoriteDistrictEntity::class,
        CommunityReportEntity::class,
        HistoricalWeatherEntity::class,
        CitizenDisasterReportEntity::class,
        HazardRiskZoneEntity::class,
        Personnel::class,
        PersonnelAuditLogEntity::class,
        SyncConflictLogEntity::class,
        OfficerNoteEntity::class,
        OfficerCredentialEntity::class,
        DistribusiLogistikEntity::class,
        KarhutlaHotspotEntity::class,
        EmergencyGoBagItemEntity::class,
        OfflineEvacuationSopEntity::class,
        TacticalMeshPacketEntity::class,
        ShelterHealthDailyEntity::class,
        ShelterMedicineStockEntity::class,
        PatientReferralEntity::class,
        PsychosocialLogEntity::class,
        ShelterFacilityEntity::class,
        ClusteredOpdCoordinationEntity::class,
        RehabilitationProgressEntity::class,
        DonationRecordEntity::class,
        PublicTransparencySummaryEntity::class,
        DonationEntity::class,
        DapurUmumLogEntity::class,
        WashPoskoDailyEntity::class,
        EmergencyStatusCycleLogEntity::class,
        MissingPersonRflDviEntity::class,
        EmergencyBudgetPlanEntity::class,
        EmergencyBudgetExpenseEntity::class,
        HuntaraUnitEntity::class,
        DisabilityAidNeedEntity::class,
        GbvProtectionReportEntity::class,
        LivestockShelterEntity::class,
        LivelihoodAssetEntity::class,
        LivestockFeedDistributionEntity::class,
        DestanaAssessmentEntity::class,
        KsbSpabUnitEntity::class,
        CommunityDrillLogEntity::class,
        VulnerableEvacPriorityEntity::class,
        JitupasnaDamageEntity::class,
        JitupasnaLossEntity::class,
        R3pProgramEntity::class,
        HuntapProgressEntity::class,
        EwsSensorEntity::class,
        EwsReadingHistoryEntity::class,
        RoadBlockReportEntity::class,
        SarSearchGridEntity::class,
        FamilyReunionQueryEntity::class,
        KrbZoneCacheEntity::class,
        EvacuationRouteCacheEntity::class,
        ExternalClusterAccountEntity::class,
        ExternalClusterTaskEntity::class,
        ExternalBkoLogEntity::class,
        TacticalMeshRelayPacketEntity::class,
        DibiExportAuditEntity::class,
        SlaDelegationMandateEntity::class,
        SlaDelegationStandbyEntity::class,
        EofficeArchiveEntity::class,
        MeshChatMessageEntity::class,
        JitupasnaFiveSectorDamageEntity::class,
        JitupasnaFiveSectorLossEntity::class,
        FieldDocumentationEntity::class,
        FieldDocDailyReportLinkEntity::class,
        PUSShiftsEntity::class,
        ShiftChecklistEntity::class,
        FcmTokenEntity::class
    ],
    version = 48,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun laporanHarianDao(): LaporanHarianDao
    abstract fun laporanWargaDao(): LaporanWargaDao
    abstract fun weatherDao(): WeatherDao
    abstract fun personnelDao(): PersonnelDao
    abstract fun auditLogDao(): PersonnelAuditLogDao
    abstract fun syncConflictLogDao(): SyncConflictLogDao
    abstract fun noteDao(): NoteDao
    abstract fun credentialDao(): OfficerCredentialDao
    abstract fun karhutlaHotspotDao(): KarhutlaHotspotDao
    abstract fun citizenPreparednessDao(): CitizenPreparednessDao
    abstract fun tacticalMeshPacketDao(): TacticalMeshPacketDao
    abstract fun poskoHealthDao(): PoskoHealthDao
    abstract fun shelterFacilityDao(): ShelterFacilityDao
    abstract fun clusteredOpdDao(): ClusteredOpdDao
    abstract fun rehabilitationDao(): RehabilitationDao
    abstract fun donationDao(): DonationDao
    abstract fun publicTransparencyDao(): PublicTransparencyDao
    abstract fun donationEntityDao(): DonationEntityDao
    abstract fun poskoKitchenWashDao(): PoskoKitchenWashDao
    abstract fun emergencyStatusCycleDao(): EmergencyStatusCycleDao
    abstract fun missingPersonRflDviDao(): MissingPersonRflDviDao
    abstract fun emergencyBudgetDao(): EmergencyBudgetDao
    abstract fun huntaraGedsiDao(): HuntaraGedsiDao
    abstract fun livestockLivelihoodDao(): LivestockLivelihoodDao
    abstract fun destanaKsbSpabDao(): DestanaKsbSpabDao
    abstract fun vulnerableEvacPriorityDao(): VulnerableEvacPriorityDao
    abstract fun jitupasnaDao(): JitupasnaDao
    abstract fun r3pHuntapDao(): R3pHuntapDao
    abstract fun ewsTelemetryDao(): EwsTelemetryDao
    abstract fun dynamicRoutingAndSarDao(): DynamicRoutingAndSarDao
    abstract fun externalClusterPortalDao(): ExternalClusterPortalDao
    abstract fun tacticalMeshRelayDao(): TacticalMeshRelayDao
    abstract fun dibiExportAuditDao(): DibiExportAuditDao
    abstract fun slaDelegationDao(): SlaDelegationDao
    abstract fun eofficeArchiveDao(): EofficeArchiveDao
    abstract fun meshChatDao(): MeshChatDao
    abstract fun jitupasnaFiveSectorDao(): JitupasnaFiveSectorDao
    abstract fun fieldDocDao(): FieldDocDao
    abstract fun shiftDao(): ShiftDao
    abstract fun fcmTokenDao(): FcmTokenDao

    companion object {
        private const val TAG = "AppDatabase"
        const val DATABASE_NAME = "sipagar_database"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_9_10 = object : androidx.room.migration.Migration(9, 10) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sos_offline_queue` (
                        `idempotencyKey` TEXT NOT NULL,
                        `ticketId` TEXT NOT NULL,
                        `reporterName` TEXT NOT NULL,
                        `reporterNikOrPhone` TEXT NOT NULL,
                        `emergencyType` TEXT NOT NULL,
                        `emergencyNotes` TEXT NOT NULL,
                        `districtName` TEXT NOT NULL,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `gpsAccuracyMeters` REAL,
                        `gpsSource` TEXT NOT NULL,
                        `batteryLevel` INTEGER NOT NULL,
                        `isCharging` INTEGER NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `assignedTrcTeam` TEXT NOT NULL,
                        `handledByOfficerName` TEXT NOT NULL,
                        `handledByOfficerNip` TEXT NOT NULL,
                        `handledByOfficerRole` TEXT NOT NULL,
                        `isSyncedToCloud` INTEGER NOT NULL,
                        `retryCount` INTEGER NOT NULL,
                        PRIMARY KEY(`idempotencyKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_10_11 = object : androidx.room.migration.Migration(10, 11) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `sos_offline_queue` ADD COLUMN `deviceId` TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        private val MIGRATION_11_12 = object : androidx.room.migration.Migration(11, 12) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `sos_offline_queue`")
            }
        }

        private val MIGRATION_12_13 = object : androidx.room.migration.Migration(12, 13) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                addColumnIfNotExists(db, "citizen_disaster_reports", "proofPhotoUri", "TEXT")
            }
        }

        private val MIGRATION_13_14 = object : androidx.room.migration.Migration(13, 14) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `laporan_harian` ADD COLUMN `fotoBuktiTrcUri` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `laporan_harian` ADD COLUMN `catatanTindakLanjutTrc` TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_14_15 = object : androidx.room.migration.Migration(14, 15) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `laporan_harian` ADD COLUMN `referensiCapBmkg` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `laporan_harian` ADD COLUMN `ringkasanAnomali30Hari` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `laporan_harian` ADD COLUMN `ringkasanTmaSungai` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `laporan_harian` ADD COLUMN `referensiGempaBmkg` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `laporan_harian` ADD COLUMN `statusKalibrasiData` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `laporan_harian` ADD COLUMN `waktuSinkronDataResmi` TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_15_16 = object : androidx.room.migration.Migration(15, 16) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tactical_mesh_packets` (
                        `packetId` TEXT NOT NULL,
                        `trcId` TEXT NOT NULL,
                        `senderName` TEXT NOT NULL,
                        `senderRole` TEXT NOT NULL,
                        `lat` REAL NOT NULL,
                        `lon` REAL NOT NULL,
                        `status` TEXT NOT NULL,
                        `pesan` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `sessionKey` TEXT NOT NULL,
                        `relayStatus` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `relayAttempts` INTEGER NOT NULL,
                        `relayedAt` INTEGER,
                        PRIMARY KEY(`packetId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_16_22 = object : Migration(16, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureCitizenDisasterReportsSchema(db)
            }
        }

        private val MIGRATION_22_23 = object : androidx.room.migration.Migration(22, 23) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `donations` (
                        `donationId` TEXT NOT NULL,
                        `donorName` TEXT NOT NULL,
                        `donorOrg` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `amountOrQty` REAL NOT NULL,
                        `unit` TEXT NOT NULL,
                        `receivedAt` INTEGER NOT NULL,
                        `receivedByNip` TEXT NOT NULL,
                        `targetIncidentId` TEXT NOT NULL,
                        `receiptNo` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`donationId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_23_24 = object : androidx.room.migration.Migration(23, 24) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `dapur_umum_logs` (
                        `logId` TEXT NOT NULL,
                        `poskoId` TEXT NOT NULL,
                        `tanggal` INTEGER NOT NULL,
                        `porsiPagi` INTEGER NOT NULL,
                        `porsiSiang` INTEGER NOT NULL,
                        `porsiMalam` INTEGER NOT NULL,
                        `porsiBayiMpasi` INTEGER NOT NULL,
                        `porsiIbuMenyusui` INTEGER NOT NULL,
                        `porsiLansia` INTEGER NOT NULL,
                        `bahanBakuHarian` TEXT,
                        `kebutuhanBahanKurang` TEXT,
                        `petugasNip` TEXT NOT NULL,
                        `petugasName` TEXT NOT NULL,
                        `catatan` TEXT,
                        `timestamp` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`logId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `wash_posko_daily` (
                        `washId` TEXT NOT NULL,
                        `poskoId` TEXT NOT NULL,
                        `tanggal` INTEGER NOT NULL,
                        `totalPengungsi` INTEGER NOT NULL,
                        `jumlahJamban` INTEGER NOT NULL,
                        `jambanBerfungsi` INTEGER NOT NULL,
                        `airBersihLiterPerHari` REAL NOT NULL,
                        `bilikAmanPerempuan` INTEGER NOT NULL,
                        `bilikAmanAnak` INTEGER NOT NULL,
                        `tempatSampahTerpisah` INTEGER NOT NULL,
                        `pengelolaanLimbahMedis` INTEGER NOT NULL,
                        `kondisiMck` TEXT,
                        `petugasNip` TEXT NOT NULL,
                        `petugasName` TEXT NOT NULL,
                        `catatan` TEXT,
                        `timestamp` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`washId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_24_25 = object : androidx.room.migration.Migration(24, 25) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `emergency_status_cycle_logs` (
                        `cycleId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `actionType` TEXT NOT NULL,
                        `phaseCode` TEXT NOT NULL,
                        `phaseLabel` TEXT NOT NULL,
                        `skNumber` TEXT NOT NULL,
                        `skDateIso` TEXT NOT NULL,
                        `startDateIso` TEXT NOT NULL,
                        `endDateIso` TEXT NOT NULL,
                        `durationDays` INTEGER NOT NULL,
                        `extensionNumber` INTEGER NOT NULL,
                        `legalBasisSummary` TEXT NOT NULL,
                        `rationale` TEXT NOT NULL,
                        `sarEvaluated` INTEGER NOT NULL,
                        `decidedByName` TEXT NOT NULL,
                        `decidedByNip` TEXT NOT NULL,
                        `decidedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`cycleId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_25_26 = object : androidx.room.migration.Migration(25, 26) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `missing_person_rfl_dvi_records` (
                        `caseId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `caseCategory` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `fullName` TEXT NOT NULL,
                        `ageYears` INTEGER NOT NULL,
                        `gender` TEXT NOT NULL,
                        `isChildUnder18` INTEGER NOT NULL,
                        `district` TEXT NOT NULL,
                        `villageOrPosko` TEXT NOT NULL,
                        `lastSeenLocation` TEXT NOT NULL,
                        `lastSeenDateIso` TEXT NOT NULL,
                        `reporterName` TEXT NOT NULL,
                        `reporterRelation` TEXT NOT NULL,
                        `reporterPhone` TEXT NOT NULL,
                        `pdpConsentGranted` INTEGER NOT NULL,
                        `currentPoskoId` TEXT NOT NULL,
                        `currentPoskoName` TEXT NOT NULL,
                        `reunionNotes` TEXT NOT NULL,
                        `dviStage` TEXT NOT NULL,
                        `amHasFingerprintRef` INTEGER NOT NULL,
                        `amHasDentalRecord` INTEGER NOT NULL,
                        `amHasDnaFamilySample` INTEGER NOT NULL,
                        `amPhysicalMarks` TEXT NOT NULL,
                        `amClothingAndProperty` TEXT NOT NULL,
                        `amMedicalNotes` TEXT NOT NULL,
                        `amBloodType` TEXT NOT NULL,
                        `referralAgency` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByNip` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`caseId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_26_27 = object : androidx.room.migration.Migration(26, 27) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `emergency_budget_plans` (
                        `planId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `fundingSource` TEXT NOT NULL,
                        `planTitle` TEXT NOT NULL,
                        `skStatusRef` TEXT NOT NULL,
                        `skBttRef` TEXT NOT NULL,
                        `disbursementChannel` TEXT NOT NULL,
                        `totalPaguRupiah` INTEGER NOT NULL,
                        `startDateIso` TEXT NOT NULL,
                        `endDateIso` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `reqSuratPermohonan` INTEGER NOT NULL,
                        `reqSkStatusDarurat` INTEGER NOT NULL,
                        `reqRkbOperasi` INTEGER NOT NULL,
                        `reqRabDetail` INTEGER NOT NULL,
                        `reqKajiCepatTeknis` INTEGER NOT NULL,
                        `reqSkPosko` INTEGER NOT NULL,
                        `reqLaporanKejadian` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdByName` TEXT NOT NULL,
                        `createdByNip` TEXT NOT NULL,
                        `createdByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`planId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `emergency_budget_expenses` (
                        `expenseId` TEXT NOT NULL,
                        `planId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `fundingSource` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `procurementMethod` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `vendorOrReceiver` TEXT NOT NULL,
                        `amountRupiah` INTEGER NOT NULL,
                        `expenseDateIso` TEXT NOT NULL,
                        `evidenceNumber` TEXT NOT NULL,
                        `evidenceUri` TEXT NOT NULL,
                        `spjStatus` TEXT NOT NULL,
                        `verifiedByName` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByNip` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`expenseId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_27_28 = object : androidx.room.migration.Migration(27, 28) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `huntara_units` (
                        `unitId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `siteName` TEXT NOT NULL,
                        `district` TEXT NOT NULL,
                        `blockCode` TEXT NOT NULL,
                        `familyKkCount` INTEGER NOT NULL,
                        `occupantCount` INTEGER NOT NULL,
                        `floorAreaSqm` REAL NOT NULL,
                        `hasPrivacyPartition` INTEGER NOT NULL,
                        `hasVentilationLight` INTEGER NOT NULL,
                        `hasDisabilityRamp` INTEGER NOT NULL,
                        `hasChildFriendlyAccess` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`unitId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `disability_aid_needs` (
                        `aidId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `huntaraUnitId` TEXT NOT NULL,
                        `beneficiaryCode` TEXT NOT NULL,
                        `ageGroup` TEXT NOT NULL,
                        `gender` TEXT NOT NULL,
                        `aidType` TEXT NOT NULL,
                        `quantity` INTEGER NOT NULL,
                        `fulfillmentStatus` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`aidId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gbv_protection_reports` (
                        `reportId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `huntaraOrPosko` TEXT NOT NULL,
                        `district` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `victimAliasCode` TEXT NOT NULL,
                        `isMinorUnder18` INTEGER NOT NULL,
                        `incidentSummary` TEXT NOT NULL,
                        `immediateSafetyAction` TEXT NOT NULL,
                        `referralAgency` TEXT NOT NULL,
                        `caseStatus` TEXT NOT NULL,
                        `confidentialityConsent` INTEGER NOT NULL,
                        `reportedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`reportId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_28_29 = object : androidx.room.migration.Migration(28, 29) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `livestock_shelters` (
                        `shelterId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `shelterName` TEXT NOT NULL,
                        `district` TEXT NOT NULL,
                        `speciesCode` TEXT NOT NULL,
                        `headCount` INTEGER NOT NULL,
                        `sickCount` INTEGER NOT NULL,
                        `deceasedCount` INTEGER NOT NULL,
                        `hasCleanWater` INTEGER NOT NULL,
                        `hasFeedSupply` INTEGER NOT NULL,
                        `hasVetAccess` INTEGER NOT NULL,
                        `hasHealthySickSegregation` INTEGER NOT NULL,
                        `carcassSanitized` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`shelterId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `livelihood_assets` (
                        `assetId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `district` TEXT NOT NULL,
                        `sectorCode` TEXT NOT NULL,
                        `ownerCode` TEXT NOT NULL,
                        `assetName` TEXT NOT NULL,
                        `quantity` INTEGER NOT NULL,
                        `conditionCode` TEXT NOT NULL,
                        `insuranceCode` TEXT NOT NULL,
                        `estimatedLossRupiah` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`assetId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `livestock_feed_distributions` (
                        `distId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `shelterId` TEXT NOT NULL,
                        `shelterName` TEXT NOT NULL,
                        `supportTypeCode` TEXT NOT NULL,
                        `quantity` REAL NOT NULL,
                        `unitLabel` TEXT NOT NULL,
                        `sourceAgency` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`distId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_29_30 = object : androidx.room.migration.Migration(29, 30) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `destana_assessments` (
                        `assessmentId` TEXT NOT NULL,
                        `villageName` TEXT NOT NULL,
                        `district` TEXT NOT NULL,
                        `skDestanaNumber` TEXT NOT NULL,
                        `indicatorScoresCsv` TEXT NOT NULL,
                        `totalScore` INTEGER NOT NULL,
                        `tierCode` TEXT NOT NULL,
                        `volunteerCount` INTEGER NOT NULL,
                        `femaleVolunteerCount` INTEGER NOT NULL,
                        `assemblyPointCount` INTEGER NOT NULL,
                        `signageCount` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`assessmentId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ksb_spab_units` (
                        `unitId` TEXT NOT NULL,
                        `programTypeCode` TEXT NOT NULL,
                        `unitName` TEXT NOT NULL,
                        `district` TEXT NOT NULL,
                        `villageName` TEXT NOT NULL,
                        `activeMembersCount` INTEGER NOT NULL,
                        `femaleMembersCount` INTEGER NOT NULL,
                        `hasEmergencyBarnOrKit` INTEGER NOT NULL,
                        `pilar1SafeFacility` INTEGER NOT NULL,
                        `pilar2DisasterMgmt` INTEGER NOT NULL,
                        `pilar3RiskEducation` INTEGER NOT NULL,
                        `assemblyPointDesc` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`unitId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `community_drill_logs` (
                        `drillId` TEXT NOT NULL,
                        `programTypeCode` TEXT NOT NULL,
                        `locationName` TEXT NOT NULL,
                        `district` TEXT NOT NULL,
                        `hazardScenario` TEXT NOT NULL,
                        `drillDateLabel` TEXT NOT NULL,
                        `participantsCount` INTEGER NOT NULL,
                        `evacuationMinutes` INTEGER NOT NULL,
                        `statusCode` TEXT NOT NULL,
                        `reportMinutesSummary` TEXT NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`drillId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_30_31 = object : androidx.room.migration.Migration(30, 31) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `vulnerable_evac_priorities` (
                        `recordId` TEXT NOT NULL,
                        `fullName` TEXT NOT NULL,
                        `maskedName` TEXT NOT NULL,
                        `ageYears` INTEGER NOT NULL,
                        `categoryCode` TEXT NOT NULL,
                        `district` TEXT NOT NULL,
                        `villageName` TEXT NOT NULL,
                        `addressDetail` TEXT NOT NULL,
                        `latitude` REAL,
                        `longitude` REAL,
                        `hazardZoneCode` TEXT NOT NULL,
                        `roadAccessCode` TEXT NOT NULL,
                        `needsMedicalDevice` INTEGER NOT NULL,
                        `needsAmbulanceOrStretcher` INTEGER NOT NULL,
                        `needsWheelchair` INTEGER NOT NULL,
                        `needsSpecialEscort` INTEGER NOT NULL,
                        `needsRubberBoat` INTEGER NOT NULL,
                        `livesAloneNoCaregiver` INTEGER NOT NULL,
                        `medicalNotes` TEXT NOT NULL,
                        `caregiverName` TEXT NOT NULL,
                        `caregiverPhone` TEXT NOT NULL,
                        `dataSourceCode` TEXT NOT NULL,
                        `priorityScore` INTEGER NOT NULL,
                        `priorityTierCode` TEXT NOT NULL,
                        `evacStatusCode` TEXT NOT NULL,
                        `pdpConsentConfirmed` INTEGER NOT NULL,
                        `lastVerifiedAt` INTEGER NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`recordId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_31_32 = object : androidx.room.migration.Migration(31, 32) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                listOf(
                    "huntara_units",
                    "disability_aid_needs",
                    "gbv_protection_reports",
                    "livestock_shelters",
                    "livelihood_assets",
                    "livestock_feed_distributions",
                    "destana_assessments",
                    "ksb_spab_units",
                    "community_drill_logs",
                    "vulnerable_evac_priorities"
                ).forEach { table ->
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `recordedByNip` TEXT NOT NULL DEFAULT ''")
                }
                db.execSQL("ALTER TABLE `emergency_budget_plans` ADD COLUMN `approvedByName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `emergency_budget_plans` ADD COLUMN `approvedByNip` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `emergency_budget_plans` ADD COLUMN `approvedAt` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_32_33 = object : androidx.room.migration.Migration(32, 33) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `jitupasna_damage_records` (
                        `damageId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `sectorCode` TEXT NOT NULL,
                        `subSector` TEXT NOT NULL,
                        `damageLevelCode` TEXT NOT NULL,
                        `district` TEXT NOT NULL,
                        `locationDetail` TEXT NOT NULL,
                        `volume` REAL NOT NULL,
                        `unitLabel` TEXT NOT NULL,
                        `unitCostRupiah` INTEGER NOT NULL,
                        `damageValueRupiah` INTEGER NOT NULL,
                        `recoveryNeedRupiah` INTEGER NOT NULL,
                        `photoUri` TEXT NOT NULL,
                        `statusCode` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByNip` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `verifiedByName` TEXT NOT NULL,
                        `verifiedByNip` TEXT NOT NULL,
                        `assessmentDateIso` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`damageId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `jitupasna_loss_records` (
                        `lossId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `sectorCode` TEXT NOT NULL,
                        `lossType` TEXT NOT NULL,
                        `district` TEXT NOT NULL,
                        `affectedUnitsOrHouseholds` INTEGER NOT NULL,
                        `durationDays` INTEGER NOT NULL,
                        `dailyLossRupiah` INTEGER NOT NULL,
                        `lossValueRupiah` INTEGER NOT NULL,
                        `statusCode` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByNip` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `verifiedByName` TEXT NOT NULL,
                        `verifiedByNip` TEXT NOT NULL,
                        `assessmentDateIso` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`lossId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_33_34 = object : androidx.room.migration.Migration(33, 34) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `r3p_program_items` (
                        `programId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `sourceJitupasnaId` TEXT NOT NULL,
                        `sectorCode` TEXT NOT NULL,
                        `activityTitle` TEXT NOT NULL,
                        `fundingSourceCode` TEXT NOT NULL,
                        `fiscalYear` INTEGER NOT NULL,
                        `targetDistrict` TEXT NOT NULL,
                        `budgetPaguRupiah` INTEGER NOT NULL,
                        `realizationRupiah` INTEGER NOT NULL,
                        `physicalProgressPercent` INTEGER NOT NULL,
                        `statusCode` TEXT NOT NULL,
                        `picAgency` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByNip` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `approvedByName` TEXT NOT NULL,
                        `approvedByNip` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`programId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `huntap_relocation_units` (
                        `huntapId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `siteName` TEXT NOT NULL,
                        `district` TEXT NOT NULL,
                        `originHazardZone` TEXT NOT NULL,
                        `isRelocationSafeKrb` INTEGER NOT NULL,
                        `targetUnits` INTEGER NOT NULL,
                        `completedUnits` INTEGER NOT NULL,
                        `stageCode` TEXT NOT NULL,
                        `progressPercent` INTEGER NOT NULL,
                        `hasCleanWaterPsu` INTEGER NOT NULL,
                        `hasElectricityAccess` INTEGER NOT NULL,
                        `hasDisabilityRamp` INTEGER NOT NULL,
                        `photoUri` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByNip` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`huntapId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_34_35 = object : androidx.room.migration.Migration(34, 35) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ews_sensors` (
                        `sensorId` TEXT NOT NULL,
                        `sensorName` TEXT NOT NULL,
                        `district` TEXT NOT NULL,
                        `riverOrStation` TEXT NOT NULL,
                        `sensorTypeCode` TEXT NOT NULL,
                        `currentValue` REAL NOT NULL,
                        `unitLabel` TEXT NOT NULL,
                        `waspadaThreshold` REAL NOT NULL,
                        `siagaThreshold` REAL NOT NULL,
                        `awasThreshold` REAL NOT NULL,
                        `statusCode` TEXT NOT NULL,
                        `batteryPct` INTEGER NOT NULL,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `isSimulation` INTEGER NOT NULL,
                        `dataSource` TEXT NOT NULL,
                        `linkedTmaStationId` TEXT NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByNip` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`sensorId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ews_reading_history` (
                        `readingId` TEXT NOT NULL,
                        `sensorId` TEXT NOT NULL,
                        `sensorName` TEXT NOT NULL,
                        `district` TEXT NOT NULL,
                        `sensorTypeCode` TEXT NOT NULL,
                        `readingValue` REAL NOT NULL,
                        `unitLabel` TEXT NOT NULL,
                        `statusCode` TEXT NOT NULL,
                        `isSimulation` INTEGER NOT NULL,
                        `dataSource` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByNip` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `recordedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`readingId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_35_36 = object : androidx.room.migration.Migration(35, 36) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `road_block_reports` (
                        `blockId` TEXT NOT NULL,
                        `routeRefId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `district` TEXT NOT NULL,
                        `obstacleTypeCode` TEXT NOT NULL,
                        `statusCode` TEXT NOT NULL,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `severityNote` TEXT NOT NULL,
                        `bypassRecommendation` TEXT NOT NULL,
                        `photoUri` TEXT NOT NULL,
                        `isSimulation` INTEGER NOT NULL,
                        `reportedByName` TEXT NOT NULL,
                        `reportedByNip` TEXT NOT NULL,
                        `reportedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`blockId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sar_search_grids` (
                        `gridId` TEXT NOT NULL,
                        `gridCode` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `sectorName` TEXT NOT NULL,
                        `district` TEXT NOT NULL,
                        `priorityCode` TEXT NOT NULL,
                        `statusCode` TEXT NOT NULL,
                        `assignedUnit` TEXT NOT NULL,
                        `centerLat` REAL NOT NULL,
                        `centerLon` REAL NOT NULL,
                        `halfSpanLatDeg` REAL NOT NULL,
                        `halfSpanLonDeg` REAL NOT NULL,
                        `victimFoundCount` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `isSimulation` INTEGER NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByNip` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`gridId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_36_37 = object : androidx.room.migration.Migration(36, 37) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `missing_person_rfl_dvi_records` ADD COLUMN `antemortemDetailNotes` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `missing_person_rfl_dvi_records` ADD COLUMN `antemortemPhotoUri` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `vulnerable_evac_priorities` ADD COLUMN `nikMasked` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `community_drill_logs` ADD COLUMN `beritaAcaraPhotoUri` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `family_reunion_queries` (
                        `queryId` TEXT NOT NULL,
                        `namaPencari` TEXT NOT NULL,
                        `hubungan` TEXT NOT NULL,
                        `kontakPencariMasked` TEXT NOT NULL,
                        `targetNama` TEXT NOT NULL,
                        `targetUsia` INTEGER NOT NULL,
                        `targetGender` TEXT NOT NULL,
                        `targetCiri` TEXT NOT NULL,
                        `missingIdRef` TEXT NOT NULL,
                        `pesan` TEXT NOT NULL,
                        `statusCode` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`queryId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `krb_zone_cache` (
                        `zoneId` TEXT NOT NULL,
                        `zoneName` TEXT NOT NULL,
                        `district` TEXT NOT NULL,
                        `hazardType` TEXT NOT NULL,
                        `riskLevelCode` TEXT NOT NULL,
                        `colorRgbHex` TEXT NOT NULL,
                        `exposedPopulation` INTEGER NOT NULL,
                        `geoJsonCoordsJson` TEXT NOT NULL,
                        `cachedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`zoneId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `evacuation_route_cache` (
                        `cacheKey` TEXT NOT NULL,
                        `originLabel` TEXT NOT NULL,
                        `destinationLabel` TEXT NOT NULL,
                        `distanceKm` REAL NOT NULL,
                        `durationMinutes` INTEGER NOT NULL,
                        `sourceTag` TEXT NOT NULL,
                        `polylineCsv` TEXT NOT NULL,
                        `stepsJoined` TEXT NOT NULL,
                        `avoidsRoadBlockCount` INTEGER NOT NULL,
                        `cachedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_37_38 = object : androidx.room.migration.Migration(37, 38) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `external_cluster_accounts` (
                        `accountId` TEXT NOT NULL,
                        `agencyName` TEXT NOT NULL,
                        `externalRoleCode` TEXT NOT NULL,
                        `clusterScope` TEXT NOT NULL,
                        `liaisonName` TEXT NOT NULL,
                        `liaisonBadgeMasked` TEXT NOT NULL,
                        `phoneMasked` TEXT NOT NULL,
                        `skApprovalRef` TEXT NOT NULL,
                        `approvalStatus` TEXT NOT NULL,
                        `approvedByNip` TEXT NOT NULL,
                        `approvedByName` TEXT NOT NULL,
                        `isSimulation` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`accountId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `external_cluster_tasks` (
                        `taskId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `sourceCoordinationId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `clusterScope` TEXT NOT NULL,
                        `assignedAgency` TEXT NOT NULL,
                        `priority` TEXT NOT NULL,
                        `statusCode` TEXT NOT NULL,
                        `progressNote` TEXT NOT NULL,
                        `bkoPersonnelCount` INTEGER NOT NULL,
                        `spmtNumber` TEXT NOT NULL,
                        `isSimulation` INTEGER NOT NULL,
                        `updatedByName` TEXT NOT NULL,
                        `updatedByNip` TEXT NOT NULL,
                        `updatedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`taskId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `external_bko_logs` (
                        `bkoId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `agencyName` TEXT NOT NULL,
                        `externalRoleCode` TEXT NOT NULL,
                        `spmtNumber` TEXT NOT NULL,
                        `personnelCount` INTEGER NOT NULL,
                        `commanderNameMasked` TEXT NOT NULL,
                        `deploymentSector` TEXT NOT NULL,
                        `statusCode` TEXT NOT NULL,
                        `startDateIso` TEXT NOT NULL,
                        `endDateIso` TEXT NOT NULL,
                        `isSimulation` INTEGER NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByNip` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`bkoId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tactical_mesh_relay_packets` (
                        `packetId` TEXT NOT NULL,
                        `originNodeId` TEXT NOT NULL,
                        `originNodeType` TEXT NOT NULL,
                        `viaNodeId` TEXT NOT NULL,
                        `hopCount` INTEGER NOT NULL,
                        `ttl` INTEGER NOT NULL,
                        `seenByCsv` TEXT NOT NULL,
                        `priorityCode` TEXT NOT NULL,
                        `payloadType` TEXT NOT NULL,
                        `summaryText` TEXT NOT NULL,
                        `lat` REAL NOT NULL,
                        `lon` REAL NOT NULL,
                        `batteryPct` INTEGER NOT NULL,
                        `rssiDbm` INTEGER NOT NULL,
                        `isDroneBridgeReady` INTEGER NOT NULL,
                        `isSimulation` INTEGER NOT NULL,
                        `recordedByName` TEXT NOT NULL,
                        `recordedByNip` TEXT NOT NULL,
                        `recordedByRole` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`packetId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `dibi_export_audit_logs` (
                        `exportId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `mapperVersion` TEXT NOT NULL,
                        `formatCode` TEXT NOT NULL,
                        `kemendagriCode` TEXT NOT NULL,
                        `districtName` TEXT NOT NULL,
                        `hazardCode` TEXT NOT NULL,
                        `recordSummaryNonPii` TEXT NOT NULL,
                        `sha256Checksum` TEXT NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `exportedByName` TEXT NOT NULL,
                        `exportedByNip` TEXT NOT NULL,
                        `exportedByRole` TEXT NOT NULL,
                        `exportedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`exportId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_38_39 = object : Migration(38, 39) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfNotExists(db, "citizen_disaster_reports", "receivedByOfficerAt", "INTEGER")
                addColumnIfNotExists(db, "citizen_disaster_reports", "sptIssuedAt", "INTEGER")
                addColumnIfNotExists(db, "citizen_disaster_reports", "slaExceededAt", "INTEGER")
                addColumnIfNotExists(db, "citizen_disaster_reports", "kalaksaReason", "TEXT")
                addColumnIfNotExists(db, "citizen_disaster_reports", "kalaksaReasonAt", "INTEGER")
                addColumnIfNotExists(db, "citizen_disaster_reports", "kalaksaNip", "TEXT")
            }
        }

        val MIGRATION_39_40 = object : Migration(39, 40) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sla_delegation_mandates` (
                        `mandateId` TEXT NOT NULL,
                        `delegatorNip` TEXT NOT NULL,
                        `delegatorName` TEXT NOT NULL,
                        `delegatorRole` TEXT NOT NULL,
                        `delegateNip` TEXT NOT NULL,
                        `delegateName` TEXT NOT NULL,
                        `delegateRole` TEXT NOT NULL,
                        `scope` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `durationHours` INTEGER NOT NULL,
                        `activatedAt` INTEGER NOT NULL,
                        `expiresAt` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `revokedAt` INTEGER,
                        `revokedByNip` TEXT,
                        `revokeReason` TEXT,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`mandateId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sla_delegation_mandates_status` ON `sla_delegation_mandates` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sla_delegation_mandates_delegateNip` ON `sla_delegation_mandates` (`delegateNip`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sla_delegation_mandates_delegatorNip` ON `sla_delegation_mandates` (`delegatorNip`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sla_delegation_mandates_expiresAt` ON `sla_delegation_mandates` (`expiresAt`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sla_delegation_standby` (
                        `slotId` TEXT NOT NULL,
                        `delegateNip` TEXT NOT NULL,
                        `delegateName` TEXT NOT NULL,
                        `delegateRole` TEXT NOT NULL,
                        `setByNip` TEXT NOT NULL,
                        `setByName` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`slotId`)
                    )
                    """.trimIndent()
                )
                addColumnIfNotExists(db, "citizen_disaster_reports", "slaActedByNip", "TEXT")
                addColumnIfNotExists(db, "citizen_disaster_reports", "slaDelegationId", "TEXT")
            }
        }

        val MIGRATION_40_41 = object : Migration(40, 41) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfNotExists(db, "citizen_disaster_reports", "jenisPelapor", "TEXT NOT NULL DEFAULT 'WARGA'")
                addColumnIfNotExists(db, "citizen_disaster_reports", "asalInstansi", "TEXT")
                addColumnIfNotExists(db, "citizen_disaster_reports", "nomorSurat", "TEXT")
                addColumnIfNotExists(db, "citizen_disaster_reports", "tanggalSurat", "INTEGER")
                addColumnIfNotExists(db, "citizen_disaster_reports", "perihalSurat", "TEXT")
                addColumnIfNotExists(db, "citizen_disaster_reports", "dokumenSuratUrl", "TEXT")
                addColumnIfNotExists(db, "citizen_disaster_reports", "dokumenSuratNama", "TEXT")
                addColumnIfNotExists(db, "citizen_disaster_reports", "dokumenSuratSize", "INTEGER")
                addColumnIfNotExists(db, "citizen_disaster_reports", "dokumenSuratMime", "TEXT")
            }
        }

        val MIGRATION_41_42 = object : Migration(41, 42) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `eoffice_archives` (
                        `archiveId` TEXT NOT NULL,
                        `reportId` TEXT NOT NULL,
                        `jenisPelapor` TEXT NOT NULL,
                        `asalInstansi` TEXT NOT NULL,
                        `kecamatan` TEXT NOT NULL,
                        `nomorSurat` TEXT NOT NULL,
                        `tanggalSurat` INTEGER NOT NULL,
                        `perihalSurat` TEXT NOT NULL,
                        `kategoriArsip` TEXT NOT NULL,
                        `fileUrl` TEXT NOT NULL,
                        `thumbnailUrl` TEXT NOT NULL,
                        `fileSize` INTEGER NOT NULL,
                        `fileSizeOriginal` INTEGER NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `tahun` INTEGER NOT NULL,
                        `bulan` INTEGER NOT NULL,
                        `petugasVerifikasi` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`archiveId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_eoffice_archives_reportId` ON `eoffice_archives` (`reportId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_eoffice_archives_tahun_bulan` ON `eoffice_archives` (`tahun`, `bulan`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_eoffice_archives_kecamatan` ON `eoffice_archives` (`kecamatan`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_eoffice_archives_jenisPelapor` ON `eoffice_archives` (`jenisPelapor`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_eoffice_archives_kategoriArsip` ON `eoffice_archives` (`kategoriArsip`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_eoffice_archives_status` ON `eoffice_archives` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_eoffice_archives_syncStatus` ON `eoffice_archives` (`syncStatus`)")
                addColumnIfNotExists(db, "citizen_disaster_reports", "archiveId", "TEXT")
                addColumnIfNotExists(db, "citizen_disaster_reports", "archivedAt", "INTEGER")
            }
        }

        val MIGRATION_42_43 = object : Migration(42, 43) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mesh_chat_messages` (
                        `messageId` TEXT NOT NULL,
                        `senderId` TEXT NOT NULL,
                        `senderName` TEXT NOT NULL,
                        `senderRole` TEXT NOT NULL,
                        `messageType` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `replyToId` TEXT,
                        `replyToPreview` TEXT,
                        `timestamp` INTEGER NOT NULL,
                        `direction` TEXT NOT NULL,
                        `deliveryStatus` TEXT NOT NULL,
                        `hopCount` INTEGER NOT NULL,
                        `seenBy` TEXT NOT NULL,
                        `sourceNode` TEXT NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`messageId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_43_44 = object : Migration(43, 44) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `jitupasna_damage` (
                        `damageId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `sektor` TEXT NOT NULL,
                        `subSektor` TEXT NOT NULL,
                        `lokasi` TEXT NOT NULL,
                        `latitude` REAL,
                        `longitude` REAL,
                        `volume` REAL NOT NULL,
                        `satuan` TEXT NOT NULL,
                        `nilaiKerusakan` INTEGER NOT NULL,
                        `sumberData` TEXT NOT NULL,
                        `dalaRefId` TEXT,
                        `fotoUri` TEXT,
                        `catatan` TEXT,
                        `petugasNip` TEXT NOT NULL,
                        `petugasName` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`damageId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `jitupasna_loss` (
                        `lossId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `sektor` TEXT NOT NULL,
                        `jenisKerugian` TEXT NOT NULL,
                        `subjekTerdampak` TEXT NOT NULL,
                        `jumlahTerdampak` INTEGER NOT NULL,
                        `durasiHari` INTEGER NOT NULL,
                        `nilaiKerugianPerHari` INTEGER NOT NULL,
                        `nilaiKerugianTotal` INTEGER NOT NULL,
                        `lokasi` TEXT NOT NULL,
                        `catatan` TEXT,
                        `petugasNip` TEXT NOT NULL,
                        `petugasName` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`lossId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_44_45 = object : Migration(44, 45) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `field_documentations` (
                        `docId` TEXT NOT NULL,
                        `incidentId` TEXT NOT NULL,
                        `poskoId` TEXT,
                        `kegiatan` TEXT NOT NULL,
                        `judul` TEXT NOT NULL,
                        `deskripsi` TEXT,
                        `fotoPath` TEXT NOT NULL,
                        `fotoUri` TEXT,
                        `fotoHash` TEXT NOT NULL,
                        `fotoSize` INTEGER NOT NULL,
                        `latitude` REAL,
                        `longitude` REAL,
                        `akurasiGps` REAL,
                        `watermarkText` TEXT,
                        `petugasNip` TEXT NOT NULL,
                        `petugasName` TEXT NOT NULL,
                        `petugasRole` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `deviceId` TEXT,
                        `syncStatus` TEXT NOT NULL,
                        `attachedToReportId` TEXT,
                        PRIMARY KEY(`docId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `field_doc_report_links` (
                        `linkId` TEXT NOT NULL,
                        `docId` TEXT NOT NULL,
                        `reportId` TEXT NOT NULL,
                        `linkedAt` INTEGER NOT NULL,
                        `linkedByNip` TEXT NOT NULL,
                        PRIMARY KEY(`linkId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_45_46 = object : Migration(45, 46) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pusdalops_shifts` (
                        `shiftId` TEXT NOT NULL,
                        `shiftType` TEXT NOT NULL,
                        `tanggal` INTEGER NOT NULL,
                        `jamMulai` INTEGER NOT NULL,
                        `jamSelesai` INTEGER NOT NULL,
                        `petugasNip` TEXT NOT NULL,
                        `petugasName` TEXT NOT NULL,
                        `petugasRole` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `catatanShift` TEXT,
                        `jumlahLaporanDitangani` INTEGER NOT NULL,
                        `jumlahSOSDitangani` INTEGER NOT NULL,
                        `isSerahTerimaDone` INTEGER NOT NULL,
                        `serahTerimaKeNip` TEXT,
                        `serahTerimaKeName` TEXT,
                        `serahTerimaAt` INTEGER,
                        `catatanSerahTerima` TEXT,
                        `petugasMasukBerikutnya` TEXT,
                        `timestamp` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`shiftId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shift_checklists` (
                        `checklistId` TEXT NOT NULL,
                        `shiftId` TEXT NOT NULL,
                        `petugasNip` TEXT NOT NULL,
                        `petugasName` TEXT NOT NULL,
                        `tanggal` INTEGER NOT NULL,
                        `checklistType` TEXT NOT NULL,
                        `htBerfungsi` INTEGER,
                        `htBateraiPersen` INTEGER,
                        `kendaraanSiap` INTEGER,
                        `kendaraanBbmPersen` INTEGER,
                        `sirineBerfungsi` INTEGER,
                        `p3kLengkap` INTEGER,
                        `logistikStokKritis` INTEGER,
                        `laptopBerfungsi` INTEGER,
                        `gensetBerfungsi` INTEGER,
                        `pompaAirBerfungsi` INTEGER,
                        `perahuKaretSiap` INTEGER,
                        `catatan` TEXT,
                        `allChecksPassed` INTEGER NOT NULL,
                        `warningList` TEXT,
                        `timestamp` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`checklistId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_46_47 = object : Migration(46, 47) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `fcm_tokens` (
                        `tokenId` TEXT NOT NULL,
                        `officerNip` TEXT NOT NULL,
                        `officerName` TEXT NOT NULL,
                        `officerRole` TEXT NOT NULL,
                        `fcmToken` TEXT NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `deviceModel` TEXT NOT NULL,
                        `osVersion` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `lastSeenAt` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`tokenId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_47_48 = object : Migration(47, 48) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureCitizenDisasterReportsSchema(db)
            }
        }

        private fun addColumnIfNotExists(
            db: SupportSQLiteDatabase,
            tableName: String,
            columnName: String,
            columnDefSql: String
        ) {
            val existingCols = readExistingTableColumns(db, tableName)
            if (existingCols.isEmpty()) return
            if (!existingCols.containsKey(columnName)) {
                db.execSQL("ALTER TABLE `$tableName` ADD COLUMN `$columnName` $columnDefSql")
            }
        }

        private data class SqliteColumnSpec(
            val name: String,
            val type: String,
            val notNull: Boolean,
            val defaultSql: String? = null,
            val primaryKey: Boolean = false
        )

        private data class ExistingColumnInfo(
            val type: String,
            val notNull: Boolean,
            val pk: Int
        )

        private fun readExistingTableColumns(
            db: SupportSQLiteDatabase,
            tableName: String
        ): Map<String, ExistingColumnInfo> {
            val result = linkedMapOf<String, ExistingColumnInfo>()
            db.query("PRAGMA table_info(`$tableName`)").use { cursor ->
                val nameIdx = cursor.getColumnIndex("name")
                val typeIdx = cursor.getColumnIndex("type")
                val notNullIdx = cursor.getColumnIndex("notnull")
                val pkIdx = cursor.getColumnIndex("pk")
                while (cursor.moveToNext()) {
                    val colName = cursor.getString(nameIdx)
                    val colType = cursor.getString(typeIdx) ?: ""
                    val colNotNull = cursor.getInt(notNullIdx) == 1
                    val colPk = cursor.getInt(pkIdx)
                    result[colName] = ExistingColumnInfo(colType, colNotNull, colPk)
                }
            }
            return result
        }

        internal fun ensureCitizenDisasterReportsSchema(db: SupportSQLiteDatabase) {
            val expectedColumns = listOf(
                SqliteColumnSpec("id", "TEXT", true, null, primaryKey = true),
                SqliteColumnSpec("disasterType", "TEXT", true, "''"),
                SqliteColumnSpec("incidentTime", "TEXT", true, "''"),
                SqliteColumnSpec("incidentLocation", "TEXT", true, "''"),
                SqliteColumnSpec("district", "TEXT", true, "''"),
                SqliteColumnSpec("village", "TEXT", true, "''"),
                SqliteColumnSpec("latitude", "REAL", true, "0.0"),
                SqliteColumnSpec("longitude", "REAL", true, "0.0"),
                SqliteColumnSpec("gpsAccuracyMeters", "REAL", false),
                SqliteColumnSpec("isGpsVerified", "INTEGER", true, "0"),
                SqliteColumnSpec("casualtiesDead", "INTEGER", true, "0"),
                SqliteColumnSpec("casualtiesInjured", "INTEGER", true, "0"),
                SqliteColumnSpec("casualtiesMissing", "INTEGER", true, "0"),
                SqliteColumnSpec("photoUri", "TEXT", false),
                SqliteColumnSpec("proofPhotoUri", "TEXT", false),
                SqliteColumnSpec("reporterName", "TEXT", true, "''"),
                SqliteColumnSpec("reporterPhone", "TEXT", true, "''"),
                SqliteColumnSpec("additionalNotes", "TEXT", true, "''"),
                SqliteColumnSpec("timestamp", "INTEGER", true, "0"),
                SqliteColumnSpec("status", "TEXT", true, "''"),
                SqliteColumnSpec("updatedAt", "INTEGER", true, "0"),
                SqliteColumnSpec("handledByOfficerName", "TEXT", true, "''"),
                SqliteColumnSpec("handledByOfficerNip", "TEXT", true, "''"),
                SqliteColumnSpec("handledByOfficerRole", "TEXT", true, "''"),
                SqliteColumnSpec("isSyncedToCloud", "INTEGER", true, "1"),
                SqliteColumnSpec("receivedByOfficerAt", "INTEGER", false),
                SqliteColumnSpec("sptIssuedAt", "INTEGER", false),
                SqliteColumnSpec("slaExceededAt", "INTEGER", false),
                SqliteColumnSpec("kalaksaReason", "TEXT", false),
                SqliteColumnSpec("kalaksaReasonAt", "INTEGER", false),
                SqliteColumnSpec("kalaksaNip", "TEXT", false),
                SqliteColumnSpec("slaActedByNip", "TEXT", false),
                SqliteColumnSpec("slaDelegationId", "TEXT", false),
                SqliteColumnSpec("jenisPelapor", "TEXT", true, "'WARGA'"),
                SqliteColumnSpec("asalInstansi", "TEXT", false),
                SqliteColumnSpec("nomorSurat", "TEXT", false),
                SqliteColumnSpec("tanggalSurat", "INTEGER", false),
                SqliteColumnSpec("perihalSurat", "TEXT", false),
                SqliteColumnSpec("dokumenSuratUrl", "TEXT", false),
                SqliteColumnSpec("dokumenSuratNama", "TEXT", false),
                SqliteColumnSpec("dokumenSuratSize", "INTEGER", false),
                SqliteColumnSpec("dokumenSuratMime", "TEXT", false),
                SqliteColumnSpec("archiveId", "TEXT", false),
                SqliteColumnSpec("archivedAt", "INTEGER", false)
            )

            val existing = readExistingTableColumns(db, "citizen_disaster_reports")
            if (existing.isEmpty()) {
                db.execSQL(createCitizenDisasterReportsTableSql("citizen_disaster_reports", expectedColumns))
                createCitizenDisasterReportsIndices(db)
                return
            }

            val expectedMap = expectedColumns.associateBy { it.name }
            val hasExtraColumns = existing.keys.any { it !in expectedMap }
            val hasIncompatibleColumn = existing.any { (name, info) ->
                val spec = expectedMap[name] ?: return@any true
                !info.type.equals(spec.type, ignoreCase = true) ||
                    info.notNull != spec.notNull ||
                    (spec.primaryKey && info.pk != 1) ||
                    (!spec.primaryKey && info.pk != 0)
            }

            if (hasExtraColumns || hasIncompatibleColumn) {
                val tempTable = "citizen_disaster_reports_new"
                db.execSQL("DROP TABLE IF EXISTS `$tempTable`")
                db.execSQL(createCitizenDisasterReportsTableSql(tempTable, expectedColumns))

                val selectExprs = expectedColumns.joinToString(", ") { spec ->
                    if (existing.containsKey(spec.name)) {
                        if (spec.notNull && spec.defaultSql != null) {
                            "COALESCE(`${spec.name}`, ${spec.defaultSql}) AS `${spec.name}`"
                        } else {
                            "`${spec.name}`"
                        }
                    } else {
                        val fallbackExpr = when {
                            spec.name == "updatedAt" && existing.containsKey("timestamp") ->
                                "COALESCE(`timestamp`, 0)"
                            spec.defaultSql != null -> spec.defaultSql
                            else -> "NULL"
                        }
                        "$fallbackExpr AS `${spec.name}`"
                    }
                }
                val colNames = expectedColumns.joinToString(", ") { "`${it.name}`" }
                db.execSQL(
                    "INSERT INTO `$tempTable` ($colNames) SELECT $selectExprs FROM `citizen_disaster_reports`"
                )
                db.execSQL("DROP TABLE `citizen_disaster_reports`")
                db.execSQL("ALTER TABLE `$tempTable` RENAME TO `citizen_disaster_reports`")
            } else {
                val hadUpdatedAt = existing.containsKey("updatedAt")
                for (spec in expectedColumns) {
                    if (!existing.containsKey(spec.name)) {
                        val defClause = buildString {
                            append(spec.type)
                            if (spec.notNull) {
                                append(" NOT NULL DEFAULT ")
                                append(spec.defaultSql ?: "''")
                            }
                        }
                        db.execSQL("ALTER TABLE `citizen_disaster_reports` ADD COLUMN `${spec.name}` $defClause")
                    }
                }
                if (!hadUpdatedAt) {
                    db.execSQL("UPDATE `citizen_disaster_reports` SET `updatedAt` = `timestamp` WHERE `updatedAt` = 0")
                }
            }

            createCitizenDisasterReportsIndices(db)
        }

        private fun createCitizenDisasterReportsTableSql(
            tableName: String,
            columns: List<SqliteColumnSpec>
        ): String {
            val colsSql = columns.joinToString(",\n                        ") { spec ->
                val nullSql = if (spec.notNull) " NOT NULL" else ""
                "`${spec.name}` ${spec.type}$nullSql"
            }
            return """
                CREATE TABLE IF NOT EXISTS `$tableName` (
                        $colsSql,
                        PRIMARY KEY(`id`)
                )
            """.trimIndent()
        }

        private fun createCitizenDisasterReportsIndices(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_citizen_disaster_reports_timestamp` ON `citizen_disaster_reports` (`timestamp`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_citizen_disaster_reports_status` ON `citizen_disaster_reports` (`status`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_citizen_disaster_reports_district` ON `citizen_disaster_reports` (`district`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_citizen_disaster_reports_disasterType` ON `citizen_disaster_reports` (`disasterType`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_citizen_disaster_reports_status_timestamp` ON `citizen_disaster_reports` (`status`, `timestamp`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_citizen_disaster_reports_district_timestamp` ON `citizen_disaster_reports` (`district`, `timestamp`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_citizen_disaster_reports_district_status` ON `citizen_disaster_reports` (`district`, `status`)")
        }

        private fun buildRoomInstance(appContext: Context): AppDatabase {
            return Room.databaseBuilder(
                appContext,
                AppDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(
                    MIGRATION_9_10,
                    MIGRATION_10_11,
                    MIGRATION_11_12,
                    MIGRATION_12_13,
                    MIGRATION_13_14,
                    MIGRATION_14_15,
                    MIGRATION_15_16,
                    MIGRATION_16_22,
                    MIGRATION_22_23,
                    MIGRATION_23_24,
                    MIGRATION_24_25,
                    MIGRATION_25_26,
                    MIGRATION_26_27,
                    MIGRATION_27_28,
                    MIGRATION_28_29,
                    MIGRATION_29_30,
                    MIGRATION_30_31,
                    MIGRATION_31_32,
                    MIGRATION_32_33,
                    MIGRATION_33_34,
                    MIGRATION_34_35,
                    MIGRATION_35_36,
                    MIGRATION_36_37,
                    MIGRATION_37_38,
                    MIGRATION_38_39,
                    MIGRATION_39_40,
                    MIGRATION_40_41,
                    MIGRATION_41_42,
                    MIGRATION_42_43,
                    MIGRATION_43_44,
                    MIGRATION_44_45,
                    MIGRATION_45_46,
                    MIGRATION_46_47,
                    MIGRATION_47_48
                )
                .apply {
                    if (com.example.BuildConfig.DEBUG) {
                        fallbackToDestructiveMigration(true)
                        fallbackToDestructiveMigrationOnDowngrade(true)
                        allowMainThreadQueries()
                    }
                }
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        super.onCreate(db)
                        try {
                            // Pre-populate official ASN BPBD personnel (leadership & operators)
                            for (op in OfficialAsnBpbdPersonnel.ALL_OFFICIAL_PERSONNEL) {
                                val sql = "INSERT OR IGNORE INTO personnel (name, nip, role, unit, shift, phone) VALUES (?, ?, ?, ?, ?, ?)"
                                db.execSQL(sql, arrayOf(op.name, op.nip, op.role, op.unit, op.shift, op.phone))
                            }

                            // Pre-populate sample official Laporan Harian & Log Komunikasi
                            val sqlLaporan = """
                                INSERT OR IGNORE INTO laporan_harian (
                                    id, tanggalLaporan, jenisBencana, tanggalKejadian, waktuKejadian, kedalaman, lokasi, koordinat,
                                    cakupanDampak, kondisiCuaca, cuacaSaatKejadian, upayaDilakukan, kondisiMutakhir, korbanLuka, korbanMeninggal,
                                    kerusakan, penyebab, sumberInformasi, tanggalSurat, tanggalTerima, operatorName, stationId
                                ) VALUES (
                                    1, '09 November 2026', 'Gempa Bumi Tektonik', '09 November 2026', '06:15:20 WIB', '15 km',
                                    'Pesisir Samudra Hindia, Kec. Kota Mukomuko', '-2.5830, 101.1240',
                                    '3 Desa pesisir merasakan guncangan skala III MMI', '29°C, Cerah Berawan', '29°C, Cerah Berawan',
                                    'Pusdalops BPBD Mukomuko melakukan diseminasi informasi dan patroli TRC ke bibir pantai',
                                    'Kondisi kondusif, tidak ada potensi tsunami, warga tetap beraktivitas normal',
                                    0, 0, 'Nihil kerusakan berat (retak rambut pada 1 pos ronda)',
                                    'Aktivitas Subduksi Lempeng Indo-Australia terhadap Eurasia', 'BMKG Stasiun Geofisika Kepahiang',
                                    '09/11/2026', '09/11/2026', 'HITATUN ARAZAK', 'PUSDALOPS-MM-01'
                                )
                            """.trimIndent()
                            db.execSQL(sqlLaporan)

                            val sqlLog = """
                                INSERT OR IGNORE INTO log_komunikasi (
                                    id, laporanId, waktu, stationIdFrom, stationIdTo, subjek, operatorName
                                ) VALUES (
                                    1, 1, '06:18 WIB', 'Radio VHF Ch.1 - Pusdalops', 'Kalaksa BPBD Mukomuko',
                                    'Laporan gempa M 4.8 kedalaman 15 km di pesisir Kota Mukomuko. Tidak berpotensi tsunami.',
                                    'HITATUN ARAZAK'
                                )
                            """.trimIndent()
                            db.execSQL(sqlLog)

                            // Pre-populate sample Laporan Warga Hari Ini
                            val sqlWarga = """
                                INSERT OR IGNORE INTO laporan_warga (
                                    id, tanggal, waktu, namaPelapor, nomorKontak, jenisBencana, lokasi, koordinat, kecamatan, desa, deskripsi, status, timestamp
                                ) VALUES (
                                    1, '09-11-2026', '08:30 WIB', 'Budi Santoso', '081273910022', 'Genangan Pasang Air Laut (Rob)',
                                    'RT 03 Pasar Bantal', '-2.7123, 101.2345', 'Teramang Jaya', 'Pasar Bantal', 'Air laut pasang naik ke jalan desa setinggi 20 cm, lalu lintas agak terhambat.',
                                    'Terverifikasi', 1794281400000
                                )
                            """.trimIndent()
                            db.execSQL(sqlWarga)
                        } catch (e: Exception) {
                            android.util.Log.w(TAG, "Seeding awal onCreate dilewati sebagian: ${e.message}")
                        }
                    }
                })
                .build()
        }

        fun resetAndDeleteDatabase(context: Context) {
            synchronized(this) {
                try {
                    INSTANCE?.close()
                } catch (_: Exception) {
                }
                INSTANCE = null
                try {
                    context.applicationContext.deleteDatabase(DATABASE_NAME)
                } catch (_: Exception) {
                }
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE?.let { return@synchronized it }
                val appContext = context.applicationContext
                val instance = try {
                    val candidate = buildRoomInstance(appContext)
                    // Verifikasi integritas skema secara langsung di background thread (hindari stall UI Thread saat Frame 1)
                    if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
                        candidate.openHelper.writableDatabase
                    }
                    candidate
                } catch (t: Throwable) {
                    android.util.Log.e(
                        TAG,
                        "Deteksi ketidaksesuaian skema/korupsi database pasca-update (${t.message}). Memulihkan database otomatis tanpa force close..."
                    )
                    try {
                        appContext.deleteDatabase(DATABASE_NAME)
                    } catch (_: Exception) {
                    }
                    buildRoomInstance(appContext)
                }
                INSTANCE = instance
                instance
            }
        }

        fun getInstance(context: Context): AppDatabase = getDatabase(context)
    }
}
