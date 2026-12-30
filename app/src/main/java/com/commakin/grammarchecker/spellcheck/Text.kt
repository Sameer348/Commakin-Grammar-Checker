package com.commakin.grammarchecker.spellcheck

import org.json.JSONObject

enum class Group(val label: String) { SPELLING("Spelling"), GRAMMAR("Grammar"), STYLE("Style") }

data class Issue(val start: Int, val end: Int, val kind: String, val message: String, val fixes: List<String>) {
    val group = when (kind) {
        "Spelling", "Typo", "Capitalization", "BoundaryError" -> Group.SPELLING
        "Enhancement", "Readability", "Redundancy", "Style", "Regionalism", "Formatting", "Nonstandard" -> Group.STYLE
        else -> Group.GRAMMAR
    }
}

data class Result(val text: String, val english: Boolean, val issues: List<Issue>)

fun parseResult(text: String, json: String): Result {
    val root = JSONObject(json)
    val list = root.getJSONArray("issues")
    val issues = List(list.length()) { i ->
        val o = list.getJSONObject(i)
        val fixes = o.getJSONArray("fixes")
        Issue(o.getInt("start"), o.getInt("end"), o.getString("kind"), plain(o.getString("message")), List(fixes.length()) { fixes.getString(it) })
    }
    return Result(text, root.getBoolean("english"), issues.filter { it.start in 0..it.end && it.end <= text.length }.sortedBy { it.start })
}

/** Some engine messages use grammar terms that most people do not know. */
private fun plain(message: String) = when (message) {
    "Incorrect indefinite article." -> "Use “a” before a consonant sound and “an” before a vowel sound."
    "The form of the verb must agree in grammatical number with the pronoun." -> "The verb has to match its subject: I go, he goes, they go."
    else -> message
}

/** Removing a word also removes the space it leaves behind, so "are is ready" does not become "are  ready". */
fun applyFix(text: String, issue: Issue, fix: String): String {
    var end = issue.end
    var start = issue.start
    if (fix.isEmpty()) {
        if (text.getOrNull(end) == ' ' && (start == 0 || text[start - 1].isWhitespace())) end++
        else if (end == text.length && start > 0 && text[start - 1] == ' ') start--
    }
    return text.replaceRange(start, end, fix)
}

fun List<Issue>.sure() = filter { it.group != Group.STYLE && it.fixes.isNotEmpty() }

/** Style is a matter of taste, so "fix all" leaves it for the person to decide. */
fun fixAll(text: String, issues: List<Issue>): String =
    issues.sure().sortedByDescending { it.start }.fold(text) { t, i -> applyFix(t, i, i.fixes.first()) }

/** The changed words between two versions, last first, so earlier offsets stay right while they are applied. */
fun edits(old: String, new: String): List<Triple<Int, Int, String>> {
    val a = Regex("\\s+|\\S+").findAll(old).map { it.value }.toList(); val b = Regex("\\s+|\\S+").findAll(new).map { it.value }.toList()
    val head = a.zip(b).takeWhile { it.first == it.second }.size
    val tail = a.drop(head).asReversed().zip(b.drop(head).asReversed()).takeWhile { it.first == it.second }.size
    val x = a.subList(head, a.size - tail); val y = b.subList(head, b.size - tail)
    val start = a.take(head).sumOf { it.length }
    // shortcut: a rewrite of several hundred words at once goes in as one piece, upgrade to a linear diff if that matters.
    if (x.size.toLong() * y.size > 1_000_000) return listOf(Triple(start, start + x.sumOf { it.length }, y.joinToString("")))
    val same = Array(x.size + 1) { IntArray(y.size + 1) }
    for (i in x.indices.reversed()) for (j in y.indices.reversed()) same[i][j] = if (x[i] == y[j]) same[i + 1][j + 1] + 1 else maxOf(same[i + 1][j], same[i][j + 1])
    val out = mutableListOf<Triple<Int, Int, String>>()
    var i = 0; var j = 0; var at = start
    while (i < x.size || j < y.size) {
        val from = at; val put = StringBuilder()
        while (!(i < x.size && j < y.size && x[i] == y[j]) && (i < x.size || j < y.size))
            if (j == y.size || i < x.size && same[i + 1][j] >= same[i][j + 1]) at += x[i++].length else put.append(y[j++])
        if (at > from || put.isNotEmpty()) out += Triple(from, at, put.toString())
        while (i < x.size && j < y.size && x[i] == y[j]) { at += x[i++].length; j++ }
    }
    return out.asReversed()
}

/** A dismissed issue is remembered by what was flagged and why, so it stays dismissed when text moves around it. */
fun Issue.key(text: String) = "$kind|${text.substring(start, end)}|$message"

fun Issue.isWord(text: String) =
    kind == "Spelling" && end > start && text.substring(start, end).all { it.isLetter() || it == '\'' || it == '’' || it == '-' }

/** The word around [at], or null when the cursor is not touching one. */
fun wordAt(text: String, at: Int): IntRange? {
    fun ok(i: Int) = i in text.indices && (text[i].isLetter() || (text[i] == '\'' && i > 0 && text[i - 1].isLetter()))
    if (!ok(at) && !ok(at - 1)) return null
    var a = if (ok(at)) at else at - 1
    var b = a
    while (ok(a - 1)) a--
    while (ok(b + 1)) b++
    return a..b
}

fun matchCase(like: String, word: String) = when {
    like.length > 1 && like.all { !it.isLetter() || it.isUpperCase() } -> word.uppercase()
    like.firstOrNull()?.isUpperCase() == true -> word.replaceFirstChar { it.uppercase() }
    else -> word
}

private val WORD = Regex("[\\p{L}\\p{N}]+(?:['’-][\\p{L}\\p{N}]+)*")
private val SENTENCE_END = Regex("[.!?]+(?=\\s|$)|\\n+")

fun splitWords(text: String) = WORD.findAll(text).map { it.value }.toList()
fun splitSentences(text: String) = text.split(SENTENCE_END).map { it.trim() }.filter { s -> s.any { it.isLetterOrDigit() } }

fun syllables(word: String): Int {
    val w = word.lowercase()
    val groups = Regex("[aeiouy]+").findAll(w).count()
    return (if (groups > 1 && w.endsWith("e") && !w.endsWith("le")) groups - 1 else groups).coerceAtLeast(1)
}

class Reading(text: String) {
    private val all = splitWords(text)
    private val parts = splitSentences(text)
    val words = all.size
    val sentences = parts.size
    val characters = text.length
    /** Average silent reading speed of an adult, 238 words a minute. */
    val seconds = Math.round(words * 60f / 238)
    val longest = parts.maxByOrNull { splitWords(it).size }?.let { it to splitWords(it).size }
    /** Flesch reading ease, 0 (hard) to 100 (easy). */
    val ease = if (words == 0 || sentences == 0) 0 else
        (206.835 - 1.015 * words / sentences - 84.6 * all.sumOf(::syllables) / words).toInt().coerceIn(0, 100)
    val easeLabel = when { words < 5 -> "Write a little more"; ease >= 80 -> "Very easy"; ease >= 60 -> "Easy"; ease >= 45 -> "Takes focus"; else -> "Hard work" }
}

private val TONES = listOf(
    "Friendly" to setOf("thanks", "thank", "hope", "happy", "glad", "love", "great", "welcome", "hi", "hey", "please", "appreciate", "enjoy", "lovely", "nice", "wonderful"),
    "Formal" to setOf("regarding", "therefore", "furthermore", "however", "sincerely", "regards", "pursuant", "kindly", "attached", "request", "hereby", "dear", "accordingly", "consequently", "enquire", "inquire"),
    "Confident" to setOf("will", "definitely", "certainly", "clearly", "must", "always", "know", "ensure", "deliver", "proven", "guarantee", "ready"),
    "Unsure" to setOf("maybe", "perhaps", "might", "possibly", "guess", "somewhat", "probably", "wondering", "hopefully", "unsure", "sorry"),
    "Urgent" to setOf("urgent", "asap", "immediately", "now", "deadline", "hurry", "today", "critical", "overdue", "quickly"),
    "Worried" to setOf("worried", "concerned", "afraid", "problem", "unfortunately", "issue", "trouble", "anxious", "wrong", "failed"),
    "Upset" to setOf("angry", "unacceptable", "terrible", "hate", "awful", "disappointed", "ridiculous", "worst", "annoyed", "never"),
)

/** Strongest tones first. Empty when nothing stands out, which is more honest than guessing. */
fun tones(text: String): List<String> {
    val words = splitWords(text).map { it.lowercase() }
    val shouting = text.count { it == '!' } >= 3
    return TONES.map { (name, set) -> name to words.count { it in set } + if (shouting && name == "Urgent") 1 else 0 }
        .filter { it.second > 0 }.sortedByDescending { it.second }.take(2).map { it.first }
}
