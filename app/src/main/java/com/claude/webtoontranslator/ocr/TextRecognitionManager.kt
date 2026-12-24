package com.claude.webtoontranslator.ocr

import android.graphics.Bitmap
import android.graphics.Rect
import com.claude.webtoontranslator.util.InFlightResourceRetainer
import com.claude.webtoontranslator.util.withLease
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** A merged OCR region ready for translation and overlay rendering. */
data class TextBlockResult(
    val text: String,
    val boundingBox: Rect,
    val confidence: Float = 0f,
    val writingMode: TextWritingMode = TextWritingMode.HORIZONTAL
)

/**
 * Manga/webtoon OCR pipeline.
 *
 * Instead of trusting one recognizer, this runs the language-specific ML Kit
 * recognizers, fuses overlapping results, removes duplicate detections, and
 * returns regions in deterministic manga reading order.
 */
class TextRecognitionManager {

    private val recognizerNames = listOf("latin", "korean", "japanese", "chinese", "devanagari")
    private val recognizers = LinkedHashMap<String, TextRecognizer>()
    private val recognizerLock = Any()
    private var recognizerManagerClosed = false

    private val minConfidentLength = 1

    // Full-coverage mode can use five script recognizers. Keep at most two ML Kit
    // requests active at once to limit native bitmap/model pressure on low-memory phones.
    private val recognizerSlots = OcrRecognizerConcurrencyGate(maxConcurrent = 2)

    private val recognizerRetainer = InFlightResourceRetainer<TextRecognizer>(
        closeResource = { recognizer ->
            runCatching { recognizer.close() }
        }
    )

    @Volatile private var preferredScript: String? = null

    suspend fun recognize(bitmap: Bitmap, performanceMode: String = "balanced"): List<TextBlockResult> {
        val tiles = OcrImageTilingPolicy.tiles(bitmap.width, bitmap.height)
        if (tiles.size == 1) {
            val only = tiles.single()
            if (only.left == 0 && only.top == 0 &&
                only.right == bitmap.width && only.bottom == bitmap.height
            ) {
                return recognizeTile(bitmap, performanceMode)
            }
        }

        val stitched = mutableListOf<TextBlockResult>()
        for (bounds in tiles) {
            currentCoroutineContext().ensureActive()
            val tile = Bitmap.createBitmap(
                bitmap,
                bounds.left,
                bounds.top,
                bounds.width,
                bounds.height
            )
            try {
                val localBlocks = recognizeTile(tile, performanceMode)
                localBlocks.forEach { block ->
                    val sourceBounds = Rect(block.boundingBox).apply {
                        offset(bounds.left, bounds.top)
                    }
                    stitched += TextBlockResult(
                        text = block.text,
                        boundingBox = sourceBounds,
                        confidence = block.confidence,
                        writingMode = block.writingMode
                    )
                }
            } finally {
                if (tile !== bitmap && !tile.isRecycled) tile.recycle()
            }
        }
        return mergeAndOrder(stitched, performanceMode)
    }

    private suspend fun recognizeTile(bitmap: Bitmap, performanceMode: String): List<TextBlockResult> {
        val image = InputImage.fromBitmap(bitmap, 0)
        val selected = selectRecognizers(performanceMode)
        val firstPass = recognizeWith(selected, image)
        val selectedNames = selected.toSet()
        val shouldRunFallback = OcrRecognizerSelectionPolicy.shouldFallback(
            performanceMode = performanceMode,
            preferredScript = preferredScript,
            recognizedText = firstPass.joinToString(" ") { it.text }
        )
        val fallbackLines = if (shouldRunFallback) {
            recognizeWith(recognizerNames.filterNot { it in selectedNames }, image)
        } else {
            emptyList()
        }
        val allLines = firstPass + fallbackLines

        if (allLines.isEmpty()) {
            retireUnneededFastModeClients(performanceMode)
            return emptyList()
        }

        val cleaned = allLines
            .mapNotNull { normalize(it) }
            // OCR sometimes returns random punctuation/digits/box artifacts.
            // They are not translatable dialogue, so never send them to a
            // translator or draw an overlay for them.
            .filter { OcrTextSanitizer.isPlausibleText(it.text) }
            .filter { OcrTextSanitizer.compactWhitespace(it.text).length >= minConfidentLength }

        val deduplicated = deduplicateOverlapping(cleaned)
        val merged = mergeNearbyLines(deduplicated)
        updatePreferredScript(merged)

        retireUnneededFastModeClients(performanceMode)

        // Japanese manga conventionally reads right-to-left; Korean webtoons
        // and most modern Chinese comics read left-to-right. Group overlapping
        // vertical bands so rows stay top-to-bottom without reversing every script.
        return ReadingOrderPolicy.sort(
            merged.map { block ->
                ReadingOrderItem(
                    value = block,
                    left = block.boundingBox.left,
                    top = block.boundingBox.top,
                    bottom = block.boundingBox.bottom
                )
            },
            rightToLeft = preferredScript == "japanese"
        )
    }


    private fun mergeAndOrder(
        allLines: List<TextBlockResult>,
        performanceMode: String
    ): List<TextBlockResult> {
        if (allLines.isEmpty()) {
            retireUnneededFastModeClients(performanceMode)
            return emptyList()
        }
        val cleaned = allLines
            .mapNotNull { normalize(it) }
            .filter { OcrTextSanitizer.isPlausibleText(it.text) }
            .filter { OcrTextSanitizer.compactWhitespace(it.text).length >= minConfidentLength }
        val deduplicated = deduplicateOverlapping(cleaned)
        val merged = mergeNearbyLines(deduplicated)
        updatePreferredScript(merged)
        retireUnneededFastModeClients(performanceMode)
        return ReadingOrderPolicy.sort(
            merged.map { block ->
                ReadingOrderItem(block, block.boundingBox.left, block.boundingBox.top, block.boundingBox.bottom)
            },
            rightToLeft = preferredScript == "japanese"
        )
    }


    private fun extractLines(text: Text): List<TextBlockResult> {
        val lines = mutableListOf<TextBlockResult>()
        for (block in text.textBlocks) {
            for (line in block.lines) {
                val box = line.boundingBox ?: continue
                if (line.text.isNotBlank()) {
                    lines += TextBlockResult(
                        text = line.text,
                        boundingBox = Rect(box),
                        confidence = line.confidence,
                        writingMode = TextRegionSegmentationPolicy.detectWritingMode(
                        line.text,
                        box.toSegmentationBounds()
                    )
                    )
                }
            }
        }
        return lines
    }

    private fun normalize(block: TextBlockResult): TextBlockResult? {
        val text = OcrTextSanitizer.normalize(block.text)
        if (text.isBlank()) return null
        val bounds = Rect(block.boundingBox)
        return TextBlockResult(
            text,
            bounds,
            block.confidence,
            TextRegionSegmentationPolicy.detectWritingMode(text, bounds.toSegmentationBounds())
        )
    }

    /**
     * Multiple ML Kit recognizers frequently return the same line.
     * Prefer the more information-rich text while preserving its geometry.
     */
    private fun deduplicateOverlapping(
        blocks: List<TextBlockResult>
    ): List<TextBlockResult> {
        val result = mutableListOf<TextBlockResult>()

        for (candidate in blocks.sortedByDescending { it.text.length }) {
            val duplicateIndex = result.indexOfFirst { existing ->
                iou(existing.boundingBox, candidate.boundingBox) >= 0.55f ||
                    (horizontalOverlapRatio(existing.boundingBox, candidate.boundingBox) >= 0.75f &&
                        verticalOverlapRatio(existing.boundingBox, candidate.boundingBox) >= 0.65f)
            }

            if (duplicateIndex < 0) {
                result += candidate
            } else {
                val existing = result[duplicateIndex]
                val chosen = chooseBetterText(existing, candidate)
                val union = Rect(existing.boundingBox)
                union.union(candidate.boundingBox)
                result[duplicateIndex] = TextBlockResult(
                    chosen,
                    union,
                    maxOf(existing.confidence, candidate.confidence)
                )
            }
        }

        return result
    }

    private fun chooseBetterText(a: TextBlockResult, b: TextBlockResult): String =
        OcrDuplicateTextSelectionPolicy.choose(
            first = OcrDuplicateTextSelectionPolicy.Candidate(a.text, a.confidence),
            second = OcrDuplicateTextSelectionPolicy.Candidate(b.text, b.confidence)
        )

    private fun selectRecognizers(performanceMode: String): List<String> =
        OcrRecognizerSelectionPolicy.selectRecognizerNames(
            performanceMode = performanceMode,
            preferredScript = preferredScript,
            availableNames = recognizerNames
        )

    private fun createRecognizer(name: String): TextRecognizer = when (name) {
        "latin" -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        "korean" -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
        "japanese" -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
        "chinese" -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        "devanagari" -> TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        else -> throw IllegalArgumentException("Unknown OCR recognizer: $name")
    }

    /**
     * Acquire a client and its lifetime lease under the same lock used by
     * close()/retireUnusedRecognizers(), preventing a just-retired client
     * from being leased after its native resources have been closed.
     */
    private suspend fun <T> withRecognizerLease(
        name: String,
        operation: suspend (TextRecognizer) -> T
    ): T {
        val recognizer = synchronized(recognizerLock) {
            check(!recognizerManagerClosed) { "TextRecognitionManager is closed" }
            val client = recognizers.getOrPut(name) { createRecognizer(name) }
            recognizerRetainer.acquire(client)
            client
        }

        return try {
            operation(recognizer)
        } finally {
            recognizerRetainer.release(recognizer)
        }
    }

    private fun retireUnneededFastModeClients(performanceMode: String) {
        if (performanceMode != "fast") return
        val keepNames = OcrRecognizerSelectionPolicy.recognizersToKeep(
            performanceMode = performanceMode,
            preferredScript = preferredScript,
            availableNames = recognizerNames
        ).toSet()
        if (keepNames.isNotEmpty()) {
            retireUnusedRecognizers(keepNames)
        }
    }

    private fun retireUnusedRecognizers(keepNames: Set<String>) {
        synchronized(recognizerLock) {
            val unusedNames = recognizers.keys.filterNot { it in keepNames }
            unusedNames.forEach { name ->
                recognizers.remove(name)?.let(recognizerRetainer::retire)
            }
        }
    }

    private suspend fun recognizeWith(
        selected: List<String>,
        image: InputImage
    ): List<TextBlockResult> = coroutineScope {
        selected.map { name ->
            async {
                recognizerSlots.withPermit {
                    try {
                        withRecognizerLease(name) { recognizer ->
                            extractLines(
                                recognizer.process(image).awaitToCompletionOnCancellation()
                            )
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        emptyList()
                    }
                }
            }
        }.awaitAll().flatten()
    }

    private fun updatePreferredScript(blocks: List<TextBlockResult>) {
        if (blocks.isEmpty()) return
        preferredScript = OcrScriptDetectionPolicy.detect(
            blocks.joinToString(" ") { it.text }
        )
    }

    private fun mergeNearbyLines(lines: List<TextBlockResult>): List<TextBlockResult> =
        TextRegionSegmentationPolicy.mergeNearbyLines(
            lines.map { block ->
                TextRegionSegmentationPolicy.Region(
                    text = block.text,
                    bounds = block.boundingBox.toSegmentationBounds(),
                    confidence = block.confidence,
                    writingMode = TextRegionSegmentationPolicy.detectWritingMode(
                        block.text,
                        block.boundingBox.toSegmentationBounds()
                    )
                )
            }
        ).map { region ->
            TextBlockResult(
                text = region.text,
                boundingBox = Rect(
                    region.bounds.left,
                    region.bounds.top,
                    region.bounds.right,
                    region.bounds.bottom
                ),
                confidence = region.confidence,
                writingMode = region.writingMode
            )
        }

    private fun Rect.toSegmentationBounds(): TextRegionSegmentationPolicy.Bounds =
        TextRegionSegmentationPolicy.Bounds(left, top, right, bottom)

    private fun iou(a: Rect, b: Rect): Float {
        val left = maxOf(a.left, b.left)
        val top = maxOf(a.top, b.top)
        val right = minOf(a.right, b.right)
        val bottom = minOf(a.bottom, b.bottom)
        val intersection = (right - left).coerceAtLeast(0) * (bottom - top).coerceAtLeast(0)
        val union = a.width() * a.height() + b.width() * b.height() - intersection
        return if (union <= 0) 0f else intersection.toFloat() / union.toFloat()
    }

    private fun horizontalOverlapRatio(a: Rect, b: Rect): Float {
        val overlap = (minOf(a.right, b.right) - maxOf(a.left, b.left)).coerceAtLeast(0)
        return overlap.toFloat() / minOf(a.width(), b.width()).coerceAtLeast(1).toFloat()
    }

    private fun verticalOverlapRatio(a: Rect, b: Rect): Float {
        val overlap = (minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)).coerceAtLeast(0)
        return overlap.toFloat() / minOf(a.height(), b.height()).coerceAtLeast(1).toFloat()
    }

    fun close() {
        synchronized(recognizerLock) {
            if (recognizerManagerClosed) return
            recognizerManagerClosed = true
            recognizers.values.toList().forEach(recognizerRetainer::retire)
            recognizers.clear()
        }
    }
}
