package com.example.domain

enum class AudioSourceMode(val displayName: String, val subtitle: String) {
    MICROPHONE(
        displayName = "Microphone (User Voice)",
        subtitle = "Listens to your spoken commands via device mic"
    ),
    DEVICE_AUDIO(
        displayName = "Device Audio (TTS / Media)",
        subtitle = "Captures internal audio played by Text-to-Speech & apps"
    )
}

enum class CursorAction(val label: String) {
    MOVE_LEFT("Move Left"),
    MOVE_RIGHT("Move Right"),
    MOVE_UP("Move Up"),
    MOVE_DOWN("Move Down"),
    TAP("Tap / Click"),
    DOUBLE_TAP("Double Tap"),
    LONG_PRESS("Long Press"),
    SWIPE_LEFT("Swipe Left"),
    SWIPE_RIGHT("Swipe Right"),
    SWIPE_UP("Swipe Up"),
    SWIPE_DOWN("Swipe Down"),
    CENTER("Center Cursor"),
    BACK("System Back"),
    HOME("System Home");

    companion object {
        fun fromWireName(name: String): CursorAction? = when (name.trim().uppercase()) {
            "MOVE_LEFT", "LEFT" -> MOVE_LEFT
            "MOVE_RIGHT", "RIGHT" -> MOVE_RIGHT
            "MOVE_UP", "UP" -> MOVE_UP
            "MOVE_DOWN", "DOWN" -> MOVE_DOWN
            "TAP", "CLICK" -> TAP
            "DOUBLE_TAP" -> DOUBLE_TAP
            "LONG_PRESS" -> LONG_PRESS
            "SWIPE_LEFT" -> SWIPE_LEFT
            "SWIPE_RIGHT" -> SWIPE_RIGHT
            "SWIPE_UP" -> SWIPE_UP
            "SWIPE_DOWN" -> SWIPE_DOWN
            "CENTER" -> CENTER
            "BACK" -> BACK
            "HOME" -> HOME
            else -> null
        }
    }
}

data class CursorCommand(
    val action: CursorAction,
    val repeat: Int = 1,
    val multiplier: Float = 1f,
    val rawPhrase: String = "",
    val sourceEngine: String = "Direct"
)

data class CommandLogEntry(
    val id: Long,
    val timestampMs: Long,
    val phrase: String,
    val actionsSummary: String,
    val audioSource: AudioSourceMode,
    val engineTag: String,
    val succeeded: Boolean
)

data class CursorSettings(
    val audioSource: AudioSourceMode = AudioSourceMode.MICROPHONE,
    val moveStepDp: Float = 44f,
    val swipeDistanceDp: Float = 220f,
    val swipeDurationMs: Long = 320L,
    val cursorSizeDp: Float = 36f,
    val darkThemePreferred: Boolean = true
)

data class CursorPosition(
    val xPx: Float = 540f,
    val yPx: Float = 960f,
    val screenWidthPx: Float = 1080f,
    val screenHeightPx: Float = 2200f
) {
    val normalizedX: Float
        get() = if (screenWidthPx > 0f) (xPx / screenWidthPx).coerceIn(0f, 1f) else 0.5f

    val normalizedY: Float
        get() = if (screenHeightPx > 0f) (yPx / screenHeightPx).coerceIn(0f, 1f) else 0.5f
}

sealed interface GestureVisualEvent {
    val id: Long

    data class Move(override val id: Long, val action: CursorAction) : GestureVisualEvent
    data class Tap(override val id: Long, val normalizedX: Float, val normalizedY: Float, val isDouble: Boolean = false) : GestureVisualEvent
    data class Swipe(override val id: Long, val normalizedX: Float, val normalizedY: Float, val direction: CursorAction) : GestureVisualEvent
}
