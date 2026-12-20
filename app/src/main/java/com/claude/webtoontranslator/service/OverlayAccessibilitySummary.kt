package com.claude.webtoontranslator.service

/**
 * Provides a screen-reader description for the translated text drawn by the custom Canvas view.
 * Blank entries are ignored and the original reading order is preserved.
 */
internal object OverlayAccessibilitySummary {
    fun from(translations: Iterable<String>): String =
        translations
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(separator = ". ")
}
