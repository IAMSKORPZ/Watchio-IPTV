package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.core.network.NetworkModule
import com.iamskorpz.watchioiptv.data.xtream.AccountValidationResult
import com.iamskorpz.watchioiptv.data.xtream.EndpointAttemptFailure
import com.iamskorpz.watchioiptv.data.xtream.XtreamApi
import com.iamskorpz.watchioiptv.data.xtream.isConnectionFailure
import com.iamskorpz.watchioiptv.data.xtream.startupAccountRequest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import com.iamskorpz.watchioiptv.data.xtream.AccountBlockReason
import com.iamskorpz.watchioiptv.data.xtream.XtreamAuthInfo
import com.iamskorpz.watchioiptv.data.xtream.classifyAccountValidation
import com.iamskorpz.watchioiptv.feature.provider.ProviderAccountState
import com.iamskorpz.watchioiptv.feature.provider.toProviderAccountState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountValidationTest {
    @Test fun startupUsesRealConverterAndSeparatesMalformedResponsesFromDenial() = kotlinx.coroutines.runBlocking {
        MockWebServer().use { server ->
            val api = NetworkModule().retrofit(server.url("/").toString()).newBuilder()
                .client(okhttp3.OkHttpClient()).build().create(XtreamApi::class.java)
            suspend fun request() = startupAccountRequest { api.playerInfo("fixture", "fixture") }
            server.enqueue(MockResponse().setBody("<html>unexpected payload</html>"))
            val failure = runCatching { request() }.exceptionOrNull()
            assertTrue(failure is EndpointAttemptFailure.Unavailable)
            assertEquals("Invalid account response.", failure?.cause?.message)
            assertTrue(!failure?.cause.isConnectionFailure())
            for (code in listOf(401, 403)) {
                server.enqueue(MockResponse().setResponseCode(code))
                assertTrue(runCatching { request() }.exceptionOrNull() is EndpointAttemptFailure.Account)
            }
            server.enqueue(MockResponse().setBody("""{"user_info":{"status":"Active"}}"""))
            assertTrue(request().userInfo != null)
        }
    }

    @Test fun startupRequestPreservesCancellation() = kotlinx.coroutines.runBlocking {
        val cancellation = kotlinx.coroutines.CancellationException()
        val thrown = runCatching { startupAccountRequest { throw cancellation } }.exceptionOrNull()
        assertTrue(thrown === cancellation)
    }

    @Test fun keystoreFailureDoesNotBecomeConnectivityOrConsumeCancellation() = kotlinx.coroutines.runBlocking {
        val result = com.iamskorpz.watchioiptv.data.xtream.readStartupCredentials {
            throw java.security.KeyStoreException("fixture")
        }
        assertTrue(result.isFailure)
        val cancelled = runCatching {
            com.iamskorpz.watchioiptv.data.xtream.readStartupCredentials { throw kotlinx.coroutines.CancellationException() }
        }
        assertTrue(cancelled.exceptionOrNull() is kotlinx.coroutines.CancellationException)
    }

    @Test fun activeAccountIsAccepted() {
        assertEquals(AccountValidationResult.Active, classifyAccountValidation(auth(true, "Active", "2"), 1_000L))
    }

    @Test fun expiredDisabledAndRevokedAccountsAreBlocked() {
        val expired = classifyAccountValidation(auth(true, "Active", "1"), 2_000L) as AccountValidationResult.Blocked
        val disabled = classifyAccountValidation(auth(true, "Disabled"), 2_000L) as AccountValidationResult.Blocked
        val revoked = classifyAccountValidation(auth(true, "Revoked"), 2_000L) as AccountValidationResult.Blocked

        assertEquals(AccountBlockReason.Expired, expired.reason)
        assertEquals(AccountBlockReason.Disabled, disabled.reason)
        assertEquals(AccountBlockReason.Revoked, revoked.reason)
        assertEquals(ProviderAccountState.Expired, expired.toProviderAccountState())
        assertEquals(ProviderAccountState.Disabled, disabled.toProviderAccountState())
        assertEquals(ProviderAccountState.Revoked, revoked.toProviderAccountState())
    }

    @Test fun rejectedAuthenticationTakesPriorityOverUntrustedStatusText() {
        val blocked = classifyAccountValidation(auth(false, "Disabled"), 2_000L) as AccountValidationResult.Blocked

        assertEquals(AccountBlockReason.InvalidCredentials, blocked.reason)
    }

    @Test fun unknownAuthenticatedStatusRequiresRetry() {
        assertTrue(classifyAccountValidation(auth(true, "Pending"), 1_000L) is AccountValidationResult.Retryable)
    }

    private fun auth(authenticated: Boolean, status: String?, expiration: String? = null) = XtreamAuthInfo(
        authenticated = authenticated,
        username = null,
        status = status,
        expiration = expiration,
        trial = null,
        activeConnections = null,
        maxConnections = null,
        allowedOutputFormats = emptyList(),
        serverUrl = null,
        serverProtocol = null,
        timezone = null,
    )
}
