package dev.arnv.bluke.ui

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import dev.arnv.bluke.bluetooth.GAMEPAD_GUIDE_BUTTON_INDEX
import kotlin.math.abs

internal const val GAMEPAD_TRACKPAD_PREFERENCE = "gamepad_trackpad_enabled"
internal const val GAMEPAD_HIDE_CONTROLS_PREFERENCE = "gamepad_hide_controls_with_controller"

/** What a controller plugged into or paired with the phone is holding right now. */
internal data class ControllerSnapshot(
    val buttonMask: Int = 0,
    val dpadMask: Int = 0,
    val leftX: Float = 0f,
    val leftY: Float = 0f,
    val rightX: Float = 0f,
    val rightY: Float = 0f,
)

private const val DPAD_UP = 1
private const val DPAD_DOWN = 2
private const val DPAD_LEFT = 4
private const val DPAD_RIGHT = 8
private const val LEFT_TRIGGER_BIT = 6
private const val RIGHT_TRIGGER_BIT = 7
private const val STICK_DEADZONE = 0.12f
private const val TRIGGER_THRESHOLD = 0.5f

/** True for events that come from a game controller rather than the phone's own keys. */
internal fun isGameControllerSource(source: Int): Boolean =
    (source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
        (source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK

/** Bit in the app's canonical button mask for a controller key, or null if it is not a button. */
internal fun controllerButtonBit(keyCode: Int): Int? = when (keyCode) {
    KeyEvent.KEYCODE_BUTTON_A -> 0
    KeyEvent.KEYCODE_BUTTON_B -> 1
    KeyEvent.KEYCODE_BUTTON_X -> 2
    KeyEvent.KEYCODE_BUTTON_Y -> 3
    KeyEvent.KEYCODE_BUTTON_L1 -> 4
    KeyEvent.KEYCODE_BUTTON_R1 -> 5
    KeyEvent.KEYCODE_BUTTON_L2 -> LEFT_TRIGGER_BIT
    KeyEvent.KEYCODE_BUTTON_R2 -> RIGHT_TRIGGER_BIT
    KeyEvent.KEYCODE_BUTTON_SELECT -> 8
    KeyEvent.KEYCODE_BUTTON_START -> 9
    KeyEvent.KEYCODE_BUTTON_THUMBL -> 10
    KeyEvent.KEYCODE_BUTTON_THUMBR -> 11
    KeyEvent.KEYCODE_BUTTON_MODE -> GAMEPAD_GUIDE_BUTTON_INDEX
    else -> null
}

private fun dpadBit(keyCode: Int): Int = when (keyCode) {
    KeyEvent.KEYCODE_DPAD_UP -> DPAD_UP
    KeyEvent.KEYCODE_DPAD_DOWN -> DPAD_DOWN
    KeyEvent.KEYCODE_DPAD_LEFT -> DPAD_LEFT
    KeyEvent.KEYCODE_DPAD_RIGHT -> DPAD_RIGHT
    else -> 0
}

/** Ignore stick drift near the centre and stretch the rest back to the full range. */
internal fun applyStickDeadzone(value: Float): Float {
    val magnitude = abs(value)
    if (magnitude < STICK_DEADZONE) return 0f
    val scaled = ((magnitude - STICK_DEADZONE) / (1f - STICK_DEADZONE)).coerceIn(0f, 1f)
    return if (value < 0f) -scaled else scaled
}

/**
 * Turns a controller's key presses and axis motion into the values the gamepad screen
 * sends to the host. Keeps the held keys between events, so buttons and the analog axes
 * (sticks, triggers and a hat that reports as an axis) combine correctly.
 */
internal class ControllerInputState {
    private var heldButtons = 0
    private var heldDpad = 0
    private var axisButtons = 0
    private var axisDpad = 0
    private var leftX = 0f
    private var leftY = 0f
    private var rightX = 0f
    private var rightY = 0f

    val snapshot: ControllerSnapshot
        get() = ControllerSnapshot(
            heldButtons or axisButtons, heldDpad or axisDpad, leftX, leftY, rightX, rightY,
        )

    /** Returns true when the key belongs to the controller and should not reach Android. */
    fun onKey(keyCode: Int, isDown: Boolean): Boolean {
        val dpad = dpadBit(keyCode)
        if (dpad != 0) {
            heldDpad = if (isDown) heldDpad or dpad else heldDpad and dpad.inv()
            return true
        }
        val bit = controllerButtonBit(keyCode) ?: return false
        heldButtons = if (isDown) heldButtons or (1 shl bit) else heldButtons and (1 shl bit).inv()
        return true
    }

    /** Takes a joystick-motion event. Pass the raw axis readings so this stays testable. */
    fun onAxes(
        x: Float, y: Float, z: Float, rz: Float, rx: Float, ry: Float,
        hatX: Float, hatY: Float,
        leftTrigger: Float, rightTrigger: Float,
        brake: Float, gas: Float,
    ) {
        leftX = applyStickDeadzone(x)
        leftY = applyStickDeadzone(y)
        // Android's standard right stick is Z/Rz; some controllers report it as Rx/Ry instead.
        rightX = applyStickDeadzone(if (abs(z) >= abs(rx)) z else rx)
        rightY = applyStickDeadzone(if (abs(rz) >= abs(ry)) rz else ry)

        axisDpad = (if (hatY < -0.5f) DPAD_UP else 0) or (if (hatY > 0.5f) DPAD_DOWN else 0) or
            (if (hatX < -0.5f) DPAD_LEFT else 0) or (if (hatX > 0.5f) DPAD_RIGHT else 0)

        val leftPull = maxOf(leftTrigger, brake)
        val rightPull = maxOf(rightTrigger, gas)
        axisButtons = (if (leftPull > TRIGGER_THRESHOLD) 1 shl LEFT_TRIGGER_BIT else 0) or
            (if (rightPull > TRIGGER_THRESHOLD) 1 shl RIGHT_TRIGGER_BIT else 0)
    }

    fun onMotion(event: MotionEvent) {
        onAxes(
            event.getAxisValue(MotionEvent.AXIS_X), event.getAxisValue(MotionEvent.AXIS_Y),
            event.getAxisValue(MotionEvent.AXIS_Z), event.getAxisValue(MotionEvent.AXIS_RZ),
            event.getAxisValue(MotionEvent.AXIS_RX), event.getAxisValue(MotionEvent.AXIS_RY),
            event.getAxisValue(MotionEvent.AXIS_HAT_X), event.getAxisValue(MotionEvent.AXIS_HAT_Y),
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER), event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_BRAKE), event.getAxisValue(MotionEvent.AXIS_GAS),
        )
    }

    fun clear() {
        heldButtons = 0; heldDpad = 0; axisButtons = 0; axisDpad = 0
        leftX = 0f; leftY = 0f; rightX = 0f; rightY = 0f
    }
}

/** On-screen touches and a physical controller feed one report: buttons combine, the busier stick wins. */
internal fun mergeControllerInput(
    buttonMask: Int, dpadMask: Int,
    leftX: Float, leftY: Float, rightX: Float, rightY: Float,
    physical: ControllerSnapshot,
): ControllerSnapshot {
    fun reach(x: Float, y: Float) = abs(x) + abs(y)
    val leftPhysical = reach(physical.leftX, physical.leftY) > reach(leftX, leftY)
    val rightPhysical = reach(physical.rightX, physical.rightY) > reach(rightX, rightY)
    return ControllerSnapshot(
        buttonMask or physical.buttonMask,
        dpadMask or physical.dpadMask,
        if (leftPhysical) physical.leftX else leftX,
        if (leftPhysical) physical.leftY else leftY,
        if (rightPhysical) physical.rightX else rightX,
        if (rightPhysical) physical.rightY else rightY,
    )
}

/** True when a physical game controller is attached to the phone right now. */
internal fun hasGameController(): Boolean = InputDevice.getDeviceIds().any { id ->
    InputDevice.getDevice(id)?.let { !it.isVirtual && isGameControllerSource(it.sources) } == true
}
