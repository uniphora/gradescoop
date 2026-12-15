package com.uniphora.gradescoop.ui.util

/**
 * Shared filters for numeric OutlinedTextFields (scores, %, credits, years).
 */
object NumericInputs {
    /** Integer digits only, optional max length. */
    fun digits(raw: String, maxLen: Int = 8): String =
        raw.filter { it.isDigit() }.take(maxLen)

    /**
     * Decimal with at most one `.`, optional max integer/fraction digits.
     * Allows empty and trailing `.` while typing.
     */
    fun decimal(
        raw: String,
        maxIntegerDigits: Int = 6,
        maxFractionDigits: Int = 2
    ): String {
        val cleaned = buildString {
            var dot = false
            var intDigits = 0
            var fracDigits = 0
            for (c in raw) {
                when {
                    c.isDigit() -> {
                        if (!dot) {
                            if (intDigits < maxIntegerDigits) {
                                append(c)
                                intDigits++
                            }
                        } else if (fracDigits < maxFractionDigits) {
                            append(c)
                            fracDigits++
                        }
                    }
                    c == '.' && !dot -> {
                        append('.')
                        dot = true
                    }
                }
            }
        }
        return cleaned
    }

    fun toDoubleOrNull(raw: String): Double? =
        raw.trim().takeIf { it.isNotEmpty() && it != "." }?.toDoubleOrNull()

    fun toIntOrNull(raw: String): Int? =
        raw.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
}
