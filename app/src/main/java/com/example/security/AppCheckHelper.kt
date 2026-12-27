package com.example.security

import android.util.Log
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.tasks.await
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Helper terpusat untuk manajemen token Firebase App Check yang tahan gagal (fail-open ke log).
 *
 * Tujuan:
 * - Menghindari retry loop agresif saat terjadi `403 App attestation failed` atau `Too many attempts`.
 * - Menjamin kegagalan memuat token App Check tidak menghentikan alur utama Firestore / UI.
 * - Memberikan log diagnosa yang jelas untuk membedakan masalah attestation debug vs release.
 */
object AppCheckHelper {
    private const val TAG = "AppCheckHelper"

    private const val NORMAL_WARMUP_INTERVAL_MS = 60_000L
    private const val FAILURE_BACKOFF_BASE_MS = 2 * 60_000L
    private const val FAILURE_BACKOFF_MAX_MS = 15 * 60_000L
    private const val TOO_MANY_ATTEMPTS_COOLDOWN_MS = 15 * 60_000L

    private val lastAttemptMs = AtomicLong(0L)
    private val backoffUntilMs = AtomicLong(0L)
    private val consecutiveFailures = AtomicInteger(0)

    /**
     * Memanaskan token App Check secara asinkron tanpa melempar exception dan tanpa retry agresif.
     * Jika sebelumnya terjadi kegagalan berulang (`403` / `Too many attempts`), pemanggilan dilewati
     * sampai masa cooldown selesai agar request Firestore tetap berjalan normal dari cache/auth.
     */
    fun warmUpTokenAsync(sourceTag: String = "FirestoreHelper") {
        val now = System.currentTimeMillis()
        if (now < backoffUntilMs.get()) {
            return
        }
        val prev = lastAttemptMs.get()
        if (now - prev < NORMAL_WARMUP_INTERVAL_MS) {
            return
        }
        if (!lastAttemptMs.compareAndSet(prev, now)) {
            return
        }

        try {
            FirebaseAppCheck.getInstance().getAppCheckToken(false)
                .addOnSuccessListener {
                    if (consecutiveFailures.getAndSet(0) > 0) {
                        Log.i(TAG, "[$sourceTag] Token App Check berhasil dipulihkan.")
                    }
                    backoffUntilMs.set(0L)
                }
                .addOnFailureListener { e ->
                    handleTokenFailure(sourceTag, e)
                }
        } catch (t: Throwable) {
            Log.w(
                TAG,
                "[APP_CHECK_WARNING][$sourceTag] FirebaseAppCheck belum siap (request Firestore tetap dilanjutkan): ${t.message}"
            )
            backoffUntilMs.set(now + FAILURE_BACKOFF_BASE_MS)
        }
    }

    /**
     * Versi suspend yang selalu mengembalikan null jika token gagal dimuat (tidak pernah throw).
     */
    suspend fun fetchTokenSafely(sourceTag: String = "AppCheckHelper"): String? {
        val now = System.currentTimeMillis()
        if (now < backoffUntilMs.get()) {
            return null
        }
        return try {
            val token = FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token
            consecutiveFailures.set(0)
            backoffUntilMs.set(0L)
            token
        } catch (t: Throwable) {
            handleTokenFailure(sourceTag, t)
            null
        }
    }

    /**
     * Reset state backoff (berguna untuk pengujian unit).
     */
    internal fun resetBackoffForTesting() {
        lastAttemptMs.set(0L)
        backoffUntilMs.set(0L)
        consecutiveFailures.set(0)
    }

    private fun handleTokenFailure(sourceTag: String, error: Throwable) {
        val msg = error.message.orEmpty()
        val now = System.currentTimeMillis()
        val attempts = consecutiveFailures.incrementAndGet()

        val isRateLimited = msg.contains("Too many attempts", ignoreCase = true)
        val isAttestation403 = msg.contains("403", ignoreCase = true) ||
            msg.contains("App attestation failed", ignoreCase = true)

        val cooldownMs = when {
            isRateLimited -> TOO_MANY_ATTEMPTS_COOLDOWN_MS
            isAttestation403 -> (FAILURE_BACKOFF_BASE_MS * (1L shl (attempts - 1).coerceAtMost(3)))
                .coerceAtMost(FAILURE_BACKOFF_MAX_MS)
            else -> FAILURE_BACKOFF_BASE_MS
        }
        backoffUntilMs.set(now + cooldownMs)

        val hint = when {
            isRateLimited ->
                "Rate limit App Check (Too many attempts). Retry ditunda ${cooldownMs / 60_000} menit."
            isAttestation403 ->
                "Attestation ditolak (HTTP 403). Pada DEBUG, pastikan debug secret terdaftar di Firebase Console → App Check → Apps → Manage debug tokens. Pada RELEASE, pastikan Play Integrity & SHA-256 terdaftar."
            else ->
                "Retry ditunda ${cooldownMs / 60_000} menit agar request Firestore tidak ikut terganggu."
        }

        Log.w(
            TAG,
            "[APP_CHECK_WARNING][$sourceTag] Gagal memuat token App Check (percobaan #$attempts): $msg | $hint"
        )
    }
}
