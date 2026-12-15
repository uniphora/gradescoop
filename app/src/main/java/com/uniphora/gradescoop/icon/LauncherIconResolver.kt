package com.uniphora.gradescoop.icon

import java.time.LocalDate
import java.time.Month
import java.time.temporal.ChronoUnit
import kotlin.math.abs

object LauncherIconResolver {

    /**
     * Priority: festive (system date) > CGPA context > default.
     * Christmas/NY: one window Dec 20 → Jan 5 (next year).
     * Halloween: Oct 31 ±2 days. Valentine: Feb 14 ±2 days.
     */
    fun resolve(today: LocalDate = LocalDate.now(), cgpa: Double?): LauncherIcon {
        if (isChristmasNewYear(today)) {
            return LauncherIcon.CHRISTMAS
        }
        if (isAround(today, Month.OCTOBER, 31, radiusDays = 2)) {
            return LauncherIcon.HALLOWEEN
        }
        if (isAround(today, Month.FEBRUARY, 14, radiusDays = 2)) {
            return LauncherIcon.VALENTINE
        }
        if (cgpa != null) {
            if (cgpa < 1.0) return LauncherIcon.GPA_CRITICAL
            if (cgpa < 1.5) return LauncherIcon.GPA_LOW
        }
        return LauncherIcon.DEFAULT
    }

    fun resolveWithOverride(
        override: String?,
        today: LocalDate = LocalDate.now(),
        cgpa: Double?
    ): LauncherIcon {
        if (!override.isNullOrBlank() && override != LauncherIcon.OVERRIDE_AUTO) {
            return LauncherIcon.fromPref(override) ?: resolve(today, cgpa)
        }
        return resolve(today, cgpa)
    }

    /** Inclusive: 20 Dec … 5 Jan (spans the year boundary). */
    private fun isChristmasNewYear(today: LocalDate): Boolean {
        val month = today.monthValue
        val day = today.dayOfMonth
        return (month == 12 && day >= 20) || (month == 1 && day <= 5)
    }

    private fun isAround(today: LocalDate, month: Month, day: Int, radiusDays: Int): Boolean {
        val year = today.year
        fun anchor(y: Int): LocalDate {
            val safeDay = day.coerceAtMost(month.length(LocalDate.of(y, 1, 1).isLeapYear))
            return LocalDate.of(y, month, safeDay)
        }
        return listOf(anchor(year - 1), anchor(year), anchor(year + 1))
            .any { abs(ChronoUnit.DAYS.between(today, it)) <= radiusDays }
    }
}
