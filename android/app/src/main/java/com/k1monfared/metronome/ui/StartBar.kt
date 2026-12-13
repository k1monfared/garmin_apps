package com.k1monfared.metronome.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.k1monfared.metronome.LinkStatus
import com.k1monfared.metronome.StartTarget
import com.k1monfared.metronome.WatchDevice
import com.k1monfared.metronome.noTargetReason

/**
 * The bottom bar. Start plays on the phone, hold it to choose phone, watch or both. The watch button
 * sends the preset to the watches. Save keeps the preset.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StartBar(
    running: Boolean,
    onStart: () -> Unit,
    onMore: () -> Unit,
    onSend: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            // A Surface with combinedClickable, because a Button cannot tell a long press from a tap.
            Surface(
                color = if (running) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                contentColor = if (running) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .weight(2f)
                    .heightIn(min = 56.dp)
                    .semantics { contentDescription = if (running) "Stop. Hold for more options." else "Start. Hold to choose phone, watch or both." }
                    .combinedClickable(
                        onClick = onStart,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (!running) onMore()
                        },
                    ),
            ) {
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Text(if (running) "Stop" else "Start", style = MaterialTheme.typography.titleLarge, color = LocalContentColor.current)
                }
            }
            FilledTonalButton(onClick = onSend, Modifier.heightIn(min = 56.dp).semantics { contentDescription = "Send to watch" }) {
                WatchIcon(color = LocalContentColor.current)
            }
            OutlinedButton(onClick = onSave, Modifier.heightIn(min = 56.dp).semantics { contentDescription = "Save preset" }) {
                SaveIcon(color = LocalContentColor.current)
            }
        }
        // Always shown, only the words change, so the buttons above never move.
        Text(
            if (running) "Playing. Tap Stop to stop everything." else "Hold Start to play on the phone, the watch or both.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** The long press menu: where to play, and with several watches, which ones. */
@Composable
fun StartDialog(
    link: LinkStatus,
    devices: List<WatchDevice>,
    selected: Set<Long>,
    onPick: (StartTarget) -> Unit,
    onToggleWatch: (Long) -> Unit,
    onAllWatches: () -> Unit,
    onDismiss: () -> Unit,
) {
    val watchProblem = noTargetReason(link, devices, selected)
    val several = devices.count { it.canReceive } > 1
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Start on") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onPick(StartTarget.PHONE) }, Modifier.fillMaxWidth()) { Text("Phone only") }
                FilledTonalButton(onClick = { onPick(StartTarget.WATCH) }, Modifier.fillMaxWidth(), enabled = watchProblem == null) {
                    WatchIcon(color = LocalContentColor.current)
                    Text("  Watch only")
                }
                FilledTonalButton(onClick = { onPick(StartTarget.BOTH) }, Modifier.fillMaxWidth(), enabled = watchProblem == null) {
                    WatchIcon(color = LocalContentColor.current)
                    Text("  Phone and watch together")
                }
                if (watchProblem != null) {
                    Text(watchProblem, style = MaterialTheme.typography.bodySmall)
                }
                if (several) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Watches", style = MaterialTheme.typography.labelLarge)
                        TextButton(onClick = onAllWatches) { Text("All") }
                    }
                    devices.filter { it.canReceive }.forEach { d ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = d.id in selected, onCheckedChange = { onToggleWatch(d.id) })
                            Text(d.name, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
