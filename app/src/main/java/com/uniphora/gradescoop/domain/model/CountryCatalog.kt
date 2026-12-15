package com.uniphora.gradescoop.domain.model

import java.util.Locale

data class Country(
    val code: String,
    val name: String,
    val flag: String
)

object CountryCatalog {
    /** ISO 3166-1 alpha-2 countries with display names + flag emoji. */
    val all: List<Country> by lazy {
        Locale.getISOCountries()
            .map { code ->
                val locale = Locale("", code)
                Country(
                    code = code,
                    name = locale.getDisplayCountry(Locale.ENGLISH).ifBlank { code },
                    flag = flagEmoji(code)
                )
            }
            .filter { it.name.isNotBlank() }
            .sortedBy { it.name.lowercase(Locale.ENGLISH) }
    }

    private val popularCodes = listOf(
        "HK", "CN", "TW", "JP", "KR", "SG", "GB", "US", "CA", "AU",
        "NZ", "DE", "FR", "NL", "CH", "SE", "IE", "IT", "ES", "MY", "TH", "IN"
    )

    val popular: List<Country>
        get() = popularCodes.mapNotNull { find(it) }

    fun find(code: String?): Country? =
        code?.let { c -> all.find { it.code.equals(c, ignoreCase = true) } }

    fun label(code: String?): String {
        val country = find(code) ?: return code.orEmpty()
        return "${country.flag} ${country.name}"
    }

    fun flag(code: String?): String = find(code)?.flag.orEmpty()

    fun search(query: String): List<Country> {
        val q = query.trim()
        if (q.isEmpty()) return all
        return all.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.code.contains(q, ignoreCase = true)
        }
    }

    private fun flagEmoji(countryCode: String): String {
        if (countryCode.length != 2) return ""
        val upper = countryCode.uppercase(Locale.US)
        val first = Character.codePointAt(upper, 0) - 'A'.code + 0x1F1E6
        val second = Character.codePointAt(upper, 1) - 'A'.code + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }
}
