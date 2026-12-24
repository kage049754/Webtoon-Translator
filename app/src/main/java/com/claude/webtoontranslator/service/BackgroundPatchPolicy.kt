package com.claude.webtoontranslator.service

/** Conservative flat-bubble patch policy; never paints opaque rectangles over textured artwork. */
internal object BackgroundPatchPolicy {
    private fun channel(color: Int, shift: Int): Int = (color ushr shift) and 0xFF

    fun confidence(samples: List<Int>, medianColor: Int): Float {
        if (samples.isEmpty()) return 0f
        val deviation = samples.map { color ->
            kotlin.math.abs(channel(color, 16) - channel(medianColor, 16)) +
                kotlin.math.abs(channel(color, 8) - channel(medianColor, 8)) +
                kotlin.math.abs(channel(color, 0) - channel(medianColor, 0))
        }.average()
        return (1.0 - deviation / 105.0).toFloat().coerceIn(0f, 1f)
    }

    fun opacity(confidence: Float): Float = when {
        !confidence.isFinite() || confidence < 0.55f -> 0f
        confidence < 0.78f -> 0.42f
        else -> 0.96f
    }
}
