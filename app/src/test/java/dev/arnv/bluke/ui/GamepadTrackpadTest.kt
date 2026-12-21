package dev.arnv.bluke.ui

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import dev.arnv.bluke.bluetooth.BluetoothKeyboardManager
import dev.arnv.bluke.ui.theme.MyApplicationTheme
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w800dp-h360dp-land-xhdpi", sdk = [36])
class GamepadTrackpadTest {
    @get:Rule val composeTestRule = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = BluetoothKeyboardManager(context)
    private val preferences = context.getSharedPreferences("gamepad-trackpad-test", Context.MODE_PRIVATE)

    @After fun cleanUp() {
        manager.close()
        preferences.edit().clear().commit()
    }

    private fun show() = composeTestRule.setContent {
        MyApplicationTheme(forceDark = true) {
            GamepadView(
                btManager = manager,
                onClose = {},
                launchMode = InputMode.GAMEPAD.id,
                onModeChange = {},
                sharedPrefs = preferences,
                caseBrush = SolidColor(Color.Black),
            )
        }
    }

    private fun trackpadCount() = composeTestRule.onAllNodesWithTag("gamepad_trackpad").fetchSemanticsNodes().size

    @Test fun trackpadIsHiddenByDefault() {
        show()
        composeTestRule.onAllNodesWithTag("gamepad_trackpad").assertCountEquals(0)
    }

    @Test fun trackpadShowsWhenEnabledInSettings() {
        preferences.edit { putBoolean(GAMEPAD_TRACKPAD_PREFERENCE, true) }
        show()
        composeTestRule.onAllNodesWithTag("gamepad_trackpad").assertCountEquals(1)
    }

    @Test fun toolbarButtonTurnsTheTrackpadOnAndOffAndRemembersIt() {
        show()
        composeTestRule.onNodeWithTag("trackpad_gamepad_toggle").performClick()
        composeTestRule.waitForIdle()
        assertTrue(trackpadCount() == 1)
        assertTrue(preferences.getBoolean(GAMEPAD_TRACKPAD_PREFERENCE, false))
        composeTestRule.onNodeWithTag("trackpad_gamepad_toggle").performClick()
        composeTestRule.waitForIdle()
        assertFalse(trackpadCount() == 1)
        assertFalse(preferences.getBoolean(GAMEPAD_TRACKPAD_PREFERENCE, true))
    }

    @Test fun settingsChangeAppliesWhileTheScreenIsOpen() {
        show()
        preferences.edit { putBoolean(GAMEPAD_TRACKPAD_PREFERENCE, true) }
        composeTestRule.waitForIdle()
        assertTrue(trackpadCount() == 1)
    }

    @Test fun editModeShowsResizeHandleOnTheTrackpad() {
        preferences.edit { putBoolean(GAMEPAD_TRACKPAD_PREFERENCE, true) }
        show()
        composeTestRule.onNodeWithTag("edit_layout_toggle_btn").performClick()
        composeTestRule.waitForIdle()
        // Every editable element, the trackpad included, gets a Resize handle in edit mode.
        val handles = composeTestRule.onAllNodesWithContentDescription("Resize").fetchSemanticsNodes().size
        val withoutTrackpad = run {
            preferences.edit { putBoolean(GAMEPAD_TRACKPAD_PREFERENCE, false) }
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodesWithContentDescription("Resize").fetchSemanticsNodes().size
        }
        assertTrue(handles == withoutTrackpad + 1)
    }
}
