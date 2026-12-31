package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.ui.SettingsGroup
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsGroupTest {
    @Test fun sixGroupsKeepEveryDestinationExactlyOnce() {
        val groups = SettingsGroup.entries
        assertEquals(listOf("Accounts", "Playback", "Content", "Preferences", "Parental Controls", "System"),
            groups.map { it.label })
        val expected = listOf("provider-management", "account-information", "quick-login",
            "player-settings", "stream-format", "epg-settings", "content-updates", "football-data",
            "input-mode", "appearance", "general", "time", "parental-controls", "backup-restore", "check-updates", "integrations")
        assertEquals(expected.map { "settings-$it" }, groups.flatMap { it.tags.toList() })
    }

    @Test fun onlyParentalControlsOpensDirectly() {
        assertEquals(listOf(SettingsGroup.Parental), SettingsGroup.entries.filter { it.tags.size <= 1 })
    }
}
