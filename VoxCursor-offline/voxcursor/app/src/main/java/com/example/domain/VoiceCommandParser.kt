package com.example.domain

/**
 * Fully offline voice command parser.
 *
 * It scans the spoken words left to right and turns them into cursor commands, so chained
 * phrases work with or without joining words: "left down", "move left twice and tap",
 * "swipe up then tap", "a little left", "tap 3 times".
 *
 * Words it does not know are ignored, which keeps it forgiving of recognition noise.
 */
object VoiceCommandParser {

    sealed interface ParseResult {
        data class Matched(val commands: List<CursorCommand>) : ParseResult
        /** The speaker said "swipe" but the direction has not arrived yet (partial results only). */
        data object IncompleteSwipe : ParseResult
        data object NoMatch : ParseResult
    }

    private enum class Dir { LEFT, RIGHT, UP, DOWN }

    private val leftWords = setOf("left")
    private val rightWords = setOf("right", "write", "rite", "wright")
    private val upWords = setOf("up")
    private val downWords = setOf("down")
    private val tapWords = setOf("tap", "click", "press", "select", "touch", "tab")
    private val swipeWords = setOf("swipe", "scroll", "flick", "drag", "slide")
    private val centerWords = setOf("center", "centre", "middle", "reset")
    private val bigWords = setOf("far", "lot", "big", "fast")
    private val smallWords = setOf("little", "bit", "slightly", "nudge", "tiny")
    private val numberWords = mapOf(
        "2" to 2, "two" to 2, "3" to 3, "three" to 3, "4" to 4, "four" to 4, "5" to 5, "five" to 5
    )

    /**
     * Every word the offline recognizer is allowed to hear. Restricting the recognizer to this
     * small list is what makes short words like "up" and "tap" reliable.
     */
    val grammarWords: List<String> = listOf(
        "left", "right", "up", "down",
        "tap", "click", "press", "select", "touch",
        "swipe", "scroll", "flick", "drag", "slide",
        "double", "long", "hold",
        "center", "middle", "reset", "back", "home",
        "go", "move", "and", "then", "please", "cursor",
        "twice", "thrice", "times", "two", "three", "four", "five",
        "far", "little", "bit", "slightly", "tiny", "big", "lot", "fast", "nudge"
    )

    fun parse(rawTranscript: String, isPartial: Boolean = false): ParseResult {
        val tokens = rawTranscript
            .lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }

        if (tokens.isEmpty()) return ParseResult.NoMatch

        val commands = mutableListOf<CursorCommand>()
        var pendingMultiplier = 1f
        var trailingSwipe = false

        fun add(action: CursorAction) {
            commands.add(
                CursorCommand(
                    action = action,
                    multiplier = pendingMultiplier,
                    rawPhrase = rawTranscript,
                    sourceEngine = "Voice"
                )
            )
            pendingMultiplier = 1f
        }

        fun setRepeat(count: Int) {
            if (commands.isEmpty()) return
            val last = commands.last()
            commands[commands.lastIndex] = last.copy(repeat = count)
        }

        fun applyMultiplier(value: Float, nextWord: String?) {
            val nextStartsCommand = nextWord != null && startsCommand(nextWord)
            if (nextStartsCommand || commands.isEmpty()) {
                pendingMultiplier = value
            } else {
                val last = commands.last()
                if (last.multiplier == 1f) commands[commands.lastIndex] = last.copy(multiplier = value)
            }
        }

        var i = 0
        while (i < tokens.size) {
            val word = tokens[i]
            val next = tokens.getOrNull(i + 1)
            when {
                word in swipeWords -> {
                    val dir = next?.let(::direction)
                    if (dir != null) {
                        add(
                            when (dir) {
                                Dir.LEFT -> CursorAction.SWIPE_LEFT
                                Dir.RIGHT -> CursorAction.SWIPE_RIGHT
                                Dir.UP -> CursorAction.SWIPE_UP
                                Dir.DOWN -> CursorAction.SWIPE_DOWN
                            }
                        )
                        i += 2
                        continue
                    }
                    if (i == tokens.lastIndex) trailingSwipe = true
                }

                word == "double" && next != null && next in tapWords -> {
                    add(CursorAction.DOUBLE_TAP)
                    i += 2
                    continue
                }

                word == "long" && next != null && next in tapWords -> {
                    add(CursorAction.LONG_PRESS)
                    i += 2
                    continue
                }

                word == "hold" -> add(CursorAction.LONG_PRESS)

                direction(word) != null -> add(
                    when (direction(word)!!) {
                        Dir.LEFT -> CursorAction.MOVE_LEFT
                        Dir.RIGHT -> CursorAction.MOVE_RIGHT
                        Dir.UP -> CursorAction.MOVE_UP
                        Dir.DOWN -> CursorAction.MOVE_DOWN
                    }
                )

                word in tapWords -> add(CursorAction.TAP)
                word in centerWords -> add(CursorAction.CENTER)
                word == "back" -> add(CursorAction.BACK)
                word == "home" -> add(CursorAction.HOME)

                word == "twice" -> setRepeat(2)
                word == "thrice" -> setRepeat(3)
                word in numberWords && next == "times" -> {
                    setRepeat(numberWords.getValue(word))
                    i += 2
                    continue
                }

                word in bigWords -> applyMultiplier(2.0f, next)
                word in smallWords -> applyMultiplier(0.5f, next)
                // Anything else ("go", "move", "and", "then", "please", noise) is skipped.
            }
            i++
        }

        return when {
            commands.isNotEmpty() -> ParseResult.Matched(commands)
            isPartial && trailingSwipe -> ParseResult.IncompleteSwipe
            else -> ParseResult.NoMatch
        }
    }

    private fun direction(word: String): Dir? = when (word) {
        in leftWords -> Dir.LEFT
        in rightWords -> Dir.RIGHT
        in upWords -> Dir.UP
        in downWords -> Dir.DOWN
        else -> null
    }

    private fun startsCommand(word: String): Boolean =
        direction(word) != null || word in tapWords || word in swipeWords ||
            word in centerWords || word == "back" || word == "home" ||
            word == "double" || word == "long" || word == "hold"
}
