package com.example.ui.components

import androidx.biometric.BiometricManager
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.SmartOfficerAuthRepository
import com.example.data.repository.TteApprovalRepository
import com.example.security.checkBiometricAvailability
import com.example.security.launchOfficerBiometricPrompt
import kotlinx.coroutines.launch

/**
 * Dialog Autentikasi Faktor Kedua (2FA) WAJIB sebelum ASN/Pejabat menandatangani
 * dan menempelkan Tanda Tangan Elektronik (TTE) QR Code ke dokumen resmi.
 *
 * Mendukung:
 * 1. Biometrik Perangkat (Sidik Jari / Pengenalan Wajah via AndroidX BiometricPrompt).
 * 2. Verifikasi PIN Pribadi Pejabat langsung terhadap server Cloud Firestore (`Source.SERVER`).
 */
@Composable
fun TteSecondFactorDialog(
    signatoryName: String,
    signatoryNip: String,
    documentTitle: String,
    onVerified: (authFactor: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authRepo = remember(context) { SmartOfficerAuthRepository.getInstance(context) }

    val biometricAvailability = remember(context) { checkBiometricAvailability(context) }
    val isBiometricReady = biometricAvailability == BiometricManager.BIOMETRIC_SUCCESS

    var pinInput by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var isVerifyingPin by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submitPinVerification() {
        val trimmedPin = pinInput.trim()
        if (trimmedPin.isEmpty()) {
            errorMessage = "Masukkan PIN pribadi Anda terlebih dahulu."
            return
        }
        if (isVerifyingPin) return
        isVerifyingPin = true
        errorMessage = null
        scope.launch {
            val isValid = try {
                authRepo.verifyOfficerPinAgainstCloud(signatoryNip, trimmedPin)
            } catch (_: Throwable) {
                false
            }
            isVerifyingPin = false
            if (isValid) {
                onVerified(TteApprovalRepository.AUTH_FACTOR_PIN)
            } else {
                errorMessage = "PIN pribadi tidak valid atau tidak cocok dengan akun NIP $signatoryNip."
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isVerifyingPin) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = "Keamanan 2FA TTE",
                tint = Color(0xFF047857),
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Verifikasi 2FA Sebelum TTE",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFECFDF5),
                    border = BorderStroke(1.dp, Color(0xFF10B981)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Penandatangan Sah:",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF065F46)
                        )
                        Text(
                            text = "$signatoryName (NIP. $signatoryNip)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "Dokumen: $documentTitle",
                            fontSize = 11.sp,
                            color = Color(0xFF334155)
                        )
                    }
                }

                Text(
                    text = "Untuk memastikan perangkat dipegang langsung oleh pejabat berwenang, selesaikan verifikasi biometrik atau masukkan PIN pribadi Anda.",
                    fontSize = 11.5.sp,
                    color = Color(0xFF334155),
                    lineHeight = 16.sp
                )

                Button(
                    onClick = {
                        errorMessage = null
                        launchOfficerBiometricPrompt(
                            context = context,
                            title = "Otorisasi TTE Dokumen Resmi",
                            subtitle = "Konfirmasi $signatoryName (NIP. $signatoryNip)",
                            negativeButtonText = "Gunakan PIN Pribadi",
                            onSuccess = {
                                onVerified(TteApprovalRepository.AUTH_FACTOR_BIOMETRIC)
                            },
                            onUsePinFallback = {
                                errorMessage = "Silakan masukkan PIN pribadi Anda di bawah ini."
                            },
                            onCancelled = {
                                errorMessage = "Verifikasi biometrik dibatalkan. Anda dapat menggunakan PIN pribadi."
                            },
                            onError = { msg ->
                                errorMessage = msg
                            }
                        )
                    },
                    enabled = !isVerifyingPin && isBiometricReady,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_tte_2fa_biometric")
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBiometricReady) {
                            "Verifikasi Sidik Jari / Wajah"
                        } else {
                            "Biometrik Tidak Tersedia — Gunakan PIN"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f))
                    Text(
                        text = "ATAU PIN PRIBADI",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF64748B)
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f))
                }

                OutlinedTextField(
                    value = pinInput,
                    onValueChange = {
                        pinInput = it
                        errorMessage = null
                    },
                    label = { Text("PIN Pribadi Pejabat", fontSize = 12.sp) },
                    placeholder = { Text("Masukkan PIN login Anda", fontSize = 11.5.sp) },
                    singleLine = true,
                    enabled = !isVerifyingPin,
                    leadingIcon = {
                        Icon(Icons.Default.Lock, contentDescription = null)
                    },
                    trailingIcon = {
                        IconButton(onClick = { showPin = !showPin }) {
                            Icon(
                                imageVector = if (showPin) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPin) "Sembunyikan PIN" else "Tampilkan PIN"
                            )
                        }
                    },
                    visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitPinVerification() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_tte_2fa_pin")
                )

                errorMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFFEF2F2),
                        border = BorderStroke(1.dp, Color(0xFFEF4444)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFB91C1C),
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { submitPinVerification() },
                enabled = !isVerifyingPin && pinInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_tte_2fa_verify_pin")
            ) {
                if (isVerifyingPin) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (isVerifyingPin) "Memverifikasi..." else "Verifikasi PIN & TTE",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isVerifyingPin,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal", fontSize = 12.sp)
            }
        }
    )
}
