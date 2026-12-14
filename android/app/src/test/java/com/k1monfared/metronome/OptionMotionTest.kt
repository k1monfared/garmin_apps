package com.k1monfared.metronome

import com.k1monfared.metronome.ui.OptionMotion
import org.junit.Assert.assertTrue
import org.junit.Test

class OptionMotionTest {
    @Test fun exitIsQuickerThanEnter() {
        assertTrue(OptionMotion.EXIT_MS < OptionMotion.ENTER_MS)
    }

    @Test fun bothAreShort() {
        assertTrue(OptionMotion.ENTER_MS in 100..250)
        assertTrue(OptionMotion.EXIT_MS in 100..250)
    }
}
