package com.uniphora.gradescoop.domain.model

/**
 * Academic year as `YYYY-YY`, where YY is the last two digits of (YYYY + 1).
 * Example: 2025-26.
 */
object AcademicYear {
    private val validPattern = Regex("""^(\d{4})-(\d{2})$""")

    fun isValid(value: String): Boolean {
        val m = validPattern.matchEntire(value.trim()) ?: return false
        val start = m.groupValues[1].toIntOrNull() ?: return false
        val endTwo = m.groupValues[2].toIntOrNull() ?: return false
        if (start !in 1900..2100) return false
        return endTwo == (start + 1) % 100
    }

    fun normalizeOrNull(raw: String): String? {
        val trimmed = raw.trim()
        if (isValid(trimmed)) return trimmed
        // Allow typing "2025" / "2025-" / "2025-2" while editing — not normalized yet.
        return null
    }

    /**
     * Filters free typing toward `YYYY-YY`:
     * digits only; inserts `-` after the 4th digit; caps at 7 chars.
     */
    fun filterInput(raw: String): String {
        val digits = raw.filter { it.isDigit() }.take(6)
        if (digits.length <= 4) return digits
        return digits.substring(0, 4) + "-" + digits.substring(4)
    }

    fun format(startYear: Int): String =
        "$startYear-${"%02d".format((startYear + 1) % 100)}"
}
