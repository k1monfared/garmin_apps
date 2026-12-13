package com.k1monfared.metronome

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A link for tests: records what was sent to whom and lets the test set the devices, states and results. */
class FakeWatchLink(devices: List<WatchDevice> = listOf(watch(1, "Test watch"))) : WatchLink {
    val statusFlow = MutableStateFlow<LinkStatus>(LinkStatus.Ready)
    val devicesFlow = MutableStateFlow(devices)
    val statesFlow = MutableStateFlow<Map<Long, WatchState>>(emptyMap())
    override val status: StateFlow<LinkStatus> = statusFlow
    override val devices: StateFlow<List<WatchDevice>> = devicesFlow
    override val watchStates: StateFlow<Map<Long, WatchState>> = statesFlow

    /** Every send, as the message and the ids it went to. */
    val sent = mutableListOf<Pair<Map<String, Any>, Set<Long>>>()

    /** Results by id, anything not listed is delivered. */
    val failures = mutableMapOf<Long, SendResult>()

    override fun start(context: Context) {}

    override suspend fun send(message: Map<String, Any>, to: Set<Long>): Map<Long, SendResult> {
        sent.add(message to to)
        return to.associateWith { failures[it] ?: SendResult.Delivered }
    }

    override fun stop() {}

    companion object {
        fun watch(id: Long, name: String, connected: Boolean = true, installed: Boolean? = true) =
            WatchDevice(id, name, connected, installed)
    }
}
