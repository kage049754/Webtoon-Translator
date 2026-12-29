package com.claude.webtoontranslator.util

/** Decodes common entities returned in translated plain text, once. */
object HtmlEntityDecoder {
    private val entities = Regex("&(#(?:[xX][0-9A-Fa-f]+|[0-9]+)|[A-Za-z]+);")
    private val named = mapOf(
        "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"",
        "apos" to "'", "nbsp" to " "
    )

    fun decode(text: String): String = entities.replace(text) { match ->
        val entity = match.groupValues[1]
        val decoded = when {
            entity.startsWith("#x", ignoreCase = true) -> entity.substring(2).toIntOrNull(16)?.let(::character)
            entity.startsWith("#") -> entity.substring(1).toIntOrNull()?.let(::character)
            else -> named[entity]
        }
        decoded ?: match.value
    }

    private fun character(code: Int): String? =
        if (code > 0 && Character.isValidCodePoint(code) && code !in 0xD800..0xDFFF)
            String(Character.toChars(code)) else null
}
