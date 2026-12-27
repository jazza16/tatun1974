package com.example.security

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * Instalasi Firebase App Check khusus build **RELEASE**.
 *
 * Menggunakan [PlayIntegrityAppCheckProviderFactory] (bukan reCAPTCHA Enterprise / bukan Debug provider).
 * Pastikan SHA-256 sertifikat signing release sudah terdaftar di Firebase Console → Project Settings
 * dan Play Integrity API diaktifkan di Google Cloud Console / Firebase App Check.
 */
object AppCheckProviderInstaller {
    private const val TAG = "AppCheckInit"

    fun install(context: Context, intent: Intent?) {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
        )
        Log.i(TAG, "PlayIntegrityAppCheckProviderFactory installed (RELEASE build).")
    }
}
