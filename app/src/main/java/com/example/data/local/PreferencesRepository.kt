package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ConverterSettings(
    val hapticsEnabled: Boolean = true,
    val lossyQuality: Int = 88
)

class PreferencesRepository(context: Context) {
    private val prefs = context.getSharedPreferences("filering_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(
        ConverterSettings(
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
            lossyQuality = prefs.getInt(KEY_QUALITY, 88).coerceIn(40, 100)
        )
    )
    val settings: StateFlow<ConverterSettings> = _settings.asStateFlow()

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()
        _settings.value = _settings.value.copy(hapticsEnabled = enabled)
    }

    fun setLossyQuality(quality: Int) {
        val clamped = quality.coerceIn(40, 100)
        prefs.edit().putInt(KEY_QUALITY, clamped).apply()
        _settings.value = _settings.value.copy(lossyQuality = clamped)
    }

    companion object {
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_QUALITY = "lossy_quality"
    }
}
