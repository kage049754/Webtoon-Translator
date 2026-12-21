package com.claude.webtoontranslator.studio

import java.util.Locale

/** A temporary replacement applied only to translated output in the active studio session. */
internal data class SessionTermOverride(
    val translatedTerm: String,
    val preferredWording: String
)

/**
 * Applies explicit, session-only wording preferences to a translated string.
 *
 * Matching is literal and case-insensitive. Longer phrases take precedence,
 * and replacements happen in one pass so inserted preferred wording is not
 * accidentally transformed by another rule.
 */
internal object SessionTerminologyPolicy {
    fun apply(
        translatedText: String?,
        overrides: List<SessionTermOverride>
    ): String? {
        if (translatedText == null || overrides.isEmpty()) return translatedText

        val valid = overrides
            .map {
                SessionTermOverride(
                    translatedTerm = it.translatedTerm.trim(),
                    preferredWording = it.preferredWording.trim()
                )
            }
            .filter { it.translatedTerm.isNotEmpty() && it.preferredWording.isNotEmpty() }
            .sortedByDescending { it.translatedTerm.length }

        if (valid.isEmpty()) return translatedText

        val byNormalizedTerm = valid.associateBy {
            it.translatedTerm.lowercase(Locale.ROOT)
        }
        val pattern = Regex(
            valid.joinToString("|") { Regex.escape(it.translatedTerm) },
            RegexOption.IGNORE_CASE
        )

        return pattern.replace(translatedText) { match ->
            byNormalizedTerm[match.value.lowercase(Locale.ROOT)]?.preferredWording
                ?: match.value
        }
    }
}
