package com.claude.webtoontranslator.studio

/**
 * Gives a decoder temporary access to one archive page byte array and always
 * overwrites that same array before returning or propagating a failure.
 */
internal fun <T> consumeAndClearArchivePageBytes(
    encoded: ByteArray,
    consume: (ByteArray) -> T
): T = try {
    consume(encoded)
} finally {
    encoded.fill(0)
}
