package com.k1monfared.metronome.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.k1monfared.metronome.Limits
import com.k1monfared.metronome.MainViewModel
import com.k1monfared.metronome.Preset
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Suppress("DEPRECATION") // the SliderState overload is clumsier for a value the view model owns
@Composable
fun EditorScreen(vm: MainViewModel, p: Preset, modifier: Modifier = Modifier) {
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
                p.pattern.forEachIndexed { i, state -> BeatDot(i, state) { vm.cycleBeat(i) } }
            }
            Text(
                "Tap a beat to change it: filled is the accent, half filled is a normal beat, empty is silent.",
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Section("Sound on the watch") {
            Choice(Limits.FEEDBACKS, p.feedback, { vm.setFeedback(it) })
            if (p.feedback != 1) {
                Dropdown("Accent beep", Limits.TONES, p.primaryTone) { vm.setPrimaryTone(it) }
                Dropdown("Normal beep", Limits.TONES, p.secondaryTone) { vm.setSecondaryTone(it) }
            }
            if (p.feedback != 0) {
                Text("Vibration strength", style = MaterialTheme.typography.labelLarge)
                Choice(Limits.VIBRATIONS.map { "$it%" }, Limits.VIBRATIONS.indexOf(p.vibration), { vm.setVibration(Limits.VIBRATIONS[it]) })
            }
        }

        Section("Watch buttons") {
            Text("Tempo change per UP or DOWN press", style = MaterialTheme.typography.labelLarge)
            Choice(Limits.STEPS.map { "$it" }, Limits.STEPS.indexOf(p.step), { vm.setStep(Limits.STEPS[it]) })
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        content()
    }
}

@Composable
private fun Choice(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        labels.forEachIndexed { i, label ->
            SegmentedButton(
                selected = i == selected,
                onClick = { onSelect(i) },
                shape = SegmentedButtonDefaults.itemShape(i, labels.size),
            ) { Text(label) }
        }
    }
}

@Composable
private fun Dropdown(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Box {
            OutlinedButton(onClick = { open = true }) { Text(options[selected]) }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEachIndexed { i, name ->
                    DropdownMenuItem(text = { Text(name) }, onClick = { open = false; onSelect(i) })
                }
            }
        }
    }
}

/** A beat: filled for the accent, left half filled for a normal beat, outline only for silent. */
@Composable
private fun BeatDot(index: Int, state: Int, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(48.dp)
            .clickable(onClick = onClick)
            .semantics { contentDescription = beatDescription(index, state) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(36.dp)) {
            val r = size.minDimension / 2
            val center = Offset(r, r)
            when (state) {
                2 -> drawCircle(color, r, center)
                1 -> {
                    val half = Path().apply { addRect(androidx.compose.ui.geometry.Rect(0f, 0f, r, size.height)) }
                    clipPath(half) { drawCircle(color, r, center) }
                }
            }
            drawCircle(color, r - 1.5.dp.toPx(), center, style = Stroke(width = 3.dp.toPx()))
        }
    }
}

@Composable
fun EditorActions(vm: MainViewModel, onSave: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { vm.sendCurrent() }, Modifier.fillMaxWidth()) { Text("Send to watch") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { vm.startWatch() }, Modifier.weight(1f)) { Text("Start") }
            FilledTonalButton(onClick = { vm.stopWatch() }, Modifier.weight(1f)) { Text("Stop") }
            OutlinedButton(onClick = onSave, Modifier.weight(1f)) { Text("Save") }
        }
    }
}
