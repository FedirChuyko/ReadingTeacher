package com.example.readingteacher.data

enum class Difficulty(val implemented: Boolean = true) {
    EASY,
    MEDIUM,
    /** The word's letters are hidden; the child only hears them. */
    HARD,
    /** Only the word is spoken, never its letters. */
    MASTER,
}

/** The next level a child can be promoted to, or null if this is the highest available one. */
fun Difficulty.nextLevel(): Difficulty? = Difficulty.entries.drop(ordinal + 1).firstOrNull { it.implemented }
