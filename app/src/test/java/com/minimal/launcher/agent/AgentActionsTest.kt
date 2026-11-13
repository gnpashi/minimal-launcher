package com.minimal.launcher.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentActionsTest {
    private fun x(s: String) = AgentActions.extract(s)

    @Test fun actionsArrayWithReply() {
        assertEquals(
            listOf(AgentAction.Timer(1200, "לצאת"), AgentAction.OpenApp("WhatsApp")),
            x("""{"reply":"בסדר","actions":[{"type":"timer","minutes":20,"label":"לצאת"},{"type":"open_app","app":"WhatsApp"}]}"""),
        )
    }

    @Test fun singleActionObject() {
        assertEquals(listOf(AgentAction.Call("אמא")), x("""{"action":{"type":"call","contact":"אמא"}}"""))
    }

    @Test fun flatActionString() {
        assertEquals(listOf(AgentAction.Navigate("תל אביב")), x("""{"action":"navigate","destination":"תל אביב"}"""))
    }

    @Test fun timerForms() {
        assertEquals(listOf(AgentAction.Timer(90, null)), x("""{"action":{"type":"timer","seconds":90}}"""))
        assertEquals(listOf(AgentAction.Timer(300, null)), x("""{"action":{"type":"timer","duration":"5m"}}"""))
        assertTrue(x("""{"action":{"type":"timer","seconds":0}}""").isEmpty())
    }

    @Test fun alarmForms() {
        assertEquals(listOf(AgentAction.Alarm(7, 30, null)), x("""{"action":{"type":"alarm","time":"7:30"}}"""))
        assertEquals(listOf(AgentAction.Alarm(6, 0, "גן")), x("""{"action":{"type":"alarm","hour":6,"label":"גן"}}"""))
        assertTrue(x("""{"action":{"type":"alarm","hour":30}}""").isEmpty())
    }

    @Test fun others() {
        assertEquals(listOf(AgentAction.Sms("0521234567", "מאחר 10 דק")), x("""{"action":{"type":"sms","number":"0521234567","text":"מאחר 10 דק"}}"""))
        assertEquals(listOf(AgentAction.OpenUrl("https://ynet.co.il")), x("""{"action":{"type":"open_url","url":"https://ynet.co.il"}}"""))
        assertEquals(listOf(AgentAction.Search("מזג אוויר")), x("""{"action":{"type":"search","query":"מזג אוויר"}}"""))
    }

    @Test fun whatsapp() {
        assertEquals(
            listOf(AgentAction.WhatsApp("דני", "מאחר 5 דק")),
            x("""{"action":{"type":"whatsapp","contact":"דני","text":"מאחר 5 דק"}}"""),
        )
    }

    @Test fun systemActions() {
        assertEquals(listOf(AgentAction.System("lock_screen")), x("""{"action":{"type":"lock_screen"}}"""))
        assertEquals(listOf(AgentAction.System("lock_screen")), x("""{"action":"lock"}"""))
        assertEquals(listOf(AgentAction.System("notifications")), x("""{"actions":[{"type":"notifications"}]}"""))
        assertTrue("previous_app" in AgentActions.supported)
    }

    @Test fun ignoresNonActions() {
        assertTrue(x("plain text").isEmpty())
        assertTrue(x("""{"delta":{"text":"hi"}}""").isEmpty())
        assertTrue(x("""{"type":"content_block_delta","delta":{"type":"text_delta","text":"x"}}""").isEmpty())
        assertTrue(x("""{"action":{"type":"self_destruct"}}""").isEmpty())
        assertTrue(x("{broken").isEmpty())
    }

    @Test fun replyTextStillExtracted() {
        assertEquals("בסדר", AgentResponseParser.extractText("""{"reply":"בסדר","actions":[{"type":"timer","minutes":20}]}"""))
    }
}
