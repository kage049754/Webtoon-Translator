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
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            if (totalBytes > maxBytes - count) {
                throw TranslationResponseTooLargeException()
            }
            output.write(buffer, 0, count)
            totalBytes += count
        }

        return output.toString(StandardCharsets.UTF_8.name())
    }
}
