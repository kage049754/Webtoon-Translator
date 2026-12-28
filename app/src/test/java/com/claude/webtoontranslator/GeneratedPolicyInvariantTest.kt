package com.claude.webtoontranslator

import com.claude.webtoontranslator.ocr.BoundedHttpResponseReader
import com.claude.webtoontranslator.ocr.TranslationResponseTooLargeException
import com.claude.webtoontranslator.ocr.OcrBitmapRect
import com.claude.webtoontranslator.ocr.OcrBitmapScaleMapping
import com.claude.webtoontranslator.ocr.OcrDuplicateTextSelectionPolicy
import com.claude.webtoontranslator.ocr.OcrImageTilingPolicy
import com.claude.webtoontranslator.ocr.ReadingOrderItem
import com.claude.webtoontranslator.ocr.ReadingOrderPolicy
import com.claude.webtoontranslator.service.CaptureDisplayGeometry
import com.claude.webtoontranslator.service.CaptureDisplayGeometryPolicy
import com.claude.webtoontranslator.service.OverlayReplacementBoundsPolicy
import com.claude.webtoontranslator.studio.ImageImportDecodePolicy
import com.claude.webtoontranslator.studio.LocalFolderEntry
import com.claude.webtoontranslator.studio.LocalFolderEntryPolicy
import com.claude.webtoontranslator.util.InFlightResourceRetainer
import com.claude.webtoontranslator.ocr.LanguageIdentificationConfidencePolicy
import com.claude.webtoontranslator.ocr.LanguageIdentificationPageConsensusPolicy
import com.claude.webtoontranslator.ocr.LanguageIdentificationSamplePolicy
import com.claude.webtoontranslator.ocr.OcrScriptDetectionPolicy
import com.claude.webtoontranslator.ocr.TranslationScriptDetectionPolicy
import java.io.InputStream
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Seeded generated tests turn important historical regressions into repeatable
 * policy invariants without adding a property-testing dependency to Android.
 */
class GeneratedPolicyInvariantTest {

    @Test
    fun tileCoordinatesRemainCorrectNearMaximumIntegerDimensions() {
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
    fun readingOrderCenterCalculationDoesNotOverflowAtLargeCoordinates() {
        val result = ReadingOrderPolicy.sort(
            listOf(
                ReadingOrderItem("high", 0, Int.MAX_VALUE - 100, Int.MAX_VALUE - 50),
                ReadingOrderItem("low", 0, 10, 60)
            ),
            rightToLeft = false
        )
        assertEquals(listOf("low", "high"), result)
    }


        @Test
    fun utf8ChunkerGeneratedInputsRespectByteBudgetAndPreserveCodePoints() {
        val random = Random(0xC0DE)
        val codePoints = intArrayOf(0x41, 0x5A, 0x20, 0x0A, 0x4E2D, 0x3042, 0x1F600, 0x1F642)
        repeat(1_000) { sample ->
            val source = buildString {
                repeat(random.nextInt(1, 180)) {
                    appendCodePoint(codePoints[random.nextInt(codePoints.size)])
                }
            }
            val maxBytes = random.nextInt(4, 33)
            val chunks = com.claude.webtoontranslator.ocr.Utf8TextChunker.split(source, maxBytes)
            assertTrue("sample=$sample byte cap", chunks.all {
                it.toByteArray(Charsets.UTF_8).size <= maxBytes
            })
            assertTrue("sample=$sample no edge whitespace", chunks.all {
                it.isNotEmpty() && !it.first().isWhitespace() && !it.last().isWhitespace()
            })
            assertEquals(
                "sample=$sample non-whitespace content",
                source.filterNot(Char::isWhitespace),
                chunks.joinToString("").filterNot(Char::isWhitespace)
            )
        }
    }

    @Test
    fun imageSamplingRespectsEdgesPixelsAndMinimalPowerOfTwo() {
        val random = Random(0x51A7)
        repeat(4_000) {
            val width = random.nextInt(1, 1_000_001)
            val height = random.nextInt(1, 1_000_001)
            val sample = ImageImportDecodePolicy.inSampleSize(width, height)

            assertTrue(sample > 0 && sample.countOneBits() == 1)
            assertTrue(width.toLong() / sample <= ImageImportDecodePolicy.MAX_EDGE_PIXELS)
            assertTrue(height.toLong() / sample <= ImageImportDecodePolicy.MAX_EDGE_PIXELS)
            assertTrue(
                (width.toLong() / sample) * (height.toLong() / sample) <=
                    ImageImportDecodePolicy.MAX_BITMAP_PIXELS
            )
            if (sample > 1) {
                val previous = sample / 2
                val previousPixels = (width.toLong() / previous) * (height.toLong() / previous)
                assertTrue(
                    width.toLong() / previous > ImageImportDecodePolicy.MAX_EDGE_PIXELS ||
                        height.toLong() / previous > ImageImportDecodePolicy.MAX_EDGE_PIXELS ||
                        previousPixels > ImageImportDecodePolicy.MAX_BITMAP_PIXELS
                )
            }
        }
    }

    @Test
    fun scaledOcrBoundsStayClampedAndConservativelyContainValidInput() {
        val random = Random(0x5CA1E)
        repeat(3_000) {
            val sourceWidth = random.nextInt(1, 30_001)
            val sourceHeight = random.nextInt(1, 30_001)
            val targetWidth = random.nextInt(1, sourceWidth + 1)
            val targetHeight = random.nextInt(1, sourceHeight + 1)
            val mapping = OcrBitmapScaleMapping(sourceWidth, sourceHeight, targetWidth, targetHeight)
            val left = random.nextInt(0, targetWidth + 1)
            val right = random.nextInt(left, targetWidth + 1)
            val top = random.nextInt(0, targetHeight + 1)
            val bottom = random.nextInt(top, targetHeight + 1)
            val restored = mapping.restore(OcrBitmapRect(left, top, right, bottom))

            assertTrue(restored.left in 0..sourceWidth)
            assertTrue(restored.right in restored.left..sourceWidth)
            assertTrue(restored.top in 0..sourceHeight)
            assertTrue(restored.bottom in restored.top..sourceHeight)
            assertTrue(restored.left.toDouble() <= left.toDouble() * sourceWidth / targetWidth)
            assertTrue(restored.right.toDouble() >= right.toDouble() * sourceWidth / targetWidth)
            assertTrue(restored.top.toDouble() <= top.toDouble() * sourceHeight / targetHeight)
            assertTrue(restored.bottom.toDouble() >= bottom.toDouble() * sourceHeight / targetHeight)
        }
    }

    @Test
    fun generatedOcrTileGridsCoverEveryAxisWithoutGapsAndRejectExplosiveInputs() {
        val random = Random(0x71E5)
        repeat(300) {
            val width = random.nextInt(1, 12_001)
            val height = random.nextInt(1, 12_001)
            val maxEdge = random.nextInt(256, 2_049)
            val overlap = random.nextInt(0, maxEdge / 2 + 1)
            val estimatedTileCount =
                axisTileCount(width, maxEdge, overlap) *
                    axisTileCount(height, maxEdge, overlap)

            if (estimatedTileCount > OcrImageTilingPolicy.MAX_TILE_COUNT) {
                assertThrows(IllegalArgumentException::class.java) {
                    OcrImageTilingPolicy.tiles(width, height, maxEdge, overlap)
                }
            } else {
                val tiles = OcrImageTilingPolicy.tiles(width, height, maxEdge, overlap)
                assertTrue(tiles.isNotEmpty())
                assertTrue(tiles.all { tile ->
                    tile.left >= 0 && tile.top >= 0 &&
                        tile.right <= width && tile.bottom <= height &&
                        tile.width in 1..maxEdge && tile.height in 1..maxEdge
                })
                val horizontal = tiles.map { it.left to it.right }.distinct().sortedBy { it.first }
                val vertical = tiles.map { it.top to it.bottom }.distinct().sortedBy { it.first }
                assertEquals(0, horizontal.first().first)
                assertEquals(width, horizontal.last().second)
                assertEquals(0, vertical.first().first)
                assertEquals(height, vertical.last().second)
                horizontal.zipWithNext().forEach { (a, b) -> assertTrue(b.first <= a.second) }
                vertical.zipWithNext().forEach { (a, b) -> assertTrue(b.first <= a.second) }
            }
        }
    }

    @Test
    fun rejectsAnOverlapThatWouldAllocateAnUnboundedTileGrid() {
        assertThrows(IllegalArgumentException::class.java) {
            OcrImageTilingPolicy.tiles(12_000, 12_000, maxEdge = 256, overlap = 255)
        }
    }

    @Test
    fun readingOrderConservesAllItemsAndOrdersCleanRowsInBothDirections() {
        val random = Random(0x0D3E)
        repeat(300) {
            val arbitrary = List(random.nextInt(0, 40)) { index ->
                val top = random.nextInt(0, 4_000)
                val height = random.nextInt(1, 200)
                ReadingOrderItem("line-$index", random.nextInt(0, 2_000), top, top + height)
            }
            val result = ReadingOrderPolicy.sort(arbitrary, random.nextBoolean())
            assertEquals(arbitrary.map { it.value }.sorted(), result.sorted())

            val rtl = random.nextBoolean()
            val cleanRows = buildList {
                repeat(random.nextInt(1, 8)) { row ->
                    repeat(random.nextInt(1, 7)) {
                        val left = random.nextInt(0, 1_500)
                        val top = row * 200 + random.nextInt(0, 8)
                        add(ReadingOrderItem(row to left, left, top, top + 100))
                    }
                }
            }.shuffled(random)
            val expected = cleanRows.sortedWith(
                compareBy<ReadingOrderItem<Pair<Int, Int>>> { it.value.first }
                    .thenBy { if (rtl) -it.left else it.left }
                    .thenBy { it.top }
            ).map { it.value }
            assertEquals(expected, ReadingOrderPolicy.sort(cleanRows, rtl))
        }
    }

    @Test
    fun duplicateTextPolicyNeverInventsTextAndTargetScriptsWin() {
        val random = Random(0xD0B1)
        val targets = listOf("こんにちは", "안녕하세요", "你好", "नमस्ते")
        repeat(1_000) {
            val latin = OcrDuplicateTextSelectionPolicy.Candidate(
                "source-${random.nextInt(1, 100_000)}",
                random.nextFloat()
            )
            val target = OcrDuplicateTextSelectionPolicy.Candidate(
                targets[random.nextInt(targets.size)],
                random.nextFloat()
            )
            assertEquals(target.text, OcrDuplicateTextSelectionPolicy.choose(latin, target))
        }
        repeat(2_000) {
            val lower = OcrDuplicateTextSelectionPolicy.Candidate("short", 0.1f)
            val higher = OcrDuplicateTextSelectionPolicy.Candidate("a much longer line", 0.9f)
            assertEquals(higher.text, OcrDuplicateTextSelectionPolicy.choose(lower, higher))
            assertEquals(higher.text, OcrDuplicateTextSelectionPolicy.choose(higher, lower))
        }
    }

    @Test
    fun naturalFolderComparatorIsAntisymmetricTransitiveAndSortIsIdempotent() {
        val random = Random(0x50A7)
        repeat(120) {
            val names = List(24) {
                val number = random.nextInt(0, 100_000)
                val digits = if (random.nextBoolean()) number.toString() else number.toString().padStart(6, '0')
                "Chapter-${random.nextInt(0, 8)}-page$digits-${'a' + random.nextInt(0, 26)}.png"
            }
            for (a in names) for (b in names) {
                val ab = LocalFolderEntryPolicy.compareNatural(a, b).sign()
                val ba = LocalFolderEntryPolicy.compareNatural(b, a).sign()
                assertEquals(-ab, ba)
            }
            for (a in names) for (b in names) for (c in names) {
                if (LocalFolderEntryPolicy.compareNatural(a, b) <= 0 &&
                    LocalFolderEntryPolicy.compareNatural(b, c) <= 0
                ) {
                    assertTrue(LocalFolderEntryPolicy.compareNatural(a, c) <= 0)
                }
            }
            val entries = names.mapIndexed { index, name ->
                LocalFolderEntry("doc-$index", name, "image/png", index.toLong(), false)
            }
            val sorted = LocalFolderEntryPolicy.sort(entries)
            assertEquals(sorted.map { it.displayName }, LocalFolderEntryPolicy.sort(sorted).map { it.displayName })
        }
    }

    @Test
    fun indexedOverlayExpansionMatchesReferenceScanForGeneratedInputs() {
        val random = Random(0x1D3E)
        repeat(300) { sample ->
            val width = random.nextInt(100, 2_000).toFloat()
            val height = random.nextInt(100, 2_000).toFloat()
            val boxes = List(random.nextInt(1, 80)) {
                val left = random.nextFloat() * (width - 1f)
                val top = random.nextFloat() * (height - 1f)
                val right = left + random.nextFloat() * (width - left)
                val bottom = top + random.nextFloat() * (height - top)
                OverlayReplacementBoundsPolicy.Bounds(left, top, right, bottom)
            }
            val gap = random.nextInt(0, 9).toFloat()
            val expected = boxes.mapIndexed { index, box ->
                OverlayReplacementBoundsPolicy.expand(
                    box = box,
                    neighbors = boxes.filterIndexed { otherIndex, _ -> otherIndex != index },
                    viewWidth = width,
                    viewHeight = height,
                    neighborGap = gap
                )
            }
            val actual = OverlayReplacementBoundsPolicy.expandAll(
                boxes = boxes,
                viewWidth = width,
                viewHeight = height,
                neighborGap = gap
            )
            assertEquals("sample=$sample exact reference equivalence", expected, actual)
        }
    }

    @Test
    fun indexedOverlayExpansionHandlesTwoThousandBubbleBoxes() {
        val boxes = List(2_000) { index ->
            val left = (index % 100) * 20f
            val top = (index / 100) * 20f
            OverlayReplacementBoundsPolicy.Bounds(left, top, left + 12f, top + 12f)
        }
        val result = OverlayReplacementBoundsPolicy.expandAll(boxes, 2_100f, 500f)
        assertEquals(boxes.size, result.size)
        assertTrue(result.indices.all { index ->
            result[index].left <= boxes[index].left &&
                result[index].top <= boxes[index].top &&
                result[index].right >= boxes[index].right &&
                result[index].bottom >= boxes[index].bottom
        })
    }
    @Test
    fun replacementPatchDoesNotCollideWithDiagonalOrOtherSeparateNeighbors() {
        val box = OverlayReplacementBoundsPolicy.Bounds(50f, 50f, 80f, 70f)
        val diagonal = OverlayReplacementBoundsPolicy.Bounds(82f, 72f, 100f, 90f)
        val result = OverlayReplacementBoundsPolicy.expand(box, listOf(diagonal), 120f, 110f)
        assertFalse(intersects(result, diagonal))

        val random = Random(0xB0A5)
        repeat(3_000) {
            val viewWidth = random.nextInt(120, 1_500).toFloat()
            val viewHeight = random.nextInt(120, 1_500).toFloat()
            val left = random.nextInt(20, viewWidth.toInt() - 50).toFloat()
            val top = random.nextInt(20, viewHeight.toInt() - 50).toFloat()
            val right = random.nextInt(left.toInt() + 5, viewWidth.toInt() - 10).toFloat()
            val bottom = random.nextInt(top.toInt() + 5, viewHeight.toInt() - 10).toFloat()
            val source = OverlayReplacementBoundsPolicy.Bounds(left, top, right, bottom)
            val neighbors = buildList {
                repeat(random.nextInt(0, 9)) {
                    val nLeft = random.nextInt(0, viewWidth.toInt() - 2).toFloat()
                    val nTop = random.nextInt(0, viewHeight.toInt() - 2).toFloat()
                    val nRight = random.nextInt(nLeft.toInt() + 1, viewWidth.toInt()).toFloat()
                    val nBottom = random.nextInt(nTop.toInt() + 1, viewHeight.toInt()).toFloat()
                    val candidate = OverlayReplacementBoundsPolicy.Bounds(nLeft, nTop, nRight, nBottom)
                    if (!intersects(source, candidate)) add(candidate)
                }
            }
            val patch = OverlayReplacementBoundsPolicy.expand(
                source,
                neighbors,
                viewWidth,
                viewHeight,
                random.nextInt(0, 9).toFloat()
            )
            assertTrue(patch.left <= source.left && patch.top <= source.top)
            assertTrue(patch.right >= source.right && patch.bottom >= source.bottom)
            assertTrue(patch.left >= 0f && patch.top >= 0f)
            assertTrue(patch.right <= viewWidth && patch.bottom <= viewHeight)
            neighbors.forEach { neighbor -> assertFalse(intersects(patch, neighbor)) }
        }
    }

    @Test
    fun captureCropNeverExceedsSourceOrGeometry() {
        val random = Random(0xCA47)
        repeat(2_000) {
            val width = random.nextInt(1, 10_000)
            val height = random.nextInt(1, 10_000)
            val geometry = CaptureDisplayGeometry(width, height, random.nextInt(1, 1_000))
            val sourceWidth = random.nextInt(1, 12_000)
            val sourceHeight = random.nextInt(1, 12_000)
            assertEquals(minOf(width, sourceWidth), CaptureDisplayGeometryPolicy.cropWidth(sourceWidth, geometry))
            assertEquals(minOf(height, sourceHeight), CaptureDisplayGeometryPolicy.cropHeight(sourceHeight, geometry))
            assertFalse(CaptureDisplayGeometryPolicy.requiresReconfigure(geometry, geometry))
            assertTrue(CaptureDisplayGeometryPolicy.requiresReconfigure(
                geometry,
                CaptureDisplayGeometry(width + 1, height, geometry.densityDpi)
            ))
        }
    }

    @Test
    fun resourceRetirementClosesExactlyOnceAfterFinalGeneratedLease() {
        class Resource { var closeCount = 0 }
        val random = Random(0x1EA5)
        repeat(200) {
            val resource = Resource()
            val retainer = InFlightResourceRetainer<Resource> { it.closeCount++ }
            var leases = 0
            var retired = false
            repeat(100) {
                when (random.nextInt(0, 4)) {
                    0 -> if (!retired) {
                        retainer.acquire(resource)
                        leases++
                    }
                    1 -> {
                        retainer.retire(resource)
                        retired = true
                    }
                    2 -> if (leases > 0) {
                        retainer.release(resource)
                        leases--
                    }
                }
                assertEquals(if (retired && leases == 0) 1 else 0, resource.closeCount)
            }
            retainer.retire(resource)
            retired = true
            while (leases > 0) {
                retainer.release(resource)
                leases--
            }
            assertEquals(1, resource.closeCount)
        }
    }

    @Test
    fun generatedUnicodeScriptClassificationPreservesPriorityAndAmbiguity() {
        val random = Random(0x5C21)
        repeat(600) { sample ->
            val kanaCount = random.nextInt(0, 9)
            val hangulCount = random.nextInt(0, 9)
            val devanagariCount = random.nextInt(0, 9)
            val hanCount = random.nextInt(0, 9)
            val latinCount = random.nextInt(0, 9)
            val codePoints = buildList {
                repeat(kanaCount) { add(if (random.nextBoolean()) 0x3042 else 0x30AB) }
                repeat(hangulCount) { add(if (random.nextBoolean()) 0xAC00 else 0xD55C) }
                // Use Devanagari letters (U+0915 and U+0928), not vowel signs/combining marks.
                repeat(devanagariCount) { add(if (random.nextBoolean()) 0x0915 else 0x0928) }
                repeat(hanCount) { add(0x4E2D) }
                repeat(latinCount) { add(if (random.nextBoolean()) 0x61 else 0x7A) }
            }.shuffled(random)
            val text = buildString {
                codePoints.forEach { appendCodePoint(it) }
            }

            val expectedOcrScript = when {
                kanaCount > 0 -> "japanese"
                hangulCount > 0 -> "korean"
                devanagariCount > 0 -> "devanagari"
                hanCount > 0 -> "chinese"
                latinCount > 0 -> "latin"
                else -> null
            }
            assertEquals(
                "sample=$sample OCR script priority",
                expectedOcrScript,
                OcrScriptDetectionPolicy.detect(text)
            )

            val expectedLanguageCode = when {
                kanaCount > 0 && hangulCount == 0 -> "ja"
                hangulCount > 0 && kanaCount == 0 -> "ko"
                else -> null
            }
            assertEquals(
                "sample=$sample distinctive translation script",
                kanaCount > 0 && hangulCount > 0,
                TranslationScriptDetectionPolicy.hasMixedKanaAndHangul(text)
            )
            assertEquals(
                "sample=$sample translation language code",
                expectedLanguageCode,
                TranslationScriptDetectionPolicy.detectLanguageCode(text)
            )

            val totalLetters = kanaCount + hangulCount + devanagariCount + hanCount + latinCount
            val expectedHanAmbiguity = hanCount > 0 &&
                kanaCount == 0 &&
                hangulCount == 0 &&
                hanCount.toFloat() / totalLetters.coerceAtLeast(1) >= 0.7f
            assertEquals(
                "sample=$sample Han-only/dominant ambiguity",
                expectedHanAmbiguity,
                TranslationScriptDetectionPolicy.isHanDominantWithoutKanaOrHangul(text)
            )
        }
    }

    @Test
    fun generatedLanguageConfidenceAndPageConsensusRejectAmbiguousEvidence() {
        val random = Random(0x1A6E)
        repeat(600) { sample ->
            val generated = List(random.nextInt(0, 12)) { index ->
                LanguageIdentificationConfidencePolicy.Candidate(
                    languageTag = "lang-$index",
                    confidence = random.nextFloat() * 1.4f - 0.2f
                )
            }
            val candidates = generated + listOf(
                LanguageIdentificationConfidencePolicy.Candidate("", 1f),
                LanguageIdentificationConfidencePolicy.Candidate("und", 1f),
                LanguageIdentificationConfidencePolicy.Candidate("NaN", Float.NaN),
                LanguageIdentificationConfidencePolicy.Candidate("positive-infinity", Float.POSITIVE_INFINITY),
                LanguageIdentificationConfidencePolicy.Candidate("negative-infinity", Float.NEGATIVE_INFINITY),
                LanguageIdentificationConfidencePolicy.Candidate("negative", -0.01f),
                LanguageIdentificationConfidencePolicy.Candidate("too-high", 1.01f)
            )
            val minTop = random.nextFloat()
            val minMargin = random.nextFloat() * 0.5f + 0.01f
            val ranked = candidates
                .filter { it.languageTag.isNotBlank() }
                .filterNot { it.languageTag.equals("und", ignoreCase = true) }
                .filter { it.confidence.isFinite() && it.confidence in 0f..1f }
                .sortedByDescending { it.confidence }
            val best = ranked.firstOrNull()
            val second = ranked.getOrNull(1)
            val expected = best?.takeIf {
                it.confidence >= minTop &&
                    (second == null || it.confidence - second.confidence >= minMargin)
            }?.languageTag

            assertEquals(
                "sample=$sample confidence reference result",
                expected,
                LanguageIdentificationConfidencePolicy.select(candidates, minTop, minMargin)
            )
            assertEquals(
                "sample=$sample confidence result is permutation invariant",
                expected,
                LanguageIdentificationConfidencePolicy.select(candidates.shuffled(random), minTop, minMargin)
            )

            val pageLanguages = listOf("es", "ES", "fr", "FR", "fil", "ja", " ")
            val pageCandidates = List(random.nextInt(0, 16)) {
                LanguageIdentificationPageConsensusPolicy.Candidate(
                    languageCode = pageLanguages[random.nextInt(pageLanguages.size)],
                    letterCount = random.nextInt(0, 41)
                )
            }
            val confidentRegions = pageCandidates.filter {
                it.languageCode.isNotBlank() &&
                    it.letterCount >= LanguageIdentificationSamplePolicy.MIN_REGION_LETTERS_FOR_ID
            }
            val normalizedLanguages = confidentRegions
                .map { it.languageCode.trim().lowercase(java.util.Locale.ROOT) }
                .distinct()
            val enoughIndependentEvidence =
                confidentRegions.size >= LanguageIdentificationPageConsensusPolicy.MIN_CONFIDENT_REGIONS &&
                    confidentRegions.sumOf { it.letterCount } >=
                    LanguageIdentificationPageConsensusPolicy.MIN_TOTAL_LETTERS
            val expectedPageHint = if (enoughIndependentEvidence && normalizedLanguages.size == 1) {
                normalizedLanguages.single()
            } else {
                null
            }
            val actualPageHint = LanguageIdentificationPageConsensusPolicy.select(pageCandidates)
            assertEquals("sample=$sample page consensus reference result", expectedPageHint, actualPageHint)
            if (enoughIndependentEvidence && normalizedLanguages.size > 1) {
                assertNull("sample=$sample mixed-language page must remain ambiguous", actualPageHint)
            }
        }
    }

    @Test
    fun generatedLanguageSamplesStayBoundedIndependentAndFairlyDistributed() {
        val random = Random(0x1A6E5A)
        repeat(400) { sample ->
            val regionCount = random.nextInt(0, 26)
            val regions = List(regionCount) { index ->
                "\u0000  Region-$index\t" +
                    "x".repeat(random.nextInt(4, 261)) +
                    "\n"
            }
            val normalized = regions.map { text ->
                text.replace("\u0000", "")
                    .replace(Regex("[\\t\\r\\n]+"), " ")
                    .replace(Regex("\\s{2,}"), " ")
                    .trim()
            }
            val selectedIndices = if (normalized.size <= LanguageIdentificationSamplePolicy.MAX_PAGE_CONTEXT_REGIONS) {
                normalized.indices.toList()
            } else {
                (0 until LanguageIdentificationSamplePolicy.MAX_PAGE_CONTEXT_REGIONS).map { index ->
                    index * normalized.lastIndex /
                        (LanguageIdentificationSamplePolicy.MAX_PAGE_CONTEXT_REGIONS - 1)
                }
            }
            val expectedSamples = selectedIndices.map { normalized[it].take(
                LanguageIdentificationSamplePolicy.MAX_REGION_CHARACTERS
            ) }
            val actualSamples = LanguageIdentificationSamplePolicy.buildRegionSamples(regions)

            assertEquals("sample=$sample fair region sample selection", expectedSamples, actualSamples)
            assertTrue("sample=$sample bounded region count", actualSamples.size <=
                LanguageIdentificationSamplePolicy.MAX_PAGE_CONTEXT_REGIONS)
            assertTrue("sample=$sample bounded region length", actualSamples.all {
                it.length <= LanguageIdentificationSamplePolicy.MAX_REGION_CHARACTERS
            })
            assertTrue("sample=$sample independent readable regions", actualSamples.all {
                it.count(Char::isLetter) >= LanguageIdentificationSamplePolicy.MIN_REGION_LETTERS_FOR_ID &&
                    !it.contains('\u0000') && !it.contains('\n') && !it.contains('\t')
            })

            val merged = LanguageIdentificationSamplePolicy.buildSample(regions)
            assertTrue("sample=$sample ML Kit input cap", merged.length <=
                LanguageIdentificationSamplePolicy.MAX_SAMPLE_CHARACTERS)
            assertFalse("sample=$sample NUL removed", merged.contains('\u0000'))
            assertFalse("sample=$sample newline normalized", merged.contains('\n'))
            assertFalse("sample=$sample tab normalized", merged.contains('\t'))

            val shortLineLetterCount = random.nextInt(0, 41)
            val shortLine = "a".repeat(shortLineLetterCount)
            assertEquals(
                "sample=$sample page hint boundary",
                shortLineLetterCount in 1 until
                    LanguageIdentificationSamplePolicy.MIN_BLOCK_LETTERS_FOR_INDEPENDENT_ID,
                LanguageIdentificationSamplePolicy.shouldUsePageHint(shortLine)
            )
        }
    }

    @Test
    fun generatedHttpResponsesRespectExactUtf8ByteLimitsAcrossShortReads() {
        val random = Random(0xB0A7)
        val codePoints = intArrayOf(
            0x41, 0x5A, 0x20, 0x4E2D, 0x3042, 0xD55C, 0x1F600, 0x1F642
        )

        repeat(300) { sample ->
            val source = buildString {
                repeat(random.nextInt(1, 600)) {
                    appendCodePoint(codePoints[random.nextInt(codePoints.size)])
                }
            }
            val encoded = source.toByteArray(Charsets.UTF_8)
            val chunkSize = random.nextInt(1, 1_025)

            val exactLimitInput = ShortReadCountingInputStream(encoded, chunkSize)
            assertEquals(
                "sample=$sample exact UTF-8 byte boundary",
                source,
                BoundedHttpResponseReader.readUtf8(exactLimitInput, encoded.size)
            )
            assertEquals("sample=$sample exact read count", encoded.size, exactLimitInput.bytesRead)

            if (encoded.size > 1) {
                val oversizedInput = ShortReadCountingInputStream(encoded, chunkSize)
                assertThrows(TranslationResponseTooLargeException::class.java) {
                    BoundedHttpResponseReader.readUtf8(oversizedInput, encoded.size - 1)
                }
                // The reader consumes no more than the configured limit plus
                // one byte to distinguish an oversized response from an exact fit.
                assertEquals("sample=$sample one-byte overflow probe", encoded.size, oversizedInput.bytesRead)
            }
        }
    }

    private class ShortReadCountingInputStream(
        private val source: ByteArray,
        private val maxChunkBytes: Int
    ) : InputStream() {
        private var offset = 0
        val bytesRead: Int
            get() = offset

        override fun read(): Int {
            if (offset >= source.size) return -1
            return source[offset++].toInt() and 0xFF
        }

        override fun read(target: ByteArray, targetOffset: Int, length: Int): Int {
            if (offset >= source.size) return -1
            if (length == 0) return 0
            val count = minOf(length, maxChunkBytes, source.size - offset)
            source.copyInto(
                destination = target,
                destinationOffset = targetOffset,
                startIndex = offset,
                endIndex = offset + count
            )
            offset += count
            return count
        }
    }

    private fun axisTileCount(length: Int, maxEdge: Int, overlap: Int): Long {
        if (length <= maxEdge) return 1L
        val stride = maxEdge - overlap
        val remaining = length.toLong() - maxEdge.toLong()
        return 1L + (remaining + stride - 1L) / stride
    }

    private fun intersects(
        a: OverlayReplacementBoundsPolicy.Bounds,
        b: OverlayReplacementBoundsPolicy.Bounds
    ): Boolean =
        a.left < b.right && b.left < a.right &&
            a.top < b.bottom && b.top < a.bottom

    private fun Int.sign(): Int = when {
        this < 0 -> -1
        this > 0 -> 1
        else -> 0
    }
}
