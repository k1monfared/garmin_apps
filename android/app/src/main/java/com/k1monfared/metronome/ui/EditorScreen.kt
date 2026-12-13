package com.k1monfared.metronome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.k1monfared.metronome.Limits
import com.k1monfared.metronome.MainViewModel
import com.k1monfared.metronome.Preset
import com.k1monfared.metronome.Side
import kotlin.math.roundToInt

/** The metronome itself: tempo, beats and how the phone sounds. Nothing here needs a watch. */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("DEPRECATION") // the SliderState overload is clumsier for a value the view model owns
@Composable
fun EditorScreen(vm: MainViewModel, p: Preset, activeBeat: Int, modifier: Modifier = Modifier) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Section("Tempo") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.Center) {
                Text("${p.bpm}", style = MaterialTheme.typography.displayLarge)
                Text("  BPM", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 12.dp))
            }
            Slider(
                value = p.bpm.toFloat(),
                onValueChange = { vm.setBpm(it.roundToInt()) },
                valueRange = Limits.BPM_MIN.toFloat()..Limits.BPM_MAX.toFloat(),
                modifier = Modifier.semantics { contentDescription = "Tempo, ${p.bpm} beats per minute" },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                for (d in listOf(-10, -1, 1, 10)) {
                    OutlinedButton(onClick = { vm.setBpm(p.bpm + d) }) { Text(if (d > 0) "+$d" else "$d") }
                }
            }
        }

        Section("Beats per bar") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                OutlinedButton(onClick = { vm.setBeats(p.beats - 1) }, enabled = p.beats > Limits.BEATS_MIN) { Text("-") }
                Text("${p.beats}", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                OutlinedButton(onClick = { vm.setBeats(p.beats + 1) }, enabled = p.beats < Limits.BEATS_MAX) { Text("+") }
            }
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                p.pattern.forEachIndexed { i, state -> BeatDot(i, state, i == activeBeat) { vm.cycleBeat(i) } }
            }
            Text(
                "Tap a beat to change it: filled is the accent, half filled is a normal beat, empty is silent.",
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Section("Sound on this phone") {
            SoundSettings(vm, Side.PHONE, p.phone)
        }
    }
}
