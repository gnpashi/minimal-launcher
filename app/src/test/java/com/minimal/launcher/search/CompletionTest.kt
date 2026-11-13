package com.minimal.launcher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CompletionTest {
    @Test fun suggestsFirstExtendingCandidate() {
        assertEquals("WhatsApp", Completion.suggest("wha", listOf("Waze", "WhatsApp", "WhatsApp Business")))
        assertEquals("חייג ", Completion.suggest("חי", listOf("Gmail", "חייג ")))
        assertEquals("חייג דני", Completion.suggest("חייג ד", listOf("חייג לדני", "חייג דני")))
    }

    @Test fun nothingToSuggest() {
        assertNull(Completion.suggest("", listOf("WhatsApp")))
        assertNull(Completion.suggest("whatsapp", listOf("WhatsApp")))
        assertNull(Completion.suggest("xyz", listOf("WhatsApp")))
    }

    @Test fun ghost() {
        assertEquals("tsApp", Completion.ghost("wha", "WhatsApp"))
        assertEquals("", Completion.ghost("wha", null))
        assertEquals("", Completion.ghost("whatsapp", "WhatsApp"))
    }
}
