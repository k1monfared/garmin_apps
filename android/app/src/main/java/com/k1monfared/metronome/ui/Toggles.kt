package com.k1monfared.metronome.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.k1monfared.metronome.FlashSettings
import com.k1monfared.metronome.MainViewModel
import com.k1monfared.metronome.R
import com.k1monfared.metronome.Side
import com.k1monfared.metronome.Sound
import com.k1monfared.metronome.TorchMode

/** One round on or off button with its icon and a short label under it. The icon shows a slash when it is off. */
@Composable
fun FeedbackToggle(label: String, on: Boolean, @DrawableRes onIcon: Int, @DrawableRes offIcon: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        FilledIconToggleButton(
            checked = on,
            onCheckedChange = { onClick() },
            modifier = Modifier.semantics {
                contentDescription = label
                stateDescription = if (on) "On" else "Off"
            },
        ) {
            Icon(painterResource(if (on) onIcon else offIcon), contentDescription = null)
        }
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
    }
}

/**
 * Sound and vibration for a device, and when [lights] is given also the three ways the phone lights up:
 * the beat circles, the screen and the camera light. Each one is its own button.
 */
@Composable
fun FeedbackToggles(vm: MainViewModel, side: Side, sound: Sound, lights: FlashSettings? = null) {
    // Five buttons in equal cells, so a longer label never moves its neighbours. Two buttons sit together in the middle.
    val spread = if (lights != null) Arrangement.Start else Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = spread) {
        val cell = if (lights != null) Modifier.weight(1f) else Modifier.width(72.dp)
        FeedbackToggle("Sound", sound.beeps, R.drawable.ic_sound, R.drawable.ic_sound_off, cell) { vm.toggleSound(side) }
        FeedbackToggle("Vibrate", sound.vibrates, R.drawable.ic_vibrate, R.drawable.ic_vibrate_off, cell) { vm.toggleVibration(side) }
        if (lights != null) {
            FeedbackToggle("Circles", lights.lightUpDots, R.drawable.ic_circles, R.drawable.ic_circles_off, cell) { vm.toggleCircles() }
            FeedbackToggle("Screen", lights.flashScreen, R.drawable.ic_screen, R.drawable.ic_screen_off, cell) { vm.toggleScreen() }
            val light = when (lights.torch) { TorchMode.OFF -> "Light"; TorchMode.EVERY -> "All beats"; TorchMode.ACCENT -> "Accent" }
            FeedbackToggle(light, lights.torch != TorchMode.OFF, R.drawable.ic_light, R.drawable.ic_light_off, cell) { vm.toggleTorch() }
        }
    }
}
