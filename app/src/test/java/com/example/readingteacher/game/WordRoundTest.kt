package com.example.readingteacher.game

import com.example.readingteacher.alphabet.Alphabets
import com.example.readingteacher.alphabet.EnglishAlphabet
import com.example.readingteacher.alphabet.UkrainianAlphabet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WordRoundTest {
    @Test
    fun optionsContainEveryLetterOfTheWordOnce() {
        val random = Random(42)
        for (alphabet in Alphabets.all) repeat(500) {
            val round = WordRound.create(alphabet, optionCount = 10, random = random)
            assertEquals(10, round.options.size)
            assertEquals(10, round.options.distinct().size)
            assertTrue(round.options.containsAll(round.letters))
            assertEquals(round.word.text, round.letters.joinToString("") { it.lower })
        }
    }

    @Test
    fun avoidsPreviousWord() {
        val random = Random(7)
        repeat(500) {
            val round = WordRound.create(UkrainianAlphabet, optionCount = 10, avoidWordId = "kit", random = random)
            assertNotEquals("kit", round.word.id)
        }
    }

    @Test
    fun wordsAreShortSpellableAndUnique() {
        for (alphabet in Alphabets.all) {
            val words = alphabet.words
            assertEquals(words.size, words.map { it.id }.toSet().size)
            words.forEach { word ->
                assertTrue("${word.text} should have 3-4 letters", word.text.length in 3..4)
                assertTrue("${word.id} should be file-name safe", word.id.matches(Regex("[a-z_]+")))
                alphabet.spell(word) // Throws if a character is not a letter of the alphabet.
            }
        }
    }

    @Test
    fun letterIdsAreUniqueAndFileNameSafe() {
        assertEquals(33, UkrainianAlphabet.letters.size)
        assertEquals(26, EnglishAlphabet.letters.size)
        for (alphabet in Alphabets.all) {
            val ids = alphabet.letters.map { it.id }
            assertEquals(ids.size, ids.toSet().size)
            assertTrue(ids.all { it.matches(Regex("[a-z_]+")) })
        }
    }

    @Test
    fun alphabetIdsAreUnique() {
        assertEquals(Alphabets.all.size, Alphabets.all.map { it.id }.toSet().size)
    }
}
