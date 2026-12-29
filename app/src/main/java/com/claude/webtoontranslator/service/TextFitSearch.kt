package com.claude.webtoontranslator.service

/** Finds the largest fitting size. Null means even the minimum does not fit. */
object TextFitSearch {
    fun find(minimum: Float, maximum: Float, fits: (Float) -> Boolean): Float? {
        require(minimum > 0 && maximum >= minimum)
        if (!fits(minimum)) return null
        if (fits(maximum)) return maximum
        var low = minimum
        var high = maximum
        repeat(10) {
            val middle = (low + high) / 2
            if (fits(middle)) low = middle else high = middle
        }
        return low
    }
}
