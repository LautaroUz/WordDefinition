package com.lautarouz.worddefinition.data

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class ColorTheme { BLUE, GREEN, LAVENDER, STRAWBERRY }

/** The languages with a values-xx folder and a deck. [label] is written in the language itself. */
enum class AppLanguage(val tag: String, val label: String) {
    ENGLISH("en", "English"),
    SPANISH("es", "Español"),
}

/** Everything the host chose, saved on the phone. */
data class Settings(
    val options: GameOptions = GameOptions(),
    val pauseOnDisconnect: Boolean = false,
    val deckLanguage: String = "en",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorTheme: ColorTheme = ColorTheme.BLUE,
    /** Empty follows the phone, which falls back to English. */
    val appLanguage: String = "",
)

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load(): Settings {
        val defaults = GameOptions()
        return Settings(
            options = GameOptions(
                rounds = prefs.getInt("rounds", defaults.rounds),
                writingSeconds = prefs.getInt("writing_seconds", defaults.writingSeconds),
                votingSeconds = prefs.getInt("voting_seconds", defaults.votingSeconds),
                pointsForRealVote = prefs.getInt("points_real", defaults.pointsForRealVote),
                pointsPerVoteReceived = prefs.getInt("points_fooled", defaults.pointsPerVoteReceived),
                pointsForCorrectGuess = prefs.getInt("points_guess", defaults.pointsForCorrectGuess),
            ),
            pauseOnDisconnect = prefs.getBoolean("pause_on_disconnect", false),
            deckLanguage = prefs.getString("deck_language", null) ?: "en",
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme_mode", null) }
                ?: ThemeMode.SYSTEM,
            colorTheme = ColorTheme.entries.firstOrNull { it.name == prefs.getString("color_theme", null) }
                ?: ColorTheme.BLUE,
            appLanguage = prefs.getString("language", null) ?: "",
        )
    }

    fun save(settings: Settings) {
        with(settings) {
            prefs.edit()
                .putInt("rounds", options.rounds)
                .putInt("writing_seconds", options.writingSeconds)
                .putInt("voting_seconds", options.votingSeconds)
                .putInt("points_real", options.pointsForRealVote)
                .putInt("points_fooled", options.pointsPerVoteReceived)
                .putInt("points_guess", options.pointsForCorrectGuess)
                .putBoolean("pause_on_disconnect", pauseOnDisconnect)
                .putString("deck_language", deckLanguage)
                .putString("theme_mode", themeMode.name)
                .putString("color_theme", colorTheme.name)
                .putString("language", appLanguage)
                .apply()
        }
    }
}

/** [base] with the chosen language applied, or [base] itself if it follows the phone. */
fun withAppLanguage(base: Context): Context {
    val tag = SettingsStore(base).load().appLanguage
    if (AppLanguage.entries.none { it.tag == tag }) return base
    val config = Configuration(base.resources.configuration)
    config.setLocale(Locale.forLanguageTag(tag))
    return base.createConfigurationContext(config)
}
