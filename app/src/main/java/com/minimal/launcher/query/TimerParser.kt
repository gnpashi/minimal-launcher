package com.minimal.launcher.query

import kotlin.math.roundToInt

/**
 * Turns timer-like text into seconds, or null if it isn't one.
 *
 * Without a prefix:  5m · 90s · 1h30m · 1.5h · 1:30 (m:ss) · 1:00:00 · 5 דקות · 10 ד
 * With a prefix:     timer 10 / טיימר 10 (bare number = minutes) · טיימר דקה · טיימר ל-5 דקות
 */
object TimerParser {
    const val MAX_SECONDS = 24 * 3600

    private val prefix = Regex("""^(?:timer|טיימר)(?:\s+|$)(?:ל-?\s*)?""")
    private val clock = Regex("""^(\d{1,2}):(\d{2})(?::(\d{2}))?$""")
    private val number = Regex("""^\d+(?:[.,]\d+)?$""")
    private val component = Regex("""(\d+(?:[.,]\d+)?)?\s*([a-zא-ת]+'?)""")

    private val units: Map<String, Int> = buildMap {
        listOf("h", "hr", "hrs", "hour", "hours", "ש", "ש'", "שע", "שעה", "שעות").forEach { put(it, 3600) }
        listOf("m", "min", "mins", "minute", "minutes", "ד", "ד'", "דק", "דק'", "דקה", "דקות").forEach { put(it, 60) }
        listOf("s", "sec", "secs", "second", "seconds", "שנ", "שנ'", "שניה", "שנייה", "שניות").forEach { put(it, 1) }
    }

    fun parse(input: String): Int? {
        var body = input.trim().lowercase()
        val prefixMatch = prefix.find(body)
        val hasPrefix = prefixMatch != null
        if (prefixMatch != null) body = body.substring(prefixMatch.range.last + 1).trim()
        if (body.isEmpty()) return null

        val seconds = clock.matchEntire(body)?.let { m ->
            val (a, b, c) = m.destructured
            if (c.isEmpty()) a.toInt() * 60 + b.toInt() else a.toInt() * 3600 + b.toInt() * 60 + c.toInt()
        } ?: if (number.matches(body)) {
            // A bare number only counts as a timer after an explicit "timer" prefix.
            if (hasPrefix) (body.toDecimal() * 60).roundToInt() else null
        } else {
            parseComponents(body, allowBareUnit = hasPrefix)
        }

        return seconds?.takeIf { it in 1..MAX_SECONDS }
    }

    private fun parseComponents(body: String, allowBareUnit: Boolean): Int? {
        var pos = 0
        var total = 0.0
        var count = 0
        while (true) {
            pos = skipSeparators(body, pos)
            if (pos >= body.length) break
            val m = component.find(body, pos)?.takeIf { it.range.first == pos } ?: return null
            val amount = m.groupValues[1]
            val unit = units[m.groupValues[2]] ?: return null
            if (amount.isEmpty() && !allowBareUnit) return null
            total += (if (amount.isEmpty()) 1.0 else amount.toDecimal()) * unit
            count++
            pos = m.range.last + 1
        }
        return if (count == 0) null else total.roundToInt()
    }

    private fun skipSeparators(s: String, start: Int): Int {
        var i = start
        while (i < s.length) {
            val c = s[i]
            i = when {
                c.isWhitespace() || c == ',' || c == '-' -> i + 1
                // Hebrew "and" glued to a number: "שעה ו-10 דקות", "שעה ו10 דקות"
                c == 'ו' && i + 1 < s.length && (s[i + 1].isDigit() || s[i + 1] == '-') -> i + 1
                s.startsWith("and ", i) -> i + 4
                else -> return i
            }
        }
        return i
    }

    private fun String.toDecimal(): Double = replace(',', '.').toDouble()

    /** Human readable Hebrew duration, e.g. "שעה ו-30 דקות". */
    fun describe(totalSeconds: Int): String {
        val h = totalSeconds / 3600
        val m = totalSeconds % 3600 / 60
        val s = totalSeconds % 60
        val parts = buildList {
            if (h > 0) add(if (h == 1) "שעה" else "$h שעות")
            if (m > 0) add(if (m == 1) "דקה" else "$m דקות")
            if (s > 0) add(if (s == 1) "שנייה" else "$s שניות")
        }
        return when (parts.size) {
            0 -> "0 שניות"
            1 -> parts[0]
            else -> parts.dropLast(1).joinToString(", ") + " ו-" + parts.last()
        }
    }
}
