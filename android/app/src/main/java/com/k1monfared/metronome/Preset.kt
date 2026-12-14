package com.k1monfared.metronome

/** Limits and option lists. The watch ones equal metronome/resources/jsonData/config.json on the watch. */
object Limits {
    const val BPM_MIN = 2
    const val BPM_MAX = 500
    const val BEATS_MIN = 1
    const val BEATS_MAX = 16
    val STEPS = listOf(1, 2, 5, 10, 20)
    val VIBRATIONS = listOf(25, 50, 75, 100)
    /**
     * The watch plays four built in Garmin tones, chosen by number on the wire, in this order. The names
     * describe what each is for, the sounds themselves are fixed in the watch firmware.
     */
    val WATCH_TONES = listOf("Loud beep", "Start signal", "Stop signal", "Interval alert")

    /** The phone plays its own synthesised sounds. The first four keep the numbers the old four names had. */
    val PHONE_TONES = listOf(
        "Beep", "High beep", "Low beep", "Mid beep",
        "Woodblock", "Tick", "Clave", "Cowbell", "Hi-hat", "Rim click",
    )
    val FEEDBACKS = listOf("Beep", "Vibrate", "Both")

    const val BEAT_OFF = 0
    const val BEAT_SECONDARY = 1
    const val BEAT_PRIMARY = 2
    const val WIRE_VERSION = 1
}

/** How one device makes its tick: sound, vibration or both, which tone for each kind of beat, how strong. */
data class Sound(
    val feedback: Int,
    val primaryTone: Int,
    val secondaryTone: Int,
    val vibration: Int,
) {
    /** Feedback is 0 sound, 1 vibration, 2 both. The phone may also be 3, silent, for lights only. */
    val beeps: Boolean get() = feedback == 0 || feedback == 2
    val vibrates: Boolean get() = feedback == 1 || feedback == 2

    /** The same sound with sound and vibration switched, as one feedback number. */
    fun with(sound: Boolean, vibration: Boolean): Sound =
        copy(feedback = if (sound && vibration) 2 else if (sound) 0 else if (vibration) 1 else SILENT)

    /** [toneCount] is how many tones the device offers, see [Limits.PHONE_TONES] and [Limits.WATCH_TONES]. */
    fun isValid(toneCount: Int): Boolean =
        feedback in 0..SILENT &&
            primaryTone in 0 until toneCount &&
            secondaryTone in 0 until toneCount &&
            vibration in Limits.VIBRATIONS

    companion object {
        const val SILENT = 3

        /** The watch default, the same as the watch app's own. */
        fun watchDefault() = Sound(feedback = 2, primaryTone = 0, secondaryTone = 3, vibration = 100)

        /** The phone only beeps by default, a buzzing phone on a music stand is not nice. */
        fun phoneDefault() = Sound(feedback = 0, primaryTone = 0, secondaryTone = 3, vibration = 100)
    }
}

/**
 * Everything a metronome needs to play. [phone] is used by this app, [watch] is what travels to the watch.
 * [name] exists only on the phone and is never sent.
 */
data class Preset(
    val name: String,
    val bpm: Int,
    val beats: Int,
    val pattern: List<Int>,
    val phone: Sound,
    val watch: Sound,
    val step: Int,
) {
    companion object {
        fun default() = Preset(
            name = "",
            bpm = 100,
            beats = 4,
            pattern = listOf(Limits.BEAT_PRIMARY, 1, 1, 1),
            phone = Sound.phoneDefault(),
            watch = Sound.watchDefault(),
            step = 1,
        )
    }
}

fun Preset.isValid(): Boolean =
    bpm in Limits.BPM_MIN..Limits.BPM_MAX &&
        beats in Limits.BEATS_MIN..Limits.BEATS_MAX &&
        pattern.size == beats &&
        pattern.all { it in 0..2 } &&
        phone.isValid(Limits.PHONE_TONES.size) &&
        watch.isValid(Limits.WATCH_TONES.size) &&
        watch.feedback in Limits.FEEDBACKS.indices &&
        step in Limits.STEPS

/** Keeps the beats that still exist, new beats are secondary, the count is clamped to the limits. */
fun Preset.withBeats(n: Int): Preset {
    val count = n.coerceIn(Limits.BEATS_MIN, Limits.BEATS_MAX)
    val next = List(count) { i -> pattern.getOrElse(i) { Limits.BEAT_SECONDARY } }
    return copy(beats = count, pattern = next)
}

fun Preset.withBpm(v: Int): Preset = copy(bpm = v.coerceIn(Limits.BPM_MIN, Limits.BPM_MAX))

/** Primary, then secondary, then off, then primary again. A bad index changes nothing. */
fun Preset.withBeatCycled(i: Int): Preset {
    if (i !in pattern.indices) return this
    val next = when (pattern[i]) {
        Limits.BEAT_PRIMARY -> Limits.BEAT_SECONDARY
        Limits.BEAT_SECONDARY -> Limits.BEAT_OFF
        else -> Limits.BEAT_PRIMARY
    }
    return copy(pattern = pattern.toMutableList().also { it[i] = next })
}

object Msg {
    const val PRESET = 1
    const val START = 2
    const val STOP = 3
    const val STATE = 4
}

/** The flat dictionary the watch understands, with the watch sound. Values are Int or a list of Int only. */
fun Preset.toWire(): Map<String, Any> = mapOf(
    "m" to Msg.PRESET,
    "version" to Limits.WIRE_VERSION,
    "bpm" to bpm,
    "beats" to beats,
    "pattern" to pattern,
    "feedback" to watch.feedback,
    "primaryTone" to watch.primaryTone,
    "secondaryTone" to watch.secondaryTone,
    "vibration" to watch.vibration,
    "step" to step,
)

fun startMessage(): Map<String, Any> = mapOf("m" to Msg.START)
fun stopMessage(): Map<String, Any> = mapOf("m" to Msg.STOP)

/**
 * A descriptive default name: beats, tempo, then the number of beats between each played beat and the next,
 * going round the bar. Beats 1, 4 and 6 of 7 give 3, 2, 2 so 7b_355bpm_322. Every beat played gives
 * 7b_355bpm_1111111. Accent and normal both count as played. No played beat gives 0.
 */
fun Preset.defaultName(): String {
    val played = pattern.indices.filter { pattern[it] != Limits.BEAT_OFF }
    val gaps = if (played.isEmpty()) "0" else played.indices.joinToString("") { i ->
        val next = if (i + 1 < played.size) played[i + 1] else played[0] + beats
        (next - played[i]).toString()
    }
    return "${beats}b_${bpm}bpm_$gaps"
}
