package com.k1monfared.metronome.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.k1monfared.metronome.Preset

@Composable
fun PresetsScreen(
    presets: List<Preset>,
    onLoad: (String) -> Unit,
    onSend: (String) -> Unit,
    onRename: (String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (presets.isEmpty()) {
        Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(
                "No saved presets yet. Set up a tempo on the Editor tab and press Save.",
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        return
    }
    LazyColumn(modifier.fillMaxSize()) {
        items(presets, key = { it.name }) { p ->
            PresetRow(p, onLoad, onSend, onRename, onDelete)
            HorizontalDivider()
        }
    }
}

@Composable
private fun PresetRow(
    p: Preset,
    onLoad: (String) -> Unit,
    onSend: (String) -> Unit,
    onRename: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable { onLoad(p.name) }.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(p.name, style = MaterialTheme.typography.titleMedium)
            Text(presetSummary(p), style = MaterialTheme.typography.bodyMedium)
        }
        TextButton(onClick = { onSend(p.name) }) { Text("Send") }
        Box {
            TextButton(onClick = { menu = true }) { Text("More") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Load into editor") }, onClick = { menu = false; onLoad(p.name) })
                DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; onRename(p.name) })
                DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete(p.name) })
            }
        }
    }
}
