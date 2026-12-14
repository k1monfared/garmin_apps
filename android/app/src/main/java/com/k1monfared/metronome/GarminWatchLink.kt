package com.k1monfared.metronome

import android.content.Context
import com.garmin.android.connectiq.ConnectIQ
import com.garmin.android.connectiq.ConnectIQ.IQMessageStatus
import com.garmin.android.connectiq.ConnectIQ.IQOpenApplicationStatus
import com.garmin.android.connectiq.ConnectIQ.IQSdkErrorStatus
import com.garmin.android.connectiq.IQApp
import com.garmin.android.connectiq.IQDevice
import kotlin.coroutines.resume
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine

/** A plain sentence for a failed send, shown to the user. */
fun failureReason(status: IQMessageStatus): String = when (status) {
    IQMessageStatus.FAILURE_DEVICE_NOT_CONNECTED, IQMessageStatus.FAILURE_INVALID_DEVICE ->
        "The watch is not connected."
    IQMessageStatus.FAILURE_MESSAGE_TOO_LARGE, IQMessageStatus.FAILURE_INVALID_FORMAT,
    IQMessageStatus.FAILURE_UNSUPPORTED_TYPE -> "The message was not accepted. Please report this."
    else -> "The watch app did not respond. Open the metronome on the watch and try again."
}

/** The real link, over the Connect IQ Mobile SDK and Garmin Connect Mobile. Handles any number of watches. */
class GarminWatchLink(
    context: Context,
    tethered: Boolean = BuildConfig.TETHERED,
) : WatchLink {
    private val appContext = context.applicationContext
    private val ciq: ConnectIQ = ConnectIQ.getInstance(
        appContext,
        if (tethered) ConnectIQ.IQConnectType.TETHERED else ConnectIQ.IQConnectType.WIRELESS,
    )
    private val app = IQApp(WATCH_APP_ID)

    private val _status = MutableStateFlow<LinkStatus>(LinkStatus.Searching)
    override val status: StateFlow<LinkStatus> = _status

    private val _devices = MutableStateFlow<List<WatchDevice>>(emptyList())
    override val devices: StateFlow<List<WatchDevice>> = _devices

    private val _watchStates = MutableStateFlow<Map<Long, WatchState>>(emptyMap())
    override val watchStates: StateFlow<Map<Long, WatchState>> = _watchStates

    private val known = mutableMapOf<Long, IQDevice>()
    private val installed = mutableMapOf<Long, Boolean>()
    private val listening = mutableSetOf<Long>()
    private var sdkReady = false

    /** The last state report of each watch with a running number, so a report that repeats an old one still counts. */
    private val arrivals = java.util.concurrent.ConcurrentHashMap<Long, Pair<Int, WatchState>>()
    private val arrivalCount = java.util.concurrent.atomic.AtomicInteger()

    override fun start(context: Context) {
        try {
            ciq.initialize(appContext, false, object : ConnectIQ.ConnectIQListener {
                override fun onSdkReady() {
                    sdkReady = true
                    _status.value = LinkStatus.Ready
                    refresh()
                }

                override fun onInitializeError(error: IQSdkErrorStatus) {
                    sdkReady = false
                    _status.value = LinkStatus.Unavailable(
                        when (error) {
                            IQSdkErrorStatus.GCM_NOT_INSTALLED -> "Garmin Connect is not installed."
                            IQSdkErrorStatus.GCM_UPGRADE_NEEDED -> "Garmin Connect needs an update."
                            else -> "Garmin Connect is not responding."
                        },
                    )
                }

                override fun onSdkShutDown() {
                    sdkReady = false
                    _status.value = LinkStatus.Unavailable("Garmin Connect stopped.")
                }
            })
        } catch (e: Exception) {
            _status.value = LinkStatus.Unavailable("Garmin Connect is not responding.")
        }
    }

    /** Lists every paired watch, listens to each, and asks each connected one whether the metronome is installed. */
    private fun refresh() {
        if (!sdkReady) return
        try {
            val list = ciq.knownDevices.orEmpty()
            known.clear()
            list.forEach { known[it.deviceIdentifier] = it }
            publish()
            for (d in list) {
                val id = d.deviceIdentifier
                if (listening.add(id)) {
                    ciq.registerForDeviceEvents(d) { _, _ -> refresh() }
                    ciq.registerForAppEvents(d, app) { from, _, message, _ ->
                        parseState(message)?.let { st ->
                            arrivals[from.deviceIdentifier] = arrivalCount.incrementAndGet() to st
                            _watchStates.value = _watchStates.value + (from.deviceIdentifier to st)
                        }
                    }
                }
                if (isConnected(d)) askIfInstalled(d)
            }
        } catch (e: Exception) {
            _status.value = LinkStatus.Unavailable("Garmin Connect is not responding.")
        }
    }

    private fun isConnected(d: IQDevice) =
        runCatching { ciq.getDeviceStatus(d) == IQDevice.IQDeviceStatus.CONNECTED }.getOrDefault(false)

    private fun askIfInstalled(d: IQDevice) {
        val id = d.deviceIdentifier
        try {
            ciq.getApplicationInfo(WATCH_APP_ID, d, object : ConnectIQ.IQApplicationInfoListener {
                override fun onApplicationInfoReceived(app: IQApp) {
                    installed[id] = true
                    publish()
                }

                override fun onApplicationNotInstalled(applicationId: String) {
                    installed[id] = false
                    publish()
                }
            })
        } catch (e: Exception) {
            // Leave it unknown, a send will find out.
        }
    }

    private fun publish() {
        _devices.value = known.values.map { d ->
            WatchDevice(d.deviceIdentifier, d.friendlyName ?: "Watch", isConnected(d), installed[d.deviceIdentifier])
        }.sortedBy { it.name }
    }

    override suspend fun send(message: Map<String, Any>, to: Set<Long>): Map<Long, SendResult> = coroutineScope {
        to.map { id -> async { id to sendOne(id, message) } }.awaitAll().toMap()
    }

    /**
     * Opens the metronome on the watch, then sends and waits for the watch to report back that it acted on the
     * message. A message only reaches the app while it is running, and Garmin Connect says "sent" even when the
     * watch app was not ready, so a send without a report is tried again.
     */
    private suspend fun sendOne(id: Long, message: Map<String, Any>): SendResult {
        val d = known[id] ?: return SendResult.Failed("That watch is not known.")
        val opened = tryOpen(d)
        if (opened != IQOpenApplicationStatus.APP_IS_ALREADY_RUNNING) delay(OPEN_WAIT_MS)
        var last = IQMessageStatus.FAILURE_UNKNOWN
        var handedOver = false
        repeat(ATTEMPTS) { attempt ->
            val before = arrivalCount.get()
            last = trySend(d, message)
            if (last == IQMessageStatus.SUCCESS) {
                handedOver = true
                if (awaitReport(id, message, before)) return SendResult.Delivered
            } else if (last == IQMessageStatus.FAILURE_DEVICE_NOT_CONNECTED || last == IQMessageStatus.FAILURE_INVALID_DEVICE) {
                return SendResult.Failed(failureReason(last))
            } else if (attempt < ATTEMPTS - 1) {
                delay(RETRY_WAIT_MS)
            }
        }
        // The raw answers from Garmin Connect, so a failure can be reported precisely.
        val details = " (open: ${opened.name}, send: ${last.name})"
        if (handedOver) {
            return SendResult.Failed("Garmin Connect delivered the message but the watch app never answered. Make sure the metronome is open on the watch and send again.$details")
        }
        return SendResult.Failed((openedReason(opened) ?: failureReason(last)) + details)
    }

    /** Waits a moment for a new state report from the watch that shows it acted on [message]. */
    private suspend fun awaitReport(id: Long, message: Map<String, Any>, before: Int): Boolean {
        var waited = 0L
        while (waited < CONFIRM_MS) {
            val a = arrivals[id]
            if (a != null && a.first > before && confirms(message, a.second)) return true
            delay(POLL_MS)
            waited += POLL_MS
        }
        return false
    }

    /** What the open answer adds to a failed send, or null when it says nothing useful. */
    private fun openedReason(s: IQOpenApplicationStatus): String? = when (s) {
        IQOpenApplicationStatus.APP_IS_NOT_INSTALLED -> "The metronome is not installed on the watch."
        IQOpenApplicationStatus.PROMPT_SHOWN_ON_DEVICE -> "Accept opening the metronome on the watch, then send again."
        else -> null
    }

    private suspend fun trySend(d: IQDevice, message: Map<String, Any>): IQMessageStatus =
        suspendCancellableCoroutine { cont ->
            try {
                ciq.sendMessage(d, app, message) { _, _, status -> if (cont.isActive) cont.resume(status) }
            } catch (e: Exception) {
                if (cont.isActive) cont.resume(IQMessageStatus.FAILURE_UNKNOWN)
            }
        }

    private suspend fun tryOpen(d: IQDevice): IQOpenApplicationStatus =
        suspendCancellableCoroutine { cont ->
            try {
                ciq.openApplication(d, app) { _, _, status -> if (cont.isActive) cont.resume(status) }
            } catch (e: Exception) {
                if (cont.isActive) cont.resume(IQOpenApplicationStatus.UNKNOWN_FAILURE)
            }
        }

    override fun stop() {
        try {
            ciq.unregisterAllForEvents()
            ciq.shutdown(appContext)
        } catch (e: Exception) {
            // Already shut down, nothing to do.
        }
        listening.clear()
        sdkReady = false
    }

    private companion object {
        const val OPEN_WAIT_MS = 2500L
        const val RETRY_WAIT_MS = 2500L
        const val ATTEMPTS = 5
        const val CONFIRM_MS = 2000L
        const val POLL_MS = 100L
    }
}
