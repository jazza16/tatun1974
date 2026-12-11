package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.util.ReportExporter

/**
 * Kartu Penghargaan & Ucapan Terima Kasih resmi kepada Bupati Mukomuko
 * pada bagian paling atas halaman Info Aplikasi (`AppUpdateBottomSheet`).
 *
 * Menggunakan logo resmi Pemerintah Kabupaten Mukomuko dan BPBD Kabupaten Mukomuko
 * yang sama dengan `StandardKopSuratHeader` / Form Kop Surat Resmi.
 */
@Composable
fun BupatiAppreciationCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val pemkabLogoBitmap = remember(context) {
        try {
            ReportExporter.getCleanTransparentLogo(context, isMukomukoShield = true)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
    val bpbdLogoBitmap = remember(context) {
        try {
            ReportExporter.getCleanTransparentLogo(context, isMukomukoShield = false)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    val goldPrimary = Color(0xFFC59B27)
    val goldDeep = Color(0xFF9A6B12)
    val goldWarmOrange = Color(0xFFD97706)
    val cardBackgroundBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFFFFFFFF),
            Color(0xFFFAF8F3),
            Color(0xFFF3EFE6)
        )
    )
    val goldBorderBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFE5C158),
            goldWarmOrange,
            goldPrimary,
            Color(0xFFE5C158)
        )
    )

    val bodyText = stringResource(id = R.string.bupati_appreciation_body)
    val styledBody = remember(bodyText) {
        val highlightName = "CHOIRUL HUDA - RAHMADI AB"
        val highlightApp = "SIPAGAR KITA"
        buildAnnotatedString {
            var cursor = 0
            while (cursor < bodyText.length) {
                val nextName = bodyText.indexOf(highlightName, startIndex = cursor)
                val nextApp = bodyText.indexOf(highlightApp, startIndex = cursor)
                val nextPos = listOf(nextName, nextApp).filter { it >= 0 }.minOrNull()
                if (nextPos == null) {
                    append(bodyText.substring(cursor))
                    break
                }
                if (nextPos > cursor) {
                    val segment = bodyText.substring(cursor, nextPos)
                    if (nextPos == nextName) {
                        append(segment.trimEnd())
                        append("\n")
                    } else {
                        append(segment)
                    }
                }
                if (nextPos == nextName) {
                    withStyle(
                        SpanStyle(
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                    ) {
                        append(
                            highlightName
                                .replace("CHOIRUL HUDA", "CHOIRUL\u00A0HUDA")
                                .replace("RAHMADI AB", "RAHMADI\u00A0AB")
                        )
                    }
                    cursor = nextPos + highlightName.length
                    if (cursor < bodyText.length && bodyText[cursor] == ' ') {
                        append("\n")
                        cursor += 1
                    }
                } else {
                    withStyle(
                        SpanStyle(
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB45309)
                        )
                    ) {
                        append(highlightApp.replace(' ', '\u00A0'))
                    }
                    cursor = nextPos + highlightApp.length
                }
            }
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("bupati_appreciation_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFAF8F3)),
        border = BorderStroke(1.6.dp, goldBorderBrush),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBackgroundBrush)
                .drawBehind {
                    // Kilau radial halus bernuansa emas hangat di belakang bingkai foto
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0x28E5C158),
                                Color(0x0EE67E22),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, 110.dp.toPx()),
                            radius = 120.dp.toPx()
                        ),
                        radius = 120.dp.toPx(),
                        center = Offset(size.width / 2f, 110.dp.toPx())
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. Ikon Medali Penghargaan Emas & Label Apresiasi di Bagian Atas
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(1.2.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, goldPrimary)
                                )
                            )
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFEF3C7))
                            .border(1.dp, goldPrimary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.WorkspacePremium,
                            contentDescription = "Ikon Penghargaan Emas",
                            tint = goldDeep,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(1.2.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(goldPrimary, Color.Transparent)
                                )
                            )
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(id = R.string.bupati_appreciation_badge),
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                    color = goldDeep,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                // 2. Bingkai Emas Foto Pasangan Bupati & Wakil Bupati Mukomuko Presisi di Tengah
                val outerPhotoShape = RoundedCornerShape(22.dp)
                val matPhotoShape = RoundedCornerShape(19.dp)
                val innerPhotoShape = RoundedCornerShape(17.dp)
                Box(
                    modifier = Modifier
                        .widthIn(max = 236.dp)
                        .fillMaxWidth(0.86f)
                        .aspectRatio(1.68f)
                        .clip(outerPhotoShape)
                        .border(2.5.dp, goldBorderBrush, outerPhotoShape)
                        .padding(3.dp)
                        .clip(matPhotoShape)
                        .background(Color.White)
                        .padding(2.dp)
                        .clip(innerPhotoShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFF1F5F9),
                                    Color(0xFFE2E8F0)
                                )
                            )
                        )
                        .testTag("bupati_circle_avatar"),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_bupati_wakil_mukomuko),
                        contentDescription = stringResource(id = R.string.bupati_appreciation_photo_desc),
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.BottomCenter,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 6.dp, start = 4.dp, end = 4.dp)
                            .clip(innerPhotoShape)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 3. Judul Formal (Bold, Center-Aligned)
                Text(
                    text = stringResource(id = R.string.bupati_appreciation_title),
                    fontFamily = FontFamily.Serif,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E293B),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("bupati_appreciation_title")
                )

                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .width(52.dp)
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(goldBorderBrush)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 4. Teks Isi Formal (Serif Rapi, Center-Aligned)
                Text(
                    text = styledBody,
                    fontFamily = FontFamily.Serif,
                    fontSize = 13.sp,
                    lineHeight = 20.5.sp,
                    color = Color(0xFF334155),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bupati_appreciation_body")
                )

                Spacer(modifier = Modifier.height(16.dp))

                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = goldPrimary.copy(alpha = 0.32f),
                    modifier = Modifier.fillMaxWidth(0.82f)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 5. Sinergi Logo Resmi Pemkab Mukomuko & BPBD (sama dengan Form Kop Surat Resmi)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bupati_appreciation_synergy_logos")
                ) {
                    if (pemkabLogoBitmap != null) {
                        Image(
                            bitmap = pemkabLogoBitmap,
                            contentDescription = "Lambang Resmi Kabupaten Mukomuko",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(38.dp)
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.ic_mukomuko_logo),
                            contentDescription = "Lambang Resmi Kabupaten Mukomuko",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(38.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(26.dp)
                            .background(goldPrimary.copy(alpha = 0.45f))
                    )

                    Spacer(modifier = Modifier.width(14.dp))

                    if (bpbdLogoBitmap != null) {
                        Image(
                            bitmap = bpbdLogoBitmap,
                            contentDescription = "Logo Resmi BPBD Kabupaten Mukomuko",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(38.dp)
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.ic_bpbd_mukomuko_circle),
                            contentDescription = "Logo Resmi BPBD Kabupaten Mukomuko",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(38.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(id = R.string.bupati_appreciation_synergy_caption),
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp,
                    color = Color(0xFF64748B),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
