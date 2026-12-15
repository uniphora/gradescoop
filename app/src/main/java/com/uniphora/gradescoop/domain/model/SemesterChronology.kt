package com.uniphora.gradescoop.domain.model

import com.uniphora.gradescoop.domain.engine.GpaEngine

/**
 * Time-order helpers for semesters (Year × term), independent of creation order.
 *
 * Storage labels stay `Sem 1` / `Sem 2` / `Summer` for compatibility with advance logic.
 */
object SemesterChronology {
    const val TERM_SEM1 = "Sem 1"
    const val TERM_SEM2 = "Sem 2"
    const val TERM_SUMMER = "Summer"

    /** Canonical storage / plan labels in academic order within a year. */
    val termStorageLabels: List<String> = listOf(TERM_SEM1, TERM_SEM2, TERM_SUMMER)

    fun termIndex(label: String): Int = when {
        label.contains("Summer", ignoreCase = true) -> 2
        label.contains("2") -> 1
        label.contains("First", ignoreCase = true) -> 0
        label.contains("Second", ignoreCase = true) -> 1
        else -> 0
    }

    fun normalizeTermLabel(label: String): String = when (termIndex(label)) {
        2 -> TERM_SUMMER
        1 -> TERM_SEM2
        else -> TERM_SEM1
    }

    fun detectTermLabel(semester: Semester): String =
        GpaEngine.detectSemesterLabel(semester, semester.name)

    /** Sort key: year of study, then term within year, then academic year text, then id. */
    fun sortKey(semester: Semester): Triple<Int, Int, String> =
        Triple(
            YearOfStudy.normalize(semester.yearOfStudy),
            termIndex(detectTermLabel(semester)),
            semester.academicYear
        )

    fun chronIndex(yearOfStudy: Int, termLabel: String): Int =
        YearOfStudy.normalize(yearOfStudy) * 3 + termIndex(termLabel)

    fun comparator(): Comparator<Semester> =
        compareBy<Semester> { YearOfStudy.normalize(it.yearOfStudy) }
            .thenBy { termIndex(detectTermLabel(it)) }
            .thenBy { it.academicYear }
            .thenBy { it.id }

    fun formatName(yearOfStudy: Int, termLabel: String): String =
        "${YearOfStudy.displayName(yearOfStudy)} ${normalizeTermLabel(termLabel)}"

    fun slotKey(yearOfStudy: Int, termLabel: String): Pair<Int, String> =
        YearOfStudy.normalize(yearOfStudy) to normalizeTermLabel(termLabel)

    fun slotKey(semester: Semester): Pair<Int, String> =
        slotKey(semester.yearOfStudy, detectTermLabel(semester))

    /** True if another semester already owns this year + term. */
    fun isSlotTaken(
        semesters: List<Semester>,
        yearOfStudy: Int,
        termLabel: String,
        excludingId: Long? = null
    ): Boolean {
        val key = slotKey(yearOfStudy, termLabel)
        return semesters.any { s ->
            (excludingId == null || s.id != excludingId) && slotKey(s) == key
        }
    }

    fun takenTermsForYear(
        semesters: List<Semester>,
        yearOfStudy: Int,
        excludingId: Long? = null
    ): Set<String> {
        val year = YearOfStudy.normalize(yearOfStudy)
        return semesters.asSequence()
            .filter { excludingId == null || it.id != excludingId }
            .filter { YearOfStudy.normalize(it.yearOfStudy) == year }
            .map { normalizeTermLabel(detectTermLabel(it)) }
            .toSet()
    }

    /**
     * When year/term moves, nudge academic year across year boundaries
     * (after Summer, or after Sem 2 when skipping Summer).
     */
    fun academicYearAfterMove(
        fromYear: Int,
        fromTerm: String,
        fromAcademicYear: String,
        toYear: Int,
        toTerm: String
    ): String {
        val fromKey = chronIndex(fromYear, fromTerm)
        val toKey = chronIndex(toYear, toTerm)
        if (fromKey == toKey) return fromAcademicYear.ifBlank { GpaEngine.guessAcademicYear() }
        var ay = fromAcademicYear.ifBlank { GpaEngine.guessAcademicYear() }
        if (toKey > fromKey) {
            for (k in fromKey until toKey) {
                if (k % 3 == 2) ay = GpaEngine.bumpAcademicYear(ay)
            }
        } else {
            for (k in fromKey downTo toKey + 1) {
                if ((k - 1) % 3 == 2) ay = unbumpAcademicYear(ay)
            }
        }
        return ay
    }

    fun unbumpAcademicYear(academicYear: String): String {
        val parts = academicYear.split("-")
        val start = parts.getOrNull(0)?.toIntOrNull() ?: return GpaEngine.guessAcademicYear()
        return "${start - 1}-${"%02d".format(start % 100)}"
    }
}
