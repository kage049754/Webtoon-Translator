package com.claude.webtoontranslator.service

import android.graphics.Paint
import android.graphics.text.LineBreaker
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils

/** Uses Android's text shaping and line breaking for multilingual overlays. */
object OverlayTextLayout {
    fun create(
        text: String, width: Int, height: Int, initialSize: Float, family: String, style: String
    ): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = Typeface.create(
                when (family) {
                    "serif" -> "serif"
                    "monospace" -> "monospace"
                    else -> "sans-serif"
                },
                when (style) {
                    "bold" -> Typeface.BOLD
                    "italic" -> Typeface.ITALIC
                    "bold_italic" -> Typeface.BOLD_ITALIC
                    else -> Typeface.NORMAL
                }
            )
        }
        fun layout(size: Float, maxLines: Int = Int.MAX_VALUE): StaticLayout {
            paint.textSize = size
            val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .setBreakStrategy(LineBreaker.BREAK_STRATEGY_HIGH_QUALITY)
            if (maxLines != Int.MAX_VALUE) {
                builder.setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END)
            }
            return builder.build()
        }
        val size = TextFitSearch.find(4f, initialSize.coerceAtLeast(4f)) { candidate ->
            val measured = layout(candidate)
            measured.height <= height && (0 until measured.lineCount).all {
                measured.getLineWidth(it) <= width + 1f
            }
        }
        if (size != null) return layout(size)
        val minimum = layout(4f)
        val lines = (0 until minimum.lineCount).count { minimum.getLineBottom(it) <= height }.coerceAtLeast(1)
        return layout(4f, lines)
    }
}
