package com.claude.webtoontranslator.ocr

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GeminiPageContextPolicyTest {
    @Test
    fun suppliesOnlyTheImmediatelyAdjacentBlocksAtChunkBoundaries() {
        val page = (0 until 8).map { GeminiPageContextPolicy.Block(it, "line-" + it) }

        val first = GeminiPageContextPolicy.forChunk(page, 0, 3)
        assertEquals(emptyList<GeminiPageContextPolicy.Block>(), first.before)
        assertEquals(page.subList(3, 5), first.after)

        val middle = GeminiPageContextPolicy.forChunk(page, 3, 6)
        assertEquals(page.subList(1, 3), middle.before)
        assertEquals(page.subList(6, 8), middle.after)

        val last = GeminiPageContextPolicy.forChunk(page, 6, 8)
        assertEquals(page.subList(4, 6), last.before)
        assertEquals(emptyList<GeminiPageContextPolicy.Block>(), last.after)
    }

    @Test
    fun contextNeverDuplicatesOrReordersTheChunk() {
        val page = (0 until 30).map { GeminiPageContextPolicy.Block(it, "bubble-" + it) }
        val context = GeminiPageContextPolicy.forChunk(page, 10, 20)

        assertEquals(listOf(8, 9), context.before.map { it.id })
        assertEquals((20..21).toList(), context.after.map { it.id })
        assertEquals(
            emptyList<Int>(),
            (context.before + context.after).map { it.id }.filter { it in 10 until 20 }
        )
    }

    @Test
    fun generatedChunkWindowsMatchThePageOrderOracle() {
        val random = Random(0x6E11)
        repeat(2_000) { sample ->
            val pageSize = random.nextInt(1, 501)
            val page = List(pageSize) { index ->
                GeminiPageContextPolicy.Block(
                    id = index * 3 + 1,
                    text = "region-" + index + "-" + random.nextInt(0, 1_000)
                )
            }
            val start = random.nextInt(pageSize)
            val end = random.nextInt(start + 1, pageSize + 1)
            val context = GeminiPageContextPolicy.forChunk(page, start, end)
            val beforeStart = (start - GeminiPageContextPolicy.CONTEXT_RADIUS).coerceAtLeast(0)
            val afterEnd = minOf(pageSize, end + GeminiPageContextPolicy.CONTEXT_RADIUS)

            assertEquals("sample=" + sample + " preceding order", page.subList(beforeStart, start), context.before)
            assertEquals("sample=" + sample + " following order", page.subList(end, afterEnd), context.after)
            assertEquals(
                "sample=" + sample + " context excludes target ids",
                emptyList<GeminiPageContextPolicy.Block>(),
                (context.before + context.after).filter { it in page.subList(start, end) }
            )
        }
    }

    @Test
    fun rejectsEmptyAndOutOfRangeChunkWindows() {
        val page = listOf(GeminiPageContextPolicy.Block(1, "text"))
        assertThrows(IllegalArgumentException::class.java) {
            GeminiPageContextPolicy.forChunk(page, 0, 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GeminiPageContextPolicy.forChunk(page, 1, 2)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GeminiPageContextPolicy.forChunk(page, 0, 2)
        }
    }
}
