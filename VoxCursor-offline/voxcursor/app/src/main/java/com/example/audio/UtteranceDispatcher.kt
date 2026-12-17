package com.example.audio

import com.example.data.CursorEngineBus
import com.example.domain.AudioSourceMode
import com.example.domain.CursorCommand
import com.example.domain.VoiceCommandParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Turns the recognizer's live text into cursor actions with low latency.
 *
 * While you are still speaking, every command except the last one in the sentence runs right
 * away. The last one waits a moment (so "left" can still become "left twice"), then runs.
 * When the recognizer finishes the sentence, anything not yet run is executed.
 * Safe to call from any thread.
 */
class UtteranceDispatcher(
    private val audioSource: AudioSourceMode,
    private val engineTag: String,
    private val holdMs: Long = 350L
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val executionLock = Mutex()
    private var executedCount = 0
    private var holdJob: Job? = null

    fun onPartial(text: String) {
        scope.launch {
            holdJob?.cancel()
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return@launch
            CursorEngineBus.updatePartialTranscript(trimmed)
            val parsed = VoiceCommandParser.parse(trimmed, isPartial = true)
            if (parsed !is VoiceCommandParser.ParseResult.Matched) return@launch
            val commands = parsed.commands
            runUpTo(commands, trimmed, commands.size - 1)
            holdJob = scope.launch {
                delay(holdMs)
                runUpTo(commands, trimmed, commands.size)
            }
        }
    }

    fun onFinal(text: String) {
        scope.launch {
            holdJob?.cancel()
            val trimmed = text.trim()
            if (trimmed.isEmpty()) {
                executedCount = 0
                return@launch
            }
            CursorEngineBus.updatePartialTranscript(trimmed)
            val parsed = VoiceCommandParser.parse(trimmed, isPartial = false)
            if (parsed is VoiceCommandParser.ParseResult.Matched) {
                runUpTo(parsed.commands, trimmed, parsed.commands.size)
            } else if (executedCount == 0) {
                CursorEngineBus.recordUnmatchedPhrase(trimmed, audioSource, engineTag)
            }
            executedCount = 0
        }
    }

    fun cancel() {
        scope.cancel()
    }

    private fun runUpTo(commands: List<CursorCommand>, phrase: String, upTo: Int) {
        if (upTo <= executedCount) return
        val batch = commands.subList(executedCount, upTo).toList()
        executedCount = upTo
        scope.launch {
            executionLock.withLock {
                CursorEngineBus.executeCommands(
                    commands = batch,
                    rawPhrase = phrase,
                    audioSource = audioSource,
                    engineTag = engineTag
                )
            }
        }
    }
}
