package dev.arnv.bluke.ui

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import dev.arnv.bluke.bluetooth.BluetoothKeyboardManager
import dev.arnv.bluke.ui.theme.MyApplicationTheme
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private fun captureGamepadWithTrackpad(
    context: Context,
    manager: BluetoothKeyboardManager,
    composeTestRule: androidx.compose.ui.test.junit4.ComposeContentTestRule,
    filePath: String,
) {
    context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE).edit {
        putBoolean("dynamic_color", false)
        putInt("theme_mode", 2)
    }
    val preferences = context.getSharedPreferences("gamepad-trackpad-screenshot", Context.MODE_PRIVATE)
    preferences.edit { putBoolean(GAMEPAD_TRACKPAD_PREFERENCE, true) }
    composeTestRule.setContent {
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
    composeTestRule.onRoot().captureRoboImage(filePath = filePath)
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w800dp-h360dp-land-xhdpi", sdk = [36])
class GamepadTrackpadLandscapeScreenshotTest {
    @get:Rule val composeTestRule = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = BluetoothKeyboardManager(context)

    @After fun cleanUp() {
        manager.close()
        context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun trackpadSitsInTheFreeSpaceBetweenTheSticks() =
        captureGamepadWithTrackpad(context, manager, composeTestRule, "src/test/screenshots/gamepad-trackpad-landscape.png")
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h780dp-port-xhdpi", sdk = [36])
class GamepadTrackpadPortraitScreenshotTest {
    @get:Rule val composeTestRule = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = BluetoothKeyboardManager(context)

    @After fun cleanUp() {
        manager.close()
        context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun trackpadSitsBetweenTheTopAndBottomControls() =
        captureGamepadWithTrackpad(context, manager, composeTestRule, "src/test/screenshots/gamepad-trackpad-portrait.png")
}
