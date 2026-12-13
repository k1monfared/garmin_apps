package com.k1monfared.metronome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.k1monfared.metronome.AppSettings
import com.k1monfared.metronome.MainViewModel
import com.k1monfared.metronome.VibrationHelp
import com.k1monfared.metronome.VibrationMethod
import com.k1monfared.metronome.adviceFor

/**
 * Finds out why vibration may be silent. It only reads settings and opens the phone's own settings screens,
 * it never changes a phone setting. The one thing it saves is the app's own vibration method.
 */
@Composable
fun VibrationHelpDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { AppSettings(context) }
    var method by remember { mutableIntStateOf(settings.vibrationMethod.ordinal) }
    // Read again each time the dialog opens, so coming back from a settings screen is up to date after reopening.
    val advice = remember { adviceFor(VibrationHelp.read(context)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Vibration help") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("What the phone says", style = MaterialTheme.typography.labelLarge)
                advice.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }

                Text("Method", style = MaterialTheme.typography.labelLarge)
                Text(
                    "How the app labels each buzz. Some phones only let certain labels through. Try each with the test.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Choice(VibrationMethod.entries.map { it.label }, method) {
                    method = it
                    settings.vibrationMethod = VibrationMethod.entries[it]
                }
                Button(onClick = { vm.testVibration() }, Modifier.fillMaxWidth()) { Text("Test vibration") }

                Text("Open the phone's settings", style = MaterialTheme.typography.labelLarge)
                Text("These only open the screens. Nothing is changed for you, and you change things back on the same screen.", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { VibrationHelp.openSoundSettings(context) }, Modifier.fillMaxWidth()) { Text("Sound and vibration") }
                OutlinedButton(onClick = { VibrationHelp.openBatterySettings(context) }, Modifier.fillMaxWidth()) { Text("Battery optimisation") }
                OutlinedButton(onClick = { VibrationHelp.openAppSettings(context) }, Modifier.fillMaxWidth()) { Text("This app's settings") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}
