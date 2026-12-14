package com.k1monfared.metronome.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.semantics.contentDescription as cd
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.k1monfared.metronome.FlashSettings
import com.k1monfared.metronome.Limits
import com.k1monfared.metronome.MainViewModel
import com.k1monfared.metronome.Side
import com.k1monfared.metronome.Preset
import com.k1monfared.metronome.Sound
import kotlin.math.roundToInt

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
fun Dropdown(label: String, options: List<String>, selected: Int, onClosed: () -> Unit = {}, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Box {
            OutlinedButton(onClick = { open = true }) { Text(options[selected]) }
            DropdownMenu(expanded = open, onDismissRequest = { open = false; onClosed() }) {
                options.forEachIndexed { i, name ->
                    DropdownMenuItem(text = { Text(name) }, onClick = { open = false; onSelect(i) })
                }
            }
        }
    }
}

/** On and off buttons, tones and vibration strength for one device. Tone pickers show only with sound, strength only with vibration. */
@Composable
fun SoundSettings(vm: MainViewModel, side: Side, sound: Sound, lights: FlashSettings? = null) {
    FeedbackToggles(vm, side, sound, lights)
    OptionGroup(sound.beeps) {
        val names = if (side == Side.PHONE) Limits.PHONE_TONES else Limits.WATCH_TONES
        Dropdown("Accent sound", names, sound.primaryTone, onClosed = { vm.previewCurrent(side, true) }) { vm.setPrimaryTone(side, it) }
        Dropdown("Normal sound", names, sound.secondaryTone, onClosed = { vm.previewCurrent(side, false) }) { vm.setSecondaryTone(side, it) }
        if (side == Side.WATCH) {
            Text("These are the watch's own sounds, they cannot be played on the phone.", style = MaterialTheme.typography.bodySmall)
        }
    }
    OptionGroup(sound.vibrates) {
        Text("Vibration strength", style = MaterialTheme.typography.labelLarge)
        Choice(Limits.VIBRATIONS.map { "$it%" }, Limits.VIBRATIONS.indexOf(sound.vibration)) {
            vm.setVibration(side, Limits.VIBRATIONS[it])
        }
    }
}

/** True from the moment a finger lands on a control that uses sideways drags until it lifts. See swipeToChangeTab. */
object SidewaysDrag {
    @Volatile var claimed = false
}

/** Marks touches on this control as its own, so the tab swipe leaves them alone. */
fun Modifier.claimsTouches(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        SidewaysDrag.claimed = true
        do {
            val e = awaitPointerEvent(PointerEventPass.Initial)
        } while (e.changes.any { it.pressed })
        SidewaysDrag.claimed = false
    }
}

/** How many dots go on each row: up to 8 on one row, from 9 two rows with the top one holding the extra dot. */
fun dotRows(count: Int): List<Int> =
    if (count <= 8) listOf(count) else listOf((count + 1) / 2, count / 2)

/** The tempo readout, slider and fine buttons. Used on the Metronome and Watch tabs, it is one shared tempo. */
@Suppress("DEPRECATION") // the SliderState overload is clumsier for a value the view model owns
@Composable
fun TempoSection(vm: MainViewModel, bpm: Int) {
    var typing by remember { mutableStateOf(false) }
    if (typing) BpmDialog(bpm, { typing = false }) { vm.setBpm(it); typing = false }
    Section("Tempo") {
        Row(
            Modifier.fillMaxWidth().clickable(onClickLabel = "Type an exact tempo") { typing = true },
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text("$bpm", style = MaterialTheme.typography.displayLarge)
            Text("  BPM", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 12.dp))
        }
        // Inset from both edges so it is easy to grab away from the rounded corners and the back gesture.
        Slider(
            value = bpm.toFloat(),
            onValueChange = { vm.setBpm(it.roundToInt()) },
            valueRange = Limits.BPM_MIN.toFloat()..Limits.BPM_MAX.toFloat(),
            modifier = Modifier.padding(horizontal = 24.dp).claimsTouches().semantics { contentDescription = "Tempo, $bpm beats per minute" },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (d in listOf(-10, -5, -1, 1, 5, 10)) {
                OutlinedButton(
                    onClick = { vm.setBpm(bpm + d) },
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(0.dp),
                ) { Text(if (d > 0) "+$d" else "$d", maxLines = 1) }
            }
        }
    }
}

/** Beats per bar and the dots that set each beat. [activeBeat] is ringed while playing. */
@Composable
fun BeatsSection(vm: MainViewModel, p: Preset, activeBeat: Int, flash: BeatFlash? = null) {
    Section("Beats per bar") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(onClick = { vm.setBeats(p.beats - 1) }, enabled = p.beats > Limits.BEATS_MIN) { Text("-") }
            Text("${p.beats}", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            OutlinedButton(onClick = { vm.setBeats(p.beats + 1) }, enabled = p.beats < Limits.BEATS_MAX) { Text("+") }
        }
        var next = 0
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (n in dotRows(p.beats)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(n) {
                        val i = next++
                        BeatDot(i, p.pattern[i], i == activeBeat, flash) { vm.cycleBeat(i) }
                    }
                }
            }
        }
        Text(
            "Tap a beat to change it: filled is the accent, half filled is a normal beat, empty is silent.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/**
 * A beat: filled for the accent, left half filled for a normal beat, outline only for silent.
 * A ring around it marks the beat that just played.
 */
@Composable
fun BeatDot(index: Int, state: Int, active: Boolean, flash: BeatFlash? = null, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(42.dp)
            .clickable(onClick = onClick)
            .semantics { contentDescription = beatDescription(index, state) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(42.dp)) {
            val r = 15.dp.toPx()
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
            if (active) drawCircle(color, r + 3.dp.toPx(), center, style = Stroke(width = 3.dp.toPx()))
            // The beat's own color, kept on until the next beat takes over.
            // A silent beat gets only the ring, it never lights up.
            if (active && flash != null && state != 0) drawCircle(flash.color, r + 3.dp.toPx(), center)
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

/** A phone, drawn in code like [WatchIcon]: a rounded body with a small speaker slot. */
@Composable
fun PhoneIcon(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface, size: Dp = 24.dp) {
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 24f
        drawRoundRect(color, Offset(6f * u, 2f * u), Size(12f * u, 20f * u), CornerRadius(3f * u), style = Stroke(2f * u))
        drawLine(color, Offset(10.5f * u, 19f * u), Offset(13.5f * u, 19f * u), 2f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    }
}

/** A floppy disk, drawn in code like [WatchIcon], for Save. */
@Composable
fun SaveIcon(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface, size: Dp = 24.dp) {
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val line = 2f * u
        // Body with a cut corner.
        val body = Path().apply {
            moveTo(4f * u, 3f * u); lineTo(17f * u, 3f * u); lineTo(21f * u, 7f * u)
            lineTo(21f * u, 21f * u); lineTo(4f * u, 21f * u); close()
        }
        drawPath(body, color, style = Stroke(line, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        // Shutter at the top, label at the bottom.
        drawRect(color, Offset(8f * u, 3f * u), Size(7f * u, 5f * u))
        drawRoundRect(color, Offset(7f * u, 13f * u), Size(10f * u, 8f * u), CornerRadius(1f * u), style = Stroke(line))
    }
}

/** Type an exact tempo. Accepts only digits, and OK stays off until the number is within the limits. */
@Composable
fun BpmDialog(current: Int, onDismiss: () -> Unit, onSet: (Int) -> Unit) {
    var text by remember { mutableStateOf(current.toString()) }
    val value = text.toIntOrNull()
    val valid = value != null && value in Limits.BPM_MIN..Limits.BPM_MAX
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Exact tempo") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter(Char::isDigit).take(3) },
                label = { Text("BPM, ${Limits.BPM_MIN} to ${Limits.BPM_MAX}") },
                isError = !valid,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (valid) onSet(value!!) }),
            )
        },
        confirmButton = { TextButton(onClick = { onSet(value!!) }, enabled = valid) { Text("Set") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
