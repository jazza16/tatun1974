package com.example.ui.components

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsNotFixed
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.model.BmkgEarthquake
import com.example.ui.theme.OrangePrimary
import com.example.util.LocationHelper
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Lightweight, vector-only Tactical Map basemap styles (no heavy satellite imagery or GPU grayscale filters):
 * - [VECTOR_LIGHT]: CartoDB Positron / OSM Standard clean light vector palette.
 * - [DARK_MATTER]: Native CartoDB Dark Matter dark tactical vector palette.
 */
enum class WrsBasemapType(val displayName: String) {
    VECTOR_LIGHT("Positron Light"),
    DARK_MATTER("Dark Matter")
}

// Tactical Neon Palette (Crisp high-contrast vector lines without heavy GPU shadows)
private val TacticalCoastlineNeonDark = Color(0xFF00D4FF)
private val TacticalCoastlineNeonLight = Color(0xFF0284C7)
private val TacticalHazardNeonDark = Color(0xFFFF2E4D)
private val TacticalHazardNeonLight = Color(0xFFE11D48)
private val TacticalMeasureNeon = Color(0xFFFF9F1C)
private val TacticalMyLocationNeon = Color(0xFF22C55E)
private val TacticalStationNeon = Color(0xFF38BDF8)

/**
 * Battery-efficient Tactical / Emergency Geospatial GIS Map Viewer (WRS-NTWC).
 * - Vector Light (CartoDB Positron) & native Dark Matter styles only (zero satellite tiles / GPU grayscale).
 * - Auto-hiding map controls when idle + draggable ModalBottomSheet for Megathrust & Depth Legend.
 * - Strictly on-demand GPS (My Location OFF by default; single-shot fix only on Crosshair tap).
 * - Automatically disables continuous pulse/wavefront animations when device Power Save Mode is active.
 */
@Composable
fun WrsNtwcMapView(
    earthquake: BmkgEarthquake,
    modifier: Modifier = Modifier,
    height: Dp = 330.dp
) {
    var isFullscreen by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, TacticalCoastlineNeonDark.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .testTag("wrs_ntwc_map_container")
    ) {
        WrsMapInnerContent(
            earthquake = earthquake,
            isFullscreen = false,
            onToggleFullscreen = { isFullscreen = true },
            modifier = Modifier.fillMaxSize()
        )
    }

    if (isFullscreen) {
        val adaptiveInsets = rememberAdaptiveSystemBarInsets()
        Dialog(
            onDismissRequest = { isFullscreen = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF070C14))
                    .padding(
                        top = adaptiveInsets.topBarInset,
                        bottom = adaptiveInsets.effectiveBottomInset
                    )
                    .testTag("wrs_ntwc_map_fullscreen")
            ) {
                WrsMapInnerContent(
                    earthquake = earthquake,
                    isFullscreen = true,
                    onToggleFullscreen = { isFullscreen = false },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun rememberDevicePowerSaveMode(): Boolean {
    val context = LocalContext.current
    val powerManager = remember(context) {
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    var isPowerSave by remember(powerManager) {
        mutableStateOf(powerManager?.isPowerSaveMode == true)
    }

    DisposableEffect(context, powerManager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                isPowerSave = powerManager?.isPowerSaveMode == true
            }
        }
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
    return isPowerSave
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WrsMapInnerContent(
    earthquake: BmkgEarthquake,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isPowerSaveMode = rememberDevicePowerSaveMode()
    val systemIsDark = isSystemInDarkTheme()

    var basemapType by remember {
        mutableStateOf(if (systemIsDark) WrsBasemapType.DARK_MATTER else WrsBasemapType.VECTOR_LIGHT)
    }
    var userOverrodeBasemap by remember { mutableStateOf(false) }
    LaunchedEffect(systemIsDark) {
        if (!userOverrodeBasemap) {
            basemapType = if (systemIsDark) WrsBasemapType.DARK_MATTER else WrsBasemapType.VECTOR_LIGHT
        }
    }

    var showMegathrust by remember { mutableStateOf(true) }
    var showWavefronts by remember { mutableStateOf(true) }
    var showLegendSheet by remember { mutableStateOf(false) }

    // Auto-hide controls after inactivity so the tactical map stays clean and unobstructed
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(interactionTick, showLegendSheet) {
        if (!showLegendSheet) {
            delay(4500L)
            controlsVisible = false
        }
    }
    val wakeControls: () -> Unit = {
        controlsVisible = true
        interactionTick += 1
    }

    // Strictly On-Demand GPS State (OFF by default & automatically turned OFF on map exit)
    var userLocationLatLon by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var isFetchingSingleGpsFix by remember { mutableStateOf(false) }
    var activeGpsCancellation by remember {
        mutableStateOf<com.google.android.gms.tasks.CancellationTokenSource?>(null)
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeGpsCancellation?.cancel() }
            activeGpsCancellation = null
            isFetchingSingleGpsFix = false
            userLocationLatLon = null
        }
    }

    val triggerOneShotGpsFix: () -> Unit = {
        runCatching { activeGpsCancellation?.cancel() }
        isFetchingSingleGpsFix = true
        activeGpsCancellation = LocationHelper.fetchCurrentLocationCancellable(
            context = context,
            onSuccess = { lat, lon, nearestDistrict, _, _ ->
                isFetchingSingleGpsFix = false
                activeGpsCancellation = null
                userLocationLatLon = Pair(lat, lon)
                val distToEpicenterKm = LocationHelper.calculateDistanceKm(
                    lat, lon, earthquake.latitude, earthquake.longitude
                ).roundToInt()
                Toast.makeText(
                    context,
                    "Lokasi aktif (${nearestDistrict.name}) • ±$distToEpicenterKm km dari episentrum",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onError = { errMsg ->
                isFetchingSingleGpsFix = false
                activeGpsCancellation = null
                Toast.makeText(context, errMsg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            triggerOneShotGpsFix()
        } else {
            Toast.makeText(
                context,
                "Izin lokasi ditolak. GPS tetap nonaktif demi hemat baterai.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val onToggleMyLocationCrosshair: () -> Unit = {
        wakeControls()
        if (userLocationLatLon != null || isFetchingSingleGpsFix) {
            // Turn OFF My Location marker & cancel any in-flight fix immediately
            runCatching { activeGpsCancellation?.cancel() }
            activeGpsCancellation = null
            userLocationLatLon = null
            isFetchingSingleGpsFix = false
            Toast.makeText(context, "Titik Lokasi Saya dinonaktifkan (Mode Hemat Baterai)", Toast.LENGTH_SHORT).show()
        } else {
            if (LocationHelper.hasLocationPermission(context)) {
                triggerOneShotGpsFix()
            } else {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }
    }

    // Map Transform state
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    // Battery-efficient animation gate: zero infinite transitions when Power Save Mode is ON or wavefronts disabled
    val shouldAnimateWaves = showWavefronts && !isPowerSaveMode
    val pWaveProgress: Float
    val sWaveProgress: Float
    if (shouldAnimateWaves) {
        val waveTransition = rememberInfiniteTransition(label = "tactical_seismic_wavefront")
        val animP by waveTransition.animateFloat(
            initialValue = 0.08f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "p_wave"
        )
        val animS by waveTransition.animateFloat(
            initialValue = 0.08f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(4200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "s_wave"
        )
        pWaveProgress = animP
        sWaveProgress = animS
    } else {
        // Static crisp tactical rings when in Power Save Mode (zero continuous redraws)
        pWaveProgress = 0.62f
        sWaveProgress = 0.36f
    }

    val isDarkStyle = basemapType == WrsBasemapType.DARK_MATTER
    val hudContainerColor = if (isDarkStyle) Color(0xE00B1220) else Color(0xEBFFFFFF)
    val hudBorderColor = if (isDarkStyle) TacticalCoastlineNeonDark.copy(alpha = 0.45f) else Color(0xFFCBD5E1)
    val hudContentColor = if (isDarkStyle) Color(0xFFF1F5F9) else Color(0xFF0F172A)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    wakeControls()
                    scale = (scale * zoom).coerceIn(0.85f, 4.5f)
                    val maxPan = 400f * scale
                    offsetX = (offsetX + pan.x).coerceIn(-maxPan, maxPan)
                    offsetY = (offsetY + pan.y).coerceIn(-maxPan, maxPan)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        controlsVisible = !controlsVisible
                        if (controlsVisible) interactionTick += 1
                    },
                    onDoubleTap = {
                        wakeControls()
                        if (scale > 1.4f) {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        } else {
                            scale = 2.2f
                        }
                    }
                )
            }
    ) {
        // Lightweight Vector Tactical Geospatial Canvas Layer (Zero bitmap tile decoding / zero blur shadows)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offsetX
                    translationY = offsetY
                }
        ) {
            val w = size.width
            val h = size.height

            // 1. Native Vector Base (CartoDB Positron Light or CartoDB Dark Matter)
            drawTacticalBasemapBackground(basemapType, w, h)

            // 2. Sumatra & Mentawai Islands with crisp Neon Blue Coastline
            drawTacticalSumatraCoastline(basemapType, w, h)

            // 3. Sunda Megathrust & Mentawai Subduction Zone with crisp Neon Red Line
            if (showMegathrust) {
                drawTacticalMegathrustZone(w, h, basemapType)
            }

            // Reference coordinates: Mukomuko (-2.5833, 101.1167) and Epicenter
            val mukoCenter = Offset(w * 0.54f, h * 0.50f)
            val coordScale = w * 0.38f

            val deltaLon = (earthquake.longitude - 101.1167).toFloat()
            val deltaLat = (earthquake.latitude - (-2.5833)).toFloat()
            val epiCenter = Offset(
                (mukoCenter.x + deltaLon * coordScale).coerceIn(w * 0.12f, w * 0.88f),
                (mukoCenter.y - deltaLat * coordScale).coerceIn(h * 0.12f, h * 0.88f)
            )

            // 4. Measurement Vector (Mukomuko <-> Epicenter)
            drawTacticalMeasurementLine(mukoCenter, epiCenter)

            // 5. Seismic Wavefront Rings (Static in Power Save Mode to save battery)
            if (showWavefronts) {
                drawTacticalSeismicRings(
                    epicenter = epiCenter,
                    pProgress = pWaveProgress,
                    sProgress = sWaveProgress,
                    magnitude = earthquake.magnitude.toFloat(),
                    isStaticPowerSave = isPowerSaveMode
                )
            }

            // 6. Lightweight Mukomuko Station Marker
            drawLightweightStationMarker(mukoCenter, isDarkStyle)

            // 7. On-Demand User GPS Marker (ONLY drawn when user pressed Crosshair button)
            userLocationLatLon?.let { (uLat, uLon) ->
                val uDeltaLon = (uLon - 101.1167).toFloat()
                val uDeltaLat = (uLat - (-2.5833)).toFloat()
                val userOffset = Offset(
                    (mukoCenter.x + uDeltaLon * coordScale).coerceIn(w * 0.08f, w * 0.92f),
                    (mukoCenter.y - uDeltaLat * coordScale).coerceIn(h * 0.08f, h * 0.92f)
                )
                drawLightweightMyLocationMarker(userOffset, isDarkStyle)
            }

            // 8. Lightweight Tactical Epicenter Marker (No continuous pulse halo)
            drawLightweightEpicenterMarker(epiCenter, earthquake, isDarkStyle)
        }

        // Top Overlay Controls (Auto-hides cleanly when not in use)
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Vector Basemap Switcher: Positron Light vs Native Dark Matter
                Surface(
                    color = hudContainerColor,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, hudBorderColor),
                    modifier = Modifier.testTag("wrs_basemap_switcher")
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        WrsBasemapType.entries.forEach { type ->
                            val isSelected = basemapType == type
                            Surface(
                                onClick = {
                                    userOverrodeBasemap = true
                                    basemapType = type
                                    wakeControls()
                                },
                                color = if (isSelected) {
                                    if (type == WrsBasemapType.DARK_MATTER) Color(0xFF0284C7) else Color(0xFF0F172A)
                                } else {
                                    Color.Transparent
                                },
                                shape = RoundedCornerShape(7.dp),
                                modifier = Modifier.testTag("btn_basemap_${type.name.lowercase(Locale.ROOT)}")
                            ) {
                                Text(
                                    text = type.displayName,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else hudContentColor.copy(alpha = 0.85f),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isPowerSaveMode) {
                        Surface(
                            color = Color(0xFF14532D).copy(alpha = 0.9f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, TacticalMyLocationNeon.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BatterySaver,
                                    contentDescription = "Mode Hemat Baterai Aktif",
                                    tint = TacticalMyLocationNeon,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Eco",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Fullscreen Toggle
                    Surface(
                        color = hudContainerColor,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, hudBorderColor)
                    ) {
                        IconButton(
                            onClick = {
                                wakeControls()
                                onToggleFullscreen()
                            },
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("btn_toggle_map_fullscreen")
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = if (isFullscreen) "Keluar Layar Penuh" else "Layar Penuh Peta",
                                tint = hudContentColor,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }

        // Right-Side Zoom & Reset Controls (Auto-hidden when idle to keep map uncluttered)
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TacticalMapIconButton(
                    icon = Icons.Default.Add,
                    contentDescription = "Perbesar Peta",
                    containerColor = hudContainerColor,
                    borderColor = hudBorderColor,
                    tint = hudContentColor,
                    onClick = {
                        wakeControls()
                        scale = (scale + 0.45f).coerceAtMost(4.5f)
                    },
                    modifier = Modifier.testTag("btn_map_zoom_in")
                )
                TacticalMapIconButton(
                    icon = Icons.Default.Remove,
                    contentDescription = "Perkecil Peta",
                    containerColor = hudContainerColor,
                    borderColor = hudBorderColor,
                    tint = hudContentColor,
                    onClick = {
                        wakeControls()
                        scale = (scale - 0.45f).coerceAtLeast(0.85f)
                    },
                    modifier = Modifier.testTag("btn_map_zoom_out")
                )
                TacticalMapIconButton(
                    icon = Icons.Default.RestartAlt,
                    contentDescription = "Reset Posisi Peta",
                    containerColor = hudContainerColor,
                    borderColor = hudBorderColor,
                    tint = hudContentColor,
                    onClick = {
                        wakeControls()
                        scale = 1f
                        offsetX = 0f
                        offsetY = 0f
                    },
                    modifier = Modifier.testTag("btn_map_reset_view")
                )
            }
        }

        // Bottom Tactical Strip: Draggable/Tappable Legend Sheet Trigger + Dedicated On-Demand GPS Crosshair Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Compact Handle to open Legend & Megathrust Bottom Sheet (never covers the map!)
            Surface(
                onClick = {
                    wakeControls()
                    showLegendSheet = true
                },
                color = hudContainerColor,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, hudBorderColor),
                modifier = Modifier.testTag("btn_open_wrs_legend_sheet")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = if (isDarkStyle) TacticalHazardNeonDark else TacticalHazardNeonLight,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Legenda & Megathrust",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = hudContentColor
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Buka Legenda Peta",
                        tint = hudContentColor.copy(alpha = 0.75f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Dedicated On-Demand GPS Crosshair Button (GPS stays 100% idle until tapped!)
            val isMyLocationActive = userLocationLatLon != null
            Surface(
                color = if (isMyLocationActive) Color(0xFF166534) else hudContainerColor,
                shape = CircleShape,
                border = BorderStroke(
                    1.2.dp,
                    if (isMyLocationActive) TacticalMyLocationNeon else hudBorderColor
                )
            ) {
                IconButton(
                    onClick = onToggleMyLocationCrosshair,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("btn_wrs_my_location_crosshair")
                ) {
                    if (isFetchingSingleGpsFix) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = TacticalCoastlineNeonDark
                        )
                    } else {
                        Icon(
                            imageVector = if (isMyLocationActive) Icons.Default.GpsFixed else Icons.Default.GpsNotFixed,
                            contentDescription = if (isMyLocationActive) {
                                "Matikan Lokasi GPS Saya"
                            } else {
                                "Aktifkan Lokasi GPS Saya (Sekali Cek)"
                            },
                            tint = if (isMyLocationActive) Color.White else hudContentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    // Bottom Sheet Legenda & Kontrol Layer Peta (Dapat Ditarik, Tidak Menutupi Peta Utama)
    if (showLegendSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                showLegendSheet = false
                wakeControls()
            },
            sheetState = sheetState,
            containerColor = if (isDarkStyle) Color(0xFF0F172A) else Color.White,
            contentColor = if (isDarkStyle) Color(0xFFF1F5F9) else Color(0xFF0F172A),
            modifier = Modifier.testTag("sheet_wrs_tactical_legend")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Legenda & Layer Tactical WRS-NTWC",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Surface(
                        color = if (isPowerSaveMode) Color(0xFF166534) else Color(0xFF0284C7).copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (isPowerSaveMode) "Hemat Baterai Aktif" else "Vector Ringan",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isPowerSaveMode) Color.White else Color(0xFF0284C7),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Garis Taktis (Pantai Biru Neon & Zona Rawan Merah Neon)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Simbol Garis & Zona Rawan",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = (if (isDarkStyle) Color.White else Color.Black).copy(alpha = 0.7f)
                    )
                    TacticalLineLegendRow(
                        lineColor = if (isDarkStyle) TacticalHazardNeonDark else TacticalHazardNeonLight,
                        dashed = true,
                        label = "Zona Megathrust Sunda & Sesar Mentawai (Zona Rawan)"
                    )
                    TacticalLineLegendRow(
                        lineColor = if (isDarkStyle) TacticalCoastlineNeonDark else TacticalCoastlineNeonLight,
                        dashed = false,
                        label = "Garis Pantai Pesisir Mukomuko & Kepulauan Mentawai"
                    )
                    TacticalLineLegendRow(
                        lineColor = TacticalMeasureNeon,
                        dashed = true,
                        label = "Vektor Jarak Episentrum → Mukomuko (${earthquake.distanceKmToMukomuko} km)"
                    )
                }

                HorizontalDivider(color = hudBorderColor.copy(alpha = 0.4f))

                // Kedalaman Hiposenter Gempa
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Kategori Kedalaman Episentrum",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = (if (isDarkStyle) Color.White else Color.Black).copy(alpha = 0.7f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TacticalDotLegend(TacticalHazardNeonDark, "< 60 km (Dangkal)", isDarkStyle)
                        TacticalDotLegend(TacticalMeasureNeon, "60–300 km", isDarkStyle)
                        TacticalDotLegend(TacticalMyLocationNeon, "> 300 km", isDarkStyle)
                    }
                }

                HorizontalDivider(color = hudBorderColor.copy(alpha = 0.4f))

                // Layer Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tampilkan Zona Megathrust", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Garis batas subduksi Lempeng Indo-Australia",
                            fontSize = 11.sp,
                            color = (if (isDarkStyle) Color.White else Color.Black).copy(alpha = 0.65f)
                        )
                    }
                    Switch(
                        checked = showMegathrust,
                        onCheckedChange = { showMegathrust = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = TacticalHazardNeonLight)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Gelombang Seismik P / S", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (isPowerSaveMode) {
                                "Otomatis statis (tanpa animasi) saat mode hemat baterai HP aktif"
                            } else {
                                "Cincin estimasi rambatan gelombang gempa"
                            },
                            fontSize = 11.sp,
                            color = (if (isDarkStyle) Color.White else Color.Black).copy(alpha = 0.65f)
                        )
                    }
                    Switch(
                        checked = showWavefronts,
                        onCheckedChange = { showWavefronts = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF0284C7))
                    )
                }

                Surface(
                    color = (if (isDarkStyle) Color(0xFF1E293B) else Color(0xFFF1F5F9)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Optimasi GPS: Titik Lokasi Saya mati secara bawaan agar baterai tetap hemat. Tekan ikon Crosshair di pojok kanan bawah peta kapan pun Anda ingin mengecek posisi sekali baca.",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        fontFamily = FontFamily.SansSerif,
                        color = (if (isDarkStyle) Color(0xFFCBD5E1) else Color(0xFF334155)),
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun TacticalMapIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    containerColor: Color,
    borderColor: Color,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = CircleShape,
        border = BorderStroke(1.dp, borderColor)
    ) {
        IconButton(
            onClick = onClick,
            modifier = modifier.size(36.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun TacticalLineLegendRow(
    lineColor: Color,
    dashed: Boolean,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(modifier = Modifier.size(width = 28.dp, height = 6.dp)) {
            drawLine(
                color = lineColor,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f) else null
            )
        }
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun TacticalDotLegend(color: Color, label: String, isDark: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = (if (isDark) Color.White else Color(0xFF0F172A)).copy(alpha = 0.88f)
        )
    }
}

// ---------------- LIGHTWEIGHT VECTOR TACTICAL CANVAS HELPERS ----------------

private fun DrawScope.drawTacticalBasemapBackground(type: WrsBasemapType, w: Float, h: Float) {
    val oceanColor = when (type) {
        WrsBasemapType.VECTOR_LIGHT -> Color(0xFFDCE7F0) // CartoDB Positron clean vector water
        WrsBasemapType.DARK_MATTER -> Color(0xFF0B111A)  // Native CartoDB Dark Matter ocean
    }
    drawRect(color = oceanColor)

    val gridColor = when (type) {
        WrsBasemapType.VECTOR_LIGHT -> Color(0xFFB8CAD9).copy(alpha = 0.55f)
        WrsBasemapType.DARK_MATTER -> Color(0xFF1E293B).copy(alpha = 0.75f)
    }
    val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 7f), 0f)
    val gridStepX = w / 6f
    for (i in 1..5) {
        val x = i * gridStepX
        drawLine(
            color = gridColor,
            start = Offset(x, 0f),
            end = Offset(x, h),
            strokeWidth = 1f,
            pathEffect = dash
        )
    }
    val gridStepY = h / 5f
    for (i in 1..4) {
        val y = i * gridStepY
        drawLine(
            color = gridColor,
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = 1f,
            pathEffect = dash
        )
    }
}

private fun DrawScope.drawTacticalSumatraCoastline(type: WrsBasemapType, w: Float, h: Float) {
    val isDark = type == WrsBasemapType.DARK_MATTER
    val landColor = if (isDark) Color(0xFF161E2B) else Color(0xFFF3F6F9)
    val neonCoastColor = if (isDark) TacticalCoastlineNeonDark else TacticalCoastlineNeonLight

    // Mainland West Sumatra & Bengkulu Vector Polygon
    val mainlandPath = Path().apply {
        moveTo(w * 0.36f, 0f)
        lineTo(w * 0.45f, h * 0.22f)
        lineTo(w * 0.54f, h * 0.45f) // Mukomuko coastal strip
        lineTo(w * 0.62f, h * 0.65f) // Bengkulu central
        lineTo(w * 0.70f, h * 0.85f) // Bengkulu selatan
        lineTo(w * 0.79f, h)
        lineTo(w, h)
        lineTo(w, 0f)
        close()
    }
    drawPath(mainlandPath, color = landColor)

    // Sharp Neon Blue Coastline Vector (only along western coastal edge — crisp, zero heavy blur/shadow)
    val coastalEdgePath = Path().apply {
        moveTo(w * 0.36f, 0f)
        lineTo(w * 0.45f, h * 0.22f)
        lineTo(w * 0.54f, h * 0.45f)
        lineTo(w * 0.62f, h * 0.65f)
        lineTo(w * 0.70f, h * 0.85f)
        lineTo(w * 0.79f, h)
    }
    drawPath(
        path = coastalEdgePath,
        color = neonCoastColor,
        style = Stroke(width = 2.2f, cap = StrokeCap.Round)
    )

    // Mentawai Outer Arc Islands (Siberut, Sipora, Pagai) with crisp thin Neon Blue coastline
    val siberutPath = Path().apply {
        moveTo(w * 0.23f, h * 0.24f)
        lineTo(w * 0.29f, h * 0.35f)
        lineTo(w * 0.26f, h * 0.45f)
        lineTo(w * 0.19f, h * 0.35f)
        close()
    }
    drawPath(siberutPath, color = landColor)
    drawPath(siberutPath, color = neonCoastColor.copy(alpha = 0.9f), style = Stroke(width = 1.6f))

    val siporaPagaiPath = Path().apply {
        moveTo(w * 0.29f, h * 0.50f)
        lineTo(w * 0.35f, h * 0.62f)
        lineTo(w * 0.32f, h * 0.72f)
        lineTo(w * 0.26f, h * 0.60f)
        close()
    }
    drawPath(siporaPagaiPath, color = landColor)
    drawPath(siporaPagaiPath, color = neonCoastColor.copy(alpha = 0.9f), style = Stroke(width = 1.6f))

    // Pulau Enggano
    val engganoPath = Path().apply {
        moveTo(w * 0.51f, h * 0.88f)
        lineTo(w * 0.55f, h * 0.90f)
        lineTo(w * 0.53f, h * 0.94f)
        lineTo(w * 0.49f, h * 0.92f)
        close()
    }
    drawPath(engganoPath, color = landColor)
    drawPath(engganoPath, color = neonCoastColor.copy(alpha = 0.9f), style = Stroke(width = 1.6f))
}

private fun DrawScope.drawTacticalMegathrustZone(w: Float, h: Float, type: WrsBasemapType) {
    val isDark = type == WrsBasemapType.DARK_MATTER
    val neonHazardRed = if (isDark) TacticalHazardNeonDark else TacticalHazardNeonLight

    // Thin translucent red hazard corridor band (flat vector fill — zero heavy shadow/blur)
    val corridorPath = Path().apply {
        moveTo(w * 0.08f, 0f)
        lineTo(w * 0.14f, h * 0.28f)
        lineTo(w * 0.20f, h * 0.55f)
        lineTo(w * 0.32f, h * 0.82f)
        lineTo(w * 0.43f, h)
        lineTo(w * 0.49f, h)
        lineTo(w * 0.38f, h * 0.80f)
        lineTo(w * 0.26f, h * 0.53f)
        lineTo(w * 0.20f, h * 0.26f)
        lineTo(w * 0.14f, 0f)
        close()
    }
    drawPath(corridorPath, color = neonHazardRed.copy(alpha = if (isDark) 0.12f else 0.09f))

    // Primary Sunda Megathrust Trench crisp thin Neon Red dashed line
    val trenchPath = Path().apply {
        moveTo(w * 0.11f, 0f)
        lineTo(w * 0.17f, h * 0.28f)
        lineTo(w * 0.23f, h * 0.55f)
        lineTo(w * 0.35f, h * 0.82f)
        lineTo(w * 0.46f, h)
    }
    drawPath(
        path = trenchPath,
        color = neonHazardRed,
        style = Stroke(
            width = 2.4f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
        )
    )
}

private fun DrawScope.drawTacticalMeasurementLine(from: Offset, to: Offset) {
    drawLine(
        color = TacticalMeasureNeon,
        start = from,
        end = to,
        strokeWidth = 1.8f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f), 0f)
    )
    val mid = Offset((from.x + to.x) / 2f, (from.y + to.y) / 2f)
    drawCircle(color = TacticalMeasureNeon, radius = 3.5f, center = mid)
}

private fun DrawScope.drawTacticalSeismicRings(
    epicenter: Offset,
    pProgress: Float,
    sProgress: Float,
    magnitude: Float,
    isStaticPowerSave: Boolean
) {
    val maxRadius = 120f + (magnitude * 15f)
    val pRadius = maxRadius * pProgress
    val pAlpha = if (isStaticPowerSave) 0.45f else (1f - pProgress).coerceIn(0.08f, 0.78f)
    drawCircle(
        color = TacticalCoastlineNeonDark.copy(alpha = pAlpha),
        radius = pRadius,
        center = epicenter,
        style = Stroke(width = 1.6f)
    )

    val sRadius = maxRadius * sProgress * 0.72f
    val sAlpha = if (isStaticPowerSave) 0.65f else (1f - sProgress).coerceIn(0.12f, 0.88f)
    drawCircle(
        color = TacticalHazardNeonDark.copy(alpha = sAlpha),
        radius = sRadius,
        center = epicenter,
        style = Stroke(width = 2.0f)
    )
}

private fun DrawScope.drawLightweightStationMarker(center: Offset, isDark: Boolean) {
    val fill = if (isDark) TacticalStationNeon else Color(0xFF0369A1)
    drawCircle(
        color = fill,
        radius = 6.5f,
        center = center
    )
    drawCircle(
        color = if (isDark) Color(0xFF0B111A) else Color.White,
        radius = 2.6f,
        center = center
    )
}

private fun DrawScope.drawLightweightMyLocationMarker(center: Offset, isDark: Boolean) {
    // Clean crosshair target marker (lightweight, zero blur)
    val ringColor = TacticalMyLocationNeon
    drawCircle(
        color = ringColor,
        radius = 10f,
        center = center,
        style = Stroke(width = 1.8f)
    )
    drawLine(
        color = ringColor,
        start = Offset(center.x - 14f, center.y),
        end = Offset(center.x - 6f, center.y),
        strokeWidth = 1.6f
    )
    drawLine(
        color = ringColor,
        start = Offset(center.x + 6f, center.y),
        end = Offset(center.x + 14f, center.y),
        strokeWidth = 1.6f
    )
    drawLine(
        color = ringColor,
        start = Offset(center.x, center.y - 14f),
        end = Offset(center.x, center.y - 6f),
        strokeWidth = 1.6f
    )
    drawLine(
        color = ringColor,
        start = Offset(center.x, center.y + 6f),
        end = Offset(center.x, center.y + 14f),
        strokeWidth = 1.6f
    )
    drawCircle(
        color = if (isDark) Color.White else Color(0xFF14532D),
        radius = 3.5f,
        center = center
    )
}

private fun DrawScope.drawLightweightEpicenterMarker(
    center: Offset,
    earthquake: BmkgEarthquake,
    isDark: Boolean
) {
    val depthVal = earthquake.depth.replace(Regex("[^0-9]"), "").toIntOrNull() ?: 15
    val markerColor = when {
        depthVal < 60 -> if (isDark) TacticalHazardNeonDark else TacticalHazardNeonLight
        depthVal <= 300 -> TacticalMeasureNeon
        else -> TacticalMyLocationNeon
    }

    // Crisp geometric crosshair + solid center dot (no battery-draining continuous pulse halo)
    drawCircle(
        color = markerColor,
        radius = 11f,
        center = center,
        style = Stroke(width = 2f)
    )
    drawCircle(
        color = markerColor,
        radius = 5.5f,
        center = center
    )
    drawCircle(
        color = Color.White,
        radius = 2.2f,
        center = center
    )
}
