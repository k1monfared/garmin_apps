package com.k1monfared.metronome

import android.content.Context
import kotlinx.coroutines.flow.StateFlow

/** The Garmin Connect IQ app id of the watch metronome. It must equal the id in metronome/manifest.xml. */
const val WATCH_APP_ID = "0ea64bf8dddf4441a98619fc4b2c3c57"

/** What the phone knows about the link to the watch. */
sealed interface LinkStatus {
    /** Garmin Connect Mobile is missing, too old, or not answering. [reason] is a plain sentence. */
    data class Unavailable(val reason: String) : LinkStatus

    /** Garmin Connect Mobile is fine but no paired watch is connected right now. */
    data object NoWatch : LinkStatus

    /** Starting up. */
    data object Searching : LinkStatus

    /** A watch is connected but the metronome app is not installed on it. */
    data class AppMissing(val deviceName: String) : LinkStatus

    data class Ready(val deviceName: String) : LinkStatus
}

/** What the watch last told us it is doing. */
data class WatchState(val running: Boolean, val bpm: Int, val beats: Int)

sealed interface SendResult {
    data object Delivered : SendResult
    data class Failed(val reason: String) : SendResult
}

interface WatchLink {
    val status: StateFlow<LinkStatus>

    /** Null until the watch has reported once. */
    val watchState: StateFlow<WatchState?>

    fun start(context: Context)

    /** Sends one message. When the watch app is not running it tries to launch it and retries once. */
    suspend fun send(message: Map<String, Any>): SendResult

    fun stop()
}

/**
 * Reads a state message from the watch: a dictionary with m = 4, running, bpm and beats.
 * Anything else, including missing keys or wrong types, gives null.
 */
fun parseState(data: List<Any?>?): WatchState? {
    val map = data?.firstOrNull() as? Map<*, *> ?: return null
    if (map.int("m") != Msg.STATE) return null
    val running = map.int("running") ?: return null
    val bpm = map.int("bpm") ?: return null
    val beats = map.int("beats") ?: return null
    if (running != 0 && running != 1) return null
    return WatchState(running == 1, bpm, beats)
}

private fun Map<*, *>.int(key: String): Int? = (this[key] as? Number)?.toInt()
