package com.k1monfared.metronome.ui

import com.k1monfared.metronome.LinkStatus
import com.k1monfared.metronome.Preset
import com.k1monfared.metronome.WatchState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelsTest {
    @Test fun summaryPlural() {
        assertEquals("120 BPM, 4 beats", presetSummary(Preset.default().copy(bpm = 120)))
    }

    @Test fun summarySingular() {
        assertEquals("60 BPM, 1 beat", presetSummary(Preset.default().copy(bpm = 60, beats = 1, pattern = listOf(2))))
    }

    private fun w(id: Long, connected: Boolean = true, installed: Boolean? = true) =
        com.k1monfared.metronome.WatchDevice(id, "W$id", connected, installed)

    @Test fun statusTextForEachState() {
        val bad = LinkStatus.Unavailable("Garmin Connect is not installed.")
        assertEquals("Garmin Connect is not installed.", statusText(bad, emptyList()))
        assertEquals("Looking for Garmin Connect", statusText(LinkStatus.Searching, emptyList()))
        assertEquals("No watch is paired in Garmin Connect.", statusText(LinkStatus.Ready, emptyList()))
        assertEquals("No watch is connected.", statusText(LinkStatus.Ready, listOf(w(1, connected = false))))
        assertEquals("Connected to W1.", statusText(LinkStatus.Ready, listOf(w(1), w(2, connected = false))))
        assertEquals("2 watches are connected.", statusText(LinkStatus.Ready, listOf(w(1), w(2))))
    }

    @Test fun watchLines() {
        assertEquals("Not connected", watchLine(w(1, connected = false), null))
        assertEquals("Connected, Garmin Connect cannot see the metronome app here", watchLine(w(1, installed = false), null))
        assertEquals("Connected", watchLine(w(1), null))
        assertEquals("Connected, running at 120 BPM", watchLine(w(1), WatchState(true, 120, 4)))
        assertEquals("Connected, stopped", watchLine(w(1), WatchState(false, 120, 4)))
    }

    @Test fun beatDescriptions() {
        assertEquals("Beat 1, accent. Tap to change.", beatDescription(0, 2))
        assertEquals("Beat 2, normal. Tap to change.", beatDescription(1, 1))
        assertEquals("Beat 3, silent. Tap to change.", beatDescription(2, 0))
    }

    @Test fun dotRowsAreOneRowUpToEightThenTwoWithTheExtraOnTop() {
        for (n in 1..8) assertEquals(listOf(n), dotRows(n))
        assertEquals(listOf(5, 4), dotRows(9))
        assertEquals(listOf(5, 5), dotRows(10))
        assertEquals(listOf(6, 5), dotRows(11))
        assertEquals(listOf(8, 8), dotRows(16))
    }

    @Test fun vibrationAdviceNamesWhatMayBlockIt() {
        val ok = com.k1monfared.metronome.VibrationCheck(true, true, false, true)
        assertEquals(1, com.k1monfared.metronome.adviceFor(ok).size)
        assertTrue(com.k1monfared.metronome.adviceFor(ok)[0].startsWith("Nothing suspicious"))
        val all = ok.copy(hapticFeedbackOn = false, ringerSilent = true, batteryUnrestricted = false)
        assertEquals(3, com.k1monfared.metronome.adviceFor(all).size)
        assertTrue(com.k1monfared.metronome.adviceFor(ok.copy(hasMotor = false))[0].contains("no vibration motor"))
        assertEquals(1, com.k1monfared.metronome.adviceFor(ok.copy(hasMotor = false, ringerSilent = true)).size)
    }

    @Test fun vibrationAdviceNamesAKindThatIsOff() {
        val ok = com.k1monfared.metronome.VibrationCheck(true, true, false, true)
        val alarmOff = com.k1monfared.metronome.adviceFor(ok.copy(alarmStrength = 0, mediaStrength = 2))
        assertEquals(1, alarmOff.size)
        assertTrue(alarmOff[0].startsWith("Alarm vibration is off"))
        assertTrue(alarmOff[0].contains("choose Media below"))
        val allOff = com.k1monfared.metronome.adviceFor(ok.copy(alarmStrength = 0, mediaStrength = 0, touchStrength = 0))
        assertTrue(allOff[0].startsWith("Alarm, Media, Touch vibration is off"))
        assertTrue(!allOff[0].contains("choose"))
        assertTrue(com.k1monfared.metronome.adviceFor(ok.copy(alarmStrength = 3))[0].startsWith("Nothing suspicious"))
    }
}
