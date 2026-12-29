package com.claude.webtoontranslator.ocr

/**
 * Selects adjacent OCR regions for a bounded Gemini request.
 *
 * The page list is already sorted in comic reading order. When a page is split
 * into multiple requests, up to two immediately adjacent blocks on each side
 * preserve scene context without translating those context-only blocks twice.
 */
internal object GeminiPageContextPolicy {
    const val CONTEXT_RADIUS = 2

    data class Block(val id: Int, val text: String)

    data class Context(
        val before: List<Block>,
        val after: List<Block>
    )

    fun forChunk(
        page: List<Block>,
        startIndex: Int,
        endIndexExclusive: Int
    ): Context {
        require(startIndex in page.indices) { "Chunk start must identify a page block" }
        require(endIndexExclusive in (startIndex + 1)..page.size) {
            "Chunk end must be after its start and within the page"
        }

        val beforeStart = (startIndex - CONTEXT_RADIUS).coerceAtLeast(0)
        val afterEnd = minOf(
            page.size.toLong(),
            endIndexExclusive.toLong() + CONTEXT_RADIUS
        ).toInt()

        return Context(
            before = page.subList(beforeStart, startIndex).toList(),
            after = page.subList(endIndexExclusive, afterEnd).toList()
        )
    }
}
