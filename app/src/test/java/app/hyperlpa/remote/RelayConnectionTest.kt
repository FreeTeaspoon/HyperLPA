package app.hyperlpa.remote

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Test

class RelayConnectionTest {
    @Test fun handshakeTimeoutAllowsTheNextAttemptToConnect() = runBlocking {
        val failure = runCatching {
            awaitRelayReady(CompletableDeferred(), CompletableDeferred(), timeoutMillis = 25)
        }.exceptionOrNull()
        // The retry loop propagates cancellation, including a leaked TimeoutCancellationException.
        assertTrue(failure is IllegalStateException && failure !is CancellationException)
        awaitRelayReady(CompletableDeferred(Unit), CompletableDeferred())
    }

    @Test fun closingBeforeReadyFailsImmediatelyEvenIfReadyAlsoArrives() = runBlocking {
        withTimeout(2_000) {
            for (ready in listOf(CompletableDeferred<Unit>(), CompletableDeferred(Unit))) {
                val failure = runCatching { awaitRelayReady(ready, CompletableDeferred(Unit)) }.exceptionOrNull()
                assertTrue(failure is IllegalStateException && failure !is CancellationException)
            }
        }
    }

    @Test fun stoppingTheConnectionCancelsTheWait() = runBlocking {
        var failure: Throwable? = null
        val attempt = launch(start = CoroutineStart.UNDISPATCHED) {
            failure = runCatching { awaitRelayReady(CompletableDeferred(), CompletableDeferred()) }.exceptionOrNull()
        }
        attempt.cancelAndJoin()
        assertTrue(failure is CancellationException)
    }
}
