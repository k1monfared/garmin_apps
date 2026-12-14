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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.k1monfared.metronome.R
import com.k1monfared.metronome.Preset

@Composable
fun PresetsScreen(
    presets: List<Preset>,
    backup: BackupActions,
    onLoad: (String) -> Unit,
    onSend: (String) -> Unit,
    onShare: (String) -> Unit,
    onRename: (String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = backup.importPresets) { Text("Import") }
            TextButton(onClick = backup.exportPresets, enabled = presets.isNotEmpty()) { Text("Export") }
            TextButton(onClick = backup.sharePresets, enabled = presets.isNotEmpty()) { Text("Share") }
        }
        HorizontalDivider()
        if (presets.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "No saved presets yet. Set up a tempo on the Metronome tab and press Save, or import a presets file.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(presets, key = { it.name }) { p ->
                    PresetRow(p, onLoad, onSend, onShare, onRename, onDelete)
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun PresetRow(
    p: Preset,
    onLoad: (String) -> Unit,
    onSend: (String) -> Unit,
    onShare: (String) -> Unit,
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
        IconButton(onClick = { onSend(p.name) }) { Icon(painterResource(R.drawable.ic_send), contentDescription = "Send to watch") }
        Box {
            IconButton(onClick = { menu = true }) { Icon(painterResource(R.drawable.ic_more), contentDescription = "More") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Load into editor") }, onClick = { menu = false; onLoad(p.name) })
                DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; onShare(p.name) })
                DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; onRename(p.name) })
                DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete(p.name) })
            }
        }
    }
}
