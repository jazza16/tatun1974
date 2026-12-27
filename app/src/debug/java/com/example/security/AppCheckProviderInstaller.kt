package com.example.security

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Instalasi Firebase App Check khusus build **DEBUG**.
 *
 * CATATAN MANUAL (DEBUG ONLY):
 * Daftarkan debug secret yang muncul di Logcat (`d1641fc1-0f9f-4c9c-a314-abc293b40e1a`
 * atau token terbaru yang dicetak SDK) di:
 *   Firebase Console → App Check → Apps → Pilih aplikasi → Manage debug tokens.
 * Debug secret HANYA boleh dipakai untuk pengujian debug dan tidak boleh disertakan di release.
 */
object AppCheckProviderInstaller {
    private const val TAG = "AppCheckInit"
    private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
    private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
    private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

    fun install(context: Context, intent: Intent?) {
        val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
        if (!debugToken.isNullOrEmpty()) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            // Synchronous commit() wajib sebelum DebugAppCheckProviderFactory membaca secret.
            prefs.edit()
                .putString(DEBUG_SECRET_KEY, debugToken)
                .commit()
            Log.d(TAG, "App Check debug secret configured from Intent extra (DEBUG ONLY).")
        } else {
            Log.w(
                TAG,
                "Tidak ada debug token di Intent extra. Gunakan token yang dicetak SDK di Logcat " +
                    "(mis. d1641fc1-0f9f-4c9c-a314-abc293b40e1a) dan daftarkan di Firebase Console → App Check → Manage debug tokens."
            )
        }

        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance()
        )
        Log.d(TAG, "DebugAppCheckProviderFactory installed (DEBUG build).")
    }
}
