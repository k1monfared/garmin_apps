package com.k1monfared.metronome

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A link for tests: records what was sent and lets the test set the status, state and next result. */
class FakeWatchLink(initial: LinkStatus = LinkStatus.Ready("Test watch")) : WatchLink {
    val statusFlow = MutableStateFlow(initial)
    val stateFlow = MutableStateFlow<WatchState?>(null)
    override val status: StateFlow<LinkStatus> = statusFlow
    override val watchState: StateFlow<WatchState?> = stateFlow

    val sent = mutableListOf<Map<String, Any>>()
    var nextResult: SendResult = SendResult.Delivered

    override fun start(context: Context) {}
    override suspend fun send(message: Map<String, Any>): SendResult {
        sent.add(message)
        return nextResult
    }
    override fun stop() {}
}
