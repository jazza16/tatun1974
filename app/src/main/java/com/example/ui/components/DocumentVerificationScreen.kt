package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.DigitalSignatureRepository
import com.example.model.DigitalSignatureRecord
import com.example.model.SignatureVerificationResult
import com.example.util.QrCodeGenerator
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.launch

/**
 * Halaman Verifikasi Keaslian Dokumen (Tanda Tangan Elektronik / TTE berbasis QR Code).
 * Menangani tautan `https://sipagar-kita.web.app/verify/[doc_id]`, `sipagarkita://verify/[doc_id]`,
 * maupun verifikasi manual ID dokumen dari Firestore koleksi `digital_signatures`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentVerificationScreen(
    initialDocIdOrUrl: String? = null,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val repo = remember(context) { DigitalSignatureRepository.getInstance(context) }
    val scope = rememberCoroutineScope()
    val adaptiveInsets = rememberAdaptiveSystemBarInsets()

    var inputQuery by remember(initialDocIdOrUrl) {
        mutableStateOf(initialDocIdOrUrl?.trim().orEmpty())
    }
    var isLoading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<SignatureVerificationResult?>(null) }

    fun runVerify(query: String) {
        if (query.isBlank()) return
        isLoading = true
        scope.launch {
            result = repo.verifySignature(query)
            isLoading = false
        }
    }

    LaunchedEffect(initialDocIdOrUrl) {
        if (!initialDocIdOrUrl.isNullOrBlank()) {
            runVerify(initialDocIdOrUrl)
        }
    }

    val isVerifiedValid = result is SignatureVerificationResult.Valid
    val bgColor = when {
        isVerifiedValid -> Color(0xFF064E3B)
        result is SignatureVerificationResult.NotFound ||
            result is SignatureVerificationResult.Revoked ||
            result is SignatureVerificationResult.InvalidFormat -> Color(0xFF450A0A)
        else -> Color(0xFF0F172A)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = bgColor,
        bottomBar = {
            Surface(color = bgColor) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(adaptiveInsets.effectiveBottomInset)
                )
            }
        },
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(top = adaptiveInsets.topBarInset),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isVerifiedValid) Color(0xFF065F46) else Color(0xFF0B1120),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("btn_verify_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Tutup Verifikasi TTE"
                        )
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.QrCode2,
                            contentDescription = null,
                            tint = Color(0xFF6EE7B7),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Verifikasi TTE QR Dokumen",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Kotak Input Manual URL / doc_id
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B).copy(alpha = 0.85f)),
                border = BorderStroke(1.dp, Color(0xFF334155)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Scan QR TTE / Cek Keaslian Dokumen Resmi BPBD",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFCBD5E1)
                    )
                    Button(
                        onClick = {
                            val options = GmsBarcodeScannerOptions.Builder()
                                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                                .enableAutoZoom()
                                .build()
                            val scanner = GmsBarcodeScanning.getClient(context, options)
                            scanner.startScan()
                                .addOnSuccessListener { barcode ->
                                    val scannedRaw = barcode.rawValue?.trim().orEmpty()
                                    if (scannedRaw.isNotBlank()) {
                                        inputQuery = scannedRaw
                                        runVerify(scannedRaw)
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "QR Code terbaca kosong. Coba arahkan ulang kamera.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                                .addOnFailureListener { err ->
                                    Toast.makeText(
                                        context,
                                        "Pemindai QR tidak tersedia di perangkat ini (${err.localizedMessage ?: "fallback input manual"}).",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                        },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_scan_qr_tte_camera")
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = "Scan QR TTE dengan Kamera",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Scan QR TTE Otomatis (Verifikasi Firebase)",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    OutlinedTextField(
                        value = inputQuery,
                        onValueChange = { inputQuery = it },
                        placeholder = {
                            Text(
                                "Tempel URL https://sipagar-kita.web.app/verify/... atau doc_id UUID",
                                fontSize = 11.sp
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF34D399),
                            unfocusedBorderColor = Color(0xFF475569)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_verify_doc_id")
                    )
                    Button(
                        onClick = { runVerify(inputQuery) },
                        enabled = !isLoading && inputQuery.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_run_verify_signature")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text("Verifikasi dari Firebase Firestore", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            when (val current = result) {
                null -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(56.dp)
                            )
                            Text(
                                text = "Siap Memverifikasi Dokumen Resmi",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Masukkan ID Dokumen (UUID) atau buka tautan https://sipagar-kita.web.app/verify/[doc_id] dari QR Code PDF untuk memverifikasi Tanda Tangan Elektronik.",
                                fontSize = 12.sp,
                                color = Color(0xFF94A3B8),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                is SignatureVerificationResult.Valid -> {
                    ValidSignatureGreenPanel(
                        record = current.record,
                        verifiedByFirebaseServer = current.verifiedByFirebaseServer,
                        verifiedAtWib = current.verifiedAtWib,
                        firestoreProjectId = current.firestoreProjectId
                    )
                }

                is SignatureVerificationResult.Revoked -> {
                    InvalidSignatureAlertCard(
                        headline = "TANDA TANGAN DICABUT / TIDAK BERLAKU",
                        detail = "Dokumen ${current.record.nomorSurat.ifBlank { current.record.docId }} berstatus ${current.record.status} dan tidak lagi sah.",
                        isCritical = true
                    )
                }

                is SignatureVerificationResult.NotFound -> {
                    InvalidSignatureAlertCard(
                        headline = "DOKUMEN TIDAK TERDAFTAR",
                        detail = "ID Dokumen \"${current.docId}\" tidak ditemukan di koleksi digital_signatures Firestore BPBD Kabupaten Mukomuko.",
                        isCritical = true
                    )
                }

                is SignatureVerificationResult.InvalidFormat -> {
                    InvalidSignatureAlertCard(
                        headline = "FORMAT URL / ID TIDAK VALID",
                        detail = "Tidak dapat membaca ID Dokumen dari \"${current.rawInput}\". Gunakan tautan https://sipagar-kita.web.app/verify/[doc_id].",
                        isCritical = false
                    )
                }

                is SignatureVerificationResult.Error -> {
                    InvalidSignatureAlertCard(
                        headline = "GAGAL MEMVERIFIKASI",
                        detail = current.message,
                        isCritical = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ValidSignatureGreenPanel(
    record: DigitalSignatureRecord,
    verifiedByFirebaseServer: Boolean = true,
    verifiedAtWib: String = DigitalSignatureRecord.formatSignatureDateWib(),
    firestoreProjectId: String = "jazzakallah"
) {
    val qrBitmap = remember(record.effectiveVerifyUrl) {
        runCatching { QrCodeGenerator.generateBitmap(record.effectiveVerifyUrl, sizePx = 280) }.getOrNull()
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF16A34A)),
        border = BorderStroke(2.dp, Color(0xFF86EFAC)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_signature_valid")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .background(Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Dokumen Asli dan Sah",
                    tint = Color(0xFF16A34A),
                    modifier = Modifier.size(82.dp)
                )
            }

            Text(
                text = "DOKUMEN ASLI & SAH",
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("txt_signature_valid_headline")
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF064E3B)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDone,
                        contentDescription = null,
                        tint = Color(0xFF86EFAC),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (verifiedByFirebaseServer) {
                            "DIAKUI OTOMATIS OLEH FIREBASE (${record.status.uppercase()})"
                        } else {
                            "TERVERIFIKASI CACHE OFFLINE FIREBASE (${record.status.uppercase()})"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF86EFAC),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VerifyFieldRow(
                        "Otoritas Verifikasi Sistem",
                        if (verifiedByFirebaseServer) {
                            "Firebase Cloud Firestore Live Server (Project: $firestoreProjectId)"
                        } else {
                            "Cache Tersinkron Firebase Firestore (Mode Offline)"
                        }
                    )
                    VerifyFieldRow("Waktu Verifikasi Sistem", verifiedAtWib)
                    VerifyFieldRow("Nama Pejabat Penandatangan", record.namaPejabat)
                    VerifyFieldRow("Jabatan", record.jabatan)
                    if (record.nipPejabat.isNotBlank() && record.nipPejabat != "-") {
                        VerifyFieldRow("NIP", record.nipPejabat)
                    }
                    VerifyFieldRow("Tanggal Tanda Tangan", record.tanggalTtd)
                    if (record.jenisDokumen.isNotBlank()) {
                        VerifyFieldRow("Jenis Dokumen", record.jenisDokumen)
                    }
                    if (record.nomorSurat.isNotBlank()) {
                        VerifyFieldRow("Nomor Surat", record.nomorSurat)
                    }
                    if (record.perihal.isNotBlank()) {
                        VerifyFieldRow("Perihal", record.perihal)
                    }
                    VerifyFieldRow("ID Dokumen (doc_id)", record.docId)
                    VerifyFieldRow("Tautan Verifikasi", record.effectiveVerifyUrl)
                }
            }

            if (qrBitmap != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "QR Code Verifikasi Dokumen",
                            modifier = Modifier.size(120.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Scan untuk verifikasi keaslian dokumen",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF065F46),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VerifyFieldRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF64748B)
        )
        Text(
            text = value.ifBlank { "-" },
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF0F172A)
        )
    }
}

@Composable
private fun InvalidSignatureAlertCard(
    headline: String,
    detail: String,
    isCritical: Boolean
) {
    val cardColor = if (isCritical) Color(0xFFDC2626) else Color(0xFFD97706)
    Card(
        colors = CardDefaults.cardColors(containerColor = cardColor),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_signature_invalid")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isCritical) Icons.Default.Cancel else Icons.Default.Warning,
                contentDescription = headline,
                tint = Color.White,
                modifier = Modifier.size(64.dp)
            )
            Text(
                text = headline,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = detail,
                fontSize = 12.5.sp,
                color = Color(0xFFFEF2F2),
                textAlign = TextAlign.Center
            )
        }
    }
}
