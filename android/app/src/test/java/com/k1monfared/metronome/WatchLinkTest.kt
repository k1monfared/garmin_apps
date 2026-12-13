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
}
