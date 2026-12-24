package com.claude.webtoontranslator.ocr

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CancellableHttpRequestTest {
    private class BlockingConnection(url: URL) : HttpURLConnection(url) {
        val requestStarted = CountDownLatch(1)
        val disconnectCount = AtomicInteger(0)
        private val disconnected = CountDownLatch(1)

        override fun connect() = Unit

        override fun disconnect() {
            disconnectCount.incrementAndGet()
            disconnected.countDown()
        }

        override fun usingProxy(): Boolean = false

        override fun getResponseCode(): Int {
            requestStarted.countDown()
            if (!disconnected.await(5, TimeUnit.SECONDS)) {
                throw IOException("Test request timed out")
            }
            throw IOException("Connection disconnected")
        }
    }

    @Test fun disconnectsConnectionAfterSuccessfulRequest() = runBlocking {
        val url = URL("http://unit.test/translation")
        val disconnectCount = AtomicInteger(0)
        val connection = object : HttpURLConnection(url) {
            override fun connect() = Unit
            override fun disconnect() {
                disconnectCount.incrementAndGet()
            }
            override fun usingProxy(): Boolean = false
            override fun getResponseCode(): Int = 204
        }
        val request = CancellableHttpRequest { connection }

        val code = request.execute(url) { responseCode }

        assertEquals(204, code)
        assertEquals(1, disconnectCount.get())
    }

    @Test fun cancellationDisconnectsAnInFlightBlockingRequest() = runBlocking {
        val url = URL("http://unit.test/translation")
        val connection = BlockingConnection(url)
        val request = CancellableHttpRequest { connection }

        val pending = async {
            request.execute(url) {
                responseCode
            }
        }

        assertTrue(
            withContext(Dispatchers.IO) {
                connection.requestStarted.await(2, TimeUnit.SECONDS)
            }
        )

        pending.cancelAndJoin()

        assertEquals("The active connection should be disconnected exactly once", 1, connection.disconnectCount.get())
    }

    @Test fun disconnectsConnectionBeforePropagatingRequestFailure() = runBlocking {
        val url = URL("http://unit.test/translation")
        val disconnectCount = AtomicInteger(0)
        val connection = object : HttpURLConnection(url) {
            override fun connect() = Unit
            override fun disconnect() {
                disconnectCount.incrementAndGet()
            }
            override fun usingProxy(): Boolean = false
            override fun getResponseCode(): Int = throw IOException("synthetic request failure")
        }
        val request = CancellableHttpRequest { connection }

        try {
            request.execute(url) { responseCode }
            throw AssertionError("Expected the synthetic request failure")
        } catch (expected: IOException) {
            assertEquals(1, disconnectCount.get())
        }
    }


}
