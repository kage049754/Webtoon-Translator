package com.claude.webtoontranslator.ocr

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.charset.StandardCharsets

internal class TranslationResponseTooLargeException :
    IOException("Translation provider response exceeds the configured size limit")

/** Reads a provider response with a strict byte cap before decoding it as UTF-8. */
internal object BoundedHttpResponseReader {
    fun readUtf8(input: InputStream, maxBytes: Int): String {
        require(maxBytes > 0) { "Maximum response size must be positive" }

        val output = ByteArrayOutputStream(minOf(maxBytes, 4 * 1024))
        val buffer = ByteArray(4 * 1024)
        var totalBytes = 0

        while (true) {
            // Request at most the remaining budget plus one byte. The extra
            // byte distinguishes an exact-limit response from an oversized
            // response without draining an additional buffer from the socket.
            val remainingBytes = maxBytes - totalBytes
            val requestedBytes = if (remainingBytes >= buffer.size) {
                buffer.size
            } else {
                remainingBytes + 1
            }
            val count = input.read(buffer, 0, requestedBytes)
            if (count < 0) break
            if (count == 0) continue
            if (count > remainingBytes) {
                throw TranslationResponseTooLargeException()
            }
            output.write(buffer, 0, count)
            totalBytes += count
        }

        return output.toString(StandardCharsets.UTF_8.name())
    }
}
