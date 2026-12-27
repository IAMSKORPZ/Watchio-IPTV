package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.ui.focus.OptionsKeyGuard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OptionsKeyGuardTest {
    @Test fun openingHoldCannotActivateMenuButNextPressWorks() {
        val guard = OptionsKeyGuard()
        assertTrue(guard.consume(true, 3))
        assertTrue(guard.consume(false, 0))
        assertFalse(guard.consume(true, 0))
        assertFalse(guard.consume(false, 0))
    }

    @Test fun releaseWithoutMenuPressIsConsumed() {
        assertTrue(OptionsKeyGuard().consume(false, 0))
    }
}
