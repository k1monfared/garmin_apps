package com.k1monfared.metronome

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetTest {
    private val base = Preset.default()

    @Test fun defaultMatchesWatchConfig() {
        val p = Preset.default()
        assertEquals(100, p.bpm)
        assertEquals(4, p.beats)
        assertEquals(listOf(2, 1, 1, 1), p.pattern)
        assertEquals(Sound(2, 0, 3, 100), p.watch)
        assertEquals(Sound(0, 0, 3, 100), p.phone)
        assertEquals(1, p.step)
        assertTrue(p.isValid())
    }

    @Test fun validRejectsPatternLengthMismatch() {
        assertFalse(base.copy(pattern = listOf(2, 1, 1)).isValid())
        assertFalse(base.copy(pattern = listOf(2, 1, 1, 1, 1)).isValid())
    }

    @Test fun validRejectsPatternValueOutOfRange() {
        assertFalse(base.copy(pattern = listOf(2, 1, 1, 3)).isValid())
        assertFalse(base.copy(pattern = listOf(2, 1, 1, -1)).isValid())
    }

    @Test fun validRejectsOutOfRangeBpm() {
        assertFalse(base.copy(bpm = 1).isValid())
        assertFalse(base.copy(bpm = 501).isValid())
        assertTrue(base.copy(bpm = 2).isValid())
        assertTrue(base.copy(bpm = 500).isValid())
    }

    @Test fun validRejectsBadStepVibrationFeedbackTone() {
        assertFalse(base.copy(step = 3).isValid())
        for (bad in listOf(
            { s: Sound -> s.copy(vibration = 60) },
            { s: Sound -> s.copy(feedback = 4) },
            { s: Sound -> s.copy(primaryTone = 10) },
            { s: Sound -> s.copy(secondaryTone = -1) },
        )) {
            assertFalse(base.copy(watch = bad(base.watch)).isValid())
            assertFalse(base.copy(phone = bad(base.phone)).isValid())
        }
    }

    @Test fun onlyThePhoneMayBeSilent() {
        assertTrue(base.copy(phone = base.phone.with(sound = false, vibration = false)).isValid())
        assertFalse(base.copy(watch = base.watch.with(sound = false, vibration = false)).isValid())
    }

    @Test fun soundAndVibrationSwitchSeparately() {
        val s = Sound(0, 0, 3, 100)
        assertEquals(2, s.with(sound = true, vibration = true).feedback)
        assertEquals(1, s.with(sound = false, vibration = true).feedback)
        assertEquals(0, s.with(sound = true, vibration = false).feedback)
        val silent = s.with(sound = false, vibration = false)
        assertFalse(silent.beeps)
        assertFalse(silent.vibrates)
    }

    @Test fun phoneOffersMoreTonesThanTheWatch() {
        assertTrue(base.copy(phone = base.phone.copy(primaryTone = 9)).isValid())
        assertFalse(base.copy(watch = base.watch.copy(primaryTone = 4)).isValid())
    }

    @Test fun withBeatsKeepsExistingAndFillsSecondary() {
        val p = base.copy(beats = 3, pattern = listOf(2, 0, 1))
        assertEquals(listOf(2, 0, 1, 1, 1), p.withBeats(5).pattern)
        assertEquals(listOf(2, 0), p.withBeats(2).pattern)
        assertEquals(5, p.withBeats(5).beats)
    }

    @Test fun withBeatsClamps() {
        assertEquals(1, base.withBeats(0).beats)
        assertEquals(16, base.withBeats(17).beats)
        assertTrue(base.withBeats(17).isValid())
    }

    @Test fun withBpmClamps() {
        assertEquals(2, base.withBpm(-5).bpm)
        assertEquals(500, base.withBpm(9999).bpm)
        assertEquals(120, base.withBpm(120).bpm)
    }

    @Test fun beatCycleOrder() {
        var p = base.copy(pattern = listOf(2, 1, 1, 1))
        p = p.withBeatCycled(0)
        assertEquals(1, p.pattern[0])
        p = p.withBeatCycled(0)
        assertEquals(0, p.pattern[0])
        p = p.withBeatCycled(0)
        assertEquals(2, p.pattern[0])
    }

    @Test fun beatCycleIgnoresBadIndex() {
        assertEquals(base, base.withBeatCycled(99))
        assertEquals(base, base.withBeatCycled(-1))
    }

    @Test fun wireHasNoNameAndCodeOne() {
        val w = base.copy(name = "Waltz").toWire()
        assertEquals(1, w["m"])
        assertEquals(1, w["version"])
        assertFalse(w.containsKey("name"))
    }

    @Test fun wireCarriesTheWatchSoundNotThePhoneSound() {
        val p = base.copy(phone = Sound(1, 2, 2, 25), watch = Sound(0, 1, 2, 50))
        val w = p.toWire()
        assertEquals(0, w["feedback"])
        assertEquals(1, w["primaryTone"])
        assertEquals(2, w["secondaryTone"])
        assertEquals(50, w["vibration"])
    }

    @Test fun soundFlags() {
        assertTrue(Sound(0, 0, 0, 100).beeps && !Sound(0, 0, 0, 100).vibrates)
        assertTrue(!Sound(1, 0, 0, 100).beeps && Sound(1, 0, 0, 100).vibrates)
        assertTrue(Sound(2, 0, 0, 100).beeps && Sound(2, 0, 0, 100).vibrates)
    }

    @Test fun wireIsFlat() {
        val w = base.toWire()
        for ((_, v) in w) {
            val ok = v is Int || (v is List<*> && v.all { it is Int })
            assertTrue("value $v is not flat", ok)
        }
        assertEquals(listOf(2, 1, 1, 1), w["pattern"])
        assertEquals(100, w["bpm"])
    }

    @Test fun startAndStopCodes() {
        assertEquals(mapOf<String, Any>("m" to 2), startMessage())
        assertEquals(mapOf<String, Any>("m" to 3), stopMessage())
    }
}
