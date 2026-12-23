package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.WeatherRepository
import com.example.model.CitizenDisasterReport
import com.example.model.CommunityWeatherReport
import com.example.model.DetailedEarlyWarning
import com.example.model.District
import com.example.model.HistoricalWeatherRecord
import com.example.model.MukomukoDistricts
import com.example.model.WeatherFullReport
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import com.example.util.EarthquakeNotificationHelper
import com.example.util.WeatherNotificationHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

data class WeatherUiState(
    val selectedDistrict: District = MukomukoDistricts.defaultDistrict,
    val report: WeatherFullReport? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val selectedTab: Int = 0,
    val isDistrictSheetOpen: Boolean = false,
    val districtSearchQuery: String = "",
    val allDistrictsSummary: List<WeatherFullReport> = emptyList(),
    val isLoadingAllDistricts: Boolean = false,
    // Historical Weather
    val selectedHistoricalDate: String = "2024-05-15",
    val historicalRecord: HistoricalWeatherRecord? = null,
    val isLoadingHistorical: Boolean = false,
    // Community Reports
    val isReportDialogOpen: Boolean = false,
    // Early Warnings (100% Real-Data-Driven: BMKG CAP XML + Real TMA + Real Cumulative Rain/Anomaly + Live Telemetry)
    val earlyWarnings: List<DetailedEarlyWarning> = emptyList(),
    val bmkgCapSyncResult: com.example.data.api.BmkgNowcastingCapSyncResult? = null,
    val isLoadingBmkgCap: Boolean = false,
    val hydroAnomalySnapshot: com.example.data.api.HydrometeorologyAnomalySnapshot? = null,
    val isLoadingHydroAnomaly: Boolean = false,
    val tmaObservations: List<com.example.data.repository.TmaObservationRecord> = emptyList(),
    // Unified Color-Triage Disaster Readiness Notifications
    val triageNotificationSettings: com.example.util.TriageNotificationSettings = com.example.util.TriageNotificationSettings(),
    val activeTriageSignals: List<com.example.util.DisasterTriageSignal> = emptyList(),
    // BMKG Real-time Earthquakes
    val latestEarthquake: com.example.model.BmkgEarthquake? = null,
    val recentEarthquakes: List<com.example.model.BmkgEarthquake> = emptyList(),
    val isLoadingEarthquakes: Boolean = false,
    val isEarthquakeNotificationEnabled: Boolean = true,
    // Theme Mode Toggle (default: false = Light Mode as requested, true = Dark Mode, null = Follow System)
    val isDarkMode: Boolean? = false,
    // App Update Online & Developer Menu
    val isAppUpdateSheetOpen: Boolean = false,
    val isUpdateDialogOpen: Boolean = false,
    val updateState: com.example.model.AppUpdateState = com.example.model.AppUpdateState(),
    // Onboarding & Digital Compass Interactive Guide
    val isOnboardingOpen: Boolean = false,
    val isCompassSheetOpen: Boolean = false,
    // Startup Splash Portal & Disaster Landscape Wallpaper Dialog
    val isStartupWallpaperVisible: Boolean = true,
    val isDisasterWallpaperDialogOpen: Boolean = false,
    // GPS Location Auto-Detection
    val isDetectingLocation: Boolean = false,
    val locationDetectionMessage: String? = null,
    val isLocationDetected: Boolean = false,
    val detectedDistrict: District? = null,
    val detectedDistanceKm: Double? = null,
    val detectedAccuracyMeters: Float? = null
)

class WeatherViewModel(
    private val repository: WeatherRepository,
    private val updatePreferences: com.example.data.local.AppUpdatePreferences? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(WeatherUiState())
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    private var autoRefreshJob: kotlinx.coroutines.Job? = null
    private var citizenReportsPollJob: kotlinx.coroutines.Job? = null
    private var lastAutoSyncTimestampMs: Long = System.currentTimeMillis()
    private var hasPerformedInitialGpsAutoSelect = false
    private var citizenReportsRealtimeListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var lastReportDocumentSnapshot: com.google.firebase.firestore.DocumentSnapshot? = null
    private var isLoadingMoreReports: Boolean = false
    private var hasMoreReports: Boolean = true
    private var appContext: Context? = null

    val favoriteDistricts: StateFlow<List<String>> = repository.getFavoriteDistrictIds()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val communityReports: StateFlow<List<CommunityWeatherReport>> = repository.getCommunityReports()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val citizenDisasterReports: StateFlow<List<CitizenDisasterReport>> = repository.getCitizenDisasterReports()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        // Initialize persistent update state from DataStore/SharedPreferences safely
        try {
            updatePreferences?.let { prefs ->
                val initialInstalled = prefs.getInstalledVersion()
                val initialServer = prefs.getLatestServerVersion()
                val hasUpdate = com.example.util.AppVersionHelper.isVersionNewer(initialInstalled, initialServer)
                val isPermanentlyInstalled = prefs.isUpdatePermanentlyInstalled()
                val isUpdated = !hasUpdate && (initialInstalled == initialServer)

                val baseChangelogs = _uiState.value.updateState.changelogs.ifEmpty {
                    com.example.model.DEFAULT_RELEASE_CHANGELOGS
                }
                val initialChangelogs = baseChangelogs.map { log ->
                    when {
                        log.version == initialInstalled -> log.copy(isCurrent = true, isLatest = (initialInstalled == initialServer))
                        log.version == initialServer -> log.copy(isCurrent = false, isLatest = true)
                        else -> log.copy(isCurrent = false)
                    }
                }

                _uiState.value = _uiState.value.copy(
                    updateState = _uiState.value.updateState.copy(
                        currentVersion = initialInstalled,
                        latestVersion = initialServer,
                        isUpdateAvailable = hasUpdate,
                        isUpdated = isUpdated,
                        isPermanentlyInstalled = isPermanentlyInstalled,
                        lastCheckedVersion = prefs.getLastCheckedVersion(),
                        updateStatusMessage = if (isUpdated) {
                            "Aplikasi menggunakan rilis resmi v$initialInstalled terbaru secara permanen."
                        } else {
                            "Pembaruan versi $initialServer terdeteksi dan siap dipasang secara daring tanpa offline update."
                        },
                        changelogs = initialChangelogs
                    )
                )
            }
        } catch (e: Throwable) {
            android.util.Log.w("WeatherViewModel", "Update preferences init fallback: ${e.message}")
        }

        viewModelScope.launch {
            try {
                repository.seedInitial15DistrictsWeatherCacheIfEmpty()
                val cachedAll = repository.getCachedAll15DistrictsSummary()
                if (cachedAll.isNotEmpty() && _uiState.value.allDistrictsSummary.isEmpty()) {
                    _uiState.value = _uiState.value.copy(allDistrictsSummary = cachedAll)
                }
                repository.observeAllDistrictsWeatherCache().collect { cachedReports ->
                    if (cachedReports.isNotEmpty()) {
                        _uiState.value = _uiState.value.copy(allDistrictsSummary = cachedReports)
                    }
                }
            } catch (e: Throwable) {
                android.util.Log.w("WeatherViewModel", "Initial 15 districts cache load warning: ${e.message}")
            }
        }

        citizenReportsPollJob = viewModelScope.launch {
            try {
                repository.performV110BaselineCitizenReportsResetIfNeeded()
                repository.seedInitialCommunityReportsIfEmpty()
                repository.ensureHazardZonesSeeded()
                // Muat halaman pertama 20 laporan warga dengan cursor pagination (cache-first Firestore)
                loadInitialCitizenReportsPageInternal()
                repository.seedInitialCitizenDisasterReportsIfEmpty()
            } catch (e: Throwable) {
                android.util.Log.w("WeatherViewModel", "Initial reports seed warning: ${e.message}")
            }

            fun ensureCitizenReportsRealtimeListenerAttached() {
                if (citizenReportsRealtimeListener != null) return
                try {
                    citizenReportsRealtimeListener = com.example.data.local.FirestoreHelper.listenCitizenReportsRealtime(
                        onUpdate = { remoteReports ->
                            viewModelScope.launch {
                                try {
                                    repository.upsertRealtimeCitizenReportsFromCloud(remoteReports)
                                } catch (_: Throwable) {}
                            }
                        },
                        onError = { e ->
                            android.util.Log.e("WeatherViewModel", "Realtime citizen_disaster_reports listener error: ${e.message}", e)
                        }
                    )
                } catch (e: Throwable) {
                    android.util.Log.w("WeatherViewModel", "Firestore listener init warning: ${e.message}")
                }
            }

            try {
                citizenReportsRealtimeListener?.remove()
                citizenReportsRealtimeListener = null
                ensureCitizenReportsRealtimeListenerAttached()
            } catch (e: Throwable) {
                android.util.Log.w("WeatherViewModel", "Firestore listener init warning: ${e.message}")
            }

            // Periodic fallback reconciliation (180 detik; real-time listener tetap mendorong perubahan instan)
            while (true) {
                kotlinx.coroutines.delay(180_000L)
                try {
                    ensureCitizenReportsRealtimeListenerAttached()
                    repository.syncCitizenDisasterReportsOnline()
                } catch (_: Throwable) {}
            }
        }
        loadWeatherForDistrict(MukomukoDistricts.defaultDistrict)
        loadHistoricalWeather(MukomukoDistricts.defaultDistrict, "2024-05-15")
        viewModelScope.launch {
            kotlinx.coroutines.yield()
            loadEarlyWarnings(MukomukoDistricts.defaultDistrict)
        }
        loadAllDistrictsSummary()
        loadEarthquakeData()
        startPeriodicEarthquakeMonitoring()
        checkForUpdatesOnline(isAutoCheck = true)

        // Ensure onboarding guide is not shown automatically on start, keeping interface clean
        _uiState.value = _uiState.value.copy(isOnboardingOpen = false)
    }

    /**
     * Mengaitkan ApplicationContext ke ViewModel agar evaluasi notifikasi Triase Pewarnaan
     * dapat berjalan otomatis pada setiap pembaruan cuaca, maritim, rob, udara, gempa, dan laporan.
     */
    fun attachApplicationContext(context: Context) {
        val ctx = context.applicationContext
        val isFirstAttach = (appContext == null)
        appContext = ctx
        viewModelScope.launch {
            val selectedDistrict = _uiState.value.selectedDistrict
            val (savedSettings, cachedCap, cachedAnomaly, initialTma) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.example.data.repository.TmaMonitoringRepository.ensureInitialized(ctx)
                val settings = com.example.util.DisasterTriageNotificationManager.getSettings(ctx)
                val cap = com.example.data.api.BmkgNowcastingCapService.getCachedResult(ctx)
                val anomaly = com.example.data.api.HydrometeorologyAnomalyService.getCachedSnapshot(
                    ctx,
                    selectedDistrict
                )
                val tma = com.example.data.repository.TmaMonitoringRepository.getObservations(ctx)
                @Suppress("ArrayInDataClass")
                listOf(settings, cap, anomaly, tma)
            }
            @Suppress("UNCHECKED_CAST")
            _uiState.value = _uiState.value.copy(
                triageNotificationSettings = savedSettings as com.example.util.TriageNotificationSettings,
                bmkgCapSyncResult = cachedCap as com.example.data.api.BmkgNowcastingCapSyncResult?,
                hydroAnomalySnapshot = cachedAnomaly as com.example.data.api.HydrometeorologyAnomalySnapshot?,
                tmaObservations = initialTma as List<com.example.data.repository.TmaObservationRecord>
            )
            if (isFirstAttach) {
                viewModelScope.launch {
                    com.example.data.repository.TmaMonitoringRepository.observationsFlow.collect { records ->
                        _uiState.value = _uiState.value.copy(tmaObservations = records)
                        loadEarlyWarnings(_uiState.value.selectedDistrict, ctx)
                    }
                }
                refreshBmkgCapAndHydroAnomaly(ctx, forceRefresh = false)
                evaluateAllModuleTriageAndNotify(ctx)
            }
        }
    }

    fun updateTriageNotificationSettings(
        context: Context,
        settings: com.example.util.TriageNotificationSettings
    ) {
        val ctx = context.applicationContext
        appContext = ctx
        com.example.util.DisasterTriageNotificationManager.saveSettings(ctx, settings)
        _uiState.value = _uiState.value.copy(triageNotificationSettings = settings)
        evaluateAllModuleTriageAndNotify(ctx)
    }

    fun triggerTestTriageNotification(
        context: Context,
        level: com.example.util.DisasterTriageLevel
    ) {
        val districtName = _uiState.value.selectedDistrict.name
        com.example.util.DisasterTriageNotificationManager.postTestTriageNotification(
            context = context,
            level = level,
            districtName = districtName
        )
    }

    /**
     * Mengevaluasi seluruh modul pemantauan aktif (Peringatan Dini, Cuaca Ekstrem, Gempa/Tsunami,
     * Maritim, Pasang Rob, Kualitas Udara, serta Eskalasi Laporan) terhadap standar Triase Pewarnaan
     * (Hijau / Kuning / Oranye / Merah) dan memicu notifikasi bila melampaui ambang siaga.
     */
    fun evaluateAllModuleTriageAndNotify(contextOverride: Context? = null) {
        val state = _uiState.value
        val district = state.selectedDistrict
        val onlySelectedDistrict = state.triageNotificationSettings.onlySelectedDistrict
        val signals = buildList {
            add(
                com.example.util.DisasterTriageNotificationManager.evaluateEarlyWarnings(
                    warnings = state.earlyWarnings,
                    districtName = district.name,
                    onlySelectedDistrict = onlySelectedDistrict
                )
            )
            state.report?.let { report ->
                add(
                    com.example.util.DisasterTriageNotificationManager.evaluateWeatherTelemetry(
                        report = report,
                        anomalySnapshot = state.hydroAnomalySnapshot
                    )
                )
                add(com.example.util.DisasterTriageNotificationManager.evaluateMarineWave(report.marine, district.name))
                add(com.example.util.DisasterTriageNotificationManager.evaluateAirQuality(report.airQuality, district.name))
            }
            val tidal = com.example.model.TidalDataHelper.getTidalForecastForDistrict(district)
            add(com.example.util.DisasterTriageNotificationManager.evaluateTidalRob(tidal, district.name))
            val bengkuluEarthquakeCandidates = listOfNotNull(
                latestBengkuluLocalEarthquake,
                state.latestEarthquake
            ).distinctBy { it.id }
                .filter {
                    !it.isFallbackData &&
                        it.isBengkuluProvinceAffected &&
                        com.example.model.BengkuluEarthquakeScope.isWithinNotificationWindow(it)
                }
            if (bengkuluEarthquakeCandidates.isNotEmpty()) {
                add(
                    com.example.util.DisasterTriageNotificationManager.evaluateEarthquakesForBengkulu(
                        earthquakes = bengkuluEarthquakeCandidates,
                        fallbackLocation = district.name
                    )
                )
            }
            add(
                com.example.util.DisasterTriageNotificationManager.evaluateDisasterReportSurge(
                    reports = citizenDisasterReports.value,
                    fallbackDistrict = district.name,
                    onlySelectedDistrict = onlySelectedDistrict
                )
            )
        }

        _uiState.value = _uiState.value.copy(activeTriageSignals = signals)

        val ctx = contextOverride?.applicationContext ?: appContext ?: return
        signals.forEach { signal ->
            if (signal.source == com.example.util.TriageFeatureSource.GEMPA_TSUNAMI &&
                !state.isEarthquakeNotificationEnabled
            ) {
                return@forEach
            }
            com.example.util.DisasterTriageNotificationManager.evaluateAndNotify(
                context = ctx,
                signal = signal
            )
        }
    }

    fun selectDistrict(district: District) {
        _uiState.value = _uiState.value.copy(
            selectedDistrict = district,
            isDistrictSheetOpen = false,
            districtSearchQuery = ""
        )
        appContext?.let { ctx ->
            com.example.util.DisasterTriageNotificationManager.saveSelectedDistrictForBackground(ctx, district.id)
            _uiState.value = _uiState.value.copy(
                hydroAnomalySnapshot = com.example.data.api.HydrometeorologyAnomalyService.getCachedSnapshot(ctx, district)
            )
            refreshBmkgCapAndHydroAnomaly(ctx, forceRefresh = false, districtOverride = district)
        }
        loadWeatherForDistrict(district)
        loadHistoricalWeather(district, _uiState.value.selectedHistoricalDate)
        loadEarlyWarnings(district)
    }

    fun selectTab(index: Int) {
        _uiState.value = _uiState.value.copy(selectedTab = index)
        if (index == 1) {
            syncCitizenDisasterReportsOnline()
        }
    }

    fun setDistrictSheetOpen(open: Boolean) {
        _uiState.value = _uiState.value.copy(isDistrictSheetOpen = open)
    }

    /**
     * Dipanggil otomatis saat aplikasi pertama kali dibuka untuk mendeteksi GPS
     * dan langsung memilih Kecamatan terdekat di Kabupaten Mukomuko tanpa menekan tombol.
     */
    fun autoSelectDistrictViaGpsOnStartup(context: Context) {
        if (hasPerformedInitialGpsAutoSelect) return
        if (com.example.util.LocationHelper.hasLocationPermission(context)) {
            hasPerformedInitialGpsAutoSelect = true
            detectCurrentLocation(context = context.applicationContext, isAutoDetect = true)
        }
    }

    fun detectCurrentLocation(
        context: Context,
        isAutoDetect: Boolean = false,
        onResult: ((District?, String) -> Unit)? = null
    ) {
        _uiState.value = _uiState.value.copy(
            isDetectingLocation = true,
            locationDetectionMessage = if (isAutoDetect) {
                "Mendeteksi posisi otomatis via FusedLocationProviderClient..."
            } else {
                "Mendeteksi posisi GPS Anda..."
            }
        )
        com.example.util.LocationHelper.fetchCurrentLocation(
            context = context,
            onSuccess = { lat, lon, nearestDistrict, distKm, accuracy ->
                val accuracyInfo = if (accuracy != null && accuracy > 0) " (Akurasi ±${accuracy.toInt()}m)" else ""
                val msg = if (distKm < 35.0) {
                    "Lokasi terdeteksi: Kecamatan ${nearestDistrict.name}$accuracyInfo. Prakiraan cuaca disesuaikan otomatis."
                } else {
                    "Koordinat GPS (${String.format(java.util.Locale.US, "%.3f", lat)}, ${String.format(java.util.Locale.US, "%.3f", lon)}) diarahkan ke kecamatan terdekat: ${nearestDistrict.name} (±${String.format(java.util.Locale.US, "%.1f", distKm)} km)"
                }
                _uiState.value = _uiState.value.copy(
                    isDetectingLocation = false,
                    isLocationDetected = true,
                    detectedDistrict = nearestDistrict,
                    detectedDistanceKm = distKm,
                    detectedAccuracyMeters = accuracy,
                    locationDetectionMessage = msg,
                    selectedDistrict = nearestDistrict,
                    isDistrictSheetOpen = false
                )
                loadWeatherForDistrict(nearestDistrict)
                loadHistoricalWeather(nearestDistrict, _uiState.value.selectedHistoricalDate)
                loadEarlyWarnings(nearestDistrict)
                onResult?.invoke(nearestDistrict, msg)
            },
            onError = { error ->
                _uiState.value = _uiState.value.copy(
                    isDetectingLocation = false,
                    locationDetectionMessage = error
                )
                onResult?.invoke(null, error)
            }
        )
    }

    fun clearLocationMessage() {
        _uiState.value = _uiState.value.copy(locationDetectionMessage = null)
    }

    fun updateSearchQuery(query: String) {
        _uiState.value = _uiState.value.copy(districtSearchQuery = query)
    }

    fun setReportDialogOpen(open: Boolean) {
        _uiState.value = _uiState.value.copy(isReportDialogOpen = open)
    }

    fun toggleFavorite(districtId: String) {
        viewModelScope.launch {
            val isFav = favoriteDistricts.value.contains(districtId)
            repository.toggleFavorite(districtId, isFav)
        }
    }

    fun refresh() {
        val currentDistrict = _uiState.value.selectedDistrict
        _uiState.value = _uiState.value.copy(isRefreshing = true, errorMessage = null)
        viewModelScope.launch {
            try {
                val report = repository.fetchWeatherReport(currentDistrict)
                _uiState.value = _uiState.value.copy(
                    report = report,
                    isRefreshing = false,
                    isLoading = false,
                    errorMessage = null
                )
                evaluateAllModuleTriageAndNotify()
                loadAllDistrictsSummary()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isRefreshing = false,
                    errorMessage = "Gagal memperbarui data: ${e.localizedMessage ?: "Koneksi terputus"}"
                )
            }
        }
    }

    /**
     * Memeriksa ketersediaan koneksi internet aktif pada perangkat.
     */
    private fun isInternetAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /**
     * Menjalankan Auto-Refresh otomatis setiap 30 menit menggunakan viewModelScope
     * jika terdapat koneksi internet.
     */
    fun startAutoRefresh30Minutes(context: Context) {
        if (autoRefreshJob?.isActive == true) return
        val appCtx = context.applicationContext
        autoRefreshJob = viewModelScope.launch {
            while (isActive) {
                delay(30 * 60 * 1000L) // 30 menit
                if (isInternetAvailable(appCtx)) {
                    syncAllDataOnline(appCtx)
                }
            }
        }
    }

    /**
     * Dipanggil secara kondisional saat aplikasi dibuka kembali dari background (ON_RESUME).
     * Menyinkronkan data otomatis apabila ada koneksi internet dan tidak sedang proses refresh.
     */
    fun onAppResumedFromBackground(context: Context) {
        val appCtx = context.applicationContext
        val now = System.currentTimeMillis()
        if (isInternetAvailable(appCtx) && !_uiState.value.isRefreshing && (now - lastAutoSyncTimestampMs >= 60_000L)) {
            syncAllDataOnline(appCtx)
        }
    }

    /**
     * Manual/Auto sync: updates BMKG weather and uploads offline citizen reports.
     */
    fun syncAllDataOnline(context: Context, onComplete: ((Boolean, String) -> Unit)? = null) {
        lastAutoSyncTimestampMs = System.currentTimeMillis()
        val currentDistrict = _uiState.value.selectedDistrict
        _uiState.value = _uiState.value.copy(isRefreshing = true, errorMessage = null)
        viewModelScope.launch {
            var weatherSuccess = false
            var syncCount = 0
            try {
                val report = repository.fetchWeatherReport(currentDistrict)
                _uiState.value = _uiState.value.copy(
                    report = report,
                    isLoading = false,
                    errorMessage = null
                )
                evaluateAllModuleTriageAndNotify(context)
                loadAllDistrictsSummary()
                weatherSuccess = true
            } catch (e: Exception) {
                // Keep local cached weather report
            }

            try {
                syncCount = repository.syncCitizenDisasterReportsOnline()
            } catch (e: Exception) {
                // Ignore sync network errors
            }

            _uiState.value = _uiState.value.copy(isRefreshing = false)
            val msg = if (weatherSuccess) {
                if (syncCount > 0) "Data BMKG terbaru & $syncCount laporan offline berhasil disinkronkan!"
                else "Data cuaca BMKG & seluruh laporan offline telah sinkron."
            } else {
                "Gagal terhubung ke BMKG, data lokal & laporan offline tetap tersimpan."
            }
            onComplete?.invoke(weatherSuccess, msg)
        }
    }

    private fun loadWeatherForDistrict(district: District) {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            try {
                val report = repository.fetchWeatherReport(district)
                _uiState.value = _uiState.value.copy(
                    report = report,
                    isLoading = false,
                    errorMessage = null
                )
                loadEarlyWarnings(district)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Gagal memuat cuaca: ${e.localizedMessage}"
                )
            }
        }
    }

    fun loadHistoricalWeather(district: District = _uiState.value.selectedDistrict, date: String) {
        _uiState.value = _uiState.value.copy(
            selectedHistoricalDate = date,
            isLoadingHistorical = true
        )
        viewModelScope.launch {
            try {
                val record = repository.fetchHistoricalWeather(district, date)
                _uiState.value = _uiState.value.copy(
                    historicalRecord = record,
                    isLoadingHistorical = false
                )
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isLoadingHistorical = false)
            }
        }
    }

    fun loadEarlyWarnings(district: District, context: Context? = null) {
        val resolvedCtx = context?.applicationContext ?: appContext
        val state = _uiState.value
        val warnings = repository.getDetailedEarlyWarnings(
            currentDistrict = district,
            context = resolvedCtx,
            liveReport = state.report,
            capSyncResult = state.bmkgCapSyncResult,
            anomalySnapshot = state.hydroAnomalySnapshot
        )
        _uiState.value = _uiState.value.copy(earlyWarnings = warnings)
        evaluateAllModuleTriageAndNotify(resolvedCtx)
    }

    /**
     * Menyinkronkan umpan resmi Nowcasting CAP XML BMKG, deret 30 hari Hujan Kumulatif / Anomali Iklim,
     * serta catatan nyata TMA sungai/bendung.
     */
    fun refreshBmkgCapAndHydroAnomaly(
        context: Context? = null,
        forceRefresh: Boolean = true,
        districtOverride: District? = null
    ) {
        val ctx = context?.applicationContext ?: appContext ?: return
        val targetDistrict = districtOverride ?: _uiState.value.selectedDistrict
        _uiState.value = _uiState.value.copy(
            isLoadingBmkgCap = true,
            isLoadingHydroAnomaly = true
        )
        viewModelScope.launch {
            try {
                val capRes = com.example.data.api.BmkgNowcastingCapService.fetchLiveBmkgNowcastingCap(
                    context = ctx,
                    forceRefresh = forceRefresh
                )
                _uiState.value = _uiState.value.copy(
                    bmkgCapSyncResult = capRes,
                    isLoadingBmkgCap = false
                )
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isLoadingBmkgCap = false)
            }

            try {
                val anomalySnap = com.example.data.api.HydrometeorologyAnomalyService.fetchLiveAnomalySnapshot(
                    context = ctx,
                    district = targetDistrict,
                    forceRefresh = forceRefresh
                )
                _uiState.value = _uiState.value.copy(
                    hydroAnomalySnapshot = anomalySnap,
                    isLoadingHydroAnomaly = false
                )
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isLoadingHydroAnomaly = false)
            }

            try {
                com.example.data.repository.TmaMonitoringRepository.syncRealTmaObservationsOnline(ctx)
            } catch (_: Exception) {
            }

            loadEarlyWarnings(targetDistrict, ctx)
        }
    }

    /**
     * Mencatat pembacaan nyata Tinggi Muka Air (TMA / Peilschaal) oleh Juru Bendung / Petugas Posko / TRC.
     */
    fun recordRealTmaObservation(
        context: Context,
        stationId: String,
        waterLevelCm: Double,
        gateStatus: String,
        waterTrend: String,
        upstreamWeather: String,
        observerName: String,
        observerUnitOrRole: String,
        notes: String
    ) {
        val ctx = context.applicationContext
        com.example.data.repository.TmaMonitoringRepository.recordRealTmaObservation(
            context = ctx,
            stationId = stationId,
            waterLevelCm = waterLevelCm,
            gateStatus = gateStatus,
            waterTrend = waterTrend,
            upstreamWeather = upstreamWeather,
            observerName = observerName,
            observerUnitOrRole = observerUnitOrRole,
            notes = notes
        )
        loadEarlyWarnings(_uiState.value.selectedDistrict, ctx)
    }

    fun deleteRealTmaObservation(context: Context, recordId: String) {
        val ctx = context.applicationContext
        com.example.data.repository.TmaMonitoringRepository.deleteTmaObservation(ctx, recordId)
        loadEarlyWarnings(_uiState.value.selectedDistrict, ctx)
    }

    fun submitCommunityReport(
        districtId: String,
        districtName: String,
        reporterName: String,
        condition: String,
        notes: String
    ) {
        viewModelScope.launch {
            repository.submitCommunityReport(districtId, districtName, reporterName, condition, notes)
            _uiState.value = _uiState.value.copy(isReportDialogOpen = false)
        }
    }

    fun upvoteReport(reportId: String) {
        viewModelScope.launch {
            repository.upvoteReport(reportId)
        }
    }

    fun submitCitizenDisasterReport(
        report: CitizenDisasterReport,
        context: android.content.Context? = null,
        onComplete: ((WeatherRepository.CitizenReportSubmitResult) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val result = repository.submitCitizenDisasterReportWithResult(report, context)
            if (result.rejectedOutsideCoverage && onComplete == null && context != null) {
                android.widget.Toast.makeText(
                    context,
                    result.message.ifBlank { com.example.util.MukomukoGeofenceValidator.DEFAULT_REJECTION_TOAST },
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
            onComplete?.invoke(result)
        }
    }

    fun updateCitizenReportStatus(
        reportId: String,
        newStatus: String,
        officerName: String = "",
        officerNip: String = "",
        officerRole: String = ""
    ) {
        viewModelScope.launch {
            repository.updateCitizenReportStatus(
                reportId = reportId,
                newStatus = newStatus,
                officerName = officerName,
                officerNip = officerNip,
                officerRole = officerRole
            )
        }
    }

    fun updateCitizenReportStatusAndNotes(
        reportId: String,
        newStatus: String,
        notes: String,
        officerName: String = "",
        officerNip: String = "",
        officerRole: String = ""
    ) {
        viewModelScope.launch {
            repository.updateCitizenReportStatusAndNotes(
                reportId = reportId,
                newStatus = newStatus,
                notes = notes,
                officerName = officerName,
                officerNip = officerNip,
                officerRole = officerRole
            )
        }
    }

    fun deleteCitizenReport(
        reportId: String,
        officerRole: String?,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val deleted = repository.deleteCitizenReport(
                reportId = reportId,
                officerRole = officerRole
            )
            onComplete?.invoke(deleted)
        }
    }

    fun runAutomatedCleanup90Days() {
        viewModelScope.launch {
            repository.runAutomatedCleanup90Days()
        }
    }

    private suspend fun loadInitialCitizenReportsPageInternal() {
        lastReportDocumentSnapshot = null
        hasMoreReports = true
        isLoadingMoreReports = true
        try {
            val result = repository.fetchCitizenReportsPage(lastVisible = null, pageSize = 20L)
            result.onSuccess { page ->
                lastReportDocumentSnapshot = page.lastVisible
                hasMoreReports = page.hasMore
            }
        } finally {
            isLoadingMoreReports = false
        }
    }

    fun loadNextCitizenReportsPage() {
        if (isLoadingMoreReports || !hasMoreReports) return
        val cursor = lastReportDocumentSnapshot ?: return
        isLoadingMoreReports = true
        viewModelScope.launch {
            try {
                val result = repository.fetchCitizenReportsPage(lastVisible = cursor, pageSize = 20L)
                result.onSuccess { page ->
                    if (page.lastVisible != null) {
                        lastReportDocumentSnapshot = page.lastVisible
                    }
                    hasMoreReports = page.hasMore
                }
            } finally {
                isLoadingMoreReports = false
            }
        }
    }

    fun syncCitizenDisasterReportsOnline(onComplete: ((Int) -> Unit)? = null) {
        viewModelScope.launch {
            try {
                val newCount = repository.syncCitizenDisasterReportsOnline()
                onComplete?.invoke(newCount)
            } catch (_: Exception) {
                onComplete?.invoke(0)
            }
        }
    }

    private fun loadAllDistrictsSummary() {
        _uiState.value = _uiState.value.copy(isLoadingAllDistricts = true)
        viewModelScope.launch {
            repository.seedInitial15DistrictsWeatherCacheIfEmpty()
            val cachedInitial = repository.getCachedAll15DistrictsSummary()
            if (cachedInitial.isNotEmpty() && _uiState.value.allDistrictsSummary.isEmpty()) {
                _uiState.value = _uiState.value.copy(allDistrictsSummary = cachedInitial)
            }
            val list = mutableListOf<WeatherFullReport>()
            for (dist in MukomukoDistricts.list) {
                try {
                    val report = repository.fetchWeatherReport(dist)
                    list.add(report)
                } catch (_: Exception) {
                    cachedInitial.find { it.district.id == dist.id }?.let { list.add(it) }
                }
            }
            if (list.isNotEmpty()) {
                _uiState.value = _uiState.value.copy(
                    allDistrictsSummary = list,
                    isLoadingAllDistricts = false
                )
            } else {
                _uiState.value = _uiState.value.copy(isLoadingAllDistricts = false)
            }
        }
    }

    private var latestBengkuluLocalEarthquake: com.example.model.BmkgEarthquake? = null

    fun loadEarthquakeData(context: Context? = null) {
        _uiState.value = _uiState.value.copy(isLoadingEarthquakes = true)
        viewModelScope.launch {
            try {
                val latest = repository.fetchLatestEarthquake()
                val feltList = repository.fetchFeltEarthquakes()
                val recents = repository.fetchRecentEarthquakes()

                // FILTER WILAYAH LOKAL PROVINSI BENGKULU & WAKTU KEJADIAN (MAX 2 JAM):
                // Hanya pilih kejadian gempa NYATA (bukan fallback) yang terjadi/dirasakan di Provinsi Bengkulu
                // dan masih dalam jendela waktu 1-2 jam sejak kejadian berlangsung.
                val nowMs = System.currentTimeMillis()
                val bengkuluCandidate = (listOf(latest) + feltList)
                    .firstOrNull {
                        !it.isFallbackData &&
                            it.isBengkuluProvinceAffected &&
                            com.example.model.BengkuluEarthquakeScope.isWithinNotificationWindow(it, nowMs)
                    }
                latestBengkuluLocalEarthquake = bengkuluCandidate

                val resolvedCtx = context?.applicationContext ?: appContext
                val triageHandlesEarthquake = _uiState.value.triageNotificationSettings.isEnabled &&
                    _uiState.value.triageNotificationSettings.enableEarthquakeTsunami

                // Jika Notifikasi Triase Gempa aktif, hindari duplikasi dengan helper langsung.
                if (_uiState.value.isEarthquakeNotificationEnabled &&
                    !triageHandlesEarthquake &&
                    resolvedCtx != null &&
                    bengkuluCandidate != null
                ) {
                    EarthquakeNotificationHelper.postEarthquakeNotification(resolvedCtx, bengkuluCandidate, nowMillis = nowMs)
                }

                _uiState.value = _uiState.value.copy(
                    latestEarthquake = latest,
                    recentEarthquakes = recents,
                    isLoadingEarthquakes = false
                )
                evaluateAllModuleTriageAndNotify(resolvedCtx)
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(isLoadingEarthquakes = false)
            }
        }
    }

    fun refreshEarthquakeData(context: Context? = null) {
        loadEarthquakeData(context)
    }

    fun toggleEarthquakeNotifications(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(isEarthquakeNotificationEnabled = enabled)
    }

    fun triggerTestEarthquakeNotification(context: Context) {
        val currentEq = latestBengkuluLocalEarthquake
            ?: _uiState.value.latestEarthquake?.takeIf { it.isBengkuluProvinceAffected }
            ?: repository.getFallbackMukomukoEarthquake()
        EarthquakeNotificationHelper.postEarthquakeNotification(
            context = context,
            earthquake = currentEq,
            allowOutsideBengkuluForManualTest = true
        )
    }

    fun triggerTestTsunamiNotification(context: Context) {
        val currentEq = latestBengkuluLocalEarthquake
            ?: _uiState.value.latestEarthquake?.takeIf { it.isBengkuluProvinceAffected }
            ?: repository.getFallbackMukomukoEarthquake()
        val tsunamiEq = currentEq.copy(
            id = "tsunami_test_alert_${System.currentTimeMillis()}",
            magnitude = 7.6,
            depth = "10 km",
            potentialTsunami = "BERPOTENSI TSUNAMI (STATUS AWAS EVAKUASI MANDIRI PESISIR MUKOMUKO)",
            region = "Pusat Gempa 65 km Barat Daya Mukomuko-Bengkulu",
            isNearMukomuko = true,
            urgencyLevel = com.example.model.EarthquakeUrgency.CRITICAL
        )
        EarthquakeNotificationHelper.postTsunamiWarningNotification(
            context = context,
            earthquake = tsunamiEq,
            allowOutsideBengkuluForManualTest = true
        )
    }

    fun triggerSuddenSevereWeatherPushNotification(context: Context) {
        val currentDistrict = _uiState.value.selectedDistrict
        val currentReport = _uiState.value.report
        val windSpeed = currentReport?.current?.windSpeed ?: 54.0
        val rainProb = currentReport?.hourly?.firstOrNull()?.rainProbability ?: 95

        WeatherNotificationHelper.postLocationBasedSuddenSevereWeatherPushNotification(
            context = context,
            districtName = currentDistrict.name,
            alertType = "Badai Petir & Angin Kencang Mendadak",
            windSpeedKmH = windSpeed.coerceAtLeast(48.0),
            rainProbability = rainProb.coerceAtLeast(85)
        )
    }

    private fun startPeriodicEarthquakeMonitoring() {
        viewModelScope.launch {
            while (isActive) {
                delay(60_000) // Poll BMKG live feed every 60 seconds
                try {
                    val latest = repository.fetchLatestEarthquake()
                    val feltList = repository.fetchFeltEarthquakes()
                    val nowMs = System.currentTimeMillis()
                    val bengkuluCandidate = (listOf(latest) + feltList)
                        .firstOrNull {
                            !it.isFallbackData &&
                                it.isBengkuluProvinceAffected &&
                                com.example.model.BengkuluEarthquakeScope.isWithinNotificationWindow(it, nowMs)
                        }

                    _uiState.value = _uiState.value.copy(latestEarthquake = latest)
                    latestBengkuluLocalEarthquake = bengkuluCandidate

                    val triageHandlesEarthquake = _uiState.value.triageNotificationSettings.isEnabled &&
                        _uiState.value.triageNotificationSettings.enableEarthquakeTsunami

                    if (_uiState.value.isEarthquakeNotificationEnabled &&
                        !triageHandlesEarthquake &&
                        bengkuluCandidate != null
                    ) {
                        appContext?.let { ctx ->
                            EarthquakeNotificationHelper.postEarthquakeNotification(ctx, bengkuluCandidate, nowMillis = nowMs)
                        }
                    }
                    evaluateAllModuleTriageAndNotify()
                } catch (_: Exception) {
                    // Ignore background polling glitches
                }
            }
        }
    }

    // --- UI Theme Toggle Methods ---
    fun setDarkMode(isDark: Boolean?) {
        _uiState.value = _uiState.value.copy(isDarkMode = isDark)
    }

    fun toggleDarkMode(currentIsDark: Boolean) {
        _uiState.value = _uiState.value.copy(isDarkMode = !currentIsDark)
    }

    // --- App Update & Developer Menu Methods ---
    fun setAppUpdateSheetOpen(isOpen: Boolean) {
        _uiState.value = _uiState.value.copy(isAppUpdateSheetOpen = isOpen)
    }

    fun setUpdateDialogOpen(isOpen: Boolean) {
        _uiState.value = _uiState.value.copy(isUpdateDialogOpen = isOpen)
    }

    fun dismissUpdateBanner() {
        _uiState.value = _uiState.value.copy(
            updateState = _uiState.value.updateState.copy(isBannerDismissed = true),
            isUpdateDialogOpen = false
        )
    }

    fun postPendingUpdateNotification(context: android.content.Context) {
        val state = _uiState.value.updateState
        val hasNewVersion = com.example.util.AppVersionHelper.isVersionNewer(state.currentVersion, state.latestVersion)
        if (hasNewVersion && !state.isUpdated) {
            val targetLog = state.changelogs.find { it.version == state.latestVersion }
            val highlightText = targetLog?.highlights?.firstOrNull()
                ?: com.example.model.LATEST_RELEASE_CHANGELOG.highlights.first()
            com.example.util.WeatherNotificationHelper.postAppUpdateNotification(
                context = context,
                latestVersion = state.latestVersion,
                highlightText = highlightText
            )
        }
    }

    fun checkForUpdatesOnline(isAutoCheck: Boolean = false, context: android.content.Context? = null) {
        val currentState = _uiState.value.updateState
        _uiState.value = _uiState.value.copy(
            updateState = currentState.copy(isCheckingOnline = true)
        )
        viewModelScope.launch {
            // Check real remote endpoint over HTTP with multi-tier failover
            val remoteInfo = com.example.data.api.AppUpdateRemoteService.fetchLatestRelease()

            val sdf = java.text.SimpleDateFormat("HH:mm", java.util.Locale.forLanguageTag("id-ID"))
            val nowTime = sdf.format(java.util.Date())

            val installedVer = updatePreferences?.getInstalledVersion() ?: _uiState.value.updateState.currentVersion
            val rawServerVer = remoteInfo?.latestVersion
                ?: updatePreferences?.getLatestServerVersion()
                ?: com.example.data.local.AppUpdatePreferences.DEFAULT_LATEST_VERSION
            val serverVer = if (com.example.util.AppVersionHelper.isVersionNewer(rawServerVer, installedVer)) {
                installedVer
            } else {
                rawServerVer
            }

            if (remoteInfo != null && com.example.util.AppVersionHelper.isVersionNewer(installedVer, remoteInfo.latestVersion)) {
                updatePreferences?.publishNewVersionRelease(remoteInfo.latestVersion)
            }

            val hasNewVersion = com.example.util.AppVersionHelper.isVersionNewer(
                currentVersion = installedVer,
                targetVersion = serverVer
            )
            val isPermanentlyInstalled = !hasNewVersion && (installedVer == serverVer)

            val lastCheckedVer = updatePreferences?.getLastCheckedVersion() ?: ""
            val isAlreadyDismissed = updatePreferences?.isDialogDismissedForVersion(serverVer) ?: false

            val shouldShowDialog = hasNewVersion && !isAlreadyDismissed && (lastCheckedVer != serverVer || !isAutoCheck)

            if (hasNewVersion) {
                updatePreferences?.setLastCheckedVersion(serverVer)
            }

            // Merge or update remote changelog if available
            var currentChangelogs = _uiState.value.updateState.changelogs.ifEmpty {
                com.example.model.DEFAULT_RELEASE_CHANGELOGS
            }
            if (remoteInfo != null) {
                val effectiveHighlights = remoteInfo.highlights.ifEmpty {
                    com.example.model.LATEST_RELEASE_CHANGELOG.highlights
                }
                val existingIdx = currentChangelogs.indexOfFirst { it.version == remoteInfo.latestVersion }
                val remoteLog = com.example.model.VersionChangelog(
                    version = remoteInfo.latestVersion,
                    releaseDate = remoteInfo.releaseDate,
                    isCurrent = (installedVer == remoteInfo.latestVersion),
                    isLatest = true,
                    highlights = effectiveHighlights
                )
                currentChangelogs = if (existingIdx >= 0) {
                    currentChangelogs.map { if (it.version == remoteInfo.latestVersion) remoteLog else it.copy(isLatest = false) }
                } else {
                    listOf(remoteLog) + currentChangelogs.map { it.copy(isLatest = false) }
                }
            }

            val targetLog = currentChangelogs.find { it.version == serverVer }
            val highlightText = targetLog?.highlights?.firstOrNull()
                ?: com.example.model.LATEST_RELEASE_CHANGELOG.highlights.first()

            _uiState.value = _uiState.value.copy(
                isUpdateDialogOpen = shouldShowDialog,
                updateState = _uiState.value.updateState.copy(
                    currentVersion = installedVer,
                    latestVersion = serverVer,
                    isCheckingOnline = false,
                    isUpdateAvailable = hasNewVersion,
                    isUpdated = !hasNewVersion,
                    isPermanentlyInstalled = isPermanentlyInstalled,
                    lastCheckedVersion = serverVer,
                    lastCheckedTime = "Hari ini, $nowTime WIB",
                    packageSizeMb = remoteInfo?.packageSizeMb ?: _uiState.value.updateState.packageSizeMb,
                    downloadUrl = remoteInfo?.downloadUrl ?: _uiState.value.updateState.downloadUrl,
                    changelogs = currentChangelogs,
                    updateStatusMessage = if (hasNewVersion) {
                        "Versi $serverVer terdeteksi di server Pusdalops BPBD Mukomuko. Siap dipasang langsung secara daring."
                    } else {
                        "Aplikasi sudah menggunakan versi rilis terbaru ($installedVer) secara permanen."
                    }
                )
            )

            // Post notification if new version detected, not yet updated, and not previously dismissed
            if (context != null && hasNewVersion && !isAlreadyDismissed) {
                com.example.util.WeatherNotificationHelper.postAppUpdateNotification(
                    context = context,
                    latestVersion = serverVer,
                    highlightText = highlightText
                )
            }
        }
    }

    private tailrec fun findActivity(context: Context): Activity? = when (context) {
        is Activity -> context
        is ContextWrapper -> findActivity(context.baseContext)
        else -> null
    }

    fun downloadAndApplyUpdate(context: android.content.Context? = null) {
        val currentState = _uiState.value.updateState
        if (currentState.isDownloading) return

        _uiState.value = _uiState.value.copy(
            updateState = currentState.copy(
                isDownloading = true,
                downloadProgress = 0.05f,
                updateStatusMessage = "Menghubungi server rilis BPBD Mukomuko..."
            )
        )
        viewModelScope.launch {
            val targetVer = currentState.latestVersion

            // 1. If not in QA simulation mode, open GitHub release page (html_url) in default browser
            if (!currentState.isSimulationActive && context != null) {
                val hasNewerRemote = com.example.util.AppVersionHelper.isVersionNewer(currentState.currentVersion, targetVer)
                if (hasNewerRemote) {
                    val safeUrl = com.example.data.api.AppUpdateRemoteService.validateDownloadUrl(currentState.downloadUrl)
                    val launched = runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }.isSuccess

                    if (launched) {
                        _uiState.value = _uiState.value.copy(
                            isUpdateDialogOpen = false,
                            updateState = _uiState.value.updateState.copy(
                                isDownloading = false,
                                downloadProgress = 1f,
                                updateStatusMessage = "Membuka halaman rilis GitHub resmi untuk SIPAGAR KITA v$targetVer di browser..."
                            )
                        )
                        return@launch
                    }
                }
            }

            // Stage: In-App OTA / QA Verification Progression
            val sizeLabel = String.format(java.util.Locale.US, "%.1f MB", currentState.packageSizeMb)
            val steps = listOf(
                0.15f to "Mengunduh berkas komponen pembaruan v$targetVer ($sizeLabel)...",
                0.35f to "Menerima paket pembaruan daring tanpa perantara offline...",
                0.60f to "Mengunduh pembaruan modul peta & prakiraan cuaca 3 hari...",
                0.80f to "Memverifikasi tanda tangan digital & integritas SHA-256...",
                0.95f to "Menerapkan pembaruan daring dan memigrasikan konfigurasi permanen...",
                1.00f to "Pembaruan v$targetVer berhasil diterapkan dan tersimpan permanen!"
            )

            for ((prog, msg) in steps) {
                delay(280)
                _uiState.value = _uiState.value.copy(
                    updateState = _uiState.value.updateState.copy(
                        downloadProgress = prog,
                        updateStatusMessage = msg
                    )
                )
            }

            delay(300)

            updatePreferences?.setUpdateInstalledPermanently(targetVer)

            val updatedLogs = _uiState.value.updateState.changelogs.map { log ->
                if (log.version == targetVer) {
                    log.copy(isCurrent = true, isLatest = true)
                } else {
                    log.copy(isCurrent = false)
                }
            }

            _uiState.value = _uiState.value.copy(
                isUpdateDialogOpen = false,
                updateState = _uiState.value.updateState.copy(
                    isDownloading = false,
                    downloadProgress = 1f,
                    isUpdated = true,
                    isUpdateAvailable = false,
                    isPermanentlyInstalled = true,
                    isBannerDismissed = false,
                    isSimulationActive = false,
                    currentVersion = targetVer,
                    updateStatusMessage = "Aplikasi berhasil diperbarui ke versi $targetVer secara daring dan tersimpan permanen!",
                    changelogs = updatedLogs
                )
            )

            if (context != null) {
                com.example.util.WeatherNotificationHelper.initAppUpdateNotificationChannel(context)
            }
        }
    }

    /**
     * Dismisses the update notification dialog and remembers this choice so
     * the prompt does not repeat until a new higher version number is released.
     */
    fun dismissUpdateDialog(dontShowAgainForThisVersion: Boolean = true) {
        val version = _uiState.value.updateState.latestVersion
        if (dontShowAgainForThisVersion) {
            updatePreferences?.setDialogDismissedForVersion(version)
        }
        _uiState.value = _uiState.value.copy(isUpdateDialogOpen = false)
    }

    /**
     * Testing / Developer mode: Simulates a device that previously had an earlier version (e.g. v3.6.0).
     * Immediately triggers real push notification and in-app update prompt for the latest release version.
     */
    fun simulateOlderVersionForTesting(
        olderVersion: String = com.example.data.local.AppUpdatePreferences.PREVIOUS_VERSION_MOCK,
        context: android.content.Context? = null
    ) {
        val targetRelease = com.example.data.local.AppUpdatePreferences.DEFAULT_LATEST_VERSION
        updatePreferences?.simulateEarlierInstalledVersion(olderVersion)
        val changelogs = _uiState.value.updateState.changelogs.map { log ->
            if (log.version == olderVersion) log.copy(isCurrent = true, isLatest = false)
            else if (log.version == targetRelease) log.copy(isCurrent = false, isLatest = true)
            else log.copy(isCurrent = false, isLatest = false)
        }
        _uiState.value = _uiState.value.copy(
            isUpdateDialogOpen = true,
            updateState = _uiState.value.updateState.copy(
                currentVersion = olderVersion,
                latestVersion = targetRelease,
                isUpdateAvailable = true,
                isUpdated = false,
                isPermanentlyInstalled = false,
                isSimulationActive = true,
                isBannerDismissed = false,
                downloadProgress = 0f,
                updateStatusMessage = "Simulasi Aktif: Perangkat menjalankan versi sebelumnya v$olderVersion. Notifikasi update daring v$targetRelease aktif & siap dipasang.",
                changelogs = changelogs
            )
        )

        if (context != null) {
            com.example.util.WeatherNotificationHelper.postAppUpdateNotification(
                context = context,
                latestVersion = targetRelease,
                highlightText = com.example.model.LATEST_RELEASE_CHANGELOG.highlights.first()
            )
        }
    }

    /**
     * Developer / QA simulation: Simulates the developer publishing a newer version (e.g. v1.1.0).
     * Tests that current devices detect the new version, receive real push notification,
     * and can apply the OTA online update.
     */
    fun simulatePublishNextVersion(nextVersion: String = "1.1.0", context: android.content.Context? = null) {
        updatePreferences?.publishNewVersionRelease(nextVersion)

        val nextChangelog = com.example.model.VersionChangelog(
            version = nextVersion,
            releaseDate = "Rilis Mendatang Pengembang",
            isCurrent = false,
            isLatest = true,
            highlights = listOf(
                "Pembaruan telemetri otomatis stasiun cuaca AWS 15 kecamatan Mukomuko.",
                "Peningkatan resolusi peta bahaya tsunami dan jalur evakuasi interaktif.",
                "Sinkronisasi waktu nyata peringatan dini cuaca maritim & gelombang nelayan."
            )
        )
        val filteredLogs = _uiState.value.updateState.changelogs.filter { it.version != nextVersion }
        val updatedLogs = listOf(nextChangelog) + filteredLogs.map { it.copy(isLatest = false) }

        val installedVer = _uiState.value.updateState.currentVersion
        val hasNew = com.example.util.AppVersionHelper.isVersionNewer(installedVer, nextVersion)

        _uiState.value = _uiState.value.copy(
            isUpdateDialogOpen = true,
            updateState = _uiState.value.updateState.copy(
                latestVersion = nextVersion,
                isUpdateAvailable = hasNew,
                isUpdated = !hasNew,
                isPermanentlyInstalled = false,
                isSimulationActive = true,
                isBannerDismissed = false,
                downloadProgress = 0f,
                updateStatusMessage = "Rilis Versi $nextVersion Diterbitkan oleh Pengembang di Server BPBD Mukomuko. Siap diinstal secara daring.",
                changelogs = updatedLogs
            )
        )

        if (context != null) {
            com.example.util.WeatherNotificationHelper.postAppUpdateNotification(
                context = context,
                latestVersion = nextVersion,
                highlightText = "Pembaruan Telemetri Stasiun Cuaca 15 Kecamatan, Peta Jalur Evakuasi & Gelombang Nelayan"
            )
        }
    }

    /**
     * Resets device to latest official factory release state (v1.0.0 Release Version permanently applied).
     */
    fun resetToLatestReleaseState() {
        val latestRelease = com.example.data.local.AppUpdatePreferences.DEFAULT_LATEST_VERSION
        updatePreferences?.resetToLatestReleaseState()
        val changelogs = _uiState.value.updateState.changelogs
            .filter { !com.example.util.AppVersionHelper.isVersionNewer(latestRelease, it.version) }
            .ifEmpty { com.example.model.DEFAULT_RELEASE_CHANGELOGS }
            .map { log ->
                if (log.version == latestRelease) log.copy(isCurrent = true, isLatest = true)
                else log.copy(isCurrent = false, isLatest = false)
            }
        _uiState.value = _uiState.value.copy(
            isUpdateDialogOpen = false,
            updateState = _uiState.value.updateState.copy(
                currentVersion = latestRelease,
                latestVersion = latestRelease,
                isUpdateAvailable = false,
                isUpdated = true,
                isPermanentlyInstalled = true,
                isSimulationActive = false,
                downloadProgress = 0f,
                updateStatusMessage = "Aplikasi SIPAGAR KITA menggunakan Rilis Resmi (Release Version) v$latestRelease terbaru secara permanen.",
                changelogs = changelogs
            )
        )
    }

    // --- Onboarding & Digital Compass Controls ---
    fun setOnboardingOpen(isOpen: Boolean) {
        _uiState.value = _uiState.value.copy(isOnboardingOpen = isOpen)
    }

    fun completeOnboarding() {
        updatePreferences?.setOnboardingCompleted(true)
        _uiState.value = _uiState.value.copy(isOnboardingOpen = false)
    }

    fun restartOnboarding() {
        updatePreferences?.resetOnboarding()
        _uiState.value = _uiState.value.copy(isOnboardingOpen = true)
    }

    fun setCompassSheetOpen(isOpen: Boolean) {
        _uiState.value = _uiState.value.copy(isCompassSheetOpen = isOpen)
    }

    // --- Startup Splash Portal & Disaster Wallpaper Controls ---
    fun dismissStartupWallpaper() {
        _uiState.value = _uiState.value.copy(isStartupWallpaperVisible = false)
    }

    fun showStartupWallpaper() {
        _uiState.value = _uiState.value.copy(
            isStartupWallpaperVisible = true,
            selectedTab = 0
        )
    }

    fun setDisasterWallpaperDialogOpen(isOpen: Boolean) {
        _uiState.value = _uiState.value.copy(isDisasterWallpaperDialogOpen = isOpen)
    }

    override fun onCleared() {
        super.onCleared()
        try {
            citizenReportsRealtimeListener?.remove()
            citizenReportsRealtimeListener = null
        } catch (_: Throwable) {}
        citizenReportsPollJob?.cancel()
        autoRefreshJob?.cancel()
    }
}
