package com.k1monfared.metronome

import com.k1monfared.metronome.audio.BeatClock
import org.junit.Assert.assertEquals
import org.junit.Test

class BeatClockShiftTest {
    private fun offsets(c: BeatClock, frames: Int): List<Int> {
        val out = mutableListOf<Int>()
        c.advance(frames, 120, 4) { o, _ -> out.add(o) }
        return out
    }

    @Test fun laterHoldsTheNextBeatBack() {
        val c = BeatClock(1000)
        offsets(c, 10) // first beat at once, next in 500 frames
        c.shift(30.0)
        assertEquals(listOf(520), offsets(c, 600))
    }

    @Test fun earlierBringsItForwardButNeverBeforeNow() {
        val c = BeatClock(1000)
        offsets(c, 10)
        c.shift(-10000.0)
        assertEquals(0, offsets(c, 5).first())
    }
}
