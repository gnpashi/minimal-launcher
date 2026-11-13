package com.minimal.launcher.query

/** What the text in the search bar means. */
sealed interface Query {
    data object Empty : Query
    data object Settings : Query
    data class Apps(val text: String) : Query
    data class Timer(val seconds: Int) : Query
    data class Agent(val prompt: String) : Query
    data class Action(val command: Command) : Query
}

object QueryParser {
    private val settingsCommands = setOf(":settings", ":s", ":הגדרות")

    fun parse(raw: String): Query {
        val input = raw.trim()
        if (input.isEmpty()) return Query.Empty
        if (input.startsWith("?")) return Query.Agent(input.drop(1).trim())
        if (input.lowercase() in settingsCommands) return Query.Settings
        CommandParser.parse(input)?.let { return Query.Action(it) }
        TimerParser.parse(input)?.let { return Query.Timer(it) }
        return Query.Apps(input)
    }
}
