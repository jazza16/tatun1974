package com.example.data.local

import com.google.firebase.firestore.FirebaseFirestore

/**
 * Titik akses tunggal (lazy) ke database Cloud Firestore asli proyek SIPAGAR KITA.
 *
 * Seluruh pemanggilan harus menggunakan database bernama [DATABASE_ID] — bukan database
 * `(default)`. Karena bersifat fungsi (`fun get()`), instance hanya dibuat saat dibutuhkan
 * sehingga tetap aman terhadap urutan inisialisasi Firebase App Check di `Application.onCreate()`.
 */
object SipagarFirestore {
    const val DATABASE_ID = "ai-studio-android-cuacamuk-a1e6cb6f-11e7-41ba-90f4-82c9adb67961"

    fun get(): FirebaseFirestore = FirebaseFirestore.getInstance(DATABASE_ID)
}
