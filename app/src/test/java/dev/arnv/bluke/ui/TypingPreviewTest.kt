package dev.arnv.bluke.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TypingPreviewTest {
    private fun TypingPreviewState.type(
        vararg usages: Int,
        modifiers: Set<Int> = emptySet(),
        capsLock: Boolean = false,
        layout: KeyboardCharacterLayout = KeyboardCharacterLayout.US_QWERTY,
        hostOs: KeyboardHostOs = KeyboardHostOs.PC,
        maxLength: Int = 40,
    ): TypingPreviewState = usages.fold(this) { state, usage ->
        state.afterKey(usage, modifiers, capsLock, layout, hostOs, maxLength)
    }

    private fun letters(word: String): IntArray =
        word.map { KeyboardLayouts.KEY_A + (it.lowercaseChar() - 'a') }.toIntArray()

    @Test
    fun lettersSpaceAndDigitsAreShown() {
        val state = TypingPreviewState()
            .type(*letters("hi"))
            .type(KeyboardLayouts.KEY_SPACE, KeyboardLayouts.KEY_4, KeyboardLayouts.KEY_2)
        assertEquals("hi 42", state.text)
    }

    @Test
    fun shiftAndCapsLockChangeCase() {
        val shift = setOf(KeyboardLayouts.MOD_LSHIFT)
        assertEquals("A", TypingPreviewState().type(KeyboardLayouts.KEY_A, modifiers = shift).text)
        assertEquals("A", TypingPreviewState().type(KeyboardLayouts.KEY_A, capsLock = true).text)
        assertEquals("a", TypingPreviewState().type(KeyboardLayouts.KEY_A, modifiers = shift, capsLock = true).text)
        // Caps Lock leaves digits and symbols alone; Shift does not.
        assertEquals("1", TypingPreviewState().type(KeyboardLayouts.KEY_1, capsLock = true).text)
        assertEquals("!", TypingPreviewState().type(KeyboardLayouts.KEY_1, modifiers = shift).text)
    }

    @Test
    fun backspaceRemovesTheLastCharacter() {
        val state = TypingPreviewState().type(*letters("teh")).type(KeyboardLayouts.KEY_BACKSPACE)
        assertEquals("te", state.text)
        assertEquals("", TypingPreviewState().type(KeyboardLayouts.KEY_BACKSPACE).text)
    }

    @Test
    fun enterTabAndArrowsClearThePreview() {
        listOf(
            KeyboardLayouts.KEY_ENTER, KeyboardLayouts.KEY_TAB, KeyboardLayouts.KEY_LEFT,
            KeyboardLayouts.KEY_HOME, KeyboardLayouts.KEY_ESC,
        ).forEach { key ->
            assertTrue(TypingPreviewState().type(*letters("secret")).type(key).isEmpty)
        }
    }

    @Test
    fun onlyTheLastCharactersAreKept() {
        val state = TypingPreviewState().type(*letters("abcdefgh"), maxLength = 5)
        assertEquals("defgh", state.text)
    }

    @Test
    fun keysThatTypeNothingLeaveThePreviewAlone() {
        val state = TypingPreviewState().type(*letters("ok"))
            .type(KeyboardLayouts.KEY_F5, KeyboardLayouts.KEY_DELETE, KeyboardLayouts.KEY_CAPSLOCK)
        assertEquals("ok", state.text)
    }

    @Test
    fun shortcutsClearTheTextAndShowTheShortcut() {
        val state = TypingPreviewState().type(*letters("abc"))
            .type(KeyboardLayouts.KEY_C, modifiers = setOf(KeyboardLayouts.MOD_LCTRL))
        assertEquals("", state.text)
        assertEquals("Ctrl+C", state.shortcut)

        val mac = TypingPreviewState().type(
            KeyboardLayouts.KEY_Z,
            modifiers = setOf(KeyboardLayouts.MOD_RWIN, KeyboardLayouts.MOD_LSHIFT),
            hostOs = KeyboardHostOs.MAC,
        )
        assertEquals("Cmd+Shift+Z", mac.shortcut)

        // Typing again replaces the shortcut with text.
        val typed = mac.type(KeyboardLayouts.KEY_X)
        assertEquals("x", typed.text)
        assertNull(typed.shortcut)
    }

    @Test
    fun latinLayoutsShowTheLegendOfTheKeySent() {
        // QWERTZ, AZERTY and Dvorak keys send the US usage of their legend.
        assertEquals(
            "z",
            TypingPreviewState().type(KeyboardLayouts.KEY_Z, layout = KeyboardCharacterLayout.GERMAN_QWERTZ).text,
        )
        assertEquals(
            "'",
            TypingPreviewState().type(KeyboardLayouts.KEY_APOSTROPHE, layout = KeyboardCharacterLayout.DVORAK).text,
        )
    }

    @Test
    fun russianLayoutShowsCyrillic() {
        val layout = KeyboardCharacterLayout.RUSSIAN_JCUKEN
        val state = TypingPreviewState()
            .type(KeyboardLayouts.KEY_G, KeyboardLayouts.KEY_H, layout = layout)
            .type(KeyboardLayouts.KEY_B, modifiers = setOf(KeyboardLayouts.MOD_LSHIFT), layout = layout)
            .type(KeyboardLayouts.KEY_SLASH, layout = layout)
            .type(KeyboardLayouts.KEY_3, modifiers = setOf(KeyboardLayouts.MOD_LSHIFT), layout = layout)
        assertEquals("прИ.№", state.text)
    }

    @Test
    fun maskingKeepsLengthButHidesCharacters() {
        assertEquals("•••", maskTypingPreview("abc"))
        assertEquals("", maskTypingPreview(""))
    }
}
