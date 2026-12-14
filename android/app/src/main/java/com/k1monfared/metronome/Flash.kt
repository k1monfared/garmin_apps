package com.k1monfared.metronome

import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** One beat the phone played, for the flashes. [accent] is true for an accent beat, false for a normal one. */
data class BeatEvent(val index: Int, val accent: Boolean)

/** When the camera light blinks. */
enum class TorchMode(val label: String) {
    OFF("Off"),
    ACCENT("Accent beats"),
    EVERY("Every beat"),
}

/** Colors people can pick for the flashes, as opaque ARGB. The first is the accent default, the sixth the normal default. */
val FLASH_PALETTE: List<Int> = listOf(
    0xFFFF9800.toInt(), // orange
    0xFFF44336.toInt(), // red
    0xFFE91E63.toInt(), // pink
    0xFF9C27B0.toInt(), // purple
    0xFF3F51B5.toInt(), // indigo
    0xFF2196F3.toInt(), // blue
    0xFF00BCD4.toInt(), // cyan
    0xFF4CAF50.toInt(), // green
    0xFFFFEB3B.toInt(), // yellow
    0xFFFFFFFF.toInt(), // white
)

/** How long the screen flash can last. The default is the second one. */
val SCREEN_MS_OPTIONS: List<Int> = listOf(200, 400, 700, 1000)

/** How the phone lights up on the beat. Everything is off until the user turns it on. */
data class FlashSettings(
    val lightUpDots: Boolean = false,
    val flashScreen: Boolean = false,
    val accentColor: Int = FLASH_PALETTE[0],
    val normalColor: Int = FLASH_PALETTE[5],
    val torch: TorchMode = TorchMode.OFF,
    /** How long the screen flash takes to fade out, in milliseconds. One of [SCREEN_MS_OPTIONS]. */
    val screenMs: Int = SCREEN_MS_OPTIONS[1],
) {
    /** Whether any of the three lights is on. */
    val anyLight: Boolean get() = lightUpDots || flashScreen || torch != TorchMode.OFF

    fun colorFor(accent: Boolean) = if (accent) accentColor else normalColor

    /** Whether the camera light blinks for this kind of beat. */
    fun torchFor(accent: Boolean) = when (torch) {
        TorchMode.OFF -> false
        TorchMode.ACCENT -> accent
        TorchMode.EVERY -> true
    }
}

/** The flash settings, kept in the app's private preferences when [prefs] is given, in memory otherwise. */
class FlashStore(private val prefs: SharedPreferences? = null) {
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<FlashSettings> = _settings

    fun update(change: (FlashSettings) -> FlashSettings) {
        val next = change(_settings.value)
        _settings.value = next
        prefs?.edit()
            ?.putBoolean("lightUpDots", next.lightUpDots)
            ?.putBoolean("flashScreen", next.flashScreen)
            ?.putInt("accentColor", next.accentColor)
            ?.putInt("normalColor", next.normalColor)
            ?.putInt("torch", next.torch.ordinal)
            ?.putInt("screenMs", next.screenMs)
            ?.apply()
    }

    private fun load(): FlashSettings {
        val p = prefs ?: return FlashSettings()
        val d = FlashSettings()
        return FlashSettings(
            lightUpDots = p.getBoolean("lightUpDots", d.lightUpDots),
            flashScreen = p.getBoolean("flashScreen", d.flashScreen),
            accentColor = p.getInt("accentColor", d.accentColor),
            normalColor = p.getInt("normalColor", d.normalColor),
            torch = TorchMode.entries.getOrElse(p.getInt("torch", 0)) { TorchMode.OFF },
            screenMs = p.getInt("screenMs", d.screenMs).takeIf { it in SCREEN_MS_OPTIONS } ?: d.screenMs,
        )
    }
}
