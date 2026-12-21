package com.claude.webtoontranslator.ocr

import java.util.Locale

/**
 * Keeps offline translation choices aligned with the scripts the bundled OCR
 * recognizers can currently read. The translation SDK supports more languages,
 * but offering scripts without OCR coverage would create unusable choices.
 */
internal object OfflineLanguageCatalog {
    private val latinOcrLanguages = setOf(
        "af", "ca", "cs", "cy", "da", "de", "eo", "es", "et", "fi",
        "fr", "ga", "gl", "hr", "ht", "hu", "id", "is", "it", "lt",
        "lv", "ms", "mt", "nl", "no", "pl", "pt", "ro", "sk", "sl",
        "sq", "sv", "sw", "tl", "tr", "vi"
    )

    private val additionalOcrLanguages = setOf("ja", "ko", "zh")

    fun sourceLanguageCodes(
        availableLanguageCodes: Iterable<String>,
        targetLanguageCode: String
    ): List<String> {
        val target = targetLanguageCode.lowercase(Locale.ROOT)
        return availableLanguageCodes
            .asSequence()
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { code ->
                code.isNotBlank() &&
                    code != target &&
                    (code in latinOcrLanguages || code in additionalOcrLanguages)
            }
            .distinct()
            .sorted()
            .toList()
    }
}
