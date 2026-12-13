package com.k1monfared.metronome

import kotlinx.coroutines.flow.StateFlow

/** The metronome on the phone itself. The real one makes sound, tests use a fake. */
interface Player {
    val playing: StateFlow<Boolean>

    /** Index of the beat that played last, or -1 when stopped. */
    val beat: StateFlow<Int>

    fun start(preset: Preset)

    /** Takes a changed tempo, pattern or sound while playing. Does nothing when stopped. */
    fun update(preset: Preset)

    fun stop()

    /** Buzzes once and returns a sentence about what the phone reported, for finding out why nothing is felt. */
    fun testVibration(strength: Int): String
}
