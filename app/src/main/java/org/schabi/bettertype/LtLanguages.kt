package org.schabi.bettertype

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Log
import org.languagetool.JLanguageTool
import org.languagetool.Language
import org.languagetool.Languages
import org.languagetool.ResultCache
import org.languagetool.rules.RuleMatch
import org.languagetool.rules.spelling.SpellingCheckRule
import org.languagetool.rules.spelling.hunspell.AndroidHunspellDictionary
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * LanguageTool normally finds languages via META-INF/org/languagetool/language-module.properties,
 * one file per module; an APK can hold only one, so the classes from those files are listed here.
 */
object LtLanguages {
    private val CLASSES = listOf(
        "org.languagetool.language.English",
        "org.languagetool.language.AmericanEnglish",
        "org.languagetool.language.BritishEnglish",
        "org.languagetool.language.AustralianEnglish",
        "org.languagetool.language.CanadianEnglish",
        "org.languagetool.language.NewZealandEnglish",
        "org.languagetool.language.SouthAfricanEnglish",
        "org.languagetool.language.Russian",
    )

    val all: List<Language> by lazy {
        // OpenNLP (English chunker) uses XMLReaderFactory, which on Android needs the SAX driver named explicitly.
        System.setProperty("org.xml.sax.driver", "org.apache.harmony.xml.ExpatReader")
        AndroidHunspellDictionary.install()
        CLASSES.map(Languages::getOrAddLanguageByClassName)
    }

    private val checkers = ConcurrentHashMap<Language, JLanguageTool>()

    /**
     * One checker per language for the whole process: creating one loads rules and dictionaries (seconds).
     * [JLanguageTool] isn't thread-safe, so callers synchronize on the returned instance.
     */
    fun checkerFor(locale: Locale): JLanguageTool {
        all
        return checkers.computeIfAbsent(Languages.getLanguageForLocale(locale)) {
            JLanguageTool(it, null, ResultCache(1000))
        }
    }

    /**
     * The checker for [text]: the [requested] language, unless the text is clearly written in another enabled one.
     * Null when every language is switched off. Loading a language takes seconds, so never call this on the main thread.
     */
    fun checkerFor(context: Context, text: String, requested: Locale): JLanguageTool? {
        val code = languageFor(context, text, requested) ?: return null
        return checkerFor(localeFor(context, code))
    }

    /** The enabled language [text] is written in, as a short code; null when every language is switched off. */
    fun languageFor(context: Context, text: String, requested: Locale): String? {
        val enabled = enabled(context)
        if (enabled.isEmpty()) return null
        val preferred = requested.language.takeIf { it in enabled } ?: enabled.first()
        return LanguageGuesser.guess(text, enabled, preferred)
    }

    /** [spellers] are the IDs of the dictionary-based spelling rules, to tell typos from grammar errors. */
    class CheckResult(val matches: List<RuleMatch>, val spellers: Set<String>)

    private class SpellerRules(val rules: List<SpellingCheckRule>, val ids: Set<String>)

    private val spellerRules = ConcurrentHashMap<JLanguageTool, SpellerRules>()

    /**
     * Matches from the result cache carry a stand-in rule that always says it isn't a speller, so go by rule ID.
     * Found once per checker: scanning all rules on every check is slow on the typing path.
     */
    private fun rulesOf(lt: JLanguageTool): SpellerRules = spellerRules.computeIfAbsent(lt) {
        val rules = it.allActiveRules.filterIsInstance<SpellingCheckRule>().filter { rule -> rule.isDictionaryBasedSpellingRule }
        SpellerRules(rules, rules.mapTo(HashSet()) { rule -> rule.id })
    }

    /** The dictionary-based spelling rule of [lt], to check one word; null for a language without one. */
    fun spellingRule(lt: JLanguageTool): SpellingCheckRule? = rulesOf(lt).rules.firstOrNull()

    /**
     * Checks [text] in [language] (a short code), leaving out words from the user's personal dictionary.
     * [onStart] runs once the language is loaded and the check itself begins.
     */
    fun check(
        context: Context, text: String, requested: Locale, language: String? = null, onStart: () -> Unit = {},
    ): CheckResult {
        val code = language ?: languageFor(context, text, requested) ?: return CheckResult(emptyList(), emptySet())
        val lt = checkerFor(localeFor(context, code))
        val matches = synchronized(lt) {
            onStart()
            lt.check(text).also { ready.add(lt.language) }
        }.filterNot { match ->
            PersonalDictionary.contains(context, text.substring(match.fromPos, match.toPos))
        }
        return CheckResult(matches, rulesOf(lt).ids)
    }

    /** A language's name in the user's language, e.g. "Deutsch (Österreich)" for de-AT on a German phone. */
    fun displayName(locale: Locale): String = locale.displayName.replaceFirstChar { it.titlecase(Locale.getDefault()) }

    /** The languages the user can switch on and off, as LanguageTool short codes. */
    val SUPPORTED = listOf("en", "ru")

    /** One flag per language, whatever variant is checked; English gets the Union Jack. */
    fun flag(code: String): String = when (code) {
        "en" -> "🇬🇧"
        "ru" -> "🇷🇺"
        else -> ""
    }

    private fun settings(context: Context) = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private fun systemLocales(context: Context): List<Locale> =
        context.resources.configuration.locales.let { locales -> List(locales.size()) { locales[it] } }

    // SharedPreferences don't sync between processes, so the engine process reads the setting once when it starts
    // and is told about changes by KeepAliveService.applyLanguages.
    @Volatile private var enabledNow: Set<String>? = null

    /** Only English until the user picks languages. */
    fun enabled(context: Context): Set<String> = enabledNow
        ?: (settings(context).getStringSet("enabled_languages", null) ?: setOf("en")).also { enabledNow = it }

    /** Stores the choice; called in the process that shows the settings. */
    fun saveEnabled(context: Context, codes: Set<String>) {
        settings(context).edit().putStringSet("enabled_languages", codes).commit()
        enabledNow = codes
    }

    /** Called in the engine process. Only ever adds languages: removing one restarts the process. */
    fun setEnabled(context: Context, codes: Set<String>) {
        enabledNow = codes
        warmUpEnabled(context)
    }

    /**
     * The variant from the system languages (en-GB for a British user), else LanguageTool's default variant.
     * Every request for a language uses this one variant, so only one checker per language is loaded.
     */
    fun localeFor(context: Context, code: String): Locale =
        systemLocales(context).firstOrNull { it.language == code } ?: Locale.forLanguageTag(code)

    /** All enabled languages stay loaded, because a text may switch to any of them (see [LanguageGuesser]). */
    fun warmUpEnabled(context: Context) {
        for (code in enabled(context)) warmUp(context, localeFor(context, code))
    }

    private val warmUpExecutor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "lt-warm-up").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }
    }

    private val warmed = ConcurrentHashMap.newKeySet<Language>()

    /** Languages that are loaded and have run their first check, so checking them is quick. */
    private val ready = ConcurrentHashMap.newKeySet<Language>()

    /**
     * Whether [language] (a short code) is loaded, so a check needn't wait for it. Cheap enough for the main thread:
     * [all] is already initialized once anything is ready.
     */
    fun isReady(context: Context, language: String): Boolean =
        ready.isNotEmpty() && Languages.getLanguageForLocale(localeFor(context, language)) in ready

    private lateinit var loadTimes: SharedPreferences

    /** The language being loaded and when that started; only the warm-up thread writes it. */
    @Volatile private var current: Pair<Language, Long>? = null

    /** Called on the warm-up thread whenever a language starts or finishes loading. */
    @Volatile var onLoadingChanged: (() -> Unit)? = null

    /** [percent] is null on a language's very first load, when there is no earlier load time to compare with. */
    class Loading(val language: Language, val percent: Int?)

    /**
     * There is no way to see how far LanguageTool got, so this is the time since the load started compared with how
     * long the last load of the same language took, capped at 99 % until it is done.
     */
    fun loading(): Loading? {
        val (language, start) = current ?: return null
        val expected = loadTimes.getLong(language.shortCodeWithCountryAndVariant, 0)
        val percent = if (expected > 0) ((SystemClock.elapsedRealtime() - start) * 100 / expected).coerceAtMost(99).toInt() else null
        return Loading(language, percent)
    }

    /**
     * Loads the language in the background and runs one check: LanguageTool initializes much of its data
     * lazily on the first check (German: ~30 s on an emulator), which would otherwise delay the first result.
     */
    fun warmUp(context: Context, locale: Locale) {
        loadTimes = context.applicationContext.getSharedPreferences("load_times", Context.MODE_PRIVATE)
        warmUpExecutor.execute {
            var language: Language? = null
            try {
                all
                val currentLanguage = Languages.getLanguageForLocale(locale)
                language = currentLanguage
                if (!warmed.add(currentLanguage)) return@execute
                val start = SystemClock.elapsedRealtime()
                current = currentLanguage to start
                onLoadingChanged?.invoke()
                val lt = checkerFor(locale)
                // The made-up word also initializes suggestion generation, which only happens for the first typo.
                synchronized(lt) { lt.check("Warm-up qxzv.") }
                ready.add(currentLanguage)
                loadTimes.edit().putLong(currentLanguage.shortCodeWithCountryAndVariant, SystemClock.elapsedRealtime() - start).apply()
            } catch (e: Throwable) {
                language?.let(warmed::remove)
                Log.e("BetterType", "Warm-up for $locale failed", e)
            } finally {
                current = null
                onLoadingChanged?.invoke()
            }
        }
    }
}
