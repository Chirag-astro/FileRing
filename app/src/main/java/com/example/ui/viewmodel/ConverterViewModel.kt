package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.core.detect.FileSignatureDetector
import com.example.core.model.ConversionResult
import com.example.core.model.DetectedFile
import com.example.core.model.FileFormat
import com.example.data.local.ConversionRecord
import com.example.data.local.ConverterSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface WheelUiState {
    data object Idle : WheelUiState
    data object Inspecting : WheelUiState
    data class Ready(
        val file: DetectedFile,
        val hoveredIndex: Int? = null
    ) : WheelUiState
    data class Converting(
        val file: DetectedFile,
        val target: FileFormat
    ) : WheelUiState
    data class Completed(
        val file: DetectedFile,
        val result: ConversionResult
    ) : WheelUiState
    data class Error(
        val message: String,
        val file: DetectedFile? = null
    ) : WheelUiState
}

class ConverterViewModel(
    application: Application,
    private val container: AppContainer
) : AndroidViewModel(application) {

    private val _wheelState = MutableStateFlow<WheelUiState>(WheelUiState.Idle)
    val wheelState: StateFlow<WheelUiState> = _wheelState.asStateFlow()

    val recentRecords: StateFlow<List<ConversionRecord>> =
        container.conversionRepository.recentRecords
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    val settings: StateFlow<ConverterSettings> = container.preferencesRepository.settings

    val haptics = container.haptics

    fun inspectUri(uri: Uri) {
        viewModelScope.launch {
            _wheelState.value = WheelUiState.Inspecting
            runCatching {
                FileSignatureDetector.inspectUri(getApplication(), uri)
            }.onSuccess { detected ->
                if (detected.targets.isEmpty()) {
                    _wheelState.value = WheelUiState.Error("No local conversions for this file", detected)
                } else {
                    _wheelState.value = WheelUiState.Ready(detected, hoveredIndex = null)
                }
            }.onFailure { err ->
                _wheelState.value = WheelUiState.Error(
                    err.message ?: "Unable to read this file"
                )
            }
        }
    }

    fun updateHoveredSlice(index: Int?) {
        val current = _wheelState.value
        if (current is WheelUiState.Ready && current.hoveredIndex != index) {
            _wheelState.value = current.copy(hoveredIndex = index)
        }
    }

    fun convertToTarget(target: FileFormat) {
        val current = _wheelState.value
        val source = when (current) {
            is WheelUiState.Ready -> current.file
            is WheelUiState.Completed -> current.file
            is WheelUiState.Error -> current.file
            else -> null
        } ?: return

        viewModelScope.launch {
            _wheelState.value = WheelUiState.Converting(source, target)
            val quality = settings.value.lossyQuality
            runCatching {
                container.fileConverter.convert(source, target, quality)
            }.onSuccess { result ->
                container.conversionRepository.saveRecord(
                    ConversionRecord(
                        sourceName = result.sourceName,
                        sourceFormat = result.sourceFormat.shortLabel,
                        targetFormat = result.targetFormat.shortLabel,
                        outputPath = result.outputFile.absolutePath,
                        outputPathsJoined = result.outputFiles.joinToString("\n") { it.absolutePath },
                        pageCount = result.pageCount,
                        outputMime = result.targetFormat.mimeType,
                        sourceSizeBytes = result.sourceSizeBytes,
                        outputSizeBytes = result.outputSizeBytes,
                        magicHex = result.magicHex,
                        durationMs = result.durationMs
                    )
                )
                _wheelState.value = WheelUiState.Completed(source, result)
            }.onFailure { err ->
                _wheelState.value = WheelUiState.Error(
                    err.message ?: "Conversion failed",
                    source
                )
            }
        }
    }

    fun resetToReady() {
        val current = _wheelState.value
        val file = when (current) {
            is WheelUiState.Completed -> current.file
            is WheelUiState.Error -> current.file
            else -> null
        }
        _wheelState.value = if (file != null) WheelUiState.Ready(file, null) else WheelUiState.Idle
    }

    fun dismissWheel() {
        _wheelState.value = WheelUiState.Idle
    }

    fun deleteRecord(record: ConversionRecord) {
        viewModelScope.launch { container.conversionRepository.deleteRecord(record) }
    }

    fun clearHistory() {
        val snapshot = recentRecords.value
        viewModelScope.launch { container.conversionRepository.clearAll(snapshot) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        container.preferencesRepository.setHapticsEnabled(enabled)
    }

    fun setLossyQuality(quality: Int) {
        container.preferencesRepository.setLossyQuality(quality)
    }

    class Factory(
        private val application: Application,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ConverterViewModel(application, container) as T
        }
    }
}
