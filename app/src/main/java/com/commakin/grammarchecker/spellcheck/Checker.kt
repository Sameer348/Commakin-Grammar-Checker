package com.commakin.grammarchecker.spellcheck

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val MAX_LENGTH = 20_000

object Native {
    init { System.loadLibrary("commakin") }
    @JvmStatic external fun check(text: String, dialect: Int, words: String): String?
    @JvmStatic external fun synonyms(word: String): String?
}

object Checker {
    // The engine holds one lock, so a second thread would only wait.
    private val lane: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)

    /** Null means the engine failed on this text; callers say so instead of claiming it is clean. */
    fun checkNow(text: String): Result? {
        if (text.isBlank()) return Result(text, true, emptyList())
        val json = Native.check(text.take(MAX_LENGTH), Store.dialect, Store.words.sorted().joinToString("\n")) ?: return null
        val result = parseResult(text, json)
        return result.copy(issues = result.issues.filter { (Store.style || it.group != Group.STYLE) && it.key(text) !in Store.dismissed })
    }

    suspend fun check(text: String) = withContext(lane) { checkNow(text) }

    /** One fix can uncover another ("dont", "don't", "doesn't"), so the text is read again until nothing sure is left. */
    suspend fun fixAll(text: String): Pair<String, List<Issue>> {
        var t = text; val fixed = mutableListOf<Issue>()
        repeat(3) {
            val sure = check(t)?.issues?.sure().orEmpty()
            if (sure.isEmpty()) return t to fixed
            t = fixAll(t, sure); fixed += sure
        }
        return t to fixed
    }

    suspend fun synonyms(word: String): List<String> = withContext(lane) {
        Native.synonyms(word).orEmpty().lines().filter { it.isNotBlank() && !it.equals(word, true) }.distinct().take(12).map { matchCase(word, it) }
    }
}
