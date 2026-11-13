package com.minimal.launcher.search

/** Inline autocomplete: the grey text shown after what was typed. */
object Completion {
    /** First candidate that extends [input] (ignoring case), or null. Candidates are full replacement texts. */
    fun suggest(input: String, candidates: List<String>): String? {
        if (input.isBlank()) return null
        return candidates.firstOrNull { it.length > input.length && it.startsWith(input, ignoreCase = true) }
    }

    /** The part to draw in grey after [input]. */
    fun ghost(input: String, suggestion: String?): String =
        suggestion?.takeIf { it.length > input.length }?.substring(input.length).orEmpty()
}
