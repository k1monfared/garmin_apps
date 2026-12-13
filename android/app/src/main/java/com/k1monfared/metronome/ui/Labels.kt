package com.k1monfared.metronome.ui

import com.k1monfared.metronome.LinkStatus
import com.k1monfared.metronome.Preset
import com.k1monfared.metronome.WatchDevice
import com.k1monfared.metronome.WatchState

fun presetSummary(p: Preset): String = "${p.bpm} BPM, ${p.beats} ${if (p.beats == 1) "beat" else "beats"}"

/** One or two sentences about the Garmin link, for the Watch tab. */
fun statusText(link: LinkStatus, devices: List<WatchDevice>): String = when (link) {
    is LinkStatus.Unavailable -> link.reason
    LinkStatus.Searching -> "Looking for Garmin Connect"
    LinkStatus.Ready -> when {
        devices.isEmpty() -> "No watch is paired in Garmin Connect."
        devices.none { it.connected } -> "No watch is connected."
        devices.count { it.connected } == 1 -> "Connected to ${devices.first { it.connected }.name}."
        else -> "${devices.count { it.connected }} watches are connected."
    }
}

/** The second line of a watch row: whether it is connected, has the app, and is running. */
fun watchLine(d: WatchDevice, state: WatchState?): String = when {
    !d.connected -> "Not connected"
    d.appInstalled == false -> "Connected, Garmin Connect cannot see the metronome app here"
    state == null -> "Connected"
    state.running -> "Connected, running at ${state.bpm} BPM"
    else -> "Connected, stopped"
}

fun beatDescription(index: Int, state: Int): String {
    val word = when (state) {
        2 -> "accent"
        1 -> "normal"
        else -> "silent"
    }
    return "Beat ${index + 1}, $word. Tap to change."
}
