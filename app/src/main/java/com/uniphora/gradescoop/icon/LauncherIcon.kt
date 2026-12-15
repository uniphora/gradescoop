package com.uniphora.gradescoop.icon

import com.uniphora.gradescoop.R

/**
 * Alternate launcher icons via activity-alias.
 * Festive windows beat CGPA-aware icons. Override (debug) beats everything except when set to Auto.
 */
enum class LauncherIcon(
    val prefValue: String,
    val aliasSuffix: String,
    val labelRes: Int,
    val iconRes: Int,
    val roundIconRes: Int
) {
    DEFAULT(
        prefValue = "default",
        aliasSuffix = "LauncherDefault",
        labelRes = R.string.launcher_icon_default,
        iconRes = R.mipmap.ic_launcher,
        roundIconRes = R.mipmap.ic_launcher_round
    ),
    CHRISTMAS(
        prefValue = "christmas",
        aliasSuffix = "LauncherChristmas",
        labelRes = R.string.launcher_icon_christmas,
        iconRes = R.mipmap.ic_launcher_christmas,
        roundIconRes = R.mipmap.ic_launcher_christmas_round
    ),
    HALLOWEEN(
        prefValue = "halloween",
        aliasSuffix = "LauncherHalloween",
        labelRes = R.string.launcher_icon_halloween,
        iconRes = R.mipmap.ic_launcher_halloween,
        roundIconRes = R.mipmap.ic_launcher_halloween_round
    ),
    VALENTINE(
        prefValue = "valentine",
        aliasSuffix = "LauncherValentine",
        labelRes = R.string.launcher_icon_valentine,
        iconRes = R.mipmap.ic_launcher_valentine,
        roundIconRes = R.mipmap.ic_launcher_valentine_round
    ),
    GPA_LOW(
        prefValue = "gpa_low",
        aliasSuffix = "LauncherGpaLow",
        labelRes = R.string.launcher_icon_gpa_low,
        iconRes = R.mipmap.ic_launcher_gpa_low,
        roundIconRes = R.mipmap.ic_launcher_gpa_low_round
    ),
    GPA_CRITICAL(
        prefValue = "gpa_critical",
        aliasSuffix = "LauncherGpaCritical",
        labelRes = R.string.launcher_icon_gpa_critical,
        iconRes = R.mipmap.ic_launcher_gpa_critical,
        roundIconRes = R.mipmap.ic_launcher_gpa_critical_round
    );

    companion object {
        const val OVERRIDE_AUTO = "auto"

        fun fromPref(value: String?): LauncherIcon? =
            entries.firstOrNull { it.prefValue == value }
    }
}
