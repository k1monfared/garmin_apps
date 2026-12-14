package com.k1monfared.metronome.audio

/**
 * Counts audio frames to find where each beat falls, so the tempo is exact whatever the thread does.
 * Beats are placed by arithmetic on the sample rate, never by a timer.
 */
class BeatClock(private val sampleRate: Int) {
    // Frames from the start of the next chunk until the next beat. The first beat is at once.
    private var untilNext = 0.0
    private var index = 0

    fun framesPerBeat(bpm: Int): Double = sampleRate * 60.0 / bpm

    /** Next beat to play, wrapped into the bar so a shorter bar never reads past its end. */
    fun nextIndex(beats: Int): Int = index % beats

    /** Moves the next beat and every one after it later by [frames], or earlier when negative. */
    fun shift(frames: Double) {
        untilNext = maxOf(0.0, untilNext + frames)
    }

    fun reset() {
        untilNext = 0.0
        index = 0
    }

    /**
     * Moves the clock on by [frames] and calls [onBeat] with the frame offset inside this chunk and the
     * index of the beat within the bar for every beat that starts in it. A tempo change applies from the
     * next beat on.
     */
    fun advance(frames: Int, bpm: Int, beats: Int, onBeat: (offset: Int, beat: Int) -> Unit) {
        var cursor = untilNext
        while (cursor < frames) {
            val beat = index % beats
            onBeat(cursor.toInt(), beat)
            index = (beat + 1) % beats
            cursor += framesPerBeat(bpm)
        }
        untilNext = cursor - frames
    }
}
