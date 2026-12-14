package com.k1monfared.metronome.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.k1monfared.metronome.LinkStatus
import com.k1monfared.metronome.Limits
import com.k1monfared.metronome.MainViewModel
import com.k1monfared.metronome.Preset
import com.k1monfared.metronome.Side
import com.k1monfared.metronome.WatchDevice
import com.k1monfared.metronome.WatchState

/** Everything about the watches: which ones, how they sound, and the button that sends the preset. */
@Composable
fun WatchScreen(
    vm: MainViewModel,
    p: Preset,
    link: LinkStatus,
    devices: List<WatchDevice>,
    states: Map<Long, WatchState>,
    selected: Set<Long>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Section("Watches") {
            Text(statusText(link, devices), style = MaterialTheme.typography.bodyLarge)
            // With one watch there is nothing to choose. With several, tick the ones to send to.
            val several = devices.count { it.canReceive } > 1
            if (several) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Send to", style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { vm.selectAllWatches() }) { Text("All watches") }
                }
            }
            Text("The watch uses the tempo and beats from the Metronome tab.", style = MaterialTheme.typography.bodySmall)
            val follow by vm.followWatch.collectAsStateWithLifecycle()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Watch follows the phone", style = MaterialTheme.typography.labelLarge)
                    Text("Every change here is sent to the watch by itself, so the phone is the remote control. Turn it off to send by hand.", style = MaterialTheme.typography.bodySmall)
                }
                androidx.compose.material3.Switch(checked = follow, onCheckedChange = { vm.setFollowWatch(it) })
            }
            devices.forEach { d -> WatchRow(d, states[d.id], selected = d.id in selected, choosable = several && d.canReceive) { vm.toggleWatch(d.id) } }
        }

        Section("Sound on the watch") {
            SoundSettings(vm, Side.WATCH, p.watch)
        }

        Section("Watch buttons") {
            Text("Tempo change per UP or DOWN press", style = MaterialTheme.typography.labelLarge)
            Choice(Limits.STEPS.map { "$it" }, Limits.STEPS.indexOf(p.step)) { vm.setStep(Limits.STEPS[it]) }
        }
    }
}

@Composable
private fun WatchRow(d: WatchDevice, state: WatchState?, selected: Boolean, choosable: Boolean, onToggle: () -> Unit) {
    val base = Modifier.fillMaxWidth()
    Row(
        (if (choosable) base.clickable(onClick = onToggle) else base).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (choosable) Checkbox(checked = selected, onCheckedChange = { onToggle() })
        Column(Modifier.weight(1f)) {
            Text(d.name, style = MaterialTheme.typography.titleMedium)
            Text(watchLine(d, state), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
