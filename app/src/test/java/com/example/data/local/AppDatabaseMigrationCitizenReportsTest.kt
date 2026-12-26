package com.example.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppDatabaseMigrationCitizenReportsTest {

    @Test
    fun migrateFrom38Through48_preservesReportsAndMatchesRoomSchema() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val dbName = "test_migration_38_to_48_${System.currentTimeMillis()}.db"

        try {
            // 1. Seed semua tabel baseline Room terlebih dahulu, lalu ubah citizen_disaster_reports ke skema v38
            //    dan hapus tabel-tabel yang baru dibuat di v39..v47 agar simulasi upgrade v38 -> v48 100% akurat.
            val seedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            seedDb.openHelper.writableDatabase
            seedDb.close()

            val rawDb = context.openOrCreateDatabase(dbName, Context.MODE_PRIVATE, null)
            rawDb.execSQL("DROP TABLE IF EXISTS `sla_delegation_mandates`")
            rawDb.execSQL("DROP TABLE IF EXISTS `sla_delegation_standby`")
            rawDb.execSQL("DROP TABLE IF EXISTS `eoffice_archives`")
            rawDb.execSQL("DROP TABLE IF EXISTS `mesh_chat_messages`")
            rawDb.execSQL("DROP TABLE IF EXISTS `jitupasna_damage`")
            rawDb.execSQL("DROP TABLE IF EXISTS `jitupasna_loss`")
            rawDb.execSQL("DROP TABLE IF EXISTS `field_documentations`")
            rawDb.execSQL("DROP TABLE IF EXISTS `field_doc_report_links`")
            rawDb.execSQL("DROP TABLE IF EXISTS `pusdalops_shifts`")
            rawDb.execSQL("DROP TABLE IF EXISTS `shift_checklists`")
            rawDb.execSQL("DROP TABLE IF EXISTS `fcm_tokens`")
            rawDb.execSQL("DROP TABLE IF EXISTS `citizen_disaster_reports`")
            rawDb.execSQL(
                """
                CREATE TABLE `citizen_disaster_reports` (
                    `id` TEXT NOT NULL PRIMARY KEY,
                    `disasterType` TEXT NOT NULL,
                    `incidentTime` TEXT NOT NULL,
                    `incidentLocation` TEXT NOT NULL,
                    `district` TEXT NOT NULL,
                    `village` TEXT NOT NULL,
                    `latitude` REAL NOT NULL,
                    `longitude` REAL NOT NULL,
                    `gpsAccuracyMeters` REAL,
                    `isGpsVerified` INTEGER NOT NULL,
                    `casualtiesDead` INTEGER NOT NULL,
                    `casualtiesInjured` INTEGER NOT NULL,
                    `casualtiesMissing` INTEGER NOT NULL,
                    `photoUri` TEXT,
                    `proofPhotoUri` TEXT,
                    `reporterName` TEXT NOT NULL,
                    `reporterPhone` TEXT NOT NULL,
                    `additionalNotes` TEXT NOT NULL,
                    `timestamp` INTEGER NOT NULL,
                    `status` TEXT NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    `handledByOfficerName` TEXT NOT NULL,
                    `handledByOfficerNip` TEXT NOT NULL,
                    `handledByOfficerRole` TEXT NOT NULL,
                    `isSyncedToCloud` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            rawDb.execSQL(
                """
                INSERT INTO `citizen_disaster_reports` (
                    `id`, `disasterType`, `incidentTime`, `incidentLocation`,
                    `district`, `village`, `latitude`, `longitude`,
                    `gpsAccuracyMeters`, `isGpsVerified`, `casualtiesDead`,
                    `casualtiesInjured`, `casualtiesMissing`, `photoUri`, `proofPhotoUri`,
                    `reporterName`, `reporterPhone`, `additionalNotes`, `timestamp`,
                    `status`, `updatedAt`, `handledByOfficerName`,
                    `handledByOfficerNip`, `handledByOfficerRole`, `isSyncedToCloud`
                ) VALUES (
                    'LAP-LEGACY-38', 'Banjir', '08:00 WIB', 'Jl. Pantai Indah',
                    'Kota Mukomuko', 'Pasar Mukomuko', -2.58, 101.12,
                    12.0, 1, 0, 1, 0, NULL, NULL,
                    'Warga Uji', '081200001111', 'Genangan setinggi 40 cm', 1700000000000,
                    'Menunggu', 1700000000000, '', '', '', 1
                )
                """.trimIndent()
            )
            rawDb.execSQL("PRAGMA user_version = 38")
            rawDb.close()

            // 2. Jalankan migrasi Room v38 -> v48 TANPA fallbackToDestructiveMigration
            val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .addMigrations(
                    AppDatabase.MIGRATION_38_39,
                    AppDatabase.MIGRATION_39_40,
                    AppDatabase.MIGRATION_40_41,
                    AppDatabase.MIGRATION_41_42,
                    AppDatabase.MIGRATION_42_43,
                    AppDatabase.MIGRATION_43_44,
                    AppDatabase.MIGRATION_44_45,
                    AppDatabase.MIGRATION_45_46,
                    AppDatabase.MIGRATION_46_47,
                    AppDatabase.MIGRATION_47_48
                )
                .allowMainThreadQueries()
                .build()

            try {
                // Pastikan skema Room tervalidasi penuh & data lama tetap utuh
                val reports = migratedDb.weatherDao().getAllCitizenDisasterReportsSync()
                assertEquals(1, reports.size)
                assertEquals("LAP-LEGACY-38", reports.first().id)
                assertEquals("WARGA", reports.first().jenisPelapor)

                // Pastikan 7 index citizen_disaster_reports terbentuk lengkap
                val indices = mutableSetOf<String>()
                migratedDb.openHelper.readableDatabase
                    .query("PRAGMA index_list(`citizen_disaster_reports`)")
                    .use { c ->
                        val nameIdx = c.getColumnIndex("name")
                        while (c.moveToNext()) {
                            indices += c.getString(nameIdx)
                        }
                    }
                assertTrue(indices.contains("index_citizen_disaster_reports_timestamp"))
                assertTrue(indices.contains("index_citizen_disaster_reports_status"))
                assertTrue(indices.contains("index_citizen_disaster_reports_district"))
                assertTrue(indices.contains("index_citizen_disaster_reports_disasterType"))
                assertTrue(indices.contains("index_citizen_disaster_reports_status_timestamp"))
                assertTrue(indices.contains("index_citizen_disaster_reports_district_timestamp"))
                assertTrue(indices.contains("index_citizen_disaster_reports_district_status"))
            } finally {
                migratedDb.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration47To48_repairsPartialLegacyCitizenDisasterReportsTable() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val dbName = "test_migration_47_repair_${System.currentTimeMillis()}.db"

        try {
            // 1. Buat database baseline lengkap lalu ganti citizen_disaster_reports menjadi tabel parsial v47
            //    yang kehilangan kolom baru + index (penyebab nyata "Migration didn't properly handle: citizen_disaster_reports")
            val seedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            seedDb.openHelper.writableDatabase
            seedDb.close()

            val rawDb = context.openOrCreateDatabase(dbName, Context.MODE_PRIVATE, null)
            rawDb.execSQL("DROP TABLE IF EXISTS `citizen_disaster_reports`")
            rawDb.execSQL(
                """
                CREATE TABLE `citizen_disaster_reports` (
                    `id` TEXT NOT NULL PRIMARY KEY,
                    `disasterType` TEXT NOT NULL,
                    `incidentTime` TEXT NOT NULL,
                    `incidentLocation` TEXT NOT NULL,
                    `district` TEXT NOT NULL,
                    `village` TEXT NOT NULL,
                    `latitude` REAL NOT NULL,
                    `longitude` REAL NOT NULL,
                    `gpsAccuracyMeters` REAL,
                    `isGpsVerified` INTEGER NOT NULL,
                    `casualtiesDead` INTEGER NOT NULL,
                    `casualtiesInjured` INTEGER NOT NULL,
                    `casualtiesMissing` INTEGER NOT NULL,
                    `photoUri` TEXT,
                    `reporterName` TEXT NOT NULL,
                    `reporterPhone` TEXT NOT NULL,
                    `additionalNotes` TEXT NOT NULL,
                    `timestamp` INTEGER NOT NULL,
                    `status` TEXT NOT NULL
                )
                """.trimIndent()
            )
            rawDb.execSQL(
                """
                INSERT INTO `citizen_disaster_reports` (
                    `id`, `disasterType`, `incidentTime`, `incidentLocation`,
                    `district`, `village`, `latitude`, `longitude`,
                    `gpsAccuracyMeters`, `isGpsVerified`, `casualtiesDead`,
                    `casualtiesInjured`, `casualtiesMissing`, `photoUri`,
                    `reporterName`, `reporterPhone`, `additionalNotes`, `timestamp`, `status`
                ) VALUES (
                    'LAP-PARTIAL-47', 'Longsor', '09:30 WIB', 'Desa Air Bikuk',
                    'Pondok Suguh', 'Air Bikuk', -2.85, 101.35,
                    null, 0, 0, 0, 0, null,
                    'Pelapor Lama', '081311112222', 'Akses jalan tertutup', 1710000000000, 'Diproses'
                )
                """.trimIndent()
            )
            rawDb.execSQL("PRAGMA user_version = 47")
            rawDb.close()

            val repairedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .addMigrations(AppDatabase.MIGRATION_47_48)
                .allowMainThreadQueries()
                .build()

            try {
                val reports = repairedDb.weatherDao().getAllCitizenDisasterReportsSync()
                assertEquals(1, reports.size)
                val row = reports.first()
                assertEquals("LAP-PARTIAL-47", row.id)
                assertEquals(1710000000000L, row.updatedAt)
                assertEquals("WARGA", row.jenisPelapor)
                assertFalse(row.handledByOfficerName.isNotEmpty())
            } finally {
                repairedDb.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }
}
