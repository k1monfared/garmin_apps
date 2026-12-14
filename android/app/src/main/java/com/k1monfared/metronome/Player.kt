package com.k1monfared.metronome

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/** The metronome on the phone itself. The real one makes sound, tests use a fake. */
interface Player {
    val playing: StateFlow<Boolean>

    /** Index of the beat that played last, or -1 when stopped. */
    val beat: StateFlow<Int>

    /** One event for each beat that is played, for lights. Silent beats give none. */
    val beatEvents: SharedFlow<BeatEvent>

    /** The preset the player holds: the last one started or edited, or the one changed from the notification. */
    val live: StateFlow<Preset>

    /** Changes the tempo by [delta] from outside the app, for the notification buttons. */
    fun nudgeTempo(delta: Int)

    fun start(preset: Preset)

    /** Takes a changed tempo, pattern or sound while playing. Does nothing when stopped. */
    fun update(preset: Preset)

    fun stop()

    /** Moves the beats later by [ms], or earlier when negative, to land on the beat of another song. */
    fun shiftBeat(ms: Int)

    /** Plays one click of a phone tone, as an accent or a normal beat, so a choice can be heard. */
    fun previewTone(tone: Int, accent: Boolean)

    /** Buzzes once and returns a sentence about what the phone reported, for finding out why nothing is felt. */
    fun testVibration(strength: Int): String
}
