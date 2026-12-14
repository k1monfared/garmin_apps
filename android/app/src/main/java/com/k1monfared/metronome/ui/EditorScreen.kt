package com.k1monfared.metronome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.k1monfared.metronome.FlashSettings
import com.k1monfared.metronome.MainViewModel
import com.k1monfared.metronome.Preset
import com.k1monfared.metronome.Side

/** The metronome itself: tempo, beats and how the phone sounds. Nothing here needs a watch. */
@Composable
fun EditorScreen(vm: MainViewModel, p: Preset, activeBeat: Int, flash: BeatFlash?, flashSettings: FlashSettings, modifier: Modifier = Modifier) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        TempoSection(vm, p.bpm)
        BeatsSection(vm, p, activeBeat, flash)
        Section("Feedback on this phone") {
            SoundSettings(vm, Side.PHONE, p.phone, flashSettings)
        }
        Reveal(activeBeat >= 0) { LandOnBeat(vm) }
    }
}

/** Small shifts of the beat while it plays, to land it on the beat of another song. */
@Composable
private fun LandOnBeat(vm: MainViewModel) {
    Section("Land on the beat") {
        Text("Starting with another song playing? Tap until the clicks fall on its beat. Later holds the next click back, earlier brings it forward. This phone only.", style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (d in listOf(-20, -5, 5, 20)) {
                OutlinedButton(
                    onClick = { vm.shiftBeat(d) },
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(0.dp),
                ) { Text(if (d > 0) "+$d ms" else "$d ms", maxLines = 1) }
            }
        }
    }
}
