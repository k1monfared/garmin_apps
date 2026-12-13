package com.k1monfared.metronome.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AudioTest {
    private val sr = 44100

    private fun beats(clock: BeatClock, frames: Int, bpm: Int, count: Int): List<Pair<Int, Int>> {
        val out = mutableListOf<Pair<Int, Int>>()
        clock.advance(frames, bpm, count) { offset, beat -> out.add(offset to beat) }
        return out
    }

    @Test fun firstBeatIsAtOnce() {
        assertEquals(listOf(0 to 0), beats(BeatClock(sr), 512, 100, 4))
    }

    @Test fun tempoIsExactOverAMinute() {
        val clock = BeatClock(sr)
        var total = 0
        var frames = 0
        repeat(sr * 60 / 512) {
            clock.advance(512, 120, 4) { _, _ -> total++ }
            frames += 512
        }
        // 120 BPM for about a minute, the first beat is at once, so 120 beats in the first 60 seconds
        assertTrue("beats $total", total in 120..121)
    }

    @Test fun beatSpacingIsSampleAccurate() {
        val clock = BeatClock(sr)
        val positions = mutableListOf<Long>()
        var base = 0L
        repeat(2000) {
            clock.advance(512, 97, 4) { off, _ -> positions.add(base + off) }
            base += 512
        }
        val gap = sr * 60.0 / 97
        positions.zipWithNext().forEach { (a, b) -> assertTrue(abs((b - a) - gap) <= 1.0) }
    }

    @Test fun beatIndexWrapsTheBar() {
        val clock = BeatClock(sr)
        val seen = mutableListOf<Int>()
        repeat(40) { clock.advance(sr / 10, 120, 3) { _, b -> seen.add(b) } }
        assertEquals(listOf(0, 1, 2, 0, 1, 2), seen.take(6))
    }

    @Test fun shorterBarNeverReadsPastItsEnd() {
        val clock = BeatClock(sr)
        clock.advance(sr, 60, 8) { _, _ -> }
        val seen = mutableListOf<Int>()
        clock.advance(sr * 10, 60, 2) { _, b -> seen.add(b) }
        assertTrue(seen.all { it in 0..1 })
    }

    @Test fun resetStartsTheBarAgain() {
        val clock = BeatClock(sr)
        clock.advance(sr, 60, 4) { _, _ -> }
        clock.reset()
        assertEquals(listOf(0 to 0), beats(clock, 512, 60, 4))
    }

    @Test fun clicksAreShortLoudEnoughAndNeverClip() {
        for (tone in 0 until ClickSynth.TONE_COUNT) for (accent in listOf(true, false)) {
            val c = ClickSynth.click(tone, accent, sr)
            assertEquals(ClickSynth.lengthFrames(tone, sr), c.size)
            val peak = c.maxOf { abs(it.toInt()) }
            assertTrue("peak $peak", peak in 1000..32767)
        }
    }

    @Test fun accentIsLouderThanNormal() {
        val a = ClickSynth.click(0, true, sr).maxOf { abs(it.toInt()) }
        val n = ClickSynth.click(0, false, sr).maxOf { abs(it.toInt()) }
        assertTrue(a > n)
    }

    @Test fun tonesDifferInPitch() {
        fun crossings(c: ShortArray) = c.toList().zipWithNext().count { (x, y) -> (x < 0) != (y < 0) }
        val counts = (0..3).map { crossings(ClickSynth.click(it, true, sr)) }
        assertEquals(4, counts.toSet().size)
    }

    @Test fun clickStartsAtZeroToAvoidAPop() {
        assertEquals(0, ClickSynth.click(0, true, sr)[0].toInt())
    }

    @Test fun rendererCarriesAClickAcrossChunks() {
        val click = ShortArray(100) { 7 }
        val r = ClickRenderer()
        val a = ShortArray(64)
        r.render(a, listOf(ClickRenderer.Hit(40, click)))
        assertEquals(0, a[39].toInt())
        assertEquals(7, a[40].toInt())
        assertEquals(7, a[63].toInt())
        val b = ShortArray(64)
        r.render(b, emptyList())
        // 24 frames were written, 76 remain
        assertEquals(7, b[0].toInt())
        assertEquals(7, b[63].toInt())
        val c = ShortArray(64)
        r.render(c, emptyList())
        assertEquals(7, c[11].toInt())
        assertEquals(0, c[12].toInt())
    }

    @Test fun rendererWritesSilenceWithoutHits() {
        val out = ShortArray(32) { 9 }
        ClickRenderer().render(out, emptyList())
        assertTrue(out.all { it.toInt() == 0 })
    }

    @Test fun everyPhoneToneNameHasASound() {
        assertEquals(com.k1monfared.metronome.Limits.PHONE_TONES.size, ClickSynth.TONE_COUNT)
    }

    @Test fun clicksAreRepeatable() {
        for (tone in 0 until ClickSynth.TONE_COUNT) {
            assertTrue(ClickSynth.click(tone, true, sr).contentEquals(ClickSynth.click(tone, true, sr)))
        }
    }
}
