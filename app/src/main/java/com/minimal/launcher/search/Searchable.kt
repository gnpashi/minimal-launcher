package com.minimal.launcher.search

/** A piece of text prepared for matching: normalized form + phonetic keys. */
class SearchKey(raw: String) {
    val text: String = Matcher.normalize(raw)
    val phonetic: String = Phonetic.key(text)
    val wordPhonetics: List<String> = text.split(' ').map(Phonetic::key).filter { it.isNotEmpty() }
    val isHebrew: Boolean = Phonetic.hasHebrew(text)
}

/** Anything the search bar can find: apps, shortcuts, system actions, contacts. */
interface Searchable {
    /** Stable id; also the key for usage counts. */
    val id: String
    val label: String
    /** Full-strength match terms (label, aliases). */
    val keys: List<SearchKey>
    /** Weaker match terms (e.g. package name). */
    val secondaryKeys: List<SearchKey> get() = emptyList()
}
