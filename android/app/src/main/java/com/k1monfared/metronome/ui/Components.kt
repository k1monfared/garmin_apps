package com.k1monfared.metronome.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.k1monfared.metronome.Limits
import com.k1monfared.metronome.MainViewModel
import com.k1monfared.metronome.Side
import com.k1monfared.metronome.Sound

@Composable
fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        content()
    }
}

@Composable
fun Choice(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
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
fun Dropdown(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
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

/** Sound, tones and vibration for one device. Tone pickers show only with a beep, strength only with vibration. */
@Composable
fun SoundSettings(vm: MainViewModel, side: Side, sound: Sound) {
    Choice(Limits.FEEDBACKS, sound.feedback) { vm.setFeedback(side, it) }
    if (sound.beeps) {
        Dropdown("Accent beep", Limits.TONES, sound.primaryTone) { vm.setPrimaryTone(side, it) }
        Dropdown("Normal beep", Limits.TONES, sound.secondaryTone) { vm.setSecondaryTone(side, it) }
    }
    if (sound.vibrates) {
        Text("Vibration strength", style = MaterialTheme.typography.labelLarge)
        Choice(Limits.VIBRATIONS.map { "$it%" }, Limits.VIBRATIONS.indexOf(sound.vibration)) {
            vm.setVibration(side, Limits.VIBRATIONS[it])
        }
    }
}

/**
 * A beat: filled for the accent, left half filled for a normal beat, outline only for silent.
 * A ring around it marks the beat that just played.
 */
@Composable
fun BeatDot(index: Int, state: Int, active: Boolean, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(48.dp)
            .clickable(onClick = onClick)
            .semantics { contentDescription = beatDescription(index, state) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(44.dp)) {
            val r = 18.dp.toPx()
            val center = Offset(size.width / 2, size.height / 2)
            when (state) {
                2 -> drawCircle(color, r, center)
                1 -> {
                    val half = Path().apply {
                        addRect(androidx.compose.ui.geometry.Rect(center.x - r, center.y - r, center.x, center.y + r))
                    }
                    clipPath(half) { drawCircle(color, r, center) }
                }
            }
            drawCircle(color, r - 1.5.dp.toPx(), center, style = Stroke(width = 3.dp.toPx()))
            if (active) drawCircle(color, r + 4.dp.toPx(), center, style = Stroke(width = 3.dp.toPx()))
        }
    }
}

/** A small wrist watch, drawn in code so it follows the text colour and needs no icon library. */
@Composable
fun WatchIcon(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface, size: Dp = 24.dp) {
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val line = 2f * u
        // Straps above and below the face.
        drawRoundRect(color, Offset(8f * u, 1f * u), Size(8f * u, 5f * u), CornerRadius(1.5f * u))
        drawRoundRect(color, Offset(8f * u, 18f * u), Size(8f * u, 5f * u), CornerRadius(1.5f * u))
        // Face.
        drawRoundRect(color, Offset(5f * u, 5f * u), Size(14f * u, 14f * u), CornerRadius(4f * u), style = Stroke(line))
        // Hands.
        drawLine(color, Offset(12f * u, 12f * u), Offset(12f * u, 8.5f * u), line, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(color, Offset(12f * u, 12f * u), Offset(14.5f * u, 13.5f * u), line, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    }
}
