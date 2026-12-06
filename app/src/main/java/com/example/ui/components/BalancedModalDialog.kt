package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * =================================================================================================
 * STANDAR RUANG AMAN UI & NAVIGASI ADAPTIF SIPAGAR KITA (3-TOMBOL, GESTUR, CUTOUT & KEYBOARD IME)
 * =================================================================================================
 * Pedoman baku untuk seluruh layar, dialog, formulir, dan penambahan fitur baru di SIPAGAR KITA:
 *
 * 1. **Modal Berbentuk Kartu (Card Dialog)**:
 *    WAJIB menggunakan [BalancedModalDialog] — otomatis menerapkan `decorFitsSystemWindows = false`,
 *    `ProvideStandardDisplayDensity`, deteksi Navigasi 3 Tombol (`>= 56.dp`) vs Gestur (`>= 28.dp`),
 *    Display Cutout (punch-hole/notch), margin samping mode lanskap, dan elevasi aman Keyboard (IME).
 *
 * 2. **Dialog / Layar Penuh (Full-Screen Form / Viewer / Modul)**:
 *    WAJIB menggunakan [StandardFullScreenModalDialog] (atau `Dialog(usePlatformDefaultWidth = false,
 *    decorFitsSystemWindows = false)` + [rememberAdaptiveSystemBarInsets]) dengan menerapkan:
 *    - `top = insets.topBarInset` pada Top Bar / Header,
 *    - `bottom = insets.effectiveBottomInset` pada Footer / Bottom Action Bar,
 *    - `start = insets.leftSafeInset` & `end = insets.rightSafeInset` bila mendukung orientasi lanskap.
 *
 * 3. **Bottom Sheet (`ModalBottomSheet`)**:
 *    WAJIB menambahkan ruang aman bawah `insets.bottomNavInset` (via `rememberAdaptiveSystemBarInsets()`)
 *    pada konten / `contentPadding` daftar terbawah agar item atau tombol aksi tidak tertutup bilah
 *    navigasi 3 tombol.
 *
 * 4. **Pasangan Tombol Aksi / Badge Sejajar**:
 *    WAJIB menggunakan [StandardSymmetricActionRow] (`height(IntrinsicSize.Max)`) dengan modifier anak
 *    `.weight(1f).fillMaxHeight().heightIn(min = 48.dp)` agar ukuran tinggi, lebar, dan perataan
 *    setiap tombol selalu simetris serta memenuhi standar aksesibilitas sentuh `>= 48.dp`.
 * =================================================================================================
 */
object SipagarSafeAreaStandard {
    /** Tinggi ruang aman minimal untuk bilah navigasi 3 tombol / 2 tombol (termasuk celah bernapas 4dp). */
    val MIN_THREE_BUTTON_NAV_BOTTOM: Dp = 56.dp

    /** Tinggi ruang aman minimal untuk bilah gestur usap (gesture pill) agar tombol tidak menempel ke tepi. */
    val MIN_GESTURE_NAV_BOTTOM: Dp = 28.dp

    /** Tinggi ruang aman minimal untuk Status Bar / kamera depan (punch-hole/notch) di dalam Dialog penuh. */
    val MIN_STATUS_TOP: Dp = 28.dp

    /** Ukuran target sentuh minimal tombol aksi sesuai Material Design 3 Accessibility. */
    val MIN_TOUCH_TARGET_HEIGHT: Dp = 48.dp
}

/**
 * Representasi terukur ruang aman sistem perangkat saat ini untuk:
 * - Status Bar & Display Cutout ([topBarInset])
 * - Navigasi 3 Tombol / 2 Tombol / Gestur Usap ([bottomNavInset])
 * - Samping Kiri/Kanan pada mode lanskap ([leftSafeInset], [rightSafeInset])
 * - Keyboard Lunak / IME ([imeBottomInset])
 * - Ruang aman bawah efektif gabungan Navigasi + Keyboard ([effectiveBottomInset])
 */
data class AdaptiveSystemBarInsets(
    val topBarInset: Dp,
    val bottomNavInset: Dp,
    val imeBottomInset: Dp,
    val effectiveBottomInset: Dp,
    val isThreeButtonNavigation: Boolean,
    val leftSafeInset: Dp = 0.dp,
    val rightSafeInset: Dp = 0.dp
)

/**
 * Helper Standar WindowInsets Adaptif SIPAGAR KITA yang menjamin kompatibilitas 100% pada:
 * 1. Mode Navigasi 3 Tombol (Three-Button Navigation Bar: Back, Home, Recents — minimal 56.dp)
 * 2. Mode Navigasi 2 Tombol (Pill Navigation — minimal 56.dp)
 * 3. Mode Navigasi Penuh / Usap (Gesture Navigation — minimal 28.dp)
 * 4. Display Cutout (Notch / Punch-Hole) & Orientasi Lanskap (bilah navigasi samping)
 * 5. Keyboard Lunak (IME) aktif di dalam Dialog maupun Activity
 *
 * Membaca insets gabungan dari Activity `decorView` (`getInsetsIgnoringVisibility`), `LocalView`,
 * serta `WindowInsets` Compose sehingga tetap akurat meskipun di dalam full-screen
 * `Dialog(decorFitsSystemWindows = false)` pada Android 11–15+.
 */
@Composable
fun rememberAdaptiveSystemBarInsets(): AdaptiveSystemBarInsets {
    val context = LocalContext.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val layoutDirection = LocalLayoutDirection.current
    val localView = LocalView.current

    val systemSnapshot = remember(context, density, configuration) {
        val decorView = com.example.util.DisplayScaleLockHelper.findActivity(context)?.window?.decorView
        val rootInsets = decorView?.let { ViewCompat.getRootWindowInsets(it) }

        val topBarTypes = WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
        val navTypes = WindowInsetsCompat.Type.navigationBars()
        val sideTypes = WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.displayCutout()

        val statusPx = rootInsets?.getInsetsIgnoringVisibility(topBarTypes)?.top
            ?: rootInsets?.getInsets(topBarTypes)?.top
            ?: 0
        val navBottomPx = rootInsets?.getInsetsIgnoringVisibility(navTypes)?.bottom
            ?: rootInsets?.getInsets(navTypes)?.bottom
            ?: 0
        val sideInsets = rootInsets?.getInsetsIgnoringVisibility(sideTypes)
            ?: rootInsets?.getInsets(sideTypes)
        val leftPx = sideInsets?.left ?: 0
        val rightPx = sideInsets?.right ?: 0

        // Deteksi mode navigasi Android (0 = 3-button, 1 = 2-button, 2 = gesture)
        val navModeInt = runCatching {
            val resId = context.resources.getIdentifier("config_navBarInteractionMode", "integer", "android")
            if (resId > 0) context.resources.getInteger(resId) else -1
        }.getOrDefault(-1)

        val statusDp = with(density) { statusPx.toDp() }
        val navBottomDp = with(density) { navBottomPx.toDp() }
        val leftDp = with(density) { leftPx.toDp() }
        val rightDp = with(density) { rightPx.toDp() }

        val detectedThreeButton = (navModeInt == 0 || navModeInt == 1) || navBottomDp >= 40.dp
        val guaranteedNavBottom = if (detectedThreeButton) {
            maxOf(navBottomDp + 4.dp, SipagarSafeAreaStandard.MIN_THREE_BUTTON_NAV_BOTTOM)
        } else {
            maxOf(navBottomDp + 4.dp, SipagarSafeAreaStandard.MIN_GESTURE_NAV_BOTTOM)
        }

        val guaranteedTop = maxOf(statusDp, SipagarSafeAreaStandard.MIN_STATUS_TOP)

        AdaptiveSystemBarInsets(
            topBarInset = guaranteedTop,
            bottomNavInset = guaranteedNavBottom,
            imeBottomInset = 0.dp,
            effectiveBottomInset = guaranteedNavBottom,
            isThreeButtonNavigation = detectedThreeButton,
            leftSafeInset = leftDp,
            rightSafeInset = rightDp
        )
    }

    val composeStatusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val composeCutoutPadding = WindowInsets.displayCutout.asPaddingValues()
    val composeNavPadding = WindowInsets.navigationBars.asPaddingValues()
    val composeImeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()

    // Fallback pembacaan IME langsung dari jendela dialog/root agar elevasi keyboard selalu sinkron
    val viewImeBottom = remember(localView, density, composeImeBottom) {
        val imePx = ViewCompat.getRootWindowInsets(localView)
            ?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
        with(density) { imePx.toDp() }
    }

    val composeNavBottom = composeNavPadding.calculateBottomPadding()
    val isThreeButton = systemSnapshot.isThreeButtonNavigation || composeNavBottom >= 40.dp
    val minBottomForMode = if (isThreeButton) {
        SipagarSafeAreaStandard.MIN_THREE_BUTTON_NAV_BOTTOM
    } else {
        SipagarSafeAreaStandard.MIN_GESTURE_NAV_BOTTOM
    }

    val finalTop = maxOf(
        composeStatusTop,
        composeCutoutPadding.calculateTopPadding(),
        systemSnapshot.topBarInset,
        SipagarSafeAreaStandard.MIN_STATUS_TOP
    )
    val finalNavBottom = maxOf(
        composeNavBottom + 4.dp,
        systemSnapshot.bottomNavInset,
        minBottomForMode
    )
    val finalImeBottom = maxOf(composeImeBottom, viewImeBottom)
    val effectiveBottom = maxOf(finalNavBottom, finalImeBottom)

    val finalLeft = maxOf(
        composeNavPadding.calculateLeftPadding(layoutDirection),
        composeCutoutPadding.calculateLeftPadding(layoutDirection),
        systemSnapshot.leftSafeInset
    )
    val finalRight = maxOf(
        composeNavPadding.calculateRightPadding(layoutDirection),
        composeCutoutPadding.calculateRightPadding(layoutDirection),
        systemSnapshot.rightSafeInset
    )

    return AdaptiveSystemBarInsets(
        topBarInset = finalTop,
        bottomNavInset = finalNavBottom,
        imeBottomInset = finalImeBottom,
        effectiveBottomInset = effectiveBottom,
        isThreeButtonNavigation = isThreeButton,
        leftSafeInset = finalLeft,
        rightSafeInset = finalRight
    )
}

/**
 * Kontainer Modal Card Dialog Standar SIPAGAR KITA dengan jarak atas & bawah layar yang seimbang
 * (simetris) dan aman terhadap Status Bar, Display Cutout, Navigasi 3 Tombol / Gestur Usap,
 * orientasi lanskap, serta Keyboard (IME).
 *
 * Standar baku untuk seluruh modal berbentuk kartu (preview dokumen, editor, form ringkas, dsb.).
 */
@Composable
fun BalancedModalDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    horizontalMargin: Dp = 14.dp,
    extraVerticalMargin: Dp = 10.dp,
    maxWidth: Dp = 560.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        com.example.util.ProvideStandardDisplayDensity {
            val adaptiveInsets = rememberAdaptiveSystemBarInsets()
            val isKeyboardVisible = adaptiveInsets.imeBottomInset > adaptiveInsets.bottomNavInset

            val topPadding = if (isKeyboardVisible) {
                adaptiveInsets.topBarInset + 8.dp
            } else {
                maxOf(adaptiveInsets.topBarInset, adaptiveInsets.bottomNavInset) + extraVerticalMargin
            }
            val bottomPadding = if (isKeyboardVisible) {
                adaptiveInsets.imeBottomInset + 8.dp
            } else {
                maxOf(adaptiveInsets.topBarInset, adaptiveInsets.bottomNavInset) + extraVerticalMargin
            }

            val backdropInteraction = remember { MutableInteractionSource() }
            val cardInteraction = remember { MutableInteractionSource() }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (dismissOnClickOutside) {
                            Modifier.clickable(
                                interactionSource = backdropInteraction,
                                indication = null,
                                onClick = onDismissRequest
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(
                        start = horizontalMargin + adaptiveInsets.leftSafeInset,
                        end = horizontalMargin + adaptiveInsets.rightSafeInset,
                        top = topPadding,
                        bottom = bottomPadding
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = modifier
                        .widthIn(max = maxWidth)
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = cardInteraction,
                            indication = null,
                            onClick = {}
                        ),
                    content = content
                )
            }
        }
    }
}

/**
 * Kontainer Standar Dialog Layar Penuh SIPAGAR KITA (Full-Screen Form / Modul / Pratinjau).
 * Otomatis menerapkan:
 * - `DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)`
 * - `ProvideStandardDisplayDensity` (skala tampilan konsisten)
 * - [rememberAdaptiveSystemBarInsets] yang diteruskan langsung ke blok [content]
 *   sehingga header aman dari Status Bar/Cutout dan footer aman dari Navigasi 3 Tombol/Gestur/IME.
 */
@Composable
fun StandardFullScreenModalDialog(
    onDismissRequest: () -> Unit,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = false,
    content: @Composable (adaptiveInsets: AdaptiveSystemBarInsets) -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        com.example.util.ProvideStandardDisplayDensity {
            val adaptiveInsets = rememberAdaptiveSystemBarInsets()
            content(adaptiveInsets)
        }
    }
}

/**
 * Baris Pasangan Tombol Aksi / Badge Simetris Standar SIPAGAR KITA.
 * Menjamin seluruh tombol/badge dalam satu baris memiliki tinggi identik (`IntrinsicSize.Max`),
 * perataan vertikal sejajar, dan jarak antar elemen konsisten (`8.dp`).
 * Gunakan `.weight(1f).fillMaxHeight().heightIn(min = SipagarSafeAreaStandard.MIN_TOUCH_TARGET_HEIGHT)`
 * pada masing-masing anak tombol.
 */
@Composable
fun StandardSymmetricActionRow(
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = 8.dp,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}
