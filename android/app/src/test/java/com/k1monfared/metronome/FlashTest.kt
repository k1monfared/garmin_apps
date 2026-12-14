package com.k1monfared.metronome

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashTest {
    @Test fun everythingIsOffByDefaultAndColorsAreInThePalette() {
        val s = FlashSettings()
        assertFalse(s.lightUpDots || s.flashScreen)
        assertEquals(TorchMode.OFF, s.torch)
        assertTrue(s.accentColor in FLASH_PALETTE && s.normalColor in FLASH_PALETTE)
        assertTrue(s.accentColor != s.normalColor)
    }

    @Test fun colorFollowsTheKindOfBeat() {
        val s = FlashSettings(accentColor = 1, normalColor = 2)
        assertEquals(1, s.colorFor(true))
        assertEquals(2, s.colorFor(false))
    }

    @Test fun torchModesChooseWhichBeatsBlink() {
        assertTrue(!FlashSettings(torch = TorchMode.OFF).torchFor(true))
        assertTrue(FlashSettings(torch = TorchMode.ACCENT).torchFor(true))
        assertTrue(!FlashSettings(torch = TorchMode.ACCENT).torchFor(false))
        assertTrue(FlashSettings(torch = TorchMode.EVERY).torchFor(false))
    }

    @Test fun storeKeepsTheLatestSettings() {
        val store = FlashStore()
        store.update { it.copy(flashScreen = true, torch = TorchMode.EVERY) }
        assertTrue(store.settings.value.flashScreen)
        assertEquals(TorchMode.EVERY, store.settings.value.torch)
    }

    @Test fun paletteNamesMatchThePalette() {
        assertEquals(FLASH_PALETTE.size, com.k1monfared.metronome.ui.FLASH_NAMES.size)
    }
}
