package com.claude.webtoontranslator.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.text.StaticLayout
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
            field = value
            invalidate()
        }

    var fontScale: Float = 1.0f
    var overlayOpacity: Float = 0.92f
    var fontFamily: String = "default"
    var fontStyle: String = "normal"
    var backgroundStyle: String = "lens"

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private data class LayoutKey(
        val text: String, val width: Int, val height: Int, val initial: Float,
        val family: String, val style: String
    )
    private val layouts = LinkedHashMap<LayoutKey, StaticLayout>(128, 0.75f, true)

    private fun layoutFor(key: LayoutKey): StaticLayout = layouts[key] ?: run {
        val layout = OverlayTextLayout.create(key.text, key.width, key.height, key.initial, key.family, key.style)
        if (layouts.size >= 128) layouts.keys.firstOrNull()?.let { layouts.remove(it) }
        layouts[key] = layout
        layout
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (item in items) drawItem(canvas, item)
    }

    private fun drawItem(canvas: Canvas, item: OverlayItem) {
        if (item.translatedText.isBlank()) return

        val margin = max(3f, min(item.box.width(), item.box.height()) * 0.06f)
        val rect = RectF(
            item.box.left - margin,
            item.box.top - margin,
            item.box.right + margin,
            item.box.bottom + margin
        )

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

        val light = isColorLight(chosenBackground)
        val foreground = if (backgroundStyle == "transparent") Color.WHITE else if (light) Color.BLACK else Color.WHITE
        val horizontalPadding = max(8f, rect.width() * 0.06f)
        val verticalPadding = max(5f, rect.height() * 0.08f)
        val maxWidth = (rect.width() - horizontalPadding * 2).toInt().coerceAtLeast(1)
        val maxHeight = (rect.height() - verticalPadding * 2).toInt().coerceAtLeast(1)
        val initial = (rect.height() * 0.42f * fontScale).coerceIn(12f, 64f)
        val layout = layoutFor(LayoutKey(item.translatedText, maxWidth, maxHeight, initial, fontFamily, fontStyle))
        val paint = layout.paint
        val checkpoint = canvas.save()
        canvas.clipRect(rect)
        canvas.translate(rect.centerX() - maxWidth / 2f, rect.centerY() - layout.height / 2f)
        paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = max(1f, paint.textSize * 0.045f)
        paint.color = if (light) Color.argb(145, 255, 255, 255) else Color.argb(145, 0, 0, 0)
        layout.draw(canvas)
        paint.style = Paint.Style.FILL
        paint.color = foreground
        layout.draw(canvas)
        canvas.restoreToCount(checkpoint)
    }

    private fun isColorLight(color: Int): Boolean {
        val luminance =
            0.299 * Color.red(color) +
                0.587 * Color.green(color) +
                0.114 * Color.blue(color)
        return luminance > 150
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
