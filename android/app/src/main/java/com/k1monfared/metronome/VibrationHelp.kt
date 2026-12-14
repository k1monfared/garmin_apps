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
    /** The phone's own vibration strength per kind, 0 is off. Null when the phone does not say. */
    val alarmStrength: Int? = null,
    val mediaStrength: Int? = null,
    val touchStrength: Int? = null,
)

/** Plain sentences about what in the check may be blocking vibration. Pure, so it can be tested. */
fun adviceFor(c: VibrationCheck): List<String> {
    if (!c.hasMotor) return listOf("This phone reports no vibration motor, so vibration cannot work here.")
    val out = mutableListOf<String>()
    val off = listOf(
        VibrationMethod.ALARM to c.alarmStrength,
        VibrationMethod.MEDIA to c.mediaStrength,
        VibrationMethod.TOUCH to c.touchStrength,
    ).filter { it.second == 0 }.map { it.first.label }
    val on = listOf(
        VibrationMethod.ALARM to c.alarmStrength,
        VibrationMethod.MEDIA to c.mediaStrength,
        VibrationMethod.TOUCH to c.touchStrength,
    ).filter { (it.second ?: 0) > 0 }.map { it.first.label }
    if (off.isNotEmpty()) {
        val fix = if (on.isEmpty()) "Turn it on in the sound settings." else "Turn it on in the sound settings, or choose ${on.joinToString(" or ")} below."
        out += "${off.joinToString(", ")} vibration is off in the phone's settings. The app cannot buzz through a kind that is off. $fix"
    }
    if (!c.hapticFeedbackOn) out += "Touch feedback is off. On some phones that also silences short vibrations."
    if (c.ringerSilent) out += "The phone is on silent. Some phones block all vibration then."
    if (!c.batteryUnrestricted) out += "Battery use for this app is optimised. That can stop vibration when the screen is off."
    if (out.isEmpty()) out += "Nothing suspicious found. Try another method below, and check the vibration intensity for alarms and media in sound settings."
    return out
}

/** How the buzz is labelled to Android. Some phones only let certain labels through. */
enum class VibrationMethod(val label: String, val usage: Int?, val about: String) {
    ALARM("Alarm", AudioAttributes.USAGE_ALARM, "Labelled as an alarm. The one that works on most phones, even when touch feedback is off."),
    MEDIA("Media", AudioAttributes.USAGE_MEDIA, "Labelled as media. Follows the phone's media vibration strength."),
    TOUCH("Touch", AudioAttributes.USAGE_ASSISTANCE_SONIFICATION, "Labelled as touch feedback. Needs touch vibration on in the phone's sound settings."),
    PLAIN("Plain", null, "No label at all. Some phones only vibrate this way."),
}

/** The app's own settings, kept in its private preferences only. Nothing here touches the phone's settings. */
class AppSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("app", Context.MODE_PRIVATE)

    var vibrationMethod: VibrationMethod
        get() = VibrationMethod.entries.getOrElse(prefs.getInt(KEY, 0)) { VibrationMethod.ALARM }
        set(v) { prefs.edit().putInt(KEY, v.ordinal).apply() }

    /** Calls [onChange] whenever the method changes, also from an imported settings file. Call the result to stop. */
    fun observe(onChange: (VibrationMethod) -> Unit): () -> Unit {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY) onChange(vibrationMethod)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        return { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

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
        return VibrationCheck(
            vibrator?.hasVibrator() ?: false, haptic, ringer == AudioManager.RINGER_MODE_SILENT, battery,
            strength(app, "alarm_vibration_intensity"), strength(app, "media_vibration_intensity"),
            strength(app, "haptic_feedback_intensity"),
        )
    }

    /** A vibration strength the phone keeps under [key], 0 is off, or null when this phone does not keep one. */
    private fun strength(context: Context, key: String): Int? = try {
        Settings.System.getInt(context.contentResolver, key)
    } catch (e: Exception) {
        null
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
