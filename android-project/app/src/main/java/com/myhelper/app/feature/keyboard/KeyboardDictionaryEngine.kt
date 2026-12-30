package com.myhelper.app.feature.keyboard

import android.content.Context
import java.util.concurrent.Executors

class KeyboardDictionaryEngine(context: Context, private val prefs: KeyboardPrefs) {
    private val appContext = context.applicationContext
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    private var loaded = false

    @Volatile
    private var enWords: List<String> = emptyList()

    @Volatile
    private var bnWords: List<String> = emptyList()

    @Volatile
    private var arWords: List<String> = emptyList()

    @Volatile
    private var learnedWords: MutableMap<String, Int> = mutableMapOf()

    init {
        preload()
    }

    fun preload() {
        if (loaded) return
        executor.execute {
            runCatching {
                enWords = readLinesAsset("kbd_words_en.txt")
                bnWords = readLinesAsset("kbd_words_bn.txt")
                arWords = readLinesAsset("kbd_words_ar.txt")
                learnedWords = prefs.getLearnedWords()
                loaded = true
            }
        }
    }

    private fun readLinesAsset(fileName: String): List<String> {
        return runCatching {
            appContext.assets.open(fileName).bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
            }
        }.getOrDefault(emptyList())
    }

    fun refreshLearned() {
        learnedWords = prefs.getLearnedWords()
    }

    fun recordWord(word: String) {
        val clean = word.trim()
        if (clean.length !in 2..28) return
        learnedWords[clean] = (learnedWords[clean] ?: 0) + 1
        executor.execute {
            prefs.learnWord(clean)
        }
    }

    fun suggest(
        prefix: String,
        activeLang: KeyboardLang,
        multilingual: Boolean,
        limit: Int = 5
    ): List<String> {
        val clean = prefix.trim()
        if (clean.isEmpty()) {
            // Default quick starter words per language
            return when (activeLang) {
                KeyboardLang.BANGLA_PROBHAT -> listOf("আমি", "কেমন", "ধন্যবাদ", "তুমি", "ভালো")
                KeyboardLang.ARABIC -> listOf("السلام", "مرحبا", "شكرا", "إن شاء الله", "خير")
                KeyboardLang.ENGLISH -> listOf("I", "the", "you", "hello", "thanks")
            }.take(limit)
        }

        val lower = clean.lowercase()
        val results = LinkedHashSet<String>()

        // 1. User's learned words always rank first
        learnedWords.entries
            .filter { it.key.lowercase().startsWith(lower) && it.key != clean }
            .sortedByDescending { it.value }
            .take(limit)
            .forEach { results += it.key }

        // 2. Primary active language words
        collectFromList(primaryList(activeLang), lower, clean, results, limit)

        // 3. Simultaneous multilingual suggestions when enabled
        if (multilingual && results.size < limit) {
            val others = prefs.enabledLanguages.filter { it != activeLang }
            for (lang in others) {
                if (results.size >= limit) break
                collectFromList(primaryList(lang), lower, clean, results, limit)
            }
        }

        // 4. Lightweight edit-distance-1 fallback for English autocorrect/typo help
        if (results.size < 2 && activeLang == KeyboardLang.ENGLISH && lower.length >= 3) {
            val pool = enWords.take(2500)
            for (w in pool) {
                val wl = w.lowercase()
                if (kotlin.math.abs(wl.length - lower.length) <= 1 && isOneEditAway(lower, wl)) {
                    results += w
                    if (results.size >= limit) break
                }
            }
        }

        return results.take(limit)
    }

    private fun primaryList(lang: KeyboardLang): List<String> = when (lang) {
        KeyboardLang.ENGLISH -> enWords
        KeyboardLang.BANGLA_PROBHAT -> bnWords
        KeyboardLang.ARABIC -> arWords
    }

    private fun collectFromList(
        list: List<String>,
        lower: String,
        original: String,
        out: LinkedHashSet<String>,
        limit: Int
    ) {
        if (out.size >= limit) return
        val preserveCap = original.firstOrNull()?.isUpperCase() == true
        for (word in list) {
            if (word.lowercase().startsWith(lower) && word.lowercase() != lower) {
                val formatted = if (preserveCap && word.isNotEmpty() && word[0].isLowerCase()) {
                    word.replaceFirstChar { it.uppercaseChar() }
                } else word
                out += formatted
                if (out.size >= limit) return
            }
        }
    }

    private fun isOneEditAway(a: String, b: String): Boolean {
        if (a == b) return false
        val m = a.length
        val n = b.length
        if (kotlin.math.abs(m - n) > 1) return false
        var i = 0
        var j = 0
        var edits = 0
        while (i < m && j < n) {
            if (a[i] == b[j]) {
                i++
                j++
            } else {
                edits++
                if (edits > 1) return false
                if (m > n) i++ else if (n > m) j++ else {
                    i++
                    j++
                }
            }
        }
        return (edits + (m - i) + (n - j)) <= 1
    }
}
