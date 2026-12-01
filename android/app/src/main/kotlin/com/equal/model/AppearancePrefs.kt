package com.equal.model

import android.content.Context

/** How the app picks dark or light, adapted from Amla's appearance settings (MIT, see THIRD_PARTY_NOTICES.md). */
enum class ThemeMode { FOLLOW_SYSTEM, LIGHT, DARK, AMOLED }

/** The two local appearance choices; the default accent is Equal's orange. */
data class Appearance(val mode: ThemeMode = ThemeMode.FOLLOW_SYSTEM, val accentArgb: Int = DEFAULT_ACCENT) {
    companion object {
        const val DEFAULT_ACCENT = 0xFFF07A3A.toInt()
    }
}

/** Six built-in accents (Equal orange first); no custom colour picker, so there is no extra permission or data. */
val ACCENTS = listOf(
    0xFFF07A3A.toInt(),
    0xFFE05252.toInt(),
    0xFFE0A93A.toInt(),
    0xFF4BBF8A.toInt(),
    0xFF4B9BE0.toInt(),
    0xFFA47BE0.toInt(),
)

/** The two choices live in the same "ui" preferences as the library's other local switches; no accounts, no sync. */
object AppearancePrefs {
    private const val KEY_MODE = "themeMode"
    private const val KEY_ACCENT = "accent"

    fun load(context: Context): Appearance {
        val p = context.getSharedPreferences("ui", Context.MODE_PRIVATE)
        val mode = runCatching { ThemeMode.valueOf(p.getString(KEY_MODE, ThemeMode.FOLLOW_SYSTEM.name)!!) }
            .getOrDefault(ThemeMode.FOLLOW_SYSTEM)
        val accent = p.getInt(KEY_ACCENT, Appearance.DEFAULT_ACCENT)
        return Appearance(mode, if (accent in ACCENTS) accent else Appearance.DEFAULT_ACCENT)
    }

    fun save(context: Context, appearance: Appearance) {
        context.getSharedPreferences("ui", Context.MODE_PRIVATE).edit()
            .putString(KEY_MODE, appearance.mode.name)
            .putInt(KEY_ACCENT, appearance.accentArgb)
            .apply()
    }
}
