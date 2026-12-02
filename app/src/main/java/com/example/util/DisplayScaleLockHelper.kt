package com.example.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.util.DisplayMetrics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * Pengunci Skala Huruf & Ukuran Tampilan Standar (Standard Font & Display Scale Lock).
 *
 * Menjamin seluruh layar aplikasi (Activity, Fragment, Dialog, ModalBottomSheet, Kartu Info Aplikasi,
 * dan XML Views) selalu tampil pada ukuran huruf "Standar" (`fontScale = 1.0f`) dan ukuran tampilan
 * standar pabrik perangkat (`DisplayMetrics.DENSITY_DEVICE_STABLE`), meskipun pengguna mengubah
 * setelan sistem Android ke huruf "Large/Extra Large" atau Display Zoom/Ukuran Tampilan "Besar".
 *
 * Aman untuk semua ukuran layar (HP kecil, HP standar, foldable, maupun tablet layar lebar) karena
 * mempertahankan kerapatan bawaan pabrik masing-masing perangkat serta dilengkapi proteksi
 * terhadap pengubah resolusi layar (mis. FHD+/WQHD+ pada Samsung).
 */
object DisplayScaleLockHelper {

    private fun isRobolectricEnvironment(): Boolean {
        return Build.FINGERPRINT.equals("robolectric", ignoreCase = true) ||
            Build.PRODUCT.equals("robolectric", ignoreCase = true)
    }

    /**
     * Mengurai [Activity] induk dari rantai [ContextWrapper] (mis. ContextThemeWrapper dari
     * Compose Dialog, Fragment, atau BottomSheet) agar API yang wajib memakai Activity
     * seperti `PrintManager`, `WindowInsets`, atau `BiometricPrompt` tetap bekerja normal.
     */
    tailrec fun findActivity(context: Context?): Activity? = when (context) {
        is Activity -> context
        is ContextWrapper -> findActivity(context.baseContext)
        else -> null
    }

    private fun safeDisplayMetrics(context: Context): DisplayMetrics {
        return runCatching { context.resources.displayMetrics }.getOrNull()
            ?: Resources.getSystem().displayMetrics
    }

    /**
     * Menghitung `densityDpi` standar perangkat yang aman agar tampilan tidak membesar/menyempit
     * akibat pengaturan "Ukuran Tampilan / Screen Zoom" sistem.
     */
    fun resolveStandardDensityDpi(context: Context, config: Configuration): Int {
        val currentDpi = config.densityDpi
        if (isRobolectricEnvironment()) {
            return if (currentDpi > 0) currentDpi else DisplayMetrics.DENSITY_DEFAULT
        }

        val stableDpi = DisplayMetrics.DENSITY_DEVICE_STABLE
        val fallbackDpi = if (currentDpi > 0) currentDpi else DisplayMetrics.DENSITY_DEFAULT
        if (stableDpi !in 120..640) {
            return fallbackDpi
        }

        val metrics = safeDisplayMetrics(context)
        val minSidePx = minOf(metrics.widthPixels, metrics.heightPixels)
        if (minSidePx <= 0) {
            return stableDpi
        }

        val projectedSmallestWidthDp = minSidePx / (stableDpi / 160f)
        return if (projectedSmallestWidthDp >= 355f) {
            // Standar pabrik normal untuk HP (>=360dp) maupun Tablet (>=600dp)
            stableDpi
        } else {
            // Proteksi khusus (mis. mode resolusi FHD+ pada perangkat WQHD+ dengan DENSITY_DEVICE_STABLE tinggi)
            // agar lebar efektif tidak menyempit di bawah 360dp dan tidak membuat kartu berantakan.
            ((minSidePx / 392f) * 160f).toInt().coerceIn(160, 560)
        }
    }

    /**
     * Menerapkan kunci `fontScale = 1.0f` dan `densityDpi` standar ke objek [Configuration].
     */
    fun applyStandardScale(context: Context, config: Configuration) {
        config.fontScale = 1.0f
        if (!isRobolectricEnvironment()) {
            val standardDpi = resolveStandardDensityDpi(context, config)
            if (standardDpi in 120..640) {
                config.densityDpi = standardDpi
                val metrics = safeDisplayMetrics(context)
                val standardDensity = standardDpi / 160f
                if (metrics.widthPixels > 0 && metrics.heightPixels > 0 && standardDensity > 0f) {
                    val widthDp = (metrics.widthPixels / standardDensity).toInt()
                    val heightDp = (metrics.heightPixels / standardDensity).toInt()
                    if (widthDp > 0 && heightDp > 0) {
                        config.screenWidthDp = widthDp
                        config.screenHeightDp = heightDp
                        config.smallestScreenWidthDp = minOf(widthDp, heightDp)
                    }
                }
            }
        }
    }

    /**
     * Membungkus `base` [Context] di dalam `Activity.attachBaseContext(...)` dengan konfigurasi
     * huruf dan ukuran tampilan Standar yang terkunci.
     *
     * Penting: Tidak mengembalikan objek `createConfigurationContext(...)` mentah sebagai `mBase`
     * Activity karena `ContextImpl` baru mengubah `mOuterContext` menjadi non-Activity sehingga
     * `PrintManager.print(...)` gagal dengan `"Can print only from an activity"`.
     * Pembungkus [ContextWrapper] ini mengarahkan `resources`/`assets`/`createConfigurationContext`
     * ke konfigurasi terkunci sambil tetap meneruskan `getSystemService` ke `base` asli Activity.
     */
    fun wrapContext(base: Context): Context {
        return try {
            val config = Configuration(base.resources.configuration)
            applyStandardScale(base, config)
            val configContext = base.createConfigurationContext(config)
            object : ContextWrapper(base) {
                override fun getResources(): Resources = configContext.resources

                override fun getAssets(): AssetManager = configContext.assets

                override fun createConfigurationContext(overrideConfiguration: Configuration): Context {
                    return configContext.createConfigurationContext(overrideConfiguration)
                }

                override fun getSystemService(name: String): Any? {
                    return base.getSystemService(name)
                }
            }
        } catch (_: Throwable) {
            base
        }
    }

    /**
     * Memastikan `overrideConfiguration` (pada `AppCompatActivity.applyOverrideConfiguration`)
     * atau `newConfig` (pada `onConfigurationChanged`) tetap mengunci `fontScale = 1.0f`
     * dan `densityDpi` standar.
     */
    fun sanitizeConfiguration(context: Context, targetConfig: Configuration?) {
        if (targetConfig == null) return
        try {
            applyStandardScale(context, targetConfig)
        } catch (_: Throwable) {
            targetConfig.fontScale = 1.0f
        }
    }

    /**
     * Menghitung nilai `density` Compose (`dpi / 160f`) yang selaras dengan standar pabrik perangkat.
     */
    fun resolveStandardComposeDensity(context: Context, fallbackDensity: Float): Float {
        if (isRobolectricEnvironment()) {
            return fallbackDensity
        }
        return try {
            val standardDpi = resolveStandardDensityDpi(context, context.resources.configuration)
            if (standardDpi in 120..640) standardDpi / 160f else fallbackDensity
        } catch (_: Throwable) {
            fallbackDensity
        }
    }
}

/**
 * Menyediakan [LocalDensity] Compose yang terkunci pada `fontScale = 1.0f` dan `density` standar
 * perangkat untuk seluruh pohon Compose, termasuk window terpisah seperti `Dialog`, `AlertDialog`,
 * dan `ModalBottomSheet` (Kartu Info Aplikasi).
 */
@Composable
fun ProvideStandardDisplayDensity(
    content: @Composable () -> Unit
) {
    val currentDensity = LocalDensity.current
    val context = LocalContext.current
    val standardDensityValue = remember(context, currentDensity.density) {
        DisplayScaleLockHelper.resolveStandardComposeDensity(context, currentDensity.density)
    }
    val lockedDensity = remember(standardDensityValue) {
        Density(
            density = standardDensityValue,
            fontScale = 1.0f
        )
    }
    CompositionLocalProvider(
        LocalDensity provides lockedDensity,
        content = content
    )
}
