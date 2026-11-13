package com.minimal.launcher.query

/** Typed actions that turn into Android intents. */
sealed interface Command {
    /** [target] is a phone number or (part of) a contact name. */
    data class Call(val target: String) : Command
    data class Sms(val target: String) : Command
    data class WhatsApp(val target: String) : Command
    data class Navigate(val place: String) : Command
    data class WebSearch(val text: String) : Command
    data class Alarm(val hour: Int, val minute: Int) : Command
    data class OpenUrl(val url: String) : Command
}

/**
 *  call 0521234567 · חייג לדני · התקשר אמא · 0521234567 (bare number)
 *  sms דני · הודעה לאמא
 *  wa דני · וואטסאפ אמא · wa 0521234567
 *  nav תל אביב · נווט לעבודה
 *  g מזג אוויר · חפש מתכון
 *  alarm 7:30 · השכמה 6 · שעון מעורר ב-7:15
 *  ynet.co.il · https://…
 */
object CommandParser {
    private val callVerbs = listOf("call", "dial", "חייג", "התקשר", "תתקשר", "צלצל")
    private val smsVerbs = listOf("sms", "סמס", "הודעה", "שלח הודעה")
    private val whatsappVerbs = listOf("wa", "whatsapp", "וואטסאפ", "ווטסאפ", "ווצאפ", "וואצאפ", "ווטס")
    private val navVerbs = listOf("nav", "navigate", "נווט", "ניווט")
    private val searchVerbs = listOf("g", "search", "חפש", "חיפוש")
    private val alarmVerbs = listOf("alarm", "השכמה", "השכם", "שעון מעורר", "תעיר אותי")

    /** Every command word, for autocomplete. */
    val verbs: List<String> get() = callVerbs + smsVerbs + whatsappVerbs + navVerbs + searchVerbs + alarmVerbs

    private val phone = Regex("""^\+?[\d\s\-()]+$""")
    private val url = Regex("""^(https?://)?([\p{L}\d-]+\.)+[a-z]{2,}(/\S*)?$""", RegexOption.IGNORE_CASE)
    private val time = Regex("""^(\d{1,2})(?::(\d{2}))?$""")

    fun parse(raw: String): Command? {
        val input = raw.trim()
        if (input.isEmpty()) return null
        if (isPhoneNumber(input)) return Command.Call(input)
        if (url.matches(input)) return Command.OpenUrl(input)
        afterVerb(input, callVerbs)?.let { return Command.Call(it) }
        afterVerb(input, smsVerbs)?.let { return Command.Sms(it) }
        afterVerb(input, whatsappVerbs)?.let { return Command.WhatsApp(it) }
        afterVerb(input, navVerbs)?.let { return Command.Navigate(stripHebrewPrefix(it, 'ל')) }
        afterVerb(input, searchVerbs)?.let { return Command.WebSearch(it) }
        afterVerb(input, alarmVerbs)?.let { rest -> parseTime(stripHebrewPrefix(rest, 'ב'))?.let { return it } }
        return null
    }

    fun isPhoneNumber(s: String): Boolean = phone.matches(s.trim()) && s.count { it.isDigit() } >= 7

    /** "לדני" → "דני", "ל-דני" → "דני". */
    fun stripHebrewPrefix(s: String, prefix: Char): String {
        if (s.length < 2 || s[0] != prefix) return s
        return s.substring(1).removePrefix("-").trim().ifEmpty { s }
    }

    /** Text after "<verb> ", or null. Longest verb wins. */
    private fun afterVerb(input: String, verbs: List<String>): String? {
        val lower = input.lowercase()
        for (verb in verbs.sortedByDescending { it.length }) {
            if (lower.startsWith("$verb ")) return input.substring(verb.length + 1).trim().ifEmpty { null }
        }
        return null
    }

    private fun parseTime(s: String): Command.Alarm? {
        val m = time.matchEntire(s.trim()) ?: return null
        val hour = m.groupValues[1].toInt()
        val minute = m.groupValues[2].ifEmpty { "0" }.toInt()
        if (hour > 23 || minute > 59) return null
        return Command.Alarm(hour, minute)
    }
}
