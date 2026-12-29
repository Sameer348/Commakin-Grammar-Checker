package com.commakin.grammarchecker.spellcheck

fun kindName(kind: String) = when (kind) {
    "Agreement" -> "Words that must match"
    "BoundaryError" -> "Joined or split words"
    "Capitalization" -> "Capital letters"
    "Eggcorn", "Malapropism" -> "Sound-alike words"
    "Enhancement" -> "Clearer wording"
    "Formatting" -> "Spacing and layout"
    "Punctuation" -> "Punctuation"
    "Readability" -> "Easier to read"
    "Redundancy" -> "Saying it twice"
    "Regionalism" -> "Regional wording"
    "Repetition" -> "Repeated words"
    "Spelling" -> "Spelling"
    "Style", "Nonstandard" -> "Style"
    "Typo" -> "Typing slip"
    "Usage" -> "Natural phrasing"
    "WordChoice" -> "Wrong word"
    "WordOrder" -> "Word order"
    else -> "Grammar"
}

class Lesson(val rule: String, val wrong: String, val right: String)

/** One short lesson for each habit, shown when it is among the person's most frequent fixes. */
fun lesson(name: String): Lesson? = when (name) {
    "Words that must match" -> Lesson("The verb changes with he, she and it. Look for the subject first, then choose the verb.", "She have two bags.", "She has two bags.")
    "Joined or split words" -> Lesson("Some pairs are always two words: a lot, in case, at least.", "I like it alot.", "I like it a lot.")
    "Capital letters" -> Lesson("Start sentences, names, days, months, languages and “I” with a capital.", "i speak english on monday.", "I speak English on Monday.")
    "Sound-alike words" -> Lesson("If two words sound the same, check the one you typed means what you want.", "For all intensive purposes", "For all intents and purposes")
    "Punctuation" -> Lesson("An apostrophe marks missing letters. If you can say “it is”, write “it’s”.", "Its raining.", "It’s raining.")
    "Saying it twice" -> Lesson("When two words mean the same, keep one.", "Please return it back.", "Please return it.")
    "Repeated words" -> Lesson("Read the line aloud once. Doubled small words are easy to miss by eye.", "I went to the the shop.", "I went to the shop.")
    "Spelling" -> Lesson("For words that keep catching you, say them in syllables as you type.", "definately", "def-i-nite-ly")
    "Typing slip" -> Lesson("These are finger mistakes, not knowledge gaps. A quick look before sending catches them.", "teh", "the")
    "Natural phrasing" -> Lesson("Many words travel in fixed pairs. Learn the pair, not the single word.", "senior than me", "senior to me")
    "Wrong word" -> Lesson("“Your” owns something. “You’re” is short for “you are”.", "Your late.", "You’re late.")
    "Grammar" -> Lesson("After did, do or does, use the plain verb.", "I didn’t saw it.", "I didn’t see it.")
    "Easier to read", "Clearer wording" -> Lesson("One idea in each sentence. If you run out of breath reading it, split it.", "We met and talked and then we decided and…", "We met and talked. Then we decided.")
    else -> null
}
