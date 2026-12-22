package com.example.ui.sop

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.OfficerAuthManager
import com.example.data.sop.SopAuditLogger
import com.example.data.sop.SopProvider

/**
 * Tombol ikon info (i) reusable untuk membuka [SopBottomSheet] berdasarkan [sopId].
 * Mempertahankan area sentuh standar M3 >= 48.dp.
 */
@Composable
fun SopInfoIcon(
    sopId: String,
    modifier: Modifier = Modifier,
    officerNip: String = "",
    officerName: String = "",
    officerRole: String = "",
    tint: Color = CentralSopCyan,
    contentDescription: String = "Buka SOP $sopId"
) {
    val context = LocalContext.current
    var showSheet by remember { mutableStateOf(false) }

    val resolvedNip = remember(officerNip, context) {
        officerNip.trim().ifBlank {
            runCatching { OfficerAuthManager(context).getOfficerBadgeId() }.getOrDefault("")
        }
    }
    val sop = remember(sopId) { SopProvider.get(sopId) }

    IconButton(
        onClick = { showSheet = true },
        modifier = modifier.testTag("btn_sop_info_${sopId.lowercase()}")
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }

    if (showSheet) {
        val needsAck = sop != null && sop.wajibAck &&
            !SopAuditLogger.isAcked(context, resolvedNip, sop.id, sop.versi)
        SopBottomSheet(
            sopId = sopId,
            onDismiss = { showSheet = false },
            showAck = needsAck,
            onAck = { showSheet = false },
            officerNip = resolvedNip,
            officerName = officerName,
            officerRole = officerRole,
            konteks = "ikon_info"
        )
    }
}
