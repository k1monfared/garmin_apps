package com.k1monfared.metronome.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Builds the short click for each phone tone and kind of beat. Pure, so the sound can be unit tested. */
object ClickSynth {
    /**
     * One sound: a few sine partials (hz, weight), a decay rate per second, a length, and how much
     * noise is mixed in (0 none, 1 only noise). [dropTo] glides the pitch down by that factor over the click.
     */
    class Spec(
        val partials: List<Pair<Double, Double>>,
        val decay: Double,
        val lengthMs: Int,
        val noise: Double = 0.0,
        val dropTo: Double = 1.0,
    )

    /** In the order of [com.k1monfared.metronome.Limits.PHONE_TONES]. */
    val SPECS = listOf(
        Spec(listOf(1000.0 to 1.0), 90.0, 45),
        Spec(listOf(1500.0 to 1.0), 90.0, 45),
        Spec(listOf(700.0 to 1.0), 90.0, 45),
        Spec(listOf(1250.0 to 1.0), 90.0, 45),
        Spec(listOf(900.0 to 1.0, 1800.0 to 0.3), 70.0, 70, dropTo = 0.8),   // woodblock
        Spec(listOf(3200.0 to 1.0), 350.0, 20),                              // tick
        Spec(listOf(2500.0 to 1.0, 3700.0 to 0.4), 160.0, 50),               // clave
        Spec(listOf(560.0 to 1.0, 845.0 to 0.8), 35.0, 160),                 // cowbell
        Spec(listOf(6000.0 to 0.2), 120.0, 60, noise = 0.9),                 // hi-hat
        Spec(listOf(1800.0 to 0.6), 250.0, 25, noise = 0.6),                 // rim click
    )

    val TONE_COUNT: Int get() = SPECS.size

    const val ACCENT_GAIN = 0.9
    const val NORMAL_GAIN = 0.6
    private const val ATTACK_MS = 2.0

    fun lengthFrames(tone: Int, sampleRate: Int): Int = sampleRate * SPECS[tone.coerceIn(0, TONE_COUNT - 1)].lengthMs / 1000

    /** A burst with a quick attack, to avoid a pop, and an exponential decay. The same tone always gives the same samples. */
    fun click(tone: Int, accent: Boolean, sampleRate: Int): ShortArray {
        val spec = SPECS[tone.coerceIn(0, TONE_COUNT - 1)]
        val gain = if (accent) ACCENT_GAIN else NORMAL_GAIN
        val n = lengthFrames(tone, sampleRate)
        val attack = sampleRate * ATTACK_MS / 1000.0
        val weight = spec.partials.sumOf { it.second }
        var seed = 12345L
        val out = ShortArray(n)
        val phase = DoubleArray(spec.partials.size)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val glide = 1.0 + (spec.dropTo - 1.0) * (i.toDouble() / n)
            var tonal = 0.0
            spec.partials.forEachIndexed { k, (hz, w) ->
                phase[k] += 2 * PI * hz * glide / sampleRate
                tonal += sin(phase[k]) * w
            }
            tonal /= weight
            seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
            val noise = (seed / 0x3fffffffL.toDouble()) - 1.0
            val mixed = tonal * (1.0 - spec.noise) + noise * spec.noise
            val env = minOf(1.0, i / attack) * exp(-t * spec.decay)
            out[i] = (mixed * env * gain * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }
}
