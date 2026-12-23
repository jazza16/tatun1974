package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupScheduleConfig
import com.example.data.backup.ScheduledBackupLogEntry
import com.example.data.backup.ScheduledFirestoreBackupManager
import com.example.ui.components.AdminPrdChecklistStore
import com.example.ui.components.ScheduledBackupControlCard
import com.example.util.SopOperasionalSipagarPdfExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScheduledFirestoreBackupManagerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `schedule and log firestore maps satisfy strict rules keys and bounds`() {
        val cfg = BackupScheduleConfig(
            weeklyEnabled = true,
            monthlyEnabled = true,
            clientAutoSyncEnabled = true,
            bucketName = "jazzakallah.firebasestorage.app",
            databaseId = "ai-studio-android-cuacamuk-a1e6cb6f-11e7-41ba-90f4-82c9adb67961",
            lastWeeklyBackupAt = 1_765_800_000_000L,
            lastMonthlyBackupAt = 0L,
            lastServerExportAt = 1_765_800_100_000L,
            lastBackupStatus = "SUCCESS",
            lastBackupUri = "gs://jazzakallah.firebasestorage.app/scheduled_backups/weekly/2026-12/bk_1.json.gz",
            lastBackupDetail = "Arsip berhasil",
            updatedByUid = "uid_admin_01",
            updatedByName = "HITATUN ARAZAK",
            updatedAt = 1_765_800_200_000L
        )

        val cfgMap = ScheduledFirestoreBackupManager.buildScheduleFirestoreMap(cfg, "uid_admin_01")
        assertEquals(true, cfgMap["weeklyEnabled"])
        assertEquals(true, cfgMap["monthlyEnabled"])
        assertEquals("uid_admin_01", cfgMap["updatedByUid"])
        assertEquals("jazzakallah.firebasestorage.app", cfgMap["bucketName"])

        val logEntry = ScheduledBackupLogEntry(
            backupId = "bk_weekly_20261216",
            ownerUid = "uid_admin_01",
            frequency = "WEEKLY",
            mode = "CLIENT_WORKMANAGER_STORAGE",
            status = "SUCCESS",
            databaseId = "ai-studio-android-cuacamuk-a1e6cb6f-11e7-41ba-90f4-82c9adb67961",
            bucketName = "jazzakallah.firebasestorage.app",
            storagePath = "scheduled_backups/weekly/2026-12/bk_weekly_20261216.json.gz",
            downloadUrl = "",
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            documentCount = 55,
            sizeBytes = 24_576L,
            createdAt = 1_765_800_200_000L,
            detail = "Tersimpan 55 dokumen"
        )

        val logMap = ScheduledFirestoreBackupManager.buildBackupLogFirestoreMap(logEntry)
        assertEquals("bk_weekly_20261216", logMap["backupId"])
        assertEquals("WEEKLY", logMap["frequency"])
        assertFalse(logMap.containsKey("downloadUrl")) // blank optional omitted cleanly
        assertTrue(logMap.containsKey("detail"))
    }

    @Test
    fun `admin prd checklist schema v3 auto-marks scheduled backup completed and sop 4_1 updated`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        // Simulasikan prefs lama schema v2
        context.getSharedPreferences("sipagar_admin_prd_checklist", Context.MODE_PRIVATE)
            .edit()
            .putInt("sync_schema_version", 2)
            .putBoolean("item_done_prd_roadmap_scheduled_backup", false)
            .commit()

        val map = AdminPrdChecklistStore.loadCompletionMap(context)
        assertEquals(true, map["prd_roadmap_scheduled_backup"])

        val sopChapters = SopOperasionalSipagarPdfExporter.buildOfficialSopChapters()
        val bab4 = sopChapters.first { it.chapterNumber == "BAB 4" }
        val sec41 = bab4.sections.first { it.code == "4.1" }
        assertTrue(sec41.details.any { it.contains("scheduledWeeklyFirestoreBackup") })
        assertTrue(sec41.details.any { it.contains("scheduledMonthlyFirestoreBackup") })
    }

    @Test
    fun `scheduled backup control card renders toggles and action buttons`() {
        composeTestRule.setContent {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                ScheduledBackupControlCard()
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("card_scheduled_firestore_backup").assertIsDisplayed()
        composeTestRule.onNodeWithTag("switch_weekly_scheduled_backup").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("switch_monthly_scheduled_backup").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_run_backup_now").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_trigger_cloud_function_backup").performScrollTo().assertIsDisplayed()
    }
}
