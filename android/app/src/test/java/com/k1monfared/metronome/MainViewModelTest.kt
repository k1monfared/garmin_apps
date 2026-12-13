package com.k1monfared.metronome

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    private val store = MemoryPresetStore()
    private val link = FakeWatchLink()
    private val scope = TestScope(UnconfinedTestDispatcher())
    private fun vm() = MainViewModel(store, link, scope)

    @Test fun startsAtDefaultPreset() {
        assertEquals(Preset.default(), vm().current.value)
    }

    @Test fun editsKeepPresetValid() {
        val v = vm()
        v.setBeats(3)
        v.setBpm(9999)
        v.setBeats(40)
        v.setBpm(-4)
        assertTrue(v.current.value.isValid())
        assertEquals(16, v.current.value.beats)
        assertEquals(2, v.current.value.bpm)
        v.setBeats(3)
        assertEquals(3, v.current.value.pattern.size)
    }

    @Test fun badOptionValuesAreIgnored() {
        val v = vm()
        v.setStep(3); v.setVibration(60); v.setFeedback(7); v.setPrimaryTone(9); v.setSecondaryTone(-1)
        assertEquals(Preset.default(), v.current.value)
        v.setStep(10); v.setVibration(50); v.setFeedback(0); v.setPrimaryTone(2); v.setSecondaryTone(1)
        val c = v.current.value
        assertEquals(listOf(10, 50, 0, 2, 1), listOf(c.step, c.vibration, c.feedback, c.primaryTone, c.secondaryTone))
    }

    @Test fun cycleBeatChangesThePattern() {
        val v = vm()
        v.cycleBeat(0)
        assertEquals(1, v.current.value.pattern[0])
    }

    @Test fun saveBlankNameRefused() {
        val v = vm()
        v.saveCurrent("  ")
        assertTrue(v.presets.value.isEmpty())
        assertNotNull(v.message.value)
    }

    @Test fun saveThenListedAndLoadable() {
        val v = vm()
        v.setBpm(77); v.setBeats(5)
        v.saveCurrent("Slow five")
        assertEquals(listOf("Slow five"), v.presets.value.map { it.name })
        v.setBpm(200)
        v.load("Slow five")
        assertEquals(77, v.current.value.bpm)
        assertEquals(5, v.current.value.beats)
    }

    @Test fun duplicateSaveReplaces() {
        val v = vm()
        v.setBpm(80); v.saveCurrent("A")
        v.setBpm(90); v.saveCurrent("A")
        assertEquals(1, v.presets.value.size)
        assertEquals(90, v.presets.value[0].bpm)
    }

    @Test fun deleteAndRename() {
        val v = vm()
        v.saveCurrent("A"); v.saveCurrent("B")
        v.rename("A", "B")
        assertNotNull(v.message.value)
        assertEquals(listOf("A", "B"), v.presets.value.map { it.name })
        v.rename("A", "C")
        v.delete("B")
        assertEquals(listOf("C"), v.presets.value.map { it.name })
    }

    @Test fun sendCurrentSendsWireOnce() {
        val v = vm()
        v.setBpm(140)
        v.sendCurrent()
        assertEquals(1, link.sent.size)
        assertEquals(140, link.sent[0]["bpm"])
        assertEquals(1, link.sent[0]["m"])
        assertEquals("Sent to the watch.", v.message.value)
    }

    @Test fun sendPresetSendsTheSavedOne() {
        val v = vm()
        v.setBpm(60); v.saveCurrent("Slow")
        v.setBpm(200)
        v.sendPreset("Slow")
        assertEquals(60, link.sent.single()["bpm"])
    }

    @Test fun sendWhileNotReadyDoesNotSendAndSaysWhy() {
        link.statusFlow.value = LinkStatus.NoWatch
        val v = vm()
        v.sendCurrent()
        assertTrue(link.sent.isEmpty())
        assertEquals("No watch is connected.", v.message.value)
        link.statusFlow.value = LinkStatus.Unavailable("Garmin Connect is not installed.")
        v.sendCurrent()
        assertEquals("Garmin Connect is not installed.", v.message.value)
        link.statusFlow.value = LinkStatus.AppMissing("Fenix")
        v.sendCurrent()
        assertEquals("The metronome is not installed on the watch.", v.message.value)
        assertTrue(link.sent.isEmpty())
    }

    @Test fun sendFailureShowsReason() {
        link.nextResult = SendResult.Failed("The watch app did not respond.")
        val v = vm()
        v.sendCurrent()
        assertEquals("The watch app did not respond.", v.message.value)
    }

    @Test fun startAndStopSendCodesTwoAndThree() {
        val v = vm()
        v.startWatch()
        v.stopWatch()
        assertEquals(listOf(2, 3), link.sent.map { it["m"] })
    }

    @Test fun watchStateIsExposed() {
        val v = vm()
        assertNull(v.watch.value)
        link.stateFlow.value = WatchState(true, 120, 4)
        assertEquals(WatchState(true, 120, 4), v.watch.value)
        assertEquals(LinkStatus.Ready("Test watch"), v.link.value)
    }

    @Test fun consumeMessageClears() {
        val v = vm()
        v.saveCurrent("")
        v.consumeMessage()
        assertNull(v.message.value)
    }

    @Test fun savedPresetsLoadedAtStart() {
        store.save(Preset.default().copy(name = "Old"))
        assertEquals(listOf("Old"), vm().presets.value.map { it.name })
        assertFalse(vm().presets.value.isEmpty())
    }
}
