package com.k1monfared.metronome

/** "Fenix", or "2 watches" when there are several, for a sentence about where something was sent. */
fun watchNames(names: List<String>): String = if (names.size == 1) names[0] else "${names.size} watches"

/** One sentence for the snackbar after a send. [verb] is for example "Sent to" or "Started on". */
fun describeSend(verb: String, results: Map<Long, SendResult>, devices: List<WatchDevice>): String {
    fun name(id: Long) = devices.firstOrNull { it.id == id }?.name ?: "Watch"
    val ok = results.filterValues { it is SendResult.Delivered }.keys.map(::name)
    val failed = results.filterValues { it is SendResult.Failed }
        .map { (id, r) -> "${name(id)}: ${(r as SendResult.Failed).reason}" }
    val good = if (ok.isEmpty()) "" else "$verb ${watchNames(ok)}."
    return (listOf(good) + failed).filter { it.isNotEmpty() }.joinToString(" ")
}

/** Why nothing can be sent to a watch right now, or null when there are targets. */
fun noTargetReason(link: LinkStatus, devices: List<WatchDevice>, selected: Set<Long>): String? {
    if (link is LinkStatus.Unavailable) return link.reason
    if (link is LinkStatus.Searching) return "Still looking for the watch."
    if (targetsFor(devices, selected).isNotEmpty()) return null
    val able = devices.filter { it.canReceive }
    return when {
        devices.isEmpty() -> "No watch is paired in Garmin Connect."
        able.isEmpty() && devices.any { it.connected && it.appInstalled == false } ->
            "The metronome is not installed on the watch."
        able.isEmpty() -> "No watch is connected."
        else -> "Choose at least one watch."
    }
}
