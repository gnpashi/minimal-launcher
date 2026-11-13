package com.minimal.launcher.query

/** Just enough phone-number handling for wa.me links (digits only, with country code). */
object PhoneNumbers {
    private val callingCodes = mapOf(
        "il" to "972", "us" to "1", "ca" to "1", "gb" to "44", "de" to "49", "fr" to "33", "es" to "34",
        "it" to "39", "nl" to "31", "be" to "32", "ch" to "41", "at" to "43", "se" to "46", "pl" to "48",
        "ru" to "7", "ua" to "380", "tr" to "90", "ae" to "971", "in" to "91", "br" to "55", "ar" to "54",
        "mx" to "52", "au" to "61", "za" to "27", "jp" to "81", "cn" to "86",
    )

    /** "il" → "972". */
    fun callingCode(countryIso: String?): String? = countryIso?.lowercase()?.let(callingCodes::get)

    /** "052-123-4567" + "972" → "972521234567"; "+1 (212) 555-1234" → "12125551234". Null if too short. */
    fun toInternational(raw: String, defaultCallingCode: String?): String? {
        val trimmed = raw.trim()
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length < 7) return null
        return when {
            trimmed.startsWith("+") -> digits
            digits.startsWith("00") -> digits.drop(2)
            digits.startsWith("0") && defaultCallingCode != null -> defaultCallingCode + digits.drop(1)
            defaultCallingCode == "1" && digits.length == 10 -> "1$digits"
            else -> digits
        }
    }
}
