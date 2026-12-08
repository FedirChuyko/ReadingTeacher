package com.example.readingteacher.game

import com.example.readingteacher.alphabet.Alphabet
import com.example.readingteacher.alphabet.Letter
import com.example.readingteacher.alphabet.Word
import kotlin.random.Random

/**
 * One "spell the word" task: the word, its letters in order, and the shuffled letter buttons
 * (every distinct letter of the word plus random other letters).
 */
data class WordRound(val word: Word, val letters: List<Letter>, val options: List<Letter>) {
    companion object {
        fun create(
            alphabet: Alphabet,
            optionCount: Int,
            avoidWordId: String? = null,
            random: Random = Random.Default,
        ): WordRound {
            val candidates = alphabet.words.filter { it.id != avoidWordId }.ifEmpty { alphabet.words }
            val word = candidates.random(random)
            val letters = alphabet.spell(word)
            val unique = letters.distinct()
            require(optionCount in unique.size..alphabet.letters.size) { "Bad option count: $optionCount" }
            val distractors = (alphabet.letters - unique.toSet()).shuffled(random).take(optionCount - unique.size)
            return WordRound(word, letters, (unique + distractors).shuffled(random))
        }
    }
}
