package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.data.xtream.ProviderAuthentication
import com.iamskorpz.watchioiptv.data.xtream.ProviderConnectivity
import com.iamskorpz.watchioiptv.data.xtream.ProviderHealthState
import com.iamskorpz.watchioiptv.domain.model.ProviderType
import com.iamskorpz.watchioiptv.domain.model.WatchioProvider
import com.iamskorpz.watchioiptv.feature.provider.ProviderAccountState
import com.iamskorpz.watchioiptv.feature.provider.startupAccountState
import org.junit.Assert.assertEquals
import org.junit.Test

class StartupAccountStateTest {
    private val row = WatchioProvider(ProviderId("one"), "One", ProviderType.Xtream, "https://one.invalid", 1, 1, null, true)
    private val verified = ProviderHealthState(
        authentication = ProviderAuthentication.Verified,
        connectivity = ProviderConnectivity.Connected,
        validatedProvider = row.id.value,
    )

    @Test fun verifiedWithoutStreamProbe() {
        assertEquals(ProviderAccountState.Verified, startupAccountState(row, row.id, row.serverUrl, verified))
    }

    @Test fun rejectsStaleOrUnverifiedHealth() {
        val unchecked = ProviderAccountState.NotChecked
        assertEquals(unchecked, startupAccountState(row, ProviderId("two"), row.serverUrl, verified))
        assertEquals(unchecked, startupAccountState(row, row.id, "https://two.invalid", verified))
        assertEquals(unchecked, startupAccountState(row.copy(type = ProviderType.M3uUrl), row.id, row.serverUrl, verified))
        listOf(
            ProviderHealthState(), verified.copy(validatedProvider = "two"),
            verified.copy(authentication = ProviderAuthentication.Rejected),
            verified.copy(connectivity = ProviderConnectivity.TemporarilyUnavailable),
        ).forEach { assertEquals(unchecked, startupAccountState(row, row.id, row.serverUrl, it)) }
    }
}
