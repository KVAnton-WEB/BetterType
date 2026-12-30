package org.schabi.bettertype

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private fun issue(from: Int, to: Int) = Issue(from, to, Kind.Spelling, "", "", emptyList(), "RULE")

    private fun ranges(issues: List<Issue>) = issues.map { it.from to it.to }

    @Test fun shiftMovesIssuesAfterEdit() {
        val old = "hello world"
        assertEquals(listOf(6 to 11), ranges(shift(listOf(issue(6, 11)), old, "hello world!")))
        assertEquals(listOf(7 to 12), ranges(shift(listOf(issue(6, 11)), old, "X$old")))
        assertEquals(listOf(6 to 11), ranges(shift(listOf(issue(7, 12)), "X$old", old)))
    }

    @Test fun shiftDropsIssueTouchedByEdit() {
        assertTrue(shift(listOf(issue(6, 11)), "hello world", "hello woXrld").isEmpty())
        assertTrue(shift(listOf(issue(6, 11)), "hello world", "hello wold").isEmpty())
    }

    @Test fun formatMessageUnwrapsSuggestions() {
        val formatted = formatMessage("Use <suggestion>test</suggestion> here.")
        assertEquals("Use test here.", formatted.text)
        assertEquals(1, formatted.spanStyles.size)
    }

    @Test fun personalDictionaryIgnoresCase() {
        val words = setOf("kotlin", "привет")
        assertTrue(dictionaryContains(words, "Kotlin"))
        assertTrue(dictionaryContains(words, "KOTLIN"))
        assertTrue(dictionaryContains(words, "Привет"))
        assertFalse(dictionaryContains(words, "java"))
    }
}
