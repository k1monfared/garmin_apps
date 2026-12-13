package com.k1monfared.metronome

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.net.Uri
import android.os.PowerManager
import android.os.Vibrator
import android.provider.Settings

/** What the phone says about vibration, read without changing anything. */
data class VibrationCheck(
    val hasMotor: Boolean,
    val hapticFeedbackOn: Boolean,
    val ringerSilent: Boolean,
    val batteryUnrestricted: Boolean,
)

/** Plain sentences about what in the check may be blocking vibration. Pure, so it can be tested. */
fun adviceFor(c: VibrationCheck): List<String> {
    if (!c.hasMotor) return listOf("This phone reports no vibration motor, so vibration cannot work here.")
    val out = mutableListOf<String>()
    if (!c.hapticFeedbackOn) out += "Touch feedback is off. On some phones that also silences short vibrations."
    if (c.ringerSilent) out += "The phone is on silent. Some phones block all vibration then."
    if (!c.batteryUnrestricted) out += "Battery use for this app is optimised. That can stop vibration when the screen is off."
    if (out.isEmpty()) out += "Nothing suspicious found. Try another method below, and check the vibration intensity for alarms and media in sound settings."
    return out
}

/** How the buzz is labelled to Android. Some phones only let certain labels through. */
enum class VibrationMethod(val label: String, val usage: Int?) {
    ALARM("Alarm", AudioAttributes.USAGE_ALARM),
    MEDIA("Media", AudioAttributes.USAGE_MEDIA),
    TOUCH("Touch", AudioAttributes.USAGE_ASSISTANCE_SONIFICATION),
    PLAIN("Plain", null),
}

/** The app's own settings, kept in its private preferences only. Nothing here touches the phone's settings. */
class AppSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("app", Context.MODE_PRIVATE)

    var vibrationMethod: VibrationMethod
        get() = VibrationMethod.entries.getOrElse(prefs.getInt(KEY, 0)) { VibrationMethod.ALARM }
        set(v) { prefs.edit().putInt(KEY, v.ordinal).apply() }

    private companion object {
        const val KEY = "vibrationMethod"
    }
}

object VibrationHelp {
    fun read(context: Context): VibrationCheck {
        val app = context.applicationContext
        val vibrator = app.getSystemService(Vibrator::class.java)
        val haptic = Settings.System.getInt(app.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0
        val ringer = app.getSystemService(AudioManager::class.java)?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        val battery = app.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(app.packageName) ?: true
        return VibrationCheck(vibrator?.hasVibrator() ?: false, haptic, ringer == AudioManager.RINGER_MODE_SILENT, battery)
    }

    /** Opens a screen of the phone's own settings. The user changes things there and can change them back there. */
    private fun open(context: Context, intent: Intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            // No such screen on this phone, nothing to do.
        }
    }

    fun openSoundSettings(c: Context) = open(c, Intent(Settings.ACTION_SOUND_SETTINGS))

    fun openAppSettings(c: Context) =
        open(c, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}")))

    fun openBatterySettings(c: Context) = open(c, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
}
