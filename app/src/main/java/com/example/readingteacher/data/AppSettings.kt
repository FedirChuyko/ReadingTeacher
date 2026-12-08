package com.example.readingteacher.data

import android.content.Context
import androidx.core.content.edit
import com.example.readingteacher.alphabet.Alphabet
import com.example.readingteacher.alphabet.Alphabets

class AppSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var lockEnabled: Boolean
        get() = prefs.getBoolean(KEY_LOCK_ENABLED, false)
        set(value) = prefs.edit { putBoolean(KEY_LOCK_ENABLED, value) }

    var intervalMinutes: Int
        get() = prefs.getInt(KEY_INTERVAL_MINUTES, DEFAULT_INTERVAL_MINUTES)
            .coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES)
        set(value) = prefs.edit {
            putInt(KEY_INTERVAL_MINUTES, value.coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES))
        }

    var difficulty: Difficulty
        get() = Difficulty.entries.firstOrNull { it.name == prefs.getString(KEY_DIFFICULTY, null) }
            ?: Difficulty.EASY
        set(value) = prefs.edit {
            putString(KEY_DIFFICULTY, value.name)
            putInt(KEY_UNLOCKS_AT_LEVEL, 0)
        }

    /** Move to the next level after [unlocksToLevelUp] solved lock screens. */
    var autoLevelUp: Boolean
        get() = prefs.getBoolean(KEY_AUTO_LEVEL_UP, true)
        set(value) = prefs.edit { putBoolean(KEY_AUTO_LEVEL_UP, value) }

    var unlocksToLevelUp: Int
        get() = prefs.getInt(KEY_UNLOCKS_TO_LEVEL_UP, DEFAULT_UNLOCKS_TO_LEVEL_UP)
            .coerceIn(MIN_UNLOCKS_TO_LEVEL_UP, MAX_UNLOCKS_TO_LEVEL_UP)
        set(value) = prefs.edit {
            putInt(KEY_UNLOCKS_TO_LEVEL_UP, value.coerceIn(MIN_UNLOCKS_TO_LEVEL_UP, MAX_UNLOCKS_TO_LEVEL_UP))
        }

    /** Solved lock screens since the current level was set. */
    val unlocksAtLevel: Int get() = prefs.getInt(KEY_UNLOCKS_AT_LEVEL, 0)

    /** Counts a solved lock screen. Returns the new level if the child was just promoted. */
    fun recordSuccessfulUnlock(): Difficulty? {
        val count = unlocksAtLevel + 1
        val next = difficulty.nextLevel()
        if (autoLevelUp && next != null && count >= unlocksToLevelUp) {
            difficulty = next
            return next
        }
        prefs.edit { putInt(KEY_UNLOCKS_AT_LEVEL, count) }
        return null
    }

    /** How often the lock screen repeats the current letter (or word), in seconds. */
    var promptRepeatSeconds: Int
        get() = prefs.getInt(KEY_PROMPT_REPEAT_SECONDS, DEFAULT_PROMPT_REPEAT_SECONDS)
            .coerceIn(MIN_PROMPT_REPEAT_SECONDS, MAX_PROMPT_REPEAT_SECONDS)
        set(value) = prefs.edit {
            putInt(KEY_PROMPT_REPEAT_SECONDS, value.coerceIn(MIN_PROMPT_REPEAT_SECONDS, MAX_PROMPT_REPEAT_SECONDS))
        }

    var alphabetId: String
        get() = prefs.getString(KEY_ALPHABET, null) ?: Alphabets.default.id
        set(value) = prefs.edit { putString(KEY_ALPHABET, value) }

    val alphabet: Alphabet get() = Alphabets.byId(alphabetId)

    companion object {
        const val DEFAULT_INTERVAL_MINUTES = 5
        const val MIN_INTERVAL_MINUTES = 1
        const val MAX_INTERVAL_MINUTES = 120
        const val DEFAULT_UNLOCKS_TO_LEVEL_UP = 50
        const val MIN_UNLOCKS_TO_LEVEL_UP = 1
        const val MAX_UNLOCKS_TO_LEVEL_UP = 500
        const val DEFAULT_PROMPT_REPEAT_SECONDS = 5
        const val MIN_PROMPT_REPEAT_SECONDS = 2
        const val MAX_PROMPT_REPEAT_SECONDS = 60

        private const val KEY_LOCK_ENABLED = "lock_enabled"
        private const val KEY_INTERVAL_MINUTES = "interval_minutes"
        private const val KEY_DIFFICULTY = "difficulty"
        private const val KEY_ALPHABET = "alphabet"
        private const val KEY_AUTO_LEVEL_UP = "auto_level_up"
        private const val KEY_UNLOCKS_TO_LEVEL_UP = "unlocks_to_level_up"
        private const val KEY_UNLOCKS_AT_LEVEL = "unlocks_at_level"
        private const val KEY_PROMPT_REPEAT_SECONDS = "prompt_repeat_seconds"
    }
}
