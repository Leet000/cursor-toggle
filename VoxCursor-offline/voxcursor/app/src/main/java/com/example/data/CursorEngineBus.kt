package com.example.data

import com.example.domain.AudioSourceMode
import com.example.domain.CommandLogEntry
import com.example.domain.CursorAction
import com.example.domain.CursorCommand
import com.example.domain.CursorPosition
import com.example.domain.CursorSettings
import com.example.domain.GestureVisualEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

interface AccessibilityGestureDispatcher {
    fun updateOverlayCursor(xPx: Float, yPx: Float, sizeDp: Float, isListening: Boolean)
    fun showOverlayTapPulse(xPx: Float, yPx: Float, isDouble: Boolean)
    fun showOverlaySwipeTrail(startX: Float, startY: Float, endX: Float, endY: Float)
    fun dispatchTap(xPx: Float, yPx: Float)
    fun dispatchDoubleTap(xPx: Float, yPx: Float)
    fun dispatchLongPress(xPx: Float, yPx: Float)
    fun dispatchSwipe(startX: Float, startY: Float, endX: Float, endY: Float, durationMs: Long)
    fun performSystemBack()
    fun performSystemHome()
}

/**
 * Shared real-time coordinator connecting Voice Engines, Accessibility Service, and Compose UI.
 */
object CursorEngineBus {

    private val idCounter = AtomicLong(1L)
    private var dispatcher: AccessibilityGestureDispatcher? = null

    private val _settings = MutableStateFlow(CursorSettings())
    val settings: StateFlow<CursorSettings> = _settings.asStateFlow()

    private val _cursorPosition = MutableStateFlow(CursorPosition())
    val cursorPosition: StateFlow<CursorPosition> = _cursorPosition.asStateFlow()

    private val _isAccessibilityConnected = MutableStateFlow(false)
    val isAccessibilityConnected: StateFlow<Boolean> = _isAccessibilityConnected.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isDeviceAudioCapturing = MutableStateFlow(false)
    val isDeviceAudioCapturing: StateFlow<Boolean> = _isDeviceAudioCapturing.asStateFlow()

    private val _audioRmsLevel = MutableStateFlow(0f)
    val audioRmsLevel: StateFlow<Float> = _audioRmsLevel.asStateFlow()

    private val _livePartialTranscript = MutableStateFlow("")
    val livePartialTranscript: StateFlow<String> = _livePartialTranscript.asStateFlow()

    private val _lastExecutedSummary = MutableStateFlow("Ready for voice commands")
    val lastExecutedSummary: StateFlow<String> = _lastExecutedSummary.asStateFlow()

    private val _commandLogs = MutableStateFlow<List<CommandLogEntry>>(emptyList())
    val commandLogs: StateFlow<List<CommandLogEntry>> = _commandLogs.asStateFlow()

    private val _gestureEvent = MutableStateFlow<GestureVisualEvent?>(null)
    val gestureEvent: StateFlow<GestureVisualEvent?> = _gestureEvent.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private var screenDensity: Float = 3f

    fun attachAccessibilityDispatcher(
        gestureDispatcher: AccessibilityGestureDispatcher,
        widthPx: Float,
        heightPx: Float,
        density: Float
    ) {
        dispatcher = gestureDispatcher
        screenDensity = density.coerceAtLeast(1f)
        _isAccessibilityConnected.value = true
        updateScreenBounds(widthPx, heightPx, density)
        val pos = _cursorPosition.value
        gestureDispatcher.updateOverlayCursor(
            xPx = pos.xPx,
            yPx = pos.yPx,
            sizeDp = _settings.value.cursorSizeDp,
            isListening = _isListening.value || _isDeviceAudioCapturing.value
        )
    }

    fun detachAccessibilityDispatcher() {
        dispatcher = null
        _isAccessibilityConnected.value = false
    }

    fun updateScreenBounds(widthPx: Float, heightPx: Float, density: Float) {
        if (widthPx <= 0f || heightPx <= 0f) return
        screenDensity = density.coerceAtLeast(1f)
        _cursorPosition.update { current ->
            val wasDefault = current.screenWidthPx == 1080f && current.screenHeightPx == 2200f &&
                current.xPx == 540f && current.yPx == 960f
            if (wasDefault) {
                CursorPosition(
                    xPx = widthPx * 0.5f,
                    yPx = heightPx * 0.5f,
                    screenWidthPx = widthPx,
                    screenHeightPx = heightPx
                )
            } else {
                current.copy(
                    xPx = (current.normalizedX * widthPx).coerceIn(12f, widthPx - 12f),
                    yPx = (current.normalizedY * heightPx).coerceIn(12f, heightPx - 12f),
                    screenWidthPx = widthPx,
                    screenHeightPx = heightPx
                )
            }
        }
    }

    fun updateSettings(newSettings: CursorSettings) {
        _settings.value = newSettings
        val pos = _cursorPosition.value
        dispatcher?.updateOverlayCursor(
            xPx = pos.xPx,
            yPx = pos.yPx,
            sizeDp = newSettings.cursorSizeDp,
            isListening = _isListening.value || _isDeviceAudioCapturing.value
        )
    }

    fun setListening(active: Boolean) {
        _isListening.value = active
        if (!active) {
            _audioRmsLevel.value = 0f
            _livePartialTranscript.value = ""
        }
        val pos = _cursorPosition.value
        dispatcher?.updateOverlayCursor(
            xPx = pos.xPx,
            yPx = pos.yPx,
            sizeDp = _settings.value.cursorSizeDp,
            isListening = active || _isDeviceAudioCapturing.value
        )
    }

    fun setDeviceAudioCapturing(active: Boolean) {
        _isDeviceAudioCapturing.value = active
        if (!active) {
            _audioRmsLevel.value = 0f
        }
        val pos = _cursorPosition.value
        dispatcher?.updateOverlayCursor(
            xPx = pos.xPx,
            yPx = pos.yPx,
            sizeDp = _settings.value.cursorSizeDp,
            isListening = _isListening.value || active
        )
    }

    fun updateAudioRms(level: Float) {
        _audioRmsLevel.value = level.coerceIn(0f, 1f)
    }

    fun updatePartialTranscript(text: String) {
        _livePartialTranscript.value = text
    }

    fun setStatusMessage(message: String?) {
        _statusMessage.value = message
    }

    fun moveCursorNormalized(normX: Float, normY: Float) {
        _cursorPosition.update { pos ->
            val nx = (normX.coerceIn(0.02f, 0.98f)) * pos.screenWidthPx
            val ny = (normY.coerceIn(0.02f, 0.98f)) * pos.screenHeightPx
            pos.copy(xPx = nx, yPx = ny)
        }
        val pos = _cursorPosition.value
        dispatcher?.updateOverlayCursor(
            xPx = pos.xPx,
            yPx = pos.yPx,
            sizeDp = _settings.value.cursorSizeDp,
            isListening = _isListening.value || _isDeviceAudioCapturing.value
        )
    }

    suspend fun executeCommands(
        commands: List<CursorCommand>,
        rawPhrase: String,
        audioSource: AudioSourceMode,
        engineTag: String
    ) {
        if (commands.isEmpty()) return
        val summaryParts = mutableListOf<String>()

        for (command in commands) {
            val repeats = command.repeat.coerceIn(1, 5)
            repeat(repeats) {
                executeSingle(command)
                if (repeats > 1) delay(120L)
            }
            val repeatSuffix = if (repeats > 1) " x$repeats" else ""
            summaryParts.add("${command.action.label}$repeatSuffix")
            if (commands.size > 1) delay(180L)
        }

        val summary = summaryParts.joinToString(" -> ")
        _lastExecutedSummary.value = summary
        recordLog(
            phrase = rawPhrase.ifBlank { summary },
            actionsSummary = summary,
            audioSource = audioSource,
            engineTag = engineTag,
            succeeded = true
        )
    }

    fun recordUnmatchedPhrase(phrase: String, audioSource: AudioSourceMode, engineTag: String) {
        if (phrase.isBlank()) return
        recordLog(
            phrase = phrase,
            actionsSummary = "Unrecognized",
            audioSource = audioSource,
            engineTag = engineTag,
            succeeded = false
        )
    }

    fun clearLogs() {
        _commandLogs.value = emptyList()
    }

    private fun executeSingle(command: CursorCommand) {
        val currentSettings = _settings.value
        val stepPx = currentSettings.moveStepDp * screenDensity * command.multiplier.coerceIn(0.4f, 3f)
        val swipePx = currentSettings.swipeDistanceDp * screenDensity
        val marginPx = 24f

        when (command.action) {
            CursorAction.MOVE_LEFT -> {
                shiftCursor(-stepPx, 0f, marginPx)
                _gestureEvent.value = GestureVisualEvent.Move(idCounter.incrementAndGet(), command.action)
            }
            CursorAction.MOVE_RIGHT -> {
                shiftCursor(stepPx, 0f, marginPx)
                _gestureEvent.value = GestureVisualEvent.Move(idCounter.incrementAndGet(), command.action)
            }
            CursorAction.MOVE_UP -> {
                shiftCursor(0f, -stepPx, marginPx)
                _gestureEvent.value = GestureVisualEvent.Move(idCounter.incrementAndGet(), command.action)
            }
            CursorAction.MOVE_DOWN -> {
                shiftCursor(0f, stepPx, marginPx)
                _gestureEvent.value = GestureVisualEvent.Move(idCounter.incrementAndGet(), command.action)
            }
            CursorAction.CENTER -> {
                _cursorPosition.update { pos ->
                    pos.copy(xPx = pos.screenWidthPx * 0.5f, yPx = pos.screenHeightPx * 0.5f)
                }
                syncOverlay()
                _gestureEvent.value = GestureVisualEvent.Move(idCounter.incrementAndGet(), command.action)
            }
            CursorAction.TAP -> {
                val pos = _cursorPosition.value
                dispatcher?.showOverlayTapPulse(pos.xPx, pos.yPx, isDouble = false)
                dispatcher?.dispatchTap(pos.xPx, pos.yPx)
                _gestureEvent.value = GestureVisualEvent.Tap(
                    id = idCounter.incrementAndGet(),
                    normalizedX = pos.normalizedX,
                    normalizedY = pos.normalizedY,
                    isDouble = false
                )
            }
            CursorAction.DOUBLE_TAP -> {
                val pos = _cursorPosition.value
                dispatcher?.showOverlayTapPulse(pos.xPx, pos.yPx, isDouble = true)
                dispatcher?.dispatchDoubleTap(pos.xPx, pos.yPx)
                _gestureEvent.value = GestureVisualEvent.Tap(
                    id = idCounter.incrementAndGet(),
                    normalizedX = pos.normalizedX,
                    normalizedY = pos.normalizedY,
                    isDouble = true
                )
            }
            CursorAction.LONG_PRESS -> {
                val pos = _cursorPosition.value
                dispatcher?.showOverlayTapPulse(pos.xPx, pos.yPx, isDouble = true)
                dispatcher?.dispatchLongPress(pos.xPx, pos.yPx)
                _gestureEvent.value = GestureVisualEvent.Tap(
                    id = idCounter.incrementAndGet(),
                    normalizedX = pos.normalizedX,
                    normalizedY = pos.normalizedY,
                    isDouble = false
                )
            }
            CursorAction.SWIPE_LEFT -> performSwipe(-swipePx, 0f, command.action, currentSettings.swipeDurationMs, marginPx)
            CursorAction.SWIPE_RIGHT -> performSwipe(swipePx, 0f, command.action, currentSettings.swipeDurationMs, marginPx)
            CursorAction.SWIPE_UP -> performSwipe(0f, -swipePx, command.action, currentSettings.swipeDurationMs, marginPx)
            CursorAction.SWIPE_DOWN -> performSwipe(0f, swipePx, command.action, currentSettings.swipeDurationMs, marginPx)
            CursorAction.BACK -> dispatcher?.performSystemBack()
            CursorAction.HOME -> dispatcher?.performSystemHome()
        }
    }

    private fun performSwipe(
        dx: Float,
        dy: Float,
        direction: CursorAction,
        durationMs: Long,
        marginPx: Float
    ) {
        val pos = _cursorPosition.value
        val startX = pos.xPx.coerceIn(marginPx, pos.screenWidthPx - marginPx)
        val startY = pos.yPx.coerceIn(marginPx, pos.screenHeightPx - marginPx)
        val endX = (startX + dx).coerceIn(marginPx, pos.screenWidthPx - marginPx)
        val endY = (startY + dy).coerceIn(marginPx, pos.screenHeightPx - marginPx)

        dispatcher?.showOverlaySwipeTrail(startX, startY, endX, endY)
        dispatcher?.dispatchSwipe(startX, startY, endX, endY, durationMs)
        _gestureEvent.value = GestureVisualEvent.Swipe(
            id = idCounter.incrementAndGet(),
            normalizedX = pos.normalizedX,
            normalizedY = pos.normalizedY,
            direction = direction
        )
    }

    private fun shiftCursor(dx: Float, dy: Float, marginPx: Float) {
        _cursorPosition.update { pos ->
            val maxX = (pos.screenWidthPx - marginPx).coerceAtLeast(marginPx)
            val maxY = (pos.screenHeightPx - marginPx).coerceAtLeast(marginPx)
            pos.copy(
                xPx = (pos.xPx + dx).coerceIn(marginPx, maxX),
                yPx = (pos.yPx + dy).coerceIn(marginPx, maxY)
            )
        }
        syncOverlay()
    }

    private fun syncOverlay() {
        val pos = _cursorPosition.value
        dispatcher?.updateOverlayCursor(
            xPx = pos.xPx,
            yPx = pos.yPx,
            sizeDp = _settings.value.cursorSizeDp,
            isListening = _isListening.value || _isDeviceAudioCapturing.value
        )
    }

    private fun recordLog(
        phrase: String,
        actionsSummary: String,
        audioSource: AudioSourceMode,
        engineTag: String,
        succeeded: Boolean
    ) {
        val entry = CommandLogEntry(
            id = idCounter.incrementAndGet(),
            timestampMs = System.currentTimeMillis(),
            phrase = phrase,
            actionsSummary = actionsSummary,
            audioSource = audioSource,
            engineTag = engineTag,
            succeeded = succeeded
        )
        _commandLogs.update { list -> (listOf(entry) + list).take(30) }
    }
}
