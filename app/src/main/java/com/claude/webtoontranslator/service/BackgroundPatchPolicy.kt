package com.claude.webtoontranslator.service

import kotlin.math.abs
import kotlin.math.max

/** Conservative local background reconstruction; textured regions remain transparent. */
internal object BackgroundPatchPolicy {
    data class PixelSample(val x: Float, val y: Float, val color: Int)
    data class Estimate(
        val startColor: Int,
        val endColor: Int,
        val confidence: Float,
        val horizontal: Boolean
    )

    private data class Fit(
        val startColor: Int,
        val endColor: Int,
        val residual: Float,
        val maxResidual: Float,
        val horizontal: Boolean
    )

    private fun channel(color: Int, shift: Int): Int = (color ushr shift) and 0xFF

    /**
     * Fits both axis-aligned linear gradients and chooses the one with the
     * smallest RGB residual. A textured or irregular ring has low confidence
     * and is deliberately not painted over.
     */
    fun estimate(samples: List<PixelSample>): Estimate {
        if (samples.size < 4) return Estimate(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0f, false)
        val vertical = fit(samples, horizontal = false)
        val horizontal = fit(samples, horizontal = true)
        val best = if (horizontal.residual < vertical.residual) horizontal else vertical
        // Average fit error alone can hide a thin line-art edge: one strongly
        // mismatching perimeter sample is diluted by the other smooth samples.
        // Bound confidence by the worst per-sample RGB error so a patch is not
        // painted over a likely ink contour or a sharp texture boundary.
        val averageConfidence = 1f - best.residual / 72f
        val edgeConfidence = 1f - best.maxResidual / 96f
        val confidence = minOf(averageConfidence, edgeConfidence).coerceIn(0f, 1f)
        return Estimate(
            startColor = best.startColor,
            endColor = best.endColor,
            confidence = confidence,
            horizontal = best.horizontal
        )
    }

    private fun fit(samples: List<PixelSample>, horizontal: Boolean): Fit {
        val positions = samples.map { (if (horizontal) it.x else it.y).coerceIn(0f, 1f) }
        val meanPosition = positions.average().toFloat()
        val variance = positions.sumOf { ((it - meanPosition) * (it - meanPosition)).toDouble() }
            .toFloat()
        val shifts = intArrayOf(16, 8, 0)
        val starts = IntArray(3)
        val ends = IntArray(3)
        var totalResidual = 0.0
        var maxResidual = 0f

        shifts.forEachIndexed { channelIndex, shift ->
            val values = samples.map { channel(it.color, shift).toFloat() }
            val meanValue = values.average().toFloat()
            val covariance = positions.indices.sumOf { index ->
                ((positions[index] - meanPosition) * (values[index] - meanValue)).toDouble()
            }.toFloat()
            val slope = if (variance > 0.0001f) covariance / variance else 0f
            val start = (meanValue - slope * meanPosition).coerceIn(0f, 255f)
            val end = (meanValue + slope * (1f - meanPosition)).coerceIn(0f, 255f)
            starts[channelIndex] = start.toInt()
            ends[channelIndex] = end.toInt()
            val channelResiduals = positions.indices.map { index ->
                val predicted = start + (end - start) * positions[index]
                abs(values[index] - predicted)
            }
            totalResidual += channelResiduals.sumOf { it.toDouble() } / samples.size
            // Store the maximum channel residual per sample after all channels
            // have been fitted. The final confidence is conservative at edges.
            if (channelIndex == 2) {
                maxResidual = positions.indices.maxOf { index ->
                    shifts.indices.sumOf { component ->
                        val value = channel(samples[index].color, shifts[component]).toFloat()
                        val predicted = starts[component] +
                            (ends[component] - starts[component]) * positions[index]
                        abs(value - predicted).toDouble()
                    }.toFloat() / 3f
                }
            }
        }

        val startColor = 0xFF000000.toInt() or
            (starts[0] shl 16) or (starts[1] shl 8) or starts[2]
        val endColor = 0xFF000000.toInt() or
            (ends[0] shl 16) or (ends[1] shl 8) or ends[2]
        return Fit(startColor, endColor, (totalResidual / 3.0).toFloat(), maxResidual, horizontal)
    }

    fun confidence(samples: List<Int>, medianColor: Int): Float {
        if (samples.isEmpty()) return 0f
        val deviation = samples.map { color ->
            abs(channel(color, 16) - channel(medianColor, 16)) +
                abs(channel(color, 8) - channel(medianColor, 8)) +
                abs(channel(color, 0) - channel(medianColor, 0))
        }.average()
        return (1.0 - deviation / 105.0).toFloat().coerceIn(0f, 1f)
    }

    fun opacity(confidence: Float): Float = when {
        !confidence.isFinite() || confidence < 0.55f -> 0f
        confidence < 0.78f -> 0.42f
        else -> 0.96f
    }

    fun midpoint(startColor: Int, endColor: Int): Int {
        fun channelAverage(shift: Int): Int =
            (channel(startColor, shift) + channel(endColor, shift)) / 2
        return 0xFF000000.toInt() or
            (channelAverage(16) shl 16) or
            (channelAverage(8) shl 8) or
            channelAverage(0)
    }
}
