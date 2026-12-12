package com.example.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.PreparednessBuiltInBank
import com.example.model.PreparednessCategory
import com.example.model.PreparednessNotificationPrefs
import com.example.util.PreparednessEducationNotificationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PreparednessEducationTest {

    private lateinit var context: Context
    private lateinit var repository: PreparednessEducationRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("bpbd_preparedness_edu_v1", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        repository = PreparednessEducationRepository.getInstance(context)
    }

    @Test
    fun builtInBank_contains36UniqueMessages_andStartsWithEarlyWarningEarlyActionQuote() {
        val messages = PreparednessBuiltInBank.MESSAGES
        assertEquals(36, messages.size)
        assertEquals(36, messages.map { it.id }.toSet().size)

        val first = messages.first()
        assertEquals("Early Warning harus menghasilkan Early Action", first.title)
        assertTrue(
            first.body.contains(
                "Peringatan yang berhasil bukan sekadar peringatan yang dikirim, melainkan yang diterima, dipahami, dipercaya dan ditindaklanjuti. Tujuan akhirnya adalah menyelamatkan jiwa."
            )
        )
        // Seluruh 7 pilar tema kesiapsiagaan terwakili
        val coveredCategories = messages.map { it.categoryEnum }.toSet()
        assertEquals(PreparednessCategory.entries.toSet(), coveredCategories)
    }

    @Test
    fun shuffleBag_cyclesThroughAllUniqueMessagesWithoutImmediateRepeat() {
        val total = repository.getAllActiveMessages().size
        assertTrue(total >= 36)

        val firstCycleIds = mutableListOf<String>()
        repeat(total) {
            firstCycleIds.add(repository.pickNextNonRepeatingMessage(recordAsDelivered = false).id)
        }
        assertEquals(total, firstCycleIds.toSet().size)

        // Putaran berikutnya tidak boleh langsung mengulang pesan terakhir putaran sebelumnya
        val firstOfNextCycle = repository.pickNextNonRepeatingMessage(recordAsDelivered = false).id
        assertNotEquals(firstCycleIds.last(), firstOfNextCycle)
    }

    @Test
    fun cloudCrud_enforcesOfficerRbacAndInputValidation() {
        // Warga & Relawan harus ditolak
        val citizenAttempt = repository.addCloudMessage(
            title = "Siaga Hujan Lebat",
            body = "Siapkan tas siaga bencana sebelum curah hujan meningkat di wilayah sungai.",
            category = PreparednessCategory.BANJIR_LONGSOR,
            actionTip = "Pantau TMA sungai melalui SIPAGAR KITA.",
            officerName = "Warga Umum",
            officerNip = "",
            officerRole = "Warga"
        )
        assertTrue(citizenAttempt.isFailure)

        val volunteerAttempt = repository.addCloudMessage(
            title = "Siaga Hujan Lebat",
            body = "Siapkan tas siaga bencana sebelum curah hujan meningkat di wilayah sungai.",
            category = PreparednessCategory.BANJIR_LONGSOR,
            actionTip = "Pantau TMA sungai melalui SIPAGAR KITA.",
            officerName = "Relawan Desa",
            officerNip = "",
            officerRole = "Relawan"
        )
        assertTrue(volunteerAttempt.isFailure)

        // Input terlalu pendek harus ditolak
        val shortTitleAttempt = repository.addCloudMessage(
            title = "Hai",
            body = "Isi pesan kesiapsiagaan yang cukup panjang untuk edukasi masyarakat.",
            category = PreparednessCategory.EARLY_ACTION,
            actionTip = "",
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
        assertTrue(shortTitleAttempt.isFailure)

        // Petugas Pusdalops sah berhasil menambahkan, menonaktifkan, lalu menghapus pesan Cloud
        val created = repository.addCloudMessage(
            title = "Waspada Angin Kencang Pesisir Mukomuko",
            body = "Amankan benda ringan di sekitar rumah dan hindari berteduh di bawah pohon lapuk atau baliho saat hujan disertai angin kencang.",
            category = PreparednessCategory.EARLY_ACTION,
            actionTip = "Cabut perangkat listrik tidak perlu dan pantau peringatan dini BMKG.",
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
        assertTrue(created.isSuccess)
        val createdMsg = created.getOrThrow()
        assertTrue(repository.getAllActiveMessages().any { it.id == createdMsg.id })

        val toggled = repository.toggleCloudMessageActive(
            messageId = createdMsg.id,
            isActive = false,
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
        assertTrue(toggled.isSuccess)
        assertFalse(repository.getAllActiveMessages().any { it.id == createdMsg.id })

        val deleted = repository.deleteCloudMessage(createdMsg.id, "Manajer Pusdalops-PB")
        assertTrue(deleted.isSuccess)
        assertFalse(repository.cloudMessages.value.any { it.id == createdMsg.id })
    }

    @Test
    fun schedulingPolicy_respectsQuietHoursIntervalAndEmergencySuppression() {
        val prefs = PreparednessNotificationPrefs(
            enabled = true,
            intervalDays = 1,
            quietStartHourWib = 20,
            quietEndHourWib = 8
        )
        val now = 1_760_000_000_000L

        // Jam tenang malam (21:00 WIB & 05:00 WIB) -> ditahan
        assertFalse(
            PreparednessEducationNotificationHelper.shouldDeliverScheduledNow(
                prefs = prefs,
                lastDeliveredAtMs = 0L,
                isEmergencySuppressionActive = false,
                nowMs = now,
                hourWib = 21
            )
        )
        assertFalse(
            PreparednessEducationNotificationHelper.shouldDeliverScheduledNow(
                prefs = prefs,
                lastDeliveredAtMs = 0L,
                isEmergencySuppressionActive = false,
                nowMs = now,
                hourWib = 5
            )
        )

        // Jam aktif siang (10:00 WIB) tanpa darurat -> boleh kirim
        assertTrue(
            PreparednessEducationNotificationHelper.shouldDeliverScheduledNow(
                prefs = prefs,
                lastDeliveredAtMs = 0L,
                isEmergencySuppressionActive = false,
                nowMs = now,
                hourWib = 10
            )
        )

        // Sedang Tanggap Darurat aktif -> ditunda sementara
        assertFalse(
            PreparednessEducationNotificationHelper.shouldDeliverScheduledNow(
                prefs = prefs,
                lastDeliveredAtMs = 0L,
                isEmergencySuppressionActive = true,
                nowMs = now,
                hourWib = 10
            )
        )

        // Baru saja dikirim 6 jam lalu dengan interval 1 hari -> belum waktunya
        val sixHoursAgo = now - (6L * 60L * 60L * 1000L)
        assertFalse(
            PreparednessEducationNotificationHelper.shouldDeliverScheduledNow(
                prefs = prefs,
                lastDeliveredAtMs = sixHoursAgo,
                isEmergencySuppressionActive = false,
                nowMs = now,
                hourWib = 10
            )
        )

        // Sudah lewat 24 jam -> siap kirim pesan berikutnya
        val oneDayAgo = now - (24L * 60L * 60L * 1000L)
        assertTrue(
            PreparednessEducationNotificationHelper.shouldDeliverScheduledNow(
                prefs = prefs,
                lastDeliveredAtMs = oneDayAgo,
                isEmergencySuppressionActive = false,
                nowMs = now,
                hourWib = 10
            )
        )

        // Jika warga mematikan sakelar notifikasi edukasi -> selalu false
        assertFalse(
            PreparednessEducationNotificationHelper.shouldDeliverScheduledNow(
                prefs = prefs.copy(enabled = false),
                lastDeliveredAtMs = 0L,
                isEmergencySuppressionActive = false,
                nowMs = now,
                hourWib = 10
            )
        )
    }
}
