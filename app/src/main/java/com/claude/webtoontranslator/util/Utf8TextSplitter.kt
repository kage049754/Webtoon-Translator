package com.claude.webtoontranslator.util

/** Splits at code point boundaries while respecting a UTF-8 byte limit. */
object Utf8TextSplitter {
    fun split(text: String, maxBytes: Int): List<String> {
        require(maxBytes >= 4)
        if (text.isEmpty()) return emptyList()
        val chunks = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            var end = start
            var bytes = 0
            var preferredEnd = -1
            var preferredBytes = 0
            while (end < text.length) {
                val point = Character.codePointAt(text, end)
                val size = when {
                    point <= 0x7F -> 1
                    point <= 0x7FF -> 2
                    point <= 0xFFFF -> 3
                    else -> 4
                }
                if (bytes + size > maxBytes) break
                bytes += size
                end += Character.charCount(point)
                if (Character.isWhitespace(point) || (point <= 0xFFFF && point.toChar() in ".,!?;:。！？、，")) {
                    preferredEnd = end
                    preferredBytes = bytes
                }
            }
            val cut = if (end < text.length && preferredEnd > start && preferredBytes >= maxBytes / 2) {
                preferredEnd
            } else end
            chunks += text.substring(start, cut)
            start = cut
        }
        return chunks
    }
}
