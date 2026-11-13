package com.minimal.launcher.query

/** What the text in the search bar means. */
sealed interface Query {
    data object Empty : Query
    data object Settings : Query
    /** List of hidden items, to un-hide them. */
    data object Hidden : Query
    data class Apps(val text: String) : Query
    data class Timer(val seconds: Int) : Query
    data class Agent(val prompt: String) : Query
    data class Action(val command: Command) : Query
}

object QueryParser {
    /** Text starting with this goes to the cloud agent. */
    const val AGENT_PREFIX = '.'

    private val settingsCommands = setOf(":settings", ":s", ":הגדרות")
    private val hiddenCommands = setOf(":hidden", ":מוסתרות", ":מוסתרים")

    fun parse(raw: String): Query {
        val input = raw.trim()
        if (input.isEmpty()) return Query.Empty
        if (input[0] == AGENT_PREFIX) return Query.Agent(input.drop(1).trim())
        if (input.lowercase() in settingsCommands) return Query.Settings
        if (input.lowercase() in hiddenCommands) return Query.Hidden
        CommandParser.parse(input)?.let { return Query.Action(it) }
        TimerParser.parse(input)?.let { return Query.Timer(it) }
        return Query.Apps(input)
    }
}
