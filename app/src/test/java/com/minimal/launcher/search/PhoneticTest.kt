package com.minimal.launcher.search

import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneticTest {
    private fun key(s: String) = Phonetic.key(Matcher.normalize(s))

    private fun same(english: String, vararg hebrew: String) {
        hebrew.forEach { assertEquals("$english vs $it", key(english), key(it)) }
    }

    @Test fun hebrewAndEnglishSpellingsMeet() {
        same("WhatsApp", "ווטסאפ", "וואטסאפ", "ווטסאפ")
        same("YouTube", "יוטיוב")
        same("Instagram", "אינסטגרם")
        same("Spotify", "ספוטיפיי")
        same("Facebook", "פייסבוק")
        same("Netflix", "נטפליקס")
        same("Waze", "ווייז")
        same("Telegram", "טלגרם")
        same("Gmail", "ג'ימייל")
        same("Google", "גוגל")
        same("Chrome", "כרום")
        same("TikTok", "טיקטוק")
        same("Moovit", "מוביט")
        same("Excel", "אקסל")
        same("Zoom", "זום")
        same("Wolt", "וולט")
        same("Uber", "אובר")
        same("Shazam", "שאזאם")
    }

    @Test fun keys() {
        assertEquals("tsp", key("WhatsApp"))
        assertEquals("tb", key("YouTube"))
        assertEquals("", key("aeiou"))
    }
}
