package com.claude.webtoontranslator.util

object GlossaryParser {
    fun parse(text: String): Map<String, String> = text.lineSequence()
        .map { it.split('=', limit = 2) }
        .filter { it.size == 2 && it[0].isNotBlank() && it[1].isNotBlank() }
        .associate { it[0].trim() to it[1].trim() }
}
