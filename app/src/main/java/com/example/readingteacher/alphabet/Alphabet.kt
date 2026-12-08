package com.example.readingteacher.alphabet

import java.util.Locale

/**
 * One letter of an alphabet.
 *
 * @param id stable, ASCII-only identifier; used as the sound file name (see docs/SOUNDS.md).
 * @param spokenName how the letter is named aloud; used for text-to-speech when no recording exists.
 */
data class Letter(
    val id: String,
    val upper: String,
    val lower: String,
    val spokenName: String,
) {
    val display: String get() = upper + lower
}

/**
 * A short word for the child to spell.
 *
 * @param id stable, ASCII-only identifier; its sound key is `word_<id>`.
 * @param text the word in lowercase; every character must be one of the alphabet's letters.
 * @param emoji a picture of the word.
 */
data class Word(val id: String, val text: String, val emoji: String)

/**
 * An alphabet a child can learn. Add a new language by creating another instance
 * and registering it in [Alphabets.all].
 */
data class Alphabet(
    val id: String,
    val locale: Locale,
    /** The language's name in that language, so a parent can find it whatever the UI language is. */
    val nativeName: String,
    val flag: String,
    val letters: List<Letter>,
    val words: List<Word>,
    val praisePhrases: List<String>,
    val tryAgainPhrase: String,
) {
    /** The letters of [word], in order. */
    fun spell(word: Word): List<Letter> =
        word.text.map { char -> letters.first { it.lower == char.toString() } }
}

/** Sound keys for phrases that are not letters. */
object SoundKeys {
    const val PRAISE = "phrase_praise"
    const val TRY_AGAIN = "phrase_try_again"
}

object Alphabets {
    val all: List<Alphabet> = listOf(EnglishAlphabet, UkrainianAlphabet)
    val default: Alphabet = EnglishAlphabet

    fun byId(id: String?): Alphabet = all.firstOrNull { it.id == id } ?: default
}
