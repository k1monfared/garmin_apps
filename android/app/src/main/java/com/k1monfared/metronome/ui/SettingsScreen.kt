package com.k1monfared.metronome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.k1monfared.metronome.AppSettings
import com.k1monfared.metronome.BuildConfig
import com.k1monfared.metronome.FlashSettings
import com.k1monfared.metronome.KeepOn
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.k1monfared.metronome.MainViewModel
import com.k1monfared.metronome.R
import com.k1monfared.metronome.VibrationMethod

/** The app's name and version, vibration tests and help, the colors and mode of the lights, and settings files. */
@Composable
fun SettingsScreen(vm: MainViewModel, flash: FlashSettings, backup: BackupActions, modifier: Modifier = Modifier) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Section("About") {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
            Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium)
        }
        Section("Vibration") {
            val context = LocalContext.current
            val app = remember { AppSettings(context) }
            var method by remember { mutableStateOf(app.vibrationMethod) }
            DisposableEffect(app) { onDispose(app.observe { method = it }) }
            Text("How the phone is asked to vibrate", style = MaterialTheme.typography.labelLarge)
            Choice(VibrationMethod.entries.map { it.label }, method.ordinal) { app.vibrationMethod = VibrationMethod.entries[it] }
            Text(method.about, style = MaterialTheme.typography.bodySmall)
            Text(
                "Phones differ in which of these they let through. Press Test vibration after each choice and keep the one you feel.",
                style = MaterialTheme.typography.bodySmall,
            )
            var help by remember { mutableStateOf(false) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { vm.testVibration() }) { Text("Test vibration") }
                OutlinedButton(onClick = { help = true }) { Text("Vibration help") }
            }
            if (help) VibrationHelpDialog(vm) { help = false }
        }
        Section("Screen") {
            val app = LocalContext.current.applicationContext as com.k1monfared.metronome.MetronomeApplication
            val screen by app.screenStore.settings.collectAsStateWithLifecycle()
            Text("Keep the screen on", style = MaterialTheme.typography.labelLarge)
            Choice(KeepOn.entries.map { it.label }, screen.keepOn.ordinal) { i -> app.screenStore.update { it.copy(keepOn = KeepOn.entries[i]) } }
            Text("Never leaves it to the phone's own screen timeout.", style = MaterialTheme.typography.bodySmall)
            Text("While it is kept on", style = MaterialTheme.typography.labelLarge)
            Choice(listOf("Normal brightness", "Dimmed"), if (screen.dim) 1 else 0) { i -> app.screenStore.update { it.copy(dim = i == 1) } }
        }
        FlashSection(vm, flash)
        Section("Backup") {
            Text(
                "Save the lights and vibration settings to a file, or load them from one. Presets are exported on the Presets tab.",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = backup.exportSettings) { Text("Export settings") }
                OutlinedButton(onClick = backup.importSettings) { Text("Import settings") }
            }
        }
    }
}
