package com.example.ui.components

import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.SmartOfficerAuthRepository
import com.example.ui.theme.OrangeOnPrimary
import com.example.ui.theme.OrangePrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Wallpaper Awal & Analisis Alam-Kebencanaan Kabupaten Mukomuko
 * Menggunakan foto background beresolusi tinggi (img_mukomuko_wallpaper)
 * yang menggambarkan lanskap pesisir Samudra Hindia, potensi bencana abrasi/gempa/tsunami,
 * dan kesiapsiagaan mitigasi TRC BPBD Kabupaten Mukomuko.
 */
@Composable
fun StartupSplashWallpaperScreen(
    isVisible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onLoginAsOfficer: () -> Unit = {},
    onEnterAsGuest: () -> Unit = onDismiss,
    onOpenEvacuationGuide: () -> Unit = {},
    onBiometricLoginSuccess: () -> Unit = onDismiss
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val officerAuthManager = remember { OfficerAuthManager(context) }
    var savedNip by remember { mutableStateOf("") }
    var savedOfficerName by remember { mutableStateOf("") }
    var canAuthenticateBiometric by remember { mutableStateOf(false) }

    LaunchedEffect(isVisible) {
        if (isVisible) {
            val (nip, name, bioOk) = withContext(Dispatchers.IO) {
                val n = runCatching {
                    officerAuthManager.getSavedNip().ifBlank { officerAuthManager.getOfficerBadgeId() }.trim()
                }.getOrDefault("")
                val nm = runCatching { officerAuthManager.getOfficerName().trim() }.getOrDefault("")
                val b = runCatching {
                    com.example.security.checkBiometricAvailability(context) == BiometricManager.BIOMETRIC_SUCCESS
                }.getOrDefault(false)
                Triple(n, nm, b)
            }
            savedNip = nip
            savedOfficerName = name
            canAuthenticateBiometric = bioOk
        }
    }

    val showBiometricButton = canAuthenticateBiometric && savedNip.isNotBlank()
    var isBiometricAuthenticating by remember(isVisible) { mutableStateOf(false) }

    val handleSplashBiometricClick: () -> Unit = triggerSplashBio@{
        if (isBiometricAuthenticating) return@triggerSplashBio
        val currentNip = officerAuthManager.getSavedNip().ifBlank { officerAuthManager.getOfficerBadgeId() }.trim()
        val currentName = officerAuthManager.getOfficerName().trim()
        if (currentNip.isBlank()) {
            Toast.makeText(
                context,
                "Login dengan PIN terlebih dahulu sekali untuk mengaktifkan Login Biometrik.",
                Toast.LENGTH_LONG
            ).show()
            onLoginAsOfficer()
            return@triggerSplashBio
        }

        val subtitle = if (currentName.isNotBlank()) "$currentName ($currentNip)" else currentNip
        com.example.security.launchOfficerBiometricPrompt(
            context = context,
            title = "Login Biometrik Petugas Pusdalops",
            subtitle = subtitle,
            negativeButtonText = "Gunakan PIN",
            onSuccess = {
                coroutineScope.launch {
                    isBiometricAuthenticating = true
                    try {
                        val smartAuthRepo = SmartOfficerAuthRepository.getInstance(context)
                        val securityManager = com.example.security.SecurityManager.getInstance(context)
                        val bioResult = kotlinx.coroutines.withTimeout(22_000L) {
                            smartAuthRepo.authenticateWithBiometric(currentNip)
                        }
                        if (bioResult.isSuccess) {
                            val cred = bioResult.getOrThrow()
                            val hasSession = securityManager.hasActiveVerifiedLocalSession(cred.nip) || run {
                                val sessionRes = kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                                    securityManager.verifyDeviceAuthenticityDuringLogin(
                                        officerNip = cred.nip,
                                        officerName = cred.fullName,
                                        officerRole = cred.role,
                                        loginMethod = "BIOMETRIK",
                                        loginAction = "LOGIN_SUCCESSFUL_BIOMETRIC_AUTH"
                                    )
                                }
                                sessionRes?.isSuccess == true && sessionRes.getOrNull()?.accessGranted == true
                            }
                            if (hasSession && officerAuthManager.isOfficerLoggedIn()) {
                                Toast.makeText(
                                    context,
                                    "Selamat bertugas, ${cred.fullName}! (Biometrik Terverifikasi)",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onBiometricLoginSuccess()
                            } else {
                                officerAuthManager.logoutOfficer()
                                Toast.makeText(
                                    context,
                                    "Integritas perangkat tidak memenuhi syarat keamanan untuk masuk ke Ruang Kerja.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        } else {
                            val errMsg = bioResult.exceptionOrNull()?.message
                                ?: "Gagal memverifikasi kredensial petugas."
                            Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                        }
                    } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                        Toast.makeText(
                            context,
                            "Waktu verifikasi biometrik ke server habis. Periksa sinyal internet lalu coba lagi.",
                            Toast.LENGTH_LONG
                        ).show()
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Toast.makeText(
                            context,
                            e.localizedMessage ?: "Terjadi kendala saat login biometrik.",
                            Toast.LENGTH_LONG
                        ).show()
                    } finally {
                        isBiometricAuthenticating = false
                    }
                }
            },
            onUsePinFallback = {
                isBiometricAuthenticating = false
                onLoginAsOfficer()
            },
            onCancelled = {
                isBiometricAuthenticating = false
            },
            onError = { errMsg ->
                isBiometricAuthenticating = false
                Toast.makeText(context, "Biometrik gagal: $errMsg", Toast.LENGTH_SHORT).show()
            }
        )
    }

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(animationSpec = tween(400)),
        exit = fadeOut(animationSpec = tween(500)),
        modifier = modifier
    ) {
        val progress = remember { Animatable(0f) }
        val logoScale = remember { Animatable(0.75f) }
        val contentAlpha = remember { Animatable(0f) }

        // Subtle pulsing glow around the BPBD logo
        val infiniteTransition = rememberInfiniteTransition(label = "logoPulse")
        val glowScale by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glowScale"
        )
        val glowAlpha by infiniteTransition.animateFloat(
            initialValue = 0.5f,
            targetValue = 0.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glowAlpha"
        )

        // Drive entry animation
        LaunchedEffect(Unit) {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(600, easing = FastOutSlowInEasing)
            )
            contentAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(500, easing = LinearEasing)
            )
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(1200, easing = LinearEasing)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("startup_splash_wallpaper_screen")
        ) {
            // 1. High-Resolution Wallpaper Photo Background
            Image(
                painter = painterResource(id = R.drawable.img_mukomuko_wallpaper),
                contentDescription = "Foto Lanskap Alam & Mitigasi Bencana Mukomuko",
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize()
            )

            // 2. Cinematic 3-Zone Scrim: readable top & bottom, lighter breathing window in the middle
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to Color(0xFF0B1120).copy(alpha = 0.72f),
                                0.30f to Color(0xFF0F172A).copy(alpha = 0.48f),
                                0.54f to Color(0xFF0F172A).copy(alpha = 0.28f),
                                0.74f to Color(0xFF0B1120).copy(alpha = 0.80f),
                                1.00f to Color(0xFF0B1120).copy(alpha = 0.96f)
                            )
                        )
                    )
            )

            // 3. 3-Zone Safe-Area Responsive Layout (Top Identity • Open Middle • Bottom Thumb Dock)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                val minViewportHeight = maxHeight
                val isCompactWidth = maxWidth < 340.dp
                val isSystemReady = progress.value >= 0.96f

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = minViewportHeight)
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // =========================================================================
                    // ZONA 1 (ATAS): Logo BPBD, Identitas Ringkas 3-Tingkat & Status Pill Halus
                    // =========================================================================
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 400.dp)
                            .padding(top = 6.dp)
                    ) {
                        // Pulsing Glow & Official Logo Container
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(102.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .scale(glowScale)
                                    .clip(CircleShape)
                                    .background(OrangePrimary.copy(alpha = glowAlpha * 0.85f))
                            )

                            Box(
                                modifier = Modifier
                                    .size(86.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(2.dp, OrangePrimary, CircleShape)
                            )

                            Image(
                                painter = painterResource(id = R.drawable.ic_bpbd_mukomuko_circle),
                                contentDescription = "Logo BPBD Mukomuko",
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier
                                    .size(76.dp)
                                    .aspectRatio(1f)
                                    .scale(logoScale.value)
                                    .clip(CircleShape)
                                    .border(2.dp, Color.White, CircleShape)
                                    .testTag("startup_bpbd_logo")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Tingkat 1: Nama Aplikasi Utama
                        Text(
                            text = "SIPAGAR KITA",
                            fontSize = if (isCompactWidth) 24.sp else 27.sp,
                            fontWeight = FontWeight.Black,
                            color = OrangePrimary,
                            textAlign = TextAlign.Center,
                            letterSpacing = 2.2.sp,
                            style = TextStyle(
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.65f),
                                    offset = Offset(0f, 2f),
                                    blurRadius = 8f
                                )
                            )
                        )

                        Spacer(modifier = Modifier.height(3.dp))

                        // Tingkat 2: Identitas Instansi Ringkas
                        Text(
                            text = "PUSDALOPS-PB • BPBD KAB. MUKOMUKO",
                            fontSize = if (isCompactWidth) 11.5.sp else 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            letterSpacing = 1.0.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.6f),
                                    offset = Offset(0f, 1.5f),
                                    blurRadius = 6f
                                )
                            )
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Tingkat 3: Subjudul Singkat
                        Text(
                            text = "Sistem Informasi & Komando Terpadu Kebencanaan",
                            fontSize = if (isCompactWidth) 10.5.sp else 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFE2E8F0),
                            textAlign = TextAlign.Center,
                            letterSpacing = 0.2.sp,
                            lineHeight = 15.sp,
                            maxLines = 2,
                            style = TextStyle(
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.65f),
                                    offset = Offset(0f, 1.5f),
                                    blurRadius = 6f
                                )
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Status Inisialisasi -> otomatis berubah menjadi badge ringkas saat siap
                        AnimatedContent(
                            targetState = isSystemReady,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(250))
                            },
                            label = "telemetryReadyState"
                        ) { ready ->
                            if (!ready) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFF0F172A).copy(alpha = 0.62f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = "Menyiapkan telemetri cuaca & maritim...",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFFE2E8F0),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(5.dp))
                                        LinearProgressIndicator(
                                            progress = { progress.value },
                                            modifier = Modifier
                                                .width(160.dp)
                                                .height(3.dp)
                                                .clip(RoundedCornerShape(2.dp)),
                                            color = OrangePrimary,
                                            trackColor = Color.White.copy(alpha = 0.2f)
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFF0F172A).copy(alpha = 0.56f),
                                    border = BorderStroke(1.dp, Color(0xFF22C55E).copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF22C55E))
                                        )
                                        Text(
                                            text = "Siaga Bencana 24/7 • Sistem Siap",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFF1F5F9),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // =========================================================================
                    // ZONA 2 (TENGAH): Ruang Napas Terbuka untuk Foto Pesisir & Armada TRC BPBD
                    // =========================================================================
                    Spacer(modifier = Modifier.height(28.dp))

                    // =========================================================================
                    // ZONA 3 (BAWAH / THUMB ZONE): Dock Aksi Berhierarki + Semboyan Penutup
                    // =========================================================================
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 400.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFF0F172A).copy(alpha = 0.70f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            ) {
                                // CTA UTAMA (End User / Warga): Paling Menonjol & Mudah Dijangkau Ibu Jari
                                Button(
                                    onClick = onEnterAsGuest,
                                    enabled = !isBiometricAuthenticating,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .testTag("btn_enter_guest"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = OrangePrimary,
                                        contentColor = OrangeOnPrimary,
                                        disabledContainerColor = OrangePrimary.copy(alpha = 0.78f),
                                        disabledContentColor = OrangeOnPrimary.copy(alpha = 0.90f)
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    elevation = ButtonDefaults.buttonElevation(
                                        defaultElevation = 4.dp,
                                        disabledElevation = 1.dp
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WbSunny,
                                        contentDescription = null,
                                        tint = OrangeOnPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        Text(
                                            text = "Masuk Sebagai Tamu / Warga",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Pantau Cuaca, Peringatan Dini & Lapor Bencana",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = OrangeOnPrimary.copy(alpha = 0.90f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = OrangeOnPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                // Pemisah Halus untuk Akses Internal Petugas
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    HorizontalDivider(
                                        modifier = Modifier.weight(1f),
                                        color = Color.White.copy(alpha = 0.14f)
                                    )
                                    Text(
                                        text = "Akses Petugas BPBD",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFCBD5E1),
                                        letterSpacing = 0.4.sp
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.weight(1f),
                                        color = Color.White.copy(alpha = 0.14f)
                                    )
                                }

                                // BARIS SEKUNDER TERPADU: Login Petugas + Biometrik Berdampingan
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = onLoginAsOfficer,
                                        enabled = !isBiometricAuthenticating,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 50.dp)
                                            .testTag("btn_enter_officer"),
                                        shape = RoundedCornerShape(13.dp),
                                        border = BorderStroke(1.2.dp, Color(0xFF22C55E).copy(alpha = 0.72f)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color(0xFF14532D).copy(alpha = 0.72f),
                                            contentColor = Color.White,
                                            disabledContainerColor = Color(0xFF14532D).copy(alpha = 0.45f),
                                            disabledContentColor = Color.White.copy(alpha = 0.75f)
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Shield,
                                            contentDescription = null,
                                            tint = Color(0xFF86EFAC),
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(7.dp))
                                        Text(
                                            text = if (showBiometricButton) "Login Petugas" else "Login Petugas Pusdalops",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (showBiometricButton) {
                                        OutlinedButton(
                                            onClick = handleSplashBiometricClick,
                                            enabled = !isBiometricAuthenticating,
                                            modifier = Modifier
                                                .heightIn(min = 50.dp)
                                                .widthIn(min = 108.dp)
                                                .testTag("btn_biometric_login"),
                                            shape = RoundedCornerShape(13.dp),
                                            border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.55f)),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = Color.White.copy(alpha = 0.12f),
                                                contentColor = Color.White,
                                                disabledContainerColor = Color.White.copy(alpha = 0.16f),
                                                disabledContentColor = Color.White
                                            )
                                        ) {
                                            if (isBiometricAuthenticating) {
                                                CircularProgressIndicator(
                                                    color = OrangePrimary,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Verifikasi",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    maxLines = 1
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Fingerprint,
                                                    contentDescription = "Login Biometrik",
                                                    tint = OrangePrimary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Biometrik",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Semboyan & Tagline Penutup Presisi
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "BENCANA URUSAN BERSAMA",
                                fontSize = if (isCompactWidth) 13.5.sp else 15.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                letterSpacing = if (isCompactWidth) 1.0.sp else 1.4.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("text_motto_bencana_urusan_bersama")
                            )
                            Text(
                                text = "Satu Data, Satu Langkah, Siaga Mukomuko",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.78f),
                                letterSpacing = 0.4.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}
