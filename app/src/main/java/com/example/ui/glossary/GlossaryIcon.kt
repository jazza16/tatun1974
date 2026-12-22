package com.example.ui.glossary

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.glossary.GlossaryEntry
import com.example.data.glossary.GlossaryProvider

/**
 * Ikon info kecil (18.dp) untuk membuka [GlossaryBottomSheet] berdasarkan [termId].
 * Tidak merender apa pun apabila [termId] tidak terdaftar di [GlossaryProvider].
 * Tetap mempertahankan area sentuh minimal 48.dp melalui [IconButton].
 */
@Composable
fun GlossaryIcon(
    termId: String,
    modifier: Modifier = Modifier,
    tint: Color = Color(0xFFFFC400)
) {
    val entry = remember(termId) { GlossaryProvider.get(termId) } ?: return
    var activeEntry by remember { mutableStateOf<GlossaryEntry?>(null) }

    IconButton(
        onClick = { activeEntry = entry },
        modifier = modifier.testTag("btn_glossary_icon_${termId.lowercase()}")
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = "Lihat arti istilah ${entry.istilah}",
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }

    activeEntry?.let { current ->
        GlossaryBottomSheet(
            entry = current,
            onDismiss = { activeEntry = null },
            onEntryClick = { next -> activeEntry = next }
        )
    }
}
