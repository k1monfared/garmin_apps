package com.k1monfared.metronome.ui

import com.k1monfared.metronome.LinkStatus
import com.k1monfared.metronome.Preset
import com.k1monfared.metronome.WatchState

fun presetSummary(p: Preset): String = "${p.bpm} BPM, ${p.beats} ${if (p.beats == 1) "beat" else "beats"}"

/** One line for the status chip. Watch state is only shown while the link is ready. */
fun statusText(link: LinkStatus, watch: WatchState?): String = when (link) {
    is LinkStatus.Unavailable -> link.reason
    LinkStatus.NoWatch -> "No watch connected"
    LinkStatus.Searching -> "Looking for the watch"
    is LinkStatus.AppMissing -> "Metronome not installed on ${link.deviceName}"
    is LinkStatus.Ready -> {
        val base = "Connected to ${link.deviceName}"
        when {
            watch == null -> base
            watch.running -> "$base, watch running at ${watch.bpm} BPM"
            else -> "$base, watch stopped"
        }
    }
}

fun beatDescription(index: Int, state: Int): String {
    val word = when (state) {
        2 -> "accent"
        1 -> "normal"
        else -> "silent"
    }
    return "Beat ${index + 1}, $word. Tap to change."
}
