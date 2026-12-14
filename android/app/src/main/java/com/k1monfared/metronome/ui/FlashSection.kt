package com.k1monfared.metronome.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.k1monfared.metronome.FLASH_PALETTE
import com.k1monfared.metronome.FlashSettings
import com.k1monfared.metronome.MainViewModel
import com.k1monfared.metronome.SCREEN_MS_OPTIONS
import com.k1monfared.metronome.TorchMode

/** The color names for the palette, in the same order, for screen readers. */
val FLASH_NAMES = listOf("Orange", "Red", "Pink", "Purple", "Indigo", "Blue", "Cyan", "Green", "Yellow", "White")

/** [pulse] is a short flash that starts at the beat and fades, for the screen. [color] is the last beat's color, the circles keep it until the next beat. Read both while drawing. */
@Stable
class BeatFlash {
    val pulse = Animatable(0f)
    var color by mutableStateOf(Color.Transparent)

    /** Starts a flash of [c] that fades out over [ms] milliseconds. */
    suspend fun fire(c: Color, ms: Int) {
        color = c
        pulse.snapTo(1f)
        pulse.animateTo(0f, tween(ms))
    }
}

/** The colors of the beat lights and how often the camera light blinks. The on and off buttons are on the Metronome tab. */
@Composable
fun FlashSection(vm: MainViewModel, s: FlashSettings) {
    Section("Lights") {
        Text("Accent beat color", style = MaterialTheme.typography.labelLarge)
        Swatches(s.accentColor) { c -> vm.setFlash { it.copy(accentColor = c) } }
        Text("Normal beat color", style = MaterialTheme.typography.labelLarge)
        Swatches(s.normalColor) { c -> vm.setFlash { it.copy(normalColor = c) } }
        Text("Screen flash lasts", style = MaterialTheme.typography.labelLarge)
        Choice(SCREEN_MS_OPTIONS.map { "${it} ms" }, SCREEN_MS_OPTIONS.indexOf(s.screenMs)) { i ->
            vm.setFlash { it.copy(screenMs = SCREEN_MS_OPTIONS[i]) }
        }
        Text("Camera light blinks on", style = MaterialTheme.typography.labelLarge)
        Choice(TorchMode.entries.filter { it != TorchMode.OFF }.map { it.label }, maxOf(s.torch.ordinal - 1, 0)) { i ->
            vm.setFlash { it.copy(torch = TorchMode.entries[i + 1]) }
        }
        Text(
            "Turn the circles, screen and camera light on with the buttons on the Metronome tab. They work while the phone metronome plays. The camera light also works with the screen off, and blinks briefly so it stays cool. Flashing lights can trigger seizures in some people, and fast tempos flash fast.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun Swatches(selected: Int, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        FLASH_PALETTE.forEachIndexed { i, argb ->
            val on = argb == selected
            Row(
                Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .background(Color(argb), CircleShape)
                    .border(
                        if (on) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        CircleShape,
                    )
                    .clickable { onPick(argb) }
                    .semantics { contentDescription = FLASH_NAMES[i] + if (on) ", chosen" else "" },
            ) {}
        }
    }
}
