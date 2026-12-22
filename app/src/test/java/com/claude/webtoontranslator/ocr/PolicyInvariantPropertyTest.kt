package com.claude.webtoontranslator.ocr

import com.claude.webtoontranslator.service.OverlayReplacementBoundsPolicy
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deterministic property checks for invariants that used to be represented only
 * by a handful of hand-picked examples. The fixed seed makes every failure
 * reproducible from the assertion message.
 */
class PolicyInvariantPropertyTest {
    @Test
    fun tilingCoversEveryAxisWithoutOutOfBoundsOrOversizedTiles() {
        val random = Random(0x1A15_0A)
        repeat(2_000) { sample ->
            val width = random.nextInt(1, 12_001)
            val height = random.nextInt(1, 12_001)
            val maxEdge = random.nextInt(2, 1_025)
            val overlap = random.nextInt(maxEdge)

            val tiles = OcrImageTilingPolicy.tiles(width, height, maxEdge, overlap)
            assertTrue("sample=$sample must produce tiles", tiles.isNotEmpty())
            assertTrue("sample=$sample tile bounds", tiles.all {
                it.left >= 0 && it.top >= 0 &&
                    it.right <= width && it.bottom <= height &&
                    it.width in 1..maxEdge && it.height in 1..maxEdge
            })

            val xSegments = tiles.map { it.left to it.right }.distinct().sortedBy { it.first }
            val ySegments = tiles.map { it.top to it.bottom }.distinct().sortedBy { it.first }
            assertAxisCoverage(xSegments, width, sample, "x")
            assertAxisCoverage(ySegments, height, sample, "y")
        }
    }

    @Test
    fun tilingDoesNotOverflowNearMaximumIntegerDimensions() {
        val tiles = OcrImageTilingPolicy.tiles(
            width = Int.MAX_VALUE,
            height = 1,
            maxEdge = 1_500_000_000,
            overlap = 1
        )

        assertEquals(2, tiles.size)
        assertEquals(0, tiles[0].left)
        assertEquals(1_500_000_000, tiles[0].right)
        assertEquals(1_499_999_999, tiles[1].left)
        assertEquals(Int.MAX_VALUE, tiles[1].right)
    }

    @Test
    fun scaledOcrBoundsAlwaysEncloseTheProjectedSourceRectangle() {
        val random = Random(0x5CA1E)
        repeat(2_000) { sample ->
            val sourceWidth = random.nextInt(1, 10_001)
            val sourceHeight = random.nextInt(1, 10_001)
            val targetWidth = random.nextInt(1, sourceWidth + 1)
            val targetHeight = random.nextInt(1, sourceHeight + 1)
            val mapping = OcrBitmapScaleMapping(
                sourceWidth, sourceHeight, targetWidth, targetHeight
            )
            val left = random.nextInt(targetWidth + 1)
            val right = random.nextInt(left, targetWidth + 1)
            val top = random.nextInt(targetHeight + 1)
            val bottom = random.nextInt(top, targetHeight + 1)

            val restored = mapping.restore(OcrBitmapRect(left, top, right, bottom))
            val expectedLeft = kotlin.math.floor(left.toDouble() * sourceWidth / targetWidth).toInt()
            val expectedRight = kotlin.math.ceil(right.toDouble() * sourceWidth / targetWidth).toInt()
            val expectedTop = kotlin.math.floor(top.toDouble() * sourceHeight / targetHeight).toInt()
            val expectedBottom = kotlin.math.ceil(bottom.toDouble() * sourceHeight / targetHeight).toInt()

            assertTrue("sample=$sample left", restored.left <= expectedLeft)
            assertTrue("sample=$sample right", restored.right >= expectedRight)
            assertTrue("sample=$sample top", restored.top <= expectedTop)
            assertTrue("sample=$sample bottom", restored.bottom >= expectedBottom)
            assertTrue("sample=$sample source bounds", restored.left >= 0 &&
                restored.top >= 0 && restored.right <= sourceWidth &&
                restored.bottom <= sourceHeight)
        }
    }

    @Test
    fun readingOrderDoesNotOverflowWhenCoordinatesApproachIntMaximum() {
        val result = ReadingOrderPolicy.sort(
            listOf(
                ReadingOrderItem("high", left = 0, top = Int.MAX_VALUE - 100, bottom = Int.MAX_VALUE - 50),
                ReadingOrderItem("low", left = 0, top = 10, bottom = 60)
            ),
            rightToLeft = false
        )

        assertEquals(listOf("low", "high"), result)
    }

    @Test
    fun readingOrderAlwaysReturnsEveryInputExactlyOnce() {
        val random = Random(0x0D3E2)
        repeat(1_000) { sample ->
            val rowCount = random.nextInt(1, 30)
            val items = buildList {
                repeat(rowCount) { row ->
                    val top = row * 200
                    val count = random.nextInt(1, 8)
                    repeat(count) { index ->
                        add(ReadingOrderItem(
                            value = "$row:$index",
                            left = random.nextInt(0, 10_000),
                            top = top,
                            bottom = top + random.nextInt(20, 120)
                        ))
                    }
                }
            }.shuffled(random)

            val sorted = ReadingOrderPolicy.sort(items, rightToLeft = sample % 2 == 0)
            assertEquals("sample=$sample item count", items.size, sorted.size)
            assertEquals("sample=$sample permutation", items.map { it.value }.toSet(), sorted.toSet())
        }
    }

    @Test
    fun overlayExpansionContainsOriginalBoundsAndStaysInsideValidView() {
        val random = Random(0x0A11CE)
        repeat(2_000) { sample ->
            val viewWidth = random.nextInt(100, 4_001).toFloat()
            val viewHeight = random.nextInt(100, 4_001).toFloat()
            val left = random.nextFloat() * (viewWidth - 1f)
            val top = random.nextFloat() * (viewHeight - 1f)
            val right = left + random.nextFloat() * (viewWidth - left)
            val bottom = top + random.nextFloat() * (viewHeight - top)
            val box = OverlayReplacementBoundsPolicy.Bounds(left, top, right, bottom)
            val neighbors = List(random.nextInt(0, 12)) {
                val nLeft = random.nextFloat() * viewWidth
                val nTop = random.nextFloat() * viewHeight
                val nRight = nLeft + random.nextFloat() * (viewWidth - nLeft)
                val nBottom = nTop + random.nextFloat() * (viewHeight - nTop)
                OverlayReplacementBoundsPolicy.Bounds(nLeft, nTop, nRight, nBottom)
            }

            val expanded = OverlayReplacementBoundsPolicy.expand(
                box, neighbors, viewWidth, viewHeight
            )
            assertTrue("sample=$sample contains source", expanded.left <= box.left &&
                expanded.top <= box.top && expanded.right >= box.right &&
                expanded.bottom >= box.bottom)
            assertTrue("sample=$sample within view", expanded.left >= 0f &&
                expanded.top >= 0f && expanded.right <= viewWidth &&
                expanded.bottom <= viewHeight)
        }
    }

    @Test
    fun utf8ChunksRespectByteLimitAndNeverSplitCodePoints() {
        val random = Random(0xC0DE)
        val alphabet = intArrayOf(
            'a'.code, 'Z'.code, ' '.code, '\n'.code, 0x4E2D, 0x3042,
            0xD83D, 0xDE00, 0x1F642
        )
        repeat(1_000) { sample ->
            val maxBytes = random.nextInt(4, 33)
            val source = buildString {
                repeat(random.nextInt(1, 250)) {
                    val point = alphabet[random.nextInt(alphabet.size)]
                    if (point in 0xD800..0xDFFF) append(point.toChar())
                    else appendCodePoint(point)
                }
            }
            val chunks = Utf8TextChunker.split(source, maxBytes)
            assertTrue("sample=$sample byte limit", chunks.all {
                it.toByteArray(Charsets.UTF_8).size <= maxBytes
            })
            assertTrue("sample=$sample no edge whitespace", chunks.all {
                it.isNotEmpty() && !it.first().isWhitespace() && !it.last().isWhitespace()
            })
            val sourceNonWhitespace = source.filterNot(Char::isWhitespace)
            val chunksNonWhitespace = chunks.joinToString("").filterNot(Char::isWhitespace)
            assertEquals("sample=$sample content", sourceNonWhitespace, chunksNonWhitespace)
            assertTrue("sample=$sample valid UTF-16", chunks.all(::hasValidSurrogatePairs))
        }
    }

    private fun assertAxisCoverage(
        segments: List<Pair<Int, Int>>,
        length: Int,
        sample: Int,
        axis: String
    ) {
        assertTrue("sample=$sample axis=$axis starts at zero", segments.first().first == 0)
        assertEquals("sample=$sample axis=$axis reaches end", length, segments.last().second)
        segments.zipWithNext().forEach { (first, second) ->
            assertTrue(
                "sample=$sample axis=$axis has no gap: $first then $second",
                first.second >= second.first
            )
        }
    }

    private fun hasValidSurrogatePairs(value: String): Boolean {
        var index = 0
        while (index < value.length) {
            val character = value[index]
            if (Character.isHighSurrogate(character)) {
                if (index + 1 >= value.length || !Character.isLowSurrogate(value[index + 1])) {
                    return false
                }
                index += 2
            } else {
                if (Character.isLowSurrogate(character)) return false
                index++
            }
        }
        return true
    }
}
