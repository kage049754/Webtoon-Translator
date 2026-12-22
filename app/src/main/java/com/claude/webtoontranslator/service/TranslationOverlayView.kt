package com.claude.webtoontranslator.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import kotlin.math.max
import kotlin.math.min

data class OverlayItem(
    val box: Rect,
    val translatedText: String,
    val backgroundColor: Int
)

/**
 * Lightweight Android-side typesetter.
 *
 * This is intentionally safe for a screen overlay: it does not modify the
 * underlying app. It masks only the OCR region, chooses a readable color,
 * wraps both Latin and CJK text, and binary-searches a font size that fits.
 */
class TranslationOverlayView(context: Context) : View(context) {

    var items: List<OverlayItem> = emptyList()
        set(value) {
            // Snapshot mutable Rect values once. The renderer can then reuse
            // the same geometry safely across repeated invalidation frames.
            field = value.map { it.copy(box = Rect(it.box)) }
            contentDescription = OverlayAccessibilitySummary.from(
                field.map { it.translatedText }
            )
            updateReplacementRects()
            invalidate()
        }

    private var replacementRects: List<RectF> = emptyList()

    init {
        isFocusable = true
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }

    var fontScale: Float = 1.0f
    var overlayOpacity: Float = 1.0f
    var fontFamily: String = "default"
    var fontStyle: String = "normal"
    var backgroundStyle: String = "lens"

    private val repeatedWhitespaceRegex = Regex("\\s{2,}")
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isSubpixelText = true
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        updateReplacementRects()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        items.forEachIndexed { index, item ->
            val rect = replacementRects.getOrNull(index) ?: RectF(item.box)
            drawItem(canvas, item, rect)
        }
    }

    private fun drawItem(canvas: Canvas, item: OverlayItem, rect: RectF) {
        if (item.translatedText.isBlank()) return

        val chosenBackground = when (backgroundStyle) {
            "white" -> Color.WHITE
            "dark" -> Color.rgb(28, 28, 30)
            "bubble" -> Color.rgb(255, 245, 220)
            "transparent" -> Color.TRANSPARENT
            else -> item.backgroundColor
        }
        bgPaint.color = chosenBackground
        bgPaint.alpha = (overlayOpacity.coerceIn(0f, 1f) * 255).toInt()
        val corner = when (backgroundStyle) {
            "bubble" -> min(rect.width(), rect.height()) * 0.28f
            "transparent" -> 0f
            else -> min(rect.width(), rect.height()) * 0.16f
        }
        if (backgroundStyle != "transparent" && bgPaint.alpha > 0) canvas.drawRoundRect(rect, corner, corner, bgPaint)

        val light = OverlayColorPolicy.isLight(chosenBackground)
        val foreground = if (backgroundStyle == "transparent") Color.WHITE else if (light) Color.BLACK else Color.WHITE
        textPaint.color = foreground
        textPaint.typeface = Typeface.create(
            when (fontFamily) { "sans" -> "sans-serif"; "serif" -> "serif"; "monospace" -> "monospace"; else -> "sans-serif" },
            when (fontStyle) { "bold" -> Typeface.BOLD; "italic" -> Typeface.ITALIC; "bold_italic" -> Typeface.BOLD_ITALIC; else -> Typeface.NORMAL }
        )
        strokePaint.typeface = textPaint.typeface
        strokePaint.color = if (light) Color.WHITE else Color.BLACK
        strokePaint.alpha = 145

        val horizontalPadding = max(8f, rect.width() * 0.06f)
        val verticalPadding = max(5f, rect.height() * 0.08f)
        val maxWidth = (rect.width() - horizontalPadding * 2).coerceAtLeast(20f)
        val maxHeight = (rect.height() - verticalPadding * 2).coerceAtLeast(16f)

        val initial = (rect.height() * 0.42f * fontScale).coerceIn(12f, 64f)
        val fitted = findFittingText(item.translatedText, maxWidth, maxHeight, initial)

        textPaint.textSize = fitted.size
        strokePaint.textSize = fitted.size
        strokePaint.strokeWidth = max(1f, fitted.size * 0.045f)

        val lineHeight = textPaint.fontSpacing
        val totalHeight = lineHeight * fitted.lines.size
        var baseline = rect.centerY() - totalHeight / 2f - textPaint.ascent()

        canvas.save()
        canvas.clipRect(rect)
        for (line in fitted.lines) {
            canvas.drawText(line, rect.centerX(), baseline, strokePaint)
            canvas.drawText(line, rect.centerX(), baseline, textPaint)
            baseline += lineHeight
        }
        canvas.restore()
    }

    /**
     * Neighbor-constrained patch geometry is independent of draw state. Build
     * it when OCR results or view dimensions change, never once per Canvas frame.
     * The previous implementation rebuilt an N-neighbor list for each of N
     * items on every frame (O(N²) transient allocations per redraw).
     */
    private fun updateReplacementRects() {
        if (items.isEmpty()) {
            replacementRects = emptyList()
            return
        }
        if (width <= 0 || height <= 0) {
            replacementRects = items.map { RectF(it.box) }
            return
        }

        replacementRects = items.mapIndexed { index, item ->
            val box = item.box
            val neighbors = items.asSequence()
                .filterIndexed { otherIndex, _ -> otherIndex != index }
                .map { other ->
                    OverlayReplacementBoundsPolicy.Bounds(
                        other.box.left.toFloat(),
                        other.box.top.toFloat(),
                        other.box.right.toFloat(),
                        other.box.bottom.toFloat()
                    )
                }
                .toList()
            val bounds = OverlayReplacementBoundsPolicy.expand(
                box = OverlayReplacementBoundsPolicy.Bounds(
                    box.left.toFloat(),
                    box.top.toFloat(),
                    box.right.toFloat(),
                    box.bottom.toFloat()
                ),
                neighbors = neighbors,
                viewWidth = width.toFloat(),
                viewHeight = height.toFloat()
            )
            RectF(bounds.left, bounds.top, bounds.right, bounds.bottom)
        }
    }

    private data class FitResult(
        val lines: List<String>,
        val size: Float
    )

    private fun findFittingText(
        text: String,
        maxWidth: Float,
        maxHeight: Float,
        initial: Float
    ): FitResult {
        var low = 10f
        var high = initial.coerceAtLeast(low)
        // Keep the fallback lines and font size measured at the same size.
        // The old fallback wrapped at 'high' but returned 'low', causing
        // overflow when even the minimum font size could not fit vertically.
        var best = FitResult(wrapText(text, maxWidth, low), low)

        repeat(8) {
            val mid = (low + high) / 2f
            val lines = wrapText(text, maxWidth, mid)
            val lineHeight = Paint(textPaint).apply { textSize = mid }.fontSpacing
            val fits = lines.size * lineHeight <= maxHeight

            if (fits) {
                best = FitResult(lines, mid)
                low = mid
            } else {
                high = mid
            }
        }

        return best
    }

    private fun wrapText(text: String, maxWidth: Float, size: Float): List<String> {
        textPaint.textSize = size
        val normalized = text.replace(repeatedWhitespaceRegex, " ").trim()
        if (normalized.isBlank()) return emptyList()

        val cjkText = OverlayTextTokenPolicy.containsCjk(normalized)
        val tokens = OverlayTextTokenPolicy.tokens(normalized)

        val lines = mutableListOf<String>()
        var current = StringBuilder()

        for (token in tokens) {
            val separator = if (cjkText) "" else if (current.isEmpty()) "" else " "
            val candidate = current.toString() + separator + token

            if (current.isNotEmpty() && textPaint.measureText(candidate) > maxWidth) {
                lines += current.toString().trim()
                current = StringBuilder(token.trim())
            } else if (current.isEmpty() && textPaint.measureText(token) > maxWidth) {
                // Force-break an unusually long word.
                var piece = StringBuilder()
                for (grapheme in OverlayTextTokenPolicy.splitGraphemeClusters(token)) {
                    val next = piece.toString() + grapheme
                    if (piece.isNotEmpty() && textPaint.measureText(next) > maxWidth) {
                        lines += piece.toString()
                        piece = StringBuilder(grapheme)
                    } else {
                        piece.append(grapheme)
                    }
                }
                current = piece
            } else {
                current.append(separator).append(token)
            }
        }

        if (current.isNotEmpty()) lines += current.toString().trim()
        return lines.filter { it.isNotBlank() }
    }

    companion object {
        /**
         * Samples a wider ring around the OCR region and uses a robust average.
         * This avoids a single dark pixel making a white speech bubble black.
         */
        fun sampleBackgroundColor(bitmap: Bitmap, box: Rect): Int {
            return try {
                val left = box.left.coerceIn(0, bitmap.width - 1)
                val top = box.top.coerceIn(0, bitmap.height - 1)
                val right = box.right.coerceIn(0, bitmap.width - 1)
                val bottom = box.bottom.coerceIn(0, bitmap.height - 1)

                val points = listOf(
                    left, (left + right) / 2, right
                ).flatMap { x ->
                    listOf(
                        (top - 3).coerceAtLeast(0),
                        (bottom + 3).coerceAtMost(bitmap.height - 1)
                    ).map { y -> bitmap.getPixel(x, y) }
                } + listOf(
                    (left - 3).coerceAtLeast(0),
                    (right + 3).coerceAtMost(bitmap.width - 1)
                ).flatMap { x ->
                    listOf(top, (top + bottom) / 2, bottom).map { y ->
                        bitmap.getPixel(x, y)
                    }
                }

                val rs = points.map { Color.red(it) }.sorted()
                val gs = points.map { Color.green(it) }.sorted()
                val bs = points.map { Color.blue(it) }.sorted()
                val middle = points.size / 2

                Color.rgb(rs[middle], gs[middle], bs[middle])
            } catch (_: Exception) {
                Color.WHITE
            }
        }
    }
}
