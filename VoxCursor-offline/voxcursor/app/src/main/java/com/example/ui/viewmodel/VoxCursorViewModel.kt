package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.accessibility.VoxCursorAccessibilityService
import com.example.audio.TtsCommandSpeaker
import com.example.audio.VoiceListenService
import com.example.audio.VoskModelManager
import com.example.data.CursorEngineBus
import com.example.data.SettingsRepository
import com.example.domain.AudioSourceMode
import com.example.domain.CursorAction
import com.example.domain.CursorCommand
import com.example.domain.VoiceCommandParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class VoxCursorViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val settingsRepository = SettingsRepository(appContext)
    private val ttsSpeaker = TtsCommandSpeaker(appContext)

    val settings = CursorEngineBus.settings
    val cursorPosition = CursorEngineBus.cursorPosition
    val isAccessibilityConnected = CursorEngineBus.isAccessibilityConnected
    val isListening = CursorEngineBus.isListening
    val isDeviceAudioCapturing = CursorEngineBus.isDeviceAudioCapturing
    val audioRmsLevel = CursorEngineBus.audioRmsLevel
    val livePartialTranscript = CursorEngineBus.livePartialTranscript
    val lastExecutedSummary = CursorEngineBus.lastExecutedSummary
    val commandLogs = CursorEngineBus.commandLogs
    val gestureEvent = CursorEngineBus.gestureEvent
    val statusMessage = CursorEngineBus.statusMessage
    val isTtsReady = ttsSpeaker.isReady
    val modelState = VoskModelManager.state

    private val _isAccessibilitySettingEnabled = MutableStateFlow(
        VoxCursorAccessibilityService.isServiceEnabled(appContext)
    )
    val isAccessibilitySettingEnabled: StateFlow<Boolean> =
        _isAccessibilitySettingEnabled.asStateFlow()

    init {
        VoskModelManager.refresh(appContext)
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { loaded ->
                CursorEngineBus.updateSettings(loaded)
            }
        }
    }

    fun refreshAccessibilityStatus() {
        _isAccessibilitySettingEnabled.value =
            VoxCursorAccessibilityService.isServiceEnabled(appContext)
    }

    // region voice model

    fun downloadModel() {
        viewModelScope.launch { VoskModelManager.download(appContext) }
    }

    fun importModel(uri: Uri) {
        viewModelScope.launch { VoskModelManager.importFromUri(appContext, uri) }
    }

    // endregion

    // region listening

    fun setAudioSource(mode: AudioSourceMode) {
        if (settings.value.audioSource == mode) return
        stopAllAudioListeners()
        viewModelScope.launch {
            settingsRepository.updateAudioSource(mode)
        }
        CursorEngineBus.setStatusMessage(null)
    }

    fun toggleMicListening() {
        if (isListening.value) {
            stopAllAudioListeners()
        } else {
            ContextCompat.startForegroundService(
                appContext,
                VoiceListenService.createMicStartIntent(appContext)
            )
        }
    }

    fun startDeviceAudioCapture(resultCode: Int, data: Intent) {
        ContextCompat.startForegroundService(
            appContext,
            VoiceListenService.createDeviceStartIntent(appContext, resultCode, data)
        )
    }

    fun stopAllAudioListeners() {
        if (isListening.value || isDeviceAudioCapturing.value) {
            appContext.startService(VoiceListenService.createStopIntent(appContext))
        }
    }

    // endregion

    fun triggerDirectAction(action: CursorAction) {
        viewModelScope.launch {
            CursorEngineBus.executeCommands(
                commands = listOf(CursorCommand(action = action, rawPhrase = action.label)),
                rawPhrase = action.label,
                audioSource = settings.value.audioSource,
                engineTag = "Manual Control"
            )
        }
    }

    fun runPhraseCommand(phrase: String) {
        val trimmed = phrase.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            when (val parsed = VoiceCommandParser.parse(trimmed, isPartial = false)) {
                is VoiceCommandParser.ParseResult.Matched -> {
                    CursorEngineBus.executeCommands(
                        commands = parsed.commands,
                        rawPhrase = trimmed,
                        audioSource = settings.value.audioSource,
                        engineTag = "Typed Phrase"
                    )
                }
                else -> CursorEngineBus.recordUnmatchedPhrase(
                    trimmed,
                    settings.value.audioSource,
                    "Typed Phrase"
                )
            }
        }
    }

    fun speakViaTtsForTesting(phrase: String) {
        if (phrase.isBlank()) return
        ttsSpeaker.speak(phrase)
    }

    fun moveCursorNormalized(normX: Float, normY: Float) {
        CursorEngineBus.moveCursorNormalized(normX, normY)
    }

    fun dismissStatusMessage() {
        CursorEngineBus.setStatusMessage(null)
    }

    fun clearLogs() {
        CursorEngineBus.clearLogs()
    }

    fun updateMoveStepDp(value: Float) {
        viewModelScope.launch { settingsRepository.updateMoveStepDp(value) }
    }

    fun updateSwipeDistanceDp(value: Float) {
        viewModelScope.launch { settingsRepository.updateSwipeDistanceDp(value) }
    }

    fun updateSwipeDurationMs(value: Long) {
        viewModelScope.launch { settingsRepository.updateSwipeDurationMs(value) }
    }

    fun updateCursorSizeDp(value: Float) {
        viewModelScope.launch { settingsRepository.updateCursorSizeDp(value) }
    }

    fun updateDarkTheme(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateDarkTheme(enabled) }
    }

    override fun onCleared() {
        // Listening lives in a foreground service on purpose, so it keeps running when the
        // app screen is closed. Only the in-app test speaker is released here.
        ttsSpeaker.shutdown()
        super.onCleared()
    }
}
