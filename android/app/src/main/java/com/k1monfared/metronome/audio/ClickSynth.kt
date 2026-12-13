package com.k1monfared.metronome.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Builds the short click for each tone and kind of beat. Pure, so the sound can be unit tested. */
object ClickSynth {
    /** Pitch of Beep, Start, Stop and Interval, the same four names the watch offers. */
    val TONE_HZ = doubleArrayOf(1000.0, 1500.0, 700.0, 1250.0)

    const val ACCENT_GAIN = 0.9
    const val NORMAL_GAIN = 0.6
    private const val LENGTH_MS = 45
    private const val ATTACK_MS = 2.0

    fun lengthFrames(sampleRate: Int): Int = sampleRate * LENGTH_MS / 1000

    /** A sine burst with a quick attack, to avoid a pop, and an exponential decay. */
    fun click(tone: Int, accent: Boolean, sampleRate: Int): ShortArray {
        val hz = TONE_HZ[tone.coerceIn(0, TONE_HZ.size - 1)]
        val gain = if (accent) ACCENT_GAIN else NORMAL_GAIN
        val n = lengthFrames(sampleRate)
        val attack = sampleRate * ATTACK_MS / 1000.0
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val env = minOf(1.0, i / attack) * exp(-t * 90.0)
            (sin(2 * PI * hz * t) * env * gain * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
