package com.k1monfared.metronome.ui

import com.k1monfared.metronome.LinkStatus
import com.k1monfared.metronome.Preset
import com.k1monfared.metronome.WatchState
import org.junit.Assert.assertEquals
import org.junit.Test

class LabelsTest {
    @Test fun summaryPlural() {
        assertEquals("120 BPM, 4 beats", presetSummary(Preset.default().copy(bpm = 120)))
    }

    @Test fun summarySingular() {
        assertEquals("60 BPM, 1 beat", presetSummary(Preset.default().copy(bpm = 60, beats = 1, pattern = listOf(2))))
    }

    @Test fun statusTextForEachState() {
        assertEquals("Garmin Connect is not installed.", statusText(LinkStatus.Unavailable("Garmin Connect is not installed."), null))
        assertEquals("No watch connected", statusText(LinkStatus.NoWatch, null))
        assertEquals("Looking for the watch", statusText(LinkStatus.Searching, null))
        assertEquals("Metronome not installed on Fenix", statusText(LinkStatus.AppMissing("Fenix"), null))
        assertEquals("Connected to Fenix", statusText(LinkStatus.Ready("Fenix"), null))
    }

    @Test fun statusTextIncludesWatchState() {
        val ready = LinkStatus.Ready("Fenix")
        assertEquals("Connected to Fenix, watch running at 120 BPM", statusText(ready, WatchState(true, 120, 4)))
        assertEquals("Connected to Fenix, watch stopped", statusText(ready, WatchState(false, 120, 4)))
    }

    @Test fun beatDescriptions() {
        assertEquals("Beat 1, accent. Tap to change.", beatDescription(0, 2))
        assertEquals("Beat 2, normal. Tap to change.", beatDescription(1, 1))
        assertEquals("Beat 3, silent. Tap to change.", beatDescription(2, 0))
    }
}
