package com.minimal.launcher.search

import java.text.Normalizer

/** Pure ranking logic for the search bar. Higher score = better; 0 = no match. */
object Matcher {
    /** A user-defined alias typed exactly beats everything. */
    const val ALIAS_EXACT = 1100
    const val EXACT = 1000
    const val PREFIX = 800
    const val PHONETIC_EXACT = 700
    const val WORD_PREFIX = 600
    const val INITIALS = 500
    const val PHONETIC_PREFIX = 450
    const val PHONETIC_WORD = 400
    const val CONTAINS = 300
    const val SUBSEQUENCE = 100

    /** Penalty for matching a secondary term (package name) instead of the label. */
    private const val SECONDARY_PENALTY = 250

    private val marks = Regex("\\p{Mn}+")
    private val nonAlnum = Regex("[^\\p{L}\\p{N}]+")

    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(marks, "")
            .lowercase()
            .replace(nonAlnum, " ")
            .trim()

    fun score(query: SearchKey, key: SearchKey): Int =
        maxOf(textScore(query.text, key.text), phoneticScore(query, key))

    /** Both arguments must already be [normalize]d. */
    fun textScore(query: String, label: String): Int {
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

    private fun phoneticScore(query: SearchKey, key: SearchKey): Int {
        val q = query.phonetic
        // Hebrew spelling drops most vowels, so a 3-letter Hebrew query may leave a 1-letter key.
        val minLength = if (query.isHebrew && query.text.length >= 3) 1 else 2
        if (q.length < minLength || key.phonetic.isEmpty()) return 0
        return when {
            key.phonetic == q -> PHONETIC_EXACT
            key.phonetic.startsWith(q) -> PHONETIC_PREFIX
            q.length >= 2 && key.wordPhonetics.any { it.startsWith(q) } -> PHONETIC_WORD
            else -> 0
        }
    }

    private fun isSubsequence(needle: String, haystack: String): Boolean {
        var i = 0
        for (c in haystack) {
            if (i < needle.length && needle[i] == c) i++
        }
        return i == needle.length
    }

    fun scoreItem(query: SearchKey, item: Searchable): Int {
        val primary = item.keys.maxOfOrNull { score(query, it) } ?: 0
        val secondary = item.secondaryKeys.maxOfOrNull { score(query, it) - SECONDARY_PENALTY } ?: 0
        return maxOf(primary, secondary)
    }

    /**
     * Ranks [items] for [rawQuery]. Match quality decides first; usage count breaks ties,
     * then the label alphabetically.
     */
    fun <T : Searchable> rank(
        rawQuery: String,
        items: List<T>,
        usage: (T) -> Int,
        limit: Int = 20,
        alias: (T) -> SearchKey? = { null },
    ): List<T> {
        val query = SearchKey(rawQuery)
        if (query.text.isEmpty()) return emptyList()
        return items
            .map { it to maxOf(scoreItem(query, it), aliasScore(query, alias(it))) }
            .filter { it.second > 0 }
            .sortedWith(
                compareByDescending<Pair<T, Int>> { it.second }
                    .thenByDescending { usage(it.first) }
                    .thenBy { it.first.label.lowercase() }
            )
            .take(limit)
            .map { it.first }
    }

    private fun aliasScore(query: SearchKey, alias: SearchKey?): Int = when {
        alias == null || alias.text.isEmpty() -> 0
        alias.text == query.text -> ALIAS_EXACT
        alias.text.startsWith(query.text) -> PREFIX
        else -> 0
    }

    /** Most used items, for the empty-query screen. */
    fun <T> frequent(items: List<T>, usage: (T) -> Int, limit: Int = 8): List<T> =
        items.filter { usage(it) > 0 }.sortedByDescending(usage).take(limit)
}
