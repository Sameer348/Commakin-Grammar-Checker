package com.commakin.grammarchecker.spellcheck

import android.os.Build
import android.service.textservice.SpellCheckerService
import android.view.textservice.SentenceSuggestionsInfo
import android.view.textservice.SuggestionsInfo
import android.view.textservice.TextInfo

/** Puts red and blue underlines straight into other apps once the person picks Commakin as the phone's spell checker. */
class SpellService : SpellCheckerService() {
    override fun onCreate() { super.onCreate(); Store.init(this) }
    override fun createSession() = object : Session() {
        override fun onCreate() = Unit

        private fun check(text: String) = runCatching { Checker.checkNow(text) }.getOrNull()?.issues.orEmpty().filter { it.end > it.start && it.group != Group.STYLE }

        private fun info(issue: Issue, limit: Int): SuggestionsInfo {
            val fixes = issue.fixes.filter { it.isNotBlank() }.take(limit.coerceAtLeast(1))
            val look = if (Build.VERSION.SDK_INT >= 31 && issue.group == Group.GRAMMAR) SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_GRAMMAR_ERROR else SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO
            return SuggestionsInfo(look or if (fixes.isEmpty()) 0 else SuggestionsInfo.RESULT_ATTR_HAS_RECOMMENDED_SUGGESTIONS, fixes.toTypedArray())
        }

        override fun onGetSuggestions(info: TextInfo, limit: Int): SuggestionsInfo =
            check(info.text).firstOrNull { it.kind == "Spelling" }?.let { info(it, limit) } ?: SuggestionsInfo(SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY, emptyArray())

        override fun onGetSentenceSuggestionsMultiple(infos: Array<out TextInfo>, limit: Int) = Array(infos.size) { i ->
            val t = infos[i]
            val found = check(t.text)
            SentenceSuggestionsInfo(
                Array(found.size) { info(found[it], limit).apply { setCookieAndSequence(t.cookie, t.sequence) } },
                IntArray(found.size) { found[it].start }, IntArray(found.size) { found[it].end - found[it].start },
            )
        }
    }
}
