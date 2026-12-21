package com.claude.webtoontranslator.ocr

/**
 * Splits provider query text by UTF-8 byte count without repeatedly encoding
 * growing StringBuilder contents. Long unbroken CJK runs are split on Unicode
 * code-point boundaries, never in the middle of a UTF-16 surrogate pair.
 */
internal object Utf8TextChunker {
    fun split(text: String, maxBytes: Int): List<String> {
        require(maxBytes > 0) { "Maximum UTF-8 chunk size must be positive" }

        val result = ArrayList<String>()
        var current = StringBuilder()
        var currentBytes = 0

        fun flushCurrent() {
            val value = current.toString().trim()
            if (value.isNotBlank()) result += value
            current = StringBuilder()
            currentBytes = 0
        }

        val pieces = text.split(Regex("(?<=\\s)|(?=\\s)"))
        for (piece in pieces) {
            val pieceBytes = utf8ByteLength(piece)
            if (currentBytes + pieceBytes <= maxBytes) {
                current.append(piece)
                currentBytes += pieceBytes
                continue
            }

            flushCurrent()
            if (pieceBytes <= maxBytes) {
                current.append(piece)
                currentBytes = pieceBytes
                continue
            }

            var smallPart = StringBuilder()
            var smallPartBytes = 0
            var offset = 0
            while (offset < piece.length) {
                val codePoint = piece.codePointAt(offset)
                val codePointLength = Character.charCount(codePoint)
                val codePointBytes = utf8ByteLength(codePoint)

                if (codePointBytes > maxBytes) {
                    throw IllegalArgumentException("Maximum UTF-8 chunk size is smaller than one code point")
                }
                if (smallPartBytes + codePointBytes > maxBytes) {
                    val value = smallPart.toString().trim()
                    if (value.isNotBlank()) result += value
                    smallPart = StringBuilder()
                    smallPartBytes = 0
                }

                smallPart.append(piece, offset, offset + codePointLength)
                smallPartBytes += codePointBytes
                offset += codePointLength
            }

            current.append(smallPart)
            currentBytes = smallPartBytes
        }

        flushCurrent()
        return result
    }

    private fun utf8ByteLength(text: String): Int {
        var bytes = 0
        var offset = 0
        while (offset < text.length) {
            val codePoint = text.codePointAt(offset)
            bytes += utf8ByteLength(codePoint)
            offset += Character.charCount(codePoint)
        }
        return bytes
    }

    private fun utf8ByteLength(codePoint: Int): Int = when {
        codePoint <= 0x7F -> 1
        codePoint <= 0x7FF -> 2
        codePoint <= 0xFFFF -> 3
        else -> 4
    }
}
