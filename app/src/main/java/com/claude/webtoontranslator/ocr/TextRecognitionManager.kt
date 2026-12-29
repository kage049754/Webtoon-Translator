package com.claude.webtoontranslator.ocr

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

/** A merged OCR region ready for translation and overlay rendering. */
data class TextBlockResult(
    val text: String,
    val boundingBox: Rect,
    val recognizerScript: String? = null,
    val writingOrientation: WritingOrientation? = null
)

/**
 * Manga/webtoon OCR pipeline.
 *
 * Instead of trusting one recognizer, this runs the language-specific ML Kit
 * recognizers, fuses overlapping results, removes duplicate detections, and
 * returns regions in deterministic manga reading order.
 */
class TextRecognitionManager {

    private val recognizers: List<Pair<String, TextRecognizer>> = listOf(
        "latin" to TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS),
        "korean" to TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build()),
        "japanese" to TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build()),
        "chinese" to TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    )

    private val minConfidentLength = 1
    @Volatile private var preferredScript: String? = null

    private var scanCount = 0

    suspend fun recognize(
        bitmap: Bitmap, performanceMode: String = "balanced", sourceHint: String = "auto"
    ): List<TextBlockResult> {
        // Quality mode enlarges modest images to help with small lettering.
        val scale = if (performanceMode == "quality" &&
            bitmap.width.toLong() * bitmap.height <= 2_000_000L &&
            maxOf(bitmap.width, bitmap.height) <= 1600
        ) 1.5f else 1f
        val inputBitmap = if (scale == 1f) bitmap else Bitmap.createScaledBitmap(
            bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true
        )
        val image = InputImage.fromBitmap(inputBitmap, 0)
        scanCount++
        val preferred = when (sourceHint) {
            "ko" -> "korean"
            "ja" -> "japanese"
            "zh" -> "chinese"
            "es", "fr", "en" -> "latin"
            else -> preferredScript
        }
        val selectedScripts = OcrRecognizerSelectionPolicy.select(
            performanceMode = performanceMode,
            sourceHint = sourceHint,
            preferredScript = preferred,
            scanCount = scanCount
        )
        val selected = recognizers.filter { it.first in selectedScripts }

        suspend fun runRecognizers(selectedRecognizers: List<Pair<String, TextRecognizer>>): List<TextBlockResult> =
            coroutineScope {
                selectedRecognizers.map { (script, recognizer) ->
                    async {
                        try {
                            extractLines(recognizer.process(image).await(), script)
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            emptyList()
                        }
                    }
                }.awaitAll().flatten()
            }

        var allLines = runRecognizers(selected)
        if (selected.size < recognizers.size && allLines.none { isPlausibleText(it.text) }) {
            allLines = runRecognizers(recognizers)
        }
        if (scale != 1f) {
            allLines = allLines.map { block ->
                val box = block.boundingBox
                block.copy(boundingBox = Rect(
                    (box.left / scale).toInt().coerceIn(0, bitmap.width),
                    (box.top / scale).toInt().coerceIn(0, bitmap.height),
                    kotlin.math.ceil(box.right / scale).toInt().coerceIn(0, bitmap.width),
                    kotlin.math.ceil(box.bottom / scale).toInt().coerceIn(0, bitmap.height)
                ))
            }
        }
        val cleaned = allLines.mapNotNull { normalize(it) }
            .filter { isPlausibleText(it.text) }
            .filter { it.text.replace("\\s".toRegex(), "").length >= minConfidentLength }
        val explicitScript = if (sourceHint == "auto") null else preferred
        val merged = mergeNearbyLines(deduplicateOverlapping(cleaned, explicitScript))
        updatePreferredScript(merged)
        return merged.sortedWith(
            compareBy<TextBlockResult> { it.boundingBox.top / 80 }
                .thenBy { block ->
                    val bounds = block.boundingBox.toLineBounds()
                    LineGroupingPolicy.readingOrderX(bounds, block.writingOrientation)
                }
                .thenBy { it.boundingBox.top }
        )
    }

    private fun extractLines(text: Text, script: String): List<TextBlockResult> {
        val lines = mutableListOf<TextBlockResult>()
        for (block in text.textBlocks) {
            for (line in block.lines) {
                val box = line.boundingBox ?: continue
                if (line.text.isNotBlank()) {
                    lines += TextBlockResult(line.text, Rect(box), script)
                }
            }
        }
        return lines
    }

    private fun normalize(block: TextBlockResult): TextBlockResult? {
        val text = block.text
            .replace("\u0000", "")
            .replace(Regex("[\\t\\r\\n]+"), " ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
        if (text.isBlank()) return null
        return block.copy(text = text, boundingBox = Rect(block.boundingBox))
    }

    /**
     * Multiple ML Kit recognizers frequently return the same line.
     * Prefer the more information-rich text while preserving its geometry.
     */
    private fun deduplicateOverlapping(
        blocks: List<TextBlockResult>, preferred: String?
    ): List<TextBlockResult> {
        val result = mutableListOf<TextBlockResult>()

        fun score(block: TextBlockResult) = OcrCandidateScorer.score(block.text, block.recognizerScript, preferred)
        for (candidate in blocks.sortedByDescending { score(it) }) {
            val duplicateIndex = result.indexOfFirst { existing ->
                iou(existing.boundingBox, candidate.boundingBox) >= 0.55f ||
                    (horizontalOverlapRatio(existing.boundingBox, candidate.boundingBox) >= 0.75f &&
                        verticalOverlapRatio(existing.boundingBox, candidate.boundingBox) >= 0.65f)
            }

            if (duplicateIndex < 0) {
                result += candidate
            } else {
                val existing = result[duplicateIndex]
                val chosen = if (score(candidate) > score(existing)) candidate else existing
                val union = Rect(existing.boundingBox)
                union.union(candidate.boundingBox)
                result[duplicateIndex] = chosen.copy(boundingBox = union)
            }
        }

        return result
    }

    /**
     * Reject OCR noise such as isolated punctuation, digits, and symbol
     * clusters before they reach translation. A single CJK character can be
     * meaningful dialogue, while isolated Latin glyphs are usually OCR noise.
     */
    private fun isPlausibleText(text: String): Boolean {
        val compact = text.filterNot { it.isWhitespace() }
        if (compact.isEmpty()) return false
        val letters = compact.count { it.isLetter() }
        if (letters == 0) return false
        val cjk = compact.any {
            it in '\u3040'..'\u30FF' ||
                it in '\uAC00'..'\uD7AF' ||
                it in '\u4E00'..'\u9FFF'
        }
        val digits = compact.count { it.isDigit() }
        val symbols = compact.length - letters - digits
        if (symbols.toFloat() / compact.length > 0.45f) return false
        if (digits > (letters * 0.6f).toInt()) return false
        if (!cjk && letters < 2 && compact !in setOf("I", "A", "a")) return false
        return true
    }

    private fun updatePreferredScript(blocks: List<TextBlockResult>) {
        if (blocks.isEmpty()) return
        val counts = mutableMapOf("japanese" to 0, "korean" to 0, "chinese" to 0, "latin" to 0)
        for (block in blocks) {
            for (c in block.text) {
                when {
                    c in '぀'..'ヿ' -> counts["japanese"] = counts.getValue("japanese") + 1
                    c in '가'..'힯' -> counts["korean"] = counts.getValue("korean") + 1
                    c in '一'..'鿿' -> counts["chinese"] = counts.getValue("chinese") + 1
                    c.isLetter() -> counts["latin"] = counts.getValue("latin") + 1
                }
            }
        }
        preferredScript = counts.maxByOrNull { it.value }?.key
    }

    private fun mergeNearbyLines(lines: List<TextBlockResult>): List<TextBlockResult> {
        if (lines.isEmpty()) return emptyList()

        val horizontal = lines.filter {
            LineGroupingPolicy.orientationOf(it.boundingBox.toLineBounds()) == WritingOrientation.HORIZONTAL
        }
        val vertical = lines.filter {
            LineGroupingPolicy.orientationOf(it.boundingBox.toLineBounds()) == WritingOrientation.VERTICAL
        }

        // Horizontal rows are read left-to-right; vertical columns are read
        // right-to-left. Keep the two geometries separate while grouping so a
        // tall merged vertical region cannot be misclassified by its union box.
        return mergeOrientedLines(horizontal, WritingOrientation.HORIZONTAL) +
            mergeOrientedLines(vertical, WritingOrientation.VERTICAL)
    }

    private fun mergeOrientedLines(
        lines: List<TextBlockResult>,
        orientation: WritingOrientation
    ): List<TextBlockResult> {
        if (lines.isEmpty()) return emptyList()

        val sorted = when (orientation) {
            WritingOrientation.HORIZONTAL ->
                lines.sortedWith(compareBy({ it.boundingBox.top }, { it.boundingBox.left }))
            WritingOrientation.VERTICAL ->
                lines.sortedWith(compareByDescending<TextBlockResult> { it.boundingBox.left }
                    .thenBy { it.boundingBox.top })
        }
        val used = BooleanArray(sorted.size)
        val merged = mutableListOf<TextBlockResult>()

        for (i in sorted.indices) {
            if (used[i]) continue

            val currentBox = Rect(sorted[i].boundingBox)
            var lastLineBox = Rect(sorted[i].boundingBox)
            val currentTextParts = mutableListOf(sorted[i].text)
            used[i] = true

            var changed = true
            while (changed) {
                changed = false

                for (j in sorted.indices) {
                    if (used[j]) continue

                    val box = sorted[j].boundingBox
                    if (LineGroupingPolicy.canJoin(
                            lastLineBox.toLineBounds(),
                            box.toLineBounds(),
                            orientation
                        )
                    ) {
                        currentBox.union(box)
                        lastLineBox = Rect(box)
                        currentTextParts += sorted[j].text
                        used[j] = true
                        changed = true
                    }
                }
            }

            merged += TextBlockResult(
                text = OcrLineTextJoinPolicy.join(currentTextParts, sorted[i].recognizerScript),
                boundingBox = currentBox,
                recognizerScript = sorted[i].recognizerScript,
                writingOrientation = orientation
            )
        }

        return merged
    }

    private fun Rect.toLineBounds() = LineBounds(left, top, right, bottom)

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
        recognizers.forEach { it.second.close() }
    }
}
