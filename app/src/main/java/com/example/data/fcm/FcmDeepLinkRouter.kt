package com.example.data.fcm

import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

sealed class FcmDeepLinkTarget {
    data class Sos(val sosId: String) : FcmDeepLinkTarget()
    data class LaporanWarga(val reportId: String) : FcmDeepLinkTarget()
    data class SlaOverdue(val reportId: String) : FcmDeepLinkTarget()
    data class PeringatanDini(val alertId: String) : FcmDeepLinkTarget()
    data class DelegasiMandat(val mandateId: String) : FcmDeepLinkTarget()
    data object ShiftSerahTerima : FcmDeepLinkTarget()
    data class ChecklistFailed(val shiftId: String) : FcmDeepLinkTarget()
    data class GbvDarurat(val reportId: String) : FcmDeepLinkTarget()
}

/**
 * Router deep link `sipagar://...` untuk notifikasi FCM dan pengingat shift lokal.
 * Bersifat additive: UI mana pun dapat mengamati [pendingTarget] dan memanggil [consume].
 */
object FcmDeepLinkRouter {
    private val _pendingTarget = MutableStateFlow<FcmDeepLinkTarget?>(null)
    val pendingTarget: StateFlow<FcmDeepLinkTarget?> = _pendingTarget.asStateFlow()

    fun handleIntent(intent: Intent?): FcmDeepLinkTarget? {
        if (intent == null) return null
        val target = parseUri(intent.data)
            ?: parseUri(intent.getStringExtra(SipagarFcmService.EXTRA_DEEP_LINK)?.let { runCatching { Uri.parse(it) }.getOrNull() })
            ?: parseFromExtras(
                type = intent.getStringExtra(SipagarFcmService.EXTRA_TYPE),
                incidentId = intent.getStringExtra(SipagarFcmService.EXTRA_INCIDENT_ID)
            )
        if (target != null) {
            _pendingTarget.value = target
        }
        return target
    }

    fun consume() {
        _pendingTarget.value = null
    }

    private fun parseUri(uri: Uri?): FcmDeepLinkTarget? {
        if (uri == null || !uri.scheme.equals("sipagar", ignoreCase = true)) return null
        val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
        val id = uri.pathSegments.firstOrNull()?.trim().orEmpty()
        return when (host) {
            "sos" -> FcmDeepLinkTarget.Sos(id)
            "laporan", "laporan_warga" -> FcmDeepLinkTarget.LaporanWarga(id)
            "sla" -> FcmDeepLinkTarget.SlaOverdue(id)
            "ews", "peringatan_dini" -> FcmDeepLinkTarget.PeringatanDini(id)
            "delegasi" -> FcmDeepLinkTarget.DelegasiMandat(id)
            "shift" -> FcmDeepLinkTarget.ShiftSerahTerima
            "checklist" -> FcmDeepLinkTarget.ChecklistFailed(id)
            "gbv" -> FcmDeepLinkTarget.GbvDarurat(id)
            else -> null
        }
    }

    private fun parseFromExtras(type: String?, incidentId: String?): FcmDeepLinkTarget? {
        val cleanType = type?.trim()?.uppercase(Locale.ROOT).orEmpty()
        val cleanId = incidentId?.trim().orEmpty()
        return when (cleanType) {
            "SOS" -> FcmDeepLinkTarget.Sos(cleanId)
            "LAPORAN_WARGA" -> FcmDeepLinkTarget.LaporanWarga(cleanId)
            "SLA_OVERDUE" -> FcmDeepLinkTarget.SlaOverdue(cleanId)
            "PERINGATAN_DINI" -> FcmDeepLinkTarget.PeringatanDini(cleanId)
            "DELEGASI_AKTIF" -> FcmDeepLinkTarget.DelegasiMandat(cleanId)
            "SHIFT_REMINDER" -> FcmDeepLinkTarget.ShiftSerahTerima
            "CHECKLIST_FAILED" -> FcmDeepLinkTarget.ChecklistFailed(cleanId)
            "GBV_DARURAT" -> FcmDeepLinkTarget.GbvDarurat(cleanId)
            else -> null
        }
    }
}
