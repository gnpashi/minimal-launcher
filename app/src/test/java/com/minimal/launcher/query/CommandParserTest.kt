package com.minimal.launcher.query

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommandParserTest {
    private fun p(s: String) = CommandParser.parse(s)

    @Test fun call() {
        assertEquals(Command.Call("דני"), p("חייג דני"))
        assertEquals(Command.Call("לדני"), p("התקשר לדני"))
        assertEquals(Command.Call("mom"), p("call mom"))
        assertEquals(Command.Call("052-123-4567"), p("052-123-4567"))
        assertEquals(Command.Call("+972 52 123 4567"), p("+972 52 123 4567"))
    }

    @Test fun sms() {
        assertEquals(Command.Sms("אמא"), p("הודעה אמא"))
        assertEquals(Command.Sms("לאמא"), p("שלח הודעה לאמא"))
        assertEquals(Command.Sms("dan"), p("sms dan"))
    }

    @Test fun whatsapp() {
        assertEquals(Command.WhatsApp("דני"), p("wa דני"))
        assertEquals(Command.WhatsApp("אמא"), p("וואטסאפ אמא"))
        assertEquals(Command.WhatsApp("0521234567"), p("whatsapp 0521234567"))
        assertNull(p("whatsapp"))
        assertNull(p("wa"))
    }

    @Test fun navigate() {
        assertEquals(Command.Navigate("תל אביב"), p("נווט לתל אביב"))
        assertEquals(Command.Navigate("תל אביב"), p("נווט ל-תל אביב"))
        assertEquals(Command.Navigate("home"), p("nav home"))
    }

    @Test fun search() {
        assertEquals(Command.WebSearch("weather"), p("g weather"))
        assertEquals(Command.WebSearch("מתכון לעוגה"), p("חפש מתכון לעוגה"))
    }

    @Test fun alarm() {
        assertEquals(Command.Alarm(7, 30), p("alarm 7:30"))
        assertEquals(Command.Alarm(6, 0), p("השכמה 6"))
        assertEquals(Command.Alarm(7, 15), p("שעון מעורר ב-7:15"))
        assertEquals(Command.Alarm(19, 0), p("תעיר אותי ב19:00"))
        assertNull(p("alarm 25:00"))
    }

    @Test fun url() {
        assertEquals(Command.OpenUrl("ynet.co.il"), p("ynet.co.il"))
        assertEquals(Command.OpenUrl("https://example.com/a?b=c"), p("https://example.com/a?b=c"))
    }

    @Test fun notCommands() {
        assertNull(p("whatsapp"))
        assertNull(p("call"))
        assertNull(p("חייג"))
        assertNull(p("2048"))
        assertNull(p("1.5h"))
        assertNull(p("5m"))
        assertNull(p("gmail"))
        assertNull(p("google maps"))
    }

    @Test fun stripHebrewPrefix() {
        assertEquals("דני", CommandParser.stripHebrewPrefix("לדני", 'ל'))
        assertEquals("דני", CommandParser.stripHebrewPrefix("ל-דני", 'ל'))
        assertEquals("דני", CommandParser.stripHebrewPrefix("דני", 'ל'))
        assertEquals("ל", CommandParser.stripHebrewPrefix("ל", 'ל'))
    }
}
