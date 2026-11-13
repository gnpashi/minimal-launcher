package com.minimal.launcher.apps

import java.text.Normalizer

/** Pure ranking logic for app search. Higher score = better; 0 = no match. */
object AppMatcher {
    const val EXACT = 1000
    const val PREFIX = 800
    const val WORD_PREFIX = 600
    const val INITIALS = 500
    const val CONTAINS = 300
    const val SUBSEQUENCE = 100

    /** Penalty for matching on the package name instead of the label. */
    private const val SECONDARY_PENALTY = 250

    private val marks = Regex("\\p{Mn}+")
    private val nonAlnum = Regex("[^\\p{L}\\p{N}]+")

    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(marks, "")
            .lowercase()
            .replace(nonAlnum, " ")
            .trim()

    /** Both arguments must already be [normalize]d. */
    fun score(query: String, label: String): Int {
        if (query.isEmpty() || label.isEmpty()) return 0
        if (label == query) return EXACT
        if (label.startsWith(query)) return PREFIX
        val words = label.split(' ')
        if (words.any { it.startsWith(query) }) return WORD_PREFIX
        val compactQuery = query.replace(" ", "")
        val compactLabel = label.replace(" ", "")
        val initials = words.joinToString("") { it.take(1) }
        if (compactQuery.length >= 2 && initials.startsWith(compactQuery)) return INITIALS
        if (compactLabel.contains(compactQuery)) return CONTAINS
        if (isSubsequence(compactQuery, compactLabel)) return SUBSEQUENCE
        return 0
    }

    private fun isSubsequence(needle: String, haystack: String): Boolean {
        var i = 0
        for (c in haystack) {
            if (i < needle.length && needle[i] == c) i++
        }
        return i == needle.length
    }

    /**
     * Ranks [items] for [rawQuery]. Match quality decides first; usage count breaks ties,
     * then the label alphabetically.
     */
    fun <T> rank(
        rawQuery: String,
        items: List<T>,
        primary: (T) -> String,
        secondary: (T) -> String?,
        usage: (T) -> Int,
        limit: Int = 20,
    ): List<T> {
        val query = normalize(rawQuery)
        if (query.isEmpty()) return emptyList()
        return items
            .map { item ->
                val p = score(query, primary(item))
                val s = secondary(item)?.let { score(query, it) - SECONDARY_PENALTY } ?: 0
                item to maxOf(p, s)
            }
            .filter { it.second > 0 }
            .sortedWith(
                compareByDescending<Pair<T, Int>> { it.second }
                    .thenByDescending { usage(it.first) }
                    .thenBy { primary(it.first) }
            )
            .take(limit)
            .map { it.first }
    }

    /** Most used items, for the empty-query screen. */
    fun <T> frequent(items: List<T>, usage: (T) -> Int, limit: Int = 8): List<T> =
        items.filter { usage(it) > 0 }.sortedByDescending(usage).take(limit)
}
