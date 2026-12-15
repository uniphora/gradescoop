package com.uniphora.gradescoop.domain.model

/**
 * Appearance preference for light / dark / follow system.
 */
enum class ThemeMode(val storageKey: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromStorage(raw: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == raw } ?: SYSTEM
    }
}
