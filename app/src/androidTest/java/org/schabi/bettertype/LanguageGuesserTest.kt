package org.schabi.bettertype

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LanguageGuesserTest {

    private val all = setOf("en", "ru")

    private fun guess(text: String, preferred: String = "en") = LanguageGuesser.guess(text, all, preferred)

    @Test fun switchesForClearlyOtherLanguage() {
        assertEquals("en", guess("Der ladis and gentleman i am interested in how well this works.", preferred = "ru"))
        assertEquals("en", guess("This are a test.", preferred = "ru"))
        assertEquals("ru", guess("Это простая русская фраза для теста."))
        // The first word while typing "Dear ladies and gentleman".
        assertEquals("en", guess("Dear", preferred = "ru"))
    }

    @Test fun keepsPreferredWhenUnclear() {
        assertEquals("ru", guess("ok", preferred = "ru"))
        assertEquals("ru", guess("Привет", preferred = "ru"))
        assertEquals("en", guess("This is fine."))
        assertEquals("en", guess("Meeting"))
    }

    @Test fun onlyConsidersEnabledLanguages() {
        assertEquals("ru", LanguageGuesser.guess("This are a test.", setOf("ru"), "ru"))
    }
}
