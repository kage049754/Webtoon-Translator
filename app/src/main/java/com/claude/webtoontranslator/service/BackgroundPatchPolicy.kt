package com.claude.webtoontranslator.service

import android.graphics.Color

/** Conservative flat-bubble patch policy; never paints opaque rectangles over textured artwork. */
internal object BackgroundPatchPolicy {
    fun confidence(samples: List<Int>, medianColor: Int): Float {
        if (samples.isEmpty()) return 0f
        val deviation = samples.map { color ->
            kotlin.math.abs(Color.red(color) - Color.red(medianColor)) +
                kotlin.math.abs(Color.green(color) - Color.green(medianColor)) +
                kotlin.math.abs(Color.blue(color) - Color.blue(medianColor))
        }.average()
        return (1f - deviation / 105f).toFloat().coerceIn(0f, 1f)
    }

    fun opacity(confidence: Float): Float = when {
        !confidence.isFinite() || confidence < 0.55f -> 0f
        confidence < 0.78f -> 0.42f
        else -> 0.96f
    }
}
