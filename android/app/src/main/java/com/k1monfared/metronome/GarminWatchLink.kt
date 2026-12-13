package com.k1monfared.metronome

import android.content.Context
import com.garmin.android.connectiq.ConnectIQ
import com.garmin.android.connectiq.ConnectIQ.IQMessageStatus
import com.garmin.android.connectiq.ConnectIQ.IQOpenApplicationStatus
import com.garmin.android.connectiq.ConnectIQ.IQSdkErrorStatus
import com.garmin.android.connectiq.IQApp
import com.garmin.android.connectiq.IQDevice
import kotlin.coroutines.resume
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

/** The real link, over the Connect IQ Mobile SDK and Garmin Connect Mobile. */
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

    private val _watchState = MutableStateFlow<WatchState?>(null)
    override val watchState: StateFlow<WatchState?> = _watchState

    private var device: IQDevice? = null
    private var sdkReady = false

    override fun start(context: Context) {
        try {
            ciq.initialize(appContext, false, object : ConnectIQ.ConnectIQListener {
                override fun onSdkReady() {
                    sdkReady = true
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

    /** Pick the first connected watch, listen to it, and check the metronome is installed on it. */
    private fun refresh() {
        if (!sdkReady) return
        try {
            val known = ciq.knownDevices.orEmpty()
            val connected = known.firstOrNull { ciq.getDeviceStatus(it) == IQDevice.IQDeviceStatus.CONNECTED }
            // Listen for status changes on every known watch so a connection later on is noticed.
            known.forEach { d ->
                ciq.registerForDeviceEvents(d) { _, _ -> refresh() }
            }
            if (connected == null) {
                device = null
                _status.value = LinkStatus.NoWatch
                return
            }
            device = connected
            ciq.registerForAppEvents(connected, app) { _, _, message, _ ->
                parseState(message)?.let { _watchState.value = it }
            }
            ciq.getApplicationInfo(WATCH_APP_ID, connected, object : ConnectIQ.IQApplicationInfoListener {
                override fun onApplicationInfoReceived(app: IQApp) {
                    _status.value = LinkStatus.Ready(connected.friendlyName)
                }

                override fun onApplicationNotInstalled(applicationId: String) {
                    _status.value = LinkStatus.AppMissing(connected.friendlyName)
                }
            })
        } catch (e: Exception) {
            _status.value = LinkStatus.Unavailable("Garmin Connect is not responding.")
        }
    }

    override suspend fun send(message: Map<String, Any>): SendResult {
        val d = device ?: return SendResult.Failed("No watch is connected.")
        if (_status.value is LinkStatus.AppMissing) {
            return SendResult.Failed("The metronome is not installed on the watch.")
        }
        val first = trySend(d, message)
        if (first == IQMessageStatus.SUCCESS) return SendResult.Delivered
        if (first == IQMessageStatus.FAILURE_DEVICE_NOT_CONNECTED || first == IQMessageStatus.FAILURE_INVALID_DEVICE) {
            return SendResult.Failed(failureReason(first))
        }
        // The watch app is probably not running: ask the watch to open it, wait, try once more.
        val open = tryOpen(d)
        if (open == IQOpenApplicationStatus.APP_IS_NOT_INSTALLED) {
            return SendResult.Failed("The metronome is not installed on the watch.")
        }
        delay(OPEN_WAIT_MS)
        val second = trySend(d, message)
        return if (second == IQMessageStatus.SUCCESS) SendResult.Delivered else SendResult.Failed(failureReason(second))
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
        sdkReady = false
    }

    private companion object {
        const val OPEN_WAIT_MS = 2000L
    }
}
