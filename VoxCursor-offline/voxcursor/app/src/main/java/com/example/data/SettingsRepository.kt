package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AudioSourceMode
import com.example.domain.CursorSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "vox_cursor_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val AUDIO_SOURCE = stringPreferencesKey("audio_source")
        val MOVE_STEP_DP = floatPreferencesKey("move_step_dp")
        val SWIPE_DISTANCE_DP = floatPreferencesKey("swipe_distance_dp")
        val SWIPE_DURATION_MS = longPreferencesKey("swipe_duration_ms")
        val CURSOR_SIZE_DP = floatPreferencesKey("cursor_size_dp")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
    }

    val settingsFlow: Flow<CursorSettings> = context.dataStore.data.map { prefs ->
        val sourceName = prefs[Keys.AUDIO_SOURCE] ?: AudioSourceMode.MICROPHONE.name
        val audioSource = runCatching { AudioSourceMode.valueOf(sourceName) }
            .getOrDefault(AudioSourceMode.MICROPHONE)

        CursorSettings(
            audioSource = audioSource,
            moveStepDp = prefs[Keys.MOVE_STEP_DP] ?: 44f,
            swipeDistanceDp = prefs[Keys.SWIPE_DISTANCE_DP] ?: 220f,
            swipeDurationMs = prefs[Keys.SWIPE_DURATION_MS] ?: 320L,
            cursorSizeDp = prefs[Keys.CURSOR_SIZE_DP] ?: 36f,
            darkThemePreferred = prefs[Keys.DARK_THEME] ?: true
        )
    }

    suspend fun updateAudioSource(mode: AudioSourceMode) {
        context.dataStore.edit { it[Keys.AUDIO_SOURCE] = mode.name }
    }

    suspend fun updateMoveStepDp(value: Float) {
        context.dataStore.edit { it[Keys.MOVE_STEP_DP] = value.coerceIn(16f, 140f) }
    }

    suspend fun updateSwipeDistanceDp(value: Float) {
        context.dataStore.edit { it[Keys.SWIPE_DISTANCE_DP] = value.coerceIn(100f, 450f) }
    }

    suspend fun updateSwipeDurationMs(value: Long) {
        context.dataStore.edit { it[Keys.SWIPE_DURATION_MS] = value.coerceIn(120L, 900L) }
    }

    suspend fun updateCursorSizeDp(value: Float) {
        context.dataStore.edit { it[Keys.CURSOR_SIZE_DP] = value.coerceIn(24f, 64f) }
    }

    suspend fun updateDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }
}
