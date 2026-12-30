package com.commakin.grammarchecker.spellcheck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextTest {
    private fun issue(a: Int, b: Int, kind: String, vararg fixes: String) = Issue(a, b, kind, "m", fixes.toList())

    @Test fun parsesAndDropsBadRanges() {
        val r = parseResult("an test", """{"english":true,"issues":[{"start":5,"end":99,"kind":"Typo","message":"x","fixes":[]},{"start":0,"end":2,"kind":"Grammar","message":"y","fixes":["a"]}]}""")
        assertEquals(listOf(Issue(0, 2, "Grammar", "y", listOf("a"))), r.issues)
        assertEquals("a test", fixAll(r.text, r.issues))
    }
    @Test fun fixAllKeepsOffsetsAndSkipsStyle() {
        val t = "teh cat are is very nice"
        assertEquals("the cat is very nice", fixAll(t, listOf(issue(0, 3, "Typo", "the"), issue(8, 11, "Grammar", ""), issue(15, 19, "Style", ""), issue(20, 24, "Grammar"))))
    }
    @Test fun removingAWordRemovesOneSpace() {
        assertEquals("a c", applyFix("a b c", issue(2, 3, "Grammar", ""), ""))
        assertEquals("a", applyFix("a b", issue(2, 3, "Grammar", ""), ""))
        assertEquals("c", applyFix("b c", issue(0, 1, "Grammar", ""), ""))
    }
    @Test fun editsTouchOnlyChangedWords() {
        assertEquals(listOf(Triple(20, 23, "the"), Triple(10, 14, "doesn't")), edits("Hello she dont know teh report.", "Hello she doesn't know the report."))
        for ((a, b) in listOf("" to "a b", "a b" to "", "a b c" to "a c", "a a a" to "a b a a", "x  y\nz" to "x y\nz!", "same" to "same"))
            assertEquals(b, edits(a, b).fold(a) { t, (from, to, put) -> t.replaceRange(from, to, put) })
        assertEquals(emptyList<Any>(), edits("same", "same"))
    }
    @Test fun findsWords() {
        assertEquals(0..4, wordAt("hello you", 5)); assertEquals(0..4, wordAt("hello you", 0)); assertEquals(6..8, wordAt("hello you", 9))
        assertEquals(0..4, wordAt("don't", 3)); assertNull(wordAt("a  b", 2)); assertNull(wordAt("", 0))
    }
    @Test fun dictionaryOnlyTakesWords() {
        assertTrue(issue(0, 3, "Spelling").isWord("abc")); assertFalse(issue(0, 3, "Spelling").isWord("a\nb")); assertFalse(issue(0, 3, "Grammar").isWord("abc"))
    }
    @Test fun matchesCase() { assertEquals("Glad", matchCase("Happy", "glad")); assertEquals("GLAD", matchCase("HAPPY", "glad")); assertEquals("glad", matchCase("happy", "glad")) }
    @Test fun readingNumbers() {
        val r = Reading("The cat sat. It was happy!\nDone")
        assertEquals(7, r.words); assertEquals(3, r.sentences); assertEquals(2, r.seconds)
        assertEquals(0, Reading("").words); assertEquals(0, Reading("...").ease)
        assertTrue(Reading("The cat sat on the mat.").ease > Reading("Organisational considerations necessitate comprehensive documentation.").ease)
    }
    @Test fun tone() { assertEquals(listOf("Friendly"), tones("Thanks, hope you are happy")); assertEquals(emptyList<String>(), tones("The box is blue")) }

    @Test fun rewrites() {
        assertEquals("We met to plan because it rained.", rewrite("We met in order to plan due to the fact that it rained.", Style.SHORTER))
        assertEquals("I cannot come. Thank you.", rewrite("I can't come. Thanks.", Style.FORMAL))
        assertEquals("I'm late, but I'll come. Don't wait.", rewrite("I am late, but I will come. Do not wait.", Style.FRIENDLY))
        assertEquals("We should start now.", rewrite("I think we should probably start now.", Style.CONFIDENT))
        assertEquals("But it works.", rewrite("However, it works.", Style.FRIENDLY))
        assertEquals("I will finish today.", rewrite("I'll try to finish today.", Style.CONFIDENT))
    }
    @Test fun rewriteLeavesLinksLinesAndCurlyQuotes() {
        assertEquals("See https://a.co/very-just-ok?x=really now.", rewrite("See https://a.co/very-just-ok?x=really now.", Style.SHORTER))
        assertEquals("One\n\nTwo", rewrite("One\n\nTwo", Style.FORMAL))
        assertEquals("I cannot", rewrite("I can’t", Style.FORMAL))
    }
}
