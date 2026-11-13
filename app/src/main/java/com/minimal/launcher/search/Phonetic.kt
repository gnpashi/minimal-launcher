package com.minimal.launcher.search

/**
 * Script-independent consonant skeleton, so Hebrew and English spellings of the same
 * name meet: "WhatsApp" / "ווטסאפ" / "וואטסאפ" → "tsp", "YouTube" / "יוטיוב" → "tb".
 *
 * Vowels and Hebrew vowel letters (א ה ו י ע) are dropped, sound-alike consonants share
 * a code (b/v/ב, f/p/פ, k/q/c/ck/ch/כ/ק/ח, s/ש/ס …), and repeats collapse.
 * Input must already be normalized (lowercase, no diacritics).
 */
object Phonetic {
    fun key(text: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            val next = text.getOrNull(i + 1)
            var skip = 0
            val code = when (c) {
                // Hebrew
                'א', 'ע', 'ה', 'ו', 'י' -> ""
                'ב' -> "b"
                'ג' -> "g"
                'ד' -> "d"
                'ז' -> "z"
                'ח', 'כ', 'ך', 'ק' -> "k"
                'ט', 'ת' -> "t"
                'ל' -> "l"
                'מ', 'ם' -> "m"
                'נ', 'ן' -> "n"
                'ס', 'ש' -> "s"
                'פ', 'ף' -> "p"
                'צ', 'ץ' -> "ts"
                'ר' -> "r"
                // Latin
                'a', 'e', 'i', 'o', 'u', 'y', 'w', 'h' -> ""
                'b', 'v' -> "b"
                'f' -> "p"
                'p' -> { if (next == 'h') skip = 1; "p" }
                'c' -> when (next) {
                    'h' -> { skip = 1; "k" }
                    'e', 'i', 'y' -> "s"
                    else -> "k"
                }
                'k', 'q' -> "k"
                'x' -> "ks"
                'g', 'j' -> "g"
                's' -> { if (next == 'h') skip = 1; "s" }
                't' -> { if (next == 'h') skip = 1; "t" }
                'd', 'l', 'm', 'n', 'r', 'z' -> c.toString()
                else -> if (c.isDigit()) c.toString() else ""
            }
            for (ch in code) if (out.isEmpty() || out.last() != ch) out.append(ch)
            i += 1 + skip
        }
        return out.toString()
    }

    fun hasHebrew(text: String): Boolean = text.any { it in 'א'..'ת' }
}
