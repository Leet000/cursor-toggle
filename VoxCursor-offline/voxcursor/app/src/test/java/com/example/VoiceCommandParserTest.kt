package com.example

import com.example.domain.CursorAction
import com.example.domain.VoiceCommandParser
import com.example.domain.VoiceCommandParser.ParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandParserTest {

    private fun actions(phrase: String, partial: Boolean = false): List<CursorAction> {
        val result = VoiceCommandParser.parse(phrase, partial)
        assertTrue("Expected Matched for '$phrase' but got $result", result is ParseResult.Matched)
        return (result as ParseResult.Matched).commands.map { it.action }
    }

    @Test
    fun parsesCoreDirectionalAndTapCommands() {
        val cases = mapOf(
            "left" to CursorAction.MOVE_LEFT,
            "right" to CursorAction.MOVE_RIGHT,
            "up" to CursorAction.MOVE_UP,
            "down" to CursorAction.MOVE_DOWN,
            "tap" to CursorAction.TAP,
            "click" to CursorAction.TAP,
            "swipe left" to CursorAction.SWIPE_LEFT,
            "swipe right" to CursorAction.SWIPE_RIGHT,
            "swipe up" to CursorAction.SWIPE_UP,
            "swipe down" to CursorAction.SWIPE_DOWN,
            "double tap" to CursorAction.DOUBLE_TAP,
            "long press" to CursorAction.LONG_PRESS,
            "center" to CursorAction.CENTER,
            "go back" to CursorAction.BACK,
            "go home" to CursorAction.HOME
        )
        cases.forEach { (phrase, expected) ->
            assertEquals(phrase, listOf(expected), actions(phrase))
        }
    }

    @Test
    fun swipeIsNotAlsoAMove() {
        assertEquals(listOf(CursorAction.SWIPE_LEFT), actions("swipe left"))
    }

    @Test
    fun partialSwipeHoldsUntilDirectionArrives() {
        assertTrue(VoiceCommandParser.parse("swipe", isPartial = true) is ParseResult.IncompleteSwipe)
        assertEquals(listOf(CursorAction.SWIPE_LEFT), actions("swipe left", partial = true))
    }

    @Test
    fun chainsWithoutJoiningWords() {
        assertEquals(listOf(CursorAction.MOVE_LEFT, CursorAction.MOVE_DOWN), actions("left down"))
        assertEquals(
            listOf(CursorAction.MOVE_UP, CursorAction.MOVE_UP, CursorAction.TAP),
            actions("up up tap")
        )
    }

    @Test
    fun parsesChainedVoiceCommandsWithRepeat() {
        val result = VoiceCommandParser.parse("move left twice and tap") as ParseResult.Matched
        val commands = result.commands
        assertEquals(2, commands.size)
        assertEquals(CursorAction.MOVE_LEFT, commands[0].action)
        assertEquals(2, commands[0].repeat)
        assertEquals(CursorAction.TAP, commands[1].action)
    }

    @Test
    fun parsesNumberedRepeats() {
        val result = VoiceCommandParser.parse("tap 3 times") as ParseResult.Matched
        assertEquals(1, result.commands.size)
        assertEquals(3, result.commands[0].repeat)
    }

    @Test
    fun parsesSizeModifiersBeforeAndAfter() {
        val before = VoiceCommandParser.parse("a little left") as ParseResult.Matched
        assertEquals(0.5f, before.commands[0].multiplier)
        val after = VoiceCommandParser.parse("go left a little") as ParseResult.Matched
        assertEquals(0.5f, after.commands[0].multiplier)
        val far = VoiceCommandParser.parse("move far right") as ParseResult.Matched
        assertEquals(2.0f, far.commands[0].multiplier)
    }

    @Test
    fun toleratesCommonMishearingsAndNoise() {
        assertEquals(listOf(CursorAction.MOVE_RIGHT), actions("write"))
        assertEquals(listOf(CursorAction.MOVE_LEFT), actions("Hey, cursor, please go LEFT!"))
        assertEquals(listOf(CursorAction.MOVE_DOWN), actions("[unk] down [unk]"))
    }

    @Test
    fun unknownSpeechDoesNotMatch() {
        assertTrue(VoiceCommandParser.parse("what is the weather today") is ParseResult.NoMatch)
        assertTrue(VoiceCommandParser.parse("") is ParseResult.NoMatch)
    }

    @Test
    fun grammarWordsCoverEveryCommandWord() {
        val required = listOf(
            "left", "right", "up", "down", "tap", "swipe", "double", "long",
            "center", "back", "home", "twice", "times"
        )
        required.forEach { assertTrue("grammar missing '$it'", it in VoiceCommandParser.grammarWords) }
    }
}
