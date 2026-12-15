package com.uniphora.gradescoop.domain.model

/**
 * Year of study:
 * - Dropdown / chips: Year 1–6
 * - "More" → Year 7+ via a custom number field (exact year, not “6+”)
 */
object YearOfStudy {
    const val MAX_CHIP = 6
    const val CUSTOM_MIN = 7
    const val CUSTOM_MAX = 99

    /** Years shown as chips / listed options (before More). */
    val chipYears: List<Int> = (1..MAX_CHIP).toList()

    fun label(year: Int): String = normalize(year).toString()

    fun chipLabel(year: Int): String = "Y${normalize(year)}"

    fun displayName(year: Int): String = "Year ${label(year)}"

    fun normalize(year: Int): Int = year.coerceIn(1, CUSTOM_MAX)

    fun isChipYear(year: Int): Boolean = normalize(year) in 1..MAX_CHIP

    fun isCustomYear(year: Int): Boolean = normalize(year) >= CUSTOM_MIN
}
