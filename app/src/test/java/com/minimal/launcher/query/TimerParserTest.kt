package com.minimal.launcher.query

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimerParserTest {
    private fun p(s: String) = TimerParser.parse(s)

    @Test fun englishUnits() {
        assertEquals(300, p("5m"))
        assertEquals(90, p("90s"))
        assertEquals(5400, p("1h30m"))
        assertEquals(5400, p("1h 30m"))
        assertEquals(5400, p("1.5h"))
        assertEquals(600, p("10 min"))
        assertEquals(120, p("2 minutes"))
        assertEquals(3900, p("1 hour and 5 minutes"))
    }

    @Test fun hebrewUnits() {
        assertEquals(600, p("10 דקות"))
        assertEquals(600, p("10 ד"))
        assertEquals(30, p("30 שניות"))
        assertEquals(7200, p("2 שעות"))
        assertEquals(4200, p("1 שעה ו-10 דקות"))
        assertEquals(4200, p("1 שעה ו10 דקות"))
    }

    @Test fun clock() {
        assertEquals(90, p("1:30"))
        assertEquals(3600, p("1:00:00"))
    }

    @Test fun prefix() {
        assertEquals(600, p("טיימר 10"))
        assertEquals(600, p("timer 10"))
        assertEquals(60, p("טיימר דקה"))
        assertEquals(3600, p("טיימר שעה"))
        assertEquals(300, p("טיימר ל-5 דקות"))
        assertEquals(300, p("טיימר ל5 דקות"))
        assertEquals(300, p("Timer 5m"))
    }

    @Test fun notTimers() {
        assertNull(p("5"))
        assertNull(p("2048"))
        assertNull(p("m"))
        assertNull(p("דקה"))
        assertNull(p("whatsapp"))
        assertNull(p("8 ball"))
        assertNull(p("timer"))
        assertNull(p("טיימר"))
        assertNull(p("0m"))
        assertNull(p("25h"))
        assertNull(p("timers"))
    }

    @Test fun describe() {
        assertEquals("5 דקות", TimerParser.describe(300))
        assertEquals("דקה", TimerParser.describe(60))
        assertEquals("שעה ו-30 דקות", TimerParser.describe(5400))
        assertEquals("2 שעות, דקה ו-5 שניות", TimerParser.describe(7265))
    }
}
