package com.minimal.launcher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MatcherTest {
    private class Item(override val label: String, pkg: String? = null, val uses: Int = 0, aliases: List<String> = emptyList()) : Searchable {
        override val id = label
        override val keys = (listOf(label) + aliases).map(::SearchKey)
        override val secondaryKeys = listOfNotNull(pkg).map(::SearchKey)
    }

    private val items = listOf(
        Item("Google Maps", "com.google.android.apps.maps"),
        Item("Gmail", "com.google.android.gm"),
        Item("WhatsApp", "com.whatsapp", uses = 3),
        Item("Waze", "com.waze", uses = 10),
        Item("Calendar", "com.google.android.calendar"),
        Item("Calculator", "com.google.android.calculator", uses = 1),
        Item("וואטסאפ עסקים", "com.whatsapp.w4b"),
        Item("יוטיוב", "com.google.android.youtube"),
        Item("Café", "com.example.cafe"),
        Item("Telegram", "org.telegram.messenger"),
        Item("פנס", aliases = listOf("flashlight", "torch")),
    )

    private fun rank(q: String) = Matcher.rank(q, items, { it.uses }).map { it.label }

    @Test fun prefixBeatsInitials() {
        assertEquals(listOf("Gmail", "Google Maps"), rank("gm").take(2))
        assertEquals("Google Maps", rank("google").first())
    }

    @Test fun usageBreaksTies() {
        assertEquals(listOf("Waze", "WhatsApp"), rank("w").take(2))
        assertEquals("Calculator", rank("cal").first())
    }

    @Test fun subsequence() {
        assertEquals("Google Maps", rank("gmaps").first())
    }

    @Test fun hebrewQueryFindsEnglishLabel() {
        assertEquals("WhatsApp", rank("ווטסאפ").first())
        // "וואטסאפ עסקים" starts with the exact text, so it may come first; WhatsApp must be right behind.
        assertTrue("WhatsApp" in rank("וואטסאפ").take(2))
        assertTrue("WhatsApp" in rank("ווטס"))
        assertEquals("Telegram", rank("טלגרם").first())
    }

    @Test fun englishQueryFindsHebrewLabel() {
        assertEquals("יוטיוב", rank("youtube").first())
        assertTrue("וואטסאפ עסקים" in rank("whatsapp"))
        // Exact English label still wins over the Hebrew one.
        assertEquals("WhatsApp", rank("whatsapp").first())
    }

    @Test fun aliases() {
        assertEquals("פנס", rank("flashlight").first())
        assertEquals("פנס", rank("torch").first())
    }

    @Test fun hebrewOnLabel() {
        assertEquals("וואטסאפ עסקים", rank("עסקים").first())
        assertTrue("וואטסאפ עסקים" in rank("w4b"))
    }

    @Test fun accentsIgnored() {
        assertEquals("Café", rank("cafe").first())
    }

    @Test fun noMatch() {
        assertTrue(rank("zzzz").isEmpty())
        assertTrue(rank("").isEmpty())
        // Short Latin queries don't trigger phonetic noise.
        assertTrue(rank("eat").none { it == "Telegram" })
    }

    @Test fun aliasWins() {
        val alias = mapOf("Telegram" to SearchKey("w"))
        val ranked = Matcher.rank("w", items, { it.uses }) { alias[it.id] }.map { it.label }
        assertEquals("Telegram", ranked.first())
        // Alias prefix counts like a name prefix.
        val prefix = mapOf("Calendar" to SearchKey("yoman"))
        assertTrue("Calendar" in Matcher.rank("yo", items, { it.uses }) { prefix[it.id] }.map { it.label })
    }

    @Test fun frequent() {
        assertEquals(listOf("Waze", "WhatsApp", "Calculator"), Matcher.frequent(items, { it.uses }).map { it.label })
    }
}
