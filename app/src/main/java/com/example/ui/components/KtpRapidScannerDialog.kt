package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Size
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.util.KtpFrameConsensusTracker
import com.example.util.KtpOcrExtractionResult
import com.example.util.KtpOcrParser
import com.example.util.NikRegionStatus
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Mengekstrak NIK 16 digit & Nama dari foto e-KTP yang dipilih melalui Android Photo Picker
 * (tanpa izin penyimpanan / 100% offline di perangkat, gambar tidak disimpan).
 */
fun extractKtpFromPhotoUri(
    context: Context,
    uri: Uri,
    onSuccess: (KtpOcrExtractionResult) -> Unit,
    onError: (String) -> Unit
) {
    try {
        val inputImage = InputImage.fromFilePath(context, uri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(inputImage)
            .addOnSuccessListener { visionText ->
                val parsed = KtpOcrParser.parseFromMlKitText(visionText)
                when {
                    parsed == null -> {
                        onError("NIK 16 digit valid tidak terbaca pada foto. Pastikan foto e-KTP terang, tidak buram, dan angka NIK terlihat utuh.")
                    }
                    parsed.extractedName.length < 3 -> {
                        onError("NIK (${parsed.nik}) terbaca, namun Nama pemilik e-KTP belum terbaca jelas. Karena input manual dikunci, pastikan area NIK & Nama pada foto e-KTP terlihat fokus dan terang.")
                    }
                    else -> {
                        onSuccess(parsed)
                    }
                }
            }
            .addOnFailureListener { exc ->
                onError("Gagal membaca teks e-KTP dari foto: ${exc.localizedMessage ?: "Kesalahan OCR"}")
            }
            .addOnCompleteListener {
                recognizer.close()
            }
    } catch (e: Exception) {
        onError("Tidak dapat membuka foto e-KTP: ${e.localizedMessage ?: "Berkas tidak valid"}")
    }
}

/**
 * Layar Pemindai Cepat e-KTP / NIK berbasis CameraX + ML Kit On-Device OCR (100% Offline).
 * Dirancang untuk antrian distribusi bantuan darurat yang padat ("chaos"):
 * - Penguncian otomatis multi-frame (2 frame identik) agar kebal tangan bergetar.
 * - Mendukung tombol Senter (Flash) untuk tenda pengungsian/malam hari & Tap-to-Focus.
 * - Mendukung fallback pilih foto e-KTP dari galeri (Photo Picker tanpa izin storage).
 * - Kepatuhan UU PDP No. 27/2022: frame hanya diproses di RAM, tidak pernah disimpan/diunggah.
 */
@OptIn(ExperimentalGetImage::class)
@Composable
fun KtpRapidScannerDialog(
    onDismiss: () -> Unit,
    onKtpCaptured: (KtpOcrExtractionResult) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    var isProcessingGalleryPhoto by remember { mutableStateOf(false) }
    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingGalleryPhoto = true
            extractKtpFromPhotoUri(
                context = context,
                uri = uri,
                onSuccess = { extracted ->
                    isProcessingGalleryPhoto = false
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onKtpCaptured(extracted)
                },
                onError = { msg ->
                    isProcessingGalleryPhoto = false
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            )
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission && !permissionRequestedOnce) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var autoFillImmediately by remember { mutableStateOf(true) }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    var candidatePreviewNik by remember { mutableStateOf<String?>(null) }
    var candidatePreviewName by remember { mutableStateOf<String?>(null) }
    var lockedResult by remember { mutableStateOf<KtpOcrExtractionResult?>(null) }
    var cameraErrorText by remember { mutableStateOf<String?>(null) }

    val consensusTracker = remember { KtpFrameConsensusTracker(requiredMatches = 3) }
    val isAnalyzingFrame = remember { AtomicBoolean(false) }
    val hasDeliveredAutoResult = remember { AtomicBoolean(false) }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val textRecognizer = remember {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                boundCamera?.cameraControl?.enableTorch(false)
            } catch (_: Exception) {
            }
            try {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            } catch (_: Exception) {
            }
            textRecognizer.close()
            cameraExecutor.shutdown()
        }
    }

    // Ambil inset aman dari Activity induk sebelum membuka jendela Dialog agar akurat untuk mode gestur & 3-tombol
    val hostSafeDrawing = WindowInsets.safeDrawing.asPaddingValues()
    val hostTopInset = hostSafeDrawing.calculateTopPadding()
    val hostBottomInset = hostSafeDrawing.calculateBottomPadding()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        val dialogSafeDrawing = WindowInsets.safeDrawing.asPaddingValues()
        val effectiveTopInset = maxOf(dialogSafeDrawing.calculateTopPadding(), hostTopInset)
        val effectiveBottomInset = maxOf(
            dialogSafeDrawing.calculateBottomPadding(),
            hostBottomInset,
            28.dp
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF020617))
                .testTag("dialog_ktp_rapid_scanner")
        ) {
            if (hasCameraPermission) {
                // Live CameraX Preview + Real-Time ML Kit ImageAnalysis
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        }

                        // Tap-to-Focus pada layar kamera untuk e-KTP yang mengilap/laminasi
                        @SuppressLint("ClickableViewAccessibility")
                        previewView.setOnTouchListener { _, event ->
                            if (event.action == MotionEvent.ACTION_UP) {
                                val cam = boundCamera
                                if (cam != null) {
                                    val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                                    val action = FocusMeteringAction.Builder(point)
                                        .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                        .build()
                                    cam.cameraControl.startFocusAndMetering(action)
                                }
                            }
                            true
                        }

                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener(
                            {
                                try {
                                    val cameraProvider = cameraProviderFuture.get()
                                    val preview = Preview.Builder()
                                        .build()
                                        .also { it.surfaceProvider = previewView.surfaceProvider }

                                    val resolutionSelector = ResolutionSelector.Builder()
                                        .setResolutionStrategy(
                                            ResolutionStrategy(
                                                Size(1920, 1080),
                                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                            )
                                        )
                                        .build()

                                    val imageAnalysis = ImageAnalysis.Builder()
                                        .setResolutionSelector(resolutionSelector)
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()

                                    imageAnalysis.setAnalyzer(
                                        cameraExecutor,
                                        ImageAnalysis.Analyzer { imageProxy ->
                                            if (lockedResult != null || hasDeliveredAutoResult.get() || !isAnalyzingFrame.compareAndSet(false, true)) {
                                                imageProxy.close()
                                                return@Analyzer
                                            }

                                            val mediaImage = imageProxy.image
                                            if (mediaImage == null) {
                                                isAnalyzingFrame.set(false)
                                                imageProxy.close()
                                                return@Analyzer
                                            }

                                            val inputImage = InputImage.fromMediaImage(
                                                mediaImage,
                                                imageProxy.imageInfo.rotationDegrees
                                            )
                                            textRecognizer.process(inputImage)
                                                .addOnSuccessListener { visionText ->
                                                    val parsed = KtpOcrParser.parseFromMlKitText(visionText)
                                                    if (parsed != null) {
                                                        val mainExecutor = ContextCompat.getMainExecutor(ctx)
                                                        mainExecutor.execute {
                                                            candidatePreviewNik = parsed.nik
                                                            if (parsed.extractedName.isNotBlank()) {
                                                                candidatePreviewName = parsed.extractedName
                                                            }
                                                            val consensus = consensusTracker.pushFrameResult(parsed)
                                                            if (consensus != null) {
                                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                if (autoFillImmediately) {
                                                                    if (hasDeliveredAutoResult.compareAndSet(false, true)) {
                                                                        onKtpCaptured(consensus)
                                                                    }
                                                                } else {
                                                                    lockedResult = consensus
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                .addOnCompleteListener {
                                                    isAnalyzingFrame.set(false)
                                                    imageProxy.close()
                                                }
                                        }
                                    )

                                    cameraProvider.unbindAll()
                                    val camera = cameraProvider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        imageAnalysis
                                    )
                                    boundCamera = camera
                                    hasFlashUnit = camera.cameraInfo.hasFlashUnit()
                                    cameraErrorText = null
                                } catch (e: Exception) {
                                    cameraErrorText = "Kamera tidak dapat dibuka: ${e.localizedMessage ?: "Perangkat tidak mendukung CameraX"}"
                                }
                            },
                            ContextCompat.getMainExecutor(ctx)
                        )

                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Bingkai Panduan e-KTP Proporsional (1.586:1) + Garis Scan Animasi
                KtpCardGuideOverlay(
                    isLocked = lockedResult != null,
                    isStabilizing = candidatePreviewNik != null && lockedResult == null,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Tampilan saat izin kamera belum diberikan (ramah + fallback Photo Picker tanpa izin)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1E293B),
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Izin Kamera Diperlukan untuk Scan Cepat e-KTP",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Pemindaian berjalan 100% offline di perangkat agar penginputan NIK di antrian bantuan cepat & bebas salah ketik. Foto KTP tidak pernah disimpan atau dikirim ke server.",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8),
                        textAlign = TextAlign.Center,
                        lineHeight = 17.sp
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_grant_ktp_camera_permission")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("IZINKAN KAMERA SEKARANG", fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            galleryPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_pick_ktp_photo_fallback")
                    ) {
                        Icon(
                            Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "PILIH FOTO e-KTP DARI GALERI (TANPA IZIN)",
                            color = Color(0xFF38BDF8),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Bilah Atas Taktis (Tutup • Judul • Senter • Galeri)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color(0xCC020617))
                    .padding(top = effectiveTopInset)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("btn_close_ktp_scanner")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup Pemindai e-KTP",
                            tint = Color.White
                        )
                    }
                    Column {
                        Text(
                            text = "SCAN CEPAT e-KTP / NIK",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "100% Offline • Anti-Salah Ketik Antrian Darurat",
                            fontSize = 10.sp,
                            color = Color(0xFF7DD3FC)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasCameraPermission && hasFlashUnit) {
                        IconButton(
                            onClick = {
                                val nextTorch = !torchEnabled
                                torchEnabled = nextTorch
                                boundCamera?.cameraControl?.enableTorch(nextTorch)
                            },
                            modifier = Modifier.testTag("btn_toggle_ktp_torch")
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                contentDescription = if (torchEnabled) "Matikan Senter" else "Nyalakan Senter",
                                tint = if (torchEnabled) Color(0xFFFBBF24) else Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            galleryPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("btn_ktp_scanner_gallery")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = "Pilih Foto e-KTP dari Galeri",
                            tint = Color(0xFF38BDF8)
                        )
                    }
                }
            }

            // Indikator loading OCR foto galeri
            if (isProcessingGalleryPhoto) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xEE0F172A),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = Color(0xFF38BDF8),
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Membaca NIK & Nama dari foto e-KTP...",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            // Panel Bawah Taktis (Status Real-Time, Toggle Mode Cepat, & Konfirmasi Data Terkunci)
            // Disesuaikan penuh terhadap area aman gestur swipe-up & bilah navigasi 3-tombol
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color(0xE6020617))
                    .padding(
                        start = 14.dp,
                        end = 14.dp,
                        top = 12.dp,
                        bottom = effectiveBottomInset + 14.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (cameraErrorText != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF450A0A),
                        border = BorderStroke(1.dp, Color(0xFFDC2626)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = cameraErrorText.orEmpty(),
                            fontSize = 11.sp,
                            color = Color.White,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                val currentLocked = lockedResult
                if (currentLocked != null) {
                    val isMkm = currentLocked.nikValidation.status == NikRegionStatus.VALID_MUKOMUKO
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isMkm) Color(0xFF052E16) else Color(0xFF451A03),
                        border = BorderStroke(
                            1.5.dp,
                            if (isMkm) Color(0xFF16A34A) else Color(0xFFF59E0B)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_ktp_locked_preview")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isMkm) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (isMkm) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isMkm) "e-KTP MUKOMUKO TERKUNCI ✓" else "e-KTP LUAR DAERAH TERDETEKSI ⚠",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isMkm) Color(0xFF86EFAC) else Color(0xFFFDE68A)
                                )
                            }
                            Text(
                                text = "NIK: ${currentLocked.nik}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = currentLocked.nikValidation.regionSummaryLabel,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isMkm) Color(0xFFBBF7D0) else Color(0xFFFDE68A)
                            )
                            if (currentLocked.extractedName.isNotBlank()) {
                                Text(
                                    text = "Nama: ${currentLocked.extractedName}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        lockedResult = null
                                        candidatePreviewNik = null
                                        candidatePreviewName = null
                                        consensusTracker.reset()
                                    },
                                    border = BorderStroke(1.dp, Color(0xFF94A3B8)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_ktp_rescan")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Ulangi", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = { onKtpCaptured(currentLocked) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isMkm) Color(0xFF16A34A) else Color(0xFFD97706)
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1.7f)
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_ktp_confirm_use")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("ISI KE FORM", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                } else {
                    // Status pemindaian live
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0F172A),
                        border = BorderStroke(
                            1.dp,
                            if (candidatePreviewNik != null) Color(0xFFF59E0B) else Color(0xFF334155)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.DocumentScanner,
                                contentDescription = null,
                                tint = if (candidatePreviewNik != null) Color(0xFFFBBF24) else Color(0xFF38BDF8),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (candidatePreviewNik != null) {
                                    if (candidatePreviewName != null) {
                                        "Menstabilkan NIK $candidatePreviewNik • Nama: $candidatePreviewName (verifikasi 3 frame)..."
                                    } else {
                                        "NIK $candidatePreviewNik terdeteksi • Memfokuskan kolom Nama pemilik e-KTP..."
                                    }
                                } else {
                                    "Posisikan e-KTP di dalam kotak hingga NIK & Nama terbaca • Ketuk layar untuk fokus • Nyalakan senter jika gelap."
                                },
                                fontSize = 11.sp,
                                color = Color.White,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }

                // Toggle Mode Antrian Cepat + Jaminan Privasi UU PDP
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "Mode Antrian Cepat (Auto-Isi Otomatis)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Foto e-KTP hanya diproses di RAM & langsung dihapus (UU PDP)",
                                fontSize = 9.5.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = autoFillImmediately,
                        onCheckedChange = { checked ->
                            autoFillImmediately = checked
                            if (checked && lockedResult != null) {
                                lockedResult?.let(onKtpCaptured)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF16A34A)
                        ),
                        modifier = Modifier.testTag("switch_ktp_rapid_autofill")
                    )
                }
            }
        }
    }
}

/**
 * Overlay bingkai e-KTP berasio standar kartu identitas (1.586:1) dengan sudut taktis
 * dan garis pindai animasi halus.
 */
@Composable
private fun KtpCardGuideOverlay(
    isLocked: Boolean,
    isStabilizing: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ktp_scan_line")
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ktp_scan_progress"
    )

    val bracketColor = when {
        isLocked -> Color(0xFF4ADE80)
        isStabilizing -> Color(0xFFFBBF24)
        else -> Color(0xFF38BDF8)
    }

    Canvas(modifier = modifier) {
        val frameWidth = (size.width * 0.88f).coerceAtMost(size.height * 0.68f * 1.586f)
        val frameHeight = frameWidth / 1.586f
        val left = (size.width - frameWidth) / 2f
        val top = (size.height - frameHeight) / 2f - (size.height * 0.06f)
        val right = left + frameWidth
        val bottom = top + frameHeight
        val radius = 18.dp.toPx()

        val cutoutPath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(left, top, right, bottom),
                    cornerRadius = CornerRadius(radius, radius)
                )
            )
        }

        // Gelapkan area luar bingkai e-KTP
        clipPath(cutoutPath, clipOp = ClipOp.Difference) {
            drawRect(color = Color(0xAA020617))
        }

        // Garis tipis bingkai e-KTP
        drawRoundRect(
            color = bracketColor.copy(alpha = 0.45f),
            topLeft = Offset(left, top),
            size = androidx.compose.ui.geometry.Size(frameWidth, frameHeight),
            cornerRadius = CornerRadius(radius, radius),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
        )

        // 4 Siku Penanda Sudut (Tactical Corner Brackets)
        val cornerLen = 28.dp.toPx()
        val strokeW = 4.dp.toPx()

        // Kiri Atas
        drawLine(bracketColor, Offset(left, top + cornerLen), Offset(left, top), strokeW, StrokeCap.Round)
        drawLine(bracketColor, Offset(left, top), Offset(left + cornerLen, top), strokeW, StrokeCap.Round)
        // Kanan Atas
        drawLine(bracketColor, Offset(right - cornerLen, top), Offset(right, top), strokeW, StrokeCap.Round)
        drawLine(bracketColor, Offset(right, top), Offset(right, top + cornerLen), strokeW, StrokeCap.Round)
        // Kiri Bawah
        drawLine(bracketColor, Offset(left, bottom - cornerLen), Offset(left, bottom), strokeW, StrokeCap.Round)
        drawLine(bracketColor, Offset(left, bottom), Offset(left + cornerLen, bottom), strokeW, StrokeCap.Round)
        // Kanan Bawah
        drawLine(bracketColor, Offset(right - cornerLen, bottom), Offset(right, bottom), strokeW, StrokeCap.Round)
        drawLine(bracketColor, Offset(right, bottom - cornerLen), Offset(right, bottom), strokeW, StrokeCap.Round)

        // Garis pindai laser saat aktif memindai
        if (!isLocked) {
            val lineY = top + (frameHeight * scanProgress)
            drawLine(
                color = bracketColor.copy(alpha = 0.75f),
                start = Offset(left + 12.dp.toPx(), lineY),
                end = Offset(right - 12.dp.toPx(), lineY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
