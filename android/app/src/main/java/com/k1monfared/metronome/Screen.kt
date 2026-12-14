package com.k1monfared.metronome

import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** When the phone keeps its screen on. */
enum class KeepOn(val label: String) {
    NEVER("Never"),
    PLAYING("Only when playing"),
    ALWAYS("Always"),
}

/** Keeping the screen on, and whether it is dimmed while kept on. Never means whatever the phone does. */
data class ScreenSettings(val keepOn: KeepOn = KeepOn.NEVER, val dim: Boolean = false) {
    fun awake(playing: Boolean) = keepOn == KeepOn.ALWAYS || (keepOn == KeepOn.PLAYING && playing)
}

/** The screen settings, kept in preferences when [prefs] is given, in memory otherwise. */
class ScreenStore(private val prefs: SharedPreferences? = null) {
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<ScreenSettings> = _settings

    fun update(change: (ScreenSettings) -> ScreenSettings) {
        val next = change(_settings.value)
        _settings.value = next
        prefs?.edit()?.putInt("keepOn", next.keepOn.ordinal)?.putBoolean("dim", next.dim)?.apply()
    }

    private fun load(): ScreenSettings {
        val p = prefs ?: return ScreenSettings()
        return ScreenSettings(KeepOn.entries.getOrElse(p.getInt("keepOn", 0)) { KeepOn.NEVER }, p.getBoolean("dim", false))
    }
}
