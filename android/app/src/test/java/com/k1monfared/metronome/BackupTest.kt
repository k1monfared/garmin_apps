package com.k1monfared.metronome

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private val a = Preset.default().copy(name = "Waltz", bpm = 90, beats = 3, pattern = listOf(2, 1, 1))
    private val b = Preset.default().copy(name = "March", bpm = 120)

    @Test fun presetsSurviveAFileRoundTrip() {
        assertEquals(listOf(a, b), Backup.readPresets(Backup.presetsText(listOf(a, b))))
    }

    @Test fun aSilentPhoneSurvivesTheRoundTrip() {
        val quiet = a.copy(phone = a.phone.with(sound = false, vibration = false))
        assertEquals(listOf(quiet), Backup.readPresets(Backup.presetsText(listOf(quiet))))
    }

    @Test fun otherTextIsNotAPresetsFile() {
        assertNull(Backup.readPresets("hello"))
        assertNull(Backup.readPresets("{}"))
        assertNull(Backup.readPresets("""{"app":"other","kind":"presets","presets":[]}"""))
        assertNull(Backup.readPresets(Backup.settingsText(FlashSettings(), VibrationMethod.ALARM)))
    }

    @Test fun badEntriesAreSkippedAndGoodOnesKept() {
        val text = Backup.presetsText(listOf(a)).replace("\"presets\": [", "\"presets\": [{\"name\":\"broken\"},")
        assertEquals(listOf(a), Backup.readPresets(text))
    }

    @Test fun outOfRangePresetsAreDropped() {
        val text = Backup.presetsText(listOf(a.copy(bpm = 5000)))
        assertEquals(emptyList<Preset>(), Backup.readPresets(text))
    }

    @Test fun anExactCopyIsSkipped() {
        val plan = Backup.plan(listOf(a), listOf(a, b))
        assertEquals(listOf(b), plan.toSave)
        assertEquals(1, plan.alreadyThere)
    }

    @Test fun aSameNameWithOtherContentGetsAFreeName() {
        val other = a.copy(bpm = 60)
        val plan = Backup.plan(listOf(a, a.copy(name = "Waltz 2")), listOf(other))
        assertEquals(listOf("Waltz 3"), plan.toSave.map { it.name })
        assertEquals(0, plan.alreadyThere)
    }

    @Test fun twoNewPresetsWithTheSameNameStayApart() {
        val plan = Backup.plan(emptyList(), listOf(a, a.copy(bpm = 60)))
        assertEquals(listOf("Waltz", "Waltz 2"), plan.toSave.map { it.name })
    }

    @Test fun settingsSurviveAFileRoundTrip() {
        val flash = FlashSettings(
            lightUpDots = true, flashScreen = true, accentColor = FLASH_PALETTE[2], normalColor = FLASH_PALETTE[7],
            torch = TorchMode.EVERY, screenMs = 700,
        )
        val back = Backup.readSettings(Backup.settingsText(flash, VibrationMethod.MEDIA))
        assertNotNull(back)
        assertEquals(flash, back!!.flash)
        assertEquals(VibrationMethod.MEDIA, back.vibrationMethod)
    }

    @Test fun unknownSettingsValuesKeepTheirDefaults() {
        val text = """{"app":"metronome-presets","kind":"settings","accentColor":123,"torch":"LASER","screenMs":5,"vibrationMethod":"X"}"""
        val s = Backup.readSettings(text)!!
        assertEquals(FlashSettings(), s.flash)
        assertEquals(VibrationMethod.ALARM, s.vibrationMethod)
    }

    @Test fun aPresetsFileIsNotASettingsFile() {
        assertNull(Backup.readSettings(Backup.presetsText(listOf(a))))
        assertNull(Backup.readSettings("not json"))
    }

    @Test fun importSentences() {
        assertEquals("Imported 1 preset.", importSentence(1, 0, false))
        assertEquals("Imported 2 presets. 1 already saved.", importSentence(2, 1, false))
        assertTrue(importSentence(0, 0, true).contains("no valid presets"))
    }
}
