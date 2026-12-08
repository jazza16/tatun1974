package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CitizenDisasterReport
import com.example.util.PdfToImageConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dialog terpadu "Bagikan ke WA (JPG)" yang dapat diakses seluruh petugas Pusdalops
 * (Manajer, Pengawas, Koord. Administrasi, Supervisor, dan Operator Pusdalops) dari
 * Ruang Kerja maupun menu pojok kanan atas.
 */
@Composable
fun ShareReportAsJpgDialog(
    reports: List<CitizenDisasterReport>,
    officerName: String,
    officerNip: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isConvertingPdfToJpg by remember { mutableStateOf(false) }

    val latestCachedPdf = remember(context, reports.size) {
        PdfToImageConverter.findLatestAvailableReportPdf(context)
    }

    AlertDialog(
        onDismissRequest = {
            if (!isConvertingPdfToJpg) {
                onDismiss()
            }
        },
        containerColor = Color(0xFF0F172A),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFCBD5E1),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = null,
                    tint = Color(0xFF4ADE80),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Bagikan sebagai Gambar (JPG)",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Konversi Laporan PDF resmi terakhir menjadi gambar resolusi tinggi (.jpg • Skala 2.5x tajam) lengkap dengan Kop Surat & Footer Resmi tanpa watermark tambahan untuk dikirim cepat ke WhatsApp Pimpinan atau Masyarakat:",
                    fontSize = 12.sp,
                    color = Color(0xFFCBD5E1),
                    lineHeight = 17.sp
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF1E293B),
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = if (latestCachedPdf != null || reports.isNotEmpty()) Color(0xFF38BDF8) else Color(0xFFFBBF24),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                latestCachedPdf != null -> "Dokumen siap: ${latestCachedPdf.name}"
                                reports.isNotEmpty() -> "Otomatis cetak Rekap PDF (${reports.size} laporan) lalu konversi ke JPG"
                                else -> "Belum ada PDF tersimpan. Silakan cetak Laporan Harian / Rilis Resmi terlebih dahulu."
                            },
                            fontSize = 11.sp,
                            color = Color(0xFFE2E8F0),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 15.sp
                        )
                    }
                }

                if (isConvertingPdfToJpg) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .testTag("progress_converting_pdf_to_jpg")
                    ) {
                        CircularProgressIndicator(
                            color = Color(0xFF4ADE80),
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Mengonversi halaman PDF ke gambar JPG resolusi tinggi...",
                            fontSize = 11.5.sp,
                            color = Color(0xFF86EFAC),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Button(
                    onClick = {
                        if (isConvertingPdfToJpg) return@Button
                        isConvertingPdfToJpg = true
                        coroutineScope.launch {
                            val jpgFile = withContext(Dispatchers.IO) {
                                val pdfFile = PdfToImageConverter.resolveLatestOrGenerateReportPdf(
                                    context = context,
                                    reports = reports,
                                    officerName = officerName,
                                    officerNip = officerNip
                                )
                                if (pdfFile != null) {
                                    PdfToImageConverter.convertPdfPageToJpg(
                                        context = context,
                                        pdfFile = pdfFile,
                                        pageIndex = 0,
                                        scaleFactor = 2.5f
                                    )
                                } else {
                                    null
                                }
                            }
                            isConvertingPdfToJpg = false
                            onDismiss()
                            if (jpgFile != null) {
                                PdfToImageConverter.shareJpgFiles(
                                    context = context,
                                    jpgFiles = listOf(jpgFile),
                                    shareTitle = "Bagikan Halaman 1 Laporan (JPG)"
                                )
                            } else {
                                Toast.makeText(
                                    context,
                                    "Belum ada dokumen PDF laporan untuk dikonversi. Silakan cetak PDF Laporan Harian/Rekap terlebih dahulu.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    enabled = !isConvertingPdfToJpg,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF16A34A),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_share_jpg_page_1")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Bagikan Halaman 1 (Ringkasan)",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = {
                        if (isConvertingPdfToJpg) return@OutlinedButton
                        isConvertingPdfToJpg = true
                        coroutineScope.launch {
                            val jpgFiles = withContext(Dispatchers.IO) {
                                val pdfFile = PdfToImageConverter.resolveLatestOrGenerateReportPdf(
                                    context = context,
                                    reports = reports,
                                    officerName = officerName,
                                    officerNip = officerNip
                                )
                                if (pdfFile != null) {
                                    PdfToImageConverter.convertAllPdfPagesToJpg(
                                        context = context,
                                        pdfFile = pdfFile,
                                        scaleFactor = 2.5f
                                    )
                                } else {
                                    emptyList()
                                }
                            }
                            isConvertingPdfToJpg = false
                            onDismiss()
                            if (jpgFiles.isNotEmpty()) {
                                PdfToImageConverter.shareJpgFiles(
                                    context = context,
                                    jpgFiles = jpgFiles,
                                    shareTitle = "Bagikan Semua Halaman (${jpgFiles.size} Halaman JPG)"
                                )
                            } else {
                                Toast.makeText(
                                    context,
                                    "Belum ada dokumen PDF laporan untuk dikonversi. Silakan cetak PDF Laporan Harian/Rekap terlebih dahulu.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    enabled = !isConvertingPdfToJpg,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF1E293B),
                        contentColor = Color(0xFFE0F2FE)
                    ),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_share_jpg_all_pages")
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Bagikan Semua Halaman",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = {
                    if (!isConvertingPdfToJpg) {
                        onDismiss()
                    }
                }
            ) {
                Text("Batal", color = Color(0xFF94A3B8), fontWeight = FontWeight.Bold)
            }
        }
    )
}
