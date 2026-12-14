package com.k1monfared.metronome.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class DotsBitmapTest {
    @Test fun eightOrFewerDotsShareOneCenteredRow() {
        val l = DotsBitmap.layout(4)
        assertEquals(4, l.size)
        assertEquals(setOf(0), l.map { it.second }.toSet())
        assertEquals(listOf(2f, 3f, 4f, 5f), l.map { it.first })
    }

    @Test fun nineDotsAreFiveOverFour() {
        val l = DotsBitmap.layout(9)
        assertEquals(5, l.count { it.second == 0 })
        assertEquals(4, l.count { it.second == 1 })
    }

    @Test fun sixteenDotsAreTwoFullRows() {
        val l = DotsBitmap.layout(16)
        assertEquals(8, l.count { it.second == 0 })
        assertEquals(8, l.count { it.second == 1 })
    }
}
