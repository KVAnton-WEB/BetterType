package org.schabi.bettertype

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.languagetool.JLanguageTool
import org.languagetool.Languages
import org.languagetool.rules.RuleMatch
import org.languagetool.rules.patterns.StringMatcher
import kotlin.system.measureTimeMillis

/** Runs real LanguageTool checks on the device, one known grammar error and one typo per language. */
@RunWith(AndroidJUnit4::class)
class LtSmokeTest {

    private fun tool(code: String): JLanguageTool {
        LtLanguages.all
        lateinit var lt: JLanguageTool
        val initMs = measureTimeMillis { lt = JLanguageTool(Languages.getLanguageForShortCode(code)) }
        val firstCheckMs = measureTimeMillis { lt.check("Warm-up.") }
        Log.i("LtSmokeTest", "$code: init ${initMs}ms, first check ${firstCheckMs}ms")
        return lt
    }

    private fun JLanguageTool.ids(text: String): List<String> = check(text).map { it.rule.id }

    private fun JLanguageTool.typo(text: String): RuleMatch =
        check(text).single { it.rule.isDictionaryBasedSpellingRule }

    @Test fun english() {
        val lt = tool("en-US")
        assertTrue(lt.ids("This are a test.").contains("PLURAL_VERB_AFTER_THIS"))
        assertTrue(lt.typo("I like ths.").suggestedReplacements.contains("this"))
        // Ignoring case, ICU folds the ligature ﬁ to "fi"; plain "fine" must not be flagged.
        assertFalse(lt.ids("Yes this is fine.").contains("LIGATURES"))
        assertTrue(lt.ids("Yes this is ﬁne.").contains("LIGATURES"))
    }

    /** Case-insensitive rule regexes must not match ß as "ss" or a ligature as its letters, as on the JVM. */
    @Test fun noFullCaseFolding() {
        val ligature = StringMatcher.create(".*(æ|ﬀ|ﬁ|ﬂ).*", true, false)
        assertFalse(ligature.matches("fine"))
        assertTrue(ligature.matches("ﬁne"))
        assertFalse(StringMatcher.create("[ﬁ]ne", true, false).matches("fine"))
        val dass = StringMatcher.create("daß.*", true, false)
        assertFalse(dass.matches("dass"))
        assertTrue(dass.matches("DAẞ"))
        assertTrue(dass.matches("Daß"))
    }

    @Test fun russian() {
        val lt = tool("ru-RU")
        assertTrue(lt.ids("Закончилось лето. дети снова сели за школьные парты.").contains("UPPERCASE_SENTENCE_START"))
        assertTrue(lt.typo("Я хочу превет сказать.").suggestedReplacements.contains("привет"))
        // Pattern rule suggestions load RussianSynthesizer/ManualSynthesizer, which used Scanner(InputStream, Charset)
        // on Android < 13 (API 33).
        assertTrue(lt.check("Я работал в течении часа.").flatMap { it.suggestedReplacements }.contains("в течение часа"))
        assertEquals(emptyList<String>(), lt.ids("Это простой русский текст для проверки."))
    }
}
