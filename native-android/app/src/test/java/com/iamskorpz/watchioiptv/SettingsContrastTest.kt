package com.iamskorpz.watchioiptv

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.iamskorpz.watchioiptv.ui.theme.NewYearHomeOpacity
import androidx.compose.ui.graphics.luminance
import com.iamskorpz.watchioiptv.ui.settingsInk
import com.iamskorpz.watchioiptv.ui.theme.WatchioBuiltInThemes
import com.iamskorpz.watchioiptv.ui.theme.WatchioThemeState
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsContrastTest {
    @Test fun newYearHomeRemainsReadableOverBrightestSpark() {
        val theme = WatchioThemeState.fromDefinition(WatchioBuiltInThemes.NewYearsEve)
        val panel = theme.cardSurface.copy(alpha = NewYearHomeOpacity).compositeOver(Color.White)
        assertTrue(NewYearHomeOpacity < 1f)
        for (ink in listOf(theme.textPrimary, theme.textSecondary, theme.focusBorder)) {
            assertTrue((ink.luminance() + 0.05f) / (panel.luminance() + 0.05f) >= 4.5f)
        }
    }

    @Test fun normalAndFocusedSurfacesMeetTextContrastAcrossPresets() {
        for (preset in WatchioBuiltInThemes.All) {
            val theme = WatchioThemeState.fromDefinition(preset)
            for (surface in listOf(theme.surfaceCard, theme.surfaceElevated)) {
                val l = surface.luminance()
                val contrast = if (settingsInk(surface) == Color.Black) (l + 0.05f) / 0.05f else 1.05f / (l + 0.05f)
                assertTrue("${preset.name}: $contrast", contrast >= 4.5f)
            }
        }
    }
}
