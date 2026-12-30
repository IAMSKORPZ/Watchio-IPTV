package com.iamskorpz.watchioiptv

import android.content.ActivityNotFoundException
import com.iamskorpz.watchioiptv.ui.externalActionError
import com.iamskorpz.watchioiptv.ui.verifiedUpdateUri
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test

class ExternalActionTest {
    @Test fun missingHandlerShowsFallbackAndAllowsRetry() {
        assertEquals("No installer", externalActionError("No installer") { throw ActivityNotFoundException() })
        var launches = 0
        assertNull(externalActionError("No installer") { launches++ })
        assertEquals(1, launches)
    }

    @Test fun blockedLaunchDoesNotExposeExceptionDetails() {
        val message = externalActionError("Unavailable") { throw SecurityException("private path") }
        assertTrue(message.orEmpty().contains("permissions"))
        assertFalse(message.orEmpty().contains("private path"))
    }

    @Test fun invalidFileProviderRootDoesNotPreventRetry() {
        assertNull(verifiedUpdateUri<String> { throw IllegalArgumentException() })
        assertEquals("uri", verifiedUpdateUri { "uri" })
    }

    @Test(expected = CancellationException::class)
    fun cancellationPropagates() {
        externalActionError("Unavailable") { throw CancellationException() }
    }

    @Test(expected = IllegalArgumentException::class)
    fun unrelatedArgumentErrorsPropagate() {
        externalActionError("Unavailable") { throw IllegalArgumentException() }
    }
}
