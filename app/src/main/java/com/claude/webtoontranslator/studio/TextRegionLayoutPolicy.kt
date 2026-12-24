package com.claude.webtoontranslator.studio

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Conservative text fitting estimates for the in-memory studio preview. */
internal object TextRegionLayoutPolicy {
    fun fontSizeSp(
        text: String,
        widthDp: Float,
        heightDp: Float,
        fontScale: Float,
        lineSpacing: Float,
        vertical: Boolean
    ): Float {
        val width = (widthDp - 4f).coerceAtLeast(8f)
        val height = (heightDp - 2f).coerceAtLeast(8f)
        val scale = fontScale.coerceIn(0.65f, 1.6f)
        val spacing = lineSpacing.coerceIn(0.8f, 1.4f)
        val count = text.codePointCount(0, text.length).coerceAtLeast(1)

        if (vertical) {
            val desired = min(18f, width * 0.78f) * scale
            val heightFit = height / (count * spacing).coerceAtLeast(1f)
            return min(desired, heightFit).coerceIn(4.5f, 18f)
        }

        val desired = min(18f, width * 0.34f) * scale
        val charsPerLine = max(1, (width / (desired * 0.56f)).toInt())
        val estimatedLines = ceil(count.toFloat() / charsPerLine).toInt().coerceAtLeast(1)
        val heightFit = height / (estimatedLines * 1.2f * spacing)
        return min(desired, heightFit).coerceIn(6f, 18f)
    }
}
