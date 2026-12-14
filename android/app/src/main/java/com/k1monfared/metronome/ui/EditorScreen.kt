package com.k1monfared.metronome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
    }
}
