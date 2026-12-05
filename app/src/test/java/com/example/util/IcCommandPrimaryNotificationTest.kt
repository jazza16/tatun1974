package com.example.util

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.OfficerRoles
import com.example.data.repository.IcInstructionEntry
import com.example.data.repository.IncidentCommandRecord
import com.example.data.repository.IncidentCommandRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IcCommandPrimaryNotificationTest {

    private lateinit var context: Context
    private lateinit var notificationManager: NotificationManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancelAll()
        IcCommandNotificationHelper.resetForTesting(context)
        IcCommandNotificationHelper.suppressHardwareAlarmForTesting = true
    }

    @After
    fun tearDown() {
        notificationManager.cancelAll()
        IcCommandNotificationHelper.resetForTesting(context)
    }

    @Test
    fun `primary IC notification uses dedicated alarm channel MAX priority crimson accent and deep links to IC tab`() {
        val record = IncidentCommandRecord(
            incidentName = "Banjir Bandang DAS Manjunto",
            location = "Kec. Kota Mukomuko & Air Manjunto",
            status = IncidentCommandRecord.STATUS_TANGGAP_DARURAT,
            icName = "H. Choirul Huda, S.H.",
            icTitleAgency = "Bupati Mukomuko / Incident Commander (IC)",
            skNumber = com.example.model.OfficialDocumentNumbering.DEFAULT_IC_SK_NUMBER
        )
        val entry = IcInstructionEntry(
            id = "IC-INS-${System.currentTimeMillis()}",
            timestampWib = "04 Des 2026, 18:50 WIB",
            icName = "H. Choirul Huda, S.H.",
            icTitleAgency = "Bupati Mukomuko / Incident Commander (IC)",
            instructionText = "Aktifkan sirine evakuasi pesisir & kerahkan 3 perahu karet TRC sekarang.",
            priority = "KOMANDO UTAMA"
        )

        val posted = IcCommandNotificationHelper.postPrimaryIcCommandNotification(
            context = context,
            commandRecord = record,
            entry = entry
        )
        assertTrue("Notifikasi Primer IC wajib terkirim", posted)

        val channel = notificationManager.getNotificationChannel(IcCommandNotificationHelper.CHANNEL_ID)
        assertNotNull("Kanal khusus Notifikasi Primer IC wajib terdaftar", channel)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)

        val notifId = IcCommandNotificationHelper.notificationIdForInstruction(entry.id)
        val postedNotif = Shadows.shadowOf(notificationManager).getNotification(notifId)
        assertNotNull("Notifikasi Primer IC harus tampil di NotificationManager", postedNotif)
        assertEquals(IcCommandNotificationHelper.CHANNEL_ID, postedNotif.channelId)
        assertEquals(NotificationCompat.CATEGORY_ALARM, postedNotif.category)
        assertEquals(0xFFB91C1C.toInt(), postedNotif.color)

        val title = postedNotif.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = postedNotif.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        assertTrue("Judul wajib menandai PERINTAH PRIMER IC", title.contains("PERINTAH PRIMER IC"))
        assertTrue("Isi detail wajib menandai NOTIFIKASI PRIMER KOMANDO PUNCAK IC", bigText.contains("NOTIFIKASI PRIMER"))
        assertTrue(bigText.contains("Aktifkan sirine evakuasi pesisir"))

        val actionTitles = postedNotif.actions.map { it.title.toString() }
        assertTrue(actionTitles.contains("Buka Instruksi Komando IC"))
        assertTrue(actionTitles.contains("Panggil 117"))

        val bodyIntent = Shadows.shadowOf(postedNotif.contentIntent).savedIntent
        assertEquals(1, bodyIntent.getIntExtra(DisasterTriageNotificationManager.EXTRA_NAVIGATE_TAB, -1))
        assertTrue(bodyIntent.getBooleanExtra(DisasterTriageNotificationManager.EXTRA_OPEN_RUANG_KERJA, false))
        assertTrue(bodyIntent.getBooleanExtra(DisasterTriageNotificationManager.EXTRA_OPEN_TRC_COMMAND, false))
        assertEquals(0, bodyIntent.getIntExtra(DisasterTriageNotificationManager.EXTRA_OPEN_TRC_SUB_TAB, -1))
        assertEquals(entry.id, bodyIntent.getStringExtra(DisasterTriageNotificationManager.EXTRA_OPEN_IC_INSTRUCTION_ID))

        // Deduplication checks: second non-forced call skips, seeded IDs never post, acknowledge clears banner state
        assertFalse(
            IcCommandNotificationHelper.postPrimaryIcCommandNotification(context, record, entry, forceAlert = false)
        )
        assertFalse(
            IcCommandNotificationHelper.postPrimaryIcCommandNotification(
                context,
                record,
                entry.copy(id = "IC-INS-001"),
                forceAlert = true
            )
        )
        assertNotNull(IcCommandNotificationHelper.activePrimaryAlert.value)
        IcCommandNotificationHelper.acknowledgePrimaryInstruction(context, entry.id)
        assertNull(IcCommandNotificationHelper.activePrimaryAlert.value)
        assertTrue(IcCommandNotificationHelper.isInstructionAcknowledged(context, entry.id))
    }

    @Test
    fun `addIcInstruction immediately broadcasts Primary IC notification and tracks active alert`() {
        val repo = IncidentCommandRepository.getInstance(context)
        val result = repo.addIcInstruction(
            instructionText = "Segera evakuasi lansia & balita Desa Pasar Sebelah ke TES Balai Desa.",
            priority = "KOMANDO UTAMA",
            officerName = "Hitatun Arazak, S.Sos",
            officerNip = "197401282006041006",
            officerRole = OfficerRoles.MANAJER
        )
        assertTrue(result.isSuccess)
        val entry = result.getOrThrow()
        assertFalse(IcCommandNotificationHelper.isSeededDefaultId(entry.id))

        val notifId = IcCommandNotificationHelper.notificationIdForInstruction(entry.id)
        val postedNotif = Shadows.shadowOf(notificationManager).getNotification(notifId)
        assertNotNull("Menyiarkan instruksi IC wajib langsung memicu Notifikasi Primer", postedNotif)
        assertEquals(IcCommandNotificationHelper.CHANNEL_ID, postedNotif.channelId)
        assertEquals(entry.id, IcCommandNotificationHelper.activePrimaryAlert.value?.entry?.id)
    }
}
