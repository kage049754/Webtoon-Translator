package com.claude.webtoontranslator.service

/** Shared readable text contrast for image-derived replacement patches. */
internal object OverlayColorPolicy {
    fun isLight(color: Int): Boolean {
        val red = (color ushr 16) and 0xFF
        val green = (color ushr 8) and 0xFF
        val blue = color and 0xFF
        val luminance = 0.299 * red + 0.587 * green + 0.114 * blue
        return luminance > 150
    }

    fun readableForegroundColor(backgroundColor: Int): Int =
        if (isLight(backgroundColor)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
}
