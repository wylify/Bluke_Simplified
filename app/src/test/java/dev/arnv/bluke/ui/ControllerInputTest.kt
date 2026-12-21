package dev.arnv.bluke.ui

import android.view.InputDevice
import android.view.KeyEvent
import dev.arnv.bluke.bluetooth.GAMEPAD_GUIDE_BUTTON_INDEX
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ControllerInputTest {
    private fun ControllerInputState.axes(
        x: Float = 0f, y: Float = 0f, z: Float = 0f, rz: Float = 0f, rx: Float = 0f, ry: Float = 0f,
        hatX: Float = 0f, hatY: Float = 0f, lt: Float = 0f, rt: Float = 0f, brake: Float = 0f, gas: Float = 0f,
    ) = onAxes(x, y, z, rz, rx, ry, hatX, hatY, lt, rt, brake, gas)

    @Test fun faceShoulderAndMenuKeysMapToCanonicalBits() {
        val expected = mapOf(
            KeyEvent.KEYCODE_BUTTON_A to 0, KeyEvent.KEYCODE_BUTTON_B to 1,
            KeyEvent.KEYCODE_BUTTON_X to 2, KeyEvent.KEYCODE_BUTTON_Y to 3,
            KeyEvent.KEYCODE_BUTTON_L1 to 4, KeyEvent.KEYCODE_BUTTON_R1 to 5,
            KeyEvent.KEYCODE_BUTTON_L2 to 6, KeyEvent.KEYCODE_BUTTON_R2 to 7,
            KeyEvent.KEYCODE_BUTTON_SELECT to 8, KeyEvent.KEYCODE_BUTTON_START to 9,
            KeyEvent.KEYCODE_BUTTON_THUMBL to 10, KeyEvent.KEYCODE_BUTTON_THUMBR to 11,
            KeyEvent.KEYCODE_BUTTON_MODE to GAMEPAD_GUIDE_BUTTON_INDEX,
        )
        expected.forEach { (key, bit) -> assertEquals(bit, controllerButtonBit(key)) }
    }

    @Test fun pressAndReleaseTrackHeldButtons() {
        val state = ControllerInputState()
        assertTrue(state.onKey(KeyEvent.KEYCODE_BUTTON_A, true))
        assertTrue(state.onKey(KeyEvent.KEYCODE_BUTTON_X, true))
        assertEquals(0b101, state.snapshot.buttonMask)
        state.onKey(KeyEvent.KEYCODE_BUTTON_A, false)
        assertEquals(0b100, state.snapshot.buttonMask)
    }

    @Test fun unknownKeysAreLeftToAndroid() {
        val state = ControllerInputState()
        assertFalse(state.onKey(KeyEvent.KEYCODE_BACK, true))
        assertFalse(state.onKey(KeyEvent.KEYCODE_VOLUME_UP, true))
        assertEquals(ControllerSnapshot(), state.snapshot)
    }

    @Test fun dpadKeysAndHatAxisCombine() {
        val state = ControllerInputState()
        state.onKey(KeyEvent.KEYCODE_DPAD_UP, true)
        assertEquals(1, state.snapshot.dpadMask)
        state.axes(hatX = 1f)
        assertEquals(1 or 8, state.snapshot.dpadMask)
        state.onKey(KeyEvent.KEYCODE_DPAD_UP, false)
        state.axes(hatX = -1f, hatY = 1f)
        assertEquals(2 or 4, state.snapshot.dpadMask)
        state.axes()
        assertEquals(0, state.snapshot.dpadMask)
    }

    @Test fun sticksIgnoreDriftAndReachFullRange() {
        val state = ControllerInputState()
        state.axes(x = 0.05f, y = -0.08f)
        assertEquals(0f, state.snapshot.leftX, 0f)
        assertEquals(0f, state.snapshot.leftY, 0f)
        state.axes(x = 1f, y = -1f)
        assertEquals(1f, state.snapshot.leftX, 0.001f)
        assertEquals(-1f, state.snapshot.leftY, 0.001f)
    }

    @Test fun rightStickReadsZRzOrFallsBackToRxRy() {
        val state = ControllerInputState()
        state.axes(z = 0.8f, rz = -0.6f)
        assertTrue(state.snapshot.rightX > 0.5f)
        assertTrue(state.snapshot.rightY < -0.4f)
        state.axes(rx = -0.9f, ry = 0.9f)
        assertTrue(state.snapshot.rightX < -0.8f)
        assertTrue(state.snapshot.rightY > 0.8f)
    }

    @Test fun analogTriggersPressTriggerButtonsPastHalfway() {
        val state = ControllerInputState()
        state.axes(lt = 0.4f)
        assertEquals(0, state.snapshot.buttonMask)
        state.axes(lt = 0.6f, gas = 0.9f)
        assertEquals((1 shl 6) or (1 shl 7), state.snapshot.buttonMask)
        state.axes(brake = 0.9f)
        assertEquals(1 shl 6, state.snapshot.buttonMask)
    }

    @Test fun triggerAxesAndKeysDoNotCancelEachOther() {
        val state = ControllerInputState()
        state.onKey(KeyEvent.KEYCODE_BUTTON_L2, true)
        state.axes()
        assertEquals(1 shl 6, state.snapshot.buttonMask)
    }

    @Test fun clearReleasesEverything() {
        val state = ControllerInputState()
        state.onKey(KeyEvent.KEYCODE_BUTTON_A, true)
        state.onKey(KeyEvent.KEYCODE_DPAD_LEFT, true)
        state.axes(x = 1f, lt = 1f)
        state.clear()
        assertEquals(ControllerSnapshot(), state.snapshot)
    }

    @Test fun onlyGamepadAndJoystickSourcesCount() {
        assertTrue(isGameControllerSource(InputDevice.SOURCE_GAMEPAD))
        assertTrue(isGameControllerSource(InputDevice.SOURCE_JOYSTICK))
        assertTrue(isGameControllerSource(InputDevice.SOURCE_GAMEPAD or InputDevice.SOURCE_DPAD))
        assertFalse(isGameControllerSource(InputDevice.SOURCE_KEYBOARD))
        assertFalse(isGameControllerSource(InputDevice.SOURCE_TOUCHSCREEN))
        assertFalse(isGameControllerSource(InputDevice.SOURCE_DPAD))
    }

    @Test fun screenAndControllerInputsMerge() {
        val physical = ControllerSnapshot(buttonMask = 0b10, dpadMask = 4, leftX = 0.9f, rightY = 0.2f)
        val merged = mergeControllerInput(0b01, 1, 0.3f, 0.5f, 0.7f, 0f, physical)
        assertEquals(0b11, merged.buttonMask)
        assertEquals(5, merged.dpadMask)
        assertEquals(0.9f, merged.leftX, 0f) // controller stick moved further
        assertEquals(0f, merged.leftY, 0f)
        assertEquals(0.7f, merged.rightX, 0f) // touch stick moved further
        assertEquals(0f, merged.rightY, 0f)
    }

    @Test fun idleControllerLeavesTouchInputUntouched() {
        val merged = mergeControllerInput(5, 2, 0.4f, -0.4f, 0.1f, 0.2f, ControllerSnapshot())
        assertEquals(ControllerSnapshot(5, 2, 0.4f, -0.4f, 0.1f, 0.2f), merged)
    }
}
