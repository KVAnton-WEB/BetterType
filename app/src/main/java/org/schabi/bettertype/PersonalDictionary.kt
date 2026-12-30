package org.schabi.bettertype

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.provider.UserDictionary
import android.util.Log

internal fun dictionaryContains(words: Set<String>, word: String): Boolean = word.lowercase() in words

/**
 * The words the user added to Android's personal dictionary. Android lets only the selected spell checker and
 * enabled keyboards read it, so a failed read isn't kept and is retried on the next check.
 */
object PersonalDictionary {
    @Volatile private var words: Set<String>? = null
    @Volatile private var observing = false

    /** Words of every language: the user dictionary's locales rarely match the language a text is checked in. */
    fun contains(context: Context, word: String): Boolean = dictionaryContains(words(context), word)

    private fun words(context: Context): Set<String> {
        words?.let { return it }
        val resolver = context.applicationContext.contentResolver
        return try {
            if (!observing) {
                resolver.registerContentObserver(UserDictionary.Words.CONTENT_URI, true, object : ContentObserver(null) {
                    override fun onChange(selfChange: Boolean, uri: Uri?) { words = null }
                })
                observing = true
            }
            resolver.query(UserDictionary.Words.CONTENT_URI, arrayOf(UserDictionary.Words.WORD), null, null, null)
                ?.use { cursor -> buildSet { while (cursor.moveToNext()) cursor.getString(0)?.lowercase()?.let(::add) } }
                ?.also { words = it }
                ?: emptySet()
        } catch (e: SecurityException) {
            Log.w("BetterType", "Personal dictionary not readable", e)
            emptySet()
        }
    }
}
