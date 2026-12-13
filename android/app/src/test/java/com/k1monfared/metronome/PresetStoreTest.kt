package com.k1monfared.metronome

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetStoreTest {
    private fun tempFile(): File = File.createTempFile("presets", ".json").also { it.delete(); it.deleteOnExit() }
    private fun p(name: String, bpm: Int = 100) = Preset.default().copy(name = name, bpm = bpm)

    @Test fun saveThenLoadRoundTrips() {
        val f = tempFile()
        val a = p("Waltz", 90).withBeats(3).withBeatCycled(1)
        val b = p("Rock", 140).copy(phone = Sound(1, 2, 1, 50), watch = Sound(0, 3, 2, 75), step = 5)
        val s = FilePresetStore(f)
        assertTrue(s.save(a))
        assertTrue(s.save(b))
        assertEquals(listOf(a, b), FilePresetStore(f).loadAll())
    }

    @Test fun blankNameRefused() {
        val s = FilePresetStore(tempFile())
        assertFalse(s.save(p("")))
        assertFalse(s.save(p("   ")))
        assertTrue(s.loadAll().isEmpty())
    }

    @Test fun invalidPresetRefused() {
        val s = FilePresetStore(tempFile())
        assertFalse(s.save(p("Bad", 9999)))
        assertTrue(s.loadAll().isEmpty())
    }

    @Test fun duplicateNameReplaces() {
        val s = FilePresetStore(tempFile())
        s.save(p("Rock", 100))
        s.save(p("Jazz", 80))
        s.save(p("Rock", 150))
        val all = s.loadAll()
        assertEquals(2, all.size)
        assertEquals("Rock", all[0].name)
        assertEquals(150, all[0].bpm)
    }

    @Test fun nameIsTrimmed() {
        val s = FilePresetStore(tempFile())
        s.save(p("  Rock  "))
        assertEquals("Rock", s.loadAll().single().name)
    }

    @Test fun deleteRemoves() {
        val s = FilePresetStore(tempFile())
        s.save(p("A")); s.save(p("B"))
        s.delete("A")
        assertEquals(listOf("B"), s.loadAll().map { it.name })
    }

    @Test fun renameWorksAndRefusesExistingName() {
        val s = FilePresetStore(tempFile())
        s.save(p("A")); s.save(p("B"))
        assertFalse(s.rename("A", "B"))
        assertFalse(s.rename("A", " "))
        assertTrue(s.rename("A", "C"))
        assertEquals(listOf("C", "B"), s.loadAll().map { it.name })
    }

    @Test fun renameMissingFails() {
        assertFalse(FilePresetStore(tempFile()).rename("nope", "x"))
    }

    @Test fun corruptFileGivesEmptyList() {
        val f = tempFile()
        f.writeText("{ this is not json")
        assertTrue(FilePresetStore(f).loadAll().isEmpty())
    }

    @Test fun missingFileGivesEmptyList() {
        assertTrue(FilePresetStore(tempFile()).loadAll().isEmpty())
    }

    @Test fun invalidEntrySkipped() {
        val f = tempFile()
        val s = FilePresetStore(f)
        s.save(p("Good"))
        val text = f.readText().replace("\"bpm\":100", "\"bpm\":9999")
        f.writeText(text)
        s.save(p("Other"))
        // Rewriting loses the bad entry because it was skipped on load
        assertEquals(listOf("Other"), FilePresetStore(f).loadAll().map { it.name })
    }

    @Test fun versionOneFileIsReadWithTheSoundOnBothSides() {
        val f = tempFile()
        f.writeText(
            """{"version":1,"presets":[{"name":"Old","bpm":90,"beats":3,"pattern":[2,1,1],
            "feedback":1,"primaryTone":2,"secondaryTone":1,"vibration":50,"step":5}]}""",
        )
        val p = FilePresetStore(f).loadAll().single()
        assertEquals(Sound(1, 2, 1, 50), p.phone)
        assertEquals(Sound(1, 2, 1, 50), p.watch)
        assertEquals(5, p.step)
    }

    @Test fun memoryStoreBehavesTheSame() {
        val s = MemoryPresetStore()
        assertFalse(s.save(p("")))
        assertTrue(s.save(p("A", 90)))
        assertTrue(s.save(p("A", 95)))
        assertEquals(1, s.loadAll().size)
        assertEquals(95, s.loadAll()[0].bpm)
    }
}
