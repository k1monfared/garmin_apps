package com.k1monfared.metronome

import com.k1monfared.metronome.FakeWatchLink.Companion.watch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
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
    private var link = FakeWatchLink()
    private val player = FakePlayer()
    private val selection = MemorySelectionStore()
    private val scope = TestScope(UnconfinedTestDispatcher())
    private fun vm() = MainViewModel(store, link, player, selection, scope = scope)
    private fun twoWatches() { link = FakeWatchLink(listOf(watch(1, "Fenix"), watch(2, "Venu"))) }
    private fun codes() = link.sent.map { it.first["m"] }

    // Editing

    @Test fun startsAtDefaultPreset() {
        assertEquals(Preset.default(), vm().current.value)
    }

    @Test fun editsKeepPresetValid() {
        val v = vm()
        v.setBeats(3); v.setBpm(9999); v.setBeats(40); v.setBpm(-4)
        assertTrue(v.current.value.isValid())
        assertEquals(16, v.current.value.beats)
        assertEquals(2, v.current.value.bpm)
        v.setBeats(3)
        assertEquals(3, v.current.value.pattern.size)
    }

    @Test fun badOptionValuesAreIgnored() {
        val v = vm()
        for (side in Side.values()) {
            v.setVibration(side, 60); v.setPrimaryTone(side, 99); v.setSecondaryTone(side, -1)
        }
        v.setPrimaryTone(Side.WATCH, 4)
        v.setStep(3)
        assertEquals(Preset.default(), v.current.value)
    }

    @Test fun phoneAndWatchSoundsAreEditedSeparately() {
        val v = vm()
        v.toggleSound(Side.WATCH); v.setVibration(Side.WATCH, 50)
        v.setPrimaryTone(Side.PHONE, 2); v.setSecondaryTone(Side.PHONE, 1)
        assertEquals(listOf(2 to true, 1 to false), player.previews)
        val c = v.current.value
        assertEquals(Sound(1, 0, 3, 50), c.watch)
        assertEquals(Sound(0, 2, 1, 100), c.phone)
    }

    @Test fun phoneHasMoreSoundsThanTheWatchAndWatchChoicesAreNotPreviewed() {
        val v = vm()
        v.setPrimaryTone(Side.PHONE, 9)
        assertEquals(9, v.current.value.phone.primaryTone)
        v.setPrimaryTone(Side.WATCH, 3)
        assertEquals(listOf(9 to true), player.previews)
        v.setPrimaryTone(Side.WATCH, 4)
        assertEquals(3, v.current.value.watch.primaryTone)
    }

    @Test fun noPreviewWhileThePhoneIsPlaying() {
        val v = vm()
        v.startWith(StartTarget.PHONE)
        v.setPrimaryTone(Side.PHONE, 5)
        v.previewCurrent(Side.PHONE, true)
        assertTrue(player.previews.isEmpty())
        v.toggleStart()
        v.previewCurrent(Side.PHONE, false)
        assertEquals(listOf(3 to false), player.previews)
    }

    @Test fun cycleBeatChangesThePattern() {
        val v = vm()
        v.cycleBeat(0)
        assertEquals(1, v.current.value.pattern[0])
    }

    @Test fun editsReachThePlayerOnlyWhilePlaying() {
        val v = vm()
        v.setBpm(120)
        assertTrue(player.updates.isEmpty())
        v.startWith(StartTarget.PHONE)
        v.setBpm(140)
        assertEquals(140, player.updates.last().bpm)
    }

    // Presets

    private fun playedOnly(beats: Int, played: Set<Int>, bpm: Int = 355) =
        Preset.default().copy(bpm = bpm, beats = beats, pattern = List(beats) { if (it + 1 in played) 1 else 0 })

    @Test fun defaultNameIsTheGapsBetweenPlayedBeats() {
        assertEquals("7b_355bpm_322", playedOnly(7, setOf(1, 4, 6)).defaultName())
        assertEquals("7b_355bpm_1111111", playedOnly(7, (1..7).toSet()).defaultName())
        assertEquals("4b_100bpm_4", playedOnly(4, setOf(1), 100).defaultName())
        assertEquals("4b_100bpm_0", playedOnly(4, emptySet(), 100).defaultName())
        // The bar starts on a silent beat: the gap wraps round to the first played beat.
        assertEquals("4b_100bpm_22", playedOnly(4, setOf(2, 4), 100).defaultName())
    }

    @Test fun saveBlankNameUsesTheDescriptiveDefault() {
        val v = vm()
        v.setBeats(7); v.setBpm(355)
        v.saveCurrent("  ")
        assertEquals(listOf("7b_355bpm_1111111"), v.presets.value.map { it.name })
    }

    @Test fun suggestedNameFollowsTheEditedPattern() {
        val v = vm()
        v.setBeats(7); v.setBpm(355)
        assertEquals("7b_355bpm_1111111", v.suggestedName())
        // Cycling a beat until it is silent drops it from the name.
        while (v.current.value.pattern[3] != Limits.BEAT_OFF) v.cycleBeat(3)
        while (v.current.value.pattern[1] != Limits.BEAT_OFF) v.cycleBeat(1)
        // Played beats are now 1, 3, 5, 6, 7 of 7, so the gaps are 2, 2, 1, 1, 1.
        assertEquals("7b_355bpm_22111", v.suggestedName())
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
        v.rename("A", "C")
        v.delete("B")
        assertEquals(listOf("C"), v.presets.value.map { it.name })
    }

    @Test fun savedPresetsLoadedAtStart() {
        store.save(Preset.default().copy(name = "Old"))
        assertEquals(listOf("Old"), vm().presets.value.map { it.name })
    }

    // Starting and stopping

    @Test fun shortStartPlaysOnThePhoneOnly() {
        val v = vm()
        v.toggleStart()
        assertEquals(1, player.started.size)
        assertTrue(link.sent.isEmpty())
        assertTrue(v.running.value)
    }

    @Test fun startAgainStopsThePhone() {
        val v = vm()
        v.toggleStart()
        v.toggleStart()
        assertEquals(1, player.stops)
        assertFalse(v.running.value)
        assertTrue(link.sent.isEmpty())
    }

    @Test fun watchOnlySendsPresetThenStartAndLeavesThePhoneSilent() {
        val v = vm()
        v.setBpm(140)
        v.startWith(StartTarget.WATCH)
        assertEquals(listOf(1, 2), codes())
        assertEquals(140, link.sent[0].first["bpm"])
        assertTrue(player.started.isEmpty())
        assertTrue(v.running.value)
        assertEquals("Started on Fenix.".replace("Fenix", "Test watch"), v.message.value)
    }

    @Test fun bothStartsTheWatchThenThePhone() {
        val v = vm()
        v.startWith(StartTarget.BOTH)
        assertEquals(listOf(1, 2), codes())
        assertEquals(1, player.started.size)
    }

    @Test fun bothWithoutAWatchStillPlaysOnThePhoneAndSaysWhy() {
        link = FakeWatchLink(emptyList())
        val v = vm()
        v.startWith(StartTarget.BOTH)
        assertEquals(1, player.started.size)
        assertEquals("No watch is paired in Garmin Connect.", v.message.value)
    }

    @Test fun watchOnlyWithoutAWatchDoesNothingAndSaysWhy() {
        link = FakeWatchLink(listOf(watch(1, "Fenix", connected = false)))
        val v = vm()
        v.startWith(StartTarget.WATCH)
        assertTrue(player.started.isEmpty())
        assertTrue(link.sent.isEmpty())
        assertEquals("No watch is connected.", v.message.value)
    }

    @Test fun failedPresetDeliveryDoesNotStartThatWatch() {
        link.failures[1] = SendResult.Failed("The watch app did not respond.")
        val v = vm()
        v.startWith(StartTarget.WATCH)
        assertEquals(listOf(1), codes())
        assertFalse(v.running.value)
        assertEquals("Test watch: The watch app did not respond.", v.message.value)
    }

    @Test fun stopSendsStopToTheWatchesItStarted() {
        val v = vm()
        v.startWith(StartTarget.BOTH)
        v.toggleStart()
        assertEquals(listOf(1, 2, 3), codes())
        assertEquals(1, player.stops)
        assertFalse(v.running.value)
    }

    @Test fun aWatchRunningOnItsOwnCountsAsRunningAndGetsStopped() {
        val v = vm()
        link.statesFlow.value = mapOf(1L to WatchState(true, 100, 4))
        assertTrue(v.running.value)
        v.toggleStart()
        assertEquals(listOf(3), codes())
    }

    // Watches

    @Test fun oneWatchNeedsNoSelection() {
        val v = vm()
        v.sendCurrent()
        assertEquals(setOf(1L), link.sent.single().second)
        assertEquals("Sent to Test watch.", v.message.value)
    }

    @Test fun sendWithNothingSelectedAmongSeveralAsksToChoose() {
        twoWatches()
        val v = vm()
        v.toggleWatch(1); v.toggleWatch(2)
        v.sendCurrent()
        assertTrue(link.sent.isEmpty())
        assertEquals("Choose at least one watch.", v.message.value)
    }

    @Test fun everyWatchIsSelectedUntilTheUserChooses() {
        twoWatches()
        val v = vm()
        assertEquals(setOf(1L, 2L), v.selected.value)
        v.sendCurrent()
        assertEquals(setOf(1L, 2L), link.sent.single().second)
        assertEquals("Sent to 2 watches.", v.message.value)
    }

    @Test fun selectionPicksOneOrSeveralOrAll() {
        twoWatches()
        val v = vm()
        v.toggleWatch(2)
        assertEquals(setOf(1L), v.selected.value)
        v.sendCurrent()
        assertEquals(setOf(1L), link.sent.last().second)
        v.selectAllWatches()
        assertEquals(setOf(1L, 2L), v.selected.value)
    }

    @Test fun selectionIsRemembered() {
        twoWatches()
        val v = vm()
        v.toggleWatch(2)
        assertEquals(setOf(1L), selection.load())
        assertEquals(setOf(1L), vm().selected.value)
    }

    @Test fun partialFailureNamesTheWatchThatFailed() {
        twoWatches()
        link.failures[2] = SendResult.Failed("The watch is not connected.")
        val v = vm()
        v.sendCurrent()
        assertEquals("Sent to Fenix. Venu: The watch is not connected.", v.message.value)
    }

    @Test fun garminConnectMissingIsExplained() {
        link.statusFlow.value = LinkStatus.Unavailable("Garmin Connect is not installed.")
        val v = vm()
        v.sendCurrent()
        assertTrue(link.sent.isEmpty())
        assertEquals("Garmin Connect is not installed.", v.message.value)
    }

    @Test fun aWatchThatLooksWithoutTheAppIsStillTried() {
        link = FakeWatchLink(listOf(watch(1, "Fenix", installed = false)))
        val v = vm()
        v.sendCurrent()
        assertEquals(1, link.sent.size)
        assertEquals("Sent to Fenix.", v.message.value)
    }

    @Test fun consumeMessageClears() {
        val v = vm()
        v.saveCurrent("")
        v.consumeMessage()
        assertNull(v.message.value)
    }

    @Test fun tempoChangedFromTheNotificationShowsInTheApp() {
        val v = vm()
        player.nudgeTempo(5)
        assertEquals(105, v.current.value.bpm)
        player.nudgeTempo(-10)
        assertEquals(95, v.current.value.bpm)
        v.setBpm(120)
        assertEquals(120, v.current.value.bpm)
        assertEquals(120, player.live.value.bpm)
    }

    @Test fun feedbackButtonsSwitchEachWayAlone() {
        val v = vm()
        v.toggleSound(Side.PHONE)
        assertEquals(false, v.current.value.phone.beeps)
        assertEquals(false, v.current.value.phone.vibrates)
        v.toggleVibration(Side.PHONE)
        assertEquals(true, v.current.value.phone.vibrates)
        v.toggleCircles(); v.toggleScreen(); v.toggleTorch()
        val f = v.flashSettings.value
        assertEquals(true, f.lightUpDots && f.flashScreen && f.torch != TorchMode.OFF)
    }

    @Test fun theWatchMayHaveNeitherSoundNorVibration() {
        val v = vm()
        v.toggleSound(Side.WATCH)
        v.toggleVibration(Side.WATCH)
        assertEquals(false, v.current.value.watch.vibrates)
        assertEquals(false, v.current.value.watch.beeps)
        assertEquals(true, v.current.value.isValid())
    }

    @Test fun aWatchStoppedOnTheWatchIsNoLongerRunning() {
        val v = vm()
        link.devicesFlow.value = listOf(FakeWatchLink.watch(1, "Test watch"))
        v.startWith(StartTarget.WATCH)
        link.statesFlow.value = mapOf(1L to WatchState(true, 100, 4))
        assertEquals(true, v.running.value)
        link.statesFlow.value = mapOf(1L to WatchState(false, 100, 4))
        assertEquals(false, v.running.value)
    }

    @Test fun importingAddsPresetsAndNeverOverwrites() {
        val v = vm()
        v.saveCurrent("Mine")
        val file = Backup.presetsText(listOf(v.current.value.copy(name = "Mine", bpm = 77), v.current.value.copy(name = "New")))
        v.importPresets(file)
        assertEquals(listOf("Mine", "Mine 2", "New"), v.presets.value.map { it.name })
        assertEquals(100, v.presets.value.first { it.name == "Mine" }.bpm)
        v.importPresets(file)
        assertEquals(listOf("Mine", "Mine 2", "New"), v.presets.value.map { it.name })
    }

    @Test fun importingTheWrongFileChangesNothing() {
        val v = vm()
        v.importPresets("hello")
        assertEquals(emptyList<Preset>(), v.presets.value)
        assertEquals("That file is not a presets file from this app.", v.message.value)
    }

    @Test fun pickingAScreenLengthSavesItAndShowsItOnce() {
        val v = vm()
        var shown = 0
        val job = scope.launch { v.screenPreviews.collect { shown++ } }
        v.setScreenMs(700)
        v.setScreenMs(123)
        assertEquals(700, v.flashSettings.value.screenMs)
        assertEquals(1, shown)
        job.cancel()
    }

    @Test fun theLightButtonCyclesOffEveryAccent() {
        val v = vm()
        val seen = mutableListOf(v.flashSettings.value.torch)
        repeat(3) { v.toggleTorch(); seen += v.flashSettings.value.torch }
        assertEquals(listOf(TorchMode.OFF, TorchMode.EVERY, TorchMode.ACCENT, TorchMode.OFF), seen)
    }

    @Test fun onePresetCanBeExportedAlone() {
        val v = vm()
        v.saveCurrent("Solo"); v.setBpm(60); v.saveCurrent("Other")
        val text = v.presetText("Solo")!!
        assertEquals(listOf("Solo"), Backup.readPresets(text)!!.map { it.name })
        assertNull(v.presetText("Nope"))
    }

    @Test fun aPresetFileNameIsSafe() {
        assertEquals("4b_100bpm_1111.json", Backup.presetFileName("4b_100bpm_1111"))
        assertEquals("My_song.json", Backup.presetFileName(" My song! "))
        assertEquals("preset.json", Backup.presetFileName("///"))
    }

    @Test fun followingSendsEachChangeToTheWatchOnce() = kotlinx.coroutines.test.runTest(scope.testScheduler) {
        val v = vm()
        link.devicesFlow.value = listOf(FakeWatchLink.watch(1, "Test watch"))
        v.setFollowWatch(true)
        scope.testScheduler.advanceTimeBy(1000)
        val before = link.sent.size
        v.setBpm(90); v.setBpm(91); v.setBpm(92)
        scope.testScheduler.advanceTimeBy(1000)
        assertEquals(before + 1, link.sent.size)
        assertEquals(92, (link.sent.last().first["bpm"] as Number).toInt())
        v.setFollowWatch(false)
        v.setBpm(100)
        scope.testScheduler.advanceTimeBy(1000)
        assertEquals(before + 1, link.sent.size)
    }

    @Test fun shiftingTheBeatGoesToThePlayer() {
        val v = vm()
        v.shiftBeat(-20)
        assertEquals(listOf(-20), player.shifts)
    }

    @Test fun theLastEditedPresetComesBackEvenUnsaved() {
        val v = vm()
        v.setBpm(77); v.setBeats(5); v.cycleBeat(1)
        val again = MainViewModel(store, link, player, selection, scope = scope)
        assertEquals(v.current.value, again.current.value)
        assertEquals(77, again.current.value.bpm)
    }
}
