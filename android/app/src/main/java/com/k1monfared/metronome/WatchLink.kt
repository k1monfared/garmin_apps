package com.k1monfared.metronome

import android.content.Context
import kotlinx.coroutines.flow.StateFlow

/** The Garmin Connect IQ app id of the watch metronome. It must equal the id in metronome/manifest.xml. */
const val WATCH_APP_ID = "0ea64bf8dddf4441a98619fc4b2c3c57"

/** Whether Garmin Connect Mobile itself is usable. Watches are listed separately, see [WatchDevice]. */
sealed interface LinkStatus {
    /** Garmin Connect Mobile is missing, too old, or not answering. [reason] is a plain sentence. */
    data class Unavailable(val reason: String) : LinkStatus

    /** Starting up. */
    data object Searching : LinkStatus

    data object Ready : LinkStatus
}

/**
 * A paired watch. [appInstalled] is null until the phone has asked the watch. Garmin Connect often answers
 * "not installed" for an app that was copied to the watch by hand, so it is a hint and never blocks a send.
 */
data class WatchDevice(val id: Long, val name: String, val connected: Boolean, val appInstalled: Boolean?) {
    val canReceive: Boolean get() = connected
}

/** What a watch last told us it is doing. */
data class WatchState(val running: Boolean, val bpm: Int, val beats: Int)

sealed interface SendResult {
    data object Delivered : SendResult
    data class Failed(val reason: String) : SendResult
}

interface WatchLink {
    val status: StateFlow<LinkStatus>

    /** Every paired watch, connected or not. */
    val devices: StateFlow<List<WatchDevice>>

    /** The last state each watch reported, by device id. */
    val watchStates: StateFlow<Map<Long, WatchState>>

    fun start(context: Context)

    /**
     * Sends one message to each watch in [to] at the same time. A watch whose app is not running is asked
     * to open it and tried once more.
     */
    suspend fun send(message: Map<String, Any>, to: Set<Long>): Map<Long, SendResult>

    fun stop()
}

/**
 * Which watches a send goes to. With exactly one watch able to receive there is nothing to choose, it
 * gets everything. With several, only the ones in [selected] that can receive.
 */
fun targetsFor(devices: List<WatchDevice>, selected: Set<Long>): List<WatchDevice> {
    val able = devices.filter { it.canReceive }
    return if (able.size == 1) able else able.filter { it.id in selected }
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
