package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.domain.model.InputMode
import com.iamskorpz.watchioiptv.domain.model.ProviderType
import com.iamskorpz.watchioiptv.domain.model.StreamFormat
import com.iamskorpz.watchioiptv.domain.model.WatchioProvider
import com.iamskorpz.watchioiptv.domain.repository.ProviderRepository
import com.iamskorpz.watchioiptv.domain.repository.SettingsRepository
import com.iamskorpz.watchioiptv.feature.bootstrap.BootstrapDestination
import com.iamskorpz.watchioiptv.feature.bootstrap.BootstrapViewModel
import com.iamskorpz.watchioiptv.data.xtream.AccountValidationResult
import com.iamskorpz.watchioiptv.ui.accountBlockedMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BootstrapViewModelTest {
    @Test fun offlineOfferRequiresConnectivityFailureAndVerifiedMedia() = runTest(dispatcher) {
        val provider = xtreamProvider()
        for (playable in listOf(false, true)) {
            val vm = BootstrapViewModel(
                FakeProviderRepository(provider), completedSettings(provider.id),
                validateAccount = { AccountValidationResult.Retryable("Offline", connectivityFailure = true) },
                hasPlayableDownloads = { playable },
            )
            advanceUntilIdle()
            assertEquals(BootstrapDestination.ConnectionRequired("Offline", playable), vm.destination.value)
        }
        val blocked = BootstrapViewModel(
            FakeProviderRepository(provider), completedSettings(provider.id),
            validateAccount = { AccountValidationResult.Blocked("Denied") },
            hasPlayableDownloads = { error("Denied accounts must not probe downloads") },
        )
        advanceUntilIdle()
        assertEquals(BootstrapDestination.AccountBlocked("Denied"), blocked.destination.value)
    }

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun existingProviderWithoutOnboardingFlagMigratesToReady() = runTest(dispatcher) {
        val providerId = ProviderId("provider-a")
        val providers = FakeProviderRepository(
            WatchioProvider(providerId, "Provider A", ProviderType.Xtream, "http://example.invalid", 1, 1, null, true),
        )
        val settings = FakeSettingsRepository()
        val viewModel = BootstrapViewModel(providers, settings)
        backgroundScope.launch { viewModel.destination.collect {} }

        advanceUntilIdle()

        assertEquals(BootstrapDestination.Ready, viewModel.destination.value)
        assertEquals(true, settings.deviceModeOnboardingCompleted.value)
        assertEquals(providerId, settings.selectedProviderId.value)
    }

    @Test
    fun firstRunChoosesTouchThenNeedsXtreamLogin() = runTest(dispatcher) {
        val settings = FakeSettingsRepository()
        val viewModel = BootstrapViewModel(FakeProviderRepository(), settings)
        backgroundScope.launch { viewModel.destination.collect {} }

        advanceUntilIdle()
        assertEquals(BootstrapDestination.NeedsDeviceMode, viewModel.destination.value)

        viewModel.chooseMobile()
        advanceUntilIdle()

        assertEquals(InputMode.Touch, settings.inputMode.value)
        assertEquals(true, settings.deviceModeOnboardingCompleted.value)
        assertEquals(BootstrapDestination.NeedsXtreamLogin, viewModel.destination.value)
    }

    @Test
    fun firstRunChoosesTvThenNeedsXtreamLogin() = runTest(dispatcher) {
        val settings = FakeSettingsRepository()
        val viewModel = BootstrapViewModel(FakeProviderRepository(), settings)
        backgroundScope.launch { viewModel.destination.collect {} }

        viewModel.chooseTv()
        advanceUntilIdle()

        assertEquals(InputMode.TvRemote, settings.inputMode.value)
        assertEquals(true, settings.deviceModeOnboardingCompleted.value)
        assertEquals(BootstrapDestination.NeedsXtreamLogin, viewModel.destination.value)
    }

    @Test
    fun firstRunAutomaticDetectionPersistsAutoMode() = runTest(dispatcher) {
        val settings = FakeSettingsRepository()
        val viewModel = BootstrapViewModel(FakeProviderRepository(), settings, InputMode.TvRemote)
        backgroundScope.launch { viewModel.destination.collect {} }

        advanceUntilIdle()
        assertEquals(InputMode.TvRemote, viewModel.detectedInputMode)
        viewModel.chooseAutomatic()
        advanceUntilIdle()

        assertEquals(InputMode.Auto, settings.inputMode.value)
        assertEquals(true, settings.deviceModeOnboardingCompleted.value)
        assertEquals(BootstrapDestination.NeedsXtreamLogin, viewModel.destination.value)
    }

    @Test
    fun savedManualOverrideSurvivesReopening() = runTest(dispatcher) {
        val settings = FakeSettingsRepository().apply {
            inputMode.value = InputMode.TvRemote
            deviceModeOnboardingCompleted.value = true
        }
        val viewModel = BootstrapViewModel(FakeProviderRepository(), settings, InputMode.Touch)
        backgroundScope.launch { viewModel.destination.collect {} }

        advanceUntilIdle()

        assertEquals(InputMode.TvRemote, settings.inputMode.value)
        assertEquals(BootstrapDestination.NeedsXtreamLogin, viewModel.destination.value)
    }

    @Test
    fun deviceModeSelectedWithoutProvidersNeedsXtreamLogin() = runTest(dispatcher) {
        val settings = FakeSettingsRepository().apply {
            deviceModeOnboardingCompleted.value = true
        }
        val viewModel = BootstrapViewModel(FakeProviderRepository(), settings)
        backgroundScope.launch { viewModel.destination.collect {} }

        advanceUntilIdle()

        assertEquals(BootstrapDestination.NeedsXtreamLogin, viewModel.destination.value)
    }

    @Test
    fun noProvidersWithPlayableDownloadsRestoresDownloadsOnlyAccess() = runTest(dispatcher) {
        val settings = FakeSettingsRepository().apply {
            deviceModeOnboardingCompleted.value = true
        }
        val viewModel = BootstrapViewModel(
            FakeProviderRepository(),
            settings,
            hasPlayableDownloads = { true },
        )

        advanceUntilIdle()

        assertEquals(BootstrapDestination.DownloadsOnly, viewModel.destination.value)
    }

    @Test
    fun m3uProviderDoesNotUnlockHome() = runTest(dispatcher) {
        val settings = FakeSettingsRepository().apply {
            deviceModeOnboardingCompleted.value = true
        }
        val viewModel = BootstrapViewModel(
            FakeProviderRepository(
                WatchioProvider(ProviderId("m3u"), "M3U", ProviderType.M3uUrl, "http://example.invalid/list.m3u", 1, 1, null, true),
            ),
            settings,
        )
        backgroundScope.launch { viewModel.destination.collect {} }

        advanceUntilIdle()

        assertEquals(BootstrapDestination.NeedsXtreamLogin, viewModel.destination.value)
    }

    @Test
    fun staleSelectedProviderRecoversToAvailableXtreamProvider() = runTest(dispatcher) {
        val xtream = ProviderId("xtream")
        val settings = FakeSettingsRepository().apply {
            selectedProviderId.value = ProviderId("missing")
            deviceModeOnboardingCompleted.value = true
        }
        val viewModel = BootstrapViewModel(
            FakeProviderRepository(
                WatchioProvider(ProviderId("m3u"), "M3U", ProviderType.M3uUrl, "http://example.invalid/list.m3u", 1, 1, null, true),
                WatchioProvider(xtream, "Xtream", ProviderType.Xtream, "http://example.invalid", 1, 1, null, true),
            ),
            settings,
        )
        backgroundScope.launch { viewModel.destination.collect {} }

        advanceUntilIdle()

        assertEquals(BootstrapDestination.Ready, viewModel.destination.value)
        assertEquals(xtream, settings.selectedProviderId.value)
    }

    @Test
    fun expiredAccountNeverReachesHome() = runTest(dispatcher) {
        val provider = xtreamProvider()
        val viewModel = BootstrapViewModel(
            FakeProviderRepository(provider),
            completedSettings(provider.id),
            validateAccount = { AccountValidationResult.Blocked("Your account has expired.") },
        )

        advanceUntilIdle()

        assertEquals(BootstrapDestination.AccountBlocked("Your account has expired."), viewModel.destination.value)
    }

    @Test
    fun disabledAndRevokedAccountsRemainBlocked() = runTest(dispatcher) {
        for (message in listOf("Your account is disabled.", "Your account access has been revoked.")) {
            val provider = xtreamProvider()
            val viewModel = BootstrapViewModel(
                FakeProviderRepository(provider),
                completedSettings(provider.id),
                validateAccount = { AccountValidationResult.Blocked(message) },
            )
            advanceUntilIdle()
            assertEquals(BootstrapDestination.AccountBlocked(message), viewModel.destination.value)
        }
    }

    @Test
    fun temporaryFailureRequiresRetryAndDoesNotClaimExpiry() = runTest(dispatcher) {
        val provider = xtreamProvider()
        var result: AccountValidationResult = AccountValidationResult.Retryable("Connection unavailable.")
        val viewModel = BootstrapViewModel(
            FakeProviderRepository(provider),
            completedSettings(provider.id),
            validateAccount = { result },
        )
        advanceUntilIdle()
        assertEquals(BootstrapDestination.ConnectionRequired("Connection unavailable."), viewModel.destination.value)

        result = AccountValidationResult.Active
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(BootstrapDestination.Ready, viewModel.destination.value)
    }

    @Test
    fun newBootstrapAfterExitUsesSameSavedSelectionAndRevalidatesOnce() = runTest(dispatcher) {
        val provider = xtreamProvider()
        val providers = FakeProviderRepository(provider)
        val settings = completedSettings(provider.id)
        val validated = mutableListOf<ProviderId>()
        repeat(2) {
            val bootstrap = BootstrapViewModel(providers, settings, validateAccount = { id ->
                validated.add(id)
                AccountValidationResult.Active
            })
            advanceUntilIdle()
            assertEquals(BootstrapDestination.Ready, bootstrap.destination.value)
        }
        assertEquals(listOf(provider.id, provider.id), validated)
    }

    @Test
    fun activeAccountReachesHomeAfterValidation() = runTest(dispatcher) {
        val provider = xtreamProvider()
        val viewModel = BootstrapViewModel(
            FakeProviderRepository(provider),
            completedSettings(provider.id),
            validateAccount = { AccountValidationResult.Active },
        )
        advanceUntilIdle()
        assertEquals(BootstrapDestination.Ready, viewModel.destination.value)
    }

    @Test
    fun retryableAccountBecomingBlockedRoutesToAddProviderState() = runTest(dispatcher) {
        val provider = xtreamProvider()
        var result: AccountValidationResult = AccountValidationResult.Retryable("Connection unavailable.")
        val viewModel = BootstrapViewModel(
            FakeProviderRepository(provider),
            completedSettings(provider.id),
            validateAccount = { result },
        )
        advanceUntilIdle()
        assertEquals(BootstrapDestination.ConnectionRequired("Connection unavailable."), viewModel.destination.value)

        result = AccountValidationResult.Blocked("Username or password is incorrect.")
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(
            BootstrapDestination.AccountBlocked("Username or password is incorrect."),
            viewModel.destination.value,
        )
    }

    @Test
    fun validSelectedProviderAmongMultipleProvidersReachesHome() = runTest(dispatcher) {
        val selected = xtreamProvider()
        val alternate = selected.copy(id = ProviderId("provider-b"), displayName = "Provider B")
        val viewModel = BootstrapViewModel(
            FakeProviderRepository(selected, alternate),
            completedSettings(selected.id),
            validateAccount = { AccountValidationResult.Active },
        )

        advanceUntilIdle()

        assertEquals(BootstrapDestination.Ready, viewModel.destination.value)
    }

    @Test
    fun blockedSelectedProviderAmongMultipleProvidersUsesIntentionalBlockedRouting() = runTest(dispatcher) {
        val selected = xtreamProvider()
        val alternate = selected.copy(id = ProviderId("provider-b"), displayName = "Provider B")
        val viewModel = BootstrapViewModel(
            FakeProviderRepository(selected, alternate),
            completedSettings(selected.id),
            validateAccount = { AccountValidationResult.Blocked("Your account is disabled.") },
        )

        advanceUntilIdle()

        assertEquals(
            BootstrapDestination.AccountBlocked("Your account is disabled."),
            viewModel.destination.value,
        )
    }

    @Test
    fun definitiveSessionStatusBlocksAuthenticatedNavigation() {
        assertEquals(
            "Your account has expired. Please renew your subscription or sign in with another account.",
            accountBlockedMessage("Active", 999L, 1_000L),
        )
        assertEquals(null, accountBlockedMessage("Active", 2_000L, 1_000L))
        assertEquals(null, accountBlockedMessage(null, null, 1_000L))
    }

    private fun xtreamProvider() = WatchioProvider(
        ProviderId("provider-a"), "Provider A", ProviderType.Xtream, "http://example.invalid", 1, 1, null, true,
    )

    private fun completedSettings(providerId: ProviderId) = FakeSettingsRepository().apply {
        selectedProviderId.value = providerId
        deviceModeOnboardingCompleted.value = true
    }
}

private class FakeProviderRepository(vararg initial: WatchioProvider) : ProviderRepository {
    private val providers = MutableStateFlow(initial.toList())
    override fun observeProviders() = providers
    override suspend fun getProviders(): List<WatchioProvider> = providers.value
    override suspend fun getProvider(providerId: ProviderId): WatchioProvider? = providers.value.firstOrNull { it.id == providerId }
    override suspend fun saveProvider(provider: WatchioProvider) {
        providers.value = providers.value.filterNot { it.id == provider.id } + provider
    }
    override suspend fun deleteProvider(providerId: ProviderId) {
        providers.value = providers.value.filterNot { it.id == providerId }
    }
}

private class FakeSettingsRepository : SettingsRepository {
    override val selectedProviderId = MutableStateFlow<ProviderId?>(null)
    override val inputMode = MutableStateFlow(InputMode.Auto)
    override val streamFormat = MutableStateFlow(StreamFormat.Auto)
    override val deviceModeOnboardingCompleted = MutableStateFlow(false)

    override suspend fun setSelectedProviderId(providerId: ProviderId?) {
        selectedProviderId.value = providerId
    }

    override suspend fun setInputMode(inputMode: InputMode) {
        this.inputMode.value = inputMode
    }

    override suspend fun setStreamFormat(streamFormat: StreamFormat) {
        this.streamFormat.value = streamFormat
    }

    override suspend fun setDeviceModeOnboardingCompleted(completed: Boolean) {
        deviceModeOnboardingCompleted.value = completed
    }
}
