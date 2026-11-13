package com.minimal.launcher.query

import org.junit.Assert.assertEquals
import org.junit.Test

class QueryParserTest {
    @Test fun empty() {
        assertEquals(Query.Empty, QueryParser.parse(""))
        assertEquals(Query.Empty, QueryParser.parse("   "))
    }

    @Test fun agent() {
        assertEquals(Query.Agent("מה מזג האוויר"), QueryParser.parse("? מה מזג האוויר"))
        assertEquals(Query.Agent("hi"), QueryParser.parse("?hi"))
        assertEquals(Query.Agent(""), QueryParser.parse("?"))
        // A timer-looking question still goes to the agent.
        assertEquals(Query.Agent("5m"), QueryParser.parse("?5m"))
    }

    @Test fun settings() {
        assertEquals(Query.Settings, QueryParser.parse(":settings"))
        assertEquals(Query.Settings, QueryParser.parse(":הגדרות"))
    }

    @Test fun timer() {
        assertEquals(Query.Timer(300), QueryParser.parse("5m"))
        assertEquals(Query.Timer(600), QueryParser.parse("טיימר 10"))
    }

    @Test fun actions() {
        assertEquals(Query.Action(Command.Call("דני")), QueryParser.parse("חייג דני"))
        assertEquals(Query.Action(Command.Alarm(7, 0)), QueryParser.parse("alarm 7"))
        // "1:30" stays a timer; alarms need a verb.
        assertEquals(Query.Timer(90), QueryParser.parse("1:30"))
    }

    @Test fun apps() {
        assertEquals(Query.Apps("whatsapp"), QueryParser.parse("whatsapp"))
        assertEquals(Query.Apps("2048"), QueryParser.parse("2048"))
        assertEquals(Query.Apps("m"), QueryParser.parse("m"))
        assertEquals(Query.Apps("8 ball"), QueryParser.parse("8 ball"))
    }
}
