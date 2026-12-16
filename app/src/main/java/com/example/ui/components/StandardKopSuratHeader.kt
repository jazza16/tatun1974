package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.repository.DocumentSettingsRepository
import com.example.model.DocumentSettings
import com.example.util.ReportExporter

/**
 * Komponen Jetpack Compose **Kop Surat Standar Resmi Perangkat Daerah**
 * sesuai **Perbup Mukomuko No. 16 Tahun 2024** dan `ReportExporter.drawKopSuratResmi`:
 * - Logo Kiri  : 1 Lambang Kabupaten Mukomuko (tanpa logo kedua di sisi kanan)
 * - Teks Tengah: Huruf Sans-Serif (Arial) dengan rasio Pemerintah Daerah : Perangkat Daerah = 3 : 4
 * - Garis Bawah: Garis ganda hitam resmi (tebal 2.dp + tipis 0.8.dp)
 */
@Composable
fun StandardKopSuratHeader(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    documentSettings: DocumentSettings? = null
) {
    val context = LocalContext.current
    val settings = remember(documentSettings) {
        (documentSettings ?: DocumentSettingsRepository.getCachedOrDefaultSettings(context)).clamped()
    }
    val leftLogoBitmap = remember(context) {
        try {
            ReportExporter.getCleanTransparentLogo(context, isMukomukoShield = true)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    val logoHeight = if (compact) 42.dp else 50.dp
    // Perbandingan huruf Pemerintah Daerah : Perangkat Daerah = 3 : 4
    val line1Size = if (compact) 8.4.sp else 10.5.sp
    val line2Size = if (compact) 11.2.sp else 14.0.sp
    val line3Size = if (compact) 7.0.sp else 8.2.sp
    val addressSize = if (compact) 6.4.sp else 7.4.sp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("standard_kop_surat_header"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            // Logo Kiri Saja: Lambang Kabupaten Mukomuko
            if (leftLogoBitmap != null) {
                Image(
                    bitmap = leftLogoBitmap,
                    contentDescription = "Lambang Kabupaten Mukomuko",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(logoHeight)
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.ic_mukomuko_logo),
                    contentDescription = "Lambang Kabupaten Mukomuko",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(logoHeight)
                )
            }

            // Teks Kop Surat Resmi (Sans-Serif / Arial, rasio 3:4, Perangkat Daerah Bold)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = settings.kopHeaderLine1,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Normal,
                    fontSize = line1Size,
                    lineHeight = line1Size * 1.2f,
                    color = Color.Black,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = settings.kopHeaderLine2,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = line2Size,
                    lineHeight = line2Size * 1.2f,
                    color = Color.Black,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = settings.kopHeaderLine3,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = line3Size,
                    lineHeight = line3Size * 1.25f,
                    color = Color.Black,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = settings.kopAddressLine,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Normal,
                    fontSize = addressSize,
                    lineHeight = addressSize * 1.25f,
                    color = Color.Black,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        // Garis ganda hitam resmi Kop Surat
        HorizontalDivider(thickness = 2.dp, color = Color.Black)
        Spacer(modifier = Modifier.height(2.dp))
        HorizontalDivider(thickness = 0.8.dp, color = Color.Black)
    }
}
