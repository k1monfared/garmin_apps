package com.k1monfared.metronome

import com.garmin.android.connectiq.ConnectIQ.IQMessageStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchLinkTest {
    private fun state(m: Any? = 4, running: Any? = 1, bpm: Any? = 120, beats: Any? = 3): List<Any?> =
        listOf(mapOf("m" to m, "running" to running, "bpm" to bpm, "beats" to beats))

    @Test fun parsesRunningState() {
        assertEquals(WatchState(true, 120, 3), parseState(state()))
        assertEquals(WatchState(false, 120, 3), parseState(state(running = 0)))
    }

    @Test fun acceptsLongNumbers() {
        assertEquals(WatchState(true, 90, 4), parseState(state(m = 4L, running = 1L, bpm = 90L, beats = 4L)))
    }

    @Test fun ignoresOtherCodes() {
        assertNull(parseState(state(m = 1)))
        assertNull(parseState(state(m = 99)))
    }

    @Test fun ignoresMalformedData() {
        assertNull(parseState(null))
        assertNull(parseState(emptyList()))
        assertNull(parseState(listOf("hello")))
        assertNull(parseState(listOf(mapOf("m" to 4))))
        assertNull(parseState(state(bpm = "fast")))
        assertNull(parseState(state(running = 2)))
        assertNull(parseState(listOf(listOf(4, 1, 120, 3))))
    }

    private fun w(id: Long, connected: Boolean = true, installed: Boolean? = true) =
        WatchDevice(id, "W$id", connected, installed)

    @Test fun oneAbleWatchGetsEverythingWithoutASelection() {
        assertEquals(listOf(1L), targetsFor(listOf(w(1)), emptySet()).map { it.id })
        assertEquals(listOf(1L), targetsFor(listOf(w(1), w(2, connected = false)), setOf(2L)).map { it.id })
        assertEquals(listOf(2L), targetsFor(listOf(w(1, connected = false), w(2)), emptySet()).map { it.id })
    }

    @Test fun severalWatchesFollowTheSelection() {
        val all = listOf(w(1), w(2), w(3))
        assertEquals(listOf(1L, 3L), targetsFor(all, setOf(1L, 3L)).map { it.id })
        assertEquals(emptyList<Long>(), targetsFor(all, emptySet()).map { it.id })
    }

    @Test fun selectionNeverIncludesADisconnectedWatch() {
        val all = listOf(w(1), w(2, connected = false), w(3, installed = false), w(4))
        assertEquals(listOf(1L, 3L, 4L), targetsFor(all, setOf(1L, 2L, 3L, 4L)).map { it.id })
    }

    @Test fun noWatchesGivesNoTargets() {
        assertEquals(emptyList<WatchDevice>(), targetsFor(emptyList(), setOf(1L)))
    }

    @Test fun installStateIsOnlyAHint() {
        assertTrue(w(1, installed = null).canReceive)
        assertTrue(w(1, installed = false).canReceive)
        assertTrue(!w(1, connected = false).canReceive)
    }

    @Test fun failureReasonsAreSentences() {
        for (s in IQMessageStatus.entries) {
            if (s == IQMessageStatus.SUCCESS) continue
            val r = failureReason(s)
            assertTrue("empty reason for $s", r.isNotBlank() && r.endsWith("."))
        }
        assertEquals("The watch is not connected.", failureReason(IQMessageStatus.FAILURE_DEVICE_NOT_CONNECTED))
    }

    @Test fun appIdMatchesWatchManifest() {
        val manifest = java.io.File("../../metronome/manifest.xml").readText()
        assertTrue(manifest.contains("id=\"$WATCH_APP_ID\""))
    }

    @Test fun aReportConfirmsWhatWasSent() {
        val preset = Preset.default().copy(bpm = 120, beats = 3, pattern = listOf(2, 1, 1)).toWire()
        assertTrue(confirms(preset, WatchState(false, 120, 3)))
        assertTrue(!confirms(preset, WatchState(false, 100, 3)))
        assertTrue(!confirms(preset, WatchState(false, 120, 4)))
        assertTrue(confirms(startMessage(), WatchState(true, 1, 1)))
        assertTrue(!confirms(startMessage(), WatchState(false, 1, 1)))
        assertTrue(confirms(stopMessage(), WatchState(false, 1, 1)))
        assertTrue(!confirms(stopMessage(), WatchState(true, 1, 1)))
    }
}
