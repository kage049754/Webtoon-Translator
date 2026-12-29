package com.claude.webtoontranslator.service

/** A sampled frame in coordinates relative to the selected scan area. */
data class FrameSignature(
    val width: Int,
    val height: Int,
    val originX: Int,
    val originY: Int,
    val grid: Int,
    val pixels: IntArray
) {
    init {
        require(width > 0 && height > 0 && grid > 0 && pixels.size == grid * grid)
    }
}

data class FrameRegion(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val area: Long get() = (right - left).toLong() * (bottom - top)
}

/** Compares sampled frames without changing the last successful snapshot. */
class FrameChangeDetector {
    private var previous: FrameSignature? = null

    fun remember(frame: FrameSignature) {
        previous = frame.copy(pixels = frame.pixels.copyOf())
    }

    fun reset() {
        previous = null
    }

    /** Null means the sampled frame is unchanged. Coordinates are clipped to the frame. */
    fun changedRegion(frame: FrameSignature): FrameRegion? {
        val old = previous
        val full = FrameRegion(0, 0, frame.width, frame.height)
        if (old == null || old.width != frame.width || old.height != frame.height ||
            old.originX != frame.originX || old.originY != frame.originY || old.grid != frame.grid
        ) return full
        var minX = frame.grid
        var minY = frame.grid
        var maxX = -1
        var maxY = -1
        var changed = 0
        for (i in frame.pixels.indices) {
            val a = old.pixels[i]
            val b = frame.pixels[i]
            val distance = kotlin.math.abs((a shr 16 and 255) - (b shr 16 and 255)) +
                kotlin.math.abs((a shr 8 and 255) - (b shr 8 and 255)) +
                kotlin.math.abs((a and 255) - (b and 255))
            if (distance > 45) {
                val x = i % frame.grid
                val y = i / frame.grid
                minX = minOf(minX, x)
                minY = minOf(minY, y)
                maxX = maxOf(maxX, x)
                maxY = maxOf(maxY, y)
                changed++
            }
        }
        if (changed == 0) return null
        if (changed.toFloat() / frame.pixels.size >= 0.65f) return full
        val grid = frame.grid
        val left = (maxOf(0, minX - 2) * frame.width / grid).coerceIn(0, frame.width - 1)
        val top = (maxOf(0, minY - 2) * frame.height / grid).coerceIn(0, frame.height - 1)
        val right = (minOf(grid, maxX + 3) * frame.width / grid).coerceIn(left + 1, frame.width)
        val bottom = (minOf(grid, maxY + 3) * frame.height / grid).coerceIn(top + 1, frame.height)
        return FrameRegion(left, top, right, bottom)
    }
}
