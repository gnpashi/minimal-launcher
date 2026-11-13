package com.minimal.launcher.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AgentResponseParserTest {
    private fun t(s: String) = AgentResponseParser.extractText(s)

    @Test fun plainText() {
        assertEquals("hello", t("hello"))
        assertEquals(" world", t(" world"))
    }

    @Test fun simpleJson() {
        assertEquals("hi", t("""{"reply":"hi"}"""))
        assertEquals("hi", t("""{"response":"hi","conversation_id":"c1"}"""))
        assertEquals("hi", t("""{"output":"hi"}"""))
        assertEquals("hi", t("\"hi\""))
    }

    @Test fun streamingChunks() {
        assertEquals("He", t("""{"delta":"He"}"""))
        assertEquals("llo", t("""{"type":"content_block_delta","delta":{"type":"text_delta","text":"llo"}}"""))
        assertEquals("x", t("""{"choices":[{"delta":{"content":"x"}}]}"""))
        assertEquals("ab", t("""{"content":[{"type":"text","text":"a"},{"type":"text","text":"b"}]}"""))
    }

    @Test fun metadataHasNoText() {
        assertNull(t("""{"type":"ping"}"""))
        assertNull(t("""{"type":"message_start","message":{"id":"m","content":[]}}"""))
        assertNull(t(""))
    }

    @Test fun invalidJsonIsText() {
        assertEquals("{not json", t("{not json"))
    }

    @Test fun conversationId() {
        assertEquals("c1", AgentResponseParser.extractConversationId("""{"conversation_id":"c1"}"""))
        assertEquals("s9", AgentResponseParser.extractConversationId("""{"session_id":"s9","text":"x"}"""))
        assertNull(AgentResponseParser.extractConversationId("plain"))
        assertNull(AgentResponseParser.extractConversationId("""{"text":"x"}"""))
    }
}
