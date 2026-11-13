package com.minimal.launcher.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppMatcherTest {
    private data class App(val label: String, val pkg: String, val uses: Int = 0)

    private val apps = listOf(
        App("Google Maps", "com.google.android.apps.maps"),
        App("Gmail", "com.google.android.gm"),
        App("WhatsApp", "com.whatsapp", uses = 3),
        App("Waze", "com.waze", uses = 10),
        App("Calendar", "com.google.android.calendar"),
        App("Calculator", "com.google.android.calculator", uses = 1),
        App("וואטסאפ עסקים", "com.whatsapp.w4b"),
        App("Café", "com.example.cafe"),
    )

    private fun rank(q: String) = AppMatcher.rank(
        q, apps,
        primary = { AppMatcher.normalize(it.label) },
        secondary = { AppMatcher.normalize(it.pkg) },
        usage = { it.uses },
    ).map { it.label }

    @Test fun prefixBeatsInitials() {
        // "gmail" starts with "gm"; "Google Maps" only matches by initials.
        assertEquals(listOf("Gmail", "Google Maps"), rank("gm").take(2))
        assertEquals("Google Maps", rank("google").first())
    }

    @Test fun usageBreaksTies() {
        // Both start with "w"; Waze is used more.
        assertEquals(listOf("Waze", "WhatsApp"), rank("w").take(2))
        // Both start with "cal"; Calculator has been used.
        assertEquals("Calculator", rank("cal").first())
    }

    @Test fun subsequence() {
        assertEquals("Google Maps", rank("gmaps").first())
    }

    @Test fun hebrewAndPackageName() {
        assertEquals("וואטסאפ עסקים", rank("ווא").first())
        assertEquals("וואטסאפ עסקים", rank("עסקים").first())
        // English typing finds an app whose label is Hebrew, via its package name.
        assertTrue("וואטסאפ עסקים" in rank("w4b"))
    }

    @Test fun accentsIgnored() {
        assertEquals("Café", rank("cafe").first())
    }

    @Test fun noMatch() {
        assertTrue(rank("zzz").isEmpty())
        assertTrue(rank("").isEmpty())
    }

    @Test fun frequent() {
        assertEquals(
            listOf("Waze", "WhatsApp", "Calculator"),
            AppMatcher.frequent(apps, { it.uses }).map { it.label },
        )
    }
}
