package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.api.GeomimoResponse
import com.example.data.api.GeomimoService
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Representasi state UI untuk modul Prediksi AI GEOMIMO BRIN.
 */
sealed interface GeomimoUiState {
    data object Idle : GeomimoUiState
    data object Loading : GeomimoUiState
    data class Success(val data: GeomimoResponse) : GeomimoUiState
    data class Error(val message: String) : GeomimoUiState
}

/**
 * ViewModel Abstraksi untuk fitur Prediksi AI (GEOMIMO BRIN) pada modul Monitoring Karhutla.
 * Memisahkan pengambilan data (Simulasi vs API BRIN) sepenuhnya dari kode UI Jetpack Compose.
 */
class GeomimoViewModel(
    private val geomimoService: GeomimoService = GeomimoService()
) : ViewModel() {

    private val _isAiPredictionActive = MutableStateFlow(false)
    val isAiPredictionActive: StateFlow<Boolean> = _isAiPredictionActive.asStateFlow()

    private val _uiState = MutableStateFlow<GeomimoUiState>(GeomimoUiState.Idle)
    val uiState: StateFlow<GeomimoUiState> = _uiState.asStateFlow()

    private var activeFetchJob: Job? = null

    fun setAiPredictionEnabled(enabled: Boolean) {
        if (!enabled) {
            activeFetchJob?.cancel()
            activeFetchJob = null
            _isAiPredictionActive.value = false
            _uiState.value = GeomimoUiState.Idle
            return
        }

        _isAiPredictionActive.value = true
        loadGeomimoPrediction()
    }

    fun loadGeomimoPrediction() {
        activeFetchJob?.cancel()
        activeFetchJob = viewModelScope.launch {
            _uiState.value = GeomimoUiState.Loading
            runCatching {
                geomimoService.fetchGeomimoData()
            }.onSuccess { response ->
                if (_isAiPredictionActive.value) {
                    _uiState.value = GeomimoUiState.Success(response)
                }
            }.onFailure { error ->
                if (_isAiPredictionActive.value) {
                    _uiState.value = GeomimoUiState.Error(
                        error.message ?: "Gagal memuat data prediksi AI GEOMIMO BRIN."
                    )
                }
            }
        }
    }
}
