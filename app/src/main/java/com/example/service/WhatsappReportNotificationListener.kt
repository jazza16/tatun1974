package com.example.service

import android.app.Notification
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.local.AiReportDraftEntity
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.WaCapturePolicy
import com.example.data.repository.WaCapturePolicyRepository
import com.example.security.AiRedactor
import com.example.training.SandboxTrainingManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * NotificationListenerService additive untuk Jarvis Standby auto-capture laporan bencana
 * dari grup WhatsApp resmi BPBD (`com.whatsapp` / `com.whatsapp.w4b`).
 *
 * ATURAN MUTLAK:
 * - Sandbox Demo / Demo Session: NONAKTIF total.
 * - PDP: Opt-in eksplisit + `wa_capture_policy.enabled == true` + filter grup whitelist +
 *   redaksi PII lokal sebelum AI; tidak pernah menyimpan chat non-whitelist.
 * - Hanya menyimpan draf berstatus `DRAFT_AI` di Room (`ai_report_drafts`); TIDAK auto-save
 *   atau auto-sync ke Cloud Firestore.
 */
class WhatsappReportNotificationListener : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        serviceScope.launch {
            val repo = WaCapturePolicyRepository(applicationContext)
            if (repo.shouldBackgroundRefresh()) {
                repo.refreshPolicyFromFirestore()
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return

        // 1. Guard Sandbox Demo: NLS/Jarvis wajib nonaktif saat Mode Latihan / Demo
        if (SandboxTrainingManager.isSandboxModeActive() ||
            OfficerAuthManager.isDemoSessionActive(applicationContext)
        ) {
            return
        }

        // 2. Baca policy dinamis (cache lokal, default aman enabled = false) + opt-in eksplisit
        val policyRepo = WaCapturePolicyRepository(applicationContext)
        if (policyRepo.shouldBackgroundRefresh()) {
            serviceScope.launch { policyRepo.refreshPolicyFromFirestore() }
        }
        val policy = policyRepo.getCachedPolicy()
        if (!policy.enabled || !policyRepo.isLocalPdpOptInEnabled()) {
            return
        }

        // 3. Filter paket WhatsApp sesuai allowedPackages (com.whatsapp / com.whatsapp.w4b)
        val pkg = sbn.packageName.orEmpty()
        if (pkg !in policy.allowedPackages) {
            return
        }

        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0 ||
            (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        ) {
            return
        }

        val extras = notification.extras ?: return
        val extracted = extractNotificationPayload(extras)

        // 4. Cocokkan nama grup ternormalisasi terhadap whitelist allowedGroups
        val candidateTitles = listOfNotNull(
            extracted.conversationTitle,
            extracted.title,
            extracted.subText
        ).filter { it.isNotBlank() }

        val matchedGroupName = candidateTitles.firstOrNull { candidate ->
            WaCapturePolicyRepository.matchesAllowedGroup(candidate, policy.allowedGroups)
        } ?: return // Abaikan chat selain grup whitelist (PDP: jangan simpan/log)

        // 5. Cek allowedSenders bila tidak kosong (kosong = semua anggota grup diizinkan)
        if (policy.allowedSenders.isNotEmpty()) {
            val sendersToCheck = extracted.senders.ifEmpty {
                listOfNotNull(extracted.fallbackSender)
            }
            val senderAllowed = sendersToCheck.any { sender ->
                val cleanSender = sender.trim().lowercase(Locale.ROOT)
                policy.allowedSenders.any { allowed ->
                    val cleanAllowed = allowed.trim().lowercase(Locale.ROOT)
                    cleanAllowed.isNotBlank() &&
                        (cleanSender == cleanAllowed || cleanSender.contains(cleanAllowed))
                }
            }
            if (!senderAllowed) return
        }

        val rawBody = extracted.bodyText.trim()

        // 6. Media-only check ("Foto", "Gambar", "Video", "Stiker", "Dokumen") -> abaikan + notifikasi fallback
        if (policy.ignoreMediaOnly && isMediaOnlyMessage(rawBody)) {
            JarvisStandbyManager.notifyMediaOnlyFallback(
                context = applicationContext,
                groupName = matchedGroupName
            )
            return
        }

        // 7. Truncation check (tidak mengandung requireClosingMarker / berakhiran … atau ... / ringkasan grup)
        if (isTruncatedOrSummaryMessage(rawBody, policy)) {
            JarvisStandbyManager.notifyTruncatedFallback(
                context = applicationContext,
                groupName = matchedGroupName,
                fallbackMessage = policy.fallbackTruncatedMessage
            )
            return
        }

        // 8. Required keywords check
        if (policy.requiredKeywords.isNotEmpty()) {
            val lowerBody = rawBody.lowercase(Locale.ROOT)
            val hasKeyword = policy.requiredKeywords.any { kw ->
                kw.isNotBlank() && lowerBody.contains(kw.trim().lowercase(Locale.ROOT))
            }
            if (!hasKeyword) return
        }

        // 9. Deduplikasi via hash teks + timestamp di prefs lokal
        if (AiRedactor.isDuplicateAndMark(applicationContext, rawBody, sbn.postTime)) {
            return
        }

        // 10. Redaksi PII lokal -> panggil SupabaseAiClient.ekstrakLaporanBencanaWa() -> simpan DRAFT_AI di Room
        serviceScope.launch {
            val result = JarvisStandbyManager.processTextToAiDrafts(
                context = applicationContext,
                rawText = rawBody,
                groupName = matchedGroupName,
                source = AiReportDraftEntity.SOURCE_WA_NLS
            )
            result.onSuccess { drafts ->
                if (drafts.isNotEmpty()) {
                    JarvisStandbyManager.notifyDraftsReadyForReview(
                        context = applicationContext,
                        groupName = matchedGroupName,
                        draftTitles = drafts.map { it.draftTitle }
                    )
                }
            }.onFailure { err ->
                Log.w(TAG, "Ekstraksi NLS grup resmi gagal (${err.javaClass.simpleName}).")
            }
        }
    }

    internal data class ExtractedNotifContent(
        val conversationTitle: String,
        val title: String,
        val subText: String,
        val bodyText: String,
        val senders: List<String>,
        val fallbackSender: String?
    )

    private fun extractNotificationPayload(extras: Bundle): ExtractedNotifContent {
        val conversationTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString().orEmpty()
        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val extraText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()

        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { line -> line.isNotBlank() } }
            .orEmpty()

        val messageRecords = extractMessagingStyleMessages(extras)
        val senders = messageRecords.mapNotNull { it.first?.takeIf { s -> s.isNotBlank() } }.distinct()
        val messagesText = messageRecords
            .mapNotNull { it.second.takeIf { m -> m.isNotBlank() } }
            .joinToString("\n")

        // Pilih teks terlengkap dari EXTRA_MESSAGES, EXTRA_BIG_TEXT, EXTRA_TEXT_LINES, atau EXTRA_TEXT
        val candidateBodies = listOf(
            messagesText,
            bigText,
            textLines.joinToString("\n"),
            extraText
        ).map { it.trim() }.filter { it.isNotBlank() }

        val bestBody = candidateBodies.maxByOrNull { it.length }.orEmpty()
        val fallbackSender = rawTitle.substringAfter(":", "").trim().takeIf { it.isNotBlank() }

        return ExtractedNotifContent(
            conversationTitle = conversationTitle,
            title = rawTitle,
            subText = subText,
            bodyText = bestBody,
            senders = senders,
            fallbackSender = fallbackSender
        )
    }

    @Suppress("DEPRECATION")
    private fun extractMessagingStyleMessages(extras: Bundle): List<Pair<String?, String>> {
        val rawArray: Array<Parcelable>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable::class.java)
        } else {
            extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        }
        if (rawArray.isNullOrEmpty()) return emptyList()

        val out = ArrayList<Pair<String?, String>>(rawArray.size)
        for (item in rawArray) {
            val bundle = item as? Bundle ?: continue
            val text = bundle.getCharSequence("text")?.toString()?.trim().orEmpty()
            val senderStr = bundle.getCharSequence("sender")?.toString()?.trim()
                ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    bundle.getParcelable<android.app.Person>("sender_person")?.name?.toString()?.trim()
                } else {
                    null
                }
            if (text.isNotBlank()) {
                out.add(senderStr to text)
            }
        }
        return out
    }

    companion object {
        private const val TAG = "JarvisNls"

        private val MEDIA_PREFIX_EMOJI_REGEX = Regex("""^[\p{So}\p{Cn}\s•:\-]+""")
        private val MEDIA_ONLY_WORDS = setOf(
            "foto", "gambar", "video", "stiker", "dokumen",
            "photo", "image", "sticker", "document",
            "audio", "pesan suara", "voice message", "gif", "kontak", "contact"
        )
        private val GROUP_SUMMARY_REGEX = Regex(
            """(?i)^(?:\d+\s+(?:pesan baru|new messages?|pesan dari \d+ chat)|ringkasan.*pesan).*$"""
        )

        internal fun isMediaOnlyMessage(rawBody: String): Boolean {
            if (rawBody.isBlank()) return true
            val bodyWithoutSender = rawBody.substringAfter(": ", rawBody).trim()
            val cleaned = MEDIA_PREFIX_EMOJI_REGEX.replace(bodyWithoutSender, "")
                .trim()
                .lowercase(Locale.ROOT)
            if (cleaned.isBlank()) return true
            if (cleaned in MEDIA_ONLY_WORDS) return true
            return MEDIA_ONLY_WORDS.any { token ->
                cleaned == token || cleaned.startsWith("$token (") || cleaned.startsWith("$token •")
            }
        }

        internal fun isTruncatedOrSummaryMessage(rawBody: String, policy: WaCapturePolicy): Boolean {
            val trimmed = rawBody.trim()
            if (trimmed.isBlank()) return true
            if (trimmed.endsWith("…") || trimmed.endsWith("...")) return true
            if (GROUP_SUMMARY_REGEX.matches(trimmed)) return true
            val marker = policy.requireClosingMarker.trim()
            if (marker.isNotBlank() && !trimmed.contains(marker, ignoreCase = true)) {
                return true
            }
            return false
        }
    }
}
