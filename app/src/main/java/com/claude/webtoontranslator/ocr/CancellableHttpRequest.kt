package com.claude.webtoontranslator.ocr

import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Runs a blocking HttpURLConnection request on Dispatchers.IO and disconnects
 * the active connection as soon as the calling coroutine is cancelled.
 *
 * Coroutine cancellation alone is cooperative; this explicit disconnect keeps
 * an approved online translation request from continuing after its session ends.
 */
internal class CancellableHttpRequest(
    private val openConnection: (URL) -> HttpURLConnection = { url ->
        url.openConnection() as HttpURLConnection
    }
) {
    private fun disconnectIfOwned(
        activeConnection: AtomicReference<HttpURLConnection?>,
        connection: HttpURLConnection
    ) {
        if (activeConnection.compareAndSet(connection, null)) {
            runCatching { connection.disconnect() }
        }
    }

    suspend fun <T> execute(
        url: URL,
        request: HttpURLConnection.() -> T
    ): T = suspendCancellableCoroutine { continuation ->
        val activeConnection = AtomicReference<HttpURLConnection?>(null)

        val worker = CoroutineScope(continuation.context).launch(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = openConnection(url)
                activeConnection.set(connection)

                // Cancellation can race connection creation. Do not start the
                // request if the continuation was cancelled before it opened.
                if (!continuation.isActive) {
                    if (activeConnection.compareAndSet(connection, null)) {
                        runCatching { connection.disconnect() }
                    }
                    return@launch
                }

                val result = connection.request()
                disconnectIfOwned(activeConnection, connection)
                if (continuation.isActive) {
                    continuation.resumeWith(Result.success(result))
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                connection?.let { disconnectIfOwned(activeConnection, it) }
                if (continuation.isActive) {
                    continuation.cancel(cancelled)
                }
            } catch (failure: Exception) {
                connection?.let { disconnectIfOwned(activeConnection, it) }
                if (continuation.isActive) {
                    continuation.resumeWith(Result.failure(failure))
                }
            } finally {
                // The cancellation handler may already have disconnected it.
                // Cleanup is completed before the continuation is resumed.
                connection?.let { disconnectIfOwned(activeConnection, it) }
            }
        }

        continuation.invokeOnCancellation {
            activeConnection.getAndSet(null)?.let { connection ->
                runCatching { connection.disconnect() }
            }
            worker.cancel()
        }
    }
}
