package dev.arnv.bluke.ui

import android.content.SharedPreferences

/*
 * Typing preview: an optional strip above the keyboard with the last characters sent to the
 * host, so a typo can be caught without looking at the host's screen.
 *
 * Privacy: only these settings are saved. What was typed lives in memory on the keyboard
 * screen alone (never in saved instance state, logs or files) and is cleared after a pause,
 * on Enter, on leaving the screen and on disconnect.
 */

const val TYPING_PREVIEW_PREFERENCE = "typing_preview_enabled"
const val TYPING_PREVIEW_LENGTH_PREFERENCE = "typing_preview_length"
const val TYPING_PREVIEW_CLEAR_SECONDS_PREFERENCE = "typing_preview_clear_seconds"
const val TYPING_PREVIEW_START_MASKED_PREFERENCE = "typing_preview_start_masked"

val TYPING_PREVIEW_LENGTHS = listOf(5, 10, 20, 30, 40)
const val DEFAULT_TYPING_PREVIEW_LENGTH = 40
val TYPING_PREVIEW_CLEAR_SECONDS = listOf(3, 5, 10, 20, 30)
const val DEFAULT_TYPING_PREVIEW_CLEAR_SECONDS = 10

fun SharedPreferences.isTypingPreviewEnabled(): Boolean = getBoolean(TYPING_PREVIEW_PREFERENCE, false)

fun SharedPreferences.typingPreviewLength(): Int =
    getInt(TYPING_PREVIEW_LENGTH_PREFERENCE, DEFAULT_TYPING_PREVIEW_LENGTH)
        .coerceIn(TYPING_PREVIEW_LENGTHS.first(), TYPING_PREVIEW_LENGTHS.last())

fun SharedPreferences.typingPreviewClearSeconds(): Int =
    getInt(TYPING_PREVIEW_CLEAR_SECONDS_PREFERENCE, DEFAULT_TYPING_PREVIEW_CLEAR_SECONDS)
        .coerceIn(TYPING_PREVIEW_CLEAR_SECONDS.first(), TYPING_PREVIEW_CLEAR_SECONDS.last())

const val TYPING_PREVIEW_SPACE_DOTS_PREFERENCE = "typing_preview_space_dots"
const val TYPING_PREVIEW_SIZE_PREFERENCE = "typing_preview_size"

/** Height of the typing preview line and the size of its text, set together. */
enum class TypingPreviewSize(val preferenceValue: String, val displayName: String, val heightDp: Int, val fontSp: Int) {
    SMALL("small", "Small", 28, 13),
    MEDIUM("medium", "Medium", 36, 16),
    LARGE("large", "Large", 48, 22),
    EXTRA_LARGE("extra_large", "Extra large", 60, 28);

    companion object {
        fun fromPreference(value: String?): TypingPreviewSize =
            entries.firstOrNull { it.preferenceValue == value } ?: MEDIUM
    }
}

fun SharedPreferences.typingPreviewSize(): TypingPreviewSize =
    TypingPreviewSize.fromPreference(getString(TYPING_PREVIEW_SIZE_PREFERENCE, null))

/** Whether spaces are drawn as a middle dot, so double and trailing spaces show. */
fun SharedPreferences.typingPreviewShowsSpaceDots(): Boolean = getBoolean(TYPING_PREVIEW_SPACE_DOTS_PREFERENCE, true)

fun SharedPreferences.typingPreviewStartsMasked(): Boolean = getBoolean(TYPING_PREVIEW_START_MASKED_PREFERENCE, false)

/** What the preview shows: the recent [text], or the last [shortcut] such as "Ctrl+C". */
internal data class TypingPreviewState(
    val text: String = "",
    val shortcut: String? = null,
) {
    val isEmpty: Boolean get() = text.isEmpty() && shortcut == null

    /**
     * The preview after a non-modifier key press of [usage] sent to the host with
     * [modifiers] held (HID modifier usages 0xE0..0xE7).
     */
    fun afterKey(
        usage: Int,
        modifiers: Set<Int>,
        capsLock: Boolean,
        layout: KeyboardCharacterLayout,
        hostOs: KeyboardHostOs,
        maxLength: Int,
    ): TypingPreviewState {
        val shortcutModifiers = modifiers.filter { it !in SHIFT_MODIFIERS }
        if (shortcutModifiers.isNotEmpty()) {
            // A shortcut may change the host's text in ways the preview can't follow.
            val names = MODIFIER_ORDER.filter { order -> order.any { it in shortcutModifiers } }
                .map { modifierName(it.first(), hostOs) }
            val shift = if (modifiers.any { it in SHIFT_MODIFIERS }) listOf("Shift") else emptyList()
            val key = keyName(usage, layout)
            return TypingPreviewState(shortcut = (names + shift + key).joinToString("+"))
        }
        val shift = modifiers.any { it in SHIFT_MODIFIERS }
        return when (usage) {
            KeyboardLayouts.KEY_BACKSPACE -> TypingPreviewState(text = text.dropLast(1))
            in CURSOR_MOVING_KEYS -> TypingPreviewState()
            else -> {
                val char = layout.characterFor(usage, shift, capsLock) ?: return this
                TypingPreviewState(text = (text + char).takeLast(maxLength))
            }
        }
    }

    private companion object {
        val SHIFT_MODIFIERS = setOf(KeyboardLayouts.MOD_LSHIFT, KeyboardLayouts.MOD_RSHIFT)

        /** Shortcut modifiers in the order they are written, left and right together. */
        val MODIFIER_ORDER = listOf(
            listOf(KeyboardLayouts.MOD_LCTRL, KeyboardLayouts.MOD_RCTRL),
            listOf(KeyboardLayouts.MOD_LALT, KeyboardLayouts.MOD_RALT),
            listOf(KeyboardLayouts.MOD_LWIN, KeyboardLayouts.MOD_RWIN),
        )

        /** Keys after which the host's cursor is somewhere the preview can't know. */
        val CURSOR_MOVING_KEYS = setOf(
            KeyboardLayouts.KEY_ENTER, KeyboardLayouts.KEY_TAB, KeyboardLayouts.KEY_ESC,
            KeyboardLayouts.KEY_INSERT, KeyboardLayouts.KEY_HOME, KeyboardLayouts.KEY_END,
            KeyboardLayouts.KEY_PAGEUP, KeyboardLayouts.KEY_PAGEDOWN,
            KeyboardLayouts.KEY_LEFT, KeyboardLayouts.KEY_RIGHT, KeyboardLayouts.KEY_UP, KeyboardLayouts.KEY_DOWN,
            KEYPAD_ENTER,
        )

        fun modifierName(modifier: Int, hostOs: KeyboardHostOs): String = when (modifier) {
            KeyboardLayouts.MOD_LCTRL -> "Ctrl"
            KeyboardLayouts.MOD_LALT -> if (hostOs == KeyboardHostOs.MAC) "Option" else "Alt"
            else -> if (hostOs == KeyboardHostOs.MAC) "Cmd" else "Win"
        }

        fun keyName(usage: Int, layout: KeyboardCharacterLayout): String =
            NAMED_KEYS[usage]
                ?: (usage - KeyboardLayouts.KEY_F1 + 1).takeIf { usage in KeyboardLayouts.KEY_F1..KeyboardLayouts.KEY_F12 }?.let { "F$it" }
                ?: layout.characterFor(usage, shift = false, capsLock = false)?.uppercaseChar()?.toString()
                ?: "Key"

        val NAMED_KEYS = mapOf(
            KeyboardLayouts.KEY_ENTER to "Enter", KEYPAD_ENTER to "Enter",
            KeyboardLayouts.KEY_ESC to "Esc", KeyboardLayouts.KEY_BACKSPACE to "Backspace",
            KeyboardLayouts.KEY_TAB to "Tab", KeyboardLayouts.KEY_SPACE to "Space",
            KeyboardLayouts.KEY_DELETE to "Delete", KeyboardLayouts.KEY_INSERT to "Insert",
            KeyboardLayouts.KEY_HOME to "Home", KeyboardLayouts.KEY_END to "End",
            KeyboardLayouts.KEY_PAGEUP to "PgUp", KeyboardLayouts.KEY_PAGEDOWN to "PgDn",
            KeyboardLayouts.KEY_LEFT to "←", KeyboardLayouts.KEY_RIGHT to "→",
            KeyboardLayouts.KEY_UP to "↑", KeyboardLayouts.KEY_DOWN to "↓",
            KeyboardLayouts.KEY_PRINTSCREEN to "PrtSc",
        )
    }
}

private const val KEYPAD_ENTER = 0x58

/** [text] with every character replaced by a dot, so its length and Backspace still show. */
internal fun maskTypingPreview(text: String): String = "•".repeat(text.length)
