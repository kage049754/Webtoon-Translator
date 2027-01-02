package com.claude.webtoontranslator.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import com.claude.webtoontranslator.ocr.TextWritingMode
import kotlin.math.max
import kotlin.math.min

data class OverlayItem(
    val box: Rect,
    val translatedText: String,
    val backgroundColor: Int,
    val writingMode: TextWritingMode = TextWritingMode.HORIZONTAL,
    val backgroundConfidence: Float = 1f,
    val backgroundStartColor: Int = backgroundColor,
    val backgroundEndColor: Int = backgroundColor,
    val backgroundHorizontal: Boolean = false
)

data class BackgroundSample(
    val color: Int,
    val confidence: Float,
    val startColor: Int = color,
    val endColor: Int = color,
    val horizontal: Boolean = false
)

/**
 * Session-only replacement renderer. Solid patches are used only when the
 * pixels surrounding a text region are sufficiently uniform; textured artwork
 * gets a conservative transparent fallback instead of an opaque rectangle.
 */
class TranslationOverlayView(context: Context) : View(context) {

    var items: List<OverlayItem> = emptyList()
        set(value) {
            field = value.map { it.copy(box = Rect(it.box)) }
            contentDescription = OverlayAccessibilitySummary.from(field.map { it.translatedText })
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
    var textAlignment: String = "center"
    var lineSpacingMultiplier: Float = 1.0f

    private val repeatedWhitespaceRegex = Regex("\\s{2,}")
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isSubpixelText = true }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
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
            drawItem(canvas, item, replacementRects.getOrNull(index) ?: RectF(item.box))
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
        val patchOpacity = if (backgroundStyle in setOf("white", "dark", "bubble")) {
            0.96f
        } else {
            BackgroundPatchPolicy.opacity(item.backgroundConfidence)
        }
        bgPaint.color = chosenBackground
        bgPaint.alpha = (
            overlayOpacity.coerceIn(0f, 1f) *
                patchOpacity *
                255f
            ).toInt()
        bgPaint.shader = if (
            backgroundStyle == "lens" &&
            item.backgroundConfidence >= 0.55f &&
            item.backgroundColor != Color.TRANSPARENT
        ) {
            val gradientStart = itemBackgroundStart(item)
            val gradientEnd = itemBackgroundEnd(item)
            if (itemBackgroundHorizontal(item)) {
                LinearGradient(
                    rect.left, rect.top, rect.right, rect.top,
                    gradientStart, gradientEnd, Shader.TileMode.CLAMP
                )
            } else {
                LinearGradient(
                    rect.left, rect.top, rect.left, rect.bottom,
                    gradientStart, gradientEnd, Shader.TileMode.CLAMP
                )
            }
        } else {
            null
        }
        val corner = when (backgroundStyle) {
            "bubble" -> min(rect.width(), rect.height()) * 0.28f
            "transparent" -> 0f
            else -> min(rect.width(), rect.height()) * 0.12f
        }
        if (backgroundStyle != "transparent" && bgPaint.alpha > 0) {
            canvas.drawRoundRect(rect, corner, corner, bgPaint)
        }
        bgPaint.shader = null

        val readableBackground = if (backgroundStyle == "lens") {
            BackgroundPatchPolicy.midpoint(
                itemBackgroundStart(item), itemBackgroundEnd(item)
            )
        } else chosenBackground
        val light = OverlayColorPolicy.isLight(readableBackground)
        val foreground = if (light) Color.BLACK else Color.WHITE
        textPaint.color = foreground
        textPaint.typeface = Typeface.create(
            when (fontFamily) {
                "sans" -> "sans-serif"
                "serif" -> "serif"
                "monospace" -> "monospace"
                else -> "sans-serif"
            },
            when (fontStyle) {
                "bold" -> Typeface.BOLD
                "italic" -> Typeface.ITALIC
                "bold_italic" -> Typeface.BOLD_ITALIC
                else -> Typeface.NORMAL
            }
        )
        strokePaint.typeface = textPaint.typeface
        strokePaint.color = if (light) Color.WHITE else Color.BLACK
        strokePaint.alpha = 145

        val horizontalPadding = max(4f, rect.width() * 0.06f)
        val verticalPadding = max(4f, rect.height() * 0.06f)
        val maxWidth = (rect.width() - horizontalPadding * 2).coerceAtLeast(12f)
        val maxHeight = (rect.height() - verticalPadding * 2).coerceAtLeast(12f)
        val initial = (min(rect.height(), rect.width()) * 0.72f * fontScale)
            .coerceIn(10f, 64f)

        val verticalClusters = if (
            item.writingMode == TextWritingMode.VERTICAL &&
            OverlayTextTokenPolicy.containsCjk(item.translatedText)
        ) {
            OverlayTextTokenPolicy.splitGraphemeClusters(item.translatedText)
                .filterNot { cluster -> cluster.all { it == '\n' || it == '\r' } }
        } else {
            emptyList()
        }
        val verticalRuns = VerticalTextOrientationResolver.groupRuns(verticalClusters)

        textPaint.textAlign = Paint.Align.CENTER
        strokePaint.textAlign = Paint.Align.CENTER
        if (verticalRuns.isNotEmpty()) {
            val fitted = findFittingVerticalText(
                runs = verticalRuns,
                maxWidth = maxWidth,
                maxHeight = maxHeight,
                initial = initial
            )
            textPaint.textSize = fitted.size
            strokePaint.textSize = fitted.size
            strokePaint.strokeWidth = max(1f, fitted.size * 0.045f)
            val firstColumnCenter = rect.centerX() +
                (fitted.columns.size - 1) * fitted.columnSpacing / 2f
            canvas.save()
            canvas.clipRect(rect)
            fitted.columns.forEachIndexed { columnIndex, column ->
                val columnCenter = firstColumnCenter - columnIndex * fitted.columnSpacing
                var cursorY = rect.centerY() - column.extent / 2f
                column.runs.forEach { run ->
                    val advance = verticalRunAdvance(run, fitted.lineStep)
                    val centerY = cursorY + advance / 2f
                    val baseline = centerY - (textPaint.ascent() + textPaint.descent()) / 2f
                    if (run.usesRotatedGlyphs) {
                        canvas.save()
                        canvas.rotate(90f, columnCenter, centerY)
                        canvas.drawText(run.renderText, columnCenter, baseline, strokePaint)
                        canvas.drawText(run.renderText, columnCenter, baseline, textPaint)
                        canvas.restore()
                    } else {
                        canvas.drawText(run.renderText, columnCenter, baseline, strokePaint)
                        canvas.drawText(run.renderText, columnCenter, baseline, textPaint)
                    }
                    cursorY += advance
                }
            }
            canvas.restore()
            return
        }

        val fitted = findFittingText(item.translatedText, maxWidth, maxHeight, initial)
        textPaint.textSize = fitted.size
        strokePaint.textSize = fitted.size
        strokePaint.strokeWidth = max(1f, fitted.size * 0.045f)
        val lineHeight = textPaint.fontSpacing * lineSpacingMultiplier.coerceIn(0.75f, 1.5f)
        val totalHeight = lineHeight * fitted.lines.size
        var baseline = rect.centerY() - totalHeight / 2f - textPaint.ascent()
        val alignment = when (textAlignment.lowercase()) {
            "start", "left" -> Paint.Align.LEFT
            "end", "right" -> Paint.Align.RIGHT
            else -> Paint.Align.CENTER
        }
        textPaint.textAlign = alignment
        strokePaint.textAlign = alignment
        val textX = when (alignment) {
            Paint.Align.LEFT -> rect.left + horizontalPadding
            Paint.Align.RIGHT -> rect.right - horizontalPadding
            else -> rect.centerX()
        }

        canvas.save()
        canvas.clipRect(rect)
        for (line in fitted.lines) {
            canvas.drawText(line, textX, baseline, strokePaint)
            canvas.drawText(line, textX, baseline, textPaint)
            baseline += lineHeight
        }
        canvas.restore()
    }

    private fun itemBackgroundStart(item: OverlayItem): Int = item.backgroundStartColor
    private fun itemBackgroundEnd(item: OverlayItem): Int = item.backgroundEndColor
    private fun itemBackgroundHorizontal(item: OverlayItem): Boolean = item.backgroundHorizontal

    /** Build neighbor-constrained patch geometry only when OCR data or size changes. */
    private fun updateReplacementRects() {
        if (items.isEmpty()) {
            replacementRects = emptyList()
            return
        }
        if (width <= 0 || height <= 0) {
            replacementRects = items.map { RectF(it.box) }
            return
        }
        val sourceBounds = items.map { item ->
            OverlayReplacementBoundsPolicy.Bounds(
                item.box.left.toFloat(), item.box.top.toFloat(),
                item.box.right.toFloat(), item.box.bottom.toFloat()
            )
        }
        val expandedBounds = OverlayReplacementBoundsPolicy.expandAll(
            boxes = sourceBounds,
            viewWidth = width.toFloat(),
            viewHeight = height.toFloat()
        )
        replacementRects = sourceBounds.indices.map { index ->
            val safe = OverlayReplacementBoundsPolicy.constrainExpansion(
                original = sourceBounds[index],
                expanded = expandedBounds[index],
                backgroundConfidence = items[index].backgroundConfidence
            )
            RectF(safe.left, safe.top, safe.right, safe.bottom)
        }
    }

    private data class FitResult(val lines: List<String>, val size: Float)

    private data class VerticalFitResult(
        val columns: List<VerticalTextColumn>,
        val size: Float,
        val lineStep: Float,
        val columnSpacing: Float
    )

    /**
     * Fits vertical CJK text into top-to-bottom, right-to-left columns.
     * The grapheme list stays intact; additional columns prevent long dialogue
     * from being silently clipped at the bottom of a single narrow column.
     */
    private fun verticalRunAdvance(run: VerticalTextRun, lineStep: Float): Float =
        if (run.usesRotatedGlyphs) {
            max(lineStep, textPaint.measureText(run.renderText))
        } else {
            lineStep
        }

    private fun findFittingVerticalText(
        runs: List<VerticalTextRun>,
        maxWidth: Float,
        maxHeight: Float,
        initial: Float
    ): VerticalFitResult {
        val spacing = lineSpacingMultiplier.coerceIn(0.75f, 1.5f)

        fun candidate(size: Float): VerticalFitResult {
            textPaint.textSize = size
            val lineStep = textPaint.fontSpacing * spacing
            val columns = VerticalTextLayoutPolicy.packColumns(runs, maxHeight) { run ->
                verticalRunAdvance(run, lineStep)
            }
            val widestUpright = runs
                .filterNot { it.usesRotatedGlyphs }
                .maxOfOrNull { textPaint.measureText(it.text) }
                ?: size
            val columnSpacing = max(size, widestUpright) * 1.12f
            return VerticalFitResult(
                columns = columns,
                size = size,
                lineStep = lineStep,
                columnSpacing = columnSpacing
            )
        }

        var low = 8f
        var high = initial.coerceAtLeast(low)
        var best = candidate(low)
        repeat(10) {
            val middle = (low + high) / 2f
            val measured = candidate(middle)
            val fits = measured.columns.size * measured.columnSpacing <= maxWidth &&
                measured.columns.all { it.extent <= maxHeight }
            if (fits) {
                best = measured
                low = middle
            } else {
                high = middle
            }
        }
        return best
    }

    private fun findFittingText(
        text: String,
        maxWidth: Float,
        maxHeight: Float,
        initial: Float
    ): FitResult {
        var low = 8f
        var high = initial.coerceAtLeast(low)
        var best = FitResult(wrapText(text, maxWidth, low), low)
        val spacing = lineSpacingMultiplier.coerceIn(0.75f, 1.5f)
        repeat(9) {
            val mid = (low + high) / 2f
            val lines = wrapText(text, maxWidth, mid)
            val lineHeight = Paint(textPaint).apply { textSize = mid }.fontSpacing * spacing
            if (lines.size * lineHeight <= maxHeight) {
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
        val tokens = if (cjkText) {
            OverlayTextTokenPolicy.lineBreakTokens(normalized)
        } else {
            OverlayTextTokenPolicy.tokens(normalized)
        }
        val lines = mutableListOf<String>()
        var current = StringBuilder()

        for (token in tokens) {
            val separator = if (cjkText || current.isEmpty()) "" else " "
            val candidate = current.toString() + separator + token
            if (current.isNotEmpty() && textPaint.measureText(candidate) > maxWidth) {
                if (cjkText) {
                    val currentClusters = OverlayTextTokenPolicy.splitGraphemeClusters(current.toString())
                    val carryStart = KinsokuLineBreakPolicy.carryStartForBreak(currentClusters, token)
                    when {
                        carryStart == currentClusters.size -> {
                            lines += current.toString().trim()
                            current = StringBuilder(token.trim())
                        }
                        carryStart > 0 -> {
                            lines += currentClusters.take(carryStart).joinToString("").trim()
                            current = StringBuilder(
                                currentClusters.drop(carryStart).joinToString("") + token
                            )
                        }
                        else -> current.append(token)
                    }
                } else {
                    lines += current.toString().trim()
                    current = StringBuilder(token.trim())
                }
            } else if (current.isEmpty() && textPaint.measureText(token) > maxWidth) {
                var piece = StringBuilder()
                for (grapheme in OverlayTextTokenPolicy.splitGraphemeClusters(token)) {
                    val next = piece.toString() + grapheme
                    if (piece.isNotEmpty() && textPaint.measureText(next) > maxWidth) {
                        if (cjkText) {
                            val pieceClusters = OverlayTextTokenPolicy.splitGraphemeClusters(piece.toString())
                            val carryStart = KinsokuLineBreakPolicy.carryStartForBreak(pieceClusters, grapheme)
                            when {
                                carryStart == pieceClusters.size -> {
                                    lines += piece.toString()
                                    piece = StringBuilder(grapheme)
                                }
                                carryStart > 0 -> {
                                    lines += pieceClusters.take(carryStart).joinToString("")
                                    piece = StringBuilder(
                                        pieceClusters.drop(carryStart).joinToString("") + grapheme
                                    )
                                }
                                else -> piece.append(grapheme)
                            }
                        } else {
                            lines += piece.toString()
                            piece = StringBuilder(grapheme)
                        }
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
         * Sample a narrow outer ring. Uniform rings indicate a bubble fill that
         * can be safely reconstructed with a flat patch; textured rings return
         * a low confidence so the renderer preserves the underlying artwork.
         */
        fun sampleBackground(bitmap: Bitmap, box: Rect): BackgroundSample {
            return try {
                if (bitmap.width <= 0 || bitmap.height <= 0) {
                    return BackgroundSample(Color.WHITE, 0f)
                }
                val pad = max(2, min(box.width(), box.height()).coerceAtLeast(1) / 8)
                val left = (box.left - pad).coerceIn(0, bitmap.width - 1)
                val right = (box.right + pad).coerceIn(0, bitmap.width - 1)
                val top = (box.top - pad).coerceIn(0, bitmap.height - 1)
                val bottom = (box.bottom + pad).coerceIn(0, bitmap.height - 1)
                // Dense, bounded perimeter sampling catches narrow ink contours that
                // a handful of corner/midpoint samples can miss. The hard cap keeps
                // work predictable even for large imported pages.
                val horizontalSteps = (((right - left).coerceAtLeast(1) + 3) / 4)
                    .coerceIn(4, 128)
                val verticalSteps = (((bottom - top).coerceAtLeast(1) + 3) / 4)
                    .coerceIn(4, 128)
                val samples = ArrayList<BackgroundPatchPolicy.PixelSample>(
                    2 * (horizontalSteps + verticalSteps + 2)
                )
                for (step in 0..horizontalSteps) {
                    val position = step.toFloat() / horizontalSteps
                    val x = left + ((right - left) * step / horizontalSteps)
                    samples += BackgroundPatchPolicy.PixelSample(position, 0f, bitmap.getPixel(x, top))
                    samples += BackgroundPatchPolicy.PixelSample(position, 1f, bitmap.getPixel(x, bottom))
                }
                for (step in 0..verticalSteps) {
                    val position = step.toFloat() / verticalSteps
                    val y = top + ((bottom - top) * step / verticalSteps)
                    samples += BackgroundPatchPolicy.PixelSample(0f, position, bitmap.getPixel(left, y))
                    samples += BackgroundPatchPolicy.PixelSample(1f, position, bitmap.getPixel(right, y))
                }
                val estimate = BackgroundPatchPolicy.estimate(samples)
                BackgroundSample(
                    color = BackgroundPatchPolicy.midpoint(estimate.startColor, estimate.endColor),
                    confidence = estimate.confidence,
                    startColor = estimate.startColor,
                    endColor = estimate.endColor,
                    horizontal = estimate.horizontal
                )
            } catch (_: Exception) {
                BackgroundSample(Color.WHITE, 0f)
            }
        }

        fun sampleBackgroundColor(bitmap: Bitmap, box: Rect): Int =
            sampleBackground(bitmap, box).color
    }
}
