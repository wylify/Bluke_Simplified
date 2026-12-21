package dev.arnv.bluke

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

/**
 * A Material 3 slider driven by an external [value], built on [SliderState] because the
 * value/onValueChange overload of [Slider] is deprecated.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValueSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
) {
    val state = remember(valueRange, steps) { SliderState(value, steps, valueRange) }
    LaunchedEffect(value, state) {
        if (state.value != value) state.value = value
    }
    Slider(state = state, onValueChange = onValueChange, modifier = modifier)
}
